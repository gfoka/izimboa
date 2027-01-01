"use client";

import Link from "next/link";
import { useCallback, useEffect, useState, type ReactNode } from "react";
import { AdminShell, ProtectedPhoto } from "@/components/Admin";
import {
  api, ApiError, type PhotoKind, type RentalVehicle, type RideCategory, type RideDriver, type RideSetup, type RideTariff,
  type StaffRental, type StaffRide,
} from "@/lib/api";
import { API_URL } from "@/lib/config";
import { useAuth } from "@/lib/auth";
import { fcfa, formatDateTime, formatPhone, km } from "@/lib/format";

/** Course (décision 83) : chauffeurs à vérifier, voitures à louer, demandes de location, trajets et prix. */
export default function CoursePage() {
  return (
    <AdminShell>
      <Course />
    </AdminShell>
  );
}

type Section = "drivers" | "vehicles" | "rentals" | "rides" | "setup";
const CATEGORY: Record<RideCategory, string> = { MOTO: "Moto", CAR: "Voiture" };

function Course() {
  const { roles } = useAuth();
  const staff = roles.includes("operateur") || roles.includes("admin");
  const [section, setSection] = useState<Section>("drivers");
  const sections: { id: Section; label: string; show: boolean }[] = [
    { id: "drivers", label: "Chauffeurs", show: true },
    { id: "vehicles", label: "Voitures à louer", show: true },
    { id: "rentals", label: "Demandes de location", show: staff },
    { id: "rides", label: "Trajets", show: staff },
    { id: "setup", label: "Prix et services", show: staff },
  ];
  return (
    <>
      <div className="page-head">
        <div>
          <h1>Course</h1>
          <p className="muted">Trajets immédiats en moto et en voiture, et location de véhicules.</p>
        </div>
      </div>
      <div className="actions-row" role="group" aria-label="Parties de Course">
        {sections.filter((s) => s.show).map((s) => (
          <button key={s.id} type="button" aria-pressed={section === s.id}
            className={`btn btn-sm ${section === s.id ? "btn-navy" : "btn-outline"}`} onClick={() => setSection(s.id)}>{s.label}</button>
        ))}
      </div>
      {section === "drivers" && <Drivers />}
      {section === "vehicles" && <Vehicles />}
      {section === "rentals" && <Rentals />}
      {section === "rides" && <Rides />}
      {section === "setup" && <Setup />}
    </>
  );
}

