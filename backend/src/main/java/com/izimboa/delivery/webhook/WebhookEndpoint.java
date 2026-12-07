package com.izimboa.delivery.webhook;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Adresse où le site d'un vendeur reçoit les changements d'étape de ses livraisons (décision 78). */
@Entity
@Table(name = "webhook_endpoint", schema = "delivery")
class WebhookEndpoint {

    @Id @Column(name = "owner_id") private UUID ownerId;
    @Column(nullable = false) private String url;
    @Column(nullable = false) private String secret;
    @Column(nullable = false) private boolean enabled;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected WebhookEndpoint() {}

    WebhookEndpoint(UUID ownerId, String url, String secret, Instant now) {
        this.ownerId = ownerId;
        this.url = url;
        this.secret = secret;
        this.enabled = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    void update(String url, boolean enabled, Instant now) {
        this.url = url;
        this.enabled = enabled;
        this.updatedAt = now;
    }

    void rotate(String secret, Instant now) {
        this.secret = secret;
        this.updatedAt = now;
    }

    UUID getOwnerId() { return ownerId; }
    String getUrl() { return url; }
    String getSecret() { return secret; }
    boolean isEnabled() { return enabled; }
    Instant getUpdatedAt() { return updatedAt; }
}
