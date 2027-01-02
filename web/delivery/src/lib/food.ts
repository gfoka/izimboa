import type { FoodStatus, KitchenOrder } from "./api";

export const FOOD_STATUS: Record<FoodStatus, { label: string; badge: string }> = {
  SENT: { label: "Nouvelle", badge: "badge-wait" },
  ACCEPTED: { label: "En préparation", badge: "badge-move" },
  READY: { label: "Prête", badge: "badge-move" },
  ON_THE_WAY: { label: "En route", badge: "badge-move" },
  DELIVERED: { label: "Livrée", badge: "badge-ok" },
  REFUSED: { label: "Refusée", badge: "badge-bad" },
  MISSED: { label: "Sans réponse", badge: "badge-bad" },
  CANCELLED: { label: "Annulée", badge: "badge-off" },
  NOT_DELIVERED: { label: "Non livrée", badge: "badge-bad" },
};

const BY = { CLIENT: "par le client", RESTAURANT: "par le restaurant", STAFF: "par Izimboa" };

/** « Annulée par le client · Motif : … », ou null. */
export function foodEnding(o: KitchenOrder): string | null {
  const who = o.status === "CANCELLED" && o.endedBy ? `Annulée ${BY[o.endedBy]}` : null;
  return [who, o.reason && `Motif : ${o.reason}`].filter(Boolean).join(" · ") || null;
}

export function courierText(o: KitchenOrder): string | null {
  switch (o.deliveryStep) {
    case "SEARCHING": return "Nous cherchons un livreur.";
    case "ASSIGNED": return `${o.courier?.name ?? "Un livreur"} vient chercher la commande.`;
    case "ON_THE_WAY": return o.status === "DELIVERED" ? null : `${o.courier?.name ?? "Le livreur"} est en route vers le client.`;
    case "FAILED": return "Le livreur n'a pas pu remettre la commande. Izimboa s'en occupe.";
    default: return o.status === "ACCEPTED" ? "Un livreur sera cherché un peu avant que ce soit prêt." : null;
  }
}

/** Mois en cours au Cameroun, « 2027-01 ». */
export const thisMonth = () => new Intl.DateTimeFormat("sv-SE", { year: "numeric", month: "2-digit", timeZone: "Africa/Douala" }).format(new Date()).slice(0, 7);

/** Réduit une photo prise au téléphone avant l'envoi (1200 px, JPEG) : rapide même avec un petit forfait. */
export async function shrinkPhoto(file: File): Promise<Blob> {
  const img = await createImageBitmap(file);
  const scale = Math.min(1, 1200 / Math.max(img.width, img.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(img.width * scale);
  canvas.height = Math.round(img.height * scale);
  const g = canvas.getContext("2d")!;
  g.fillStyle = "#fff";
  g.fillRect(0, 0, canvas.width, canvas.height);
  g.drawImage(img, 0, 0, canvas.width, canvas.height);
  return new Promise((done, fail) => canvas.toBlob((b) => (b ? done(b) : fail(new Error("Photo illisible."))), "image/jpeg", 0.82));
}
