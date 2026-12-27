package com.izimboa.ride.trip;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tourne toutes les 3 secondes, comme l'attribution des colis. */
@Component
@ConditionalOnProperty(name = "izimboa.ride.dispatch.enabled", havingValue = "true", matchIfMissing = true)
class RideDispatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(RideDispatchScheduler.class);

    private final RideDispatch dispatch;

    RideDispatchScheduler(RideDispatch dispatch) {
        this.dispatch = dispatch;
    }

    @Scheduled(fixedDelay = 3000, initialDelay = 11000)
    void tick() {
        try {
            dispatch.runOnce();
        } catch (RuntimeException e) {
            // Conflit ponctuel (annulation au même moment) : le tour suivant reprend proprement.
            log.warn("Recherche de chauffeur interrompue : {}", e.getMessage());
        }
    }
}
