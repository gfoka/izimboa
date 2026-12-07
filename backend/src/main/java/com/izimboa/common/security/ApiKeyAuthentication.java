package com.izimboa.common.security;

import com.izimboa.common.CurrentUser;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Appel authentifié par une clé d'API (décision 78) : agit au nom du vendeur propriétaire de la clé. */
public class ApiKeyAuthentication extends AbstractAuthenticationToken {

    private final CurrentUser user;

    ApiKeyAuthentication(CurrentUser user) {
        super(user.roles().stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList());
        this.user = user;
        setAuthenticated(true);
    }

    public CurrentUser user() {
        return user;
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public Object getPrincipal() {
        return user.id().toString();
    }

    @Override
    public String getName() {
        return user.id().toString();
    }

}
