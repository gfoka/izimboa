package com.izimboa.common.security;

import com.izimboa.common.apikey.ApiKeys;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Sécurité de l'API : sans état (pas de session), chaque appel porte un jeton Keycloak (OAuth 2 / OIDC)
 * dont la signature, l'émetteur et l'audience (izimboa-api) sont vérifiés.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, ObjectProvider<ApiKeys> apiKeys, ObjectProvider<Clock> clock) throws Exception {
        // Une clé d'API (izb_live_…) n'est pas un jeton Keycloak : le filtre des clés s'en charge (décision 78).
        var standard = new DefaultBearerTokenResolver();
        BearerTokenResolver keycloakTokens = request -> ApiKeyFilter.keyOf(request) != null ? null : standard.resolve(request);
        // Absent des tests partiels (une seule couche web) : les clés n'y sont alors pas reconnues.
        var keys = apiKeys.getIfAvailable();
        if (keys != null) {
            http.addFilterBefore(new ApiKeyFilter(keys, clock.getIfAvailable(Clock::systemUTC)), BearerTokenAuthenticationFilter.class);
        }
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers(HttpMethod.GET, "/v1/delivery/zones", "/v1/delivery/tariffs", "/v1/delivery/track/*", "/v1/delivery/track/*/courier-position", "/v1/delivery/track/*/trace", "/v1/delivery/places", "/v1/rides/config", "/v1/rentals/vehicles", "/v1/rentals/vehicles/*/photo", "/v1/food/config", "/v1/food/restaurants", "/v1/food/restaurants/*", "/v1/food/photos/*", "/v1/countries").permitAll()
                .requestMatchers(HttpMethod.POST, "/v1/delivery/quotes", "/v1/rides/quotes", "/v1/mobile/reports", "/v1/contact-requests", "/v1/delivery/track/*/dropoff", "/v1/delivery/track/*/rating").permitAll()
                // Webhook Meta (WhatsApp) : authentifié par la signature HMAC du corps, pas par un jeton (décision 75).
                .requestMatchers("/v1/whatsapp/webhook").permitAll()
                .requestMatchers("/actuator/**").hasRole("admin")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.bearerTokenResolver(keycloakTokens).jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakJwtConverter())));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${izimboa.cors.allowed-origin-patterns}") List<String> origins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key", "Accept-Language"));
        cors.setExposedHeaders(List.of("X-RateLimit-Limit", "X-RateLimit-Remaining", "Retry-After"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
