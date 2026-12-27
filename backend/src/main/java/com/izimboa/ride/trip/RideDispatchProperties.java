package com.izimboa.ride.trip;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Recherche d'un chauffeur (application.yml, préfixe izimboa.ride.dispatch).
 *
 * @param enabled              tâche de fond active (désactivée dans les tests, qui l'appellent eux-mêmes)
 * @param offerTimeoutSeconds  temps laissé au chauffeur pour accepter
 * @param maxRadiusKm          distance maximale (vol d'oiseau) entre le chauffeur et le client
 * @param searchTimeoutSeconds au-delà, le client est prévenu qu'aucun chauffeur n'est libre
 */
@ConfigurationProperties("izimboa.ride.dispatch")
public record RideDispatchProperties(Boolean enabled, Integer offerTimeoutSeconds, Double maxRadiusKm, Integer searchTimeoutSeconds) {

    public RideDispatchProperties {
        if (enabled == null) enabled = true;
        if (offerTimeoutSeconds == null) offerTimeoutSeconds = 30;
        if (maxRadiusKm == null) maxRadiusKm = 8.0;
        if (searchTimeoutSeconds == null) searchTimeoutSeconds = 600;
    }
}
