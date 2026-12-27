package com.izimboa.delivery;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Ce que les autres modules peuvent savoir des livreurs d'Izimboa Pro (les mêmes personnes font colis et courses). */
public interface CourierFleet {

    record Located(UUID courierId, double lat, double lng) {}

    record Position(double lat, double lng, Float accuracyMeters, Instant at) {}

    record Identity(UUID courierId, String name, String phone, boolean active) {}

    /** Livreurs en ligne, avec une position récente. */
    List<Located> online();

    /** Livreurs qui ont un colis en charge ou une livraison proposée en ce moment. */
    Set<UUID> occupiedByDeliveries();

    /** Ce livreur a-t-il un colis en charge ? */
    boolean hasActiveDelivery(UUID courierId);

    Optional<Position> livePosition(UUID courierId);

    Optional<Identity> identity(UUID courierId);

    /**
     * Identité validée et documents de Course (permis, carte grise, assurance…) fournis et valables ;
     * {@code reviewed} : tous vérifiés par l'équipe.
     */
    boolean canCarryPeople(UUID courierId, boolean reviewed);

    /** Les documents de Course de ce livreur viennent d'être vérifiés. */
    void rideDocumentsReviewed(UUID courierId);

    /** Réserve le livreur jusqu'à la fin de la transaction : il ne peut pas accepter deux missions à la fois. */
    void lock(UUID courierId);
}
