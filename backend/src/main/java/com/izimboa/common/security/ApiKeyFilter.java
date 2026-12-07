package com.izimboa.common.security;

import com.izimboa.common.apikey.ApiKeys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reconnaît une clé d'API (en-tête {@code Authorization: Bearer izb_live_…} ou {@code X-Api-Key}) et authentifie
 * l'appel au nom de son propriétaire (décision 78). Une clé n'ouvre que les routes des livraisons, et au plus
 * {@value #PER_MINUTE} appels par minute.
 */
class ApiKeyFilter extends OncePerRequestFilter {

    static final int PER_MINUTE = 120;
    private static final String UUID_RE = "[0-9a-fA-F-]{36}";

    /** Routes ouvertes à une clé : prix, création, suivi et annulation de ses livraisons, recherche de lieux. */
    private static final List<Route> ALLOWED = List.of(
            new Route("GET", "/v1/delivery/zones"),
            new Route("GET", "/v1/delivery/tariffs"),
            new Route("GET", "/v1/delivery/places"),
            new Route("POST", "/v1/delivery/quotes"),
            new Route("POST", "/v1/delivery/deliveries"),
            new Route("GET", "/v1/delivery/deliveries"),
            new Route("GET", "/v1/delivery/deliveries/" + UUID_RE),
            new Route("POST", "/v1/delivery/deliveries/" + UUID_RE + "/cancel"));

    record Route(String method, Pattern path) {
        Route(String method, String path) {
            this(method, Pattern.compile(path));
        }

        boolean matches(String m, String p) {
            return method.equals(m) && path.matcher(p).matches();
        }
    }

    private record Window(long minute, int count) {}

    private final ApiKeys keys;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    ApiKeyFilter(ApiKeys keys, Clock clock) {
        this.keys = keys;
        this.clock = clock;
    }

    /** La clé portée par l'appel, ou null. */
    static String keyOf(HttpServletRequest request) {
        String header = request.getHeader("X-Api-Key");
        if (header != null && !header.isBlank()) return header.strip();
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = auth.substring(7).strip();
            if (token.startsWith(ApiKeys.KEY_START)) return token;
        }
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String secret = keyOf(request);
        if (secret == null) {
            chain.doFilter(request, response);
            return;
        }
        if ("OPTIONS".equals(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        var user = keys.authenticate(secret);
        if (user.isEmpty()) {
            fail(response, 401, "invalid-api-key", "Clé d'API inconnue ou supprimée.");
            return;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (ALLOWED.stream().noneMatch(r -> r.matches(request.getMethod(), path))) {
            fail(response, 403, "api-key-route-forbidden",
                    "Une clé d'API donne accès seulement aux livraisons (prix, création, suivi, annulation).");
            return;
        }
        long minute = clock.millis() / 60_000;
        var w = windows.compute(ApiKeys.fingerprint(secret),
                (k, old) -> old == null || old.minute() != minute ? new Window(minute, 1) : new Window(minute, old.count() + 1));
        if (windows.size() > 10_000) windows.entrySet().removeIf(e -> e.getValue().minute() != minute);
        response.setHeader("X-RateLimit-Limit", String.valueOf(PER_MINUTE));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, PER_MINUTE - w.count())));
        if (w.count() > PER_MINUTE) {
            response.setHeader("Retry-After", String.valueOf(60 - (clock.millis() / 1000) % 60));
            fail(response, 429, "rate-limited", "Trop d'appels : au plus " + PER_MINUTE + " par minute et par clé.");
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(new ApiKeyAuthentication(user.get()));
        chain.doFilter(request, response);
    }

    private static void fail(HttpServletResponse response, int status, String code, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"type\":\"https://api.izimboa.com/problems/" + code + "\",\"status\":" + status
                + ",\"code\":\"" + code + "\",\"detail\":\"" + detail.replace("\"", "'") + "\"}");
    }
}
