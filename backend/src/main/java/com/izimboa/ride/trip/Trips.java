package com.izimboa.ride.trip;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.Phones;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.DeliveryProperties;
import com.izimboa.delivery.geo.GeoPoint;
import com.izimboa.delivery.geo.RouteDistance;
import com.izimboa.ride.Category;
import com.izimboa.ride.Texts;
import com.izimboa.ride.driver.RideDrivers;
import com.izimboa.ride.setup.RideSetup;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Trajets immédiats : prix, demande, suivi et étapes. */
@Service
class Trips {

    /** En dessous, ce n'est pas un trajet (même lieu deux fois). */
    private static final double MIN_TRIP_METERS = 100;

    private final RideRepository rides;
    private final RideSetup setup;
    private final RideDrivers drivers;
    private final CourierFleet fleet;
    private final RouteDistance distances;
    private final DeliveryProperties areas;
    private final Clock clock;

    Trips(RideRepository rides, RideSetup setup, RideDrivers drivers, CourierFleet fleet, RouteDistance distances,
          DeliveryProperties areas, Clock clock) {
        this.rides = rides;
        this.setup = setup;
        this.drivers = drivers;
        this.fleet = fleet;
        this.distances = distances;
        this.areas = areas;
        this.clock = clock;
    }

    // ---- Prix ----

    record Option(Category category, long priceXaf) {}

    record Quote(int distanceMeters, List<Option> options) {}

    @Transactional(readOnly = true)
    Quote quote(CurrentUser userOrNull, GeoPoint from, GeoPoint to) {
        if (!setup.ridesOpenFor(userOrNull)) throw Texts.closed();
        int meters = distance(from, to);
        return new Quote(meters, Arrays.stream(Category.values())
                .flatMap(c -> setup.price(c, meters).map(p -> new Option(c, p.priceXaf())).stream()).toList());
    }

    private int distance(GeoPoint from, GeoPoint to) {
        var area = areas.areaOf(from.lat(), from.lng());
        if (area.isEmpty() || !area.get().contains(to.lat(), to.lng())) {
            throw DeliveryProblem.invalid("Départ et arrivée doivent être dans la même ville : "
                    + String.join(" ou ", areas.serviceAreas().stream().map(DeliveryProperties.Area::name).toList()) + ".");
        }
        if (from.straightLineMetersTo(to) < MIN_TRIP_METERS) throw DeliveryProblem.invalid("Le départ et l'arrivée sont au même endroit.");
        return distances.meters(from, to);
    }

    // ---- Client ----

    /** {@code expectedPriceXaf} : prix montré au client ; s'il a changé entre-temps, on le lui redemande. */
    record NewRide(Category category, GeoPoint pickup, String pickupAddress, GeoPoint dropoff, String dropoffAddress,
                   String note, String name, String phone, Long expectedPriceXaf) {}

    @Transactional
    ClientRide request(NewRide in, String idempotencyKey, CurrentUser client) {
        if (idempotencyKey != null) {
            var again = rides.findByClientIdAndIdempotencyKey(client.id(), idempotencyKey);
            if (again.isPresent()) return forClient(again.get());
        }
        if (!setup.ridesOpenFor(client)) throw Texts.closed();
        if (rides.findFirstByClientIdAndStatusIn(client.id(), Ride.ACTIVE).isPresent()) throw alreadyRiding();
        String phone = Phones.normalize(client.phone() != null ? client.phone() : in.phone())
                .orElseThrow(() -> DeliveryProblem.invalid("Indiquez un numéro de téléphone où le chauffeur peut vous joindre."));
        int meters = distance(in.pickup(), in.dropoff());
        var price = setup.price(in.category(), meters)
                .orElseThrow(() -> DeliveryProblem.invalid("Cette catégorie de véhicule n'est pas proposée."));
        if (in.expectedPriceXaf() != null && in.expectedPriceXaf() != price.priceXaf()) {
            throw Texts.conflict("ride-price-changed", "Le prix a changé : " + price.priceXaf() + " FCFA. Vérifiez puis confirmez.");
        }
        String name = Texts.clean(in.name() != null ? in.name() : client.name(), 120);
        try {
            return forClient(rides.saveAndFlush(Ride.request(new Ride.Client(client.id(), name, phone), idempotencyKey, in.category(),
                    new Ride.Place(in.pickup().lat(), in.pickup().lng(), Texts.required(in.pickupAddress(), 300, "Indiquez le lieu de départ.")),
                    new Ride.Place(in.dropoff().lat(), in.dropoff().lng(), Texts.required(in.dropoffAddress(), 300, "Indiquez le lieu d'arrivée.")),
                    Texts.clean(in.note(), 300), meters, price, clock.instant())));
        } catch (DataIntegrityViolationException e) {
            throw alreadyRiding(); // deux demandes au même instant : la base n'en garde qu'une
        }
    }

