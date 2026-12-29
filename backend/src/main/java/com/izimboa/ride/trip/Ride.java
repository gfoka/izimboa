package com.izimboa.ride.trip;

import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.ride.Category;
import com.izimboa.ride.Texts;
import com.izimboa.ride.setup.RideSetup;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** Un trajet immédiat : demandé, accepté, chauffeur arrivé, en route, terminé. */
@Entity
@Table(name = "ride", schema = "ride")
class Ride {

    enum Status { REQUESTED, ACCEPTED, ARRIVED, ONGOING, COMPLETED, CANCELLED, NO_DRIVER }

    /** Le client a une course en cours. */
    static final Set<Status> ACTIVE = EnumSet.of(Status.REQUESTED, Status.ACCEPTED, Status.ARRIVED, Status.ONGOING);
    /** Un chauffeur est engagé. */
    static final Set<Status> WITH_DRIVER = EnumSet.of(Status.ACCEPTED, Status.ARRIVED, Status.ONGOING);
    static final int MAX_CODE_FAILURES = 5;

    @Id private UUID id;
    @Column(nullable = false, length = 12) private String reference;
    @Column(name = "client_id", nullable = false) private UUID clientId;
    @Column(name = "client_name", length = 120) private String clientName;
    @Column(name = "client_phone", nullable = false, length = 20) private String clientPhone;
    @Column(name = "idempotency_key", length = 80) private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Category category;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private Status status;
    @Column(name = "pickup_lat", nullable = false) private double pickupLat;
    @Column(name = "pickup_lng", nullable = false) private double pickupLng;
    @Column(name = "pickup_address", nullable = false, length = 300) private String pickupAddress;
    @Column(name = "dropoff_lat", nullable = false) private double dropoffLat;
    @Column(name = "dropoff_lng", nullable = false) private double dropoffLng;
    @Column(name = "dropoff_address", nullable = false, length = 300) private String dropoffAddress;
    @Column(length = 300) private String note;
    @Column(name = "distance_m", nullable = false) private int distanceMeters;
    @Column(name = "price_xaf", nullable = false) private long priceXaf;
    @Column(name = "driver_earning_xaf", nullable = false) private long driverEarningXaf;
    @Column(name = "driver_id") private UUID driverId;
    @Column(name = "start_code", nullable = false, length = 4) private String startCode;
    @Column(name = "code_failures", nullable = false) private short codeFailures;
    @Column(name = "searching_since", nullable = false) private Instant searchingSince;
    @Column(name = "accepted_at") private Instant acceptedAt;
    @Column(name = "arrived_at") private Instant arrivedAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "ended_at") private Instant endedAt;
    @Column(name = "cancelled_by", length = 10) private String cancelledBy;
    @Column(name = "cancel_reason", length = 300) private String cancelReason;
    @Column private Short stars;
    @Column(name = "rating_comment", length = 500) private String ratingComment;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Ride() {}

    record Place(double lat, double lng, String address) {}

    record Client(UUID id, String name, String phone) {}

    static Ride request(Client client, String idempotencyKey, Category category, Place pickup, Place dropoff, String note,
                        int distanceMeters, RideSetup.Price price, Instant now) {
        var r = new Ride();
        r.id = UUID.randomUUID();
        r.reference = Texts.reference("CO-");
        r.clientId = client.id();
        r.clientName = client.name();
        r.clientPhone = client.phone();
        r.idempotencyKey = idempotencyKey;
        r.category = category;
        r.status = Status.REQUESTED;
        r.pickupLat = pickup.lat();
        r.pickupLng = pickup.lng();
        r.pickupAddress = pickup.address();
        r.dropoffLat = dropoff.lat();
        r.dropoffLng = dropoff.lng();
        r.dropoffAddress = dropoff.address();
        r.note = note;
        r.distanceMeters = distanceMeters;
        r.priceXaf = price.priceXaf();
        r.driverEarningXaf = price.driverEarningXaf();
        r.startCode = Texts.code();
        r.searchingSince = now;
        r.createdAt = now;
        r.updatedAt = now;
        return r;
    }

    void accept(UUID driver, Instant now) {
        expect(Status.REQUESTED, "Cette course n'est plus disponible.");
        driverId = driver;
        status = Status.ACCEPTED;
        acceptedAt = now;
        updatedAt = now;
    }

    void arrived(Instant now) {
        expect(Status.ACCEPTED, "Cette étape est déjà passée.");
        status = Status.ARRIVED;
        arrivedAt = now;
        updatedAt = now;
    }

    /** Le client donne son code : la bonne personne monte dans le bon véhicule. Renvoie false si le code est faux. */
    boolean start(String code, Instant now) {
        expect(Status.ARRIVED, "Indiquez d'abord que vous êtes arrivé.");
        if (codeFailures >= MAX_CODE_FAILURES) {
            throw Texts.conflict("ride-code-locked", "Trop de codes incorrects : contactez Izimboa.");
        }
        updatedAt = now;
        if (!startCode.equals(code)) {
            codeFailures++;
            return false;
        }
        status = Status.ONGOING;
        startedAt = now;
        return true;
    }

    int codeAttemptsLeft() { return MAX_CODE_FAILURES - codeFailures; }

    void complete(Instant now) {
        expect(Status.ONGOING, "La course n'a pas commencé.");
        end(Status.COMPLETED, now);
    }

    void noDriver(Instant now) {
        if (status == Status.REQUESTED) end(Status.NO_DRIVER, now);
    }

    /** Le client peut annuler jusqu'à ce qu'il monte dans le véhicule. */
    void cancelByClient(String reason, Instant now) {
        if (status == Status.ONGOING || !ACTIVE.contains(status)) throw DeliveryProblem.invalid("Cette course ne peut plus être annulée.");
        cancel("CLIENT", reason, now);
    }

    void cancelByStaff(String reason, Instant now) {
        if (!ACTIVE.contains(status)) throw DeliveryProblem.invalid("Cette course est déjà terminée.");
        cancel("STAFF", reason, now);
    }

    /** Le chauffeur attend au point de départ et le client ne vient pas. */
    void clientAbsent(Instant now) {
        expect(Status.ARRIVED, "Indiquez d'abord que vous êtes arrivé.");
        cancel("DRIVER", "Client absent au point de départ.", now);
    }

    /** Le chauffeur renonce avant le départ : on en cherche un autre. */
    void driverGivesUp(Instant now) {
        if (status != Status.ACCEPTED && status != Status.ARRIVED) {
            throw DeliveryProblem.invalid("La course a commencé : terminez-la ou contactez Izimboa.");
        }
        driverId = null;
        acceptedAt = null;
        arrivedAt = null;
        status = Status.REQUESTED;
        searchingSince = now;
        updatedAt = now;
    }

    void rate(int stars, String comment, Instant now) {
        if (status != Status.COMPLETED) throw DeliveryProblem.invalid("Notez la course une fois terminée.");
        if (this.stars != null) throw DeliveryProblem.invalid("Vous avez déjà noté cette course.");
        if (stars < 1 || stars > 5) throw DeliveryProblem.invalid("La note va de 1 à 5 étoiles.");
        this.stars = (short) stars;
        this.ratingComment = comment;
        this.updatedAt = now;
    }

    private void cancel(String by, String reason, Instant now) {
        cancelledBy = by;
        cancelReason = reason;
        end(Status.CANCELLED, now);
    }

    private void end(Status last, Instant now) {
        status = last;
        endedAt = now;
        updatedAt = now;
    }

    private void expect(Status wanted, String message) {
        if (status != wanted) throw Texts.conflict("ride-invalid-step", message);
    }

    UUID id() { return id; }
    String reference() { return reference; }
    UUID clientId() { return clientId; }
    String clientName() { return clientName; }
    String clientPhone() { return clientPhone; }
    Category category() { return category; }
    Status status() { return status; }
    Place pickup() { return new Place(pickupLat, pickupLng, pickupAddress); }
    Place dropoff() { return new Place(dropoffLat, dropoffLng, dropoffAddress); }
    String note() { return note; }
    int distanceMeters() { return distanceMeters; }
    long priceXaf() { return priceXaf; }
    long driverEarningXaf() { return driverEarningXaf; }
    UUID driverId() { return driverId; }
    String startCode() { return startCode; }
    Instant searchingSince() { return searchingSince; }
    Instant arrivedAt() { return arrivedAt; }
    Instant startedAt() { return startedAt; }
    Instant endedAt() { return endedAt; }
    String cancelledBy() { return cancelledBy; }
    String cancelReason() { return cancelReason; }
    Integer stars() { return stars == null ? null : stars.intValue(); }
    String ratingComment() { return ratingComment; }
    Instant createdAt() { return createdAt; }
}
