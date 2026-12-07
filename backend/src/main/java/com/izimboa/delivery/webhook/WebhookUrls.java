package com.izimboa.delivery.webhook;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

/**
 * Adresses de notification acceptées : HTTPS vers un serveur public. Jamais notre propre réseau (localhost,
 * adresses privées) : un vendeur ne doit pas pouvoir faire appeler nos services internes par l'API.
 */
final class WebhookUrls {

    private WebhookUrls() {}

    /** Vérifie l'adresse saisie ; renvoie le message à montrer au vendeur, ou null si elle convient. */
    static String problem(String raw) {
        if (raw == null || raw.isBlank()) return "Indiquez l'adresse de votre site qui recevra les notifications.";
        if (raw.length() > 500) return "Adresse trop longue (500 caractères au plus).";
        URI uri;
        try {
            uri = URI.create(raw.strip());
        } catch (IllegalArgumentException e) {
            return "Adresse invalide.";
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) return "L'adresse doit commencer par https:// (connexion chiffrée).";
        String host = uri.getHost();
        if (host == null || host.isBlank()) return "Adresse invalide.";
        if (uri.getUserInfo() != null) return "L'adresse ne doit pas contenir d'identifiant ni de mot de passe.";
        String h = host.toLowerCase(Locale.ROOT);
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")
                || h.endsWith(".izimboa.lan") || !h.contains(".")) {
            return "L'adresse doit être celle d'un serveur public sur Internet.";
        }
        if (isIpLiteral(h)) {
            try {
                if (!isPublic(InetAddress.getByName(h.replace("[", "").replace("]", "")))) {
                    return "L'adresse doit être celle d'un serveur public sur Internet.";
                }
            } catch (UnknownHostException e) {
                return "Adresse invalide.";
            }
        }
        return null;
    }

    static boolean isPublic(InetAddress a) {
        return !(a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress() || isCarrierNat(a) || isUniqueLocalV6(a));
    }

    private static boolean isIpLiteral(String h) {
        return h.startsWith("[") || h.matches("\\d{1,3}(\\.\\d{1,3}){3}");
    }

    private static boolean isCarrierNat(InetAddress a) {
        byte[] b = a.getAddress();
        return b.length == 4 && (b[0] & 0xff) == 100 && (b[1] & 0xc0) == 64;
    }

    private static boolean isUniqueLocalV6(InetAddress a) {
        byte[] b = a.getAddress();
        return b.length == 16 && (b[0] & 0xfe) == 0xfc;
    }
}
