package com.izimboa.delivery.webhook;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Envoi réel : 10 secondes au plus, sans suivre les redirections, jamais vers une adresse privée. */
@Component
class HttpWebhookTransport implements WebhookTransport {

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Override
    public Result post(URI url, Map<String, String> headers, String body) {
        try {
            for (InetAddress a : InetAddress.getAllByName(url.getHost())) {
                if (!WebhookUrls.isPublic(a)) return new Result(0, "Adresse privée refusée.");
            }
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            headers.forEach(request::header);
            var response = http.send(request.build(), HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            return new Result(status, status >= 200 && status < 300 ? null : "Réponse HTTP " + status);
        } catch (java.net.UnknownHostException e) {
            return new Result(0, "Adresse introuvable (" + url.getHost() + ").");
        } catch (java.net.http.HttpTimeoutException e) {
            return new Result(0, "Pas de réponse en 10 secondes.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(0, "Envoi interrompu.");
        } catch (Exception e) {
            String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new Result(0, m.length() > 200 ? m.substring(0, 200) : m);
        }
    }
}
