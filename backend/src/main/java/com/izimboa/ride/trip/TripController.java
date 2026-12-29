package com.izimboa.ride.trip;

import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.geo.GeoPoint;
import com.izimboa.ride.Category;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trajets immédiats, côté client (application Izimboa) et côté équipe. */
@RestController
@RequestMapping("/v1/rides")
class TripController {

    private final Trips trips;

    TripController(Trips trips) {
        this.trips = trips;
    }

    record QuoteRequest(@NotNull @Valid GeoPoint pickup, @NotNull @Valid GeoPoint dropoff) {}

    /** Prix pour chaque catégorie proposée, sans connexion. */
    @PostMapping("/quotes")
    Trips.Quote quote(@Valid @RequestBody QuoteRequest b, Optional<CurrentUser> user) {
        return trips.quote(user.orElse(null), b.pickup(), b.dropoff());
    }

    record RideRequest(@NotNull Category category, @NotNull @Valid GeoPoint pickup, @NotBlank @Size(max = 300) String pickupAddress,
                       @NotNull @Valid GeoPoint dropoff, @NotBlank @Size(max = 300) String dropoffAddress,
                       @Size(max = 300) String note, @Size(max = 120) String name, @Size(max = 30) String phone,
                       Long expectedPriceXaf) {}

    @PostMapping
    Trips.ClientRide request(@Valid @RequestBody RideRequest b,
                             @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 80) String key, CurrentUser user) {
        return trips.request(new Trips.NewRide(b.category(), b.pickup(), b.pickupAddress(), b.dropoff(), b.dropoffAddress(),
                b.note(), b.name(), b.phone(), b.expectedPriceXaf()), key == null || key.isBlank() ? null : key, user);
    }

    @GetMapping
    List<Trips.ClientRide> mine(CurrentUser user) {
        return trips.mine(user);
    }

    @GetMapping("/{id}")
    Trips.ClientRide get(@PathVariable UUID id, CurrentUser user) {
        return trips.get(id, user);
    }

    @GetMapping("/{id}/driver-position")
    ResponseEntity<CourierFleet.Position> position(@PathVariable UUID id, CurrentUser user) {
        return trips.driverPosition(id, user).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    record ReasonRequest(@Size(max = 300) String reason) {}

    @PostMapping("/{id}/cancel")
    Trips.ClientRide cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) ReasonRequest b, CurrentUser user) {
        return trips.cancel(id, b == null ? null : b.reason(), user);
    }

    record RatingRequest(int stars, @Size(max = 500) String comment) {}

    @PostMapping("/{id}/rating")
    Trips.ClientRide rate(@PathVariable UUID id, @Valid @RequestBody RatingRequest b, CurrentUser user) {
        return trips.rate(id, b.stars(), b.comment(), user);
    }

    // ---- Équipe ----

    @GetMapping("/admin/rides")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    List<Trips.StaffRide> latest() {
        return trips.latest();
    }

    @PostMapping("/admin/rides/{id}/cancel")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    Trips.StaffRide staffCancel(@PathVariable UUID id, @Valid @RequestBody ReasonRequest b) {
        return trips.staffCancel(id, b.reason());
    }
}
