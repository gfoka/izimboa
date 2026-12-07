package com.izimboa.delivery.webhook;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.izimboa.common.RandomTokens;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.DeliveryProperties;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Notifications automatiques vers le site du vendeur (décision 78). Toutes les 5 secondes : chaque nouvel
 * événement de livraison (création, attribution, ramassage, départ, remise, échec, retour, annulation) devient une
 * notification pour le vendeur qui a configuré une adresse, puis les notifications dues sont envoyées, signées
 * (HMAC-SHA256), avec jusqu'à {@value #MAX_ATTEMPTS} tentatives espacées sur environ deux jours.
 */
@Service
class Webhooks {

    static final int MAX_ATTEMPTS = 8;
    /** Attente avant la tentative n+1 (après l'échec de la tentative n). */
    private static final List<Duration> BACKOFF = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5),
            Duration.ofMinutes(15), Duration.ofHours(1), Duration.ofHours(3), Duration.ofHours(6), Duration.ofHours(12));
    /** Un événement n'est examiné qu'une fois sa transaction sûrement terminée. */
    private static final Duration SETTLE = Duration.ofSeconds(3);
    static final String SECRET_START = "whsec_";
    private static final Logger log = LoggerFactory.getLogger(Webhooks.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final WebhookEndpointRepository endpoints;
    private final WebhookTransport transport;
    private final ObjectMapper json;
    private final Clock clock;
    private final String trackingBaseUrl;
    private final boolean enabled;

    Webhooks(JdbcTemplate jdbc, PlatformTransactionManager transactions, WebhookEndpointRepository endpoints,
             WebhookTransport transport, Clock clock, DeliveryProperties properties,
             @Value("${izimboa.delivery.webhooks.enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactions);
        this.endpoints = endpoints;
        this.transport = transport;
        this.json = new ObjectMapper();
        this.clock = clock;
        this.trackingBaseUrl = properties.trackingBaseUrl();
        this.enabled = enabled;
    }

    // ---- Configuration par le vendeur ----

    record EndpointView(String url, boolean enabled, String secret, Instant updatedAt) {}

    Optional<EndpointView> endpoint(UUID owner) {
        return endpoints.findById(owner).map(Webhooks::view);
    }

    EndpointView save(UUID owner, String url, boolean on) {
        String problem = WebhookUrls.problem(url);
        if (problem != null) throw DeliveryProblem.of(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-webhook-url", problem);
        String clean = url.strip();
        return tx.execute(s -> {
            Instant now = clock.instant();
            var e = endpoints.findById(owner).orElse(null);
            if (e == null) e = new WebhookEndpoint(owner, clean, newSecret(), now);
            e.update(clean, on, now);
            return view(endpoints.save(e));
        });
    }

    EndpointView rotateSecret(UUID owner) {
        return tx.execute(s -> {
            var e = endpoints.findById(owner).orElseThrow(Webhooks::noEndpoint);
            e.rotate(newSecret(), clock.instant());
            return view(endpoints.save(e));
        });
    }

    void delete(UUID owner) {
        tx.executeWithoutResult(s -> endpoints.deleteById(owner));
    }

    record CallView(long id, String eventType, UUID deliveryId, String status, int attempts, Integer lastStatusCode,
                    String lastError, Instant createdAt, Instant sentAt, Instant nextAttemptAt) {}

    List<CallView> calls(UUID owner, int limit) {
        return jdbc.query("""
                SELECT id, event_type, delivery_id, status, attempts, last_status_code, last_error, created_at, sent_at, next_attempt_at
                FROM delivery.webhook_call WHERE owner_id = ? ORDER BY id DESC LIMIT ?""",
                (rs, i) -> new CallView(rs.getLong(1), rs.getString(2), rs.getObject(3, UUID.class), rs.getString(4),
                        rs.getInt(5), (Integer) rs.getObject(6), rs.getString(7), rs.getTimestamp(8).toInstant(),
                        instant(rs.getTimestamp(9)), rs.getString(4).equals("PENDING") ? rs.getTimestamp(10).toInstant() : null),
                owner, limit);
    }

    /** Envoie tout de suite une notification « ping » pour vérifier que le site la reçoit bien. */
    CallView test(UUID owner) {
        var endpoint = endpoints.findById(owner).orElseThrow(Webhooks::noEndpoint);
        ObjectNode data = json.createObjectNode().put("message", "Notification de test envoyée depuis votre espace Izimboa.");
        long id = insertCall(owner, null, null, "ping", data.toString(), clock.instant());
        attempt(id, endpoint);
        return calls(owner, 50).stream().filter(c -> c.id() == id).findFirst().orElseThrow();
    }

    // ---- Envoi automatique ----

    @Scheduled(initialDelay = 10_000, fixedDelay = 5_000)
    void tick() {
        if (!enabled) return;
        try {
            scan();
            sendDue();
        } catch (Exception e) {
            log.warn("Notifications automatiques : {}", e.getMessage());
        }
    }

    /** Transforme les nouveaux événements de livraison en notifications à envoyer. Renvoie le nombre créé. */
    int scan() {
        Integer created = tx.execute(s -> {
            long cursor = jdbc.queryForObject("SELECT last_event_id FROM delivery.webhook_cursor WHERE id = 1 FOR UPDATE", Long.class);
            var rows = jdbc.queryForList("""
                    SELECT e.id, e.delivery_id, e.status, e.note, e.occurred_at, d.sender_id, d.reference, d.tracking_token,
                           d.cod_amount_xaf, d.total_fee_xaf, (w.owner_id IS NOT NULL) AS wanted
                    FROM delivery.delivery_event e
                    JOIN delivery.delivery d ON d.id = e.delivery_id
                    LEFT JOIN delivery.webhook_endpoint w ON w.owner_id = d.sender_id AND w.enabled
                    WHERE e.id > ? AND e.occurred_at < ?
                    ORDER BY e.id LIMIT 500""", cursor, Timestamp.from(clock.instant().minus(SETTLE)));
            int n = 0;
            long last = cursor;
            for (var r : rows) {
                last = ((Number) r.get("id")).longValue();
                if (!Boolean.TRUE.equals(r.get("wanted"))) continue;
                String status = (String) r.get("status");
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("deliveryId", r.get("delivery_id").toString());
                data.put("reference", r.get("reference"));
                data.put("status", status);
                data.put("occurredAt", ((Timestamp) r.get("occurred_at")).toInstant().toString());
                // L'attribution porte une note interne (identifiant du livreur) : elle ne sort pas.
                data.put("note", "ASSIGNED".equals(status) ? null : r.get("note"));
                data.put("trackingUrl", trackingBaseUrl + r.get("tracking_token"));
                data.put("codAmount", r.get("cod_amount_xaf"));
                data.put("totalFee", r.get("total_fee_xaf"));
                try {
                    insertCall((UUID) r.get("sender_id"), last, (UUID) r.get("delivery_id"),
                            "delivery." + status.toLowerCase(), json.writeValueAsString(data), clock.instant());
                    n++;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
            if (last != cursor) jdbc.update("UPDATE delivery.webhook_cursor SET last_event_id = ? WHERE id = 1", last);
            return n;
        });
        return created == null ? 0 : created;
    }

    /** Envoie les notifications dont l'heure est venue. Renvoie le nombre de tentatives faites. */
    int sendDue() {
        var due = jdbc.queryForList("""
                SELECT id, owner_id FROM delivery.webhook_call
                WHERE status = 'PENDING' AND next_attempt_at <= ? ORDER BY id LIMIT 50""", Timestamp.from(clock.instant()));
        int n = 0;
        for (var row : due) {
            long id = ((Number) row.get("id")).longValue();
            var endpoint = endpoints.findById((UUID) row.get("owner_id")).filter(WebhookEndpoint::isEnabled);
            if (endpoint.isEmpty()) {
                jdbc.update("UPDATE delivery.webhook_call SET status = 'FAILED', last_error = ? WHERE id = ?",
                        "Adresse de notification supprimée ou désactivée.", id);
                continue;
            }
            attempt(id, endpoint.get());
            n++;
        }
        return n;
    }

    private void attempt(long id, WebhookEndpoint endpoint) {
        var row = jdbc.queryForMap("SELECT event_type, data, attempts, created_at FROM delivery.webhook_call WHERE id = ?", id);
        String body = envelope(id, (String) row.get("event_type"), ((Timestamp) row.get("created_at")).toInstant(), (String) row.get("data"));
        long timestamp = clock.instant().getEpochSecond();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json; charset=utf-8");
        headers.put("User-Agent", "Izimboa-Webhooks/1.0 (+https://delivery.izimboa.com/developpeurs/)");
        headers.put("Izimboa-Event-Id", "evt_" + id);
        headers.put("Izimboa-Event-Type", (String) row.get("event_type"));
        headers.put("Izimboa-Signature", "t=" + timestamp + ",v1=" + sign(endpoint.getSecret(), timestamp, body));
        var result = transport.post(URI.create(endpoint.getUrl()), headers, body);
        int attempts = ((Number) row.get("attempts")).intValue() + 1;
        Instant now = clock.instant();
        Integer code = result.status() == 0 ? null : result.status();
        if (result.ok()) {
            jdbc.update("""
                    UPDATE delivery.webhook_call SET status = 'SENT', attempts = ?, last_status_code = ?, last_error = NULL, sent_at = ?
                    WHERE id = ?""", attempts, code, Timestamp.from(now), id);
        } else if (attempts >= MAX_ATTEMPTS) {
            jdbc.update("""
                    UPDATE delivery.webhook_call SET status = 'FAILED', attempts = ?, last_status_code = ?, last_error = ?
                    WHERE id = ?""", attempts, code, trim(result.error()), id);
        } else {
            jdbc.update("""
                    UPDATE delivery.webhook_call SET attempts = ?, last_status_code = ?, last_error = ?, next_attempt_at = ?
                    WHERE id = ?""", attempts, code, trim(result.error()), Timestamp.from(now.plus(BACKOFF.get(attempts - 1))), id);
        }
    }

    /** Corps envoyé : { id, type, createdAt, data }, identique à chaque tentative. */
    String envelope(long id, String type, Instant createdAt, String data) {
        try {
            ObjectNode root = json.createObjectNode();
            root.put("id", "evt_" + id);
            root.put("type", type);
            root.put("createdAt", createdAt.toString());
            root.set("data", json.readTree(data));
            return json.writeValueAsString(root);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Signature vérifiable par le vendeur : HMAC-SHA256(secret, "{timestamp}.{corps}") en hexadécimal. */
    static String sign(String secret, long timestamp, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }

    private long insertCall(UUID owner, Long eventId, UUID deliveryId, String type, String data, Instant now) {
        Long id = jdbc.queryForObject("""
                INSERT INTO delivery.webhook_call (owner_id, event_id, delivery_id, event_type, data, status, next_attempt_at, created_at)
                VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?)
                ON CONFLICT (owner_id, event_id) DO UPDATE SET event_type = EXCLUDED.event_type
                RETURNING id""", Long.class, owner, eventId, deliveryId, type, data, Timestamp.from(now), Timestamp.from(now));
        return id == null ? 0 : id;
    }

    private static String newSecret() {
        return SECRET_START + RandomTokens.alphanumeric(32);
    }

    private static EndpointView view(WebhookEndpoint e) {
        return new EndpointView(e.getUrl(), e.isEnabled(), e.getSecret(), e.getUpdatedAt());
    }

    private static DeliveryProblem noEndpoint() {
        return DeliveryProblem.of(HttpStatus.NOT_FOUND, "webhook-not-configured", "Enregistrez d'abord l'adresse de notification.");
    }

    private static Instant instant(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    private static String trim(String s) {
        return s == null ? null : s.length() > 300 ? s.substring(0, 300) : s;
    }
}
