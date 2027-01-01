package com.izimboa.ride.account;

import com.izimboa.common.AccountData;
import com.izimboa.common.CurrentUser;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Trajets, locations, dossier de chauffeur et voitures proposées. */
@Component
class RideAccountData implements AccountData {

    private final JdbcClient db;

    RideAccountData(JdbcClient db) { this.db = db; }

    @Override
    public Optional<String> blocker(CurrentUser user) {
        if (any("""
                SELECT EXISTS (SELECT 1 FROM ride.ride WHERE (client_id = :id AND status IN ('REQUESTED', 'ACCEPTED', 'ARRIVED', 'ONGOING'))
                    OR (driver_id = :id AND status IN ('ACCEPTED', 'ARRIVED', 'ONGOING')))""", user)) {
            return Optional.of("Vous avez un trajet en cours. Terminez-le ou annulez-le, puis supprimez votre compte.");
        }
        if (any("SELECT EXISTS (SELECT 1 FROM ride.rental WHERE client_id = :id AND status = 'ACCEPTED')", user)) {
            return Optional.of("Vous avez une location en cours. Attendez sa fin ou contactez Izimboa pour l'annuler, puis supprimez votre compte.");
        }
        if (any("""
                SELECT EXISTS (SELECT 1 FROM ride.rental r JOIN ride.rental_vehicle v ON v.id = r.vehicle_id
                    WHERE v.owner_id = :id AND r.status IN ('PROPOSED', 'ACCEPTED'))""", user)) {
            return Optional.of("Votre voiture est réservée par un client. Attendez la fin de la location ou contactez Izimboa, puis supprimez votre compte.");
        }
        return Optional.empty();
    }

    @Override
    public void erase(CurrentUser user) {
        // Chauffeur
        run("UPDATE ride.ride_offer SET status = 'CANCELLED', answered_at = now() WHERE driver_id = :id AND status = 'OFFERED'", user);
        run("DELETE FROM ride.driver WHERE user_id = :id", user);

        // Client : les demandes sans accord sont annulées, l'historique reste sans rien qui permette de le retrouver
        run("""
                UPDATE ride.ride SET client_name = NULL, client_phone = 'Effacé', note = NULL, rating_comment = NULL, cancel_reason = NULL,
                    pickup_lat = round(pickup_lat::numeric, 1), pickup_lng = round(pickup_lng::numeric, 1), pickup_address = 'Effacé',
                    dropoff_lat = round(dropoff_lat::numeric, 1), dropoff_lng = round(dropoff_lng::numeric, 1), dropoff_address = 'Effacé',
                    updated_at = now(), version = version + 1
                WHERE client_id = :id""", user);
        run("""
                UPDATE ride.rental SET client_name = NULL, client_phone = 'Effacé', driver_name = NULL, driver_permit = NULL, driver_phone = NULL,
                    pickup_address = 'Effacé', note = NULL, reason = NULL,
                    status = CASE WHEN status IN ('REQUESTED', 'PROPOSED') THEN 'CANCELLED' ELSE status END,
                    updated_at = now(), version = version + 1
                WHERE client_id = :id""", user);

        // Propriétaire : la voiture quitte le catalogue avec ses photos, sa carte grise et la pièce d'identité
        run("DELETE FROM ride.rental_photo WHERE vehicle_id IN (SELECT id FROM ride.rental_vehicle WHERE owner_id = :id)", user);
        run("""
                UPDATE ride.rental_vehicle SET owner_id = NULL, owner_name = NULL, owner_phone = NULL, plate = NULL, description = NULL,
                    reason = NULL, status = 'REFUSED', active = FALSE, updated_at = now()
                WHERE owner_id = :id""", user);
    }

    private boolean any(String sql, CurrentUser user) {
        return db.sql(sql).param("id", user.id()).query(Boolean.class).single();
    }

    private void run(String sql, CurrentUser user) {
        db.sql(sql).param("id", user.id()).update();
    }
}
