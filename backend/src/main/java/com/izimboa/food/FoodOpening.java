package com.izimboa.food;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.ServiceStates;
import org.springframework.stereotype.Component;

/** Manger est-il ouvert aux clients ? Réglé par l'administration (décision 88) ; l'équipe peut toujours l'essayer. */
@Component
class FoodOpening {

    private final ServiceStates services;

    FoodOpening(ServiceStates services) { this.services = services; }

    boolean forEveryone() { return services.of(ServiceStates.EAT) == ServiceStates.State.OPEN; }

    /** {@code user} null : visiteur sans compte. */
    boolean openFor(CurrentUser user) { return user != null && user.isStaff() || forEveryone(); }
}
