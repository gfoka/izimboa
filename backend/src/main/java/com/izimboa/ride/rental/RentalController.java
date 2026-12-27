package com.izimboa.ride.rental;

import com.izimboa.common.CurrentUser;
import com.izimboa.delivery.DeliveryProblem;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Location : catalogue public, demandes des clients, véhicules des propriétaires, traitement par l'équipe. */
@RestController
class RentalController {

    private final RentalCatalog catalog;
    private final Rentals rentals;

    RentalController(RentalCatalog catalog, Rentals rentals) {
        this.catalog = catalog;
        this.rentals = rentals;
    }

    // ---- Catalogue, sans connexion (applications et site) ----

    @GetMapping("/v1/rentals/vehicles")
    List<RentalCatalog.CarView> browse(@RequestParam(required = false) String city, @RequestParam(required = false) Instant startAt,
                                       @RequestParam(required = false) RentalUnit unit, @RequestParam(required = false) Integer quantity,
                                       Optional<CurrentUser> user) {
        boolean filtered = startAt != null || unit != null || quantity != null;
        return catalog.browse(user.orElse(null), city, filtered ? rentals.period(unit, quantity, startAt) : null);
    }

    @GetMapping("/v1/rentals/vehicles/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable UUID id) {
        return image(catalog.publicPhoto(id), CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
    }

    // ---- Client ----

    @PostMapping("/v1/rentals")
    Rentals.RentalView request(@RequestBody Rentals.NewRental body,
                               @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 80) String key, CurrentUser user) {
        return rentals.request(body, key == null || key.isBlank() ? null : key, user);
    }

    @GetMapping("/v1/rentals")
    List<Rentals.RentalView> mine(CurrentUser user) {
        return rentals.mine(user);
    }

    @GetMapping("/v1/rentals/{id}")
    Rentals.RentalView get(@PathVariable UUID id, CurrentUser user) {
        return rentals.get(id, user);
    }

    @PostMapping("/v1/rentals/{id}/accept")
    Rentals.RentalView accept(@PathVariable UUID id, CurrentUser user) {
        return rentals.accept(id, user);
    }

    @PostMapping("/v1/rentals/{id}/cancel")
    Rentals.RentalView cancel(@PathVariable UUID id, CurrentUser user) {
        return rentals.cancel(id, user);
    }

    // ---- Propriétaire ----

    @GetMapping("/v1/rentals/mine")
    List<RentalCatalog.OwnedView> myVehicles(CurrentUser user) {
        return catalog.mine(user);
    }

    @PostMapping("/v1/rentals/mine")
    RentalCatalog.OwnedView offer(@RequestBody RentalCatalog.VehicleInput body, CurrentUser user) {
        return catalog.offer(user, body);
    }

    @PutMapping("/v1/rentals/mine/{id}")
    RentalCatalog.OwnedView change(@PathVariable UUID id, @RequestBody RentalCatalog.VehicleInput body, CurrentUser user) {
        return catalog.change(id, user, body);
    }

    @PostMapping(value = "/v1/rentals/mine/{id}/photos/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    RentalCatalog.OwnedView myPhoto(@PathVariable UUID id, @PathVariable RentalPhoto.Kind kind, @RequestParam MultipartFile photo,
                                    CurrentUser user) {
        return catalog.photo(id, user, kind, bytes(photo));
    }

    @PostMapping("/v1/rentals/mine/{id}/submit")
    RentalCatalog.OwnedView submit(@PathVariable UUID id, CurrentUser user) {
        return catalog.submit(id, user);
    }

    // ---- Équipe ----

    record DecisionRequest(boolean approve, String reason) {}

    record ReasonRequest(String reason) {}

    @GetMapping("/v1/rentals/admin/vehicles")
    @PreAuthorize("hasAnyRole('validateur','operateur','admin')")
    List<RentalCatalog.OwnedView> all() {
        return catalog.all();
    }

    @PostMapping("/v1/rentals/admin/vehicles")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    ResponseEntity<RentalCatalog.OwnedView> create(@RequestBody RentalCatalog.VehicleInput body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalog.save(null, body));
    }

    @PutMapping("/v1/rentals/admin/vehicles/{id}")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    RentalCatalog.OwnedView update(@PathVariable UUID id, @RequestBody RentalCatalog.VehicleInput body) {
        return catalog.save(id, body);
    }

    @PostMapping("/v1/rentals/admin/vehicles/{id}/decision")
    @PreAuthorize("hasAnyRole('validateur','admin')")
    RentalCatalog.OwnedView decide(@PathVariable UUID id, @RequestBody DecisionRequest body) {
        return catalog.decide(id, body.approve(), body.reason());
    }

    @PostMapping(value = "/v1/rentals/admin/vehicles/{id}/photos/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('operateur','admin')")
    RentalCatalog.OwnedView staffPhoto(@PathVariable UUID id, @PathVariable RentalPhoto.Kind kind, @RequestParam MultipartFile photo) {
        return catalog.staffPhoto(id, kind, bytes(photo));
    }

    /** Carte grise et pièce d'identité : jamais gardées en cache. */
    @GetMapping("/v1/rentals/admin/vehicles/{id}/photos/{kind}")
    @PreAuthorize("hasAnyRole('validateur','operateur','admin')")
    ResponseEntity<byte[]> anyPhoto(@PathVariable UUID id, @PathVariable RentalPhoto.Kind kind) {
        return image(catalog.anyPhoto(id, kind), CacheControl.noStore());
    }

    @GetMapping("/v1/rentals/admin/requests")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    List<Rentals.StaffRental> requests() {
        return rentals.latest();
    }

    @PostMapping("/v1/rentals/admin/requests/{id}/propose")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    Rentals.StaffRental propose(@PathVariable UUID id, @RequestBody Rentals.Proposal body, CurrentUser staff) {
        return rentals.propose(id, body, staff);
    }

    @PostMapping("/v1/rentals/admin/requests/{id}/decline")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    Rentals.StaffRental decline(@PathVariable UUID id, @RequestBody ReasonRequest body, CurrentUser staff) {
        return rentals.decline(id, body.reason(), staff);
    }

    @PostMapping("/v1/rentals/admin/requests/{id}/complete")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    Rentals.StaffRental complete(@PathVariable UUID id, CurrentUser staff) {
        return rentals.complete(id, staff);
    }

    private static ResponseEntity<byte[]> image(RentalPhoto p, CacheControl cache) {
        return ResponseEntity.ok().cacheControl(cache).header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(p.contentType())).body(p.data());
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (IOException e) {
            throw DeliveryProblem.invalid("Photo illisible : reprenez-la.");
        }
    }
}
