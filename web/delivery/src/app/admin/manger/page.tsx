"use client";

import Link from "next/link";
import { useState } from "react";
import { AdminShell } from "@/components/Admin";
import { State, useList, WithReason } from "@/components/Lists";
import type { FoodAmounts, Restaurant, StaffFoodOrder } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { API_URL } from "@/lib/config";
import { courierText, FOOD_STATUS, foodEnding, thisMonth } from "@/lib/food";
import { fcfa, formatDateTime, formatPhone } from "@/lib/format";

/** Manger (décision 89) : restaurants à vérifier, commandes, montants dus. */
export default function FoodAdminPage() {
  return <AdminShell><Food /></AdminShell>;
}

type Section = "restaurants" | "orders" | "amounts";

function Food() {
  const { roles } = useAuth();
  const admin = roles.includes("admin");
  const [section, setSection] = useState<Section>("restaurants");
  const sections: { id: Section; label: string; show: boolean }[] = [
    { id: "restaurants", label: "Restaurants", show: true },
    { id: "orders", label: "Commandes", show: admin || roles.includes("operateur") },
    { id: "amounts", label: "Montants dus", show: admin },
  ];
  return (
    <>
      <div className="page-head">
        <div>
          <h1>Manger</h1>
          <p className="muted">Les restaurants s&apos;inscrivent sur <Link href="/restaurant/">delivery.izimboa.com/restaurant</Link>. Manger s&apos;ouvre aux clients dans <Link href="/admin/course/">Course, « Prix et services »</Link>.</p>
        </div>
      </div>
      <div className="actions-row" role="group" aria-label="Parties de Manger">
        {sections.filter((s) => s.show).map((s) => (
          <button key={s.id} type="button" aria-pressed={section === s.id}
            className={`btn btn-sm ${section === s.id ? "btn-navy" : "btn-outline"}`} onClick={() => setSection(s.id)}>{s.label}</button>
        ))}
      </div>
      {section === "restaurants" && <Restaurants />}
      {section === "orders" && <Orders />}
      {section === "amounts" && <Amounts />}
    </>
  );
}

const STATUS: Record<Restaurant["status"], { label: string; badge: string }> = {
  DRAFT: { label: "En cours de saisie", badge: "badge-off" },
  PENDING: { label: "À vérifier", badge: "badge-wait" },
  APPROVED: { label: "Accepté", badge: "badge-ok" },
  REFUSED: { label: "Refusé", badge: "badge-bad" },
};

function Restaurants() {
  const { rows, error, busy, act } = useList<Restaurant>("/v1/food/admin/restaurants");
  const order = ["PENDING", "APPROVED", "REFUSED", "DRAFT"];
  return (
    <State rows={rows} error={error} empty="Aucun restaurant ne s'est encore inscrit.">
      {[...(rows ?? [])].sort((a, b) => order.indexOf(a.status) - order.indexOf(b.status)).map((r) => (
        <RestaurantCard key={r.id} r={r} busy={busy} decide={(body) => act(`/v1/food/admin/restaurants/${r.id}/decision`, body)} />
      ))}
    </State>
  );
}

function RestaurantCard({ r, busy, decide }: { r: Restaurant; busy: boolean; decide: (body: unknown) => Promise<boolean> }) {
  const { roles } = useAuth();
  const admin = roles.includes("admin");
  const [percent, setPercent] = useState(r.commissionPercent === null ? "" : String(r.commissionPercent));
  const changed = percent.trim() !== "" && Number(percent) !== r.commissionPercent;
  return (
    <section className="card">
      <div className="page-head">
        <div>
          <h2 className="card-title">{r.name}</h2>
          <p className="muted">{[r.cuisine, r.address, r.landmark].filter(Boolean).join(" · ")} · <a href={`tel:${r.phone}`}>{formatPhone(r.phone)}</a></p>
        </div>
        <span className={`badge ${STATUS[r.status].badge}`}>{r.open ? "Ouvert en ce moment" : STATUS[r.status].label}</span>
      </div>
      {r.description && <p>{r.description}</p>}
      {r.reason && <p className="muted">Motif : {r.reason}</p>}
      <p className="muted small">
        <a href={`https://www.openstreetmap.org/?mlat=${r.lat}&mlon=${r.lng}#map=18/${r.lat}/${r.lng}`} target="_blank" rel="noreferrer">Voir sur la carte</a>
        {r.rating !== null && ` · ★ ${r.rating.toLocaleString("fr-FR", { maximumFractionDigits: 1 })} (${r.ratingCount})`}
      </p>
      <details>
        <summary>Carte : {r.dishes.length} plat{r.dishes.length > 1 ? "s" : ""}</summary>
        <ul className="order-lines">
          {r.dishes.map((d) => (
            <li key={d.id}>
              {d.name}, {fcfa(d.priceXaf)}{!d.available && " (épuisé)"}{d.photo && <> · <a href={API_URL + d.photo} target="_blank" rel="noreferrer">photo</a></>}
            </li>
          ))}
        </ul>
      </details>
      {admin && r.status !== "DRAFT" && (
        <div className="actions-row food-decision">
          <label className="field">
            <span className="field-label">Commission d&apos;Izimboa sur les plats (%)</span>
            <input type="number" min={0} max={100} value={percent} onChange={(e) => setPercent(e.target.value)} />
          </label>
          <button type="button" className="btn btn-sun btn-sm" disabled={busy || percent.trim() === "" || (r.status === "APPROVED" && !changed)}
            onClick={() => decide({ approve: true, commissionPercent: Number(percent) })}>{r.status === "APPROVED" ? "Changer la commission" : "Accepter"}</button>
          {r.status !== "REFUSED" && (
            <WithReason label="Motif (montré au restaurant)" action={r.status === "APPROVED" ? "Retirer" : "Refuser"} busy={busy}
              onConfirm={(reason) => decide({ approve: false, reason })} />
          )}
        </div>
      )}
    </section>
  );
}

