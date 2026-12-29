import { API_URL } from "@/config/site";

export type RentalUnit = "HOUR" | "DAY" | "MONTH";
/** Période voulue : date de début (AAAA-MM-JJ, vide = pas encore choisie) et durée. */
export type RentalPeriod = { start: string; quantity: number; unit: RentalUnit };

/**
 * Voiture du catalogue public (GET /v1/rentals/vehicles, le même que celui des applications).
 * Jamais de plaque ni de propriétaire. Prix en FCFA ; null = sur devis. Autres champs null = non renseignés.
 */
export type RentalCar = {
  id: string;
  name: string;
  description: string | null;
  category: string | null;
  year: number | null;
  city: string | null;
  seats: number | null;
  transmission: "manual" | "automatic" | null;
  airConditioning: boolean | null;
  driverOption: "OPTIONAL" | "REQUIRED" | "NEVER";
  hourPriceXaf: number | null;
  dayPriceXaf: number | null;
  monthPriceXaf: number | null;
  driverHourXaf: number | null;
  driverDayXaf: number | null;
  driverMonthXaf: number | null;
  hasPhoto: boolean;
};

export const allowsDriver = (c: RentalCar) => c.driverOption !== "NEVER";
export const allowsNoDriver = (c: RentalCar) => c.driverOption !== "REQUIRED";
export const carPhotoUrl = (c: RentalCar) => `${API_URL}/v1/rentals/vehicles/${encodeURIComponent(c.id)}/photo`;

/** L'API refuse un début déjà passé : une location qui commence aujourd'hui part de maintenant, sinon de 8 h (heure de Douala). */
export function rentalStart(day: string, now = new Date()): string {
  const morning = new Date(`${day}T08:00:00+01:00`);
  return (morning < now ? now : morning).toISOString();
}

/** Voitures vérifiées, et libres sur la période si une date est choisie. Liste vide tant que la location est fermée. */
export async function fetchRentalCars(period: RentalPeriod, signal: AbortSignal): Promise<RentalCar[]> {
  const query = period.start
    ? `?${new URLSearchParams({ startAt: rentalStart(period.start), unit: period.unit, quantity: String(period.quantity) })}`
    : "";
  const res = await fetch(`${API_URL}/v1/rentals/vehicles${query}`, { signal });
  if (!res.ok) throw new Error(`catalogue : ${res.status}`);
  return res.json();
}
