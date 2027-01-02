import type { Lang } from "@/config/site";
import type { RestaurantMenu } from "@/lib/restaurants";

/** Restaurants d'exemple de l'aperçu interne (PREVIEW_EAT=1). Jamais publiés. */
export function sampleMenus(lang: Lang): RestaurantMenu[] {
  const fr = lang === "fr";
  const base = { description: null, photo: null, rating: null, ratingCount: 0, prepMinutes: 25 };
  const dish = { description: null, photo: null, available: true };
  return [
    {
      restaurant: { ...base, id: "ex-1", name: fr ? "Exemple : cuisine du pays" : "Example: local food", cuisine: fr ? "Camerounaise" : "Cameroonian", address: "Akwa, Douala", open: true },
      dishes: [
        { ...dish, id: "1", section: fr ? "Plats" : "Mains", name: "Ndolè", description: fr ? "Plantain mûr ou vert" : "Ripe or green plantain", priceXaf: 1000 },
        { ...dish, id: "2", section: fr ? "Plats" : "Mains", name: "Poulet DG", priceXaf: 1000, available: false },
        { ...dish, id: "3", section: fr ? "Boissons" : "Drinks", name: fr ? "Jus de bissap" : "Hibiscus juice", priceXaf: 1000 },
      ],
    },
    {
      restaurant: { ...base, id: "ex-2", name: fr ? "Exemple : grillades" : "Example: grill", cuisine: fr ? "Poisson et poulet braisés" : "Grilled fish and chicken", address: "Bastos, Yaoundé", open: false },
      dishes: [{ ...dish, id: "4", section: fr ? "Plats" : "Mains", name: fr ? "Poisson braisé" : "Grilled fish", priceXaf: 1000 }],
    },
  ];
}
