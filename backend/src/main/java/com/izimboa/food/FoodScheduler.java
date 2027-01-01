package com.izimboa.food;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tourne toutes les 3 secondes, comme l'attribution des colis. Désactivé dans les tests, qui l'appellent eux-mêmes. */
@Component
@ConditionalOnProperty(name = "izimboa.food.scheduler.enabled", havingValue = "true", matchIfMissing = true)
class FoodScheduler {

    private static final Logger log = LoggerFactory.getLogger(FoodScheduler.class);

    private final Orders orders;

    FoodScheduler(Orders orders) {
        this.orders = orders;
    }

    @Scheduled(fixedDelay = 3000, initialDelay = 12000)
    void tick() {
        try {
            orders.tick();
        } catch (RuntimeException e) {
            log.warn("Suivi des commandes de repas interrompu : {}", e.getMessage());
        }
    }
}
