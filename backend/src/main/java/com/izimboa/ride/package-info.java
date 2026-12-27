/**
 * Module Course (décision 83) : trajet immédiat en moto ou en voiture, et location de véhicules sur une durée.
 * Ses données vivent dans le schéma PostgreSQL « ride ». Il s'appuie sur Delivery pour les livreurs d'Izimboa Pro
 * (les mêmes personnes, une seule mission à la fois) ; Delivery ne dépend pas de lui.
 * L'administration ouvre et ferme chaque partie ; les trajets immédiats demandent en plus un prix fixé.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Course")
package com.izimboa.ride;
