"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { api, type KitchenLive } from "@/lib/api";
import { useAuth } from "@/lib/auth";

/**
 * Commandes du restaurant en direct : chaque demande attend jusqu'à 25 secondes côté serveur et revient dès qu'une
 * commande arrive ou avance. C'est aussi cette écoute qui garde le restaurant ouvert aux clients.
 */
export function useKitchen(active: boolean) {
  const { token } = useAuth();
  const [live, setLive] = useState<KitchenLive | null>(null);
  const [lost, setLost] = useState(false);
  /** Écart entre l'heure du serveur et celle de l'appareil, en ms. */
  const [drift, setDrift] = useState(0);

  useEffect(() => {
    if (!active) return;
    let stopped = false;
    let stamp: string | null = null;
    (async () => {
      while (!stopped) {
        try {
          const known: string | null = stamp;
          const next: KitchenLive = await api<KitchenLive>(`/v1/food/mine/live${known ? `?wait=25&known=${encodeURIComponent(known)}` : ""}`, { token: await token() });
          if (stopped) return;
          stamp = next.stamp;
          setDrift(Date.parse(next.now) - Date.now());
          setLive(next);
          setLost(false);
        } catch {
          if (stopped) return;
          setLost(true);
          stamp = null;
          await new Promise<void>((r) => setTimeout(r, 3000));
        }
      }
    })();
    return () => { stopped = true; };
  }, [active, token]);

  /** Montre tout de suite le résultat d'une action, sans attendre le tour suivant. */
  const refresh = useCallback(async () => {
    const next = await api<KitchenLive>("/v1/food/mine/live", { token: await token() });
    setLive(next);
  }, [token]);

  return { live, lost, drift, refresh };
}

/**
 * Sonnerie en boucle. Les navigateurs n'autorisent le son qu'après un appui : `unlock` est appelé par les boutons.
 * Une seule note enregistrée qui tourne en boucle, sans minuterie : elle sonne aussi quand l'onglet est caché.
 */
export function useRinging(ringing: boolean) {
  const context = useRef<AudioContext | null>(null);
  const [unlocked, setUnlocked] = useState(false);

  const unlock = useCallback(async () => {
    context.current ??= new AudioContext();
    await context.current.resume();
    setUnlocked(context.current.state === "running");
  }, []);

  useEffect(() => {
    const c = context.current;
    if (!ringing || !unlocked || !c) return;
    const rate = c.sampleRate;
    const buffer = c.createBuffer(1, rate * 2, rate); // deux notes, puis un silence
    const data = buffer.getChannelData(0);
    for (const [start, pitch] of [[0, 880], [0.25, 1175], [0.5, 880], [0.75, 1175]]) {
      for (let i = 0; i < rate * 0.22; i++) data[Math.round(start * rate) + i] = Math.sin((2 * Math.PI * pitch * i) / rate) * 0.7 * Math.exp((-6 * i) / rate);
    }
    const source = c.createBufferSource();
    source.buffer = buffer;
    source.loop = true;
    source.connect(c.destination);
    source.start();
    return () => source.stop();
  }, [ringing, unlocked]);

  return { unlocked, unlock };
}

/** L'écran reste allumé tant que le restaurant est ouvert. */
export function useAwake(active: boolean) {
  useEffect(() => {
    if (!active || !("wakeLock" in navigator)) return;
    let lock: WakeLockSentinel | null = null;
    let stopped = false;
    const ask = () => {
      if (document.visibilityState !== "visible") return;
      navigator.wakeLock.request("screen").then((l) => { if (stopped) l.release(); else lock = l; }).catch(() => {});
    };
    ask();
    document.addEventListener("visibilitychange", ask);
    return () => { stopped = true; document.removeEventListener("visibilitychange", ask); lock?.release(); };
  }, [active]);
}
