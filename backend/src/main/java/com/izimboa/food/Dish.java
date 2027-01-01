package com.izimboa.food;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Un plat de la carte. {@code section} : « Grillades », « Boissons »… */
@Entity
@Table(name = "dish", schema = "food")
class Dish {

    @Id private UUID id;
    @Column(name = "restaurant_id", nullable = false) private UUID restaurantId;
    @Column(nullable = false, length = 60) private String section;
    @Column(nullable = false, length = 80) private String name;
    @Column(length = 300) private String description;
    @Column(name = "price_xaf", nullable = false) private long priceXaf;
    @Column(nullable = false) private boolean available;
    @Column(name = "photo_at") private Instant photoAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected Dish() {}

    Dish(UUID restaurantId, Instant now) {
        this.id = UUID.randomUUID();
        this.restaurantId = restaurantId;
        this.createdAt = now;
    }

    void fill(String section, String name, String description, long priceXaf, boolean available) {
        this.section = section;
        this.name = name;
        this.description = description;
        this.priceXaf = priceXaf;
        this.available = available;
    }

    void photo(Instant now) { photoAt = now; }

    UUID id() { return id; }
    UUID restaurantId() { return restaurantId; }
    String section() { return section; }
    String name() { return name; }
    String description() { return description; }
    long priceXaf() { return priceXaf; }
    boolean available() { return available; }
    Instant photoAt() { return photoAt; }
}
