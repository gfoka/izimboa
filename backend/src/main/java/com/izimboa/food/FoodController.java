package com.izimboa.food;

import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.geo.GeoPoint;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Manger, côté client (application Izimboa). */
@RestController
@RequestMapping("/v1/food")
class FoodController {

    private final FoodOpening opening;
    private final Restaurants restaurants;
    private final Orders orders;

    FoodController(FoodOpening opening, Restaurants restaurants, Orders orders) {
        this.opening = opening;
        this.restaurants = restaurants;
        this.orders = orders;
    }

    /** {@code testing} : fermé au public, mais visible par ce membre de l'équipe. */
    record Config(boolean open, boolean testing) {}

    /** Public : les applications y lisent si Manger est ouvert, sans attendre une nouvelle version. */
    @GetMapping("/config")
    ResponseEntity<Config> config(Optional<CurrentUser> user) {
        boolean open = opening.openFor(user.orElse(null));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Config(open, open && !opening.forEveryone()));
    }

    /** {@code lat}, {@code lng} : adresse de livraison ; seuls les restaurants qui y livrent sont rendus, avec le prix. */
    @GetMapping("/restaurants")
    List<Restaurants.Card> browse(@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng, Optional<CurrentUser> user) {
        return restaurants.browse(user.orElse(null), point(lat, lng));
    }

    @GetMapping("/restaurants/{id}")
    Restaurants.Menu menu(@PathVariable UUID id, @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                          Optional<CurrentUser> user) {
        return restaurants.menu(id, user.orElse(null), point(lat, lng));
    }

    private static GeoPoint point(Double lat, Double lng) {
        if (lat == null || lng == null) return null;
        if (!(Math.abs(lat) <= 90 && Math.abs(lng) <= 180)) throw DeliveryProblem.invalid("Position invalide.");
        return new GeoPoint(lat, lng);
    }

    @GetMapping("/photos/{id}")
    ResponseEntity<byte[]> photo(@PathVariable UUID id) {
        var p = restaurants.photo(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(p.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .header("X-Content-Type-Options", "nosniff").body(p.data());
    }

    // ---- Commandes ----

    record OrderRequest(@NotNull UUID restaurantId, @NotNull List<Orders.Item> items, @NotNull @Valid GeoPoint dropoff, String dropoffAddress,
                        String dropoffLandmark, String note, String name, String phone, Long expectedTotalXaf) {}

    @PostMapping("/orders")
    Orders.ClientOrder send(@Valid @RequestBody OrderRequest b,
                            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 80) String key, CurrentUser user) {
        return orders.send(new Orders.NewOrder(b.restaurantId(), b.items(), b.dropoff(), b.dropoffAddress(), b.dropoffLandmark(), b.note(),
                b.name(), b.phone(), b.expectedTotalXaf()), key == null || key.isBlank() ? null : key, user);
    }

    @GetMapping("/orders")
    List<Orders.ClientOrder> mine(CurrentUser user) {
        return orders.mine(user);
    }

    /**
     * Suivi en direct : avec {@code known} (la version déjà affichée) et {@code wait}, la réponse part dès que la
     * commande avance, comme les courses proposées aux livreurs (décision 61).
     */
    @GetMapping("/orders/{id}")
    Orders.ClientOrder get(@PathVariable UUID id, @RequestParam(required = false) Long known, @RequestParam(defaultValue = "0") int wait,
                           CurrentUser user) throws InterruptedException {
        if (known != null) LongWait.until(wait, () -> orders.version(id, user) != known);
        return orders.get(id, user);
    }

    @GetMapping("/orders/{id}/courier-position")
    ResponseEntity<CourierFleet.Position> position(@PathVariable UUID id, CurrentUser user) {
        return orders.courierPosition(id, user).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/orders/{id}/cancel")
    Orders.ClientOrder cancel(@PathVariable UUID id, CurrentUser user) {
        return orders.cancelByClient(id, user);
    }

    record RatingRequest(int stars, String comment) {}

    @PostMapping("/orders/{id}/rating")
    Orders.ClientOrder rate(@PathVariable UUID id, @RequestBody RatingRequest b, CurrentUser user) {
        return orders.rate(id, b.stars(), b.comment(), user);
    }
}
