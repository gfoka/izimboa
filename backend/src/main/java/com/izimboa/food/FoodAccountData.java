package com.izimboa.food;

import com.izimboa.common.AccountData;
import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.PartnerDeliveries;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Repas commandés, et restaurant tenu par la personne. */
@Component
class FoodAccountData implements AccountData {

    private static final String ACTIVE = "status IN ('SENT', 'ACCEPTED', 'READY', 'ON_THE_WAY')";

    private final JdbcClient db;
    private final PartnerDeliveries deliveries;

    FoodAccountData(JdbcClient db, PartnerDeliveries deliveries) {
        this.db = db;
        this.deliveries = deliveries;
    }

    @Override
    public Optional<String> blocker(CurrentUser user) {
        // Réserve le restaurant : aucune commande ne peut lui arriver pendant la suppression.
        var mine = restaurantOf(user);
        if (any("SELECT EXISTS (SELECT 1 FROM food.food_order WHERE client_id = :id AND " + ACTIVE + ")", user.id())) {
            return Optional.of("Vous avez une commande de repas en cours. Attendez sa livraison, puis supprimez votre compte.");
        }
        if (mine.isPresent() && any("SELECT EXISTS (SELECT 1 FROM food.food_order WHERE restaurant_id = :id AND " + ACTIVE + ")", mine.get())) {
            return Optional.of("Votre restaurant a une commande en cours. Terminez-la, puis supprimez votre compte.");
        }
        return Optional.empty();
    }

    @Override
    public void erase(CurrentUser user) {
        db.sql("SELECT delivery_id FROM food.food_order WHERE client_id = :id AND delivery_id IS NOT NULL").param("id", user.id())
                .query(UUID.class).list().forEach(deliveries::forget);
        run("UPDATE food.food_order_line SET note = NULL WHERE order_id IN (SELECT id FROM food.food_order WHERE client_id = :id)", user.id());
        run("""
                UPDATE food.food_order SET client_name = 'Effacé', client_phone = 'Effacé', note = NULL, rating_comment = NULL, reason = NULL,
                    dropoff_address = 'Effacé', dropoff_landmark = NULL,
                    dropoff_lat = round(dropoff_lat::numeric, 1), dropoff_lng = round(dropoff_lng::numeric, 1),
                    updated_at = now(), version = version + 1
                WHERE client_id = :id""", user.id());
        restaurantOf(user).ifPresent(this::eraseRestaurant);
    }

    /** Les commandes passées gardent un restaurant sans nom ni adresse ; sans commande, il disparaît. */
    private void eraseRestaurant(UUID id) {
        deliveries.forgetAll(id);
        run("DELETE FROM food.photo WHERE id = :id OR id IN (SELECT id FROM food.dish WHERE restaurant_id = :id)", id);
        run("DELETE FROM food.dish WHERE restaurant_id = :id", id);
        if (!any("SELECT EXISTS (SELECT 1 FROM food.food_order WHERE restaurant_id = :id)", id)) {
            run("DELETE FROM food.restaurant WHERE id = :id", id);
            return;
        }
        run("""
                UPDATE food.restaurant SET name = 'Restaurant fermé', cuisine = NULL, description = NULL, phone = 'Effacé', address = 'Effacé',
                    landmark = NULL, lat = round(lat::numeric, 1), lng = round(lng::numeric, 1), photo_at = NULL, last_seen_at = NULL,
                    status = 'REFUSED', accepting = FALSE, reason = 'Compte supprimé', updated_at = now(), version = version + 1
                WHERE id = :id""", id);
    }

    private Optional<UUID> restaurantOf(CurrentUser user) {
        return db.sql("SELECT id FROM food.restaurant WHERE owner_id = :id FOR UPDATE").param("id", user.id()).query(UUID.class).optional();
    }

    private boolean any(String sql, UUID id) { return db.sql(sql).param("id", id).query(Boolean.class).single(); }

    private void run(String sql, UUID id) { db.sql(sql).param("id", id).update(); }
}
