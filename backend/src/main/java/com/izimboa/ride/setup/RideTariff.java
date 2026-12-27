package com.izimboa.ride.setup;

import com.izimboa.ride.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Prix d'une catégorie de véhicule : prise en charge + prix par km, jamais moins que le minimum. */
@Entity
@Table(name = "tariff", schema = "ride")
class RideTariff {

    /** Les prix se paient en espèces : arrondis à 50 FCFA, au-dessus. */
    private static final int ROUND_XAF = 50;

    @Id @Enumerated(EnumType.STRING) @Column(length = 10) private Category category;
    @Column(nullable = false) private boolean active;
    @Column(name = "base_xaf") private Long baseXaf;
    @Column(name = "per_km_xaf") private Long perKmXaf;
    @Column(name = "minimum_xaf") private Long minimumXaf;

    protected RideTariff() {}

    void update(boolean active, Long baseXaf, Long perKmXaf, Long minimumXaf) {
        this.active = active;
        this.baseXaf = baseXaf;
        this.perKmXaf = perKmXaf;
        this.minimumXaf = minimumXaf;
    }

    boolean priced() { return baseXaf != null && perKmXaf != null && minimumXaf != null; }

    long price(int distanceMeters) {
        double raw = Math.max(minimumXaf, baseXaf + perKmXaf * distanceMeters / 1000.0);
        return (long) Math.ceil(raw / ROUND_XAF) * ROUND_XAF;
    }

    Category category() { return category; }
    boolean active() { return active; }
    Long baseXaf() { return baseXaf; }
    Long perKmXaf() { return perKmXaf; }
    Long minimumXaf() { return minimumXaf; }
}
