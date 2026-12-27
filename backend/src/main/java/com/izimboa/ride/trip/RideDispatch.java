package com.izimboa.ride.trip;

import com.izimboa.delivery.CourierAlert;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.geo.GeoPoint;
import com.izimboa.ride.Category;
import com.izimboa.ride.Texts;
import com.izimboa.ride.driver.RideDrivers;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Chaque course est proposée au chauffeur libre le plus proche, dans la catégorie demandée ; sans réponse, au suivant. */
@Service
public class RideDispatch {

    private static final Logger log = LoggerFactory.getLogger(RideDispatch.class);

    private final RideRepository rides;
    private final RideOfferRepository offers;
    private final RideDrivers drivers;
    private final CourierFleet fleet;
    private final RideDispatchProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    RideDispatch(RideRepository rides, RideOfferRepository offers, RideDrivers drivers, CourierFleet fleet,
                 RideDispatchProperties properties, ApplicationEventPublisher events, Clock clock) {
        this.rides = rides;
        this.offers = offers;
        this.drivers = drivers;
        this.fleet = fleet;
        this.properties = properties;
        this.events = events;
        this.clock = clock;
    }

    /** Un tour de recherche. Retourne le nombre de propositions faites. */
    @Transactional
    public int runOnce() {
        Instant now = clock.instant();

        // 1. Propositions sans réponse, ou devenues inutiles (course annulée).
        for (var o : offers.findByStatus(RideOffer.Status.OFFERED)) {
            if (!now.isBefore(o.expiresAt())) o.close(RideOffer.Status.EXPIRED, now);
            else if (rides.findById(o.rideId()).filter(r -> r.status() == Ride.Status.REQUESTED).isEmpty()) {
                o.close(RideOffer.Status.CANCELLED, now);
            }
        }
        offers.flush();

        // 2. Courses en attente ; après la durée maximale, le client est prévenu que personne n'est libre.
        Set<UUID> ridesWithOffer = new HashSet<>();
        Set<UUID> unavailable = new HashSet<>(rides.driversIn(Ride.WITH_DRIVER));
        for (var o : offers.findByStatus(RideOffer.Status.OFFERED)) {
            ridesWithOffer.add(o.rideId());
            unavailable.add(o.driverId());
        }
        var waiting = rides.findByStatusOrderBySearchingSinceAsc(Ride.Status.REQUESTED).stream()
                .filter(r -> !ridesWithOffer.contains(r.id())).toList();
        if (waiting.isEmpty()) return 0;
        unavailable.addAll(fleet.occupiedByDeliveries());
        var free = fleet.online().stream().filter(c -> !unavailable.contains(c.courierId())).toList();
        Map<Category, Set<UUID>> approved = new EnumMap<>(Category.class);

        int made = 0;
        double maxMeters = properties.maxRadiusKm() * 1000;
        Set<UUID> taken = new HashSet<>();
        for (var ride : waiting) {
            if (ride.searchingSince().plusSeconds(properties.searchTimeoutSeconds()).isBefore(now)) {
                ride.noDriver(now);
                continue;
            }
            var pickup = new GeoPoint(ride.pickup().lat(), ride.pickup().lng());
            Set<UUID> had = Set.copyOf(offers.driversWhoHadIt(ride.id()));
            Set<UUID> allowed = approved.computeIfAbsent(ride.category(), drivers::approved);
            var best = free.stream()
                    .filter(c -> allowed.contains(c.courierId()) && !taken.contains(c.courierId()) && !had.contains(c.courierId())
                            && !c.courierId().equals(ride.clientId()))
                    .map(c -> new Candidate(c.courierId(), pickup.straightLineMetersTo(new GeoPoint(c.lat(), c.lng()))))
                    .filter(c -> c.meters() <= maxMeters)
                    .sorted(Comparator.comparingDouble(Candidate::meters))
                    .filter(c -> drivers.canDrive(c.driverId()))
                    .findFirst();
            if (best.isEmpty()) continue;
            var c = best.get();
            var offer = offers.save(new RideOffer(ride.id(), c.driverId(), (int) Math.round(c.meters()), now,
                    now.plusSeconds(properties.offerTimeoutSeconds())));
            events.publishEvent(new CourierAlert("ride", offer.id(), c.driverId(), properties.offerTimeoutSeconds()));
            taken.add(c.driverId());
            made++;
            log.info("Course {} proposée au chauffeur {} ({} m)", ride.reference(), c.driverId(), Math.round(c.meters()));
        }
        return made;
    }

    private record Candidate(UUID driverId, double meters) {}

    // ---- Côté chauffeur ----

    /** La course proposée, sans le téléphone du client : il n'apparaît qu'une fois la course acceptée. */
    record OfferView(UUID offerId, int secondsLeft, int distanceToPickupMeters, String reference, Category category,
                     Ride.Place pickup, Ride.Place dropoff, String note, int distanceMeters, long priceXaf,
                     long driverEarningXaf) {}

    @Transactional(readOnly = true)
    Optional<OfferView> currentOffer(UUID driverId) {
        Instant now = clock.instant();
        return offers.findFirstByDriverIdAndStatus(driverId, RideOffer.Status.OFFERED).filter(o -> o.pending(now))
                .flatMap(o -> rides.findById(o.rideId()).filter(r -> r.status() == Ride.Status.REQUESTED)
                        .map(r -> new OfferView(o.id(), (int) Math.max(0, o.expiresAt().getEpochSecond() - now.getEpochSecond()),
                                o.distanceMeters(), r.reference(), r.category(), r.pickup(), r.dropoff(), r.note(),
                                r.distanceMeters(), r.priceXaf(), r.driverEarningXaf())));
    }

    @Transactional
    void accept(UUID offerId, UUID driverId) {
        Instant now = clock.instant();
        fleet.lock(driverId); // avant toute lecture : une seule mission acceptée à la fois
        var o = mine(offerId, driverId);
        if (!o.pending(now)) throw Texts.conflict("ride-offer-expired", "Cette proposition a expiré.");
        if (!drivers.canDrive(driverId)) throw Texts.conflict("ride-driver-blocked", "Votre dossier de chauffeur est à mettre à jour.");
        if (fleet.hasActiveDelivery(driverId) || rides.findFirstByDriverIdAndStatusIn(driverId, Ride.WITH_DRIVER).isPresent()) {
            throw Texts.conflict("ride-driver-busy", "Terminez d'abord votre mission en cours.");
        }
        rides.findById(o.rideId()).orElseThrow(() -> Texts.notFound("Course introuvable.")).accept(driverId, now);
        o.close(RideOffer.Status.ACCEPTED, now);
    }

    @Transactional
    void decline(UUID offerId, UUID driverId) {
        var o = mine(offerId, driverId);
        if (o.status() == RideOffer.Status.OFFERED) o.close(RideOffer.Status.DECLINED, clock.instant());
    }

    private RideOffer mine(UUID offerId, UUID driverId) {
        return offers.findById(offerId).filter(o -> o.driverId().equals(driverId))
                .orElseThrow(() -> Texts.notFound("Proposition introuvable."));
    }
}
