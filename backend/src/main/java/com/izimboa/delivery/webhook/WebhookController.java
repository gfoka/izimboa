package com.izimboa.delivery.webhook;

import com.izimboa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Page « Développeurs » du vendeur : adresse de notification, secret de signature, test et journal (décision 78). */
@RestController
@RequestMapping("/v1/delivery/developer/webhook")
@PreAuthorize("hasAnyRole('vendeur', 'client')")
class WebhookController {

    private final Webhooks webhooks;

    WebhookController(Webhooks webhooks) {
        this.webhooks = webhooks;
    }

    record SaveRequest(@Size(max = 500) String url, Boolean enabled) {}

    @GetMapping
    ResponseEntity<Webhooks.EndpointView> get(CurrentUser user) {
        return webhooks.endpoint(user.id()).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PutMapping
    Webhooks.EndpointView save(@Valid @RequestBody SaveRequest body, CurrentUser user) {
        return webhooks.save(user.id(), body.url(), body.enabled() == null || body.enabled());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user) {
        webhooks.delete(user.id());
    }

    @PostMapping("/rotate-secret")
    Webhooks.EndpointView rotate(CurrentUser user) {
        return webhooks.rotateSecret(user.id());
    }

    @PostMapping("/test")
    Webhooks.CallView test(CurrentUser user) {
        return webhooks.test(user.id());
    }

    @GetMapping("/calls")
    List<Webhooks.CallView> calls(CurrentUser user) {
        return webhooks.calls(user.id(), 30);
    }
}
