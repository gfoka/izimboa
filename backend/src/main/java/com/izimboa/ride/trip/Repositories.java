package com.izimboa.ride.trip;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface RideRepository extends JpaRepository<Ride, UUID> {

    Optional<Ride> findByClientIdAndIdempotencyKey(UUID clientId, String idempotencyKey);

    Optional<Ride> findFirstByClientIdAndStatusIn(UUID clientId, Collection<Ride.Status> statuses);

    Optional<Ride> findFirstByDriverIdAndStatusIn(UUID driverId, Collection<Ride.Status> statuses);

    List<Ride> findTop50ByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<Ride> findTop200ByOrderByCreatedAtDesc();

    List<Ride> findByStatusOrderBySearchingSinceAsc(Ride.Status status);

    @Query("select r.driverId from Ride r where r.driverId is not null and r.status in ?1")
    List<UUID> driversIn(Collection<Ride.Status> statuses);

    @Query("select avg(r.stars) from Ride r where r.driverId = ?1 and r.stars is not null")
    Double averageStars(UUID driverId);
}

interface RideOfferRepository extends JpaRepository<RideOffer, UUID> {

    List<RideOffer> findByStatus(RideOffer.Status status);

    Optional<RideOffer> findFirstByDriverIdAndStatus(UUID driverId, RideOffer.Status status);

    /** Chauffeurs qui ont déjà eu cette course (refusée, laissée passer ou abandonnée) : on ne la leur repropose pas. */
    @Query("select o.driverId from RideOffer o where o.rideId = ?1 and o.status <> com.izimboa.ride.trip.RideOffer.Status.OFFERED")
    List<UUID> driversWhoHadIt(UUID rideId);
}
