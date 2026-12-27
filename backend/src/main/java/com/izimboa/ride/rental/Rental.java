package com.izimboa.ride.rental;

import com.izimboa.ride.Texts;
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

/** Une demande de location : le client choisit une voiture ou décrit son besoin, l'équipe propose, le client accepte. */
@Entity
@Table(name = "rental", schema = "ride")
class Rental {

    enum Status { REQUESTED, PROPOSED, ACCEPTED, COMPLETED, DECLINED, CANCELLED }

    /** Le véhicule est retenu pour cette période. */
    static final Set<Status> HOLDING = EnumSet.of(Status.PROPOSED, Status.ACCEPTED);

    /** La personne qui conduira. */
    record DrivenBy(String name, String permit, String phone) {}

    @Id private UUID id;
    @Column(nullable = false, length = 12) private String reference;
    @Column(name = "client_id", nullable = false) private UUID clientId;
    @Column(name = "client_name", length = 120) private String clientName;
    @Column(name = "client_phone", nullable = false, length = 20) private String clientPhone;
    @Column(name = "idempotency_key", length = 80) private String idempotencyKey;
    @Column(name = "vehicle_id") private UUID vehicleId;
    @Column(name = "vehicle_name", length = 80) private String vehicleName;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 5) private RentalUnit unit;
    @Column(nullable = false) private int quantity;
    @Column(name = "start_at", nullable = false) private Instant startAt;
    @Column(name = "end_at", nullable = false) private Instant endAt;
    @Column(name = "with_driver", nullable = false) private boolean withDriver;
    @Column(name = "driver_name", length = 120) private String driverName;
    @Column(name = "driver_permit", length = 60) private String driverPermit;
    @Column(name = "driver_phone", length = 20) private String driverPhone;
    @Column(name = "pickup_address", nullable = false, length = 300) private String pickupAddress;
    @Column(length = 500) private String note;
    @Column(name = "estimate_xaf") private Long estimateXaf;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private Status status;
    @Column(name = "price_xaf") private Long priceXaf;
    @Column(name = "deposit_xaf") private Long depositXaf;
    @Column(length = 1000) private String conditions;
    @Column(length = 300) private String reason;
    @Column(name = "handled_by") private UUID handledBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Rental() {}

    record Client(UUID id, String name, String phone) {}

    record Period(RentalUnit unit, int quantity, Instant start) {
        Instant end() { return unit.end(start, quantity); }
    }

    static Rental request(Client client, String idempotencyKey, RentalVehicle vehicleOrNull, Period period, boolean withDriver,
                          DrivenBy drivenBy, String pickupAddress, String note, Instant now) {
        var r = new Rental();
        r.id = UUID.randomUUID();
        r.reference = Texts.reference("LO-");
        r.clientId = client.id();
        r.clientName = client.name();
        r.clientPhone = client.phone();
        r.idempotencyKey = idempotencyKey;
        if (vehicleOrNull != null) {
            r.vehicleId = vehicleOrNull.id();
            r.vehicleName = vehicleOrNull.sheet().name();
            r.estimateXaf = vehicleOrNull.estimate(period.unit(), period.quantity(), withDriver);
        }
        r.unit = period.unit();
        r.quantity = period.quantity();
        r.startAt = period.start();
        r.endAt = period.end();
        r.withDriver = withDriver;
        r.drivenBy(drivenBy);
        r.pickupAddress = pickupAddress;
        r.note = note;
        r.status = Status.REQUESTED;
        r.createdAt = now;
        r.updatedAt = now;
        return r;
    }

    private void drivenBy(DrivenBy d) {
        if (d == null) return;
        driverName = d.name();
        driverPermit = d.permit();
        driverPhone = d.phone();
    }

    void propose(RentalVehicle vehicle, long price, Long deposit, String conditions, DrivenBy driverOrNull, UUID by, Instant now) {
        expect(EnumSet.of(Status.REQUESTED, Status.PROPOSED), "Cette demande est déjà conclue.");
        this.vehicleId = vehicle.id();
        this.vehicleName = vehicle.sheet().name();
        this.priceXaf = price;
        this.depositXaf = deposit;
        this.conditions = conditions;
        drivenBy(driverOrNull);
        move(Status.PROPOSED, now);
        this.handledBy = by;
    }

    void accept(Instant now) {
        expect(EnumSet.of(Status.PROPOSED), "Il n'y a pas de proposition à accepter.");
        move(Status.ACCEPTED, now);
    }

    void cancel(Instant now) {
        expect(EnumSet.of(Status.REQUESTED, Status.PROPOSED), "Location déjà conclue : contactez Izimboa pour la modifier.");
        move(Status.CANCELLED, now);
    }

    /** L'équipe ne peut pas y répondre, ou annule une location conclue. */
    void decline(String reason, UUID by, Instant now) {
        expect(EnumSet.of(Status.REQUESTED, Status.PROPOSED, Status.ACCEPTED), "Cette demande est déjà fermée.");
        this.reason = reason;
        this.handledBy = by;
        move(Status.DECLINED, now);
    }

    void complete(UUID by, Instant now) {
        expect(EnumSet.of(Status.ACCEPTED), "Le client n'a pas encore accepté.");
        this.handledBy = by;
        move(Status.COMPLETED, now);
    }

    private void move(Status next, Instant now) {
        status = next;
        updatedAt = now;
    }

    private void expect(Set<Status> wanted, String message) {
        if (!wanted.contains(status)) throw Texts.conflict("rental-invalid-step", message);
    }

    UUID id() { return id; }
    String reference() { return reference; }
    UUID clientId() { return clientId; }
    String clientName() { return clientName; }
    String clientPhone() { return clientPhone; }
    UUID vehicleId() { return vehicleId; }
    String vehicleName() { return vehicleName; }
    RentalUnit unit() { return unit; }
    int quantity() { return quantity; }
    Instant startAt() { return startAt; }
    Instant endAt() { return endAt; }
    boolean withDriver() { return withDriver; }
    DrivenBy drivenBy() { return driverName == null ? null : new DrivenBy(driverName, driverPermit, driverPhone); }
    String pickupAddress() { return pickupAddress; }
    String note() { return note; }
    Long estimateXaf() { return estimateXaf; }
    Status status() { return status; }
    Long priceXaf() { return priceXaf; }
    Long depositXaf() { return depositXaf; }
    String conditions() { return conditions; }
    String reason() { return reason; }
    Instant createdAt() { return createdAt; }
}
