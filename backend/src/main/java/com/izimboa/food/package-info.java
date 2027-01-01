/**
 * Module Manger (décision 89) : restaurants, carte et commandes de repas suivies en direct.
 * Ses données vivent dans le schéma PostgreSQL « food ». Il s'appuie sur Delivery pour la livraison (mêmes livreurs,
 * mêmes étapes dans Izimboa Pro) ; Delivery ne dépend pas de lui.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Manger")
package com.izimboa.food;
