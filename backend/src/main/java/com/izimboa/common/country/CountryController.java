package com.izimboa.common.country;

import com.izimboa.common.Countries;
import com.izimboa.common.CurrentUser;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CountryController {

    private final Countries countries;

    CountryController(Countries countries) { this.countries = countries; }

    record AllowRequest(boolean allowed) {}

    /** Public : les pays proposés dans les formulaires d'inscription. */
    @GetMapping("/v1/countries")
    ResponseEntity<List<Countries.Country>> open() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(countries.open());
    }

    @GetMapping("/v1/admin/countries")
    @PreAuthorize("hasRole('admin')")
    List<Countries.Setting> all() {
        return countries.all();
    }

    @PutMapping("/v1/admin/countries/{code}")
    @PreAuthorize("hasRole('admin')")
    List<Countries.Setting> allow(@PathVariable String code, @RequestBody AllowRequest body, CurrentUser admin) {
        if (!countries.set(code, body.allowed(), admin.id())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pays inconnu.");
        return countries.all();
    }
}
