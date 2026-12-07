"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { AppShell, RequireLogin } from "@/components/AppShell";
import { api, ApiError, type ApiKeyInfo, type CreatedApiKey, type WebhookCall, type WebhookEndpoint } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatDateTime } from "@/lib/format";

/** Page « Développeurs » du vendeur : clés d'API et notifications automatiques vers son site (décision 78). */
export default function DeveloperKeysPage() {
  return (
    <AppShell>
      <RequireLogin>
        <div className="container page">
          <div className="page-head">
            <div>
              <h1>Développeurs</h1>
              <p className="muted">
                Branchez votre site sur Izimboa : il crée vos livraisons et reçoit chaque étape tout seul.{" "}
                <Link href="/developpeurs/" className="link">Lire la documentation</Link>
              </p>
            </div>
          </div>
          <Keys />
          <Notifications />
        </div>
      </RequireLogin>
    </AppShell>
  );
}

function CopyButton({ text, label = "Copier" }: { text: string; label?: string }) {
  const [done, setDone] = useState(false);
  return (
    <button type="button" className="btn btn-outline btn-sm" onClick={async () => {
      try { await navigator.clipboard.writeText(text); setDone(true); setTimeout(() => setDone(false), 2000); } catch { /* sélection manuelle */ }
    }}>{done ? "Copié" : label}</button>
  );
}

function Keys() {
  const { token } = useAuth();
  const [keys, setKeys] = useState<ApiKeyInfo[] | null>(null);
  const [name, setName] = useState("");
  const [created, setCreated] = useState<CreatedApiKey | null>(null);
  const [confirm, setConfirm] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setKeys(await api<ApiKeyInfo[]>("/v1/developer/keys", { token: await token() }));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      setKeys([]);
    }
  }, [token]);
  useEffect(() => { load(); }, [load]);

  const create = async () => {
    setBusy(true); setError(null);
    try {
      setCreated(await api<CreatedApiKey>("/v1/developer/keys", { method: "POST", body: { name: name.trim() || null }, token: await token() }));
      setName("");
      await load();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
    } finally { setBusy(false); }
  };

  const revoke = async (id: string) => {
    setBusy(true); setError(null);
    try {
      await api<void>(`/v1/developer/keys/${id}`, { method: "DELETE", token: await token() });
      setConfirm(null);
      await load();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
    } finally { setBusy(false); }
  };

  const active = keys?.filter((k) => !k.revokedAt) ?? [];
  const old = keys?.filter((k) => k.revokedAt) ?? [];

  return (
    <section className="card dev-card" aria-labelledby="keys-title">
      <h2 id="keys-title" className="card-title">Mes clés d&apos;API</h2>
      <p className="muted small">Une clé par site ou application. Elle agit en votre nom, seulement sur vos livraisons. Gardez-la sur votre serveur.</p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}

      {created && (
        <div className="alert alert-ok key-reveal" role="status">
          <p><strong>Clé « {created.details.name} » créée.</strong> Copiez-la maintenant : elle ne sera plus jamais affichée.</p>
          <div className="key-line">
            <code className="key-value">{created.key}</code>
            <CopyButton text={created.key} />
          </div>
          <button type="button" className="btn btn-navy btn-sm" onClick={() => setCreated(null)}>J&apos;ai copié ma clé</button>
        </div>
      )}

      <form className="dev-form" onSubmit={(e) => { e.preventDefault(); create(); }}>
        <label className="field-label" htmlFor="key-name">Nom de la clé</label>
        <div className="paste-row">
          <input id="key-name" value={name} onChange={(e) => setName(e.target.value)} maxLength={80}
            placeholder="ex. Site WooCommerce, Boutique Shopify" autoComplete="off" />
          <button type="submit" className="btn btn-sun btn-sm" disabled={busy}>Créer une clé</button>
        </div>
      </form>

      {keys === null ? <div className="skeleton" /> : active.length === 0 ? (
        <p className="muted small">Aucune clé active pour l&apos;instant.</p>
      ) : (
        <ul className="dev-list">
          {active.map((k) => (
            <li key={k.id} className="dev-row">
              <div className="dev-row-main">
                <strong>{k.name}</strong>
                <span className="muted small"><code>{k.prefix}…</code> · créée le {formatDateTime(k.createdAt)} ·{" "}
                  {k.lastUsedAt ? `utilisée le ${formatDateTime(k.lastUsedAt)}` : "jamais utilisée"}</span>
              </div>
              {confirm === k.id ? (
                <div className="dev-row-actions">
                  <span className="small">Supprimer ? Votre site ne pourra plus l&apos;utiliser.</span>
                  <button type="button" className="btn btn-sm btn-danger" disabled={busy} onClick={() => revoke(k.id)}>Supprimer</button>
                  <button type="button" className="btn btn-sm btn-outline" onClick={() => setConfirm(null)}>Garder</button>
                </div>
              ) : (
                <button type="button" className="btn btn-sm btn-outline" onClick={() => setConfirm(k.id)}>Supprimer</button>
              )}
            </li>
          ))}
        </ul>
      )}
      {old.length > 0 && (
        <details className="dev-old">
          <summary className="small">Clés supprimées ({old.length})</summary>
          <ul className="dev-list">
            {old.map((k) => (
              <li key={k.id} className="dev-row">
                <div className="dev-row-main">
                  <span>{k.name} <code className="small">{k.prefix}…</code></span>
                  <span className="muted small">{k.revokedReason} · {k.revokedAt && formatDateTime(k.revokedAt)}</span>
                </div>
              </li>
            ))}
          </ul>
        </details>
      )}
    </section>
  );
}

