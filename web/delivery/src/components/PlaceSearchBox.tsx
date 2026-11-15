"use client";

import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { api, ApiError, type GeoPoint, type Place } from "@/lib/api";

/**
 * Recherche d'un quartier, d'un carrefour ou d'un lieu connu, proche de {@code near} (décision 77).
 * Pendant la saisie : suggestions tirées de notre index des quartiers et repères de Douala et Yaoundé.
 * « Chercher » : le même index, complété par OpenStreetMap.
 */
export function PlaceSearchBox({ near, onPick, placeholder }: {
  near?: GeoPoint;
  onPick: (p: Place) => void;
  placeholder?: string;
}) {
  const id = useId();
  const [q, setQ] = useState("");
  const [list, setList] = useState<Place[] | null>(null);
  const [searched, setSearched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const seq = useRef(0);
  const picked = useRef<string | null>(null);

  const query = async (text: string, quick: boolean) => {
    const params = new URLSearchParams({ q: text });
    if (near) { params.set("lat", String(near.lat)); params.set("lng", String(near.lng)); }
    if (quick) params.set("quick", "true");
    return api<Place[]>(`/v1/delivery/places?${params}`);
  };

  // Suggestions pendant la saisie (après une courte pause, la dernière frappe l'emporte).
  useEffect(() => {
    const text = q.trim();
    if (text.length < 2 || text === picked.current) return;
    const mine = ++seq.current;
    const timer = setTimeout(async () => {
      try {
        const found = await query(text, true);
        if (mine === seq.current) { setList(found); setSearched(false); }
      } catch {
        /* les suggestions sont un confort : la recherche complète reste possible */
      }
    }, 250);
    return () => clearTimeout(timer);
    // `near` change à chaque glissement d'épingle : on ne relance pas la recherche pour autant.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [q]);

  const search = async (e?: FormEvent) => {
    e?.preventDefault();
    const text = q.trim();
    if (text.length < 3) return setError("Tapez au moins 3 lettres.");
    const mine = ++seq.current;
    setBusy(true);
    setError(null);
    try {
      const found = await query(text, false);
      if (mine === seq.current) { setList(found); setSearched(true); }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Recherche indisponible. Placez l'épingle sur la carte.");
    } finally {
      setBusy(false);
    }
  };

  const pick = (p: Place) => {
    picked.current = p.name;
    seq.current++;
    setQ(p.name);
    setList(null);
    setSearched(false);
    onPick(p);
  };

  const change = (text: string) => {
    setQ(text);
    setError(null);
    picked.current = null;
    if (text.trim().length < 2) { seq.current++; setList(null); setSearched(false); }
  };

  return (
    <div className="place-search">
      <form className="paste-row" onSubmit={search} role="search">
        <label className="sr-only" htmlFor={id}>Chercher un quartier ou un lieu</label>
        <input id={id} type="search" value={q} onChange={(e) => change(e.target.value)} enterKeyHint="search"
          placeholder={placeholder ?? "Quartier, carrefour, commerce… ex. Carrefour Kotto"} maxLength={120} autoComplete="off"
          aria-controls={`${id}-list`} aria-expanded={!!list && list.length > 0} />
        <button type="submit" className="btn btn-navy btn-sm" disabled={busy}>{busy ? "…" : "Chercher"}</button>
      </form>
      {error && <p className="field-error">{error}</p>}
      {list && list.length === 0 && searched && (
        <p className="muted small">Aucun lieu trouvé. Essayez un autre nom (quartier, carrefour, commerce), ou placez l&apos;épingle sur la carte.</p>
      )}
      {list && list.length > 0 && (
        <ul className="place-results" id={`${id}-list`} aria-label="Lieux trouvés">
          {list.map((r, i) => (
            <li key={`${r.lat},${r.lng},${i}`}>
              <button type="button" onClick={() => pick(r)}>
                <strong>{r.name}</strong>
                {r.detail && <span className="muted small">{r.detail}</span>}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
