package com.izimboa.common.security;

import com.izimboa.common.CurrentUser;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Permet à n'importe quel contrôleur de recevoir un paramètre {@link CurrentUser}
 * sans connaître Spring Security ni Keycloak. Sur une route publique, {@code Optional<CurrentUser>} est vide
 * pour un visiteur sans compte.
 */
@Configuration
class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentUser.class.equals(parameter.getParameterType()) || optional(parameter);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        var user = current();
        if (optional(parameter)) return Optional.ofNullable(user);
        if (user != null) return user;
        throw new AuthenticationCredentialsNotFoundException("Connexion requise");
    }

    private static boolean optional(MethodParameter parameter) {
        return Optional.class.equals(parameter.getParameterType())
                && CurrentUser.class.equals(parameter.nested().getNestedParameterType());
    }

    private static CurrentUser current() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken auth) {
            return CurrentUserResolver.from(auth);
        }
        if (authentication instanceof ApiKeyAuthentication key) {
            return key.user();
        }
        return null;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }
}
