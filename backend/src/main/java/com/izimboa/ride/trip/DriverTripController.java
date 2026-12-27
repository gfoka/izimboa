package com.izimboa.ride.trip;

import com.izimboa.common.CurrentUser;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Application Izimboa Pro : la course proposée, puis ses étapes. */
@RestController
@RequestMapping("/v1/rides/driver")
@PreAuthorize("hasRole('livreur')")
class DriverTripController {

    private static final int MAX_WAIT_SECONDS = 25;

    private final RideDispatch dispatch;
    private final Trips trips;

    DriverTripController(RideDispatch dispatch, Trips trips) {
        this.dispatch = dispatch;
        this.trips = trips;
    }

    /** 200 avec la proposition, ou 204. {@code wait} : attente longue, comme pour les colis (décision 61). */
    @GetMapping("/offers/current")
    ResponseEntity<RideDispatch.OfferView> offer(@RequestParam(defaultValue = "0") int wait, CurrentUser user) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(Math.clamp(wait, 0, MAX_WAIT_SECONDS));
        while (true) {
            var offer = dispatch.currentOffer(user.id());
            if (offer.isPresent()) return ResponseEntity.ok(offer.get());
            if (System.nanoTime() >= deadline) return ResponseEntity.noContent().build();
            Thread.sleep(1000); // fil virtuel : l'attente ne bloque aucun fil du système
        }
    }

    @PostMapping("/offers/{id}/accept")
    Trips.DriverRide accept(@PathVariable UUID id, CurrentUser user) {
        dispatch.accept(id, user.id());
        return trips.current(user.id()).orElseThrow();
    }

    @PostMapping("/offers/{id}/decline")
    ResponseEntity<Void> decline(@PathVariable UUID id, CurrentUser user) {
        dispatch.decline(id, user.id());
        return ResponseEntity.noContent().build();
    }

    /** La course en cours, ou 204. */
    @GetMapping("/current")
    ResponseEntity<Trips.DriverRide> current(CurrentUser user) {
        return trips.current(user.id()).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/rides/{id}/arrived")
    Trips.DriverRide arrived(@PathVariable UUID id, CurrentUser user) {
        return trips.arrived(id, user.id());
    }

    record StartRequest(String code) {}

    @PostMapping("/rides/{id}/start")
    Trips.DriverRide start(@PathVariable UUID id, @RequestBody StartRequest b, CurrentUser user) {
        return trips.start(id, b.code(), user.id());
    }

    @PostMapping("/rides/{id}/complete")
    Trips.DriverRide complete(@PathVariable UUID id, CurrentUser user) {
        return trips.complete(id, user.id());
    }

    record CancelRequest(boolean clientAbsent) {}

    @PostMapping("/rides/{id}/cancel")
    ResponseEntity<Void> cancel(@PathVariable UUID id, @RequestBody CancelRequest b, CurrentUser user) {
        trips.driverCancel(id, b.clientAbsent(), user.id());
        return ResponseEntity.noContent().build();
    }
}
