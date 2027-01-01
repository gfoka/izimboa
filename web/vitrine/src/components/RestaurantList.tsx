"use client";

import { useEffect, useState } from "react";
import type { Lang } from "@/config/site";
import type { RestaurantBlock } from "@/content/types";
import { fetchMenu, fetchRestaurants, foodPhotoUrl, type Dish, type Restaurant, type RestaurantMenu } from "@/lib/restaurants";
import { track } from "@/lib/track";

const plain = (s: string) => s.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase();

/**
 * Présentation des restaurants et de leurs cartes ; la commande se fait dans l'application.
 * `samples` : exemples de l'aperçu interne (aucun appel à l'API).
 */
export function RestaurantList({ t, lang, samples }: { t: RestaurantBlock; lang: Lang; samples?: RestaurantMenu[] }) {
  const [rows, setRows] = useState<Restaurant[]>(samples?.map((m) => m.restaurant) ?? []);
  const [status, setStatus] = useState<"loading" | "ready">(samples ? "ready" : "loading");
  const [search, setSearch] = useState("");

  useEffect(() => {
    if (samples) return;
    const abort = new AbortController();
    fetchRestaurants(abort.signal)
      .then(setRows, () => {})
      .finally(() => !abort.signal.aborted && setStatus("ready"));
    return () => abort.abort();
  }, [samples]);

  const shown = rows.filter((r) => plain([r.name, r.cuisine, r.address].join(" ")).includes(plain(search.trim())));
  return (
    <section id="restaurants" className="section section-tint" aria-labelledby="restaurants-titre">
      <div className="container">
        <h2 id="restaurants-titre" className="section-title">{t.title}</h2>
        <p className="section-lead">{t.lead}</p>
        {samples && <p className="sample-notice">{t.sampleNotice}</p>}
        {rows.length > 0 && (
          <div className="field eat-search">
            <label htmlFor="eat-search">{t.search}</label>
            <input id="eat-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
          </div>
        )}
        <div aria-live="polite">
          {status === "loading" ? <p className="car-state">{t.loading}</p>
            : rows.length === 0 ? <p className="car-state">{t.unavailable}</p>
            : shown.length === 0 ? <p className="car-state">{t.empty}</p>
            : null}
        </div>
        {shown.length > 0 && (
          <ul className="car-grid eat-grid">
            {shown.map((r) => <RestaurantCard key={r.id} r={r} t={t} lang={lang} sample={samples?.find((m) => m.restaurant.id === r.id)} />)}
          </ul>
        )}
      </div>
    </section>
  );
}

function RestaurantCard({ r, t, lang, sample }: { r: Restaurant; t: RestaurantBlock; lang: Lang; sample?: RestaurantMenu }) {
  const [dishes, setDishes] = useState<Dish[]>();
  const [shown, setShown] = useState(false);
  const [failed, setFailed] = useState(false);
  const locale = lang === "fr" ? "fr-FR" : "en-GB";
  const money = new Intl.NumberFormat(locale);
  const menuId = `carte-${r.id}`;

  async function toggle() {
    setShown(!shown);
    if (shown || dishes) return;
    track("cta_click", { cta: "eat_menu", page: location.pathname });
    setFailed(false);
    try {
      setDishes((sample ?? (await fetchMenu(r.id))).dishes);
    } catch {
      setFailed(true);
      setShown(false);
    }
  }

  const rating = r.rating === null ? null : `★ ${r.rating.toLocaleString(locale, { maximumFractionDigits: 1 })} (${r.ratingCount})`;
  const sections = [...new Set(dishes?.map((d) => d.section))];
  return (
    <li className="car-card">
      <div className="car-photo">
        {r.photo ? <img src={foodPhotoUrl(r.photo)} alt="" loading="lazy" width={640} height={400} /> : <small>{t.noPhoto}</small>}
      </div>
      <div className="car-body">
        <h3>{r.name}</h3>
        <p className={r.open ? "eat-open" : "car-facts"}>{r.open ? t.open : t.closed}</p>
        <p className="car-facts">{[r.cuisine, rating, r.address].filter(Boolean).join(" · ")}</p>
        {r.description && <p className="car-facts">{r.description}</p>}
        <p className="car-facts">{t.ready.replace("{n}", String(r.prepMinutes))}</p>
        {shown && !dishes && <p className="car-facts" role="status">{t.loading}</p>}
        {shown && dishes && (
          <div id={menuId}>
            {sections.map((s) => (
              <div key={s} className="eat-section">
                <h4>{s}</h4>
                <ul>
                  {dishes.filter((d) => d.section === s).map((d) => (
                    <li key={d.id}>
                      <span>{d.name}{d.description && <small>{d.description}</small>}</span>
                      <strong>{d.available ? `${money.format(d.priceXaf)} FCFA` : t.soldOut}</strong>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        )}
        {failed && <p className="form-error" role="alert">{t.menuError}</p>}
        <button type="button" className="btn btn-outline" aria-expanded={shown} aria-controls={shown && dishes ? menuId : undefined} onClick={toggle}>
          {shown ? t.hideMenu : t.showMenu}
        </button>
      </div>
    </li>
  );
}
