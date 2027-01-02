package com.izimboa.food;

import com.izimboa.common.Countries;
import com.izimboa.common.CurrentUser;
import com.izimboa.common.Phones;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.DeliveryProperties;
import com.izimboa.delivery.PartnerDeliveries;
import com.izimboa.delivery.geo.GeoPoint;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les restaurants et leur carte : vus par les clients, tenus par les restaurateurs, vérifiés par l'équipe. */
@Service
class Restaurants {

    private static final int MAX_DISHES = 200;
    private static final long MAX_PRICE_XAF = 500_000;

    private final RestaurantRepository restaurants;
    private final DishRepository dishes;
    private final FoodPhotoRepository photos;
    private final FoodOrderRepository orders;
    private final PartnerDeliveries deliveries;
    private final DeliveryProperties areas;
    private final Countries countries;
    private final FoodOpening opening;
    private final TeamNotes team;
    private final Clock clock;

    Restaurants(RestaurantRepository restaurants, DishRepository dishes, FoodPhotoRepository photos, FoodOrderRepository orders,
                PartnerDeliveries deliveries, DeliveryProperties areas, Countries countries, FoodOpening opening, TeamNotes team, Clock clock) {
        this.restaurants = restaurants;
        this.dishes = dishes;
        this.photos = photos;
        this.orders = orders;
        this.deliveries = deliveries;
        this.areas = areas;
        this.countries = countries;
        this.opening = opening;
        this.team = team;
        this.clock = clock;
    }

    // ---- Clients ----

    /**
     * {@code open} : commande possible maintenant. {@code deliveryFeeXaf} et {@code distanceMeters} : null sans adresse de
     * livraison, ou si elle est trop loin. {@code photo} : chemin de l'image dans l'API, ou null.
     */
    record Card(UUID id, String name, String cuisine, String description, String address, boolean open, int prepMinutes,
                String photo, Double rating, long ratingCount, Integer distanceMeters, Long deliveryFeeXaf) {}

    record DishView(UUID id, String section, String name, String description, long priceXaf, boolean available, String photo) {}

    record Menu(Card restaurant, List<DishView> dishes) {}

    /** Restaurants qui livrent à cette adresse (tous, sans adresse) : ouverts d'abord, puis les plus proches. */
    @Transactional(readOnly = true)
    List<Card> browse(CurrentUser userOrNull, GeoPoint dropoffOrNull) {
        if (!opening.openFor(userOrNull)) return List.of();
        return cards(restaurants.findByStatus(Restaurant.Status.APPROVED), dropoffOrNull).stream()
                .filter(c -> dropoffOrNull == null || c.deliveryFeeXaf() != null)
                .sorted(Comparator.comparing((Card c) -> !c.open())
                        .thenComparing(Card::distanceMeters, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Card::name))
                .toList();
    }

    @Transactional(readOnly = true)
    Menu menu(UUID id, CurrentUser userOrNull, GeoPoint dropoffOrNull) {
        if (!opening.openFor(userOrNull)) throw FoodTexts.closed();
        var r = restaurants.findById(id).filter(x -> x.status() == Restaurant.Status.APPROVED)
                .orElseThrow(() -> FoodTexts.notFound("Restaurant introuvable."));
        return new Menu(cards(List.of(r), dropoffOrNull).getFirst(), dishesOf(id));
    }

    private List<Card> cards(Collection<Restaurant> rows, GeoPoint dropoffOrNull) {
        if (rows.isEmpty()) return List.of();
        Instant now = clock.instant();
        Map<UUID, PartnerDeliveries.Fee> fees = dropoffOrNull == null ? Map.of()
                : deliveries.fees(rows.stream().collect(Collectors.toMap(Restaurant::id, Restaurant::at)), dropoffOrNull);
        var ratings = ratings(rows);
        return rows.stream().map(r -> {
            var s = r.sheet();
            var fee = fees.get(r.id());
            var rating = ratings.get(r.id());
            return new Card(r.id(), s.name(), s.cuisine(), s.description(), s.address(), r.open(now), s.prepMinutes(),
                    photoPath(r.id(), r.photoAt()), rating == null ? null : rating.average(), rating == null ? 0 : rating.count(),
                    fee == null ? null : fee.distanceMeters(), fee == null ? null : fee.priceXaf());
        }).toList();
    }

    private Map<UUID, FoodOrderRepository.Rating> ratings(Collection<Restaurant> rows) {
        return orders.ratings(rows.stream().map(Restaurant::id).toList()).stream()
                .collect(Collectors.toMap(FoodOrderRepository.Rating::restaurantId, Function.identity()));
    }