const CALL_STATUS: Record<WebhookCall["status"], { label: string; badge: string }> = {
  SENT: { label: "Reçue", badge: "badge-ok" },
  PENDING: { label: "Nouvel essai prévu", badge: "badge-wait" },
  FAILED: { label: "Échec", badge: "badge-bad" },
};

function Notifications() {
  const { token } = useAuth();
  const [endpoint, setEndpoint] = useState<WebhookEndpoint | null | undefined>(undefined);
  const [url, setUrl] = useState("");
  const [calls, setCalls] = useState<WebhookCall[]>([]);
  const [showSecret, setShowSecret] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const t = await token();
      const e = await api<WebhookEndpoint | undefined>("/v1/delivery/developer/webhook", { token: t });
      setEndpoint(e ?? null);
      if (e) {
        setUrl(e.url);
        setCalls(await api<WebhookCall[]>("/v1/delivery/developer/webhook/calls", { token: t }));
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur inattendue.");
      setEndpoint(null);
    }
  }, [token]);
  useEffect(() => { load(); }, [load]);

  const act = async (fn: (t: string | null) => Promise<unknown>, done?: string) => {
    setBusy(true); setError(null); setInfo(null);
    try {
      await fn(await token());
      if (done) setInfo(done);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Erreur inattendue.");
    } finally { setBusy(false); }
  };

  const save = (enabled = endpoint?.enabled ?? true) =>
    act((t) => api("/v1/delivery/developer/webhook", { method: "PUT", body: { url: url.trim(), enabled }, token: t }), "Adresse enregistrée.");

  const test = () => act(async (t) => {
    const r = await api<WebhookCall>("/v1/delivery/developer/webhook/test", { method: "POST", token: t });
    if (r.status !== "SENT") throw new ApiError(0, "test", `Votre site n'a pas confirmé la réception : ${r.lastError ?? "pas de réponse"}.`);
  }, "Test reçu par votre site (réponse 2xx).");

  return (
    <section className="card dev-card" aria-labelledby="hooks-title">
      <h2 id="hooks-title" className="card-title">Notifications automatiques</h2>
      <p className="muted small">
        À chaque étape de vos livraisons (créée, livreur trouvé, ramassée, en route, livrée, échec, retour, annulée),
        Izimboa envoie un message signé à l&apos;adresse de votre site.{" "}
        <Link href="/developpeurs/#notifications" className="link">Comment le recevoir</Link>
      </p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {info && <div className="alert alert-ok" role="status">{info}</div>}

      <form className="dev-form" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <label className="field-label" htmlFor="hook-url">Adresse de votre site (HTTPS)</label>
        <div className="paste-row">
          <input id="hook-url" type="url" value={url} onChange={(e) => setUrl(e.target.value)} maxLength={500}
            placeholder="https://maboutique.com/izimboa/notifications" autoComplete="off" inputMode="url" />
          <button type="submit" className="btn btn-sun btn-sm" disabled={busy || !url.trim()}>Enregistrer</button>
        </div>
      </form>

      {endpoint && (
        <>
          <div className="dev-secret">
            <span className="field-label">Secret de signature</span>
            <div className="key-line">
              <code className="key-value">{showSecret ? endpoint.secret : "whsec_" + "•".repeat(24)}</code>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => setShowSecret(!showSecret)}>
                {showSecret ? "Masquer" : "Afficher"}
              </button>
              {showSecret && <CopyButton text={endpoint.secret} />}
            </div>
            <p className="field-hint">Votre site s&apos;en sert pour vérifier que chaque notification vient bien d&apos;Izimboa.</p>
          </div>
          <div className="actions-row">
            <button type="button" className="btn btn-navy btn-sm" disabled={busy} onClick={test}>Envoyer un test</button>
            <button type="button" className="btn btn-outline btn-sm" disabled={busy} onClick={() => save(!endpoint.enabled)}>
              {endpoint.enabled ? "Mettre en pause" : "Reprendre les envois"}
            </button>
            <button type="button" className="btn btn-outline btn-sm" disabled={busy}
              onClick={() => act((t) => api("/v1/delivery/developer/webhook/rotate-secret", { method: "POST", token: t }), "Nouveau secret créé : mettez-le à jour sur votre site.")}>
              Changer le secret
            </button>
          </div>
          {!endpoint.enabled && <p className="small muted">Envois en pause : les étapes de vos livraisons ne sont pas envoyées.</p>}

          <h3 className="dev-sub">Derniers envois</h3>
          {calls.length === 0 ? <p className="muted small">Aucun envoi pour l&apos;instant. Essayez « Envoyer un test ».</p> : (
            <div className="table-wrap">
              <table className="docs-table">
                <thead><tr><th>Quand</th><th>Notification</th><th>Résultat</th><th>Détail</th></tr></thead>
                <tbody>
                  {calls.map((c) => (
                    <tr key={c.id}>
                      <td className="nowrap">{formatDateTime(c.createdAt)}</td>
                      <td><code>{c.eventType}</code></td>
                      <td><span className={`badge ${CALL_STATUS[c.status].badge}`}>{CALL_STATUS[c.status].label}</span></td>
                      <td className="small">
                        {c.lastStatusCode ? `HTTP ${c.lastStatusCode}` : ""}{c.lastError ? ` ${c.lastError}` : ""}
                        {c.attempts > 1 ? ` · ${c.attempts} essais` : ""}
                        {c.nextAttemptAt ? ` · prochain essai ${formatDateTime(c.nextAttemptAt)}` : ""}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </section>
  );
}