/** Liste chargée depuis l'API, avec une action qui recharge ensuite. */
function useList<T>(path: string) {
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

function State({ rows, error, empty, children }: { rows: unknown[] | null; error: string | null; empty: string; children: ReactNode }) {
  return (
    <>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {rows === null ? <div className="skeleton tall" /> : rows.length === 0 ? <p className="empty muted">{empty}</p> : children}
    </>
  );
}

/** Motif obligatoire, montré à la personne concernée. */
function WithReason({ label, action, busy, onConfirm }: { label: string; action: string; busy: boolean; onConfirm: (reason: string) => Promise<boolean> }) {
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

// ---- Chauffeurs ----

const DRIVER_STATUS: Record<RideDriver["status"], { label: string; badge: string }> = {
  PENDING: { label: "À vérifier", badge: "badge-wait" },
  APPROVED: { label: "Autorisé", badge: "badge-ok" },
  REFUSED: { label: "Refusé", badge: "badge-bad" },
  SUSPENDED: { label: "Suspendu", badge: "badge-bad" },
};

function Drivers() {
  const { roles } = useAuth();
  const canDecide = roles.includes("validateur") || roles.includes("admin");
  const { rows, error, busy, act } = useList<RideDriver>("/v1/rides/admin/drivers");
  return (
    <State rows={rows} error={error} empty="Aucun livreur n'a encore demandé à devenir chauffeur. Il le fait dans Izimboa Pro.">
      {rows?.map((d) => {
        const stopped = d.status === "APPROVED" && !d.documentsReviewed;
        return (
          <section key={d.userId} className="card">
            <div className="page-head">
              <div>
                <h2 className="card-title">{d.name ?? "Nom non renseigné"}</h2>
                <p className="muted">{d.phone ? formatPhone(d.phone) : "Sans numéro"} · {CATEGORY[d.category]} · {d.vehicle}, {d.color} · <strong>{d.plate}</strong></p>
              </div>
              <span className={`badge ${stopped ? "badge-wait" : DRIVER_STATUS[d.status].badge}`}>{stopped ? "À revérifier" : DRIVER_STATUS[d.status].label}</span>
            </div>
            {d.reason && <p className="muted">Motif : {d.reason}</p>}
            {d.plateUsedTwice && <div className="alert alert-warn" role="note">Cette plaque est aussi déclarée par un autre chauffeur.</div>}
            {!d.documentsReady && <div className="alert alert-warn" role="note">Un document manque ou a expiré : cette personne ne reçoit aucune course.</div>}
            {stopped && d.documentsReady && <div className="alert alert-info">Un document a été remplacé. Aucune course avant votre vérification.</div>}
            <div className="actions-row">
              <Link className="btn btn-outline btn-sm" href={`/admin/livreur/?id=${d.userId}`}>Voir l&apos;identité et les documents</Link>
              {canDecide && (d.status !== "APPROVED" || stopped) && (
                <button type="button" className="btn btn-sun btn-sm" disabled={busy || !d.documentsReady}
                  onClick={() => act(`/v1/rides/admin/drivers/${d.userId}/approve`)}>{stopped ? "Documents vérifiés" : "Autoriser à conduire"}</button>
              )}
              {canDecide && d.status === "PENDING" && (
                <WithReason label="Motif du refus (montré au chauffeur)" action="Refuser" busy={busy}
                  onConfirm={(reason) => act(`/v1/rides/admin/drivers/${d.userId}/refuse`, { reason })} />
              )}
              {canDecide && d.status === "APPROVED" && (
                <WithReason label="Motif de la suspension (montré au chauffeur)" action="Suspendre" busy={busy}
                  onConfirm={(reason) => act(`/v1/rides/admin/drivers/${d.userId}/suspend`, { reason })} />
              )}
            </div>
          </section>
        );
      })}
    </State>
  );
}

// ---- Voitures à louer ----

const VEHICLE_STATUS: Record<RentalVehicle["status"], { label: string; badge: string }> = {
  DRAFT: { label: "Incomplet", badge: "badge-off" },
  PENDING: { label: "À vérifier", badge: "badge-wait" },
  APPROVED: { label: "Au catalogue", badge: "badge-ok" },
  REFUSED: { label: "Refusé", badge: "badge-bad" },
};
const PHOTO: Record<PhotoKind, string> = { VEHICLE: "Véhicule", REGISTRATION: "Carte grise", OWNER_ID: "Pièce d'identité" };
const TYPES: Record<string, string> = { citadine: "Citadine", berline: "Berline", suv: "SUV", pickup: "Pick-up", van: "Van ou minibus" };
const DRIVER_OPTION: Record<RentalVehicle["driverOption"], string> = {
  OPTIONAL: "Avec ou sans chauffeur", REQUIRED: "Toujours avec chauffeur", NEVER: "Sans chauffeur",
};

type VehicleDraft = Record<"name" | "description" | "city" | "seats" | "category" | "year" | "transmission" | "plate" | "units"
  | "hourPriceXaf" | "dayPriceXaf" | "monthPriceXaf" | "driverHourXaf" | "driverDayXaf" | "driverMonthXaf" | "availableFrom" | "availableTo", string>
  & { id?: string; owned: boolean; airConditioning: boolean; active: boolean; driverOption: RentalVehicle["driverOption"] };

const EMPTY_VEHICLE: VehicleDraft = {
  owned: false, name: "", description: "", city: "Douala", seats: "5", category: "berline", year: "", transmission: "", plate: "", units: "1",
  hourPriceXaf: "", dayPriceXaf: "", monthPriceXaf: "", driverHourXaf: "", driverDayXaf: "", driverMonthXaf: "",
  availableFrom: "", availableTo: "", airConditioning: true, active: true, driverOption: "OPTIONAL",
};

const text = (v: string | number | null) => (v === null ? "" : String(v));
const num = (v: string) => (v.trim() === "" ? null : Number(v.replace(/\s/g, "")));
const orNull = (v: string) => (v.trim() === "" ? null : v.trim());
const date = (iso: string) => new Date(iso).toLocaleDateString("fr-FR");

function Vehicles() {
  const { roles, token } = useAuth();
  const canDecide = roles.includes("validateur") || roles.includes("admin");
  const canEdit = roles.includes("operateur") || roles.includes("admin");
  const { rows, error, setError, busy, act, load } = useList<RentalVehicle>("/v1/rentals/admin/vehicles");
  const [draft, setDraft] = useState<VehicleDraft | null>(null);

  const edit = (v: RentalVehicle) => setDraft({
    id: v.id, owned: !!v.ownerId, name: v.name, description: text(v.description), city: v.city, seats: text(v.seats), category: text(v.category),
    year: text(v.year), transmission: text(v.transmission), plate: text(v.plate), units: String(v.units), hourPriceXaf: text(v.hourPriceXaf),
    dayPriceXaf: text(v.dayPriceXaf), monthPriceXaf: text(v.monthPriceXaf), driverHourXaf: text(v.driverHourXaf), driverDayXaf: text(v.driverDayXaf),
    driverMonthXaf: text(v.driverMonthXaf), availableFrom: text(v.availableFrom), availableTo: text(v.availableTo),
    airConditioning: v.airConditioning ?? false, active: v.active, driverOption: v.driverOption,
  });

  const save = async () => {
    if (!draft) return;
    const d = draft;
    const body = {
      name: d.name, description: orNull(d.description), city: d.city, seats: num(d.seats), category: orNull(d.category), year: num(d.year),
      transmission: orNull(d.transmission), airConditioning: d.airConditioning, plate: orNull(d.plate), units: num(d.units), driverOption: d.driverOption,
      hourPriceXaf: num(d.hourPriceXaf), dayPriceXaf: num(d.dayPriceXaf), monthPriceXaf: num(d.monthPriceXaf), driverHourXaf: num(d.driverHourXaf),
      driverDayXaf: num(d.driverDayXaf), driverMonthXaf: num(d.driverMonthXaf), availableFrom: orNull(d.availableFrom), availableTo: orNull(d.availableTo),
      active: d.active,
    };
    if (await act(d.id ? `/v1/rentals/admin/vehicles/${d.id}` : "/v1/rentals/admin/vehicles", body, d.id ? "PUT" : "POST")) setDraft(null);
  };

  const sendPhoto = async (id: string, file: File) => {
    setError(null);
    const form = new FormData();
    form.append("photo", file);
    try {
      const res = await fetch(`${API_URL}/v1/rentals/admin/vehicles/${id}/photos/VEHICLE`, {
        method: "POST", headers: { Authorization: `Bearer ${await token()}` }, body: form,
      });
      if (!res.ok) throw new Error((await res.json().catch(() => null))?.detail ?? "Photo refusée (JPEG, PNG ou WebP, 6 Mo au plus).");
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Erreur inattendue.");
    }
  };

  if (draft) return <VehicleForm draft={draft} set={(p) => setDraft((d) => (d ? { ...d, ...p } : d))} busy={busy} error={error} onSave={save} onCancel={() => { setDraft(null); setError(null); }} />;

  return (
    <>
      {canEdit && (
        <div className="actions-row">
          <button type="button" className="btn btn-sun" onClick={() => setDraft({ ...EMPTY_VEHICLE })}>Ajouter une voiture de partenaire</button>
        </div>
      )}
      <State rows={rows} error={error} empty="Aucune voiture pour l'instant. Les propriétaires en proposent dans l'application Izimboa, et vous pouvez ajouter celles d'un partenaire.">
        {rows?.map((v) => (
          <section key={v.id} className="card">
            <div className="page-head">
              <div>
                <h2 className="card-title">{v.name}{v.year ? ` (${v.year})` : ""}</h2>
                <p className="muted">
                  {v.city}{v.seats ? ` · ${v.seats} places` : ""}{v.category ? ` · ${TYPES[v.category]}` : ""} · {DRIVER_OPTION[v.driverOption]}
                  {v.units > 1 ? ` · ${v.units} exemplaires` : ""}{v.plate ? <> · <strong>{v.plate}</strong></> : null}
                </p>
              </div>
              <span className={`badge ${v.status === "APPROVED" && !v.active ? "badge-off" : VEHICLE_STATUS[v.status].badge}`}>
                {v.status === "APPROVED" && !v.active ? "En pause" : VEHICLE_STATUS[v.status].label}</span>
            </div>
            <p>
              {[["heure", v.hourPriceXaf], ["jour", v.dayPriceXaf], ["mois", v.monthPriceXaf]].filter(([, p]) => p !== null)
                .map(([u, p]) => `${fcfa(p as number)} / ${u}`).join(" · ") || "Prix sur devis"}
            </p>
            <p className="muted small">
              {v.ownerId ? <>Propriétaire : {v.ownerName}{v.ownerPhone ? `, ${formatPhone(v.ownerPhone)}` : ""}</> : "Partenaire (saisi par l'équipe)"}
              {v.availableFrom && v.availableTo ? ` · prêtée du ${date(v.availableFrom)} au ${date(v.availableTo)}` : ""}
            </p>
            {v.reason && <p className="muted">Motif : {v.reason}</p>}
            {v.missingPhotos.length > 0 && <p className="muted small">Photos attendues : {v.missingPhotos.map((k) => PHOTO[k]).join(", ")}.</p>}
            {v.photos.length > 0 && (
              <div className="doc-pages">
                {v.photos.map((k) => <ProtectedPhoto key={k} label={PHOTO[k]} path={`/v1/rentals/admin/vehicles/${v.id}/photos/${k}`} />)}
              </div>
            )}
            <div className="actions-row">
              {canDecide && (v.status === "PENDING" || v.status === "REFUSED") && (
                <button type="button" className="btn btn-sun btn-sm" disabled={busy || v.missingPhotos.length > 0}
                  onClick={() => act(`/v1/rentals/admin/vehicles/${v.id}/decision`, { approve: true })}>Mettre au catalogue</button>
              )}
              {canEdit && <button type="button" className="btn btn-outline btn-sm" onClick={() => edit(v)}>Modifier</button>}
              {canEdit && !v.ownerId && (
                <label className="btn btn-outline btn-sm">
                  {v.photos.includes("VEHICLE") ? "Changer la photo" : "Ajouter une photo"}
                  <input type="file" accept="image/jpeg,image/png,image/webp" className="sr-only"
                    onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ""; if (f) sendPhoto(v.id, f); }} />
                </label>
              )}
              {canDecide && (v.status === "PENDING" || v.status === "APPROVED") && (
                <WithReason label="Motif (montré au propriétaire)" action={v.status === "APPROVED" ? "Retirer du catalogue" : "Refuser"} busy={busy}
                  onConfirm={(reason) => act(`/v1/rentals/admin/vehicles/${v.id}/decision`, { approve: false, reason })} />
              )}
            </div>
          </section>
        ))}
      </State>
    </>
  );
}

