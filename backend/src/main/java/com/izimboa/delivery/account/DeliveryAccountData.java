package com.izimboa.delivery.account;

import com.izimboa.common.AccountData;
import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.CourierFleet;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Colis envoyés, et dossier de livreur (pièces, photos, positions). */
@Component
class DeliveryAccountData implements AccountData {

    private static final String OPEN = "status NOT IN ('DELIVERED', 'RETURNED', 'CANCELLED')";

    private final JdbcClient db;
    private final CourierFleet fleet;

    DeliveryAccountData(JdbcClient db, CourierFleet fleet) {
        this.db = db;
        this.fleet = fleet;
    }

    @Override
    public Optional<String> blocker(CurrentUser user) {
        fleet.lock(user.id()); // aucune mission ne peut être acceptée pendant la suppression
        if (any("SELECT EXISTS (SELECT 1 FROM delivery.delivery WHERE courier_id = :id AND " + OPEN + ")", user)) {
            return Optional.of("Vous avez un colis en charge. Terminez la livraison, puis supprimez votre compte.");
        }
        if (any("SELECT EXISTS (SELECT 1 FROM delivery.delivery WHERE sender_id = :id AND " + OPEN + ")", user)) {
            return Optional.of("Vous avez un envoi en cours. Annulez-le ou attendez sa livraison, puis supprimez votre compte.");
        }
        return Optional.empty();
    }

    @Override
    public void erase(CurrentUser user) {
        // Livreur
        run("UPDATE delivery.delivery_offer SET status = 'CANCELLED', answered_at = now() WHERE courier_id = :id AND status = 'OFFERED'", user);
        run("DELETE FROM delivery.courier_position WHERE courier_id = :id", user);
        run("DELETE FROM delivery.courier_presence WHERE courier_id = :id", user);
        run("DELETE FROM delivery.road_condition_report WHERE courier_id = :id", user);
        run("DELETE FROM delivery.courier_document WHERE user_id = :id", user); // les photos partent avec
        run("DELETE FROM delivery.courier_profile WHERE user_id = :id", user);
        run("DELETE FROM delivery.push_token WHERE user_id = :id", user);
        // Le lieu de chaque étape franchie par ce livreur
        run("UPDATE delivery.delivery_event SET lat = NULL, lng = NULL, note = NULL WHERE actor_id = :id", user);

        // Vendeur ou client : les envois terminés restent, sans rien qui permette de retrouver une personne
        run("DELETE FROM delivery.webhook_call WHERE owner_id = :id", user);
        run("DELETE FROM delivery.webhook_endpoint WHERE owner_id = :id", user);
        String mine = "(SELECT id FROM delivery.delivery WHERE sender_id = :id)";
        run("DELETE FROM delivery.inbound_message WHERE delivery_id IN " + mine, user);
        run("DELETE FROM delivery.courier_position WHERE delivery_id IN " + mine, user);
        run("UPDATE delivery.delivery_rating SET comment = NULL WHERE delivery_id IN " + mine, user);
        run("UPDATE delivery.delivery_event SET lat = NULL, lng = NULL, note = NULL WHERE delivery_id IN " + mine, user);
        run("""
                UPDATE delivery.delivery SET
                    pickup_lat = round(pickup_lat::numeric, 1), pickup_lng = round(pickup_lng::numeric, 1),
                    dropoff_lat = round(dropoff_lat::numeric, 1), dropoff_lng = round(dropoff_lng::numeric, 1),
                    dropoff_initial_lat = NULL, dropoff_initial_lng = NULL,
                    pickup_address = 'Effacé', pickup_landmark = NULL, pickup_phone = 'Effacé',
                    dropoff_address = 'Effacé', dropoff_landmark = NULL, recipient_name = 'Effacé', recipient_phone = 'Effacé',
                    package_description = NULL, updated_at = now(), version = version + 1
                WHERE sender_id = :id""", user);
        if (user.phone() != null) {
            db.sql("DELETE FROM delivery.inbound_message WHERE ltrim(from_phone, '+') = ltrim(:phone, '+')").param("phone", user.phone()).update();
        }
    }

    private boolean any(String sql, CurrentUser user) {
        return db.sql(sql).param("id", user.id()).query(Boolean.class).single();
    }

    private void run(String sql, CurrentUser user) {
        db.sql(sql).param("id", user.id()).update();
    }
}
