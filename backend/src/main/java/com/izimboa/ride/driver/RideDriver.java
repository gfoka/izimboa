package com.izimboa.ride.driver;

import com.izimboa.ride.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un livreur qui demande à transporter des personnes, avec le véhicule qu'il conduit. */
@Entity
@Table(name = "driver", schema = "ride")
class RideDriver {

    enum Status { PENDING, APPROVED, REFUSED, SUSPENDED }

    @Id @Column(name = "user_id") private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Category category;
    @Column(nullable = false, length = 80) private String vehicle;
    @Column(nullable = false, length = 30) private String color;
    @Column(nullable = false, length = 20) private String plate;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Status status;
    @Column(length = 300) private String reason;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @Column(name = "reviewed_by") private UUID reviewedBy;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected RideDriver() {}

    RideDriver(UUID userId) { this.userId = userId; }

    /** Envoi ou changement de véhicule : l'équipe vérifie (de nouveau) avant toute course. */
    void submit(Category category, String vehicle, String color, String plate, Instant now) {
        this.category = category;
        this.vehicle = vehicle;
        this.color = color;
        this.plate = plate;
        this.status = Status.PENDING;
        this.reason = null;
        this.submittedAt = now;
        this.updatedAt = now;
    }

    void decide(Status status, String reason, UUID by, Instant now) {
        this.status = status;
        this.reason = reason;
        this.reviewedBy = by;
        this.reviewedAt = now;
        this.updatedAt = now;
    }

    UUID userId() { return userId; }
    Category category() { return category; }
    String vehicle() { return vehicle; }
    String color() { return color; }
    String plate() { return plate; }
    Status status() { return status; }
    String reason() { return reason; }
    Instant submittedAt() { return submittedAt; }
}