    private static DeliveryProblem alreadyRiding() {
        return Texts.conflict("ride-already-active", "Vous avez déjà une course en cours.");
    }

    @Transactional(readOnly = true)
    List<ClientRide> mine(CurrentUser client) {
        return rides.findTop50ByClientIdOrderByCreatedAtDesc(client.id()).stream().map(this::forClient).toList();
    }

    @Transactional(readOnly = true)
    ClientRide get(UUID id, CurrentUser client) {
        return forClient(ofClient(id, client));
    }

    @Transactional
    ClientRide cancel(UUID id, String reason, CurrentUser client) {
        var r = ofClient(id, client);
        r.cancelByClient(Texts.clean(reason, 300), clock.instant());
        return forClient(rides.saveAndFlush(r));
    }

    @Transactional
    ClientRide rate(UUID id, int stars, String comment, CurrentUser client) {
        var r = ofClient(id, client);
        r.rate(stars, Texts.clean(comment, 500), clock.instant());
        return forClient(r);
    }

    /** Position du chauffeur, seulement pendant la course. */
    @Transactional(readOnly = true)
    Optional<CourierFleet.Position> driverPosition(UUID id, CurrentUser client) {
        var r = ofClient(id, client);
        return Ride.WITH_DRIVER.contains(r.status()) ? fleet.livePosition(r.driverId()) : Optional.empty();
    }

    // ---- Chauffeur ----

    @Transactional(readOnly = true)
    Optional<DriverRide> current(UUID driverId) {
        return rides.findFirstByDriverIdAndStatusIn(driverId, Ride.WITH_DRIVER).map(Trips::forDriver);
    }

    @Transactional
    DriverRide arrived(UUID id, UUID driverId) {
        return step(id, driverId, r -> r.arrived(clock.instant()));
    }

    /** Un code faux est compté même si la réponse est une erreur : d'où l'absence d'annulation. */
    @Transactional(noRollbackFor = DeliveryProblem.class)
    DriverRide start(UUID id, String code, UUID driverId) {
        return step(id, driverId, r -> {
            if (!r.start(code == null ? "" : code.strip(), clock.instant())) {
                throw DeliveryProblem.invalid(r.codeAttemptsLeft() > 0
                        ? "Code incorrect. Essais restants : " + r.codeAttemptsLeft() + "."
                        : "Trop de codes incorrects : contactez Izimboa.");
            }
        });
    }

    @Transactional
    DriverRide complete(UUID id, UUID driverId) {
        return step(id, driverId, r -> r.complete(clock.instant()));
    }

    /** Client absent : la course est annulée. Sinon le chauffeur renonce et on en cherche un autre. */
    @Transactional
    void driverCancel(UUID id, boolean clientAbsent, UUID driverId) {
        var r = ofDriver(id, driverId);
        if (clientAbsent) r.clientAbsent(clock.instant());
        else r.driverGivesUp(clock.instant());
    }

    private DriverRide step(UUID id, UUID driverId, Consumer<Ride> action) {
        var r = ofDriver(id, driverId);
        action.accept(r);
        return forDriver(r);
    }

    // ---- Équipe ----

    @Transactional(readOnly = true)
    List<StaffRide> latest() {
        return rides.findTop200ByOrderByCreatedAtDesc().stream().map(this::forStaff).toList();
    }

