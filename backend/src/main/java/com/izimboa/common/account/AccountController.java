package com.izimboa.common.account;

import com.izimboa.common.security.CurrentUserResolver;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Suppression de son propre compte, depuis les applications. Une clé d'API ne peut pas le faire : connexion exigée. */
@RestController
class AccountController {

    private final AccountDeletion deletion;

    AccountController(AccountDeletion deletion) { this.deletion = deletion; }

    @DeleteMapping("/v1/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(JwtAuthenticationToken auth) {
        deletion.delete(CurrentUserResolver.from(auth));
    }
}
