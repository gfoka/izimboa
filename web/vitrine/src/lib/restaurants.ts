import { API_URL } from "@/config/site";

/** Restaurant présenté au public (GET /v1/food/restaurants, le même que celui des applications). Champs null = non renseignés. */
export type Restaurant = {
  id: string;
  name: string;
  cuisine: string | null;
  description: string | null;
  address: string;
  open: boolean;
  prepMinutes: number;
  /** Chemin dans l'API. */
  photo: string | null;
  rating: number | null;
  ratingCount: number;
};
export type Dish = { id: string; section: string; name: string; description: string | null; priceXaf: number; available: boolean; photo: string | null };
export type RestaurantMenu = { restaurant: Restaurant; dishes: Dish[] };

export const foodPhotoUrl = (path: string) => `${API_URL}${path}`;

async function get<T>(path: string, signal?: AbortSignal): Promise<T> {
  const res = await fetch(`${API_URL}${path}`, { signal });
  if (!res.ok) throw new Error(`restaurants : ${res.status}`);
  return res.json();
}

/** Restaurants acceptés par l'équipe, ouverts d'abord. Liste vide tant que le service est fermé. */
export const fetchRestaurants = (signal: AbortSignal) => get<Restaurant[]>("/v1/food/restaurants", signal);
export const fetchMenu = (id: string) => get<RestaurantMenu>(`/v1/food/restaurants/${encodeURIComponent(id)}`);