    private List<DishView> dishesOf(UUID restaurantId) {
        return dishes.findByRestaurantIdOrderByCreatedAtAsc(restaurantId).stream().map(Restaurants::view).toList();
    }

    private static DishView view(Dish d) {
        return new DishView(d.id(), d.section(), d.name(), d.description(), d.priceXaf(), d.available(), photoPath(d.id(), d.photoAt()));
    }

    /** L'adresse change avec la photo : elle peut être gardée longtemps par les téléphones. */
    private static String photoPath(UUID id, Instant at) {
        return at == null ? null : "/v1/food/photos/" + id + "?v=" + at.toEpochMilli();
    }

    @Transactional(readOnly = true)
    FoodPhoto photo(UUID id) {
        return photos.findById(id).orElseThrow(() -> FoodTexts.notFound("Photo introuvable."));
    }

    // ---- Restaurateur ----

    record SheetInput(String name, String cuisine, String description, String phone, String country, Double lat, Double lng, String address,
                      String landmark, Integer prepMinutes) {}

    record DishInput(String section, String name, String description, Long priceXaf, Boolean available) {}

    /** Fiche vue par son restaurateur et par l'équipe. {@code open} : les clients peuvent commander en ce moment. */
    record OwnerView(UUID id, UUID ownerId, String name, String cuisine, String description, String phone, String country, double lat, double lng,
                     String address, String landmark, int prepMinutes, Restaurant.Status status, String reason,
                     Integer commissionPercent, boolean accepting, boolean open, String photo, Double rating, long ratingCount,
                     List<DishView> dishes) {}

    /** Vide tant que ce compte n'a pas créé son restaurant. */
    @Transactional(readOnly = true)
    java.util.Optional<OwnerView> mine(CurrentUser owner) {
        return restaurants.findByOwnerId(owner.id()).map(this::ownerView);
    }

    /** Crée le restaurant au premier envoi, le corrige ensuite. */
    @Transactional
    OwnerView save(CurrentUser owner, SheetInput in) {
        Instant now = clock.instant();
        var r = restaurants.findByOwnerId(owner.id()).orElseGet(() -> new Restaurant(owner.id(), now));
        if (in.lat() == null || in.lng() == null) throw DeliveryProblem.invalid("Placez votre restaurant sur la carte.");
        if (areas.areaOf(in.lat(), in.lng()).isEmpty()) {
            throw DeliveryProblem.outsideServiceArea(String.join(", ", areas.serviceAreas().stream().map(DeliveryProperties.Area::name).toList()));
        }
        String country = FoodTexts.required(in.country(), 2, "Choisissez votre pays.");
        boolean kept = r.status() == Restaurant.Status.APPROVED && country.equals(r.sheet().country());
        if (!kept) requireOpen(country);
        int prep = in.prepMinutes() == null ? 20 : in.prepMinutes();
        checkPrep(prep);
        r.fill(new Restaurant.Sheet(FoodTexts.required(in.name(), 80, "Indiquez le nom du restaurant."), FoodTexts.clean(in.cuisine(), 80),
                FoodTexts.clean(in.description(), 300),
                Phones.normalize(in.phone()).orElseThrow(() -> DeliveryProblem.invalid("Indiquez le numéro de téléphone du restaurant.")), country,
                new GeoPoint(in.lat(), in.lng()), FoodTexts.required(in.address(), 200, "Indiquez l'adresse du restaurant."),
                FoodTexts.clean(in.landmark(), 200), prep), now);
        return ownerView(restaurants.saveAndFlush(r));
    }

    /** Pays autorisés seulement (décision 90). Un restaurant déjà accepté continue si son pays est décoché ensuite. */
    private void requireOpen(String country) {
        if (!countries.isOpen(country)) throw DeliveryProblem.invalid("Izimboa n'est pas encore ouvert dans ce pays.");
    }

    static void checkPrep(int minutes) {
        if (minutes < 5 || minutes > 90) throw DeliveryProblem.invalid("Le temps de préparation va de 5 à 90 minutes.");
    }

    @Transactional
    OwnerView submit(CurrentUser owner) {
        var r = ofOwner(owner);
        if (dishes.countByRestaurantId(r.id()) == 0) throw DeliveryProblem.invalid("Ajoutez au moins un plat à votre carte.");
        if (r.status() == Restaurant.Status.DRAFT || r.status() == Restaurant.Status.REFUSED) {
            requireOpen(r.sheet().country());
            r.submit(clock.instant());
            team.restaurantToReview(r);
        }
        return ownerView(r);
    }

