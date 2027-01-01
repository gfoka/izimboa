package com.izimboa.common;

import java.util.Optional;

/**
 * Données d'une personne gardées par un module. Chaque module efface les siennes quand la personne
 * supprime son compte depuis l'application (décision 87).
 */
public interface AccountData {

    /** Ce qui empêche la suppression maintenant (un colis en route…), dit à la personne ; vide si rien. */
    Optional<String> blocker(CurrentUser user);

    /**
     * Efface tout ce qui identifie la personne. Les opérations terminées restent, sans nom, téléphone ni adresse :
     * référence, dates, distance et montants, pour la comptabilité.
     */
    void erase(CurrentUser user);
}
