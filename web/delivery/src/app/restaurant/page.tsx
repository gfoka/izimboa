"use client";

import { useCallback, useEffect, useState, type ReactNode } from "react";
import { AppShell, RequireLogin } from "@/components/AppShell";
import { WithReason } from "@/components/Lists";
import { MapPicker } from "@/components/MapPicker";
import { useAwake, useKitchen, useRinging } from "@/components/useKitchen";
import { api, ApiError, type Country, type Dish, type FoodAmounts, type GeoPoint, type KitchenOrder, type Restaurant } from "@/lib/api";
import { API_URL } from "@/lib/config";
import { useAuth } from "@/lib/auth";
import { courierText, FOOD_STATUS, foodEnding, shrinkPhoto, thisMonth } from "@/lib/food";
import { fcfa, formatDateTime, formatPhone, formatTime } from "@/lib/format";

/** Espace restaurant (décision 89) : commandes en direct, carte, fiche, montants. */
export default function RestaurantPage() {
  return (
    <AppShell>
      <RequireLogin>
        <div className="container page"><Space /></div>
      </RequireLogin>
    </AppShell>
  );
}

const messageOf = (e: unknown) => (e instanceof ApiError || e instanceof Error ? e.message : "Erreur inattendue.");

type Tab = "orders" | "menu" | "sheet" | "history";

