import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { COURSE_PREVIEW, EAT_PREVIEW, isPublishedProduct, type Lang } from "@/config/site";
import { SLUGS, allPublishedPages, pageKeyFromSlug, pathFor } from "@/config/routes";
import type { PhotoKey } from "@/config/photos";
import { getDict } from "@/content";
import { pageMetadata } from "@/lib/seo";
import { Shell } from "@/components/Shell";
import { RentalCatalog } from "@/components/RentalCatalog";
import { RestaurantList } from "@/components/RestaurantList";
import { sampleMenus } from "@/content/cm/eat-samples";
import { sampleCars } from "@/content/cm/course-samples";
import { ProductView } from "@/views/ProductView";
import { AboutView, ContactView, LegalView } from "@/views/InfoViews";
import { GoHub } from "@/views/GoViews";

export const dynamicParams = false;

type Params = Promise<{ country: string; lang: string; slug: string }>;

/** Une page HTML par (pays, langue, page) publiée : rien d'autre n'existe. */
export function generateStaticParams() {
  return allPublishedPages()
    .filter((p) => p.key !== "home")
    .map((p) => ({ country: p.country, lang: p.lang, slug: SLUGS[p.key as keyof typeof SLUGS][p.lang] }));
}

function resolve(lang: Lang, slug: string) {
  const key = pageKeyFromSlug(lang, slug);
  if (!key) notFound();
  return key;
}

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const { country, lang: l, slug } = await params;
  const lang = l as Lang;
  const key = resolve(lang, slug);
  const dict = getDict(country, lang);
  const product = isPublishedProduct(key) ? dict.products[key] : null;
  const meta = product ? product.meta : dict[key as "about" | "contact" | "legal" | "privacy"].meta;
  const photo: PhotoKey = product ? product.photo : "yaounde";
  return pageMetadata({ country, lang, key, meta, photo });
}

export default async function Page({ params }: { params: Params }) {
  const { country, lang: l, slug } = await params;
  const lang = l as Lang;
  const key = resolve(lang, slug);
  const dict = getDict(country, lang);
  const ctx = { country, lang, dict };

  let body;
  if (isPublishedProduct(key)) {
    const rental = dict.products[key].rental;
    const restaurants = dict.products[key].restaurants;
    const extra =
      key === "go" && country === "cm" ? <GoHub {...ctx} />
      : rental ? <RentalCatalog t={rental} lang={lang} privacyHref={pathFor(country, lang, "privacy")} samples={COURSE_PREVIEW ? sampleCars(lang) : undefined} />
      : restaurants ? <RestaurantList t={restaurants} lang={lang} samples={EAT_PREVIEW ? sampleMenus(lang) : undefined} />
      : undefined;
    body = <ProductView {...ctx} product={key} extra={extra} />;
  }
  else if (key === "about") body = <AboutView {...ctx} />;
  else if (key === "contact") body = <ContactView {...ctx} />;
  else if (key === "privacy") body = <LegalView {...ctx} page="privacy" />;
  else body = <LegalView {...ctx} />;

  return (
    <Shell {...ctx} pageKey={key}>
      {body}
    </Shell>
  );
}
