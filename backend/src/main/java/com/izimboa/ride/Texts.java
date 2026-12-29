package com.izimboa.ride;

import com.izimboa.delivery.DeliveryProblem;
import java.security.SecureRandom;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;

/** Petits outils communs aux trajets et aux locations. */
public final class Texts {

    public static final ZoneId ZONE = ZoneId.of("Africa/Douala");

    /** Sans 0/O, 1/I/L : se dicte au téléphone sans confusion. */
    private static final char[] ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private Texts() {}

    public static String reference(String prefix) {
        var sb = new StringBuilder(prefix);
        for (int i = 0; i < 6; i++) sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        return sb.toString();
    }

    public static String code() {
        return "%04d".formatted(RANDOM.nextInt(10_000));
    }

    /** Texte nettoyé, ou null s'il est vide ; coupé à {@code max} caractères. */
    public static String clean(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String v = s.replaceAll("[ \\t]+", " ").strip();
        return v.length() > max ? v.substring(0, max) : v;
    }

    public static String required(String s, int max, String message) {
        String v = clean(s, max);
        if (v == null) throw DeliveryProblem.invalid(message);
        return v;
    }

    public static DeliveryProblem notFound(String what) {
        return DeliveryProblem.of(HttpStatus.NOT_FOUND, "ride-not-found", what);
    }

    public static DeliveryProblem conflict(String code, String message) {
        return DeliveryProblem.of(HttpStatus.CONFLICT, code, message);
    }

    public static DeliveryProblem closed() {
        return DeliveryProblem.of(HttpStatus.FORBIDDEN, "ride-closed", "Ce service n'est pas ouvert pour le moment.");
    }
}