    @Transactional
    OwnerView accepting(CurrentUser owner, boolean accepting) {
        var r = ofOwner(owner);
        if (accepting && r.status() != Restaurant.Status.APPROVED) {
            throw DeliveryProblem.invalid("Izimboa vérifie encore votre restaurant.");
        }
        r.accepting(accepting, clock.instant());
        restaurants.flush();
        if (accepting) {
            seen(r.id());
            r.justSeen(clock.instant());
        }
        return ownerView(r);
    }

    /** L'écran de commandes est connecté. */
    void seen(UUID restaurantId) {
        Instant now = clock.instant();
        restaurants.seen(restaurantId, now, now.minusSeconds(20));
    }

    @Transactional
    OwnerView saveDish(CurrentUser owner, UUID dishOrNull, DishInput in) {
        var r = ofOwner(owner);
        if (dishOrNull == null && dishes.countByRestaurantId(r.id()) >= MAX_DISHES) {
            throw DeliveryProblem.invalid("Votre carte est limitée à " + MAX_DISHES + " plats.");
        }
        if (in.priceXaf() == null || in.priceXaf() <= 0 || in.priceXaf() > MAX_PRICE_XAF) throw DeliveryProblem.invalid("Indiquez le prix du plat.");
        var d = dishOrNull == null ? new Dish(r.id(), clock.instant()) : dish(r, dishOrNull);
        String section = FoodTexts.clean(in.section(), 60);
        d.fill(section == null ? "Plats" : section, FoodTexts.required(in.name(), 80, "Indiquez le nom du plat."),
                FoodTexts.clean(in.description(), 300), in.priceXaf(), in.available() == null || in.available());
        dishes.saveAndFlush(d);
        return ownerView(r);
    }

    @Transactional
    OwnerView deleteDish(CurrentUser owner, UUID dishId) {
        var r = ofOwner(owner);
        var d = dish(r, dishId);
        if (d.photoAt() != null) photos.deleteById(d.id());
        dishes.delete(d);
        dishes.flush();
        return ownerView(r);
    }

    /** {@code dishOrNull} null : photo du restaurant. */
    @Transactional
    OwnerView savePhoto(CurrentUser owner, UUID dishOrNull, byte[] data) {
        var r = ofOwner(owner);
        UUID id = dishOrNull == null ? r.id() : dish(r, dishOrNull).id();
        photos.saveAndFlush(new FoodPhoto(id, data));
        if (dishOrNull == null) r.photo(clock.instant());
        else dish(r, dishOrNull).photo(clock.instant());
        return ownerView(r);
    }

    private Dish dish(Restaurant r, UUID id) {
        return dishes.findById(id).filter(d -> d.restaurantId().equals(r.id())).orElseThrow(() -> FoodTexts.notFound("Plat introuvable."));
    }

    Restaurant ofOwner(CurrentUser owner) {
        return restaurants.findByOwnerId(owner.id()).orElseThrow(() -> FoodTexts.notFound("Créez d'abord votre restaurant."));
    }

    // ---- Équipe ----

    @Transactional(readOnly = true)
    List<OwnerView> all() {
        return restaurants.findTop300ByOrderByUpdatedAtDesc().stream().map(this::ownerView).toList();
    }

    /** Accepter (avec la commission d'Izimboa) ou refuser ; refuser un restaurant en ligne le retire tout de suite. */
    @Transactional
    OwnerView decide(UUID id, boolean approve, Integer commissionPercent, String reason) {
        var r = restaurants.findById(id).orElseThrow(() -> FoodTexts.notFound("Restaurant introuvable."));
        if (approve) {
            if (commissionPercent == null || commissionPercent < 0 || commissionPercent > 100) {
                throw DeliveryProblem.invalid("Indiquez la commission d'Izimboa, entre 0 et 100 %.");
            }
            if (r.status() == Restaurant.Status.DRAFT) throw DeliveryProblem.invalid("Ce restaurant n'a pas encore envoyé sa fiche.");
            if (r.status() != Restaurant.Status.APPROVED) requireOpen(r.sheet().country());
            r.approve(commissionPercent, clock.instant());
        } else {
            r.refuse(FoodTexts.required(reason, 300, "Indiquez le motif : il sera montré au restaurant."), clock.instant());
        }
        return ownerView(r);
    }

    OwnerView ownerView(Restaurant r) {
        var s = r.sheet();
        var rating = ratings(List.of(r)).get(r.id());
        return new OwnerView(r.id(), r.ownerId(), s.name(), s.cuisine(), s.description(), s.phone(), s.country(), r.at().lat(), r.at().lng(), s.address(),
                s.landmark(), s.prepMinutes(), r.status(), r.reason(), r.commissionPercent(), r.accepting(), r.open(clock.instant()),
                photoPath(r.id(), r.photoAt()), rating == null ? null : rating.average(), rating == null ? 0 : rating.count(), dishesOf(r.id()));
    }
}
