package com.izimboa.common.apikey;

import com.izimboa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Clés d'API : le vendeur gère les siennes depuis son espace (page « Développeurs »), l'équipe peut en bloquer une.
 * Ces routes demandent une vraie connexion : une clé d'API ne peut ni créer ni lister d'autres clés.
 */
@RestController
class ApiKeyController {

    private final ApiKeys keys;

    ApiKeyController(ApiKeys keys) {
        this.keys = keys;
    }

    record KeyView(UUID id, String name, String prefix, Instant createdAt, Instant lastUsedAt, Instant revokedAt,
                   String revokedReason) {
        static KeyView of(ApiKey k) {
            return new KeyView(k.getId(), k.getName(), k.getPrefix(), k.getCreatedAt(), k.getLastUsedAt(),
                    k.getRevokedAt(), k.getRevokedReason());
        }
    }

    record CreateRequest(@Size(max = 80) String name) {}

    /** {@code key} : la clé complète, montrée cette seule fois. */
    record CreatedView(String key, KeyView details) {}

    record StaffKeyView(UUID id, String name, String prefix, UUID ownerId, String ownerName, String ownerPhone,
                        String ownerEmail, Instant createdAt, Instant lastUsedAt, Instant revokedAt, String revokedReason) {}

    record RevokeRequest(@Size(max = 300) String reason) {}

    @GetMapping("/v1/developer/keys")
    @PreAuthorize("hasAnyRole('vendeur', 'client')")
    List<KeyView> mine(CurrentUser user) {
        return keys.of(user.id()).stream().map(KeyView::of).toList();
    }

    @PostMapping("/v1/developer/keys")
    @PreAuthorize("hasAnyRole('vendeur', 'client')")
    @ResponseStatus(HttpStatus.CREATED)
    CreatedView create(@Valid @RequestBody(required = false) CreateRequest body, CurrentUser user) {
        var created = keys.create(user, body == null ? null : body.name());
        return new CreatedView(created.secret(), KeyView.of(created.key()));
    }

    @DeleteMapping("/v1/developer/keys/{id}")
    @PreAuthorize("hasAnyRole('vendeur', 'client')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable UUID id, CurrentUser user) {
        keys.revokeOwn(user, id);
    }

    @GetMapping("/v1/admin/api-keys")
    @PreAuthorize("hasAnyRole('operateur', 'admin')")
    List<StaffKeyView> all() {
        return keys.latest(300).stream().map(ApiKeyController::staffView).toList();
    }

    @PostMapping("/v1/admin/api-keys/{id}/revoke")
    @PreAuthorize("hasAnyRole('operateur', 'admin')")
    StaffKeyView block(@PathVariable UUID id, @Valid @RequestBody(required = false) RevokeRequest body, CurrentUser user) {
        return staffView(keys.revokeByStaff(user, id, body == null ? null : body.reason()));
    }

    private static StaffKeyView staffView(ApiKey k) {
        return new StaffKeyView(k.getId(), k.getName(), k.getPrefix(), k.getOwnerId(), k.getOwnerName(), k.getOwnerPhone(),
                k.getOwnerEmail(), k.getCreatedAt(), k.getLastUsedAt(), k.getRevokedAt(), k.getRevokedReason());
    }
}
