package com.izimboa.ride.rental;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.Phones;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.ride.Texts;
import com.izimboa.ride.setup.RideSetup;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Demandes de location. L'équipe confirme le prix, la caution et les conditions ; le client accepte dans l'application.
 * On connaît toujours la personne qui conduit : le chauffeur proposé, ou celle qu'indique le client.
 */
@Service
class Rentals {

    /** Demandes sans réponse gardées par client : évite les envois en série. */
    private static final int MAX_WAITING = 5;

    private final RentalRepository rentals;
    private final RentalVehicleRepository vehicles;
    private final RentalCatalog catalog;
    private final RideSetup setup;
    private final TeamMail mail;
    private final Clock clock;

    Rentals(RentalRepository rentals, RentalVehicleRepository vehicles, RentalCatalog catalog, RideSetup setup, TeamMail mail, Clock clock) {
        this.rentals = rentals;
        this.vehicles = vehicles;
        this.catalog = catalog;
        this.setup = setup;
        this.mail = mail;
        this.clock = clock;
    }

    /** {@code vehicleId} null : le client décrit son besoin dans {@code note}. */
    record NewRental(UUID vehicleId, RentalUnit unit, Integer quantity, Instant startAt, boolean withDriver, String driverName,
                     String driverPermit, String pickupAddress, String note, String name, String phone) {}

    /** {@code drivenBy} : téléphone du chauffeur visible seulement une fois la location acceptée. */
    record RentalView(UUID id, String reference, UUID vehicleId, String vehicleName, RentalUnit unit, int quantity,
                      Instant startAt, Instant endAt, boolean withDriver, Rental.DrivenBy drivenBy, String pickupAddress, String note,
                      Long estimateXaf, Rental.Status status, Long priceXaf, Long depositXaf, String conditions, String reason,
                      Instant createdAt) {}

    record StaffRental(RentalView rental, String clientName, String clientPhone, String ownerName, String ownerPhone) {}

    Rental.Period period(RentalUnit unit, Integer quantity, Instant start) {
        if (unit == null || quantity == null || start == null) throw DeliveryProblem.invalid("Indiquez la date de début et la durée.");
        if (quantity < 1 || quantity > unit.max) throw DeliveryProblem.invalid("Durée invalide.");
        // Une heure de tolérance : le temps de remplir le formulaire.
        if (start.isBefore(clock.instant().minus(Duration.ofHours(1)))) throw DeliveryProblem.invalid("La date de début est passée.");
        if (start.isAfter(clock.instant().plus(Duration.ofDays(366)))) throw DeliveryProblem.invalid("Réservez au plus un an à l'avance.");
        return new Rental.Period(unit, quantity, start);
    }

    @Transactional
    RentalView request(NewRental in, String idempotencyKey, CurrentUser client) {
        if (idempotencyKey != null) {
            var again = rentals.findByClientIdAndIdempotencyKey(client.id(), idempotencyKey);
            if (again.isPresent()) return view(again.get());
        }
        if (!setup.rentalsOpenFor(client)) throw Texts.closed();
        if (rentals.countByClientIdAndStatus(client.id(), Rental.Status.REQUESTED) >= MAX_WAITING) {
            throw DeliveryProblem.invalid("Vous avez déjà " + MAX_WAITING + " demandes en attente. Izimboa vous répond bientôt.");
        }
        var period = period(in.unit(), in.quantity(), in.startAt());
        String phone = Phones.normalize(client.phone() != null ? client.phone() : in.phone())
                .orElseThrow(() -> DeliveryProblem.invalid("Indiquez votre numéro de téléphone."));
        RentalVehicle vehicle = null;
        if (in.vehicleId() != null) {
            vehicle = catalog.load(in.vehicleId());
            if (!vehicle.visible() || !catalog.free(List.of(vehicle), period.start(), period.end(), null).contains(vehicle.id())) {
                throw Texts.conflict("rental-vehicle-unavailable", "Ce véhicule n'est pas libre sur toute cette période.");
            }
            if (!vehicle.allows(in.withDriver())) {
                throw DeliveryProblem.invalid(in.withDriver() ? "Ce véhicule se loue sans chauffeur." : "Ce véhicule se loue avec chauffeur.");
            }
        } else if (Texts.clean(in.note(), 500) == null) {
            throw DeliveryProblem.invalid("Décrivez le véhicule dont vous avez besoin.");
        }
        Rental.DrivenBy drivenBy = in.withDriver() ? null : new Rental.DrivenBy(
                Texts.required(in.driverName(), 120, "Indiquez le nom de la personne qui conduira."),
                Texts.required(in.driverPermit(), 60, "Indiquez le numéro de son permis de conduire."), null);
        var r = rentals.saveAndFlush(Rental.request(
                new Rental.Client(client.id(), Texts.clean(in.name() != null ? in.name() : client.name(), 120), phone), idempotencyKey,
                vehicle, period, in.withDriver(), drivenBy, Texts.required(in.pickupAddress(), 300, "Indiquez où récupérer le véhicule."),
                Texts.clean(in.note(), 500), clock.instant()));
        mail.rental("Nouvelle demande de location", r);
        return view(r);
    }

