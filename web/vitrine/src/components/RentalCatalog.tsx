"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { API_URL, CONTACT_EMAIL, type Lang } from "@/config/site";
import type { RentalBlock } from "@/content/types";
import { allowsDriver, allowsNoDriver, carPhotoUrl, fetchRentalCars, type RentalCar, type RentalPeriod, type RentalUnit } from "@/lib/rentals";
import { track } from "@/lib/track";

type DriverChoice = "any" | "with" | "without";
type Mode = "with" | "without";
const UNITS: RentalUnit[] = ["HOUR", "DAY", "MONTH"];

/** Limites de l'API : début dans l'année, 12 mois au plus. */
const maxQuantity = (unit: RentalUnit) => (unit === "MONTH" ? 12 : 31);
const dayIn = (days: number) => new Intl.DateTimeFormat("en-CA", { timeZone: "Africa/Douala" }).format(Date.now() + days * 86_400_000);
type DateRange = { min: string; max: string };
const carName = (c: RentalCar) => [c.name, c.year].filter(Boolean).join(" ");

/**
 * Catalogue des voitures à louer : le visiteur filtre, choisit une voiture et envoie sa demande.
 * Si l'API ne répond pas, la page reste utile : le formulaire permet de décrire son besoin.
 * `samples` : voitures d'exemple de l'aperçu interne (aucun appel à l'API).
 */
