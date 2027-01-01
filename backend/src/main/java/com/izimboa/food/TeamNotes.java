package com.izimboa.food;

import com.izimboa.common.mail.Mailer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Prévient l'équipe par e-mail, une fois l'information enregistrée. Les détails restent dans l'administration. */
@Component
class TeamNotes {

    private final Mailer mailer;
    private final ApplicationEventPublisher events;
    private final String team;

    TeamNotes(Mailer mailer, ApplicationEventPublisher events, @Value("${izimboa.mail.team}") String team) {
        this.mailer = mailer;
        this.events = events;
        this.team = team;
    }

    record Note(String subject, String text) {}

    void restaurantToReview(Restaurant r) {
        events.publishEvent(new Note("[Izimboa Manger] Restaurant à vérifier : " + r.sheet().name(), """
                %s demande à vendre ses plats sur Izimboa (%s).

                Vérifiez sa fiche et sa carte, puis fixez la commission dans l'administration, page Manger.
                """.formatted(r.sheet().name(), r.sheet().address())));
    }

    void noCourier(FoodOrder o, String restaurant) {
        events.publishEvent(new Note("[Izimboa Manger] Aucun livreur pour " + o.reference(), """
                La commande %s (%s) attend toujours un livreur.

                Attribuez-la à un livreur ou annulez-la dans l'administration, page Manger.
                """.formatted(o.reference(), restaurant)));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void send(Note n) {
        Thread.ofVirtual().start(() -> mailer.send(new Mailer.Message(team, "Izimboa", null, n.subject(), n.text())));
    }
}
