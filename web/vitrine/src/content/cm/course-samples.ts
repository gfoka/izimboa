import type { Lang } from "@/config/site";
import type { RentalCar } from "@/lib/rentals";

/** Voitures d'exemple de l'aperçu interne (PREVIEW_COURSE=1) : ni vraie voiture, ni prix. Jamais publiées. */
export function sampleCars(lang: Lang): RentalCar[] {
  const name = (fr: string, en: string) => (lang === "fr" ? `Exemple : ${fr}` : `Example: ${en}`);
  const base = {
    description: null, year: null, airConditioning: true, hasPhoto: false,
    hourPriceXaf: null, dayPriceXaf: null, monthPriceXaf: null, driverHourXaf: null, driverDayXaf: null, driverMonthXaf: null,
  };
  return [
    { ...base, id: "ex-1", name: name("citadine", "city car"), category: "citadine", city: "Douala", seats: 5, transmission: "manual", driverOption: "OPTIONAL" },
    { ...base, id: "ex-2", name: name("berline", "saloon"), category: "berline", city: "Yaoundé", seats: 5, transmission: "automatic", driverOption: "REQUIRED" },
    { ...base, id: "ex-3", name: name("SUV", "SUV"), category: "suv", city: "Douala", seats: 7, transmission: "automatic", driverOption: "OPTIONAL" },
    { ...base, id: "ex-4", name: name("pick-up", "pickup"), category: "pickup", city: "Douala", seats: 5, transmission: "manual", driverOption: "REQUIRED" },
    { ...base, id: "ex-5", name: name("minibus", "minibus"), category: "van", city: "Yaoundé", seats: 14, transmission: "manual", driverOption: "REQUIRED" },
  ];
}
