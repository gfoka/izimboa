package com.izimboa.delivery;

import java.util.Set;
import java.util.UUID;

/**
 * À implémenter par un module qui occupe aussi les livreurs (Course) : l'attribution des colis les laisse
 * tranquilles. Delivery ne dépend ainsi d'aucun autre produit.
 */
public interface CourierOccupancy {

    /** Livreurs occupés, ou qui ont une proposition en attente de réponse. */
    Set<UUID> occupied();

    /** Mission acceptée et pas encore terminée. */
    boolean isWorking(UUID courierId);
}
