package com.izimboa.ride.rental;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Photo du véhicule (montrée aux clients), de sa carte grise ou de la CNI du propriétaire (équipe seulement). */
@Entity
@Table(name = "rental_photo", schema = "ride")
@IdClass(RentalPhoto.Key.class)
class RentalPhoto {

    enum Kind { VEHICLE, REGISTRATION, OWNER_ID }

    static class Key implements Serializable {
        UUID vehicleId;
        Kind kind;

        Key() {}

        Key(UUID vehicleId, Kind kind) { this.vehicleId = vehicleId; this.kind = kind; }

        @Override public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(vehicleId, k.vehicleId) && kind == k.kind;
        }

        @Override public int hashCode() { return Objects.hash(vehicleId, kind); }
    }

    @Id @Column(name = "vehicle_id") private UUID vehicleId;
    @Id @Enumerated(EnumType.STRING) @Column(length = 12) private Kind kind;
    @Column(name = "content_type", nullable = false, length = 30) private String contentType;
    @Column(nullable = false) private byte[] data;
    @Column(name = "uploaded_at", nullable = false) private Instant uploadedAt;

    protected RentalPhoto() {}

    RentalPhoto(UUID vehicleId, Kind kind, String contentType, byte[] data, Instant now) {
        this.vehicleId = vehicleId;
        this.kind = kind;
        this.contentType = contentType;
        this.data = data;
        this.uploadedAt = now;
    }

    String contentType() { return contentType; }
    byte[] data() { return data; }
}
