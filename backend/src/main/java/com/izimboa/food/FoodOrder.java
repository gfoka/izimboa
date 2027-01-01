package com.izimboa.food;

import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.geo.GeoPoint;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Une commande de repas.
 * <pre>
 * SENT → ACCEPTED → READY → ON_THE_WAY → DELIVERED
 *   │        └────────┴──→ CANCELLED │→ NOT_DELIVERED (rapportée au restaurant)
 *   └→ REFUSED, MISSED (le restaurant n'a pas répondu), CANCELLED (par le client)
 * </pre>
 * La livraison avance à côté : {@code deliveryStatus} recopie son étape.
 */
@Entity
@Table(name = "food_order", schema = "food")
class FoodOrder {

    enum Status { SENT, ACCEPTED, READY, ON_THE_WAY, DELIVERED, REFUSED, MISSED, CANCELLED, NOT_DELIVERED }

    enum Actor { CLIENT, RESTAURANT, STAFF }

    static final Set<Status> ACTIVE = EnumSet.of(Status.SENT, Status.ACCEPTED, Status.READY, Status.ON_THE_WAY);
    private static final Set<Status> KITCHEN = EnumSet.of(Status.ACCEPTED, Status.READY);

    /** Temps laissé au restaurant pour répondre. */
    static final Duration ANSWER_TIME = Duration.ofMinutes(5);
    /** On cherche un livreur un peu avant que le repas soit prêt : il arrive quand le plat sort. */
    static final Duration COURIER_LEAD = Duration.ofMinutes(10);

    @Embeddable
    record Line(@Column(name = "dish_id", nullable = false) UUID dishId,
                @Column(nullable = false, length = 80) String name,
                @Column(name = "price_xaf", nullable = false) long priceXaf,
                @Column(nullable = false) short quantity,
                @Column(length = 150) String note) {}

    record Client(UUID id, String name, String phone) {}

    record Dropoff(GeoPoint at, String address, String landmark) {}

    @Id private UUID id;
    @Column(nullable = false, length = 12) private String reference;
    @Column(name = "restaurant_id", nullable = false) private UUID restaurantId;
    @Column(name = "client_id", nullable = false) private UUID clientId;
    @Column(name = "client_name", nullable = false, length = 120) private String clientName;
    @Column(name = "client_phone", nullable = false, length = 20) private String clientPhone;
    @Column(name = "idempotency_key", length = 80) private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 15) private Status status;
    @Column(name = "dropoff_lat", nullable = false) private double dropoffLat;
    @Column(name = "dropoff_lng", nullable = false) private double dropoffLng;
    @Column(name = "dropoff_address", nullable = false, length = 300) private String dropoffAddress;
    @Column(name = "dropoff_landmark", length = 300) private String dropoffLandmark;
    @Column(length = 300) private String note;
    @Column(name = "meals_xaf", nullable = false) private long mealsXaf;
    @Column(name = "delivery_fee_xaf", nullable = false) private long deliveryFeeXaf;
    @Column(name = "commission_xaf", nullable = false) private long commissionXaf;
    @Column(name = "answer_by", nullable = false) private Instant answerBy;
    @Column(name = "accepted_at") private Instant acceptedAt;
    @Column(name = "ready_at") private Instant readyAt;
    @Column(name = "courier_from") private Instant courierFrom;
    @Column(name = "delivery_id") private UUID deliveryId;
    @Column(name = "delivery_status", length = 20) private String deliveryStatus;
    @Column(name = "courier_id") private UUID courierId;
    @Column(name = "searching_since") private Instant searchingSince;
    @Column(name = "team_warned", nullable = false) private boolean teamWarned;
    @Column(name = "ended_at") private Instant endedAt;
    @Enumerated(EnumType.STRING) @Column(name = "ended_by", length = 10) private Actor endedBy;
    @Column(length = 300) private String reason;
    @Column private Short stars;
    @Column(name = "rating_comment", length = 500) private String ratingComment;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    @ElementCollection
    @CollectionTable(name = "food_order_line", schema = "food", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<Line> lines = new ArrayList<>();

    protected FoodOrder() {}

    static FoodOrder send(Restaurant r, Client client, String key, Dropoff to, List<Line> lines, String note, long deliveryFeeXaf, Instant now) {
        var o = new FoodOrder();
        o.id = UUID.randomUUID();
        o.reference = FoodTexts.reference();
        o.restaurantId = r.id();
        o.clientId = client.id();
        o.clientName = client.name();
        o.clientPhone = client.phone();
        o.idempotencyKey = key;
        o.status = Status.SENT;
        o.dropoffLat = to.at().lat();
        o.dropoffLng = to.at().lng();
        o.dropoffAddress = to.address();
        o.dropoffLandmark = to.landmark();
        o.note = note;
        o.lines.addAll(lines);
        o.mealsXaf = lines.stream().mapToLong(l -> l.priceXaf() * l.quantity()).sum();
        o.deliveryFeeXaf = deliveryFeeXaf;
        o.commissionXaf = r.commission(o.mealsXaf);
        o.answerBy = now.plus(ANSWER_TIME);
        o.createdAt = now;
        o.updatedAt = now;
        return o;
    }

    // ---- Restaurant ----

    void accept(int prepMinutes, Instant now) {
        expect(Set.of(Status.SENT), "Cette commande n'attend plus de réponse.");
        status = Status.ACCEPTED;
        acceptedAt = now;
        readyAt = now.plus(Duration.ofMinutes(prepMinutes));
        courierFrom = readyAt.minus(COURIER_LEAD);
        updatedAt = now;
    }

    void refuse(String reason, Instant now) {
        expect(Set.of(Status.SENT), "Cette commande n'attend plus de réponse.");
        this.reason = reason;
        end(Status.REFUSED, Actor.RESTAURANT, now);
    }

    /** Le repas est prêt : si aucun livreur n'est encore cherché, on le cherche tout de suite. */
    void ready(Instant now) {
        expect(Set.of(Status.ACCEPTED), "Cette étape est déjà passée.");
        status = Status.READY;
        readyAt = now;
        if (courierFrom.isAfter(now)) courierFrom = now;
        updatedAt = now;
    }

    /** Le client avant la réponse ; le restaurant et l'équipe jusqu'au départ du livreur. */
    void cancel(Actor by, String reason, Instant now) {
        if (by == Actor.CLIENT) expect(Set.of(Status.SENT), "Le restaurant a déjà répondu : appelez-le pour changer votre commande.");
        else if (by == Actor.RESTAURANT) expect(KITCHEN, "Cette commande ne peut plus être annulée.");
        else expect(EnumSet.of(Status.SENT, Status.ACCEPTED, Status.READY), "Le livreur a déjà pris la commande : agissez sur la livraison.");
        this.reason = reason;
        end(Status.CANCELLED, by, now);
    }

    /** Renvoie true si le délai de réponse est passé. */
    boolean missed(Instant now) {
        if (status != Status.SENT || now.isBefore(answerBy)) return false;
        end(Status.MISSED, null, now);
        return true;
    }

    // ---- Livraison ----

    boolean needsCourier(Instant now) {
        return KITCHEN.contains(status) && deliveryId == null && !courierFrom.isAfter(now);
    }

    void searching(UUID deliveryId, Instant now) {
        this.deliveryId = deliveryId;
        this.deliveryStatus = "CREATED";
        this.searchingSince = now;
        this.updatedAt = now;
    }

    void deliveryMoved(String step, UUID courier, Instant now) {
        if (!ACTIVE.contains(status)) return;
        deliveryStatus = step;
        courierId = courier;
        updatedAt = now;
        switch (step) {
            case "PICKED_UP", "IN_TRANSIT" -> status = Status.ON_THE_WAY;
            case "DELIVERED" -> end(Status.DELIVERED, null, now);
            case "RETURNED" -> end(Status.NOT_DELIVERED, null, now);
            case "CANCELLED" -> {
                reason = "Livraison annulée par Izimboa.";
                end(Status.CANCELLED, Actor.STAFF, now);
            }
            default -> { }
        }
    }

    void warnedTeam() { teamWarned = true; }

    void rate(int stars, String comment, Instant now) {
        if (status != Status.DELIVERED) throw DeliveryProblem.invalid("Notez la commande une fois livrée.");
        if (this.stars != null) throw DeliveryProblem.invalid("Vous avez déjà noté cette commande.");
        if (stars < 1 || stars > 5) throw DeliveryProblem.invalid("La note va de 1 à 5 étoiles.");
        this.stars = (short) stars;
        this.ratingComment = comment;
        this.updatedAt = now;
    }

    private void end(Status last, Actor by, Instant now) {
        status = last;
        endedBy = by;
        endedAt = now;
        updatedAt = now;
    }

    private void expect(Set<Status> wanted, String message) {
        if (!wanted.contains(status)) throw FoodTexts.conflict("food-invalid-step", message);
    }

    UUID id() { return id; }
    String reference() { return reference; }
    UUID restaurantId() { return restaurantId; }
    UUID clientId() { return clientId; }
    String clientName() { return clientName; }
    String clientPhone() { return clientPhone; }
    Status status() { return status; }
    boolean active() { return ACTIVE.contains(status); }
    Dropoff dropoff() { return new Dropoff(new GeoPoint(dropoffLat, dropoffLng), dropoffAddress, dropoffLandmark); }
    String note() { return note; }
    List<Line> lines() { return List.copyOf(lines); }
    long mealsXaf() { return mealsXaf; }
    long deliveryFeeXaf() { return deliveryFeeXaf; }
    long totalXaf() { return mealsXaf + deliveryFeeXaf; }
    long commissionXaf() { return commissionXaf; }
    Instant answerBy() { return answerBy; }
    Instant readyAt() { return readyAt; }
    UUID deliveryId() { return deliveryId; }
    String deliveryStatus() { return deliveryStatus; }
    UUID courierId() { return courierId; }
    Instant searchingSince() { return searchingSince; }
    Instant endedAt() { return endedAt; }
    Actor endedBy() { return endedBy; }
    String reason() { return reason; }
    Integer stars() { return stars == null ? null : stars.intValue(); }
    String ratingComment() { return ratingComment; }
    Instant createdAt() { return createdAt; }
    long version() { return version; }
}
