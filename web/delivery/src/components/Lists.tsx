"use client";

import { useCallback, useEffect, useState, type ReactNode } from "react";
import { api, ApiError } from "@/lib/api";
import { useAuth } from "@/lib/auth";

/** Liste chargée depuis l'API, avec une action qui recharge ensuite. */
export function useList<T>(path: string) {
  const { token } = useAuth();
  const [rows, setRows] = useState<T[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setRows(await api<T[]>(path, { token: await token() }));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      setRows((r) => r ?? []);
    }
  }, [path, token]);
  useEffect(() => { load(); }, [load]);

  /** Renvoie true si l'action a réussi. */
  const act = async (target: string, body?: unknown, method = "POST") => {
    setBusy(true);
    setError(null);
    try {
      await api(target, { method, body, token: await token() });
      await load();
      return true;
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      return false;
    } finally {
      setBusy(false);
    }
  };
  return { rows, error, setError, busy, act, load };
}

export function State({ rows, error, empty, children }: { rows: unknown[] | null; error: string | null; empty: string; children: ReactNode }) {
  return (
    <>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {rows === null ? <div className="skeleton tall" /> : rows.length === 0 ? <p className="empty muted">{empty}</p> : children}
    </>
  );
}

/** Motif obligatoire, montré à la personne concernée. */
export function WithReason({ label, action, busy, onConfirm }: { label: string; action: string; busy: boolean; onConfirm: (reason: string) => Promise<boolean> }) {
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  if (!open) return <button type="button" className="btn btn-outline btn-sm" disabled={busy} onClick={() => setOpen(true)}>{action}</button>;
  return (
    <div className="fields">
      <label className="field">
        <span className="field-label">{label}</span>
        <input value={reason} maxLength={300} onChange={(e) => setReason(e.target.value)} />
      </label>
      <div className="actions-row">
        <button type="button" className="btn btn-navy btn-sm" disabled={busy || !reason.trim()}
          onClick={async () => { if (await onConfirm(reason.trim())) { setOpen(false); setReason(""); } }}>{action}</button>
        <button type="button" className="btn btn-outline btn-sm" onClick={() => setOpen(false)}>Retour</button>
      </div>
    </div>
  );
}
