import type { Lang } from "./site";

/**
 * Photos Unsplash (licence Unsplash : usage commercial libre, crédit apprécié).
 * Servies depuis le CDN Unsplash (redimensionnement à la volée). À terme : copies auto-hébergées
 * derrière Cloudflare pour maîtriser le cache.
 */
export type Photo = {
  id: string; // identifiant d'image Unsplash (photo-…)
  width: number;
  height: number;
  alt: Record<Lang, string>;
  credit: { name: string; profile: string; page: string };
  /** Point focal pour object-position, ex. "50% 40%" */
  focus?: string;
};

export const PHOTOS = {
  valley: {
    id: "photo-1615463738213-b9381d217b4e",
    width: 6016,
    height: 3384,
    alt: { fr: "Vallée boisée sous la brume du matin à Bansoa, dans l'Ouest du Cameroun", en: "Wooded valley in the morning mist in Bansoa, West Cameroon" },
    credit: { name: "Edouard Tamba", profile: "https://unsplash.com/@tamba", page: "https://unsplash.com/photos/9ZFn__BKP_s" },
    focus: "50% 60%",
  },
  yaounde: {
    id: "photo-1659947234294-b217aaeb25f8",
    width: 4128,
    height: 3096,
    alt: { fr: "Carrefour de la Poste centrale à Yaoundé, avec ses taxis jaunes", en: "Poste Centrale junction in Yaoundé with its yellow taxis" },
    credit: { name: "Ariel Nathan Ada Mbita", profile: "https://unsplash.com/@adambita237", page: "https://unsplash.com/photos/YdHJrPZjRrY" },
    focus: "50% 62%",
  },
  rider: {
    id: "photo-1613964033959-3a567d7bb631",
    width: 5184,
    height: 3456,
    alt: { fr: "Conducteur de moto avec un casque orange et une veste rouge", en: "Motorbike rider in an orange helmet and red jacket" },
    credit: { name: "Jon Tyson", profile: "https://unsplash.com/@jontyson", page: "https://unsplash.com/photos/UAQHl_NHhUw" },
    focus: "44% 50%",
  },
  customer: {
    id: "photo-1744880034743-7d75853080ea",
    width: 6192,
    height: 4128,
    alt: { fr: "Jeune femme souriante qui regarde son téléphone", en: "Smiling young woman looking at her phone" },
    credit: { name: "JEaLiFe Pictures", profile: "https://unsplash.com/@jealife_pictures", page: "https://unsplash.com/photos/1PgSfwSxXx0" },
    focus: "35% 40%",
  },
  passport: {
    id: "photo-1655722725332-9925c96dd627",
    width: 6720,
    height: 4480,
    alt: { fr: "Passeport ouvert couvert de tampons de voyage", en: "Open passport covered in travel stamps" },
    credit: { name: "Global Residence Index", profile: "https://unsplash.com/@globalresidenceindex", page: "https://unsplash.com/photos/LPdaW746WAw" },
    focus: "50% 50%",
  },
  wing: {
    id: "photo-1530469641172-8ac15d0a7d6a",
    width: 5550,
    height: 4000,
    alt: { fr: "Aile d'avion au-dessus des nuages", en: "Aircraft wing above the clouds" },
    credit: { name: "Blake Guidry", profile: "https://unsplash.com/@blakeguidry", page: "https://unsplash.com/photos/p9vr45T2scg" },
    focus: "50% 50%",
  },
  parcel: {
    id: "photo-1740842028123-56fd319de33a",
    width: 4032,
    height: 3024,
    alt: { fr: "Colis en carton prêt à être livré", en: "Cardboard parcel ready for delivery" },
    credit: { name: "Anastasiya Doicheva", profile: "https://unsplash.com/@an_doich", page: "https://unsplash.com/photos/2w-EQD1SkuY" },
    focus: "50% 50%",
  },
  driver: {
    id: "photo-1616805111699-0e52fa62f779",
    width: 5000,
    height: 3335,
    alt: { fr: "Homme en chemise blanche au volant d'une voiture", en: "Man in a white shirt at the wheel of a car" },
    credit: { name: "Fortune Vieyra", profile: "https://unsplash.com/@fortunevieyra", page: "https://unsplash.com/photos/o4yi2U-qcf0" },
    focus: "45% 50%",
  },
  phone: {
    id: "photo-1680878898191-7c8a1e3b8180",
    width: 3610,
    height: 2410,
    alt: { fr: "Femme en robe de pagne, tout sourire, téléphone à la main", en: "Laughing woman in a wax-print dress holding her phone" },
    credit: { name: "Ahmed Nasiru", profile: "https://unsplash.com/@ahmed_nasiru", page: "https://unsplash.com/photos/iXCkPO66vzk" },
    focus: "45% 40%",
  },
} satisfies Record<string, Photo>;

export type PhotoKey = keyof typeof PHOTOS;

const WIDTHS = [480, 768, 1080, 1440, 1920];

export function photoSrc(p: Photo, w: number): string {
  return `https://images.unsplash.com/${p.id}?auto=format&fit=crop&q=75&w=${w}`;
}

export function photoSrcSet(p: Photo): string {
  return WIDTHS.map((w) => `${photoSrc(p, w)} ${w}w`).join(", ");
}

/** Image Open Graph (1200×630) pour les partages sur WhatsApp, Facebook, LinkedIn… */
export function ogImage(p: Photo): string {
  return `https://images.unsplash.com/${p.id}?auto=format&fit=crop&q=75&w=1200&h=630`;
}
