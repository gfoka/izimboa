/**
 * Configuration centrale de la vitrine.
 * Ouvrir un pays = l'ajouter dans COUNTRIES avec `open: true` ET fournir ses contenus propres
 * (voir docs/08-referencement.md : jamais de copie d'un autre pays en changeant seulement le nom).
 */

export const SITE_URL = "https://izimboa.com";
export const BRAND = "Izimboa";

/** À confirmer : adresse de contact publique. */
export const CONTACT_EMAIL = "contact@izimboa.com";
/**
 * Google Analytics 4 (identifiant « G-XXXXXXX »). null = aucun suivi. Chargé seulement après accord du visiteur
 * (bandeau de consentement), avec le mode consentement de Google.
 */
export const GA_MEASUREMENT_ID: string | null = "G-PWHLTW9CYG";
/** Jeton de validation Google Search Console (balise meta), si la validation DNS n'est pas utilisée. */
export const GOOGLE_SITE_VERIFICATION: string | null = null;

/** API Izimboa (formulaires du site). */
export const API_URL = "https://api.izimboa.com";

/** Téléphone public d'Izimboa (pied de page de tous les sites, page contact, données structurées). */
export const PHONE: { display: string; tel: string } | null = null;   // aucun numéro public pour l'instant : formulaire et e-mail

/** Application Android des livreurs sur Google Play. */
/** Documentation de l'API de livraison, pour brancher le site d'un vendeur (décision 78). */
export const DEVELOPERS_URL = "https://delivery.izimboa.com/developpeurs/";

export const COURIER_APP_URL = "https://play.google.com/store/apps/details?id=com.izimboa.livreur";

/** Numéro WhatsApp Business au format international (ex. "2376XXXXXXXX"). null = masqué. */
export const WHATSAPP_NUMBER: string | null = null;

export type Lang = "fr" | "en";

export type Country = {
  code: string; // ISO 3166-1 alpha-2, minuscules
  open: boolean;
  langs: Lang[]; // langues publiées pour ce pays (la première est la langue par défaut)
  name: Record<Lang, string>;
};

export const COUNTRIES: Country[] = [
  { code: "cm", open: true, langs: ["fr", "en"], name: { fr: "Cameroun", en: "Cameroon" } },
  { code: "ga", open: false, langs: ["fr"], name: { fr: "Gabon", en: "Gabon" } },
  { code: "cg", open: false, langs: ["fr"], name: { fr: "Congo", en: "Congo" } },
  { code: "td", open: false, langs: ["fr"], name: { fr: "Tchad", en: "Chad" } },
  { code: "cf", open: false, langs: ["fr"], name: { fr: "Centrafrique", en: "Central African Republic" } },
  { code: "gq", open: false, langs: ["fr"], name: { fr: "Guinée équatoriale", en: "Equatorial Guinea" } },
];

export const OPEN_COUNTRIES = COUNTRIES.filter((c) => c.open);

export function getCountry(code: string): Country | undefined {
  return COUNTRIES.find((c) => c.code === code);
}

/** Code hreflang / attribut lang : fr-CM, en-CM… */
export function localeTag(lang: Lang, country: string): string {
  return `${lang}-${country.toUpperCase()}`;
}

/**
 * Izimboa Course (trajets et location de voiture), décision 82. false = aucune page générée, aucun lien, rien dans le
 * sitemap. Les trajets se commandent dans l'application : tant que PRODUCT_APPS.course.live est false, la page les
 * annonce « bientôt » ; la demande de location, elle, passe par le formulaire du site.
 */
export const COURSE_OPEN: boolean = true;
/** Relecture en local avec des voitures d'exemple, sans rien envoyer : PREVIEW_COURSE=1 npm run build */
export const COURSE_PREVIEW: boolean = process.env.PREVIEW_COURSE === "1";

/**
 * Izimboa Eat (repas, décision 89). false = aucune page, aucun lien. À passer à true le jour où le service est ouvert dans
 * l'administration. Relecture en local avec des restaurants d'exemple : PREVIEW_EAT=1 npm run build
 */
export const EAT_PREVIEW: boolean = process.env.PREVIEW_EAT === "1";
export const EAT_OPEN: boolean = false || EAT_PREVIEW;

/** Applications produits : `live: false` tant qu'elles ne sont pas en ligne (aucun lien sortant cassé). */
export const PRODUCT_APPS = {
  delivery: { url: "https://delivery.izimboa.com", live: true },
  course: { url: "https://play.google.com/store/apps/details?id=com.izimboa.app", live: false },
  eat: { url: "https://play.google.com/store/apps/details?id=com.izimboa.app", live: false },
  go: { url: "https://go.izimboa.com", live: false },
  fly: { url: "https://fly.izimboa.com", live: false },
  buy: { url: "https://buy.izimboa.com", live: false },
} as const;

export type ProductKey = keyof typeof PRODUCT_APPS;

/**
 * Visibilité des services (décision 82) : le site se concentre sur la logistique.
 * - front : menu, accueil, pied de page, « autres services » ;
 * - footer : un simple lien en pied de page (Fly : partenariat en préparation, la page doit rester trouvable) ;
 * - hidden : plus aucun lien, mais la page reste en ligne, indexable et dans le sitemap (Go, Buy).
 */
const VISIBILITY: Record<ProductKey, "front" | "footer" | "hidden"> = {
  delivery: "front",
  course: COURSE_OPEN ? "front" : "hidden",
  eat: EAT_OPEN ? "front" : "hidden",
  go: "hidden",
  fly: "footer",
  buy: "hidden",
};
const ALL_PRODUCTS = Object.keys(PRODUCT_APPS) as ProductKey[];
export const FEATURED_PRODUCTS = ALL_PRODUCTS.filter((k) => VISIBILITY[k] === "front");
export const FOOTER_PRODUCTS = ALL_PRODUCTS.filter((k) => VISIBILITY[k] !== "hidden");

/** Tout ce qui a une page produit publiée, mis en avant ou non. */
export function isPublishedProduct(key: string): key is ProductKey {
  return key in PRODUCT_APPS && (key !== "course" || COURSE_OPEN) && (key !== "eat" || EAT_OPEN);
}

export const PRODUCT_COLORS: Record<ProductKey, string> = {
  delivery: "#E0640E",
  course: "#2F6FED",
  eat: "#D9344E",
  go: "#1E9E6A",
  fly: "#2B8FD6",
  buy: "#7A4CC2",
};

/** Teintes foncées pour le texte blanc (contraste AA ≥ 4,5:1 : boutons, liens). */
export const PRODUCT_DARK: Record<ProductKey, string> = {
  delivery: "#A94A07",
  course: "#1F4FBF",
  eat: "#B3243C",
  go: "#147A50",
  fly: "#1D6BA3",
  buy: "#6A3DB0",
};
