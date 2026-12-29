package com.izimboa.ride.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Une course proposée à un chauffeur, qui a quelques secondes pour répondre. */
@Entity
@Table(name = "ride_offer", schema = "ride")
class RideOffer {

    enum Status { OFFERED, ACCEPTED, DECLINED, EXPIRED, CANCELLED }

    @Id
    private UUID id;

    @Column(name = "ride_id", nullable = false) private UUID rideId;
    @Column(name = "driver_id", nullable = false) private UUID driverId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status;

    @Column(name = "distance_m", nullable = false) private int distanceMeters;
    @Column(name = "offered_at", nullable = false) private Instant offeredAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "answered_at") private Instant answeredAt;

    protected RideOffer() {}

    RideOffer(UUID rideId, UUID driverId, int distanceMeters, Instant now, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.rideId = rideId;
        this.driverId = driverId;
        this.distanceMeters = distanceMeters;
        this.status = Status.OFFERED;
        this.offeredAt = now;
        this.expiresAt = expiresAt;
    }

    boolean pending(Instant now) {
        return status == Status.OFFERED && now.isBefore(expiresAt);
    }

    void close(Status result, Instant now) {
        this.status = result;
        this.answeredAt = now;
    }

    UUID id() { return id; }
    UUID rideId() { return rideId; }
    UUID driverId() { return driverId; }
    Status status() { return status; }
    int distanceMeters() { return distanceMeters; }
    Instant expiresAt() { return expiresAt; }
}
