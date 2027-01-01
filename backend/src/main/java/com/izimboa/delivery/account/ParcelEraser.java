package com.izimboa.delivery.account;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Retire d'une livraison terminée tout ce qui permet de retrouver une personne ; dates, distance et montants restent. */
@Component
public class ParcelEraser {

    private final JdbcClient db;

    ParcelEraser(JdbcClient db) { this.db = db; }

    /** Toutes les livraisons de cet expéditeur. */
    public void eraseSentBy(UUID senderId) { erase("sender_id", senderId); }

    public void eraseOne(UUID deliveryId) { erase("id", deliveryId); }

    private void erase(String column, UUID id) {
        String which = "(SELECT id FROM delivery.delivery WHERE " + column + " = :id)";
        run("DELETE FROM delivery.inbound_message WHERE delivery_id IN " + which, id);
        run("DELETE FROM delivery.courier_position WHERE delivery_id IN " + which, id);
        run("UPDATE delivery.delivery_rating SET comment = NULL WHERE delivery_id IN " + which, id);
        run("UPDATE delivery.delivery_event SET lat = NULL, lng = NULL, note = NULL WHERE delivery_id IN " + which, id);
        run("""
                UPDATE delivery.delivery SET
                    pickup_lat = round(pickup_lat::numeric, 1), pickup_lng = round(pickup_lng::numeric, 1),
                    dropoff_lat = round(dropoff_lat::numeric, 1), dropoff_lng = round(dropoff_lng::numeric, 1),
                    dropoff_initial_lat = NULL, dropoff_initial_lng = NULL,
                    pickup_address = 'Effacé', pickup_landmark = NULL, pickup_phone = 'Effacé',
                    dropoff_address = 'Effacé', dropoff_landmark = NULL, recipient_name = 'Effacé', recipient_phone = 'Effacé',
                    package_description = NULL, updated_at = now(), version = version + 1
                WHERE\s""" + column + " = :id", id);
    }

    private void run(String sql, UUID id) { db.sql(sql).param("id", id).update(); }
}