    @Transactional
    StaffRide staffCancel(UUID id, String reason) {
        var r = rides.findById(id).orElseThrow(Trips::notFound);
        r.cancelByStaff(Texts.required(reason, 300, "Indiquez le motif : il sera montré au client."), clock.instant());
        return forStaff(r);
    }

    // ---- Vues ----

    record DriverCard(String name, String phone, String vehicle, String color, String plate, Double rating) {}

    /** {@code startCode} : à donner au chauffeur en montant ; absent une fois la course commencée. */
    record ClientRide(UUID id, String reference, Category category, Ride.Status status, Ride.Place pickup, Ride.Place dropoff,
                      String note, int distanceMeters, long priceXaf, String startCode, DriverCard driver, boolean canCancel,
                      String cancelledBy, String cancelReason, Integer stars, Instant createdAt, Instant arrivedAt,
                      Instant startedAt, Instant endedAt) {}

    record DriverRide(UUID id, String reference, Category category, Ride.Status status, Ride.Place pickup, Ride.Place dropoff,
                      String note, int distanceMeters, long priceXaf, long driverEarningXaf, String clientName,
                      String clientPhone, Instant arrivedAt) {}

    record StaffRide(UUID id, String reference, Category category, Ride.Status status, String pickupAddress,
                     String dropoffAddress, int distanceMeters, long priceXaf, long driverEarningXaf, String clientName,
                     String clientPhone, UUID driverId, String driverName, String driverPhone, String plate, String cancelledBy,
                     String cancelReason, Integer stars, String ratingComment, Instant createdAt, Instant startedAt,
                     Instant endedAt) {}

    private ClientRide forClient(Ride r) {
        boolean active = Ride.WITH_DRIVER.contains(r.status());
        var driver = r.driverId() == null ? null : drivers.card(r.driverId()).map(c -> new DriverCard(c.name(),
                active ? c.phone() : null, c.vehicle(), c.color(), c.plate(), rides.averageStars(r.driverId()))).orElse(null);
        boolean before = r.status() == Ride.Status.REQUESTED || r.status() == Ride.Status.ACCEPTED || r.status() == Ride.Status.ARRIVED;
        return new ClientRide(r.id(), r.reference(), r.category(), r.status(), r.pickup(), r.dropoff(), r.note(),
                r.distanceMeters(), r.priceXaf(), before ? r.startCode() : null, driver, before, r.cancelledBy(),
                r.cancelReason(), r.stars(), r.createdAt(), r.arrivedAt(), r.startedAt(), r.endedAt());
    }

    private static DriverRide forDriver(Ride r) {
        boolean active = Ride.WITH_DRIVER.contains(r.status());
        return new DriverRide(r.id(), r.reference(), r.category(), r.status(), r.pickup(), r.dropoff(), r.note(),
                r.distanceMeters(), r.priceXaf(), r.driverEarningXaf(), r.clientName(), active ? r.clientPhone() : null, r.arrivedAt());
    }

    private StaffRide forStaff(Ride r) {
        var d = r.driverId() == null ? null : drivers.card(r.driverId()).orElse(null);
        return new StaffRide(r.id(), r.reference(), r.category(), r.status(), r.pickup().address(), r.dropoff().address(),
                r.distanceMeters(), r.priceXaf(), r.driverEarningXaf(), r.clientName(), r.clientPhone(), r.driverId(),
                d == null ? null : d.name(), d == null ? null : d.phone(), d == null ? null : d.plate(), r.cancelledBy(),
                r.cancelReason(), r.stars(), r.ratingComment(), r.createdAt(), r.startedAt(), r.endedAt());
    }

    private Ride ofClient(UUID id, CurrentUser client) {
        return rides.findById(id).filter(r -> r.clientId().equals(client.id())).orElseThrow(Trips::notFound);
    }

    private Ride ofDriver(UUID id, UUID driverId) {
        return rides.findById(id).filter(r -> driverId.equals(r.driverId())).orElseThrow(Trips::notFound);
    }

    private static DeliveryProblem notFound() { return Texts.notFound("Course introuvable."); }
}
