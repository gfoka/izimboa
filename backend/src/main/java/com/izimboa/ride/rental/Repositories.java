package com.izimboa.ride.rental;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface RentalVehicleRepository extends JpaRepository<RentalVehicle, UUID> {

    List<RentalVehicle> findByStatusAndActiveTrueOrderByNameAsc(RentalVehicle.Status status);

    List<RentalVehicle> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<RentalVehicle> findTop300ByOrderByUpdatedAtDesc();

    /** Verrou : deux propositions au même moment ne retiennent pas deux fois le même véhicule. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from RentalVehicle v where v.id = ?1")
    Optional<RentalVehicle> findLocked(UUID id);
}

interface RentalPhotoRepository extends JpaRepository<RentalPhoto, RentalPhoto.Key> {

    record Present(UUID vehicleId, RentalPhoto.Kind kind) {}

    /** Quelles photos existent, sans charger les images. */
    @Query("select new com.izimboa.ride.rental.RentalPhotoRepository$Present(p.vehicleId, p.kind) from RentalPhoto p where p.vehicleId in ?1")
    List<Present> present(Collection<UUID> vehicleIds);
}

interface RentalRepository extends JpaRepository<Rental, UUID> {

    Optional<Rental> findByClientIdAndIdempotencyKey(UUID clientId, String key);

    List<Rental> findTop50ByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<Rental> findTop200ByOrderByCreatedAtDesc();

    long countByClientIdAndStatus(UUID clientId, Rental.Status status);

    /** Locations qui retiennent un véhicule pendant cette période. */
    @Query("select r from Rental r where r.vehicleId in ?1 and r.status in ?2 and r.startAt < ?4 and r.endAt > ?3")
    List<Rental> holding(Collection<UUID> vehicleIds, Collection<Rental.Status> statuses, Instant start, Instant end);
}
