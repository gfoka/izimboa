package com.izimboa.delivery;

import java.util.UUID;

/**
 * Une livraison vient de changer d'étape. Publié dans la transaction de l'étape, pour les modules qui font livrer
 * (Manger) ; Delivery ne sait pas qui écoute. {@code status} : nom de l'étape (ASSIGNED, PICKED_UP, IN_TRANSIT…).
 */
public record DeliveryStep(UUID deliveryId, String status, UUID courierId) {}
