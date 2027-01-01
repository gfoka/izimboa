package com.izimboa.food;

import com.izimboa.delivery.geo.GeoPoint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Un restaurant, tenu par un compte Izimboa et vérifié par l'équipe. */
@Entity
@Table(name = "restaurant", schema = "food")
class Restaurant {

    enum Status { DRAFT, PENDING, APPROVED, REFUSED }

    /** Écran de commandes muet depuis plus longtemps : le restaurant ne verrait pas une commande, il est montré fermé. */
    static final Duration SCREEN_FRESH = Duration.ofMinutes(2);

    @Id private UUID id;
    @Column(name = "owner_id", nullable = false) private UUID ownerId;
    @Column(nullable = false, length = 80) private String name;
    @Column(length = 80) private String cuisine;
    @Column(length = 300) private String description;
    @Column(nullable = false, length = 20) private String phone;
    /** Code ISO du pays, parmi les pays autorisés (décision 90). */
    @Column(nullable = false, length = 2) private String country;
    @Column(nullable = false) private double lat;
    @Column(nullable = false) private double lng;
    @Column(nullable = false, length = 200) private String address;
    @Column(length = 200) private String landmark;
    @Column(name = "prep_minutes", nullable = false) private short prepMinutes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Status status;
    @Column(length = 300) private String reason;
    @Column(name = "commission_percent") private Short commissionPercent;
    @Column(nullable = false) private boolean accepting;
    /** Écrit par {@link RestaurantRepository#seen} seulement, sans gêner une modification de la fiche. */
    @Column(name = "last_seen_at", insertable = false, updatable = false) private Instant lastSeenAt;
    @Column(name = "photo_at") private Instant photoAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Restaurant() {}

    Restaurant(UUID ownerId, Instant now) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.status = Status.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Valeurs déjà vérifiées. */
    record Sheet(String name, String cuisine, String description, String phone, String country, GeoPoint at, String address, String landmark,
                 int prepMinutes) {}

    void fill(Sheet s, Instant now) {
        name = s.name();
        cuisine = s.cuisine();
        description = s.description();
        phone = s.phone();
        country = s.country();
        lat = s.at().lat();
        lng = s.at().lng();
        address = s.address();
        landmark = s.landmark();
        prepMinutes = (short) s.prepMinutes();
        updatedAt = now;
    }

    void submit(Instant now) {
        if (status == Status.APPROVED) return;
        status = Status.PENDING;
        reason = null;
        updatedAt = now;
    }

    void approve(int commissionPercent, Instant now) {
        status = Status.APPROVED;
        this.commissionPercent = (short) commissionPercent;
        reason = null;
        updatedAt = now;
    }

    void refuse(String reason, Instant now) {
        status = Status.REFUSED;
        this.reason = reason;
        accepting = false;
        updatedAt = now;
    }

    void accepting(boolean accepting, Instant now) {
        this.accepting = accepting;
        updatedAt = now;
    }

    /** Pour répondre tout de suite avec la bonne valeur ; la base est mise à jour par {@link RestaurantRepository#seen}. */
    void justSeen(Instant now) { lastSeenAt = now; }

    void photo(Instant now) {
        photoAt = now;
        updatedAt = now;
    }

    /** Peut recevoir une commande maintenant, et la verra arriver. */
    boolean open(Instant now) {
        return status == Status.APPROVED && accepting && lastSeenAt != null && lastSeenAt.plus(SCREEN_FRESH).isAfter(now);
    }

    long commission(long mealsXaf) { return Math.round(mealsXaf * commissionPercent / 100.0); }

    UUID id() { return id; }
    UUID ownerId() { return ownerId; }
    Sheet sheet() { return new Sheet(name, cuisine, description, phone, country, at(), address, landmark, prepMinutes); }
    GeoPoint at() { return new GeoPoint(lat, lng); }
    Status status() { return status; }
    String reason() { return reason; }
    Integer commissionPercent() { return commissionPercent == null ? null : commissionPercent.intValue(); }
    boolean accepting() { return accepting; }
    Instant photoAt() { return photoAt; }
    Instant createdAt() { return createdAt; }
    long version() { return version; }
}
