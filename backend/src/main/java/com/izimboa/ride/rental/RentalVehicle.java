package com.izimboa.ride.rental;

import com.izimboa.ride.Texts;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Un véhicule à louer : celui d'un partenaire, ou d'un particulier qui le prête pendant une période. */
@Entity
@Table(name = "rental_vehicle", schema = "ride")
class RentalVehicle {

    enum DriverOption { OPTIONAL, REQUIRED, NEVER }

    /** DRAFT : le propriétaire n'a pas tout envoyé ; PENDING : à vérifier ; APPROVED : visible ; REFUSED : à corriger. */
    enum Status { DRAFT, PENDING, APPROVED, REFUSED }

    /** Prix en FCFA ; null = sur devis. {@code driver*} : supplément pour le chauffeur. */
    record Prices(Long hour, Long day, Long month, Long driverHour, Long driverDay, Long driverMonth) {}

    record Sheet(String name, String description, String city, Integer seats, String category, Integer year,
                 String transmission, Boolean airConditioning, String plate, int units, DriverOption driverOption) {}

    record Owner(UUID id, String name, String phone) {}

    @Id private UUID id;
    @Column(name = "owner_id") private UUID ownerId;
    @Column(name = "owner_name", length = 120) private String ownerName;
    @Column(name = "owner_phone", length = 20) private String ownerPhone;
    @Column(nullable = false, length = 80) private String name;
    @Column(length = 500) private String description;
    @Column(nullable = false, length = 60) private String city;
    @Column private Short seats;
    @Column(length = 10) private String category;
    @Column private Short year;
    @Column(length = 10) private String transmission;
    @Column(name = "air_conditioning") private Boolean airConditioning;
    @Column(length = 20) private String plate;
    @Column(nullable = false) private int units;
    @Enumerated(EnumType.STRING) @Column(name = "driver_option", nullable = false, length = 10) private DriverOption driverOption;
    @Column(name = "hour_price_xaf") private Long hourPriceXaf;
    @Column(name = "day_price_xaf") private Long dayPriceXaf;
    @Column(name = "month_price_xaf") private Long monthPriceXaf;
    @Column(name = "driver_hour_xaf") private Long driverHourXaf;
    @Column(name = "driver_day_xaf") private Long driverDayXaf;
    @Column(name = "driver_month_xaf") private Long driverMonthXaf;
    @Column(name = "available_from") private LocalDate availableFrom;
    @Column(name = "available_to") private LocalDate availableTo;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Status status;
    @Column(length = 300) private String reason;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected RentalVehicle() {}

    /** {@code owner} null : véhicule saisi par l'équipe, visible tout de suite. */
    RentalVehicle(Owner owner, Instant now) {
        this.id = UUID.randomUUID();
        if (owner != null) {
            this.ownerId = owner.id();
            this.ownerName = owner.name();
            this.ownerPhone = owner.phone();
        }
        this.status = owner == null ? Status.APPROVED : Status.DRAFT;
        this.active = true;
        this.createdAt = now;
    }

    void describe(Sheet s, Prices p, LocalDate from, LocalDate to, boolean active, Instant now) {
        this.name = s.name();
        this.description = s.description();
        this.city = s.city();
        this.seats = s.seats() == null ? null : s.seats().shortValue();
        this.category = s.category();
        this.year = s.year() == null ? null : s.year().shortValue();
        this.transmission = s.transmission();
        this.airConditioning = s.airConditioning();
        this.plate = s.plate();
        this.units = s.units();
        this.driverOption = s.driverOption();
        this.hourPriceXaf = p.hour();
        this.dayPriceXaf = p.day();
        this.monthPriceXaf = p.month();
        this.driverHourXaf = p.driverHour();
        this.driverDayXaf = p.driverDay();
        this.driverMonthXaf = p.driverMonth();
        this.availableFrom = from;
        this.availableTo = to;
        this.active = active;
        this.updatedAt = now;
    }

    Sheet sheet() {
        return new Sheet(name, description, city, seats == null ? null : seats.intValue(), category,
                year == null ? null : year.intValue(), transmission, airConditioning, plate, units, driverOption);
    }

    Prices prices() {
        return new Prices(hourPriceXaf, dayPriceXaf, monthPriceXaf, driverHourXaf, driverDayXaf, driverMonthXaf);
    }

    void status(Status status, String reason, Instant now) {
        this.status = status;
        this.reason = reason;
        this.updatedAt = now;
    }

    boolean visible() { return status == Status.APPROVED && active; }

    /** La période demandée tient-elle dans celle que propose le propriétaire ? */
    boolean offeredFor(Instant start, Instant end) {
        LocalDate first = LocalDate.ofInstant(start, Texts.ZONE);
        LocalDate last = LocalDate.ofInstant(end.minusSeconds(1), Texts.ZONE);
        return (availableFrom == null || !first.isBefore(availableFrom)) && (availableTo == null || !last.isAfter(availableTo));
    }

    /** Prix calculé, ou null si une partie est sur devis. */
    Long estimate(RentalUnit unit, int quantity, boolean withDriver) {
        Long base = switch (unit) { case HOUR -> hourPriceXaf; case DAY -> dayPriceXaf; case MONTH -> monthPriceXaf; };
        Long driver = switch (unit) { case HOUR -> driverHourXaf; case DAY -> driverDayXaf; case MONTH -> driverMonthXaf; };
        if (base == null || withDriver && driver == null) return null;
        return (base + (withDriver ? driver : 0)) * quantity;
    }

    boolean allows(boolean withDriver) {
        return driverOption == DriverOption.OPTIONAL || withDriver == (driverOption == DriverOption.REQUIRED);
    }

    UUID id() { return id; }
    UUID ownerId() { return ownerId; }
    String ownerName() { return ownerName; }
    String ownerPhone() { return ownerPhone; }
    LocalDate availableFrom() { return availableFrom; }
    LocalDate availableTo() { return availableTo; }
    Status status() { return status; }
    String reason() { return reason; }
    boolean active() { return active; }
}