function Space() {
  const { token } = useAuth();
  // undefined : en chargement ; null : pas encore de restaurant.
  const [r, setR] = useState<Restaurant | null | undefined>(undefined);
  const [tab, setTab] = useState<Tab | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setError(null);
      setR((await api<Restaurant | undefined>("/v1/food/mine", { token: await token() })) ?? null);
    } catch (e) {
      setError(messageOf(e));
    }
  }, [token]);
  useEffect(() => { load(); }, [load]);

  /** Chaque modification rend la fiche à jour. Renvoie true si elle a réussi. */
  const change = async (path: string, method: string, body?: unknown) => {
    setBusy(true);
    setError(null);
    try {
      setR(await api<Restaurant>(`/v1/food/mine${path}`, { method, body, token: await token() }));
      return true;
    } catch (e) {
      setError(messageOf(e));
      return false;
    } finally {
      setBusy(false);
    }
  };

  const sendPhoto = async (path: string, file: File) => {
    setBusy(true);
    setError(null);
    try {
      const form = new FormData();
      form.append("photo", await shrinkPhoto(file).catch(() => { throw new Error("Photo illisible. Choisissez une image JPEG ou PNG."); }), "photo.jpg");
      const res = await fetch(`${API_URL}/v1/food/mine${path}/photo`, { method: "POST", headers: { Authorization: `Bearer ${await token()}` }, body: form });
      if (!res.ok) throw new Error((await res.json().catch(() => null))?.detail ?? "Photo refusée.");
      setR(await res.json());
    } catch (e) {
      setError(e instanceof TypeError ? "Pas de connexion. Vérifiez votre réseau et réessayez." : messageOf(e));
    } finally {
      setBusy(false);
    }
  };

  // L'écoute, la sonnerie et l'écran allumé continuent quel que soit l'onglet affiché.
  const approved = r?.status === "APPROVED";
  const kitchen = useKitchen(approved);
  const orders = kitchen.live?.orders ?? [];
  const waiting = orders.filter((o) => o.status === "SENT").length;
  const ring = useRinging(waiting > 0);
  const accepting = kitchen.live?.accepting ?? r?.accepting ?? false;
  useAwake(approved && (accepting || orders.length > 0));
  useEffect(() => {
    document.title = waiting > 0 ? `(${waiting}) Nouvelle commande` : "Mon restaurant · Izimboa";
  }, [waiting]);

  const alert = error && <div className="alert alert-error" role="alert">{error}</div>;
  if (r === undefined) return error ? <>{alert}<button type="button" className="btn btn-navy" onClick={load}>Réessayer</button></> : <div className="skeleton tall" />;
  if (r === null) {
    return (
      <>
        <div className="page-head"><div>
          <h1>Inscrire mon restaurant</h1>
          <p className="muted">Vous recevez les commandes ici, en direct. Izimboa envoie un livreur les chercher.</p>
        </div></div>
        {alert}
        <SheetForm r={null} busy={busy} onSave={(body) => change("", "PUT", body)} />
      </>
    );
  }

  const shown: Tab = tab ?? (approved ? "orders" : "menu");
  const tabs: { id: Tab; label: string; show: boolean }[] = [
    { id: "orders", label: waiting ? `Commandes (${waiting})` : "Commandes", show: approved },
    { id: "menu", label: "Carte", show: true },
    { id: "sheet", label: "Fiche", show: true },
    { id: "history", label: "Historique", show: approved },
  ];
  return (
    <>
      <div className="page-head">
        <div>
          <h1>{r.name}</h1>
          <p className="muted">{[r.cuisine, r.address, r.rating !== null && `★ ${r.rating.toLocaleString("fr-FR", { maximumFractionDigits: 1 })} (${r.ratingCount})`].filter(Boolean).join(" · ")}</p>
        </div>
        {approved && (
          <button type="button" className={`btn ${accepting ? "btn-outline" : "btn-sun"}`} disabled={busy}
            onClick={async () => { ring.unlock(); if (await change("/accepting", "PUT", { accepting: !accepting })) await kitchen.refresh().catch(() => {}); }}>
            {accepting ? "Fermer aux commandes" : "Ouvrir aux commandes"}
          </button>
        )}
      </div>
      {alert}
      {approved && kitchen.lost && <div className="alert alert-error" role="alert">Connexion perdue : vous ne recevez plus les commandes. Nouvel essai en cours. Sans connexion, votre restaurant est montré fermé.</div>}
      {approved && (accepting || waiting > 0) && !ring.unlocked && (
        <button type="button" className="btn btn-sun btn-block" onClick={() => ring.unlock()}>Activer la sonnerie des commandes</button>
      )}
      <Review r={r} busy={busy} onSubmit={() => change("/submit", "POST")} />
      <div className="tabs" role="group" aria-label="Parties de mon restaurant">
        {tabs.filter((t) => t.show).map((t) => (
          <button key={t.id} type="button" aria-pressed={shown === t.id} className={shown === t.id ? "tab active" : "tab"} onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </div>
      {shown === "orders" && <LiveOrders orders={kitchen.live ? orders : null} accepting={accepting} drift={kitchen.drift} prep={r.prepMinutes} onChanged={kitchen.refresh} onError={setError} />}
      {shown === "menu" && <MenuEditor r={r} busy={busy} change={change} sendPhoto={sendPhoto} />}
      {shown === "sheet" && (
        <>
          <section className="card">
            <h2 className="card-title">Photo du restaurant</h2>
            <PhotoField path={r.photo} label={r.name} busy={busy} onPick={(f) => sendPhoto("", f)} />
          </section>
          <SheetForm key={r.id} r={r} busy={busy} onSave={(body) => change("", "PUT", body)} />
        </>
      )}
      {shown === "history" && <History />}
    </>
  );
}

/** Où en est la vérification par Izimboa. */
function Review({ r, busy, onSubmit }: { r: Restaurant; busy: boolean; onSubmit: () => void }) {
  if (r.status === "APPROVED") return null;
  if (r.status === "PENDING") return <div className="alert alert-info">Izimboa vérifie votre restaurant. Vous pouvez encore compléter votre carte.</div>;
  return (
    <section className="card">
      {r.status === "REFUSED" && <div className="alert alert-warn">Votre restaurant n&apos;est pas accepté pour l&apos;instant{r.reason ? ` : ${r.reason}` : "."} Corrigez, puis renvoyez-le.</div>}
      <p>Ajoutez vos plats avec leur prix, puis envoyez votre restaurant à Izimboa pour vérification.</p>
      <div className="actions-row">
        <button type="button" className="btn btn-sun" disabled={busy || r.dishes.length === 0} onClick={onSubmit}>Envoyer pour vérification</button>
      </div>
    </section>
  );
}

// ---- Commandes en direct ----

const PREP = [10, 15, 20, 30, 45, 60];
const REFUSALS = ["Trop de commandes en ce moment", "Un plat n'est plus disponible", "Nous fermons"];

function LiveOrders({ orders, accepting, drift, prep, onChanged, onError }: {
  orders: KitchenOrder[] | null; accepting: boolean; drift: number; prep: number; onChanged: () => Promise<void>; onError: (m: string | null) => void;
}) {
  const { token } = useAuth();
  const [busy, setBusy] = useState<string | null>(null);
  const act = async (id: string, action: string, body?: unknown) => {
    setBusy(id);
    onError(null);
    try {
      await api(`/v1/food/mine/orders/${id}/${action}`, { method: "POST", body, token: await token() });
      return true;
    } catch (e) {
      onError(messageOf(e));
      return false;
    } finally {
      await onChanged().catch(() => {});
      setBusy(null);
    }
  };
  if (orders === null) return <div className="skeleton tall" />;
  if (orders.length === 0) {
    return accepting
      ? <p className="empty muted">Vous êtes ouvert. Gardez cette page affichée : une sonnerie vous prévient dès qu&apos;une commande arrive.</p>
      : <p className="empty muted">Vous êtes fermé. Ouvrez aux commandes pour apparaître dans l&apos;application Izimboa.</p>;
  }
  const fresh = orders.filter((o) => o.status === "SENT");
  return (
    <>
      {fresh.map((o) => <NewOrder key={o.id} o={o} prep={prep} drift={drift} busy={busy === o.id} act={(a, b) => act(o.id, a, b)} />)}
      {orders.filter((o) => o.status !== "SENT").map((o) => (
        <OrderCard key={o.id} o={o}>
          {courierText(o) && <p>{courierText(o)}{o.courier?.phone && <> <a href={`tel:${o.courier.phone}`}>{formatPhone(o.courier.phone)}</a></>}</p>}
          {o.status === "READY" && <p className="muted">Le livreur donne le numéro <strong>{o.reference}</strong> au comptoir.</p>}
          {(o.status === "ACCEPTED" || o.status === "READY") && (
            <div className="actions-row">
              {o.status === "ACCEPTED" && <button type="button" className="btn btn-sun" disabled={busy === o.id} onClick={() => act(o.id, "ready")}>C&apos;est prêt</button>}
              <WithReason label="Motif (montré au client)" action="Annuler la commande" busy={busy === o.id} onConfirm={(reason) => act(o.id, "cancel", { reason })} />
            </div>
          )}
        </OrderCard>
      ))}
    </>
  );
}

function NewOrder({ o, prep, drift, busy, act }: {
  o: KitchenOrder; prep: number; drift: number; busy: boolean; act: (action: string, body?: unknown) => Promise<boolean>;
}) {
  const [minutes, setMinutes] = useState(prep);
  const [refusing, setRefusing] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  const left = Math.max(0, Math.round((Date.parse(o.answerBy) - now - drift) / 1000));
  const choices = PREP.includes(prep) ? PREP : [...PREP, prep].sort((a, b) => a - b);
  return (
    <OrderCard o={o} highlight>
      <p>Répondez avant <strong>{Math.floor(left / 60)}:{String(left % 60).padStart(2, "0")}</strong>, sinon la commande tombe et votre restaurant se ferme.</p>
      {refusing ? (
        <>
          <p className="field-label">Pourquoi refuser ? Le client verra ce motif.</p>
          <div className="actions-row">
            {REFUSALS.map((m) => <button key={m} type="button" className="btn btn-outline btn-sm" disabled={busy} onClick={() => act("refuse", { reason: m })}>{m}</button>)}
            <WithReason label="Motif (montré au client)" action="Autre motif" busy={busy} onConfirm={(reason) => act("refuse", { reason })} />
            <button type="button" className="btn btn-navy btn-sm" onClick={() => setRefusing(false)}>Retour</button>
          </div>
        </>
      ) : (
        <>
          <div className="actions-row" role="group" aria-label="Temps de préparation">
            {choices.map((m) => (
              <button key={m} type="button" aria-pressed={minutes === m} className={`btn btn-xs ${minutes === m ? "btn-navy" : "btn-outline"}`} onClick={() => setMinutes(m)}>{m} min</button>
            ))}
          </div>
          <div className="actions-row">
            <button type="button" className="btn btn-sun" disabled={busy} onClick={() => act("accept", { prepMinutes: minutes })}>Valider, prêt dans {minutes} min</button>
            <button type="button" className="btn btn-outline" disabled={busy} onClick={() => setRefusing(true)}>Refuser</button>
          </div>
        </>
      )}
    </OrderCard>
  );
}

function OrderCard({ o, highlight, children }: { o: KitchenOrder; highlight?: boolean; children?: ReactNode }) {
  return (
    <section className={highlight ? "card order-new" : "card"} aria-label={`Commande ${o.reference}`}>
      <div className="page-head">
        <div>
          <h2 className="card-title">{o.reference}</h2>
          <p className="muted">Reçue à {formatTime(o.createdAt)}{o.status === "ACCEPTED" && o.readyAt ? ` · à préparer pour ${formatTime(o.readyAt)}` : ""}</p>
        </div>
        <span className={`badge ${FOOD_STATUS[o.status].badge}`}>{FOOD_STATUS[o.status].label}</span>
      </div>
      <ul className="order-lines">
        {o.lines.map((l, i) => (
          <li key={i}><strong>{l.quantity} × {l.name}</strong>{l.note && <span className="order-note">{l.note}</span>}</li>
        ))}
      </ul>
      {o.note && <div className="alert alert-warn">{o.note}</div>}
      <p className="muted">
        {o.clientName}{o.clientPhone && <>, <a href={`tel:${o.clientPhone}`}>{formatPhone(o.clientPhone)}</a></>} · {fcfa(o.mealsXaf)}, dont {fcfa(o.payoutXaf)} pour vous
      </p>
      {children}
    </section>
  );
}

// ---- Carte ----

type DishDraft = { id: string | null; section: string; name: string; description: string; price: string };

function MenuEditor({ r, busy, change, sendPhoto }: {
  r: Restaurant; busy: boolean; change: (path: string, method: string, body?: unknown) => Promise<boolean>; sendPhoto: (path: string, f: File) => Promise<void>;
}) {
  const [draft, setDraft] = useState<DishDraft | null>(null);
  const [removing, setRemoving] = useState<string | null>(null);
  const sections = [...new Set(r.dishes.map((d) => d.section))];
  const save = async () => {
    if (!draft) return;
    const old = r.dishes.find((d) => d.id === draft.id);
    const body = { section: draft.section, name: draft.name, description: draft.description, priceXaf: Number(draft.price.replace(/\s/g, "")), available: old?.available ?? true };
    if (await change(draft.id ? `/dishes/${draft.id}` : "/dishes", draft.id ? "PUT" : "POST", body)) setDraft(null);
  };
  const availability = (d: Dish) => change(`/dishes/${d.id}`, "PUT", { ...d, available: !d.available });

  if (draft) {
    const input = (key: "section" | "name" | "description" | "price", label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}) => (
      <label className="field"><span className="field-label">{label}</span><input value={draft[key]} onChange={(e) => setDraft({ ...draft, [key]: e.target.value })} {...props} /></label>
    );
    return (
      <form className="card" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <h2 className="card-title">{draft.id ? "Modifier le plat" : "Nouveau plat"}</h2>
        <div className="fields two">
          {input("name", "Nom du plat", { maxLength: 80, placeholder: "Ex. Ndolè viande et plantain", required: true })}
          {input("price", "Prix (FCFA)", { type: "number", min: 1, inputMode: "numeric", required: true })}
          {input("section", "Partie de la carte", { maxLength: 60, placeholder: "Ex. Plats, Grillades, Boissons", list: "sections" })}
          {input("description", "Description (facultatif)", { maxLength: 300 })}
        </div>
        <datalist id="sections">{sections.map((s) => <option key={s} value={s} />)}</datalist>
        <div className="actions-row">
          <button type="submit" className="btn btn-sun" disabled={busy}>Enregistrer</button>
          <button type="button" className="btn btn-outline" onClick={() => setDraft(null)}>Annuler</button>
        </div>
      </form>
    );
  }
  return (
    <>
      <div className="actions-row">
        <button type="button" className="btn btn-navy" onClick={() => setDraft({ id: null, section: sections.at(-1) ?? "Plats", name: "", description: "", price: "" })}>Ajouter un plat</button>
      </div>
      {r.dishes.length === 0 && <p className="empty muted">Votre carte est vide. Ajoutez votre premier plat.</p>}
      {sections.map((s) => (
        <section key={s} className="card">
          <h2 className="card-title">{s}</h2>
          {r.dishes.filter((d) => d.section === s).map((d) => (
            <div key={d.id} className="dish">
              <PhotoField path={d.photo} label={d.name} busy={busy} onPick={(f) => sendPhoto(`/dishes/${d.id}`, f)} />
              <div>
                <p><strong>{d.name}</strong> · {fcfa(d.priceXaf)} {!d.available && <span className="badge badge-off">Épuisé</span>}</p>
                {d.description && <p className="muted small">{d.description}</p>}
                <div className="actions-row">
                  <button type="button" className="btn btn-outline btn-xs" disabled={busy} onClick={() => availability(d)}>{d.available ? "Marquer épuisé" : "De nouveau disponible"}</button>
                  <button type="button" className="btn btn-outline btn-xs" onClick={() => setDraft({ id: d.id, section: d.section, name: d.name, description: d.description ?? "", price: String(d.priceXaf) })}>Modifier</button>
                  {removing === d.id
                    ? <button type="button" className="btn btn-danger btn-xs" disabled={busy} onClick={() => change(`/dishes/${d.id}`, "DELETE")}>Confirmer le retrait</button>
                    : <button type="button" className="btn btn-outline btn-xs" onClick={() => setRemoving(d.id)}>Retirer</button>}
                </div>
              </div>
            </div>
          ))}
        </section>
      ))}
    </>
  );
}

function PhotoField({ path, label, busy, onPick }: { path: string | null; label: string; busy: boolean; onPick: (f: File) => void }) {
  return (
    <label className="photo-field">
      {/* eslint-disable-next-line @next/next/no-img-element */}
      {path ? <img src={API_URL + path} alt={label} loading="lazy" /> : <span>Ajouter une photo</span>}
      <input type="file" accept="image/*" className="sr-only" disabled={busy} aria-label={`${path ? "Changer" : "Ajouter"} la photo : ${label}`}
        onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ""; if (f) onPick(f); }} />
    </label>
  );
}

