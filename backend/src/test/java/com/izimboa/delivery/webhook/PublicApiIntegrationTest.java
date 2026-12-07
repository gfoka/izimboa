package com.izimboa.delivery.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.izimboa.PostgresIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** API publique (décision 78) : clés d'accès des vendeurs et notifications automatiques vers leur site. */
class PublicApiIntegrationTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired Webhooks webhooks;
    @MockitoBean WebhookTransport transport;

    final UUID sellerId = UUID.randomUUID();
    final RequestPostProcessor vendeur = user(sellerId, "client", "vendeur");
    final RequestPostProcessor admin = user(UUID.randomUUID(), "admin");

    static final String LIVRAISON = """
            {"pickup":{"lat":4.0511,"lng":9.7679},"pickupAddress":"Rue Joss, Akwa","pickupPhone":"6 99 00 00 01",
             "dropoff":{"lat":4.0880,"lng":9.7500},"dropoffAddress":"Bonamoussadi, carrefour Kotto",
             "recipientName":"Awa Ngo","recipientPhone":"699-00-00-02","packageDescription":"Chaussures",
             "express":false,"codAmount":15000}""";

    static String idWithPrefix(String json, String key) {
        net.minidev.json.JSONArray ids = JsonPath.read(json, "$[?(@.prefix == '" + key.substring(0, 15) + "')].id");
        return ids.get(0).toString();
    }

    String createKey(RequestPostProcessor who) throws Exception {
        var res = mvc.perform(post("/v1/developer/keys").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Site Shopify\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.details.name").value("Site Shopify"))
                .andReturn();
        String key = JsonPath.read(res.getResponse().getContentAsString(), "$.key");
        assertThat(key).startsWith("izb_live_").hasSize(41);
        return key;
    }

    @Test
    void uneCleCreeEtSuitDesLivraisonsAuNomDuVendeur() throws Exception {
        String key = createKey(vendeur);

        var created = mvc.perform(post("/v1/delivery/deliveries").header("Authorization", "Bearer " + key)
                        .header("Idempotency-Key", "commande-1042").contentType(MediaType.APPLICATION_JSON).content(LIVRAISON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pricing.codCommission").value(225))
                .andReturn();
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // Même numéro de commande : pas de doublon.
        mvc.perform(post("/v1/delivery/deliveries").header("X-Api-Key", key).header("Idempotency-Key", "commande-1042")
                        .contentType(MediaType.APPLICATION_JSON).content(LIVRAISON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));

        mvc.perform(get("/v1/delivery/deliveries/" + id).header("X-Api-Key", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.trackingUrl").exists())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-RateLimit-Limit", "120"));

        // Le vendeur voit dans son espace la livraison créée par son site.
        mvc.perform(get("/v1/delivery/deliveries/" + id).with(vendeur)).andExpect(status().isOk());

        mvc.perform(get("/v1/delivery/deliveries").header("X-Api-Key", key))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));

        mvc.perform(post("/v1/delivery/deliveries/" + id + "/cancel").header("X-Api-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Commande annulée sur le site\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

        // La date de dernière utilisation est visible du vendeur.
        mvc.perform(get("/v1/developer/keys").with(vendeur))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].lastUsedAt").exists())
                .andExpect(jsonPath("$[0].prefix").value(key.substring(0, 15)));
    }

    @Test
    void uneCleNOuvreQueLesLivraisonsDeSonProprietaire() throws Exception {
        String key = createKey(vendeur);
        // Ni la gestion des clés, ni le profil, ni l'administration, ni les actions du livreur.
        mvc.perform(get("/v1/developer/keys").header("X-Api-Key", key)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("api-key-route-forbidden"));
        mvc.perform(get("/v1/me").header("X-Api-Key", key)).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/api-keys").header("X-Api-Key", key)).andExpect(status().isForbidden());
        mvc.perform(get("/v1/delivery/deliveries").param("scope", "ALL").header("X-Api-Key", key))
                .andExpect(status().is4xxClientError());

        // La livraison d'un autre vendeur reste invisible.
        var other = user(UUID.randomUUID(), "client", "vendeur");
        var res = mvc.perform(post("/v1/delivery/deliveries").with(other).contentType(MediaType.APPLICATION_JSON).content(LIVRAISON))
                .andExpect(status().isCreated()).andReturn();
        String otherId = JsonPath.read(res.getResponse().getContentAsString(), "$.id");
        mvc.perform(get("/v1/delivery/deliveries/" + otherId).header("X-Api-Key", key)).andExpect(status().is4xxClientError());

        mvc.perform(get("/v1/delivery/deliveries").header("X-Api-Key", "izb_live_inconnue000000000000000000000000"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("invalid-api-key"));
    }

    @Test
    void uneCleSupprimeeOuBloqueeNeMarchePlus() throws Exception {
        String first = createKey(vendeur);
        String second = createKey(vendeur);
        var keys = mvc.perform(get("/v1/developer/keys").with(vendeur)).andReturn().getResponse().getContentAsString();
        String firstId = idWithPrefix(keys, first);

        mvc.perform(delete("/v1/developer/keys/" + firstId).with(vendeur)).andExpect(status().isNoContent());
        mvc.perform(get("/v1/delivery/deliveries").header("X-Api-Key", first)).andExpect(status().isUnauthorized());

        // L'équipe voit toutes les clés et en bloque une.
        var all = mvc.perform(get("/v1/admin/api-keys").with(admin)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String secondId = idWithPrefix(all, second);
        mvc.perform(post("/v1/admin/api-keys/" + secondId + "/revoke").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Clé publiée sur un forum\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revokedReason").value("Clé publiée sur un forum"));
        mvc.perform(get("/v1/delivery/deliveries").header("X-Api-Key", second)).andExpect(status().isUnauthorized());

        // Un vendeur ne peut pas bloquer les clés des autres ; un livreur ne peut pas créer de clé.
        mvc.perform(get("/v1/admin/api-keys").with(vendeur)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/developer/keys").with(user(UUID.randomUUID(), "livreur"))).andExpect(status().isForbidden());
    }

    @Test
    void lesChangementsDEtapePartentSignesVersLeSiteDuVendeur() throws Exception {
        when(transport.post(any(URI.class), anyMap(), anyString())).thenReturn(new WebhookTransport.Result(200, null));

        mvc.perform(put("/v1/delivery/developer/webhook").with(vendeur).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"http://boutique.example.com/izimboa\"}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("invalid-webhook-url"));
        mvc.perform(put("/v1/delivery/developer/webhook").with(vendeur).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://192.168.1.10/hook\"}"))
                .andExpect(status().isUnprocessableContent());
        var saved = mvc.perform(put("/v1/delivery/developer/webhook").with(vendeur).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://boutique.example.com/izimboa\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true)).andReturn();
        String secret = JsonPath.read(saved.getResponse().getContentAsString(), "$.secret");
        assertThat(secret).startsWith("whsec_");

        // Test manuel depuis la page Développeurs.
        mvc.perform(post("/v1/delivery/developer/webhook/test").with(vendeur))
                .andExpect(status().isOk()).andExpect(jsonPath("$.eventType").value("ping")).andExpect(jsonPath("$.status").value("SENT"));

        var res = mvc.perform(post("/v1/delivery/deliveries").with(vendeur).contentType(MediaType.APPLICATION_JSON).content(LIVRAISON))
                .andExpect(status().isCreated()).andReturn();
        String id = JsonPath.read(res.getResponse().getContentAsString(), "$.id");
        String reference = JsonPath.read(res.getResponse().getContentAsString(), "$.reference");
        mvc.perform(post("/v1/delivery/deliveries/" + id + "/cancel").with(vendeur)).andExpect(status().isOk());
        // Les événements sont examinés une fois leur enregistrement sûrement terminé (quelques secondes).
        jdbc.update("UPDATE delivery.delivery_event SET occurred_at = occurred_at - INTERVAL '1 minute' WHERE delivery_id = ?", UUID.fromString(id));

        assertThat(webhooks.scan()).isGreaterThanOrEqualTo(2);
        webhooks.sendDue();

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(transport, atLeastOnce()).post(org.mockito.ArgumentMatchers.eq(URI.create("https://boutique.example.com/izimboa")),
                headers.capture(), body.capture());
        var bodies = body.getAllValues();
        String cancelled = bodies.stream().filter(b -> b.contains("delivery.cancelled") && b.contains(reference)).findFirst().orElseThrow();
        assertThat(bodies.stream().anyMatch(b -> b.contains("delivery.created") && b.contains(reference))).isTrue();
        assertThat(JsonPath.<String>read(cancelled, "$.data.deliveryId")).isEqualTo(id);
        assertThat(JsonPath.<Integer>read(cancelled, "$.data.codAmount")).isEqualTo(15000);

        Map<String, String> h = headers.getAllValues().get(bodies.indexOf(cancelled));
        String signature = h.get("Izimboa-Signature");
        long t = Long.parseLong(signature.substring(2, signature.indexOf(',')));
        assertThat(signature).endsWith("v1=" + Webhooks.sign(secret, t, cancelled));
        assertThat(h.get("Izimboa-Event-Type")).isEqualTo("delivery.cancelled");

        // Le journal du vendeur montre les envois réussis ; une notification n'est jamais envoyée deux fois.
        mvc.perform(get("/v1/delivery/developer/webhook/calls").with(vendeur))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("SENT"));
        assertThat(webhooks.scan()).isZero();
    }

    @Test
    void unSiteQuiNeRepondPasEstRelanceAvecUnDelai() throws Exception {
        when(transport.post(any(URI.class), anyMap(), anyString())).thenReturn(new WebhookTransport.Result(503, "Réponse HTTP 503"));
        var other = user(UUID.randomUUID(), "client", "vendeur");
        mvc.perform(put("/v1/delivery/developer/webhook").with(other).contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://lent.example.com/hook\"}")).andExpect(status().isOk());
        mvc.perform(post("/v1/delivery/developer/webhook/test").with(other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attempts").value(1))
                .andExpect(jsonPath("$.lastStatusCode").value(503))
                .andExpect(jsonPath("$.nextAttemptAt").exists());
    }
}
