package com.izimboa.ride;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.izimboa.PostgresIntegrationTest;
import com.izimboa.delivery.dispatch.DispatchService;
import com.izimboa.ride.trip.RideDispatch;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Trajet immédiat (décision 83) : dossier du chauffeur, prix, proposition, étapes, code. Scène à Yaoundé, loin des autres tests. */
class RideIntegrationTest extends PostgresIntegrationTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1, 1, 0};
    static final String TRIP = """
            "pickup":{"lat":3.8660,"lng":11.5160},"pickupAddress":"Poste centrale",
            "dropoff":{"lat":3.8900,"lng":11.5160},"dropoffAddress":"Bastos","phone":"699000021","name":"Awa"
            """;

    @Autowired MockMvc mvc;
    @Autowired RideDispatch rides;
    @Autowired DispatchService deliveries;
    @Autowired JdbcTemplate jdbc;

    final RequestPostProcessor admin = user(UUID.randomUUID(), "admin");
    final RequestPostProcessor client = user(UUID.randomUUID(), "client");
    final UUID driverId = UUID.randomUUID();
    final RequestPostProcessor driver = user(driverId, "livreur");

    ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder r, RequestPostProcessor who, String body) throws Exception {
        return mvc.perform(r.with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String json(ResultActions r) throws Exception { return r.andReturn().getResponse().getContentAsString(); }

    void settings(boolean open, Integer share, boolean car) throws Exception {
        send(put("/v1/rides/admin/settings"), admin, """
                {"ridesOpen":%s,"rentalsOpen":true,"driversOpen":true,"driverSharePercent":%s,"tariffs":[
                 {"category":"MOTO","active":false,"baseXaf":null,"perKmXaf":null,"minimumXaf":null},
                 {"category":"CAR","active":%s,"baseXaf":500,"perKmXaf":200,"minimumXaf":1000}]}""".formatted(open, share, car))
                .andExpect(status().isOk());
    }

    /** Tous les documents d'une liste (identité ou Course), envoyés comme le fait Izimboa Pro. */
    void upload(RequestPostProcessor who, String listJson) throws Exception {
        for (String code : JsonPath.<List<String>>read(listJson, "$.documents[*].type.code")) {
            var req = multipart("/v1/delivery/onboarding/documents/" + code);
            for (Integer page : JsonPath.<List<Integer>>read(listJson, "$.documents[?(@.type.code == '" + code + "')].type.pages[*].id")) {
                req.file(new MockMultipartFile("page-" + page, "p.jpg", "image/jpeg", JPEG));
            }
            mvc.perform(req.param("number", code + "-" + UUID.randomUUID().toString().substring(0, 8))
                    .param("expiresOn", LocalDate.now().plusYears(1).toString()).with(who)).andExpect(status().isOk());
        }
    }

    void becomeDriver(RequestPostProcessor who, UUID id, String plate) throws Exception {
        String base = json(mvc.perform(get("/v1/delivery/onboarding").with(who)).andExpect(status().isOk()));
        assertThat(base).doesNotContain("COURSE_PERMIS"); // les livreurs de colis ne voient pas ces documents
        send(put("/v1/delivery/onboarding/profile"), who, "{\"firstName\":\"Jean\",\"lastName\":\"Mbarga\"}").andExpect(status().isOk());
        String vehicle = "{\"category\":\"CAR\",\"vehicle\":\"Toyota Corolla\",\"color\":\"Jaune\",\"plate\":\"" + plate + "\"}";
        send(put("/v1/rides/driver/profile"), who, vehicle).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ride-documents-missing"));
        upload(who, base);
        upload(who, json(mvc.perform(get("/v1/delivery/onboarding/ride").with(who)).andExpect(status().isOk())));
        send(put("/v1/rides/driver/profile"), who, vehicle).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.canDrive").value(false));
        // L'identité se valide dans le dossier de livreur, avant l'autorisation de transporter des personnes.
        mvc.perform(post("/v1/rides/admin/drivers/" + id + "/approve").with(admin)).andExpect(status().isUnprocessableContent());
        mvc.perform(post("/v1/delivery/couriers/" + id + "/activate").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.rideDocuments.length()").value(5));
        mvc.perform(post("/v1/rides/admin/drivers/" + id + "/approve").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED")).andExpect(jsonPath("$.documentsReviewed").value(true));
    }

    void online(RequestPostProcessor who, double lat, double lng) throws Exception {
        send(post("/v1/delivery/courier/online"), who, "{\"position\":{\"lat\":%s,\"lng\":%s,\"accuracy\":8,\"recordedAt\":\"%s\"}}"
                .formatted(lat, lng, Instant.now())).andExpect(status().isOk());
    }

    @BeforeEach
    void open() throws Exception { settings(true, 80, true); }

    @AfterEach
    void clean() {
        jdbc.update("update delivery.courier_presence set online = false");
        jdbc.update("update ride.ride set status = 'CANCELLED' where status in ('REQUESTED','ACCEPTED','ARRIVED','ONGOING')");
    }

    @Test
    void unTrajetDeLaDemandeALaNote() throws Exception {
        becomeDriver(driver, driverId, "ce 123 ab");
        online(driver, 3.8670, 11.5165);

        // 1. Prix public : 500 + 200 × 3,6 km ≈ 1 220,5 → 1 250. La moto n'a pas de prix : elle n'est pas proposée.
        String quote = json(mvc.perform(post("/v1/rides/quotes").contentType(MediaType.APPLICATION_JSON).content("{" + TRIP + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.options.length()").value(1)));
        int price = JsonPath.read(quote, "$.options[0].priceXaf");
        assertThat(price).isEqualTo(1250);
        send(post("/v1/rides"), client, "{\"category\":\"MOTO\"," + TRIP + "}").andExpect(status().isUnprocessableContent());
        send(post("/v1/rides"), client, "{\"category\":\"CAR\",\"expectedPriceXaf\":900," + TRIP + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ride-price-changed"));

        // 2. Demande ; un deuxième envoi avec la même clé rend la même course ; une autre demande est refusée.
        String body = "{\"category\":\"CAR\",\"expectedPriceXaf\":" + price + "," + TRIP + "}";
        String ride = json(send(post("/v1/rides").header("Idempotency-Key", "k1"), client, body).andExpect(status().isOk()));
        String id = JsonPath.read(ride, "$.id");
        String code = JsonPath.read(ride, "$.startCode");
        send(post("/v1/rides").header("Idempotency-Key", "k1"), client, body).andExpect(jsonPath("$.id").value(id));
        send(post("/v1/rides"), client, body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ride-already-active"));

        // 3. Le chauffeur voit le trajet et son gain, ni le téléphone ni le code.
        assertThat(rides.runOnce()).isEqualTo(1);
        String offer = json(mvc.perform(get("/v1/rides/driver/offers/current").with(driver)).andExpect(status().isOk())
                .andExpect(jsonPath("$.driverEarningXaf").value(1000)));
        assertThat(offer).doesNotContain("699000021").doesNotContain("startCode");

        // 4. Accepté : le client voit qui vient ; le chauffeur est occupé, il ne reçoit pas de colis.
        String accepted = json(mvc.perform(post("/v1/rides/driver/offers/" + JsonPath.read(offer, "$.offerId") + "/accept").with(driver))
                .andExpect(status().isOk()).andExpect(jsonPath("$.clientPhone").value("+237699000021")));
        assertThat(accepted).doesNotContain("startCode");
        mvc.perform(get("/v1/rides/" + id).with(client)).andExpect(jsonPath("$.driver.name").value("Jean Mbarga"))
                .andExpect(jsonPath("$.driver.plate").value("CE 123 AB")).andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(get("/v1/rides/" + id + "/driver-position").with(client)).andExpect(status().isOk());
        mvc.perform(get("/v1/rides/" + id).with(user(UUID.randomUUID(), "client"))).andExpect(status().isNotFound());

        // 5. Le code prouve que le bon client monte dans le bon véhicule ; un code faux est compté.
        String at = "/v1/rides/driver/rides/" + id;
        send(post(at + "/start"), driver, "{\"code\":\"" + code + "\"}").andExpect(status().isConflict());
        mvc.perform(post(at + "/arrived").with(driver)).andExpect(status().isOk());
        String wrong = code.equals("0000") ? "1111" : "0000";
        send(post(at + "/start"), driver, "{\"code\":\"" + wrong + "\"}").andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("select code_failures from ride.ride where id = ?::uuid", Integer.class, id)).isEqualTo(1);
        send(post(at + "/start"), driver, "{\"code\":\"" + code + "\"}").andExpect(jsonPath("$.status").value("ONGOING"));
        mvc.perform(post("/v1/rides/" + id + "/cancel").with(client)).andExpect(status().isUnprocessableContent());
        mvc.perform(post(at + "/complete").with(driver)).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/v1/rides/driver/current").with(driver)).andExpect(status().isNoContent());

        // 6. Terminé : le téléphone du chauffeur n'est plus montré, le client note une seule fois.
        mvc.perform(get("/v1/rides/" + id).with(client)).andExpect(jsonPath("$.driver.phone").doesNotExist());
        send(post("/v1/rides/" + id + "/rating"), client, "{\"stars\":5}").andExpect(jsonPath("$.stars").value(5));
        send(post("/v1/rides/" + id + "/rating"), client, "{\"stars\":1}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void unDocumentRemplaceOuExpireArreteLesCourses() throws Exception {
        becomeDriver(driver, driverId, "CE 500 ZZ");
        online(driver, 3.8670, 11.5165);
        mvc.perform(get("/v1/rides/driver/profile").with(driver)).andExpect(jsonPath("$.canDrive").value(true));
        jdbc.update("""
                update delivery.courier_document set expires_on = current_date - 2 where user_id = ?
                and type_id = (select id from delivery.kyc_document_type where code = 'COURSE_ASSURANCE')""", driverId);
        send(post("/v1/rides"), client, "{\"category\":\"CAR\"," + TRIP + "}").andExpect(status().isOk());
        assertThat(rides.runOnce()).isZero();
        mvc.perform(get("/v1/rides/driver/profile").with(driver)).andExpect(jsonPath("$.canDrive").value(false));

        // Renouvelé, mais pas encore vérifié : toujours aucune course.
        upload(driver, json(mvc.perform(get("/v1/delivery/onboarding/ride").with(driver))));
        assertThat(rides.runOnce()).isZero();
        mvc.perform(post("/v1/rides/admin/drivers/" + driverId + "/approve").with(admin)).andExpect(status().isOk());
        assertThat(rides.runOnce()).isEqualTo(1);
    }

    @Test
    void leChauffeurRenonceEtLaCourseEnChercheUnAutre() throws Exception {
        UUID secondId = UUID.randomUUID();
        var second = user(secondId, "livreur");
        becomeDriver(driver, driverId, "CE 1 A");
        becomeDriver(second, secondId, "CE 2 B");
        online(driver, 3.8665, 11.5161);
        online(second, 3.8720, 11.5161);
        String id = JsonPath.read(json(send(post("/v1/rides"), client, "{\"category\":\"CAR\"," + TRIP + "}")), "$.id");
        rides.runOnce();
        String offer = json(mvc.perform(get("/v1/rides/driver/offers/current").with(driver)).andExpect(status().isOk()));
        mvc.perform(post("/v1/rides/driver/offers/" + JsonPath.read(offer, "$.offerId") + "/accept").with(driver)).andExpect(status().isOk());
        send(post("/v1/rides/driver/rides/" + id + "/cancel"), driver, "{\"clientAbsent\":false}").andExpect(status().isNoContent());
        mvc.perform(get("/v1/rides/" + id).with(client)).andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.driver").doesNotExist());
        rides.runOnce();
        mvc.perform(get("/v1/rides/driver/offers/current").with(driver)).andExpect(status().isNoContent());
        mvc.perform(get("/v1/rides/driver/offers/current").with(second)).andExpect(status().isOk());

        // Personne ne répond pendant dix minutes : le client est prévenu.
        jdbc.update("update ride.ride_offer set expires_at = now() - interval '1 second' where status = 'OFFERED'");
        jdbc.update("update ride.ride set searching_since = now() - interval '11 minutes' where id = ?::uuid", id);
        rides.runOnce();
        mvc.perform(get("/v1/rides/" + id).with(client)).andExpect(jsonPath("$.status").value("NO_DRIVER"));
    }

    /** Une seule mission à la fois : en course, pas de colis ; avec un colis, pas de course. */
    @Test
    void jamaisUnColisEtUneCourseEnsemble() throws Exception {
        becomeDriver(driver, driverId, "CE 9 C");
        online(driver, 3.8670, 11.5165);
        String parcel = """
                {"pickup":{"lat":3.8661,"lng":11.5161},"pickupAddress":"Poste","pickupPhone":"699000011",
                 "dropoff":{"lat":3.8800,"lng":11.5161},"dropoffAddress":"Nlongkak","recipientName":"Paul",
                 "recipientPhone":"677000012","codAmount":0}""";
        String rideId = JsonPath.read(json(send(post("/v1/rides"), client, "{\"category\":\"CAR\"," + TRIP + "}")), "$.id");
        rides.runOnce();
        send(post("/v1/delivery/deliveries"), user(UUID.randomUUID(), "vendeur"), parcel).andExpect(status().isCreated());
        deliveries.runOnce();
        mvc.perform(get("/v1/delivery/courier/offers/current").with(driver)).andExpect(status().isNoContent());

        mvc.perform(post("/v1/rides/" + rideId + "/cancel").with(client)).andExpect(jsonPath("$.status").value("CANCELLED"));
        rides.runOnce();
        deliveries.runOnce();
        String offer = json(mvc.perform(get("/v1/delivery/courier/offers/current").with(driver)).andExpect(status().isOk()));
        mvc.perform(post("/v1/delivery/courier/offers/" + JsonPath.read(offer, "$.offerId") + "/accept").with(driver)).andExpect(status().isOk());
        send(post("/v1/rides"), client, "{\"category\":\"CAR\"," + TRIP + "}").andExpect(status().isOk());
        assertThat(rides.runOnce()).isZero();
    }

    @Test
    void sansPrixLesTrajetsRestentFermesEtFermeSaufPourLEquipe() throws Exception {
        settings(true, null, true);
        mvc.perform(get("/v1/rides/config")).andExpect(status().isOk()).andExpect(jsonPath("$.ridesOpen").value(false))
                .andExpect(jsonPath("$.rentalsOpen").value(true)).andExpect(jsonPath("$.testing").value(false))
                .andExpect(jsonPath("$.eat").value("HIDDEN"));
        settings(false, 80, true);
        mvc.perform(get("/v1/rides/config").with(client)).andExpect(jsonPath("$.ridesOpen").value(false));
        mvc.perform(get("/v1/rides/config").with(admin)).andExpect(jsonPath("$.ridesOpen").value(true))
                .andExpect(jsonPath("$.testing").value(true)).andExpect(jsonPath("$.categories[0]").value("CAR"));
        send(post("/v1/rides"), client, "{\"category\":\"CAR\"," + TRIP + "}").andExpect(status().isForbidden());
        send(put("/v1/rides/admin/settings"), user(UUID.randomUUID(), "operateur"),
                "{\"ridesOpen\":true,\"rentalsOpen\":true,\"driversOpen\":true}").andExpect(status().isForbidden());
        send(put("/v1/rides/admin/settings"), admin, "{\"ridesOpen\":false,\"rentalsOpen\":true,\"driversOpen\":true,\"eat\":\"SOON\"}").andExpect(status().isOk());
        send(put("/v1/rides/admin/settings"), admin, "{\"ridesOpen\":false,\"rentalsOpen\":true,\"driversOpen\":true,\"eat\":\"OPEN\"}").andExpect(status().isUnprocessableContent());
        mvc.perform(get("/v1/rides/config")).andExpect(jsonPath("$.eat").value("SOON"));
        send(put("/v1/rides/admin/settings"), admin, "{\"ridesOpen\":false,\"rentalsOpen\":true,\"driversOpen\":true,\"eat\":\"HIDDEN\"}").andExpect(status().isOk());
        send(post("/v1/rides/quotes"), admin, """
                {"pickup":{"lat":3.8660,"lng":11.5160},"dropoff":{"lat":4.05,"lng":9.70}}""").andExpect(status().isUnprocessableContent());
    }
}