// ---- Fiche ----

function SheetForm({ r, busy, onSave }: { r: Restaurant | null; busy: boolean; onSave: (body: unknown) => Promise<boolean> }) {
  const [point, setPoint] = useState<GeoPoint | null>(r ? { lat: r.lat, lng: r.lng } : null);
  const [f, setF] = useState({
    name: r?.name ?? "", cuisine: r?.cuisine ?? "", description: r?.description ?? "", phone: r?.phone ?? "", country: r?.country ?? "", address: r?.address ?? "",
    landmark: r?.landmark ?? "", prepMinutes: String(r?.prepMinutes ?? 20),
  });
  const [saved, setSaved] = useState(false);
  const [countries, setCountries] = useState<Country[]>([]);
  const mine = r?.country;
  useEffect(() => {
    api<Country[]>("/v1/countries").then((open) => {
      // Un pays décoché depuis reste affiché pour un restaurant déjà inscrit.
      setCountries(mine && !open.some((c) => c.code === mine) ? [...open, { code: mine, name: mine }] : open);
      if (open.length === 1) setF((f) => ({ ...f, country: f.country || open[0].code }));
    }).catch(() => {});
  }, [mine]);
  const input = (key: keyof typeof f, label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}) => (
    <label className="field"><span className="field-label">{label}</span>
      <input value={f[key]} onChange={(e) => { setSaved(false); setF({ ...f, [key]: e.target.value }); }} {...props} /></label>
  );
  // Pas de <form> : la recherche de lieu de la carte en est déjà un. L'API vérifie chaque champ.
  return (
    <section className="card">
      <h2 className="card-title">Fiche du restaurant</h2>
      {saved && <div className="alert alert-ok" role="status">Enregistré.</div>}
      <div className="fields two">
        {input("name", "Nom du restaurant", { maxLength: 80, required: true })}
        {input("cuisine", "Type de cuisine (facultatif)", { maxLength: 80, placeholder: "Ex. Camerounaise, grillades" })}
        {input("phone", "Téléphone", { type: "tel", required: true, placeholder: "6 99 12 34 56" })}
        {input("prepMinutes", "Préparation habituelle (minutes)", { type: "number", min: 5, max: 90, required: true })}
      </div>
      {input("description", "Description (facultatif)", { maxLength: 300 })}
      <p className="field-label">Où le livreur vient chercher les commandes</p>
      <MapPicker label="restaurant" color="#0B2545" value={point} onChange={(p) => { setSaved(false); setPoint(p); }} search
        onPlace={(p) => setF((s) => (s.address.trim() ? s : { ...s, address: p.name }))} />
      <div className="fields two">
        <label className="field"><span className="field-label">Pays</span>
          <select value={f.country} required onChange={(e) => { setSaved(false); setF({ ...f, country: e.target.value }); }}>
            <option value="">Choisissez votre pays</option>
            {countries.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}
          </select></label>
        {input("address", "Adresse", { maxLength: 200, required: true })}
        {input("landmark", "Repère (facultatif)", { maxLength: 200, placeholder: "Ex. Face à la pharmacie" })}
      </div>
      <div className="actions-row"><button type="button" className="btn btn-sun" disabled={busy}
        onClick={async () => setSaved(await onSave({ ...f, prepMinutes: Number(f.prepMinutes), lat: point?.lat ?? null, lng: point?.lng ?? null }))}>{r ? "Enregistrer" : "Continuer vers la carte"}</button></div>
    </section>
  );
}

