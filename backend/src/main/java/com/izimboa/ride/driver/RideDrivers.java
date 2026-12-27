package com.izimboa.ride.driver;

import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.ride.Category;
import com.izimboa.ride.Texts;
import com.izimboa.ride.setup.RideSetup;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Qui conduit : un livreur dont l'identité est validée, qui a fourni permis, carte grise, assurance et photos du
 * véhicule, et que l'équipe a autorisé. Un document remplacé ou expiré arrête les courses jusqu'à vérification.
 */
@Service
public class RideDrivers {

    private final RideDriverRepository drivers;
    private final CourierFleet fleet;
    private final RideSetup setup;
    private final Clock clock;

    RideDrivers(RideDriverRepository drivers, CourierFleet fleet, RideSetup setup, Clock clock) {
        this.drivers = drivers;
        this.fleet = fleet;
        this.setup = setup;
        this.clock = clock;
    }

    /** Ce que le client voit de la personne qui vient le chercher. */
    public record Card(UUID id, String name, String phone, Category category, String vehicle, String color, String plate) {}

    /** Livreurs autorisés pour cette catégorie (les documents se vérifient ensuite, livreur par livreur). */
    @Transactional(readOnly = true)
    public Set<UUID> approved(Category category) {
        return drivers.findByCategoryAndStatus(category, RideDriver.Status.APPROVED).stream()
                .map(RideDriver::userId).collect(Collectors.toSet());
    }

    /** Peut-il prendre une course maintenant : autorisé, identité et documents valables et vérifiés ? */
    @Transactional(readOnly = true)
    public boolean canDrive(UUID userId) {
        return drivers.findById(userId).filter(d -> d.status() == RideDriver.Status.APPROVED).isPresent()
                && fleet.canCarryPeople(userId, true);
    }

    @Transactional(readOnly = true)
    public Optional<Card> card(UUID userId) {
        return drivers.findById(userId).map(d -> {
            var who = fleet.identity(userId);
            return new Card(userId, who.map(CourierFleet.Identity::name).orElse(null),
                    who.map(CourierFleet.Identity::phone).orElse(null), d.category(), d.vehicle(), d.color(), d.plate());
        });
    }

    // ---- Côté chauffeur (Izimboa Pro) ----

    /**
     * {@code available} : Course est proposé aux livreurs (service ouvert). {@code status} : NONE tant que la demande
     * n'est pas envoyée. {@code documentsReady} : tout est fourni, la demande peut partir. {@code canDrive} : il reçoit
     * des courses.
     */
    record MyDriverView(boolean available, String status, String reason, Category category, String vehicle, String color,
                        String plate, boolean documentsReady, boolean canDrive, List<Category> categories) {}

    @Transactional(readOnly = true)
    MyDriverView mine(CurrentUser user) {
        var d = drivers.findById(user.id()).orElse(null);
        // Une demande déjà faite reste visible, même si le service est refermé.
        boolean available = setup.driversOpenFor(user) || d != null;
        if (d == null) {
            return new MyDriverView(available, "NONE", null, null, null, null, null,
                    fleet.canCarryPeople(user.id(), false), false, List.of(Category.values()));
        }
        return new MyDriverView(available, d.status().name(), d.reason(), d.category(), d.vehicle(), d.color(), d.plate(),
                fleet.canCarryPeople(user.id(), false), canDrive(user.id()), List.of(Category.values()));
    }

    @Transactional
    MyDriverView submit(CurrentUser user, Category category, String vehicle, String color, String plate) {
        if (!mine(user).available()) throw Texts.closed();
        if (category == null) throw DeliveryProblem.invalid("Choisissez moto ou voiture.");
        String v = Texts.required(vehicle, 80, "Indiquez la marque et le modèle du véhicule.");
        String c = Texts.required(color, 30, "Indiquez la couleur du véhicule.");
        String p = Texts.required(plate, 20, "Indiquez la plaque d'immatriculation.").toUpperCase(Locale.ROOT);
        if (!fleet.canCarryPeople(user.id(), false)) {
            throw Texts.conflict("ride-documents-missing", "Complétez d'abord votre identité et vos documents de conducteur.");
        }
        var d = drivers.findById(user.id()).orElseGet(() -> new RideDriver(user.id()));
        if (d.status() == RideDriver.Status.SUSPENDED) {
            throw Texts.conflict("ride-driver-suspended", "Vos courses sont suspendues : contactez Izimboa.");
        }
        d.submit(category, v, c, p, clock.instant());
        drivers.saveAndFlush(d);
        return mine(user);
    }

    // ---- Côté équipe ----

    /** {@code documentsReviewed} false : au moins un document reste à vérifier, manque ou a expiré. */
    record DriverRow(UUID userId, String name, String phone, Category category, String vehicle, String color, String plate,
                     String status, String reason, Instant submittedAt, boolean documentsReady, boolean documentsReviewed,
                     boolean plateUsedTwice) {}

    @Transactional(readOnly = true)
    List<DriverRow> list() {
        return drivers.findTop200ByOrderByUpdatedAtDesc().stream().map(this::row).toList();
    }

    @Transactional
    DriverRow approve(UUID userId, CurrentUser staff) {
        var d = load(userId);
        if (!fleet.canCarryPeople(userId, false)) {
            throw DeliveryProblem.invalid("Dossier incomplet : identité validée et documents valables obligatoires.");
        }
        fleet.rideDocumentsReviewed(userId);
        if (!fleet.canCarryPeople(userId, true)) {
            throw DeliveryProblem.invalid("Vérifiez d'abord l'identité de ce livreur dans son dossier.");
        }
        d.decide(RideDriver.Status.APPROVED, null, staff.id(), clock.instant());
        return row(d);
    }

    @Transactional
    DriverRow refuse(UUID userId, boolean suspend, String reason, CurrentUser staff) {
        var d = load(userId);
        String why = Texts.required(reason, 300, "Indiquez le motif : il sera montré au chauffeur.");
        d.decide(suspend ? RideDriver.Status.SUSPENDED : RideDriver.Status.REFUSED, why, staff.id(), clock.instant());
        return row(d);
    }

    private RideDriver load(UUID userId) {
        return drivers.findById(userId).orElseThrow(() -> Texts.notFound("Chauffeur introuvable."));
    }

    private DriverRow row(RideDriver d) {
        var who = fleet.identity(d.userId());
        return new DriverRow(d.userId(), who.map(CourierFleet.Identity::name).orElse(null),
                who.map(CourierFleet.Identity::phone).orElse(null), d.category(), d.vehicle(), d.color(), d.plate(),
                d.status().name(), d.reason(), d.submittedAt(), fleet.canCarryPeople(d.userId(), false),
                fleet.canCarryPeople(d.userId(), true), drivers.existsByPlateAndUserIdNot(d.plate(), d.userId()));
    }
}
