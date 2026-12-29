package com.izimboa.ride.rental;

import com.izimboa.ride.Texts;
import java.time.Instant;

/** On loue à l'heure, au jour ou au mois. */
enum RentalUnit {
    HOUR(72), DAY(90), MONTH(12);

    final int max;

    RentalUnit(int max) { this.max = max; }

    /** Fin de la période, à l'heure de Douala : un mois va du 5 au 5. */
    Instant end(Instant start, int quantity) {
        var s = start.atZone(Texts.ZONE);
        return (switch (this) {
            case HOUR -> s.plusHours(quantity);
            case DAY -> s.plusDays(quantity);
            case MONTH -> s.plusMonths(quantity);
        }).toInstant();
    }
}
