package com.izimboa.food;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.Phones;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.DeliveryStep;
import com.izimboa.delivery.PartnerDeliveries;
import com.izimboa.delivery.geo.GeoPoint;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Commandes en direct : le client commande, le restaurant valide, un livreur est cherché, puis la livraison suit son cours. */
@Service
class Orders {

    private static final Logger log = LoggerFactory.getLogger(Orders.class);

    private static final int MAX_LINES = 30;
    private static final int MAX_QUANTITY = 20;
    private static final int MAX_ACTIVE_PER_CLIENT = 3;
    /** Sans livreur après ce délai, l'équipe est prévenue. */
    static final Duration SEARCH_TOO_LONG = Duration.ofMinutes(10);

    private final FoodOrderRepository orders;
    private final RestaurantRepository restaurants;
    private final DishRepository dishes;
    private final Restaurants kitchen;
    private final PartnerDeliveries deliveries;
    private final CourierFleet fleet;
    private final FoodOpening opening;
    private final TeamNotes team;
    private final Clock clock;
    private final TransactionTemplate transaction;

    Orders(FoodOrderRepository orders, RestaurantRepository restaurants, DishRepository dishes, Restaurants kitchen,
           PartnerDeliveries deliveries, CourierFleet fleet, FoodOpening opening, TeamNotes team, Clock clock,
           PlatformTransactionManager transactions) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.dishes = dishes;
        this.kitchen = kitchen;
        this.deliveries = deliveries;
        this.fleet = fleet;
        this.opening = opening;
        this.team = team;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
    }

    // ---- Client ----

    record Item(UUID dishId, int quantity, String note) {}

    /** {@code expectedTotalXaf} : total montré au client ; s'il a changé entre-temps, on le lui redemande. */
    record NewOrder(UUID restaurantId, List<Item> items, GeoPoint dropoff, String dropoffAddress, String dropoffLandmark,
                    String note, String name, String phone, Long expectedTotalXaf) {}

    @Transactional
    ClientOrder send(NewOrder in, String key, CurrentUser client) {
        if (key != null) {
            var again = orders.findByClientIdAndIdempotencyKey(client.id(), key);
            if (again.isPresent()) return forClient(again.get());
        }
        if (!opening.openFor(client)) throw FoodTexts.closed();
        Instant now = clock.instant();
        var r = restaurants.findById(in.restaurantId()).filter(x -> x.status() == Restaurant.Status.APPROVED)
                .orElseThrow(() -> FoodTexts.notFound("Restaurant introuvable."));
        if (!r.open(now)) throw FoodTexts.conflict("food-restaurant-closed", r.sheet().name() + " vient de fermer. Choisissez un autre restaurant.");
        if (orders.countByClientIdAndStatusIn(client.id(), FoodOrder.ACTIVE) >= MAX_ACTIVE_PER_CLIENT) {
            throw FoodTexts.conflict("food-too-many-orders", "Vous avez déjà " + MAX_ACTIVE_PER_CLIENT + " commandes en cours.");
        }
        String phone = Phones.normalize(client.phone() != null ? client.phone() : in.phone())
                .orElseThrow(() -> DeliveryProblem.invalid("Indiquez un numéro de téléphone où le livreur peut vous joindre."));
        String name = FoodTexts.clean(in.name() != null ? in.name() : client.name(), 120);
        var lines = lines(r, in.items());
        var fee = Optional.ofNullable(deliveries.fees(Map.of(r.id(), r.at()), in.dropoff()).get(r.id()))
                .orElseThrow(() -> DeliveryProblem.invalid("Ce restaurant est trop loin de votre adresse."));
        var order = FoodOrder.send(r, new FoodOrder.Client(client.id(), name == null ? "Client" : name, phone), key,
                new FoodOrder.Dropoff(in.dropoff(), FoodTexts.required(in.dropoffAddress(), 300, "Indiquez où livrer."),
                        FoodTexts.clean(in.dropoffLandmark(), 300)),
                lines, FoodTexts.clean(in.note(), 300), fee.priceXaf(), now);
        if (in.expectedTotalXaf() != null && in.expectedTotalXaf() != order.totalXaf()) {
            throw FoodTexts.conflict("food-price-changed", "Le prix a changé : " + order.totalXaf() + " FCFA. Vérifiez puis confirmez.");
        }
        try {
            return forClient(orders.saveAndFlush(order));
        } catch (DataIntegrityViolationException e) {
            throw FoodTexts.conflict("food-already-sent", "Cette commande est déjà partie."); // double appui au même instant
        }
    }

    private List<FoodOrder.Line> lines(Restaurant r, List<Item> items) {
        if (items == null || items.isEmpty()) throw DeliveryProblem.invalid("Votre panier est vide.");
        if (items.size() > MAX_LINES) throw DeliveryProblem.invalid("Votre panier est trop long.");
        var menu = dishes.findByRestaurantIdOrderByCreatedAtAsc(r.id()).stream().collect(Collectors.toMap(Dish::id, Function.identity()));
        var out = new ArrayList<FoodOrder.Line>();
        for (var i : items) {
            var d = i == null || i.dishId() == null ? null : menu.get(i.dishId());
            if (d == null || !d.available()) {
                throw FoodTexts.conflict("food-dish-unavailable", d == null ? "Un plat de votre panier n'est plus à la carte." : d.name() + " n'est plus disponible.");
            }
            if (i.quantity() < 1 || i.quantity() > MAX_QUANTITY) throw DeliveryProblem.invalid("De 1 à " + MAX_QUANTITY + " par plat.");
            out.add(new FoodOrder.Line(d.id(), d.name(), d.priceXaf(), (short) i.quantity(), FoodTexts.clean(i.note(), 150)));
        }
        return out;
    }

    @Transactional(readOnly = true)
    List<ClientOrder> mine(CurrentUser client) {
        return orders.findTop50ByClientIdOrderByCreatedAtDesc(client.id()).stream().map(this::forClient).toList();
    }

    @Transactional(readOnly = true)
    ClientOrder get(UUID id, CurrentUser client) {
        return forClient(orders.findById(id).filter(o -> o.clientId().equals(client.id())).orElseThrow(Orders::notFound));
    }

    @Transactional(readOnly = true)
    long version(UUID id, CurrentUser client) {
        return orders.versionFor(id, client.id()).orElseThrow(Orders::notFound);
    }

    @Transactional
    ClientOrder cancelByClient(UUID id, CurrentUser client) {
        return forClient(change(id, o -> o.clientId().equals(client.id()), o -> o.cancel(FoodOrder.Actor.CLIENT, null, clock.instant())));
    }

    @Transactional
    ClientOrder rate(UUID id, int stars, String comment, CurrentUser client) {
        return forClient(change(id, o -> o.clientId().equals(client.id()), o -> o.rate(stars, FoodTexts.clean(comment, 500), clock.instant())));
    }

    /** Position du livreur, seulement quand le repas est en route. */
    @Transactional(readOnly = true)
    Optional<CourierFleet.Position> courierPosition(UUID id, CurrentUser client) {
        var o = orders.findById(id).filter(x -> x.clientId().equals(client.id())).orElseThrow(Orders::notFound);
        return o.status() == FoodOrder.Status.ON_THE_WAY && o.courierId() != null ? fleet.livePosition(o.courierId()) : Optional.empty();
    }

    // ---- Restaurant ----

    /** {@code now} : heure du serveur, celle du téléphone peut être fausse. {@code stamp} change dès qu'il y a du nouveau : l'écran le renvoie pour attendre la suite. */
    record Live(String stamp, Instant now, boolean accepting, boolean open, List<KitchenOrder> orders) {}

    /** Ce que l'écran connaît déjà est-il dépassé ? Note au passage que l'écran est connecté. */
    @Transactional
    String stamp(CurrentUser owner) {
        var r = kitchen.ofOwner(owner);
        if (r.accepting()) kitchen.seen(r.id());
        return stampOf(r);
    }

    private String stampOf(Restaurant r) {
        return r.version() + "-" + orders.lastChange(r.id(), clock.instant().minus(Duration.ofDays(1)));
    }

    @Transactional(readOnly = true)
    Live live(CurrentUser owner) {
        var r = kitchen.ofOwner(owner);
        // L'empreinte d'abord : une commande arrivée pendant la lecture sera signalée au tour suivant.
        String stamp = stampOf(r);
        Instant now = clock.instant();
        return new Live(stamp, now, r.accepting(), r.open(now),
                orders.findByRestaurantIdAndStatusInOrderByCreatedAtAsc(r.id(), FoodOrder.ACTIVE).stream().map(this::forKitchen).toList());
    }

    @Transactional(readOnly = true)
    List<KitchenOrder> history(CurrentUser owner) {
        return orders.findTop100ByRestaurantIdAndStatusNotInOrderByCreatedAtDesc(kitchen.ofOwner(owner).id(), FoodOrder.ACTIVE).stream()
                .map(this::forKitchen).toList();
    }

    @Transactional
    KitchenOrder accept(UUID id, Integer prepMinutes, CurrentUser owner) {
        var r = kitchen.ofOwner(owner);
        int prep = prepMinutes == null ? r.sheet().prepMinutes() : prepMinutes;
        Restaurants.checkPrep(prep);
        return forKitchen(change(id, of(r), o -> o.accept(prep, clock.instant())));
    }

    @Transactional
    KitchenOrder refuse(UUID id, String reason, CurrentUser owner) {
        String why = FoodTexts.required(reason, 300, "Indiquez le motif : il sera montré au client.");
        return forKitchen(change(id, of(kitchen.ofOwner(owner)), o -> o.refuse(why, clock.instant())));
    }

    @Transactional
    KitchenOrder ready(UUID id, CurrentUser owner) {
        return forKitchen(change(id, of(kitchen.ofOwner(owner)), o -> o.ready(clock.instant())));
    }

    @Transactional
    KitchenOrder cancelByRestaurant(UUID id, String reason, CurrentUser owner) {
        return forKitchen(cancel(id, of(kitchen.ofOwner(owner)), FoodOrder.Actor.RESTAURANT, reason, owner));
    }

    private static java.util.function.Predicate<FoodOrder> of(Restaurant r) {
        return o -> o.restaurantId().equals(r.id());
    }

    private static final ZoneId CAMEROON = ZoneId.of("Africa/Douala");

    /** Repas livrés dans le mois (heure du Cameroun) : ce qu'Izimboa garde, et ce qui revient au restaurant. */
    record Amounts(UUID restaurantId, String name, String phone, long orders, long mealsXaf, long commissionXaf, long payoutXaf) {}

    @Transactional(readOnly = true)
    List<Amounts> amounts(YearMonth month) {
        var from = month.atDay(1).atStartOfDay(CAMEROON).toInstant();
        var to = month.plusMonths(1).atDay(1).atStartOfDay(CAMEROON).toInstant();
        return orders.totals(from, to).stream().map(t -> {
            var s = restaurants.findById(t.restaurantId()).orElseThrow().sheet();
            return new Amounts(t.restaurantId(), s.name(), s.phone(), t.orders(), t.meals(), t.commission(), t.meals() - t.commission());
        }).sorted(java.util.Comparator.comparingLong(Amounts::payoutXaf).reversed()).toList();
    }

    @Transactional(readOnly = true)
    Amounts amountsOf(YearMonth month, CurrentUser owner) {
        var r = kitchen.ofOwner(owner);
        return amounts(month).stream().filter(a -> a.restaurantId().equals(r.id())).findFirst()
                .orElseGet(() -> new Amounts(r.id(), r.sheet().name(), r.sheet().phone(), 0, 0, 0, 0));
    }

    // ---- Équipe ----

    @Transactional(readOnly = true)
    List<StaffOrder> latest() {
        return orders.findTop200ByOrderByCreatedAtDesc().stream().map(this::forStaff).toList();
    }

    @Transactional
    StaffOrder cancelByStaff(UUID id, String reason, CurrentUser staff) {
        return forStaff(cancel(id, o -> true, FoodOrder.Actor.STAFF, reason, staff));
    }

    // ---- Changements ----

    private FoodOrder change(UUID id, java.util.function.Predicate<FoodOrder> allowed, Consumer<FoodOrder> action) {
        var o = orders.lock(id).filter(allowed).orElseThrow(Orders::notFound);
        action.accept(o);
        return orders.saveAndFlush(o);
    }

    /**
     * Annule aussi la livraison, avant de réserver la commande : une étape du livreur réserve les deux dans le même
     * ordre (livraison, puis commande), donc jamais d'attente croisée.
     */
    private FoodOrder cancel(UUID id, java.util.function.Predicate<FoodOrder> allowed, FoodOrder.Actor by, String reason, CurrentUser user) {
        String why = FoodTexts.required(reason, 300, "Indiquez le motif : il sera montré au client.");
        var deliveryId = orders.deliveryOf(id).orElse(null);
        if (deliveryId != null) {
            String step = deliveries.state(deliveryId).map(PartnerDeliveries.State::status).orElse("");
            if (!step.equals("CREATED") && !step.equals("ASSIGNED")) {
                throw FoodTexts.conflict("food-invalid-step", "Le livreur a déjà pris la commande : contactez Izimboa.");
            }
            deliveries.cancel(deliveryId, why, user.id());
        }
        return change(id, allowed, o -> {
            if (!java.util.Objects.equals(o.deliveryId(), deliveryId)) {
                throw FoodTexts.conflict("food-try-again", "La commande vient de changer. Réessayez.");
            }
            o.cancel(by, why, clock.instant());
        });
    }

    /** Étape franchie par le livreur dans Izimboa Pro, ou par l'équipe. Même transaction que l'étape. */
    @EventListener
    void onDelivery(DeliveryStep step) {
        orders.lockByDelivery(step.deliveryId()).ifPresent(o -> o.deliveryMoved(step.status(), step.courierId(), clock.instant()));
    }

    /** Un tour de la tâche de fond : réponses en retard, livreurs à chercher. Chaque commande à part. */
    void tick() {
        Instant now = clock.instant();
        for (UUID id : orders.due(now, now.minus(SEARCH_TOO_LONG))) {
            try {
                transaction.executeWithoutResult(t -> advance(id));
            } catch (RuntimeException e) {
                log.warn("Commande de repas {} : {}", id, e.getMessage());
            }
        }
    }

    private void advance(UUID id) {
        Instant now = clock.instant();
        var o = orders.lock(id).orElseThrow();
        var r = restaurants.findById(o.restaurantId()).orElseThrow();
        if (o.missed(now)) {
            r.accepting(false, now); // personne devant l'écran : les clients suivants n'attendent pas pour rien
        } else if (o.needsCourier(now)) {
            var s = r.sheet();
            var to = o.dropoff();
            o.searching(deliveries.create(new PartnerDeliveries.Order(r.id(), o.reference(),
                    new PartnerDeliveries.Stop(r.at(), s.name() + ", " + s.address(), pickupHint(o, s.landmark()), s.phone()),
                    new PartnerDeliveries.Stop(to.at(), to.address(), to.landmark(), o.clientPhone()),
                    o.clientName(), "Repas " + o.reference() + " · " + s.name(), o.deliveryFeeXaf(), o.totalXaf())), now);
            log.info("Commande {} : recherche d'un livreur", o.reference());
        } else if ("CREATED".equals(o.deliveryStatus())) {
            o.warnedTeam();
            team.noCourier(o, r.sheet().name());
        }
    }

    /** Le livreur dit ce numéro au comptoir. */
    private static String pickupHint(FoodOrder o, String landmark) {
        return "Commande " + o.reference() + (landmark == null ? "" : " · " + landmark);
    }

    // ---- Vues ----

    record LineView(String name, int quantity, long priceXaf, String note) {}

    record Person(String name, String phone) {}

    record Place(UUID id, String name, String phone, double lat, double lng, String address) {}

    record Dropoff(double lat, double lng, String address, String landmark) {}

    /** {@code deliveryStep} : NONE, SEARCHING, ASSIGNED (le livreur va au restaurant), ON_THE_WAY, FAILED (client injoignable). */
    enum DeliveryStepView { NONE, SEARCHING, ASSIGNED, ON_THE_WAY, FAILED }

    /** {@code handoverCode} : à donner au livreur contre le repas. */
    record ClientOrder(UUID id, String reference, long version, FoodOrder.Status status, Place restaurant, List<LineView> lines,
                       long mealsXaf, long deliveryFeeXaf, long totalXaf, Dropoff dropoff, String note, DeliveryStepView deliveryStep,
                       Person courier, String handoverCode, boolean canCancel, FoodOrder.Actor endedBy, String reason, Integer stars,
                       Instant createdAt, Instant answerBy, Instant readyAt, Instant endedAt, Instant now) {}

    /** {@code payoutXaf} : ce qui revient au restaurant une fois la commande livrée. */
    record KitchenOrder(UUID id, String reference, FoodOrder.Status status, List<LineView> lines, String note, String clientName,
                        String clientPhone, long mealsXaf, long commissionXaf, long payoutXaf, DeliveryStepView deliveryStep,
                        Person courier, FoodOrder.Actor endedBy, String reason, Integer stars, String ratingComment,
                        Instant createdAt, Instant answerBy, Instant readyAt, Instant endedAt) {}

    record StaffOrder(KitchenOrder order, String restaurantName, String restaurantPhone, String dropoffAddress, long deliveryFeeXaf,
                      long totalXaf, UUID deliveryId, String deliveryReference, boolean courierLate) {}

    private ClientOrder forClient(FoodOrder o) {
        var r = restaurants.findById(o.restaurantId()).orElseThrow();
        var s = r.sheet();
        var to = o.dropoff();
        String code = o.active() && o.deliveryId() != null ? deliveries.state(o.deliveryId()).map(PartnerDeliveries.State::handoverCode).orElse(null) : null;
        return new ClientOrder(o.id(), o.reference(), o.version(), o.status(), new Place(r.id(), s.name(), s.phone(), r.at().lat(), r.at().lng(), s.address()),
                lineViews(o), o.mealsXaf(), o.deliveryFeeXaf(), o.totalXaf(), new Dropoff(to.at().lat(), to.at().lng(), to.address(), to.landmark()),
                o.note(), step(o), courier(o), code, o.status() == FoodOrder.Status.SENT, o.endedBy(), o.reason(), o.stars(), o.createdAt(),
                o.answerBy(), o.readyAt(), o.endedAt(), clock.instant());
    }

    private KitchenOrder forKitchen(FoodOrder o) {
        return new KitchenOrder(o.id(), o.reference(), o.status(), lineViews(o), o.note(), o.clientName(), o.active() ? o.clientPhone() : null,
                o.mealsXaf(), o.commissionXaf(), o.mealsXaf() - o.commissionXaf(), step(o), courier(o), o.endedBy(), o.reason(), o.stars(),
                o.ratingComment(), o.createdAt(), o.answerBy(), o.readyAt(), o.endedAt());
    }

    private StaffOrder forStaff(FoodOrder o) {
        var s = restaurants.findById(o.restaurantId()).orElseThrow().sheet();
        boolean late = o.active() && "CREATED".equals(o.deliveryStatus()) && o.searchingSince().plus(SEARCH_TOO_LONG).isBefore(clock.instant());
        return new StaffOrder(forKitchen(o), s.name(), s.phone(), o.dropoff().address(), o.deliveryFeeXaf(), o.totalXaf(), o.deliveryId(),
                o.deliveryId() == null ? null : deliveries.state(o.deliveryId()).map(PartnerDeliveries.State::reference).orElse(null), late);
    }

    private static List<LineView> lineViews(FoodOrder o) {
        return o.lines().stream().map(l -> new LineView(l.name(), l.quantity(), l.priceXaf(), l.note())).toList();
    }

    private static DeliveryStepView step(FoodOrder o) {
        if (o.deliveryStatus() == null) return DeliveryStepView.NONE;
        return switch (o.deliveryStatus()) {
            case "CREATED" -> DeliveryStepView.SEARCHING;
            case "ASSIGNED" -> DeliveryStepView.ASSIGNED;
            case "FAILED" -> DeliveryStepView.FAILED;
            default -> DeliveryStepView.ON_THE_WAY;
        };
    }

    /** Le téléphone du livreur n'est plus montré une fois la commande terminée. */
    private Person courier(FoodOrder o) {
        if (o.courierId() == null) return null;
        return fleet.identity(o.courierId()).map(c -> new Person(c.name(), o.active() ? c.phone() : null)).orElse(null);
    }

    private static DeliveryProblem notFound() { return FoodTexts.notFound("Commande introuvable."); }
}
