package com.izimboa.common.apikey;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Clé d'API d'un vendeur (décision 78). Seule l'empreinte SHA-256 de la clé est gardée : perdue, elle se recrée.
 * La clé agit au nom de son propriétaire, avec ses seuls rôles vendeur / client, et seulement sur les livraisons.
 */
@Entity
@Table(name = "api_key", schema = "common")
public class ApiKey {

    @Id private UUID id;
    @Column(name = "owner_id", nullable = false, updatable = false) private UUID ownerId;
    @Column(name = "owner_name") private String ownerName;
    @Column(name = "owner_email") private String ownerEmail;
    @Column(name = "owner_phone") private String ownerPhone;
    @Column(nullable = false) private String roles;
    @Column(nullable = false) private String name;
    @Column(nullable = false, updatable = false) private String prefix;
    @Column(name = "secret_hash", nullable = false, updatable = false) private String secretHash;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "last_used_at") private Instant lastUsedAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "revoked_by") private UUID revokedBy;
    @Column(name = "revoked_reason") private String revokedReason;

    protected ApiKey() {}

    ApiKey(UUID ownerId, String ownerName, String ownerEmail, String ownerPhone, Set<String> roles, String name,
           String prefix, String secretHash, Instant now) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.ownerEmail = ownerEmail;
        this.ownerPhone = ownerPhone;
        this.roles = String.join(",", roles);
        this.name = name;
        this.prefix = prefix;
        this.secretHash = secretHash;
        this.createdAt = now;
    }

    void revoke(UUID by, String reason, Instant now) {
        if (revokedAt != null) return;
        this.revokedAt = now;
        this.revokedBy = by;
        this.revokedReason = reason;
    }

    void used(Instant now) {
        this.lastUsedAt = now;
    }

    boolean isActive() {
        return revokedAt == null;
    }

    Set<String> roleSet() {
        return Arrays.stream(roles.split(",")).filter(r -> !r.isBlank()).collect(Collectors.toUnmodifiableSet());
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public String getOwnerEmail() { return ownerEmail; }
    public String getOwnerPhone() { return ownerPhone; }
    public String getName() { return name; }
    public String getPrefix() { return prefix; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastUsedAt() { return lastUsedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public String getRevokedReason() { return revokedReason; }
}
