package com.izimboa.ride;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.izimboa.PostgresIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Location (décision 83) : un particulier prête sa voiture pendant une période, un client la choisit dans le catalogue. */
class RentalIntegrationTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;

    final RequestPostProcessor admin = user(UUID.randomUUID(), "admin");
    final RequestPostProcessor owner = user(UUID.randomUUID(), "client");
    final RequestPostProcessor client = user(UUID.randomUUID(), "client");
    final LocalDate from = LocalDate.now().plusDays(5);
    final Instant start = Instant.now().plus(6, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);

    ResultActions send(MockHttpServletRequestBuilder r, RequestPostProcessor who, String body) throws Exception {
        return mvc.perform(r.with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String json(ResultActions r) throws Exception { return r.andReturn().getResponse().getContentAsString(); }

    String car(String name, String extra) {
        return """
                {"name":"%s","city":"Douala","seats":5,"category":"suv","transmission":"automatic","plate":"lt 777 xy",
                 "driverOption":"OPTIONAL","dayPriceXaf":40000,"driverDayXaf":10000,"availableFrom":"%s","availableTo":"%s",
                 "ownerName":"Paul Essomba","ownerPhone":"677000031"%s}""".formatted(name, from, from.plusDays(20), extra);
    }

    List<String> catalogue(String query) throws Exception {
        return JsonPath.read(json(mvc.perform(get("/v1/rentals/vehicles" + query)).andExpect(status().isOk())), "$[*].id");
    }

    String offeredCar(String name) throws Exception {
        String id = JsonPath.read(json(send(post("/v1/rentals/mine"), owner, car(name, "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT")).andExpect(jsonPath("$.missingPhotos.length()").value(3))), "$.id");
        mvc.perform(post("/v1/rentals/mine/" + id + "/submit").with(owner)).andExpect(status().isUnprocessableContent());
        for (String kind : List.of("VEHICLE", "REGISTRATION", "OWNER_ID")) {
            mvc.perform(multipart("/v1/rentals/mine/" + id + "/photos/" + kind)
                    .file(new MockMultipartFile("photo", "p.jpg", "text/html", RideIntegrationTest.JPEG)).with(owner)).andExpect(status().isOk());
        }
        mvc.perform(post("/v1/rentals/mine/" + id + "/submit").with(owner)).andExpect(jsonPath("$.status").value("PENDING"));
        assertThat(catalogue("")).doesNotContain(id); // pas avant la vérification
        send(post("/v1/rentals/admin/vehicles/" + id + "/decision"), admin, "{\"approve\":true}").andExpect(jsonPath("$.status").value("APPROVED"));
        return id;
    }

    String rental(String vehicle, int days, boolean withDriver, String extra) {
        return """
                {"vehicleId":%s,"unit":"DAY","quantity":%d,"startAt":"%s","withDriver":%s,"pickupAddress":"Akwa",
                 "name":"Awa","phone":"699000041"%s}""".formatted(vehicle == null ? "null" : "\"" + vehicle + "\"", days, start, withDriver, extra);
    }

    @Test
    void unParticulierPreteSaVoitureEtUnClientLaLoue() throws Exception {
        String id = offeredCar("Toyota RAV4");

        // Le catalogue public montre la voiture, sa photo et ses prix, jamais la plaque ni le propriétaire.
        String list = json(mvc.perform(get("/v1/rentals/vehicles")).andExpect(status().isOk()));
        assertThat(list).contains(id).doesNotContain("777").doesNotContain("Essomba").doesNotContain("677000031");
        mvc.perform(get("/v1/rentals/vehicles/" + id + "/photo")).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"));
        mvc.perform(get("/v1/rentals/admin/vehicles/" + id + "/photos/OWNER_ID")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/rentals/admin/vehicles/" + id + "/photos/OWNER_ID").with(client)).andExpect(status().isForbidden());

        // La période du client doit tenir dans celle du propriétaire.
        String three = "?unit=DAY&quantity=3&startAt=" + start;
        assertThat(catalogue(three)).contains(id);
        assertThat(catalogue("?unit=DAY&quantity=60&startAt=" + start)).doesNotContain(id);
        assertThat(catalogue(three + "&city=Yaoundé")).doesNotContain(id);

        // Sans chauffeur : on veut savoir qui conduira.
        send(post("/v1/rentals"), client, rental(id, 3, false, "")).andExpect(status().isUnprocessableContent());
        String r = json(send(post("/v1/rentals"), client, rental(id, 3, false, ",\"driverName\":\"Awa Ngo\",\"driverPermit\":\"LT-55\""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estimateXaf").value(120000)));
        String rid = JsonPath.read(r, "$.id");

        // L'équipe confirme le prix et la caution, le client accepte : la voiture n'est plus libre.
        mvc.perform(post("/v1/rentals/" + rid + "/accept").with(client)).andExpect(status().isConflict());
        send(post("/v1/rentals/admin/requests/" + rid + "/propose"), admin, "{\"priceXaf\":115000,\"depositXaf\":50000,\"conditions\":\"Plein rendu\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.ownerPhone").value("+237677000031"))
                .andExpect(jsonPath("$.rental.drivenBy.permit").value("LT-55"));
        mvc.perform(post("/v1/rentals/" + rid + "/accept").with(user(UUID.randomUUID(), "client"))).andExpect(status().isNotFound());
        mvc.perform(post("/v1/rentals/" + rid + "/accept").with(client)).andExpect(jsonPath("$.status").value("ACCEPTED"));
        assertThat(catalogue(three)).doesNotContain(id);
        assertThat(catalogue("")).contains(id);
        send(post("/v1/rentals"), user(UUID.randomUUID(), "client"), rental(id, 2, true, "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("rental-vehicle-unavailable"));
        mvc.perform(post("/v1/rentals/admin/requests/" + rid + "/complete").with(admin)).andExpect(jsonPath("$.rental.status").value("COMPLETED"));
    }

    @Test
    void avecChauffeurOnSaitQuiConduit() throws Exception {
        String id = offeredCar("Hyundai Tucson");
        String rid = JsonPath.read(json(send(post("/v1/rentals"), client, rental(id, 2, true, "")).andExpect(jsonPath("$.estimateXaf").value(100000))), "$.id");
        send(post("/v1/rentals/admin/requests/" + rid + "/propose"), admin, "{\"priceXaf\":100000}").andExpect(status().isUnprocessableContent());
        send(post("/v1/rentals/admin/requests/" + rid + "/propose"), admin,
                "{\"priceXaf\":100000,\"driverName\":\"Jean Mbarga\",\"driverPermit\":\"P-1\",\"driverPhone\":\"677000055\"}").andExpect(status().isOk());
        // Son téléphone n'est donné qu'après l'accord.
        mvc.perform(get("/v1/rentals/" + rid).with(client)).andExpect(jsonPath("$.drivenBy.name").value("Jean Mbarga"))
                .andExpect(jsonPath("$.drivenBy.phone").doesNotExist());
        mvc.perform(post("/v1/rentals/" + rid + "/accept").with(client)).andExpect(jsonPath("$.drivenBy.phone").value("+237677000055"));
    }

    @Test
    void leClientDecritSonBesoinEtLePartenaireFournit() throws Exception {
        send(post("/v1/rentals"), client, rental(null, 45, true, "")).andExpect(status().isUnprocessableContent());
        String rid = JsonPath.read(json(send(post("/v1/rentals"), client, rental(null, 45, true, ",\"note\":\"Un minibus de 14 places\"")).andExpect(status().isOk())), "$.id");
        String van = JsonPath.read(json(send(post("/v1/rentals/admin/vehicles"), admin, """
                {"name":"Toyota HiAce","city":"Douala","seats":14,"category":"van","units":2,"driverOption":"REQUIRED"}""").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))), "$.id");
        send(post("/v1/rentals/admin/requests/" + rid + "/propose"), admin, """
                {"vehicleId":"%s","priceXaf":900000,"driverName":"Luc","driverPermit":"P-2","driverPhone":"677000056"}""".formatted(van))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rental.vehicleName").value("Toyota HiAce"));
    }

    @Test
    void leProprietaireChangeSesPrixLibrementMaisPasSaVoiture() throws Exception {
        String id = offeredCar("Kia Rio");
        send(put("/v1/rentals/mine/" + id), owner, car("Kia Rio", "").replace("40000", "35000")).andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.dayPriceXaf").value(35000));
        send(put("/v1/rentals/mine/" + id), client, car("Kia Rio", "")).andExpect(status().isNotFound());
        send(put("/v1/rentals/mine/" + id), owner, car("Kia Rio", ",\"active\":false")).andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(catalogue("")).doesNotContain(id);
        send(put("/v1/rentals/mine/" + id), owner, car("Kia Sportage", "")).andExpect(jsonPath("$.status").value("PENDING"));
        assertThat(catalogue("")).doesNotContain(id);
        mvc.perform(get("/v1/rentals/vehicles/" + id + "/photo")).andExpect(status().isNotFound());
    }
}
