package com.izimboa.ride.setup;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Ouverture du service et part du chauffeur : une seule ligne, réglée par l'administration. */
@Entity
@Table(name = "settings", schema = "ride")
class RideSettings {

    static final short ID = 1;

    @Id private Short id;
    @Column(name = "rides_open", nullable = false) private boolean ridesOpen;
    @Column(name = "rentals_open", nullable = false) private boolean rentalsOpen;
    @Column(name = "drivers_open", nullable = false) private boolean driversOpen;
    @Column(name = "driver_share_percent") private Integer driverSharePercent;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "updated_by") private UUID updatedBy;

    protected RideSettings() {}

    void update(boolean ridesOpen, boolean rentalsOpen, boolean driversOpen, Integer driverSharePercent, UUID by, Instant now) {
        this.ridesOpen = ridesOpen;
        this.rentalsOpen = rentalsOpen;
        this.driversOpen = driversOpen;
        this.driverSharePercent = driverSharePercent;
        this.updatedBy = by;
        this.updatedAt = now;
    }

    boolean ridesOpen() { return ridesOpen; }
    boolean rentalsOpen() { return rentalsOpen; }
    boolean driversOpen() { return driversOpen; }
    Integer driverSharePercent() { return driverSharePercent; }
}
