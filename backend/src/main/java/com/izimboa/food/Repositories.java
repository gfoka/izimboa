package com.izimboa.food;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface RestaurantRepository extends JpaRepository<Restaurant, UUID> {

    Optional<Restaurant> findByOwnerId(UUID ownerId);

    List<Restaurant> findByStatus(Restaurant.Status status);

    List<Restaurant> findTop300ByOrderByUpdatedAtDesc();

    /** Écran de commandes connecté : noté au plus toutes les 20 secondes. */
    @Modifying
    @Query(value = "update food.restaurant set last_seen_at = ?2 where id = ?1 and (last_seen_at is null or last_seen_at < ?3)", nativeQuery = true)
    void seen(UUID id, Instant now, Instant ifBefore);
}

interface DishRepository extends JpaRepository<Dish, UUID> {

    List<Dish> findByRestaurantIdOrderByCreatedAtAsc(UUID restaurantId);

    long countByRestaurantId(UUID restaurantId);
}

interface FoodPhotoRepository extends JpaRepository<FoodPhoto, UUID> {}

interface FoodOrderRepository extends JpaRepository<FoodOrder, UUID> {

    /**
     * À utiliser pour toute modification : le livreur, le restaurant et la tâche de fond peuvent agir au même instant,
     * et Izimboa Pro abandonne une étape refusée. On attend donc son tour au lieu d'échouer.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from FoodOrder o where o.id = ?1")
    Optional<FoodOrder> lock(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from FoodOrder o where o.deliveryId = ?1")
    Optional<FoodOrder> lockByDelivery(UUID deliveryId);

    @Query("select o.deliveryId from FoodOrder o where o.id = ?1")
    Optional<UUID> deliveryOf(UUID id);

    Optional<FoodOrder> findByClientIdAndIdempotencyKey(UUID clientId, String key);

    long countByClientIdAndStatusIn(UUID clientId, Collection<FoodOrder.Status> statuses);

    List<FoodOrder> findTop50ByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<FoodOrder> findByRestaurantIdAndStatusInOrderByCreatedAtAsc(UUID restaurantId, Collection<FoodOrder.Status> statuses);

    List<FoodOrder> findTop100ByRestaurantIdAndStatusNotInOrderByCreatedAtDesc(UUID restaurantId, Collection<FoodOrder.Status> statuses);

    List<FoodOrder> findTop200ByOrderByCreatedAtDesc();

    /** Change dès qu'une commande du restaurant arrive ou avance. */
    @Query("select concat(count(o), '.', coalesce(sum(o.version), 0)) from FoodOrder o where o.restaurantId = ?1 and o.createdAt > ?2")
    String lastChange(UUID restaurantId, Instant since);

    @Query("select o.version from FoodOrder o where o.id = ?1 and o.clientId = ?2")
    Optional<Long> versionFor(UUID id, UUID clientId);

    /** Commandes où la tâche de fond a quelque chose à faire. */
    @Query("""
            select o.id from FoodOrder o where (o.status = com.izimboa.food.FoodOrder.Status.SENT and o.answerBy <= ?1)
            or (o.status in (com.izimboa.food.FoodOrder.Status.ACCEPTED, com.izimboa.food.FoodOrder.Status.READY)
                and ((o.deliveryId is null and o.courierFrom <= ?1)
                     or (o.deliveryStatus = 'CREATED' and o.teamWarned = false and o.searchingSince <= ?2)))""")
    List<UUID> due(Instant now, Instant searchingTooLong);

    record Total(UUID restaurantId, Long orders, Long meals, Long commission) {}

    @Query("""
            select new com.izimboa.food.FoodOrderRepository$Total(o.restaurantId, count(o), sum(o.mealsXaf), sum(o.commissionXaf)) from FoodOrder o
            where o.status = com.izimboa.food.FoodOrder.Status.DELIVERED and o.endedAt >= ?1 and o.endedAt < ?2 group by o.restaurantId""")
    List<Total> totals(Instant from, Instant to);

    record Rating(UUID restaurantId, Double average, Long count) {}

    @Query("select new com.izimboa.food.FoodOrderRepository$Rating(o.restaurantId, avg(o.stars), count(o)) from FoodOrder o where o.restaurantId in ?1 and o.stars is not null group by o.restaurantId")
    List<Rating> ratings(Collection<UUID> restaurants);
}