    @Transactional(readOnly = true)
    List<RentalView> mine(CurrentUser client) {
        return rentals.findTop50ByClientIdOrderByCreatedAtDesc(client.id()).stream().map(Rentals::view).toList();
    }

    @Transactional(readOnly = true)
    RentalView get(UUID id, CurrentUser client) {
        return view(ofClient(id, client));
    }

    @Transactional
    RentalView accept(UUID id, CurrentUser client) {
        var r = ofClient(id, client);
        r.accept(clock.instant());
        mail.rental("Location acceptée par le client", r);
        return view(r);
    }

    @Transactional
    RentalView cancel(UUID id, CurrentUser client) {
        var r = ofClient(id, client);
        r.cancel(clock.instant());
        mail.rental("Demande annulée par le client", r);
        return view(r);
    }

    // ---- Équipe ----

    @Transactional(readOnly = true)
    List<StaffRental> latest() {
        return rentals.findTop200ByOrderByCreatedAtDesc().stream().map(this::staff).toList();
    }

    /** {@code vehicleId} null : garder celui que le client a choisi. */
    record Proposal(UUID vehicleId, Long priceXaf, Long depositXaf, String conditions, String driverName, String driverPermit,
                    String driverPhone) {}

    @Transactional
    StaffRental propose(UUID id, Proposal in, CurrentUser staff) {
        var r = load(id);
        UUID vehicleId = in.vehicleId() != null ? in.vehicleId() : r.vehicleId();
        if (vehicleId == null) throw DeliveryProblem.invalid("Choisissez le véhicule à proposer.");
        if (in.priceXaf() == null || in.priceXaf() <= 0) throw DeliveryProblem.invalid("Indiquez le prix total.");
        if (in.depositXaf() != null && in.depositXaf() < 0) throw DeliveryProblem.invalid("Caution invalide.");
        var vehicle = vehicles.findLocked(vehicleId).orElseThrow(() -> Texts.notFound("Véhicule introuvable."));
        if (vehicle.status() != RentalVehicle.Status.APPROVED) throw DeliveryProblem.invalid("Ce véhicule n'est pas encore vérifié.");
        if (!catalog.free(List.of(vehicle), r.startAt(), r.endAt(), r.id()).contains(vehicle.id())) {
            throw Texts.conflict("rental-vehicle-unavailable", "Ce véhicule n'est pas libre sur toute cette période.");
        }
        if (!vehicle.allows(r.withDriver())) throw DeliveryProblem.invalid("Le choix du chauffeur ne convient pas à ce véhicule.");
        Rental.DrivenBy driver = r.withDriver() ? new Rental.DrivenBy(
                Texts.required(in.driverName(), 120, "Indiquez le nom du chauffeur."),
                Texts.required(in.driverPermit(), 60, "Indiquez le numéro de permis du chauffeur."),
                Phones.normalize(in.driverPhone()).orElseThrow(() -> DeliveryProblem.invalid("Téléphone du chauffeur invalide."))) : null;
        r.propose(vehicle, in.priceXaf(), in.depositXaf(), Texts.clean(in.conditions(), 1000), driver, staff.id(), clock.instant());
        return staff(r);
    }

    @Transactional
    StaffRental decline(UUID id, String reason, CurrentUser staff) {
        var r = load(id);
        r.decline(Texts.required(reason, 300, "Indiquez le motif : il sera montré au client."), staff.id(), clock.instant());
        return staff(r);
    }

    @Transactional
    StaffRental complete(UUID id, CurrentUser staff) {
        var r = load(id);
        r.complete(staff.id(), clock.instant());
        return staff(r);
    }

    private Rental load(UUID id) {
        return rentals.findById(id).orElseThrow(() -> Texts.notFound("Demande introuvable."));
    }

    private Rental ofClient(UUID id, CurrentUser client) {
        return rentals.findById(id).filter(r -> r.clientId().equals(client.id())).orElseThrow(() -> Texts.notFound("Demande introuvable."));
    }

    private static RentalView view(Rental r) {
        var d = r.drivenBy();
        if (d != null && r.status() != Rental.Status.ACCEPTED) d = new Rental.DrivenBy(d.name(), r.withDriver() ? null : d.permit(), null);
        else if (d != null && r.withDriver()) d = new Rental.DrivenBy(d.name(), null, d.phone());
        return full(r, d);
    }

    private static RentalView full(Rental r, Rental.DrivenBy d) {
        return new RentalView(r.id(), r.reference(), r.vehicleId(), r.vehicleName(), r.unit(), r.quantity(), r.startAt(), r.endAt(),
                r.withDriver(), d, r.pickupAddress(), r.note(), r.estimateXaf(), r.status(), r.priceXaf(), r.depositXaf(),
                r.conditions(), r.reason(), r.createdAt());
    }

    private StaffRental staff(Rental r) {
        var v = r.vehicleId() == null ? null : vehicles.findById(r.vehicleId()).orElse(null);
        return new StaffRental(full(r, r.drivenBy()), r.clientName(), r.clientPhone(), v == null ? null : v.ownerName(),
                v == null ? null : v.ownerPhone());
    }
}