// ---- Historique ----

function History() {
  const { token } = useAuth();
  const [month, setMonth] = useState(thisMonth);
  const [amounts, setAmounts] = useState<FoodAmounts | null>(null);
  const [rows, setRows] = useState<KitchenOrder[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    (async () => {
      try { setRows(await api<KitchenOrder[]>("/v1/food/mine/orders", { token: await token() })); } catch (e) { setError(messageOf(e)); }
    })();
  }, [token]);
  useEffect(() => {
    if (!month) return;
    let stale = false;
    (async () => {
      try {
        const a = await api<FoodAmounts>(`/v1/food/mine/amounts?month=${month}`, { token: await token() });
        if (!stale) setAmounts(a);
      } catch (e) { if (!stale) setError(messageOf(e)); }
    })();
    return () => { stale = true; };
  }, [month, token]);
  return (
    <>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      <section className="card">
        <label className="field"><span className="field-label">Mois</span><input type="month" value={month} max={thisMonth()} onChange={(e) => setMonth(e.target.value)} /></label>
        {amounts && <p>{amounts.orders} commande{amounts.orders > 1 ? "s" : ""} livrée{amounts.orders > 1 ? "s" : ""} : {fcfa(amounts.mealsXaf)} de repas, {fcfa(amounts.commissionXaf)} de commission Izimboa, <strong>{fcfa(amounts.payoutXaf)} pour vous</strong>.</p>}
      </section>
      {rows === null ? !error && <div className="skeleton tall" /> : rows.length === 0 ? <p className="empty muted">Aucune commande terminée pour l&apos;instant.</p> : rows.map((o) => (
        <section key={o.id} className="card">
          <div className="page-head">
            <div><h2 className="card-title">{o.reference}</h2><p className="muted">{formatDateTime(o.createdAt)} · {o.lines.map((l) => `${l.quantity} × ${l.name}`).join(", ")}</p></div>
            <span className={`badge ${FOOD_STATUS[o.status].badge}`}>{FOOD_STATUS[o.status].label}</span>
          </div>
          {o.status === "DELIVERED" ? <p>{fcfa(o.payoutXaf)} pour vous</p> : foodEnding(o) && <p className="muted">{foodEnding(o)}</p>}
          {o.stars !== null && <p>★ {o.stars} sur 5{o.ratingComment ? ` : ${o.ratingComment}` : ""}</p>}
        </section>
      ))}
    </>
  );
}
