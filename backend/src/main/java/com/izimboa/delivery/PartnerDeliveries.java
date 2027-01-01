package com.izimboa.delivery;

import com.izimboa.delivery.geo.GeoPoint;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Pour un autre service d'Izimboa qui fait livrer (Manger) : même grille de prix, mêmes livreurs, mêmes étapes dans
 * Izimboa Pro qu'un colis. La suite arrive par les événements {@link DeliveryStep}.
 */
public interface PartnerDeliveries {

    record Fee(int distanceMeters, long priceXaf) {}

    record Stop(GeoPoint at, String address, String landmark, String phone) {}

    /**
     * @param partnerId     identifiant du partenaire (un restaurant), pas celui d'une personne : la livraison
     *                      n'apparaît dans les envois de personne
     * @param feeXaf        prix de la livraison annoncé au client ; il ne change plus, même si la grille change
     * @param cashXaf       ce que le livreur encaisse
     */
    record Order(UUID partnerId, String key, Stop pickup, Stop dropoff, String recipientName, String description,
                 long feeXaf, long cashXaf) {}

    record State(String reference, String status, String handoverCode, UUID courierId) {}

    /** Prix de livraison depuis chaque point de départ. Absent : autre ville, ou distance hors de la grille. */
    <K> Map<K, Fee> fees(Map<K, GeoPoint> pickups, GeoPoint dropoff);

    /** Cherche tout de suite un livreur. La même clé ne crée jamais deux livraisons. */
    UUID create(Order order);

    Optional<State> state(UUID deliveryId);

    /** Avant le ramassage seulement. N'émet pas de {@link DeliveryStep} : l'appelant sait déjà qu'il annule. */
    void cancel(UUID deliveryId, String reason, UUID actor);

    /** Efface les personnes d'une livraison terminée (suppression du compte du client, décision 87). */
    void forget(UUID deliveryId);

    /** Même chose pour toutes les livraisons d'un partenaire. */
    void forgetAll(UUID partnerId);
}
