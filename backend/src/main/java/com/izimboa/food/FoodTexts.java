package com.izimboa.food;

import com.izimboa.delivery.DeliveryProblem;
import java.security.SecureRandom;
import org.springframework.http.HttpStatus;

/** Petits outils de Manger : textes saisis, références, erreurs. */
final class FoodTexts {

    /** Sans 0/O, 1/I/L : se dicte au téléphone sans confusion. */
    private static final char[] ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private FoodTexts() {}

    static String reference() {
        var sb = new StringBuilder("MA-");
        for (int i = 0; i < 6; i++) sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        return sb.toString();
    }

    /** Texte nettoyé, ou null s'il est vide ; coupé à {@code max} caractères. */
    static String clean(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String v = s.replaceAll("\\s+", " ").strip();
        return v.length() > max ? v.substring(0, max) : v;
    }

    static String required(String s, int max, String message) {
        String v = clean(s, max);
        if (v == null) throw DeliveryProblem.invalid(message);
        return v;
    }

    static DeliveryProblem notFound(String what) {
        return DeliveryProblem.of(HttpStatus.NOT_FOUND, "food-not-found", what);
    }

    static DeliveryProblem conflict(String code, String message) {
        return DeliveryProblem.of(HttpStatus.CONFLICT, code, message);
    }

    static DeliveryProblem closed() {
        return DeliveryProblem.of(HttpStatus.FORBIDDEN, "food-closed", "Manger n'est pas encore ouvert.");
    }
}
