"use client";

import { useCallback, useEffect, useState } from "react";
import { AdminShell } from "@/components/Admin";
import { api, ApiError, type CountrySetting } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export default function CountriesPage() {
  return (
    <AdminShell adminOnly>
      <Countries />
    </AdminShell>
  );
}

/** « CM » → drapeau du Cameroun. */
const flag = (code: string) => String.fromCodePoint(...[...code].map((c) => 127397 + c.charCodeAt(0)));

/** Pays autorisés à l'inscription (décision 90) : chaque case cochée compte tout de suite, sans nouvelle version. */
function Countries() {
  const { token } = useAuth();
  const [rows, setRows] = useState<CountrySetting[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async (path = "/v1/admin/countries", method = "GET", body?: unknown) => {
    setBusy(true);
    setError(null);
    try {
      setRows(await api<CountrySetting[]>(path, { method, body, token: await token() }));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      // L'écran revient à ce que le serveur a vraiment gardé.
      setRows(await token().then((t) => api<CountrySetting[]>("/v1/admin/countries", { token: t })).catch(() => []));
    } finally {
      setBusy(false);
    }
  }, [token]);

  useEffect(() => { load(); }, [load]);

  const allow = (code: string, allowed: boolean) => {
    setRows((all) => all && all.map((c) => (c.code === code ? { ...c, allowed } : c))); // la case réagit sans attendre le réseau
    load(`/v1/admin/countries/${code}`, "PUT", { allowed });
  };

  const open = rows?.filter((c) => c.allowed) ?? [];
  return (
    <>
      <div className="page-head">
        <div>
          <h1>Pays autorisés</h1>
          <p className="muted">À l&apos;inscription dans Izimboa Pro, seuls les pays cochés sont proposés. Le changement est immédiat.</p>
        </div>
      </div>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      <div className="alert alert-info">
        Cocher un pays ouvre les inscriptions, pas encore les livraisons : les villes, les prix et la monnaie du pays se préparent à part.
        Décocher un pays arrête les nouvelles inscriptions ; les livreurs déjà validés continuent.
      </div>
      {rows === null ? <div className="skeleton tall" /> : rows.length > 0 && (
        <section className="card">
          <h2 className="card-title" aria-live="polite">
            {open.length === 0 ? "Aucun pays autorisé : personne ne peut s'inscrire" : `${open.length} pays autorisé${open.length > 1 ? "s" : ""} : ${open.map((c) => c.name).join(", ")}`}
          </h2>
          <div className="country-grid">
            {rows.map((c) => (
              <label key={c.code} className="check">
                <input type="checkbox" disabled={busy} checked={c.allowed}
                  onChange={(e) => allow(c.code, e.target.checked)} />
                <span><span aria-hidden="true">{flag(c.code)}</span> {c.allowed ? <strong>{c.name}</strong> : c.name}</span>
              </label>
            ))}
          </div>
        </section>
      )}
    </>
  );
}