export function RentalCatalog({ t, lang, privacyHref, samples }: { t: RentalBlock; lang: Lang; privacyHref: string; samples?: RentalCar[] }) {
  const [cars, setCars] = useState<RentalCar[]>(samples ?? []);
  const [status, setStatus] = useState<"loading" | "ready" | "failed">(samples ? "ready" : "loading");
  const [period, setPeriod] = useState<RentalPeriod>({ start: "", quantity: 1, unit: "DAY" });
  const [driver, setDriver] = useState<DriverChoice>("any");
  const [mode, setMode] = useState<Mode>("with");
  const [category, setCategory] = useState("");
  const [seats, setSeats] = useState(0);
  const [range, setRange] = useState<DateRange>();
  const [selected, setSelected] = useState<RentalCar | null>(null);
  const [released, setReleased] = useState(false);
  const formRef = useRef<HTMLDivElement>(null);
  const selectedRef = useRef<RentalCar | null>(null);
  selectedRef.current = selected;

  // La date du jour est lue dans le navigateur : la page est générée longtemps avant la visite.
  useEffect(() => setRange({ min: dayIn(0), max: dayIn(365) }), []);

  useEffect(() => {
    if (samples) return;
    const abort = new AbortController();
    setStatus("loading");
    // Date en cours de frappe, passée ou trop lointaine : on garde tout le catalogue au lieu d'une erreur.
    const valid = period.start >= dayIn(0) && period.start <= dayIn(365);
    fetchRentalCars(valid ? period : { ...period, start: "" }, abort.signal)
      .then((found) => {
        if (abort.signal.aborted) return;
        setCars(found);
        setStatus("ready");
        // Une voiture choisie qui n'est plus libre sur la période ne doit pas partir dans la demande.
        const chosen = selectedRef.current;
        if (chosen && !found.some((c) => c.id === chosen.id)) {
          setSelected(null);
          setReleased(true);
        }
      })
      .catch(() => {
        if (abort.signal.aborted) return;
        setCars([]);
        setStatus("failed");
      });
    return () => abort.abort();
  }, [samples, period]);

  const shown = cars.filter(
    (c) =>
      (driver === "any" || (driver === "with" ? allowsDriver(c) : allowsNoDriver(c))) &&
      (!category || c.category === category) &&
      (!seats || (c.seats ?? 0) >= seats),
  );

  function choose(car: RentalCar) {
    setSelected(car);
    setReleased(false);
    track("cta_click", { cta: "course_choose_car", page: location.pathname });
    formRef.current?.scrollIntoView({ block: "start" });
    formRef.current?.focus({ preventScroll: true });
  }

  return (
    <section id="voitures" className="section section-tint" aria-labelledby="voitures-titre">
      <div className="container">
        <h2 id="voitures-titre" className="section-title">{t.title}</h2>
        <p className="section-lead">{t.lead}</p>
        {samples && <p className="sample-notice">{t.sampleNotice}</p>}

        <div className="car-filters" role="group" aria-label={t.filtersLabel}>
          <PeriodFields id="rc" t={t} period={period} onChange={setPeriod} range={range} />
          <div className="field">
            <label htmlFor="rc-driver">{t.driver.label}</label>
            <select id="rc-driver" value={driver} onChange={(e) => {
              const choice = e.target.value as DriverChoice;
              setDriver(choice);
              if (choice !== "any") setMode(choice);
            }}>
              <option value="any">{t.driver.any}</option>
              <option value="with">{t.driver.with}</option>
              <option value="without">{t.driver.without}</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="rc-category">{t.category.label}</label>
            <select id="rc-category" value={category} onChange={(e) => setCategory(e.target.value)}>
              <option value="">{t.category.any}</option>
              {Object.entries(t.category.names).map(([k, name]) => (
                <option key={k} value={k}>{name}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="rc-seats">{t.seats.label}</label>
            <select id="rc-seats" value={seats} onChange={(e) => setSeats(Number(e.target.value))}>
              <option value={0}>{t.seats.any}</option>
              {[5, 7, 9].map((n) => (
                <option key={n} value={n}>{t.seats.atLeast.replace("{n}", String(n))}</option>
              ))}
            </select>
          </div>
        </div>

        <div aria-live="polite">
          {status === "failed" || (status === "ready" && cars.length === 0 && !period.start) ? <p className="car-state">{t.unavailable}</p>
            : status === "loading" && cars.length === 0 ? <p className="car-state">{t.loading}</p>
            : shown.length === 0 ? <p className="car-state">{t.empty}</p>
            : null}
        </div>
        {shown.length > 0 && (
          <ul className="car-grid">
            {shown.map((c) => (
              <CarCard key={c.id} car={c} t={t} lang={lang} chosen={selected?.id === c.id} onChoose={() => choose(c)} />
            ))}
          </ul>
        )}

        <div className="biz-card car-request" id="demande" ref={formRef} tabIndex={-1} aria-labelledby="demande-titre">
          <h3 id="demande-titre">{t.form.title}</h3>
          <p className="muted">{t.form.lead}</p>
          {released && <p className="form-error" role="status">{t.noLongerFree}</p>}
          <RequestForm
            t={t}
            lang={lang}
            privacyHref={privacyHref}
            car={selected}
            onClear={() => setSelected(null)}
            mode={mode}
            onMode={setMode}
            period={period}
            onPeriod={setPeriod}
            range={range}
            preview={samples !== undefined}
          />
        </div>
      </div>
    </section>
  );
}

/** Début et durée : les mêmes champs filtrent le catalogue et remplissent la demande. */
function PeriodFields({ id, t, period, onChange, range, required = false }: {
  id: string;
  t: RentalBlock;
  period: RentalPeriod;
  onChange: (p: RentalPeriod) => void;
  range?: DateRange;
  required?: boolean;
}) {
  const f = t.form;
  return (
    <>
      <div className="field">
        <label htmlFor={`${id}-start`}>{f.start}</label>
        <input id={`${id}-start`} type="date" required={required} min={range?.min} max={range?.max} value={period.start} onChange={(e) => onChange({ ...period, start: e.target.value })} />
      </div>
      <div className="field">
        <label htmlFor={`${id}-quantity`}>{f.duration}</label>
        <span className="duration">
          <select id={`${id}-quantity`} value={period.quantity} onChange={(e) => onChange({ ...period, quantity: Number(e.target.value) })}>
            {Array.from({ length: maxQuantity(period.unit) }, (_, i) => i + 1).map((n) => <option key={n}>{n}</option>)}
          </select>
          <select aria-label={f.unit} value={period.unit} onChange={(e) => {
            const unit = e.target.value as RentalUnit;
            onChange({ ...period, unit, quantity: Math.min(period.quantity, maxQuantity(unit)) });
          }}>
            {UNITS.map((u) => <option key={u} value={u}>{f.units[u]}</option>)}
          </select>
        </span>
      </div>
    </>
  );
}

function CarCard({ car, t, lang, chosen, onChoose }: { car: RentalCar; t: RentalBlock; lang: Lang; chosen: boolean; onChoose: () => void }) {
  const money = new Intl.NumberFormat(lang === "fr" ? "fr-FR" : "en-GB");
  const prices = ([
    ["HOUR", car.hourPriceXaf, car.driverHourXaf],
    ["DAY", car.dayPriceXaf, car.driverDayXaf],
    ["MONTH", car.monthPriceXaf, car.driverMonthXaf],
  ] as const).filter(([, v]) => v !== null);
  const facts = [
    car.category && t.category.names[car.category],
    car.seats && `${car.seats} ${t.seatsUnit}`,
    car.transmission && t.transmission[car.transmission],
    car.airConditioning && t.airConditioning,
    car.city,
  ].filter(Boolean);
  const driverText = { OPTIONAL: t.driver.any, REQUIRED: t.driver.with, NEVER: t.driver.without }[car.driverOption];
  return (
    <li className={chosen ? "car-card is-chosen" : "car-card"}>
      <div className="car-photo">
        {car.hasPhoto ? (
          <img src={carPhotoUrl(car)} alt={carName(car)} loading="lazy" width={640} height={400} />
        ) : (
          <>
            <svg viewBox="0 0 64 32" width="112" height="56" aria-hidden="true" focusable="false">
              <path d="M4 24v-7q0-3 3-3.6l9-1.7L23 5q1-1 3-1h14q2 0 3.2 1.5L49 12l8 1.8q3 .8 3 3.7V24z" fill="currentColor" />
              <circle cx="17" cy="24" r="5.5" fill="currentColor" stroke="#fff" strokeWidth="2.5" />
              <circle cx="47" cy="24" r="5.5" fill="currentColor" stroke="#fff" strokeWidth="2.5" />
            </svg>
            <small>{t.noPhoto}</small>
          </>
        )}
      </div>
      <div className="car-body">
        <h3>{carName(car)}</h3>
        <p className="car-facts">{facts.join(" · ")}</p>
        {car.description && <p className="car-facts">{car.description}</p>}
        <p className="car-driver">{driverText}</p>
        {prices.length > 0 ? (
          <ul className="car-prices">
            {prices.map(([unit, value, withDriver]) => (
              <li key={unit}>
                <strong>{money.format(value!)} FCFA</strong> {t.units[unit]}
                {allowsDriver(car) && (
                  <small>{withDriver === null ? t.driverOnRequest : t.driverExtra.replace("{price}", money.format(withDriver))}</small>
                )}
              </li>
            ))}
          </ul>
        ) : (
          <p className="car-prices">{t.priceOnRequest}</p>
        )}
        <button type="button" className={chosen ? "btn btn-outline" : "btn btn-accent"} aria-pressed={chosen} onClick={onChoose}>
          {chosen ? t.chosen : t.choose}
        </button>
      </div>
    </li>
  );
}

function RequestForm({ t, lang, privacyHref, car, onClear, mode: wanted, onMode, period, onPeriod, range, preview }: {
  t: RentalBlock;
  lang: Lang;
  privacyHref: string;
  car: RentalCar | null;
  onClear: () => void;
  mode: Mode;
  onMode: (m: Mode) => void;
  period: RentalPeriod;
  onPeriod: (p: RentalPeriod) => void;
  range?: DateRange;
  preview: boolean;
}) {
  const f = t.form;
  const withOk = !car || allowsDriver(car);
  const withoutOk = !car || allowsNoDriver(car);
  // La voiture choisie peut imposer (ou exclure) le chauffeur.
  const mode: Mode = !withOk ? "without" : !withoutOk ? "with" : wanted;
  const [state, setState] = useState<"idle" | "sending" | "done" | "error">("idle");

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (preview) return setState("done"); // aperçu interne : rien n'est envoyé
    const d = Object.fromEntries(new FormData(e.currentTarget).entries()) as Record<string, string>;
    // Résumé lu par l'équipe, toujours en français.
    const units: Record<RentalUnit, string> = { HOUR: "heure(s)", DAY: "jour(s)", MONTH: "mois" };
    const summary = [
      `Voiture : ${car ? `${carName(car)} (réf. ${car.id})` : "à trouver selon le besoin"}`,
      `Chauffeur : ${mode === "with" ? "avec" : "sans"}`,
      `Début : ${period.start}`,
      `Durée : ${period.quantity} ${units[period.unit]}`,
      d.need && `Besoin : ${d.need}`,
    ].filter(Boolean).join("\n");
    setState("sending");
    try {
      const res = await fetch(`${API_URL}/v1/contact-requests`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "Accept-Language": lang },
        body: JSON.stringify({
          product: "course", kind: "rental", lang, contactName: d.contactName, phone: d.phone, email: d.email || null,
          city: d.city, activity: "Location de voiture", message: summary, website: d.website,
        }),
      });
      setState(res.ok ? "done" : "error");
      track(res.ok ? "lead_submit" : "lead_error", { form: "course_rental" });
    } catch {
      setState("error");
      track("lead_error", { form: "course_rental" });
    }
  }

  if (state === "done") {
    return (
      <div className="form-success" role="status">
        <p>{f.success}</p>
      </div>
    );
  }

  return (
    <form className="biz-form" onSubmit={submit}>
      <div className="field">
        <label htmlFor="rf-car">{f.car}</label>
        <select id="rf-car" value={car ? "car" : ""} onChange={(e) => e.target.value === "" && onClear()}>
          {car && <option value="car">{carName(car)}</option>}
          <option value="">{f.anyCar}</option>
        </select>
      </div>
      <div className="field">
        <label htmlFor="rf-driver">{f.driver}</label>
        <select id="rf-driver" value={mode} onChange={(e) => onMode(e.target.value as Mode)}>
          {withOk && <option value="with">{t.driver.with}</option>}
          {withoutOk && <option value="without">{t.driver.without}</option>}
        </select>
        {mode === "without" && <small>{f.withoutNote}</small>}
      </div>
      <div className="field-row">
        <PeriodFields id="rf" t={t} period={period} onChange={onPeriod} range={range} required />
      </div>
      <div className="field-row">
        <div className="field">
          <label htmlFor="rf-name">{f.name}</label>
          <input id="rf-name" name="contactName" required maxLength={120} autoComplete="name" />
        </div>
        <div className="field">
          <label htmlFor="rf-phone">{f.phone}</label>
          <input id="rf-phone" name="phone" type="tel" required maxLength={30} autoComplete="tel" inputMode="tel" placeholder="6 99 12 34 56" />
        </div>
      </div>
      <div className="field-row">
        <div className="field">
          <label htmlFor="rf-email">{f.email} <span className="optional">{f.optional}</span></label>
          <input id="rf-email" name="email" type="email" maxLength={160} autoComplete="email" />
        </div>
        <div className="field">
          <label htmlFor="rf-city">{f.city}</label>
          <select id="rf-city" name="city" defaultValue={f.cities[0]}>
            {f.cities.map((c) => <option key={c}>{c}</option>)}
          </select>
        </div>
      </div>
      <div className="field">
        <label htmlFor="rf-need">{f.message} {car && <span className="optional">{f.optional}</span>}</label>
        <textarea id="rf-need" name="need" rows={3} maxLength={1500} required={!car} placeholder={f.messagePlaceholder} />
      </div>
      {/* Piège à robots : invisible pour les personnes. */}
      <div className="hp" aria-hidden="true">
        <label htmlFor="rf-website">Website</label>
        <input id="rf-website" name="website" tabIndex={-1} autoComplete="off" />
      </div>
      {state === "error" && <p className="form-error" role="alert">{f.error.replace("{email}", CONTACT_EMAIL)}</p>}
      <button type="submit" className="btn btn-accent biz-submit" disabled={state === "sending"}>
        {state === "sending" ? f.sending : f.submit}
      </button>
      <p className="form-consent">
        {f.consent} <a href={privacyHref}>{f.privacyLink}</a>
      </p>
    </form>
  );
}
