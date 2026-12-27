import type { ReactNode } from "react";
import { CONTACT_EMAIL, DEVELOPERS_URL, PRODUCT_APPS, PRODUCT_COLORS, PRODUCT_DARK, FEATURED_PRODUCTS, type Lang, type ProductKey } from "@/config/site";
import { pathFor, subPathFor } from "@/config/routes";
import { COURIER_PAGE } from "@/content/cm/courier";
import type { Dict, OfferBlock } from "@/content/types";
import { Photo, PhotoCredit } from "@/components/Photo";
import { ProductSymbol } from "@/components/Logo";
import { Icon } from "@/components/Icon";
import { Breadcrumbs } from "@/components/Breadcrumbs";
import { JsonLd } from "@/components/JsonLd";
import { faqLd, serviceLd } from "@/lib/seo";
import { BusinessForm } from "@/components/BusinessForm";
import { TrackedLink } from "@/components/TrackedLink";

function OfferCards({ id, block, product }: { id: string; block: OfferBlock; product: ProductKey }) {
  return (
    <section id={id} className="section" aria-labelledby={`${id}-titre`}>
      <div className="container">
        <h2 id={`${id}-titre`} className="section-title">{block.title}</h2>
        <p className="section-lead">{block.lead}</p>
        <ul className="join-grid">
          {block.cards.map((card, i) => (
            <li key={card.title} className="join-card join-app">
              <h3>{card.title}</h3>
              <p>{card.text}</p>
              <ul className="biz-points">
                {card.points.map((pt) => (
                  <li key={pt}>
                    <span className="feature-check">
                      <Icon name="check" />
                    </span>
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
              <TrackedLink
                className="btn btn-accent"
                href={card.href ?? `mailto:${CONTACT_EMAIL}?subject=${encodeURIComponent(card.subject ?? "")}`}
                cta={`${product}_${id}_${i + 1}`}
              >
                {card.button} <Icon name="arrow" />
              </TrackedLink>
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}

export function ProductView({ country, lang, dict, product, extra }: { country: string; lang: Lang; dict: Dict; product: ProductKey; extra?: ReactNode }) {
  const p = dict.products[product];
  const color = PRODUCT_COLORS[product];
  const mailto = `mailto:${CONTACT_EMAIL}?subject=${encodeURIComponent(p.cta.subject)}`;
  const appUrl = PRODUCT_APPS[product].live && p.app ? PRODUCT_APPS[product].url : null;
  const teamHref = p.business ? "#entreprises" : p.testAnchor ? "#test" : mailto;
  const sibling = p.sibling && FEATURED_PRODUCTS.includes(p.sibling.product) ? p.sibling : null;
  const others = FEATURED_PRODUCTS.filter((k) => k !== product);
  const courierHref = product === "delivery" && country === "cm" ? subPathFor(country, lang, "delivery", COURIER_PAGE[lang].slug) : null;

  return (
    <div style={{ ["--accent" as string]: color, ["--accent-strong" as string]: PRODUCT_DARK[product] }}>
      <JsonLd data={[serviceLd(country, lang, product, p), faqLd(p.faq)]} />
      <Breadcrumbs
        label={dict.common.home}
        items={[
          { name: dict.common.home, href: pathFor(country, lang, "home") },
          { name: p.navLabel, href: pathFor(country, lang, product) },
        ]}
      />

      <section className="product-hero container">
        <div className="product-hero-text">
          <p className="product-badge">
            <ProductSymbol product={product} size={32} color={color} />
            <span>{p.name}</span>
          </p>
          <h1 className="page-title">{p.h1}</h1>
          <p className="page-lead">{p.intro}</p>
          <p className="status">
            <span className="status-dot" aria-hidden="true" />
            {p.status}
          </p>
          <div className="hero-actions">
            {appUrl && p.app ? (
              <>
                <a className="btn btn-accent" href={appUrl}>
                  {p.app.button}
                </a>
                {p.join && courierHref ? (
                  <TrackedLink className="btn btn-outline" href={courierHref} cta={`${product}_hero_courier`}>
                    {p.join.heroCourier}
                  </TrackedLink>
                ) : (
                  <a className="btn btn-outline" href={teamHref}>
                    {p.app.team}
                  </a>
                )}
              </>
            ) : (
              <>
                <TrackedLink className="btn btn-accent" href={p.heroPrimary?.href ?? teamHref} cta={`${product}_hero_primary`}>
                  {p.heroPrimary?.label ?? p.cta.button}
                </TrackedLink>
                <TrackedLink className="btn btn-outline" href={p.heroSecondary?.href ?? "#comment"} cta={`${product}_hero_secondary`}>
                  {p.heroSecondary?.label ?? p.stepsTitle}
                </TrackedLink>
              </>
            )}
          </div>
          {p.heroPoints && (
            <ul className="hero-points">
              {p.heroPoints.map((x) => (
                <li key={x}>
                  <Icon name="check" /> {x}
                </li>
              ))}
            </ul>
          )}
        </div>
        <figure className="product-hero-media">
          <Photo name={p.photo} lang={lang} sizes="(min-width: 960px) 50vw, 100vw" priority className="rounded-img" />
          <figcaption>
            <PhotoCredit name={p.photo} label={dict.common.photoBy} platform={dict.common.onUnsplash} />
          </figcaption>
        </figure>
      </section>

      {p.join && (
        <section id="rejoindre" className="section" aria-labelledby="rejoindre-titre">
          <div className="container">
            <h2 id="rejoindre-titre" className="section-title">{p.join.title}</h2>
            <p className="section-lead">{p.join.lead}</p>
            <ul className="join-grid">
              {p.join.cards.map((card) => {
                const href = card.target === "app" ? appUrl : courierHref;
                if (!href) return null;
                return (
                  <li key={card.target} className={`join-card join-${card.target}`}>
                    <h3>{card.title}</h3>
                    <p>{card.text}</p>
                    <ul className="biz-points">
                      {card.points.map((pt) => (
                        <li key={pt}>
                          <span className="feature-check">
                            <Icon name="check" />
                          </span>
                          <span>{pt}</span>
                        </li>
                      ))}
                    </ul>
                    <TrackedLink className={card.target === "app" ? "btn btn-accent" : "btn btn-navy"} href={href} cta={`${product}_join_${card.target}`}>
                      {card.button} <Icon name="arrow" />
                    </TrackedLink>
                  </li>
                );
              })}
            </ul>
            {p.business && (
              <p className="join-business">
                <a href="#entreprises">{p.join.businessLink}</a>
              </p>
            )}
          </div>
        </section>
      )}

      {p.api && (
        <section id="integration" className="section section-tint" aria-labelledby="integration-titre">
          <div className="container api-grid">
            <div>
              <h2 id="integration-titre" className="section-title">{p.api.title}</h2>
              <p className="section-lead">{p.api.lead}</p>
              <ul className="biz-points">
                {p.api.points.map((pt) => (
                  <li key={pt}>
                    <span className="feature-check">
                      <Icon name="check" />
                    </span>
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
              <div className="api-actions">
                <TrackedLink className="btn btn-navy" href={DEVELOPERS_URL} cta={`${product}_api_docs`}>
                  {p.api.button} <Icon name="arrow" />
                </TrackedLink>
                <TrackedLink className="btn btn-outline" href={`${DEVELOPERS_URL}cles/`} cta={`${product}_api_key`}>
                  {p.api.secondary}
                </TrackedLink>
              </div>
            </div>
            <figure className="api-sample">
              <figcaption>{p.api.sampleLabel}</figcaption>
              <pre><code>{`POST https://api.izimboa.com/v1/delivery/deliveries
Authorization: Bearer izb_live_…
Idempotency-Key: commande-1042

{
  "pickupAddress": "Boutique, Akwa",
  "dropoffAddress": "Bonamoussadi, carrefour Kotto",
  "recipientName": "Awa Ngo",
  "recipientPhone": "+237 6 99 00 00 02",
  "codAmount": 15000
}

→ 201  IZ-7K3P9Q · 1 725 FCFA`}</code></pre>
            </figure>
          </div>
        </section>
      )}

      {p.offers && <OfferCards id="formules" block={p.offers} product={product} />}

      {extra}

      {p.partners && <OfferCards id="partenaires" block={p.partners} product={product} />}

      {sibling && (
        <section className="section">
          <div className="container cta-band">
            <div>
              <h2 className="section-title section-title-sm">{sibling.title}</h2>
              <p className="section-lead">{sibling.text}</p>
            </div>
            <TrackedLink className="btn btn-navy" href={pathFor(country, lang, sibling.product)} cta={`${product}_sibling`}>
              {sibling.button}
            </TrackedLink>
          </div>
        </section>
      )}

      <section id="comment" className="section section-tint">
        <div className="container">
          <h2 className="section-title">{p.stepsTitle}</h2>
          <ol className="steps">
            {p.steps.map((s, i) => (
              <li key={s.title} className="step">
                <span className="step-num" aria-hidden="true">
                  {i + 1}
                </span>
                <h3>{s.title}</h3>
                <p>{s.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <h2 className="section-title">{p.featuresTitle}</h2>
          <ul className="features">
            {p.features.map((f) => (
              <li key={f.title} className="feature">
                <span className="feature-check">
                  <Icon name="check" />
                </span>
                <div>
                  <h3>{f.title}</h3>
                  <p>{f.text}</p>
                </div>
              </li>
            ))}
          </ul>
          {p.notice && (
            <p className="notice" role="note">
              <Icon name="info" />
              <span>{p.notice}</span>
            </p>
          )}
        </div>
      </section>

      {p.business && (
        <section id="entreprises" className="section section-tint biz-section" aria-labelledby="entreprises-titre">
          <div className="container biz-grid">
            <div>
              <h2 id="entreprises-titre" className="section-title">{p.business.title}</h2>
              <p className="section-lead">{p.business.lead}</p>
              <ul className="biz-points">
                {p.business.points.map((pt) => (
                  <li key={pt}>
                    <span className="feature-check">
                      <Icon name="check" />
                    </span>
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
            </div>
            <div className="biz-card">
              <BusinessForm t={p.business} lang={lang} product={product} privacyHref={pathFor(country, lang, "privacy")} />
            </div>
          </div>
        </section>
      )}

      <section className={p.business ? "section" : "section section-tint"}>
        <div className="container narrow">
          <h2 className="section-title">{p.faqTitle}</h2>
          <div className="faq">
            {p.faq.map((f) => (
              <details key={f.q} className="faq-item">
                <summary>
                  <h3>{f.q}</h3>
                  <Icon name="plus" />
                </summary>
                <p>{f.a}</p>
              </details>
            ))}
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container cta-band cta-accent">
          <div>
            <h2 className="section-title">{p.cta.title}</h2>
            <p className="section-lead">{p.cta.text}</p>
          </div>
          <a className="btn btn-light" href={appUrl ?? (p.testAnchor ? "#test" : mailto)}>
            {appUrl || p.testAnchor ? <Icon name="arrow" /> : <Icon name="mail" />} {appUrl && p.app ? p.app.button : p.cta.button}
          </a>
        </div>
      </section>

      {others.length > 0 && (
        <section className="section section-tint" aria-labelledby="autres">
          <div className="container">
            <h2 id="autres" className="section-title section-title-sm">
              {dict.common.otherServices}
            </h2>
            <ul className="mini-grid">
              {others.map((k) => (
                <li key={k}>
                  <a href={pathFor(country, lang, k)} className="mini-card">
                    <ProductSymbol product={k} size={36} color={PRODUCT_COLORS[k]} />
                    <span>
                      <strong>{dict.products[k].navLabel}</strong>
                      <small>{dict.products[k].name}</small>
                    </span>
                    <Icon name="arrow" />
                  </a>
                </li>
              ))}
            </ul>
          </div>
        </section>
      )}
    </div>
  );
}