function VehicleForm({ draft: d, set, busy, error, onSave, onCancel }: {
  draft: VehicleDraft; set: (patch: Partial<VehicleDraft>) => void; busy: boolean; error: string | null; onSave: () => void; onCancel: () => void;
}) {
  const input = (key: keyof VehicleDraft, label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}) => (
    <label className="field">
      <span className="field-label">{label}</span>
      <input value={d[key] as string} onChange={(e) => set({ [key]: e.target.value })} {...props} />
    </label>
  );
  const price = (key: keyof VehicleDraft, label: string) => input(key, label, { type: "number", min: 0, inputMode: "numeric", placeholder: "Sur devis" });
  return (
    <section className="card">
      <h2 className="card-title">{d.id ? `Modifier : ${d.name}` : "Nouvelle voiture"}</h2>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      <div className="fields two">
        {input("name", "Marque et modèle", { placeholder: "Ex. : Toyota Corolla" })}
        {input("city", "Ville")}
        <label className="field">
          <span className="field-label">Type</span>
          <select className="select" value={d.category} onChange={(e) => set({ category: e.target.value })}>
            <option value="">Non précisé</option>
            {Object.entries(TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
        <label className="field">
          <span className="field-label">Boîte de vitesses</span>
          <select className="select" value={d.transmission} onChange={(e) => set({ transmission: e.target.value })}>
            <option value="">Non précisé</option><option value="manual">Manuelle</option><option value="automatic">Automatique</option>
          </select>
        </label>
        {input("seats", "Places", { type: "number", min: 1, max: 80 })}
        {input("year", "Année", { type: "number", min: 1980 })}
        {input("plate", d.owned ? "Plaque" : "Plaque (facultatif)")}
        {!d.owned && input("units", "Nombre d'exemplaires", { type: "number", min: 1 })}
      </div>
      {input("description", "Description (facultatif)", { maxLength: 500 })}
      <label className="field">
        <span className="field-label">Chauffeur</span>
        <select className="select" value={d.driverOption} onChange={(e) => set({ driverOption: e.target.value as VehicleDraft["driverOption"] })}>
          {Object.entries(DRIVER_OPTION).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
      </label>
      <p className="muted">Prix en FCFA. Laissez vide pour « sur devis ».</p>
      <div className="fields two">
        {price("hourPriceXaf", "Voiture, par heure")}{price("driverHourXaf", "Chauffeur en plus, par heure")}
        {price("dayPriceXaf", "Voiture, par jour")}{price("driverDayXaf", "Chauffeur en plus, par jour")}
        {price("monthPriceXaf", "Voiture, par mois")}{price("driverMonthXaf", "Chauffeur en plus, par mois")}
        {input("availableFrom", "Disponible à partir du", { type: "date" })}{input("availableTo", "Jusqu'au", { type: "date" })}
      </div>
      <label className="check"><input type="checkbox" checked={d.airConditioning} onChange={(e) => set({ airConditioning: e.target.checked })} /> Climatisation</label>
      <label className="check"><input type="checkbox" checked={d.active} onChange={(e) => set({ active: e.target.checked })} /> Proposée au catalogue (décocher pour une pause)</label>
      <div className="actions-row">
        <button type="button" className="btn btn-sun" disabled={busy || !d.name.trim() || !d.city.trim()} onClick={onSave}>Enregistrer</button>
        <button type="button" className="btn btn-outline" onClick={onCancel}>Annuler</button>
      </div>
    </section>
  );
}

// ---- Demandes de location ----

const RENTAL_STATUS: Record<StaffRental["rental"]["status"], { label: string; badge: string }> = {
  REQUESTED: { label: "À traiter", badge: "badge-wait" },
  PROPOSED: { label: "Proposée au client", badge: "badge-move" },
  ACCEPTED: { label: "Acceptée", badge: "badge-ok" },
  COMPLETED: { label: "Terminée", badge: "badge-off" },
  DECLINED: { label: "Refusée", badge: "badge-bad" },
  CANCELLED: { label: "Annulée", badge: "badge-off" },
};
const duration = (unit: "HOUR" | "DAY" | "MONTH", n: number) => (unit === "MONTH" ? `${n} mois` : `${n} ${unit === "HOUR" ? "heure" : "jour"}${n > 1 ? "s" : ""}`);

function Rentals() {
  const { rows, error, busy, act } = useList<StaffRental>("/v1/rentals/admin/requests");
  const vehicles = useList<RentalVehicle>("/v1/rentals/admin/vehicles");
  const [open, setOpen] = useState<string | null>(null);
  return (
    <State rows={rows} error={error} empty="Aucune demande de location pour l'instant.">
      {rows?.map((s) => {
        const r = s.rental;
        return (
          <section key={r.id} className="card">
            <div className="page-head">
              <div>
                <h2 className="card-title">{r.vehicleName ?? "Besoin à pourvoir"} <span className="muted small">{r.reference}</span></h2>
                <p className="muted">{duration(r.unit, r.quantity)}, du {formatDateTime(r.startAt)} au {formatDateTime(r.endAt)} · {r.withDriver ? "avec chauffeur" : "sans chauffeur"}</p>
              </div>
              <span className={`badge ${RENTAL_STATUS[r.status].badge}`}>{RENTAL_STATUS[r.status].label}</span>
            </div>
            <p>Client : <strong>{s.clientName ?? "Sans nom"}</strong>, <a href={`tel:${s.clientPhone}`}>{formatPhone(s.clientPhone)}</a> · départ : {r.pickupAddress}</p>
            {s.ownerName && <p className="muted">Propriétaire : {s.ownerName}{s.ownerPhone && <>, <a href={`tel:${s.ownerPhone}`}>{formatPhone(s.ownerPhone)}</a></>}</p>}
            {r.drivenBy && <p>Conduit par : <strong>{r.drivenBy.name}</strong>, permis {r.drivenBy.permit}{r.drivenBy.phone ? `, ${formatPhone(r.drivenBy.phone)}` : ""}</p>}
            {r.note && <p>Précisions : {r.note}</p>}
            <p className="muted">
              {r.priceXaf !== null ? `Prix proposé : ${fcfa(r.priceXaf)}${r.depositXaf ? `, caution ${fcfa(r.depositXaf)}` : ""}` : r.estimateXaf !== null ? `Estimation montrée au client : ${fcfa(r.estimateXaf)}` : "Prix sur devis"}
              {r.conditions ? ` · ${r.conditions}` : ""}
            </p>
            {r.reason && <p className="muted">Motif : {r.reason}</p>}
            {open === r.id ? (
              <ProposalForm rental={s} vehicles={(vehicles.rows ?? []).filter((v) => v.status === "APPROVED")} busy={busy}
                onCancel={() => setOpen(null)}
                onSend={async (body) => { if (await act(`/v1/rentals/admin/requests/${r.id}/propose`, body)) setOpen(null); }} />
            ) : (
              <div className="actions-row">
                {(r.status === "REQUESTED" || r.status === "PROPOSED") && (
                  <button type="button" className="btn btn-sun btn-sm" onClick={() => setOpen(r.id)}>{r.status === "PROPOSED" ? "Modifier la proposition" : "Répondre au client"}</button>
                )}
                {r.status === "ACCEPTED" && (
                  <button type="button" className="btn btn-sun btn-sm" disabled={busy} onClick={() => act(`/v1/rentals/admin/requests/${r.id}/complete`)}>Véhicule rendu</button>
                )}
                {["REQUESTED", "PROPOSED", "ACCEPTED"].includes(r.status) && (
                  <WithReason label="Motif (montré au client)" action={r.status === "ACCEPTED" ? "Annuler la location" : "Refuser"} busy={busy}
                    onConfirm={(reason) => act(`/v1/rentals/admin/requests/${r.id}/decline`, { reason })} />
                )}
              </div>
            )}
          </section>
        );
      })}
    </State>
  );
}

function ProposalForm({ rental: s, vehicles, busy, onSend, onCancel }: {
  rental: StaffRental; vehicles: RentalVehicle[]; busy: boolean; onSend: (body: unknown) => void; onCancel: () => void;
}) {
  const r = s.rental;
  const [vehicleId, setVehicleId] = useState(r.vehicleId ?? "");
  const [price, setPrice] = useState(text(r.priceXaf ?? r.estimateXaf));
  const [deposit, setDeposit] = useState(text(r.depositXaf));
  const [conditions, setConditions] = useState(r.conditions ?? "");
  const [driver, setDriver] = useState({ name: r.drivenBy?.name ?? "", permit: r.drivenBy?.permit ?? "", phone: r.drivenBy?.phone ?? "" });
  return (
    <div className="fields">
      <label className="field">
        <span className="field-label">Véhicule proposé</span>
        <select className="select" value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
          <option value="">Choisir</option>
          {vehicles.map((v) => <option key={v.id} value={v.id}>{v.name}, {v.city}{v.ownerName ? ` (${v.ownerName})` : ""}</option>)}
        </select>
      </label>
      <div className="fields two">
        <label className="field"><span className="field-label">Prix total (FCFA)</span><input type="number" min={1} value={price} onChange={(e) => setPrice(e.target.value)} /></label>
        <label className="field"><span className="field-label">Caution (FCFA, facultatif)</span><input type="number" min={0} value={deposit} onChange={(e) => setDeposit(e.target.value)} /></label>
      </div>
      <label className="field">
        <span className="field-label">Conditions (facultatif)</span>
        <textarea className="textarea" rows={3} maxLength={1000} value={conditions} onChange={(e) => setConditions(e.target.value)} placeholder="Ex. : carburant à la charge du client, kilométrage, assurance." />
      </label>
      {r.withDriver && (
        <>
          <div className="fields two">
            <label className="field"><span className="field-label">Nom du chauffeur</span><input value={driver.name} onChange={(e) => setDriver({ ...driver, name: e.target.value })} /></label>
            <label className="field"><span className="field-label">Numéro de permis</span><input value={driver.permit} onChange={(e) => setDriver({ ...driver, permit: e.target.value })} /></label>
            <label className="field"><span className="field-label">Téléphone du chauffeur</span><input type="tel" value={driver.phone} onChange={(e) => setDriver({ ...driver, phone: e.target.value })} /></label>
          </div>
          <p className="muted small">Le client voit le nom du chauffeur dans la proposition, et son téléphone une fois la location acceptée.</p>
        </>
      )}
      <div className="actions-row">
        <button type="button" className="btn btn-sun" disabled={busy || !vehicleId || !price}
          onClick={() => onSend({ vehicleId, priceXaf: num(price), depositXaf: num(deposit), conditions: orNull(conditions), driverName: orNull(driver.name), driverPermit: orNull(driver.permit), driverPhone: orNull(driver.phone) })}>
          Envoyer la proposition</button>
        <button type="button" className="btn btn-outline" onClick={onCancel}>Annuler</button>
      </div>
    </div>
  );
}

// ---- Trajets ----

const RIDE_STATUS: Record<StaffRide["status"], { label: string; badge: string }> = {
  REQUESTED: { label: "Cherche un chauffeur", badge: "badge-wait" },
  ACCEPTED: { label: "Chauffeur en approche", badge: "badge-move" },
  ARRIVED: { label: "Chauffeur arrivé", badge: "badge-move" },
  ONGOING: { label: "En route", badge: "badge-move" },
  COMPLETED: { label: "Terminé", badge: "badge-ok" },
  CANCELLED: { label: "Annulé", badge: "badge-off" },
  NO_DRIVER: { label: "Aucun chauffeur", badge: "badge-bad" },
};
const BY: Record<string, string> = { CLIENT: "le client", DRIVER: "le chauffeur", STAFF: "l'équipe" };

function Rides() {
  const { rows, error, busy, act } = useList<StaffRide>("/v1/rides/admin/rides");
  return (
    <State rows={rows} error={error} empty="Aucun trajet pour l'instant.">
      {rows?.map((r) => (
        <section key={r.id} className="card">
          <div className="page-head">
            <div>
              <h2 className="card-title">{r.pickupAddress} → {r.dropoffAddress} <span className="muted small">{r.reference}</span></h2>
              <p className="muted">{formatDateTime(r.createdAt)} · {CATEGORY[r.category]} · {km(r.distanceMeters / 1000)} · {fcfa(r.priceXaf)}, dont {fcfa(r.driverEarningXaf)} au chauffeur</p>
            </div>
            <span className={`badge ${RIDE_STATUS[r.status].badge}`}>{RIDE_STATUS[r.status].label}</span>
          </div>
          <p>Client : {r.clientName ?? "Sans nom"}, {formatPhone(r.clientPhone)}{r.driverName && <> · Chauffeur : {r.driverName}{r.driverPhone ? `, ${formatPhone(r.driverPhone)}` : ""} ({r.plate})</>}</p>
          {r.cancelledBy && <p className="muted">Annulé par {BY[r.cancelledBy]}{r.cancelReason ? ` : ${r.cancelReason}` : ""}</p>}
          {r.stars && <p className="muted">★ {r.stars}/5{r.ratingComment ? ` : ${r.ratingComment}` : ""}</p>}
          {["REQUESTED", "ACCEPTED", "ARRIVED", "ONGOING"].includes(r.status) && (
            <WithReason label="Motif (montré au client)" action="Annuler ce trajet" busy={busy}
              onConfirm={(reason) => act(`/v1/rides/admin/rides/${r.id}/cancel`, { reason })} />
          )}
        </section>
      ))}
    </State>
  );
}

// ---- Prix et ouverture ----

function Setup() {
  const { token, roles } = useAuth();
  const isAdmin = roles.includes("admin");
  const [s, setS] = useState<RideSetup | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        setS(await api<RideSetup>("/v1/rides/admin/settings", { token: await token() }));
      } catch (e) {
        setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
      }
    })();
  }, [token]);

  const save = async () => {
    setBusy(true); setError(null); setSaved(false);
    try {
      setS(await api<RideSetup>("/v1/rides/admin/settings", { method: "PUT", body: s, token: await token() }));
      setSaved(true);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Erreur inattendue.");
    } finally { setBusy(false); }
  };

  if (!s) return error ? <div className="alert alert-error" role="alert">{error}</div> : <div className="skeleton tall" />;
  const patch = (p: Partial<RideSetup>) => { setSaved(false); setS({ ...s, ...p }); };
  const tariff = (c: RideCategory, p: Partial<RideTariff>) => patch({ tariffs: s.tariffs.map((t) => (t.category === c ? { ...t, ...p } : t)) });
  const ready = s.driverSharePercent !== null && s.tariffs.some((t) => t.active && t.baseXaf !== null && t.perKmXaf !== null && t.minimumXaf !== null);
  const price = (t: RideTariff, key: "baseXaf" | "perKmXaf" | "minimumXaf", label: string) => (
    <label className="field">
      <span className="field-label">{label}</span>
      <input type="number" min={0} disabled={!isAdmin} value={text(t[key])} onChange={(e) => tariff(t.category, { [key]: num(e.target.value) })} />
    </label>
  );

  return (
    <section className="card">
      <h2 className="card-title">Prix des trajets immédiats</h2>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {saved && <div className="alert alert-ok" role="status">Enregistré. Les applications l&apos;appliquent tout de suite.</div>}
      {s.ridesOpen && !ready && <div className="alert alert-info">Les trajets s&apos;ouvriront aux clients dès que la part du chauffeur et le prix d&apos;une catégorie seront enregistrés.</div>}
      {!isAdmin && <p className="muted">Seul un administrateur peut changer ces réglages.</p>}
      {s.tariffs.map((t) => (
        <div key={t.category} className="fields">
          <label className="check"><input type="checkbox" disabled={!isAdmin} checked={t.active} onChange={(e) => tariff(t.category, { active: e.target.checked })} /> <strong>{CATEGORY[t.category]}</strong></label>
          <div className="fields two">
            {price(t, "baseXaf", "Prise en charge (FCFA)")}{price(t, "perKmXaf", "Prix par km (FCFA)")}{price(t, "minimumXaf", "Prix minimum (FCFA)")}
          </div>
          {t.baseXaf !== null && t.perKmXaf !== null && t.minimumXaf !== null && (
            <p className="muted small">Exemple : un trajet de 5 km coûte {fcfa(Math.ceil(Math.max(t.minimumXaf, t.baseXaf + 5 * t.perKmXaf) / 50) * 50)}.</p>
          )}
        </div>
      ))}
      <label className="field">
        <span className="field-label">Part du chauffeur (%)</span>
        <input type="number" min={1} max={100} disabled={!isAdmin} value={text(s.driverSharePercent)} onChange={(e) => patch({ driverSharePercent: num(e.target.value) })} />
      </label>
      <h2 className="card-title">Ouverture des services</h2>
      <p className="muted">Un service fermé disparaît de l&apos;application Izimboa, sans nouvelle version à publier.</p>
      <label className="check"><input type="checkbox" disabled={!isAdmin} checked={s.ridesOpen} onChange={(e) => patch({ ridesOpen: e.target.checked })} /> Trajets immédiats ouverts aux clients</label>
      <label className="check"><input type="checkbox" disabled={!isAdmin} checked={s.rentalsOpen} onChange={(e) => patch({ rentalsOpen: e.target.checked })} /> Location ouverte aux clients et aux propriétaires</label>
      <label className="check"><input type="checkbox" disabled={!isAdmin} checked={s.driversOpen} onChange={(e) => patch({ driversOpen: e.target.checked })} /> Les livreurs peuvent demander à devenir chauffeurs</label>
      <label className="check"><input type="checkbox" disabled={!isAdmin} checked={s.eat === "SOON"} onChange={(e) => patch({ eat: e.target.checked ? "SOON" : "HIDDEN" })} /> Annoncer « Manger » avec la mention « Bientôt » (pas encore développé)</label>
      {isAdmin && <div className="actions-row"><button type="button" className="btn btn-sun" disabled={busy} onClick={save}>Enregistrer</button></div>}
    </section>
  );
}
