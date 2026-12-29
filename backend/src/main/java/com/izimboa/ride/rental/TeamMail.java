package com.izimboa.ride.rental;

import com.izimboa.common.mail.Mailer;
import com.izimboa.ride.Texts;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Prévient l'équipe par e-mail, une fois la demande enregistrée. Les détails restent dans l'administration. */
@Component
class TeamMail {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH).withZone(Texts.ZONE);

    private final Mailer mailer;
    private final ApplicationEventPublisher events;
    private final String team;

    TeamMail(Mailer mailer, ApplicationEventPublisher events, @Value("${izimboa.mail.team}") String team) {
        this.mailer = mailer;
        this.events = events;
        this.team = team;
    }

    record Note(String subject, String text) {}

    void rental(String title, Rental r) {
        String unit = switch (r.unit()) { case HOUR -> "heure(s)"; case DAY -> "jour(s)"; case MONTH -> "mois"; };
        events.publishEvent(new Note("[Izimboa Course] " + title + " " + r.reference(), """
                %s

                Véhicule : %s
                Période : %d %s à partir du %s
                Chauffeur : %s

                À traiter dans l'administration, page Course.
                """.formatted(title, r.vehicleName() == null ? "à trouver selon le besoin du client" : r.vehicleName(), r.quantity(), unit,
                WHEN.format(r.startAt()), r.withDriver() ? "oui" : "non")));
    }

    void vehicleToReview(RentalVehicle v) {
        events.publishEvent(new Note("[Izimboa Course] Véhicule à vérifier : " + v.sheet().name(), """
                Un propriétaire propose un véhicule à la location : %s, à %s.

                Vérifiez la carte grise et l'identité dans l'administration, page Course.
                """.formatted(v.sheet().name(), v.sheet().city())));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void send(Note n) {
        Thread.ofVirtual().start(() -> mailer.send(new Mailer.Message(team, "Izimboa", null, n.subject(), n.text())));
    }
}
