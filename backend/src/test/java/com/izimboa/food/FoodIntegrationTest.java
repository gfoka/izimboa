package com.izimboa.food;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.izimboa.PostgresIntegrationTest;
import com.izimboa.common.ServiceStates;
import com.izimboa.common.ServiceStates.State;
import com.izimboa.delivery.dispatch.DispatchService;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Eat (décision 89) : du restaurant qui s'inscrit au repas livré, en direct. Scène à Yaoundé, au sud, loin des autres tests. */
class FoodIntegrationTest extends PostgresIntegrationTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1, 1, 0};
    static final String NEAR = "?lat=3.8400&lng=11.4900";

    @Autowired MockMvc mvc;
    @Autowired Orders orders;
    @Autowired DispatchService dispatch;
    @Autowired ServiceStates services;
    @Autowired JdbcTemplate db;

    final UUID adminId = UUID.randomUUID();
    final RequestPostProcessor admin = user(adminId, "admin");
    final UUID ownerId = UUID.randomUUID();
    final RequestPostProcessor owner = user(ownerId, "client");
    final UUID clientId = UUID.randomUUID();
    final RequestPostProcessor client = user(clientId, "client");
    final UUID riderId = UUID.randomUUID();
    final RequestPostProcessor rider = user(riderId, "livreur");

    String restaurant;
    String dish;

    ResultActions send(MockHttpServletRequestBuilder r, RequestPostProcessor who, String body) throws Exception {
        return mvc.perform(r.with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    static String json(ResultActions r) throws Exception { return r.andReturn().getResponse().getContentAsString(); }

    @BeforeEach
    void open() { services.set(ServiceStates.EAT, State.OPEN, adminId); }

    @AfterEach
    void clean() {
        services.set(ServiceStates.EAT, State.HIDDEN, adminId);
        db.update("update delivery.courier_presence set online = false");
        db.update("update food.food_order set status = 'CANCELLED' where status in ('SENT','ACCEPTED','READY','ON_THE_WAY')");
        db.update("update delivery.delivery set status = 'CANCELLED' where status not in ('DELIVERED','RETURNED','CANCELLED') and sender_id in (select id from food.restaurant)");
        db.update("update food.restaurant set accepting = false");
    }

    void openRestaurant() throws Exception {
        mvc.perform(get("/v1/food/mine").with(owner)).andExpect(status().isNoContent());
        for (String country : new String[] {"", "\"country\":\"GA\","}) { // pays oublié, puis pas encore autorisé (décision 90)
            send(put("/v1/food/mine"), owner, """
                    {"name":"Chez Mama","phone":"699000031",%s"lat":3.8300,"lng":11.4900,"address":"Mvog-Betsi"}""".formatted(country))
                    .andExpect(status().isUnprocessableContent());
        }
        restaurant = JsonPath.read(json(send(put("/v1/food/mine"), owner, """
                {"name":"Chez Mama","cuisine":"Camerounaise","phone":"699000031","country":"CM","lat":3.8300,"lng":11.4900,
                 "address":"Mvog-Betsi","landmark":"Face à la pharmacie","prepMinutes":30}""").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))), "$.id");
        mvc.perform(post("/v1/food/mine/submit").with(owner)).andExpect(status().isUnprocessableContent()); // carte vide
        dish = JsonPath.read(json(send(post("/v1/food/mine/dishes"), owner,
                "{\"section\":\"Plats\",\"name\":\"Ndolè\",\"priceXaf\":2500}").andExpect(status().isOk())), "$.dishes[0].id");
        send(put("/v1/food/mine/accepting"), owner, "{\"accepting\":true}").andExpect(status().isUnprocessableContent()); // pas encore vérifié
        mvc.perform(post("/v1/food/mine/submit").with(owner)).andExpect(jsonPath("$.status").value("PENDING"));
        String decision = "/v1/food/admin/restaurants/" + restaurant + "/decision";
        send(post(decision), owner, "{\"approve\":true,\"commissionPercent\":0}").andExpect(status().isForbidden());
        send(post(decision), admin, "{\"approve\":true}").andExpect(status().isUnprocessableContent()); // commission à fixer
        send(post(decision), admin, "{\"approve\":true,\"commissionPercent\":10}").andExpect(jsonPath("$.status").value("APPROVED"));
        send(put("/v1/food/mine/accepting"), owner, "{\"accepting\":true}").andExpect(jsonPath("$.open").value(true));
    }

    String basket(int quantity, String more) {
        return """
                {"restaurantId":"%s","items":[{"dishId":"%s","quantity":%d,"note":"Sans piment"}],"dropoff":{"lat":3.8400,"lng":11.4900},
                 "dropoffAddress":"Carrefour Biyem-Assi","name":"Awa","phone":"699000032"%s}""".formatted(restaurant, dish, quantity, more);
    }

    String order() throws Exception {
        return JsonPath.read(json(send(post("/v1/food/orders"), client, basket(2, "")).andExpect(status().isOk())), "$.id");
    }

    void riderOnline() throws Exception {
        String file = json(mvc.perform(get("/v1/delivery/onboarding").with(rider)).andExpect(status().isOk()));
        send(put("/v1/delivery/onboarding/profile"), rider, "{\"firstName\":\"Jean\",\"lastName\":\"Mbarga\"}").andExpect(status().isOk());
        for (String code : JsonPath.<List<String>>read(file, "$.documents[*].type.code")) {
            var req = multipart("/v1/delivery/onboarding/documents/" + code);
            for (Integer page : JsonPath.<List<Integer>>read(file, "$.documents[?(@.type.code == '" + code + "')].type.pages[*].id")) {
                req.file(new MockMultipartFile("page-" + page, "p.jpg", "image/jpeg", JPEG));
            }
            mvc.perform(req.param("number", UUID.randomUUID().toString().substring(0, 12)).param("expiresOn", LocalDate.now().plusYears(1).toString())
                    .with(rider)).andExpect(status().isOk());
        }
        mvc.perform(post("/v1/delivery/couriers/" + riderId + "/activate").with(admin)).andExpect(status().isOk());
        send(post("/v1/delivery/courier/online"), rider, "{\"position\":{\"lat\":3.8305,\"lng\":11.4905,\"accuracy\":8,\"recordedAt\":\"%s\"}}"
                .formatted(Instant.now())).andExpect(status().isOk());
    }

    ResultActions live() throws Exception { return mvc.perform(get("/v1/food/mine/live").with(owner)).andExpect(status().isOk()); }

    ResultActions followed(String id) throws Exception { return mvc.perform(get("/v1/food/orders/" + id).with(client)).andExpect(status().isOk()); }

    @Test
    void duPanierAuRepasLivre() throws Exception {
        openRestaurant();
        riderOnline();

        // 1. Le client voit le restaurant ouvert et le prix de la livraison depuis son adresse.
        long fee = JsonPath.<Integer>read(json(mvc.perform(get("/v1/food/restaurants/" + restaurant + NEAR)).andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant.open").value(true)).andExpect(jsonPath("$.dishes[0].priceXaf").value(2500))), "$.restaurant.deliveryFeeXaf");
        mvc.perform(get("/v1/food/restaurants" + NEAR)).andExpect(jsonPath("$[?(@.id == '" + restaurant + "')]").isNotEmpty());
        mvc.perform(get("/v1/food/restaurants?lat=4.05&lng=9.70")).andExpect(jsonPath("$[?(@.id == '" + restaurant + "')]").isEmpty());

        // 2. Il commande : total vérifié, double appui sans double commande.
        long total = 5000 + fee;
        send(post("/v1/food/orders"), client, basket(2, ",\"expectedTotalXaf\":1")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("food-price-changed"));
        String body = basket(2, ",\"expectedTotalXaf\":" + total);
        String id = JsonPath.read(json(send(post("/v1/food/orders").header("Idempotency-Key", "k1"), client, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT")).andExpect(jsonPath("$.totalXaf").value(total))), "$.id");
        send(post("/v1/food/orders").header("Idempotency-Key", "k1"), client, body).andExpect(jsonPath("$.id").value(id));

        // 3. Le restaurant la voit et la valide ; personne d'autre ne peut.
        live().andExpect(jsonPath("$.orders.length()").value(1)).andExpect(jsonPath("$.orders[0].lines[0].note").value("Sans piment"))
                .andExpect(jsonPath("$.orders[0].payoutXaf").value(4500));
        send(post("/v1/food/mine/orders/" + id + "/accept"), client, "{}").andExpect(status().isNotFound());
        send(post("/v1/food/mine/orders/" + id + "/accept"), owner, "{\"prepMinutes\":30}").andExpect(jsonPath("$.status").value("ACCEPTED"));
        send(post("/v1/food/mine/orders/" + id + "/accept"), owner, "{}").andExpect(status().isConflict());
        mvc.perform(post("/v1/food/orders/" + id + "/cancel").with(client)).andExpect(status().isConflict());

        // 4. Pas de livreur tout de suite (30 min de préparation) ; « prêt » le fait chercher.
        orders.tick();
        followed(id).andExpect(jsonPath("$.deliveryStep").value("NONE"));
        mvc.perform(post("/v1/food/mine/orders/" + id + "/ready").with(owner)).andExpect(jsonPath("$.status").value("READY"));
        orders.tick();
        orders.tick();
        String code = JsonPath.read(json(followed(id).andExpect(jsonPath("$.deliveryStep").value("SEARCHING"))), "$.handoverCode");
        assertThat(db.queryForObject("select count(*) from delivery.delivery where sender_id = ?::uuid", Integer.class, restaurant)).isOne();

        // 5. Le livreur fait les mêmes étapes que pour un colis, dans Izimboa Pro, et encaisse repas et livraison.
        dispatch.runOnce();
        String offer = json(mvc.perform(get("/v1/delivery/courier/offers/current").with(rider)).andExpect(status().isOk()));
        mvc.perform(post("/v1/delivery/courier/offers/" + JsonPath.read(offer, "$.offerId") + "/accept").with(rider)).andExpect(status().isOk());
        live().andExpect(jsonPath("$.orders[0].courier.name").value("Jean Mbarga")).andExpect(jsonPath("$.orders[0].deliveryStep").value("ASSIGNED"));
        mvc.perform(get("/v1/food/orders/" + id + "/courier-position").with(client)).andExpect(status().isNoContent());
        String parcel = db.queryForObject("select delivery_id::text from food.food_order where id = ?::uuid", String.class, id);
        assertThat(db.queryForObject("select cod_amount_xaf from delivery.delivery where id = ?::uuid", Long.class, parcel)).isEqualTo(total);
        send(post("/v1/delivery/deliveries/" + parcel + "/pickup"), rider, "{\"lat\":3.8300,\"lng\":11.4900}").andExpect(status().isOk());
        followed(id).andExpect(jsonPath("$.status").value("ON_THE_WAY"));
        mvc.perform(get("/v1/food/orders/" + id + "/courier-position").with(client)).andExpect(status().isOk());
        mvc.perform(get("/v1/food/orders/" + id).with(user(UUID.randomUUID(), "client"))).andExpect(status().isNotFound());
        send(post("/v1/food/mine/orders/" + id + "/cancel"), owner, "{\"reason\":\"Trop tard\"}").andExpect(status().isConflict());
        mvc.perform(post("/v1/delivery/deliveries/" + parcel + "/depart").with(rider)).andExpect(status().isOk());
        send(post("/v1/delivery/deliveries/" + parcel + "/deliver"), rider,
                "{\"code\":\"" + code + "\",\"codCollected\":true,\"lat\":3.84,\"lng\":11.49}").andExpect(status().isOk());

        // 6. Livré : téléphones cachés, une seule note, historique du restaurant.
        followed(id).andExpect(jsonPath("$.status").value("DELIVERED")).andExpect(jsonPath("$.courier.phone").doesNotExist());
        send(post("/v1/food/orders/" + id + "/rating"), client, "{\"stars\":4,\"comment\":\"Très bon\"}").andExpect(jsonPath("$.stars").value(4));
        send(post("/v1/food/orders/" + id + "/rating"), client, "{\"stars\":1}").andExpect(status().isUnprocessableContent());
        mvc.perform(get("/v1/food/restaurants/" + restaurant)).andExpect(jsonPath("$.restaurant.rating").value(4.0));
        mvc.perform(get("/v1/food/mine/orders").with(owner)).andExpect(jsonPath("$[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$[0].clientPhone").doesNotExist());
        mvc.perform(get("/v1/food/admin/orders").with(admin)).andExpect(jsonPath("$[0].order.id").value(id));

        String month = "?month=" + YearMonth.now(ZoneId.of("Africa/Douala"));
        mvc.perform(get("/v1/food/mine/amounts" + month).with(owner)).andExpect(jsonPath("$.orders").value(1))
                .andExpect(jsonPath("$.commissionXaf").value(500)).andExpect(jsonPath("$.payoutXaf").value(4500));
        mvc.perform(get("/v1/food/admin/amounts" + month).with(admin)).andExpect(jsonPath("$[?(@.restaurantId == '" + restaurant + "')].payoutXaf").value(4500));
        mvc.perform(get("/v1/food/admin/amounts" + month).with(owner)).andExpect(status().isForbidden());

        // 7. Le client puis le restaurateur suppriment leur compte : les montants restent, pas les personnes.
        mvc.perform(delete("/v1/me").with(client)).andExpect(status().isNoContent());
        var left = db.queryForMap("select * from food.food_order where id = ?::uuid", id);
        assertThat(left.values().toString()).doesNotContain("Awa").doesNotContain("699000032").doesNotContain("Biyem").doesNotContain("Très bon");
        assertThat(left.get("meals_xaf")).isEqualTo(5000L);
        assertThat(db.queryForMap("select * from delivery.delivery where id = ?::uuid", parcel).values().toString())
                .doesNotContain("Awa").doesNotContain("699000032").doesNotContain("Biyem");
        mvc.perform(delete("/v1/me").with(owner)).andExpect(status().isNoContent());
        assertThat(db.queryForMap("select * from food.restaurant where id = ?::uuid", restaurant).values().toString())
                .doesNotContain("Mama").doesNotContain("699000031").doesNotContain("Mvog");
    }

    /** Le cœur d'Eat : l'écran du restaurant et celui du client attendent, et se réveillent seuls. */
    @Test
    void lesEcransSeReveillentEnDirect() throws Exception {
        openRestaurant();
        String stamp = JsonPath.read(json(live().andExpect(jsonPath("$.orders.length()").value(0))), "$.stamp");
        var screen = CompletableFuture.supplyAsync(() -> waitFor("/v1/food/mine/live?wait=25&known=" + stamp, owner));
        TimeUnit.MILLISECONDS.sleep(1500);
        assertThat(screen).isNotDone();
        Instant sent = Instant.now();
        String id = order();
        assertThat(JsonPath.<String>read(screen.get(5, TimeUnit.SECONDS), "$.orders[0].id")).isEqualTo(id);
        assertThat(Duration.between(sent, Instant.now())).isLessThan(Duration.ofSeconds(4));

        int version = JsonPath.read(json(followed(id)), "$.version");
        var phone = CompletableFuture.supplyAsync(() -> waitFor("/v1/food/orders/" + id + "?wait=25&known=" + version, client));
        TimeUnit.MILLISECONDS.sleep(500);
        assertThat(phone).isNotDone();
        send(post("/v1/food/mine/orders/" + id + "/refuse"), owner, "{\"reason\":\"Plus de ndolè\"}").andExpect(status().isOk());
        assertThat(JsonPath.<String>read(phone.get(5, TimeUnit.SECONDS), "$.reason")).isEqualTo("Plus de ndolè");
    }

    String waitFor(String url, RequestPostProcessor who) {
        try {
            return json(mvc.perform(get(url).with(who)).andExpect(status().isOk()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void sansReponseLaCommandeTombeEtLeRestaurantSeFerme() throws Exception {
        openRestaurant();
        String id = order();
        orders.tick();
        followed(id).andExpect(jsonPath("$.status").value("SENT"));
        db.update("update food.food_order set answer_by = now() - interval '1 second' where id = ?::uuid", id);
        orders.tick();
        followed(id).andExpect(jsonPath("$.status").value("MISSED"));
        mvc.perform(get("/v1/food/restaurants/" + restaurant)).andExpect(jsonPath("$.restaurant.open").value(false));
        send(post("/v1/food/orders"), client, basket(1, "")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("food-restaurant-closed"));

        // Rouvert, puis écran éteint depuis 3 minutes : fermé pour les clients ; l'écran revient : ouvert.
        send(put("/v1/food/mine/accepting"), owner, "{\"accepting\":true}").andExpect(jsonPath("$.open").value(true));
        db.update("update food.restaurant set last_seen_at = now() - interval '3 minutes' where id = ?::uuid", restaurant);
        mvc.perform(get("/v1/food/restaurants/" + restaurant)).andExpect(jsonPath("$.restaurant.open").value(false));
        live().andExpect(jsonPath("$.open").value(true));
    }

    @Test
    void annulerEtPrevenirLEquipe() throws Exception {
        openRestaurant();
        String id = order();
        mvc.perform(delete("/v1/me").with(client)).andExpect(status().isConflict());
        mvc.perform(delete("/v1/me").with(owner)).andExpect(status().isConflict());
        mvc.perform(post("/v1/food/orders/" + id + "/cancel").with(client)).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.endedBy").value("CLIENT"));

        // Le restaurant annule pendant la recherche d'un livreur : la livraison s'arrête aussi.
        String second = order();
        send(post("/v1/food/mine/orders/" + second + "/accept"), owner, "{\"prepMinutes\":5}").andExpect(status().isOk());
        orders.tick();
        db.update("update food.food_order set searching_since = now() - interval '11 minutes' where id = ?::uuid", second);
        mvc.perform(get("/v1/food/admin/orders").with(admin)).andExpect(jsonPath("$[0].courierLate").value(true));
        orders.tick();
        assertThat(db.queryForObject("select team_warned from food.food_order where id = ?::uuid", Boolean.class, second)).isTrue();
        send(post("/v1/food/mine/orders/" + second + "/cancel"), owner, "{\"reason\":\"Coupure de gaz\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.endedBy").value("RESTAURANT"));
        assertThat(db.queryForObject("select status from delivery.delivery where id = (select delivery_id from food.food_order where id = ?::uuid)", String.class, second))
                .isEqualTo("CANCELLED");

        // L'équipe annule la livraison depuis ses outils : la commande suit.
        String third = order();
        send(post("/v1/food/mine/orders/" + third + "/accept"), owner, "{\"prepMinutes\":5}").andExpect(status().isOk());
        orders.tick();
        String parcel = db.queryForObject("select delivery_id::text from food.food_order where id = ?::uuid", String.class, third);
        send(post("/v1/delivery/deliveries/" + parcel + "/cancel"), admin, "{\"reason\":\"Pluie\"}").andExpect(status().isOk());
        followed(third).andExpect(jsonPath("$.status").value("CANCELLED")).andExpect(jsonPath("$.endedBy").value("STAFF"));
    }

    @Test
    void masqueAuxClientsMaisLEquipeEtLeRestaurantPreparent() throws Exception {
        services.set(ServiceStates.EAT, State.SOON, adminId);
        openRestaurant();
        mvc.perform(get("/v1/food/config")).andExpect(jsonPath("$.open").value(false));
        mvc.perform(get("/v1/food/config").with(admin)).andExpect(jsonPath("$.open").value(true)).andExpect(jsonPath("$.testing").value(true));
        mvc.perform(get("/v1/food/restaurants" + NEAR)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/v1/food/restaurants/" + restaurant).with(client)).andExpect(status().isForbidden());
        send(post("/v1/food/orders"), client, basket(1, "")).andExpect(status().isForbidden());
        send(post("/v1/food/orders"), admin, basket(1, "")).andExpect(status().isOk());
        mvc.perform(get("/v1/food/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/food/admin/restaurants").with(client)).andExpect(status().isForbidden());
    }

    @Test
    void photosEtCarte() throws Exception {
        openRestaurant();
        mvc.perform(multipart("/v1/food/mine/dishes/" + dish + "/photo").file(new MockMultipartFile("photo", "p.jpg", "image/jpeg", "<svg/>".getBytes())).with(owner))
                .andExpect(status().isUnprocessableContent());
        String path = JsonPath.read(json(mvc.perform(multipart("/v1/food/mine/dishes/" + dish + "/photo")
                .file(new MockMultipartFile("photo", "p.jpg", "image/jpeg", JPEG)).with(owner)).andExpect(status().isOk())), "$.dishes[0].photo");
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/jpeg"));
        send(put("/v1/food/mine/dishes/" + dish), client, "{\"name\":\"x\",\"priceXaf\":1}").andExpect(status().isNotFound());
        send(put("/v1/food/mine/dishes/" + dish), owner, "{\"section\":\"Plats\",\"name\":\"Ndolè\",\"priceXaf\":3000,\"available\":false}").andExpect(status().isOk());
        send(post("/v1/food/orders"), client, basket(1, "")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("food-dish-unavailable"));
        mvc.perform(delete("/v1/food/mine/dishes/" + dish).with(owner)).andExpect(jsonPath("$.dishes.length()").value(0));
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }
}
