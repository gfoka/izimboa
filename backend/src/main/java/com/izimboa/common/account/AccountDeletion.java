package com.izimboa.common.account;

import com.izimboa.common.AccountData;
import com.izimboa.common.CurrentUser;
import com.izimboa.common.IdentityAdmin;
import com.izimboa.common.Roles;
import java.net.URI;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.client.RestClientException;

/**
 * Suppression immédiate et définitive d'un compte (décision 87). Tout se passe dans une seule transaction et le compte
 * de connexion part en dernier : si une étape échoue, rien n'est effacé et la personne peut recommencer.
 */
@Service
class AccountDeletion {

    private static final Logger log = LoggerFactory.getLogger(AccountDeletion.class);
    /** Comptes de l'équipe : un administrateur les ferme, sinon plus personne ne pourrait gérer le service. */
    private static final Set<String> TEAM = Set.of(Roles.ADMIN, Roles.OPERATEUR, Roles.VALIDATEUR, Roles.CONSEILLER);

    private final List<AccountData> modules;
    private final IdentityAdmin identity;

    AccountDeletion(List<AccountData> modules, IdentityAdmin identity) {
        this.modules = modules;
        this.identity = identity;
    }

    @Transactional
    public void delete(CurrentUser user) {
        if (user.roles().stream().anyMatch(TEAM::contains)) {
            throw problem(HttpStatus.CONFLICT, "team-account",
                    "Ce compte appartient à l'équipe Izimboa : un administrateur doit d'abord retirer vos droits.");
        }
        for (var m : modules) {
            m.blocker(user).ifPresent(why -> { throw problem(HttpStatus.CONFLICT, "account-in-use", why); });
        }
        modules.forEach(m -> m.erase(user));
        try {
            identity.delete(user.id());
        } catch (RestClientException | IdentityAdmin.IdentityException e) {
            log.error("Suppression du compte {} impossible dans Keycloak, rien n'a été effacé", user.id(), e);
            throw problem(HttpStatus.SERVICE_UNAVAILABLE, "account-deletion-unavailable",
                    "La suppression n'a pas abouti et rien n'a été effacé. Réessayez dans un instant.");
        }
        log.info("Compte {} supprimé à la demande de la personne", user.id());
    }

    private static ErrorResponseException problem(HttpStatus status, String code, String detail) {
        var p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setType(URI.create("https://api.izimboa.com/problems/" + code));
        p.setProperty("code", code);
        return new ErrorResponseException(status, p, null);
    }
}
