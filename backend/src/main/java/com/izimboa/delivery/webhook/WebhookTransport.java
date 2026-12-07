package com.izimboa.delivery.webhook;

import java.net.URI;
import java.util.Map;

/** Envoi HTTP d'une notification : remplaçable dans les tests. */
interface WebhookTransport {

    /** {@code status} : code HTTP reçu (0 si aucune réponse) ; {@code error} : raison d'un échec, sinon null. */
    record Result(int status, String error) {
        boolean ok() {
            return error == null && status >= 200 && status < 300;
        }
    }

    Result post(URI url, Map<String, String> headers, String body);
}
