package com.izimboa.food;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Attente longue (décision 61) : la réponse part dès qu'il y a du nouveau, au plus tard après 25 secondes. */
final class LongWait {

    private static final int MAX_SECONDS = 25;

    private LongWait() {}

    static void until(int seconds, BooleanSupplier changed) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(Math.clamp(seconds, 0, MAX_SECONDS));
        while (!changed.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(1000); // fil virtuel : l'attente ne bloque aucun fil du système
        }
    }
}
