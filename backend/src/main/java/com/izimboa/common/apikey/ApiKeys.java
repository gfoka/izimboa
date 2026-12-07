package com.izimboa.common.apikey;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.RandomTokens;
import com.izimboa.common.Roles;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

/**
 * Clés d'API des vendeurs (décision 78) : création (la clé n'est montrée qu'une fois), liste, révocation par le
 * vendeur ou par l'équipe, et reconnaissance d'une clé à chaque appel.
 */
@Service
public class ApiKeys {

    /** Début de toute clé : la reconnaît au premier coup d'œil (et dans les outils qui cherchent des secrets). */
    public static final String KEY_START = "izb_live_";
    static final int MAX_ACTIVE_KEYS = 10;
    /** Rôles qu'une clé peut porter : jamais ceux de l'équipe (opérateur, administrateur…). */
    static final Set<String> GRANTABLE = Set.of(Roles.VENDEUR, Roles.CLIENT);
    private static final Duration LAST_USED_PRECISION = Duration.ofMinutes(1);

    private final ApiKeyRepository keys;
    private final Clock clock;

    ApiKeys(ApiKeyRepository keys, Clock clock) {
        this.keys = keys;
        this.clock = clock;
    }

    /** Clé créée : {@code secret} est la clé complète, à copier tout de suite. */
    public record Created(String secret, ApiKey key) {}

    @Transactional
    public Created create(CurrentUser owner, String name) {
        Set<String> roles = owner.roles().stream().filter(GRANTABLE::contains).collect(Collectors.toSet());
        if (roles.isEmpty()) throw problem(HttpStatus.FORBIDDEN, "api-key-not-allowed", "Les clés d'API sont réservées aux vendeurs.");
        if (keys.countByOwnerIdAndRevokedAtIsNull(owner.id()) >= MAX_ACTIVE_KEYS) {
            throw problem(HttpStatus.CONFLICT, "api-key-limit", "Vous avez déjà " + MAX_ACTIVE_KEYS + " clés actives : supprimez-en une d'abord.");
        }
        String label = name == null || name.isBlank() ? "Ma clé" : name.strip();
        if (label.length() > 80) label = label.substring(0, 80);
        String secret = KEY_START + RandomTokens.alphanumeric(32);
        var key = new ApiKey(owner.id(), owner.name(), owner.email(), owner.phone(), roles, label,
                secret.substring(0, KEY_START.length() + 6), RandomTokens.sha256Hex(secret), clock.instant());
        return new Created(secret, keys.save(key));
    }

    @Transactional(readOnly = true)
    public List<ApiKey> of(UUID ownerId) {
        return keys.findByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional(readOnly = true)
    public List<ApiKey> latest(int limit) {
        return keys.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit));
    }

    /** Le vendeur supprime une de ses clés : elle cesse de marcher immédiatement. */
    @Transactional
    public void revokeOwn(CurrentUser owner, UUID id) {
        var key = keys.findById(id).filter(k -> k.getOwnerId().equals(owner.id()))
                .orElseThrow(() -> problem(HttpStatus.NOT_FOUND, "api-key-not-found", "Clé introuvable."));
        key.revoke(owner.id(), "Supprimée par le vendeur", clock.instant());
    }

    /** L'équipe bloque une clé (abus, fuite…). */
    @Transactional
    public ApiKey revokeByStaff(CurrentUser staff, UUID id, String reason) {
        var key = keys.findById(id).orElseThrow(() -> problem(HttpStatus.NOT_FOUND, "api-key-not-found", "Clé introuvable."));
        String why = reason == null || reason.isBlank() ? "Bloquée par l'équipe Izimboa" : reason.strip();
        key.revoke(staff.id(), why.length() > 300 ? why.substring(0, 300) : why, clock.instant());
        return key;
    }

    /** Utilisateur au nom duquel agit la clé, si elle existe et n'est pas révoquée. */
    @Transactional
    public Optional<CurrentUser> authenticate(String secret) {
        if (secret == null || !secret.startsWith(KEY_START) || secret.length() > 100) return Optional.empty();
        return keys.findBySecretHash(RandomTokens.sha256Hex(secret)).filter(ApiKey::isActive).map(k -> {
            Instant now = clock.instant();
            if (k.getLastUsedAt() == null || k.getLastUsedAt().plus(LAST_USED_PRECISION).isBefore(now)) k.used(now);
            return new CurrentUser(k.getOwnerId(), k.getOwnerEmail(), k.getOwnerName(), k.getOwnerPhone(), k.roleSet());
        });
    }

    static ErrorResponseException problem(HttpStatus status, String code, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setType(java.net.URI.create("https://api.izimboa.com/problems/" + code));
        p.setProperty("code", code);
        return new ErrorResponseException(status, p, null);
    }

    /** Identifiant de clé utilisé pour limiter le débit, sans garder la clé en mémoire. */
    public static String fingerprint(String secret) {
        return RandomTokens.sha256Hex(secret).substring(0, 16);
    }
}
