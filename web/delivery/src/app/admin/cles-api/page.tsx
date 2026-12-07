"use client";

import { useCallback, useEffect, useState } from "react";
import { AdminShell } from "@/components/Admin";
import { api, ApiError, type StaffApiKey } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatDateTime, formatPhone } from "@/lib/format";

/** Clés d'API des vendeurs : l'équipe voit qui les utilise et peut en bloquer une (décision 78). */
export default function ApiKeysAdminPage() {
  return (
    <AdminShell>
      <ApiKeysAdmin />
    </AdminShell>
  );
}

function ApiKeysAdmin() {
  const { token } = useAuth();
  const [keys, setKeys] = useState<StaffApiKey[] | null>(null);
  const [blocking, setBlocking] = useState<string | null>(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setKeys(await api<StaffApiKey[]>("/v1/admin/api-keys", { token: await token() }));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      setKeys([]);
    }
  }, [token]);
  useEffect(() => { load(); }, [load]);

  const block = async (id: string) => {
    setBusy(true); setError(null);
    try {
      await api(`/v1/admin/api-keys/${id}/revoke`, { method: "POST", body: { reason: reason.trim() || null }, token: await token() });
      setBlocking(null); setReason("");
      await load();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
    } finally { setBusy(false); }
  };

  const active = keys?.filter((k) => !k.revokedAt).length ?? 0;

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Clés d&apos;API</h1>
          <p className="muted">Sites et applications de vendeurs branchés sur Izimboa : {active} clé{active > 1 ? "s" : ""} active{active > 1 ? "s" : ""}. Bloquez une clé en cas d&apos;abus ou de fuite : elle cesse de marcher tout de suite.</p>
        </div>
      </div>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {keys === null ? <div className="skeleton tall" /> : keys.length === 0 ? (
        <p className="empty muted">Aucun vendeur n&apos;a encore créé de clé.</p>
      ) : (
        <div className="table-wrap card">
          <table className="docs-table">
            <thead><tr><th>Vendeur</th><th>Clé</th><th>Utilisation</th><th>État</th><th></th></tr></thead>
            <tbody>
              {keys.map((k) => (
                <tr key={k.id}>
                  <td>
                    <strong>{k.ownerName ?? "Sans nom"}</strong>
                    <div className="small muted">{k.ownerPhone ? formatPhone(k.ownerPhone) : k.ownerEmail}</div>
                  </td>
                  <td>{k.name}<div className="small muted"><code>{k.prefix}…</code></div></td>
                  <td className="small">Créée le {formatDateTime(k.createdAt)}<br />{k.lastUsedAt ? `Dernier appel ${formatDateTime(k.lastUsedAt)}` : "Jamais utilisée"}</td>
                  <td>
                    {k.revokedAt
                      ? <><span className="badge badge-bad">Bloquée</span><div className="small muted">{k.revokedReason}</div></>
                      : <span className="badge badge-ok">Active</span>}
                  </td>
                  <td>
                    {!k.revokedAt && (blocking === k.id ? (
                      <div className="dev-block">
                        <label className="sr-only" htmlFor={`reason-${k.id}`}>Motif</label>
                        <input id={`reason-${k.id}`} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={300} placeholder="Motif (facultatif)" />
                        <button type="button" className="btn btn-sm btn-danger" disabled={busy} onClick={() => block(k.id)}>Bloquer</button>
                        <button type="button" className="btn btn-sm btn-outline" onClick={() => setBlocking(null)}>Annuler</button>
                      </div>
                    ) : (
                      <button type="button" className="btn btn-sm btn-outline" onClick={() => { setBlocking(k.id); setReason(""); }}>Bloquer</button>
                    ))}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
