package com.izimboa.delivery;

import java.util.UUID;

/**
 * Réveille le téléphone d'un livreur par une notification push (décision 76), à publier dans la transaction.
 * {@code type} dit à l'application quoi relire : « ride » pour une course proposée.
 */
public record CourierAlert(String type, UUID offerId, UUID courierId, int secondsLeft) {}
