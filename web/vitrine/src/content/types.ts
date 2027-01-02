import type { PhotoKey } from "@/config/photos";
import type { ProductKey } from "@/config/site";
import type { RentalUnit } from "@/lib/rentals";

export type Meta = { title: string; description: string };
export type Item = { title: string; text: string; id?: string };
export type Faq = { q: string; a: string };

export type ProductContent = {
  name: string;
  navLabel: string;
  cardText: string;
  meta: Meta;
  h1: string;
  intro: string;
  status: string;
  photo: PhotoKey;
  stepsTitle: string;
  steps: Item[];
  featuresTitle: string;
  features: Item[];
  faqTitle: string;
  faq: Faq[];
  notice?: string;
  cta: { title: string; text: string; button: string; subject: string };
  /** Application en ligne : bouton principal vers l'espace du produit. */
  app?: { button: string; team: string };
  /** Formulaire « Entreprises » (demande enregistrée par l'API, e-mail à l'équipe). */
  business?: BusinessForm;
  /** Le bouton d'équipe mène au test d'éligibilité de la page (#test). */
  testAnchor?: boolean;
  /** Premier bouton du premier écran, quand il ne mène pas au contact ou au test. */
  heroPrimary?: { label: string; href: string };
  /** Second bouton du premier écran (sinon : « Comment ça marche »). */
  heroSecondary?: { label: string; href: string };
  /** Ligne sous l'accroche : destinations couvertes, public visé. */
  heroPoints?: string[];
  /** Deux portes d'entrée : envoyer des colis (espace vendeur) ou devenir livreur (page dédiée). */
  join?: JoinBlock;
  /** « Branchez votre site » : l'API publique de livraison (décision 78). */
  api?: ApiBlock;
  /** Formules et partenaires d'Izimboa Course, en cartes (formules : avant le catalogue ; partenaires : après). */
  offers?: OfferBlock;
  partners?: OfferBlock;
  /** Catalogue des voitures à louer et demande de location. */
  rental?: RentalBlock;
  /** Restaurants et leurs cartes, lus dans l'API. */
  restaurants?: RestaurantBlock;
  /** « À ne pas confondre » : renvoie vers le service voisin, seulement s'il est mis en avant. */
  sibling?: { product: ProductKey; title: string; text: string; button: string };
};

/** `href` : ancre de la page ; `subject` : e-mail à l'équipe. */
export type OfferBlock = {
  title: string;
  lead: string;
  cards: { title: string; text: string; points: string[]; button: string; href?: string; subject?: string }[];
};

export type RestaurantBlock = {
  title: string;
  lead: string;
  search: string;
  loading: string;
  empty: string;
  unavailable: string;
  sampleNotice: string;
  open: string;
  closed: string;
  ready: string;
  noPhoto: string;
  showMenu: string;
  hideMenu: string;
  menuError: string;
  soldOut: string;
};

export type RentalBlock = {
  title: string;
  lead: string;
  filtersLabel: string;
  driver: { label: string; any: string; with: string; without: string };
  category: { label: string; any: string; names: Record<string, string> };
  seats: { label: string; any: string; atLeast: string };
  loading: string;
  empty: string;
  unavailable: string;
  /** Aperçu interne seulement : prévient que les voitures ne sont pas réelles. */
  sampleNotice: string;
  seatsUnit: string;
  transmission: { manual: string; automatic: string };
  airConditioning: string;
  units: Record<RentalUnit, string>;
  priceOnRequest: string;
  /** Supplément du chauffeur ; {price} = montant. */
  driverExtra: string;
  driverOnRequest: string;
  /** La voiture choisie n'est plus libre sur la nouvelle période. */
  noLongerFree: string;
  choose: string;
  chosen: string;
  noPhoto: string;
  form: {
    title: string;
    lead: string;
    car: string;
    anyCar: string;
    driver: string;
    withoutNote: string;
    start: string;
    duration: string;
    unit: string;
    units: Record<RentalUnit, string>;
    name: string;
    phone: string;
    email: string;
    city: string;
    cities: string[];
    message: string;
    messagePlaceholder: string;
    optional: string;
    submit: string;
    sending: string;
    success: string;
    error: string;
    consent: string;
    privacyLink: string;
  };
};

export type ApiBlock = {
  title: string;
  lead: string;
  points: string[];
  button: string;
  secondary: string;
  sampleLabel: string;
};

export type JoinBlock = {
  title: string;
  lead: string;
  heroCourier: string;
  businessLink: string;
  cards: { target: "app" | "courier"; title: string; text: string; points: string[]; button: string }[];
};

/** Page « Devenir livreur » (sous-page de la livraison). */
export type CourierPage = {
  slug: string;
  meta: Meta;
  navLabel: string;
  h1: string;
  lead: string;
  heroPoints: string[];
  playButton: string;
  playNote: string;
  whyTitle: string;
  why: Item[];
  needsTitle: string;
  needs: string[];
  stepsTitle: string;
  steps: Item[];
  faqTitle: string;
  faq: Faq[];
  ctaTitle: string;
  ctaText: string;
  sellerTitle: string;
  sellerText: string;
  sellerButton: string;
};

export type BusinessForm = {
  title: string;
  lead: string;
  points: string[];
  company: string;
  contactName: string;
  phone: string;
  phoneHint: string;
  email: string;
  emailHint: string;
  city: string;
  cities: string[];
  activity: string;
  activityPlaceholder: string;
  volume: string;
  volumes: { value: string; label: string }[];
  message: string;
  optional: string;
  submit: string;
  sending: string;
  success: string;
  successAgain: string;
  error: string;
  consent: string;
  privacyLink: string;
};

export type Dict = {
  langName: string;
  common: {
    skipToContent: string;
    menu: string;
    services: string;
    about: string;
    contact: string;
    otherLanguage: string;
    comingSoon: string;
    discover: string;
    home: string;
    photoBy: string;
    onUnsplash: string;
    otherServices: string;
    countriesTitle: string;
    openLabel: string;
    soonLabel: string;
    footerTagline: string;
    footerCompany: string;
    legal: string;
    privacy: string;
    sellerSpace: string;
    rights: string;
    phoneLabel: string;
    /** Lien du pied de page vers la documentation de l'API (décision 78). */
    developers: string;
  };
  home: {
    meta: Meta;
    eyebrow: string;
    h1: string;
    lead: string;
    primary: string;
    secondary: string;
    servicesTitle: string;
    servicesLead: string;
    pillarsTitle: string;
    pillarsLead: string;
    pillars: Item[];
    accountTitle: string;
    accountText: string;
    accountPoints: string[];
    regionTitle: string;
    regionText: string;
    ctaTitle: string;
    ctaText: string;
    ctaButton: string;
    ctaApp?: string;
  };
  products: Record<ProductKey, ProductContent>;
  about: {
    meta: Meta;
    h1: string;
    lead: string;
    sections: Item[];
    valuesTitle: string;
    values: Item[];
  };
  contact: {
    meta: Meta;
    h1: string;
    lead: string;
    channels: { title: string; text: string; subject: string; button: string }[];
    directTitle: string;
    emailLabel: string;
    phoneLabel: string;
    whatsappLabel: string;
    responseNote: string;
  };
  legal: {
    meta: Meta;
    h1: string;
    sections: Item[];
  };

  privacy: {
    meta: Meta;
    h1: string;
    sections: Item[];
  };
};
