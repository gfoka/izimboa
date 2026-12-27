package com.izimboa.ride.driver;

import com.izimboa.common.CurrentUser;
import com.izimboa.ride.Category;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Dossier de chauffeur : le livreur le remplit dans Izimboa Pro, l'équipe le vérifie. */
@RestController
class RideDriverController {

    private final RideDrivers drivers;

    RideDriverController(RideDrivers drivers) {
        this.drivers = drivers;
    }

    @GetMapping("/v1/rides/driver/profile")
    @PreAuthorize("hasRole('livreur')")
    RideDrivers.MyDriverView mine(CurrentUser user) {
        return drivers.mine(user);
    }

    record SubmitRequest(Category category, String vehicle, String color, String plate) {}

    @PutMapping("/v1/rides/driver/profile")
    @PreAuthorize("hasRole('livreur')")
    RideDrivers.MyDriverView submit(@RequestBody SubmitRequest b, CurrentUser user) {
        return drivers.submit(user, b.category(), b.vehicle(), b.color(), b.plate());
    }

    record ReasonRequest(String reason) {}

    @GetMapping("/v1/rides/admin/drivers")
    @PreAuthorize("hasAnyRole('validateur','operateur','admin')")
    List<RideDrivers.DriverRow> list() {
        return drivers.list();
    }

    @PostMapping("/v1/rides/admin/drivers/{userId}/approve")
    @PreAuthorize("hasAnyRole('validateur','admin')")
    RideDrivers.DriverRow approve(@PathVariable UUID userId, CurrentUser staff) {
        return drivers.approve(userId, staff);
    }

    @PostMapping("/v1/rides/admin/drivers/{userId}/refuse")
    @PreAuthorize("hasAnyRole('validateur','admin')")
    RideDrivers.DriverRow refuse(@PathVariable UUID userId, @RequestBody ReasonRequest b, CurrentUser staff) {
        return drivers.refuse(userId, false, b.reason(), staff);
    }

    @PostMapping("/v1/rides/admin/drivers/{userId}/suspend")
    @PreAuthorize("hasAnyRole('validateur','admin')")
    RideDrivers.DriverRow suspend(@PathVariable UUID userId, @RequestBody ReasonRequest b, CurrentUser staff) {
        return drivers.refuse(userId, true, b.reason(), staff);
    }
}
