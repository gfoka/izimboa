package com.izimboa.food;

import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.DeliveryProblem;
import java.io.IOException;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Espace restaurant (delivery.izimboa.com/restaurant) et administration. Un restaurateur n'a pas de rôle particulier :
 * son compte possède un restaurant. Il peut le préparer avant l'ouverture de Manger aux clients.
 */
@RestController
@RequestMapping("/v1/food")
class RestaurantController {

    private final Restaurants restaurants;
    private final Orders orders;

    RestaurantController(Restaurants restaurants, Orders orders) {
        this.restaurants = restaurants;
        this.orders = orders;
    }

    /** 204 : ce compte n'a pas encore de restaurant. */
    @GetMapping("/mine")
    ResponseEntity<Restaurants.OwnerView> mine(CurrentUser user) {
        return restaurants.mine(user).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/mine")
    Restaurants.OwnerView save(@RequestBody Restaurants.SheetInput body, CurrentUser user) {
        return restaurants.save(user, body);
    }

    @PostMapping("/mine/submit")
    Restaurants.OwnerView submit(CurrentUser user) {
        return restaurants.submit(user);
    }

    record AcceptingRequest(boolean accepting) {}

    /** Ouvrir ou fermer le restaurant aux commandes. */
    @PutMapping("/mine/accepting")
    Restaurants.OwnerView accepting(@RequestBody AcceptingRequest body, CurrentUser user) {
        return restaurants.accepting(user, body.accepting());
    }

    @PostMapping(value = "/mine/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Restaurants.OwnerView photo(@RequestParam MultipartFile photo, CurrentUser user) {
        return restaurants.savePhoto(user, null, bytes(photo));
    }

    @PostMapping("/mine/dishes")
    Restaurants.OwnerView addDish(@RequestBody Restaurants.DishInput body, CurrentUser user) {
        return restaurants.saveDish(user, null, body);
    }

    @PutMapping("/mine/dishes/{id}")
    Restaurants.OwnerView changeDish(@PathVariable UUID id, @RequestBody Restaurants.DishInput body, CurrentUser user) {
        return restaurants.saveDish(user, id, body);
    }

    @DeleteMapping("/mine/dishes/{id}")
    Restaurants.OwnerView deleteDish(@PathVariable UUID id, CurrentUser user) {
        return restaurants.deleteDish(user, id);
    }

    @PostMapping(value = "/mine/dishes/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Restaurants.OwnerView dishPhoto(@PathVariable UUID id, @RequestParam MultipartFile photo, CurrentUser user) {
        return restaurants.savePhoto(user, id, bytes(photo));
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw DeliveryProblem.invalid("Photo illisible : reprenez-la.");
        }
    }

    // ---- Commandes du restaurant ----

    /** Écran de commandes : avec {@code known} et {@code wait}, la réponse part dès qu'une commande arrive ou avance. */
    @GetMapping("/mine/live")
    Orders.Live live(@RequestParam(required = false) String known, @RequestParam(defaultValue = "0") int wait, CurrentUser user)
            throws InterruptedException {
        LongWait.until(known == null ? 0 : wait, () -> !orders.stamp(user).equals(known));
        return orders.live(user);
    }

    @GetMapping("/mine/orders")
    List<Orders.KitchenOrder> history(CurrentUser user) {
        return orders.history(user);
    }

    /** {@code month} : 2027-01. */
    @GetMapping("/mine/amounts")
    Orders.Amounts amounts(@RequestParam YearMonth month, CurrentUser user) {
        return orders.amountsOf(month, user);
    }

    record AcceptRequest(Integer prepMinutes) {}

    @PostMapping("/mine/orders/{id}/accept")
    Orders.KitchenOrder accept(@PathVariable UUID id, @RequestBody AcceptRequest body, CurrentUser user) {
        return orders.accept(id, body.prepMinutes(), user);
    }

    record ReasonRequest(String reason) {}

    @PostMapping("/mine/orders/{id}/refuse")
    Orders.KitchenOrder refuse(@PathVariable UUID id, @RequestBody ReasonRequest body, CurrentUser user) {
        return orders.refuse(id, body.reason(), user);
    }

    @PostMapping("/mine/orders/{id}/ready")
    Orders.KitchenOrder ready(@PathVariable UUID id, CurrentUser user) {
        return orders.ready(id, user);
    }

    @PostMapping("/mine/orders/{id}/cancel")
    Orders.KitchenOrder cancel(@PathVariable UUID id, @RequestBody ReasonRequest body, CurrentUser user) {
        return orders.cancelByRestaurant(id, body.reason(), user);
    }

    // ---- Équipe ----

    @GetMapping("/admin/restaurants")
    @PreAuthorize("hasAnyRole('validateur','operateur','admin')")
    List<Restaurants.OwnerView> all() {
        return restaurants.all();
    }

    record DecisionRequest(boolean approve, Integer commissionPercent, String reason) {}

    /** La commission engage Izimboa : l'administrateur seul. */
    @PostMapping("/admin/restaurants/{id}/decision")
    @PreAuthorize("hasRole('admin')")
    Restaurants.OwnerView decide(@PathVariable UUID id, @RequestBody DecisionRequest body) {
        return restaurants.decide(id, body.approve(), body.commissionPercent(), body.reason());
    }

    @GetMapping("/admin/orders")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    List<Orders.StaffOrder> latest() {
        return orders.latest();
    }

    /** Ce qu'Izimboa doit à chaque restaurant pour les repas livrés dans le mois. */
    @GetMapping("/admin/amounts")
    @PreAuthorize("hasRole('admin')")
    List<Orders.Amounts> amounts(@RequestParam YearMonth month) {
        return orders.amounts(month);
    }

    @PostMapping("/admin/orders/{id}/cancel")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    Orders.StaffOrder staffCancel(@PathVariable UUID id, @RequestBody ReasonRequest body, CurrentUser user) {
        return orders.cancelByStaff(id, body.reason(), user);
    }
}