function Orders() {
  const { rows, error, busy, act, load } = useList<StaffFoodOrder>("/v1/food/admin/orders");
  return (
    <>
      <div className="actions-row"><button type="button" className="btn btn-outline btn-sm" onClick={load}>Actualiser</button></div>
      <State rows={rows} error={error} empty="Aucune commande pour l'instant.">
        {rows?.map(({ order: o, ...s }) => (
          <section key={o.id} className="card">
            <div className="page-head">
              <div>
                <h2 className="card-title">{s.restaurantName} <span className="muted small">{o.reference}</span></h2>
                <p className="muted">{formatDateTime(o.createdAt)} · {o.lines.map((l) => `${l.quantity} × ${l.name}`).join(", ")} · {fcfa(s.totalXaf)}, dont {fcfa(s.deliveryFeeXaf)} de livraison</p>
              </div>
              <span className={`badge ${FOOD_STATUS[o.status].badge}`}>{FOOD_STATUS[o.status].label}</span>
            </div>
            {s.courierLate && <div className="alert alert-warn">Aucun livreur depuis plus de 10 minutes. Attribuez-en un depuis la livraison.</div>}
            <p>Client : <strong>{o.clientName}</strong>{o.clientPhone && <>, <a href={`tel:${o.clientPhone}`}>{formatPhone(o.clientPhone)}</a></>} · {s.dropoffAddress}</p>
            <p className="muted">Restaurant : <a href={`tel:${s.restaurantPhone}`}>{formatPhone(s.restaurantPhone)}</a>{courierText(o) ? ` · ${courierText(o)}` : ""}</p>
            {foodEnding(o) && <p className="muted">{foodEnding(o)}</p>}
            {o.stars !== null && <p>★ {o.stars} sur 5{o.ratingComment ? ` : ${o.ratingComment}` : ""}</p>}
            <div className="actions-row">
              {s.deliveryId && <Link className="btn btn-outline btn-sm" href={`/livraison/?id=${s.deliveryId}`}>Voir la livraison {s.deliveryReference}</Link>}
              {["SENT", "ACCEPTED", "READY"].includes(o.status) && (
                <WithReason label="Motif (montré au client)" action="Annuler la commande" busy={busy} onConfirm={(reason) => act(`/v1/food/admin/orders/${o.id}/cancel`, { reason })} />
              )}
            </div>
          </section>
        ))}
      </State>
    </>
  );
}

function Amounts() {
  const [month, setMonth] = useState(thisMonth);
  return (
    <>
      <label className="field"><span className="field-label">Repas livrés en</span><input type="month" value={month} max={thisMonth()} onChange={(e) => e.target.value && setMonth(e.target.value)} /></label>
      <AmountTable key={month} month={month} />
    </>
  );
}

function AmountTable({ month }: { month: string }) {
  const { rows, error } = useList<FoodAmounts>(`/v1/food/admin/amounts?month=${month}`);
  return (
    <State rows={rows} error={error} empty="Aucun repas livré ce mois-là.">
      <p className="muted">Le livreur encaisse le repas et la livraison. La colonne « À reverser » est ce qui revient au restaurant, commission déduite.</p>
      <div className="table-wrap card">
        <table>
          <thead><tr><th>Restaurant</th><th>Commandes</th><th>Repas</th><th>Commission</th><th>À reverser</th></tr></thead>
          <tbody>{rows?.map((a) => (
            <tr key={a.restaurantId}><td>{a.name}</td><td>{a.orders}</td><td>{fcfa(a.mealsXaf)}</td><td>{fcfa(a.commissionXaf)}</td><td><strong>{fcfa(a.payoutXaf)}</strong></td></tr>
          ))}</tbody>
        </table>
      </div>
    </State>
  );
}
