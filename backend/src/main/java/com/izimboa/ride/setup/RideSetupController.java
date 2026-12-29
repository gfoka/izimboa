package com.izimboa.ride.setup;

import com.izimboa.common.CurrentUser;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RideSetupController {

    private final RideSetup setup;

    RideSetupController(RideSetup setup) {
        this.setup = setup;
    }

    /** Public : les applications y lisent si Course est ouvert, sans attendre une nouvelle version. */
    @GetMapping("/v1/rides/config")
    ResponseEntity<RideSetup.ConfigView> config(Optional<CurrentUser> user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(setup.config(user.orElse(null)));
    }

    @GetMapping("/v1/rides/admin/settings")
    @PreAuthorize("hasAnyRole('operateur','admin')")
    RideSetup.SetupView settings() {
        return setup.view();
    }

    /** Ouvrir le service, fixer les prix : l'administrateur seul. */
    @PutMapping("/v1/rides/admin/settings")
    @PreAuthorize("hasRole('admin')")
    RideSetup.SetupView update(@RequestBody RideSetup.SetupView body, CurrentUser admin) {
        return setup.update(body, admin);
    }
}
