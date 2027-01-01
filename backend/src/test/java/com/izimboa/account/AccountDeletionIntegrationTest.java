package com.izimboa.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.izimboa.PostgresIntegrationTest;
import com.izimboa.common.IdentityAdmin;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.ResourceAccessException;

/** Suppression du compte depuis l'application (décision 87). */
class AccountDeletionIntegrationTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @MockitoSpyBean IdentityAdmin identity;

    final UUID id = UUID.randomUUID();
    final RequestPostProcessor person = user(id, "client", "vendeur");

    String send() throws Exception {
        String body = """
                {"pickup":{"lat":4.0511,"lng":9.7679},"pickupAddress":"Rue Joss, Akwa","pickupPhone":"699000001",
                 "dropoff":{"lat":4.0880,"lng":9.7500},"dropoffAddress":"Bonamoussadi","recipientName":"Awa Ngo",
                 "recipientPhone":"699000002","packageDescription":"Chaussures","express":false,"codAmount":0}""";
        return JsonPath.read(mvc.perform(post("/v1/delivery/deliveries").with(person).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    int count(String from) {
        return db.queryForObject("SELECT count(*) FROM " + from + " = ?", Integer.class, id);
    }

    @Test
    void leCompteEstSupprimeEtLHistoriqueNeDesignePlusPersonne() throws Exception {
        mvc.perform(get("/v1/me").with(person)).andExpect(status().isOk());
        String parcel = send();

        // Un envoi en cours bloque, avec une explication ; rien n'est effacé.
        mvc.perform(delete("/v1/me").with(person)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("account-in-use"));
        verify(identity, never()).delete(any());
        assertThat(count("common.user_profile WHERE id")).isOne();

        mvc.perform(post("/v1/delivery/deliveries/" + parcel + "/cancel").with(person).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        seedOtherData();
        mvc.perform(delete("/v1/me").with(person)).andExpect(status().isNoContent());

        verify(identity).delete(id);
        var d = db.queryForMap("SELECT * FROM delivery.delivery WHERE id = ?::uuid", parcel);
        assertThat(d.values().toString()).doesNotContain("69900000").doesNotContain("Awa").doesNotContain("Joss").doesNotContain("Bonamoussadi").doesNotContain("Chaussures");
        assertThat(d.get("total_fee_xaf")).isNotEqualTo(0L);
        assertThat(d.get("reference")).isNotNull();
        for (String gone : new String[] {"common.user_profile WHERE id", "common.api_key WHERE owner_id", "delivery.courier_profile WHERE user_id",
                "delivery.courier_document WHERE user_id", "delivery.courier_position WHERE courier_id", "delivery.courier_presence WHERE courier_id",
                "delivery.push_token WHERE user_id", "ride.driver WHERE user_id", "ride.rental_vehicle WHERE owner_id"}) {
            assertThat(count(gone)).as(gone).isZero();
        }
        var r = db.queryForMap("SELECT * FROM ride.rental WHERE client_id = ?", id);
        assertThat(r.get("status")).isEqualTo("CANCELLED");
        assertThat(r.values().toString()).doesNotContain("Secret").doesNotContain("69900000");
        var trip = db.queryForMap("SELECT * FROM ride.ride WHERE client_id = ?", id);
        assertThat(trip.values().toString()).doesNotContain("Secret").doesNotContain("69900000");
        assertThat(db.queryForObject("SELECT count(*) FROM ride.rental_photo WHERE vehicle_id = ?", Integer.class, id)).isZero();
    }

    /** Une ligne dans chaque table qui garde des données de la personne. */
    void seedOtherData() {
        db.update("INSERT INTO common.api_key (id, owner_id, roles, name, prefix, secret_hash, created_at) VALUES (?, ?, 'client', 'x', 'x', ?, now())",
                id, id, id.toString());
        db.update("INSERT INTO delivery.courier_profile (user_id, first_name, status, created_at, updated_at) VALUES (?, 'Secret', 'DRAFT', now(), now())", id);
        db.update("INSERT INTO delivery.courier_document (id, user_id, type_id, number, submitted_at) SELECT ?, ?, min(id), 'Secret', now() FROM delivery.kyc_document_type", id, id);
        db.update("INSERT INTO ride.driver (user_id, category, vehicle, color, plate, status, submitted_at, updated_at) VALUES (?, 'CAR', 'v', 'c', 'p', 'PENDING', now(), now())", id);
        db.update("INSERT INTO ride.rental_vehicle (id, owner_id, owner_name, name, city, units, driver_option, status, active, created_at, updated_at) VALUES (?, ?, 'Secret', 'v', 'Douala', 1, 'NEVER', 'APPROVED', TRUE, now(), now())", id, id);
        db.update("INSERT INTO ride.rental_photo (vehicle_id, kind, content_type, data, uploaded_at) VALUES (?, 'OWNER_ID', 'image/jpeg', '\\x00', now())", id);
        db.update("INSERT INTO ride.rental (id, reference, client_id, client_name, client_phone, unit, quantity, start_at, end_at, with_driver, driver_name, pickup_address, status, created_at, updated_at, version)"
                + " VALUES (?, ?, ?, 'Secret', '+237699000001', 'DAY', 1, now(), now(), FALSE, 'Secret', 'Secret', 'REQUESTED', now(), now(), 0)", id, id.toString().substring(0, 12), id);
        db.update("INSERT INTO ride.ride (id, reference, client_id, client_name, client_phone, category, status, pickup_lat, pickup_lng, pickup_address, dropoff_lat, dropoff_lng, dropoff_address,"
                + " distance_m, price_xaf, driver_earning_xaf, start_code, code_failures, searching_since, created_at, updated_at, version)"
                + " VALUES (?, ?, ?, 'Secret', '+237699000001', 'CAR', 'COMPLETED', 4, 9, 'Secret', 4, 9, 'Secret', 1, 1, 1, '1234', 0, now(), now(), now(), 0)", id, id.toString().substring(0, 12), id);
    }

    @Test
    void siLeCompteDeConnexionNePeutPasPartirRienNEstEfface() throws Exception {
        mvc.perform(get("/v1/me").with(person)).andExpect(status().isOk());
        doThrow(new ResourceAccessException("panne")).when(identity).delete(id);
        mvc.perform(delete("/v1/me").with(person)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("account-deletion-unavailable"));
        assertThat(count("common.user_profile WHERE id")).isOne();
    }

    @Test
    void sansConnexionOuAvecUnCompteDeLEquipeCEstRefuse() throws Exception {
        mvc.perform(delete("/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/v1/me").with(user(id, "client", "admin"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("team-account"));
        verify(identity, never()).delete(any());
    }
}
