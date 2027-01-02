import { API_URL } from "./config";

/** Erreur renvoyée par l'API (format Problem Details). */
export class ApiError extends Error {
  constructor(public status: number, public code: string | undefined, message: string) {
    super(message);
  }
}

const GENERIC: Record<number, string> = {
  400: "Certaines informations sont manquantes ou incorrectes.",
  401: "Votre session a expiré. Reconnectez-vous.",
  403: "Vous n'avez pas accès à cette action.",
  404: "Introuvable.",
  409: "Cette action n'est plus possible à cette étape.",
  500: "Le service rencontre un problème. Réessayez dans un instant.",
};

export async function api<T>(
  path: string,
  options: { method?: string; body?: unknown; token?: string | null; headers?: Record<string, string> } = {},
): Promise<T> {
  let res: Response;
  try {
    res = await fetch(API_URL + path, {
      method: options.method ?? "GET",
      headers: {
        Accept: "application/json",
        ...(options.body !== undefined ? { "Content-Type": "application/json" } : {}),
        ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
        ...options.headers,
      },
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiError(0, "network", "Pas de connexion. Vérifiez votre réseau et réessayez.");
  }
  if (res.ok) return (res.status === 204 ? undefined : await res.json()) as T;
  let problem: { detail?: string; code?: string } = {};
  try {
    problem = await res.json();
  } catch {
    /* corps vide */
  }
  const useDetail = problem.code && problem.detail;
  throw new ApiError(res.status, problem.code, (useDetail ? problem.detail : GENERIC[res.status]) ?? GENERIC[500]);
}

// ---- Formats de l'API Delivery ----

export type Status =
  | "CREATED" | "ASSIGNED" | "PICKED_UP" | "IN_TRANSIT" | "DELIVERED" | "FAILED" | "RETURNED" | "CANCELLED";

export type GeoPoint = { lat: number; lng: number };

export type Quote = {
  currency: string; distanceKm: number; onRequest: boolean;
  basePrice: number; expressSurcharge: number; codCommission: number; total: number;
};

export type Stop = { lat: number; lng: number; address: string; landmark: string | null };

export type Delivery = {
  id: string; reference: string; status: Status; trackingUrl: string;
  pickup: Stop; pickupPhone: string; dropoff: Stop; recipientName: string; recipientPhone: string;
  packageDescription: string | null; express: boolean; distanceKm: number;
  pricing: {
    currency: string; basePrice: number; expressSurcharge: number; codAmount: number; codCommission: number;
    totalFee: number; feePayment: "DEDUCTED_FROM_COD" | "PREPAID"; returnFee: number | null; sellerPayout: number;
  };
  handoverCode: string | null; handoverFailures: number; courierId: string | null; deliveryAttempts: number;
  createdAt: string; updatedAt: string;
  timeline: { status: Status; at: string; note: string | null }[];
  dropoffState: DropoffState;
  recipientNotices: RecipientNotice[];
  rating: Rating | null;
};

/** Message WhatsApp envoyé automatiquement au destinataire, par étape (décision 73). */
export type RecipientNotice = {
  kind: "CREATED" | "IN_TRANSIT" | "DELIVERED";
  status: "SENDING" | "SENT" | "FAILED" | "DISABLED";
  at: string;
  /** Accusé WhatsApp (webhook) : sent, delivered, read, failed. */
  whatsApp: "sent" | "delivered" | "read" | "failed" | null;
  whatsAppError: string | null;
};

/** FIXED : lieu fixé par le vendeur ; TO_CONFIRM : le destinataire doit l'indiquer ; CONFIRMED : indiqué par lui. */
export type DropoffState = "FIXED" | "TO_CONFIRM" | "CONFIRMED";

export type DeliverySummary = {
  id: string; reference: string; status: Status; dropoffAddress: string; recipientName: string;
  express: boolean; codAmount: number; totalFee: number; courierId: string | null; createdAt: string; updatedAt: string;
  dropoffState: DropoffState;
};

export type Tracking = {
  reference: string; status: Status; express: boolean; dropoffLandmark: string | null;
  amountToPay: number; currency: string; timeline: { status: Status; at: string; note: string | null }[];
  dropoffRequest: { state: DropoffState; editable: boolean; lat: number; lng: number; area: string; maxShiftMeters: number } | null;
  /** Tant que le colis n'est pas remis. */
  handoverCode: string | null;
  /** Note du destinataire ; open : il peut noter maintenant (7 jours après la remise). */
  rating: Rating | null;
};

export type Rating = { stars: number | null; comment: string | null; open: boolean };

export type Place = { name: string; detail: string; lat: number; lng: number };

export type Me = { id: string; email: string | null; name: string | null; roles: string[]; memberSince: string };

// ---- Administration : livreurs, documents, équipe (décision 74) ----

export type CourierFileStatus = "DRAFT" | "PENDING" | "ACTIVE" | "REJECTED" | "SUSPENDED";

export type DocPage = { id: number; name: string; camera: "BACK" | "FRONT" };

export type DocumentType = {
  id: number; code: string; name: string; help: string | null; mandatory: boolean;
  numberRequirement: "NONE" | "OPTIONAL" | "REQUIRED"; expiryRequired: boolean; active: boolean; position: number;
  pages: DocPage[]; scope: "BASE" | "RIDE";
};

export type DocRequirement = {
  type: DocumentType;
  submitted: { id: string; number: string | null; expiresOn: string | null; submittedAt: string; pages: number[]; reviewed: boolean } | null;
  state: "MISSING" | "EXPIRED" | "EXPIRING_SOON" | "OK";
};

export type CourierSummary = {
  userId: string; name: string | null; phone: string | null; status: CourierFileStatus;
  submittedAt: string | null; updatedAt: string; toReview: boolean; missing: number;
  ratingAverage: number | null; ratingCount: number; country: string | null;
};

export type CourierDetail = {
  userId: string; firstName: string | null; lastName: string | null; email: string | null; phone: string | null;
  status: CourierFileStatus; reason: string | null; submittedAt: string | null; reviewedAt: string | null; createdAt: string;
  documents: DocRequirement[]; warnings: string[]; complete: boolean; canWork: boolean;
  ratingAverage: number | null; ratingCount: number; rideDocuments: DocRequirement[]; country: string | null;
};

export type Country = { code: string; name: string };
/** Pays où l'on peut s'inscrire (décision 90). */
export type CountrySetting = { code: string; name: string; allowed: boolean };

export type TeamMember = { id: string; name: string | null; login: string | null; phone: string | null; email: string | null; roles: string[] };

// ---- Course : trajets et location (décision 83) ----

export type RideCategory = "MOTO" | "CAR";
export type RideTariff = { category: RideCategory; active: boolean; baseXaf: number | null; perKmXaf: number | null; minimumXaf: number | null };
export type RideSetup = { ridesOpen: boolean; rentalsOpen: boolean; driversOpen: boolean; eat: "OPEN" | "SOON" | "HIDDEN"; driverSharePercent: number | null; tariffs: RideTariff[] };

export type RideDriver = {
  userId: string; name: string | null; phone: string | null; category: RideCategory; vehicle: string; color: string; plate: string;
  status: "PENDING" | "APPROVED" | "REFUSED" | "SUSPENDED"; reason: string | null; submittedAt: string;
  documentsReady: boolean; documentsReviewed: boolean; plateUsedTwice: boolean;
};

export type StaffRide = {
  id: string; reference: string; category: RideCategory;
  status: "REQUESTED" | "ACCEPTED" | "ARRIVED" | "ONGOING" | "COMPLETED" | "CANCELLED" | "NO_DRIVER";
  pickupAddress: string; dropoffAddress: string; distanceMeters: number; priceXaf: number; driverEarningXaf: number;
  clientName: string | null; clientPhone: string; driverName: string | null; driverPhone: string | null; plate: string | null;
  cancelledBy: string | null; cancelReason: string | null; stars: number | null; ratingComment: string | null; createdAt: string;
};

export type PhotoKind = "VEHICLE" | "REGISTRATION" | "OWNER_ID";
export type RentalVehicle = {
  id: string; name: string; description: string | null; city: string; seats: number | null; category: string | null; year: number | null;
  transmission: string | null; airConditioning: boolean | null; plate: string | null; units: number;
  driverOption: "OPTIONAL" | "REQUIRED" | "NEVER"; hourPriceXaf: number | null; dayPriceXaf: number | null; monthPriceXaf: number | null;
  driverHourXaf: number | null; driverDayXaf: number | null; driverMonthXaf: number | null;
  availableFrom: string | null; availableTo: string | null; status: "DRAFT" | "PENDING" | "APPROVED" | "REFUSED"; reason: string | null;
  active: boolean; photos: PhotoKind[]; missingPhotos: PhotoKind[]; ownerId: string | null; ownerName: string | null; ownerPhone: string | null;
};

export type StaffRental = {
  rental: {
    id: string; reference: string; vehicleId: string | null; vehicleName: string | null; unit: "HOUR" | "DAY" | "MONTH"; quantity: number;
    startAt: string; endAt: string; withDriver: boolean; drivenBy: { name: string; permit: string | null; phone: string | null } | null;
    pickupAddress: string; note: string | null; estimateXaf: number | null;
    status: "REQUESTED" | "PROPOSED" | "ACCEPTED" | "COMPLETED" | "DECLINED" | "CANCELLED";
    priceXaf: number | null; depositXaf: number | null; conditions: string | null; reason: string | null; createdAt: string;
  };
  clientName: string | null; clientPhone: string; ownerName: string | null; ownerPhone: string | null;
};

// ---- API publique : clés et notifications automatiques (décision 78) ----

export type ApiKeyInfo = {
  id: string; name: string; prefix: string; createdAt: string;
  lastUsedAt: string | null; revokedAt: string | null; revokedReason: string | null;
};

export type CreatedApiKey = { key: string; details: ApiKeyInfo };

export type StaffApiKey = ApiKeyInfo & {
  ownerId: string; ownerName: string | null; ownerPhone: string | null; ownerEmail: string | null;
};

export type WebhookEndpoint = { url: string; enabled: boolean; secret: string; updatedAt: string };

export type WebhookCall = {
  id: number; eventType: string; deliveryId: string | null; status: "PENDING" | "SENT" | "FAILED";
  attempts: number; lastStatusCode: number | null; lastError: string | null;
  createdAt: string; sentAt: string | null; nextAttemptAt: string | null;
};

// ---- Eat : restaurants et commandes de repas (décision 89) ----

export type Dish = { id: string; section: string; name: string; description: string | null; priceXaf: number; available: boolean; photo: string | null };

export type Restaurant = {
  id: string; ownerId: string; name: string; cuisine: string | null; description: string | null; phone: string; country: string; lat: number; lng: number;
  address: string; landmark: string | null; prepMinutes: number; status: "DRAFT" | "PENDING" | "APPROVED" | "REFUSED"; reason: string | null;
  commissionPercent: number | null; accepting: boolean; open: boolean; photo: string | null; rating: number | null; ratingCount: number; dishes: Dish[];
};

export type FoodStatus = "SENT" | "ACCEPTED" | "READY" | "ON_THE_WAY" | "DELIVERED" | "REFUSED" | "MISSED" | "CANCELLED" | "NOT_DELIVERED";

export type KitchenOrder = {
  id: string; reference: string; status: FoodStatus; lines: { name: string; quantity: number; priceXaf: number; note: string | null }[];
  note: string | null; clientName: string; clientPhone: string | null; mealsXaf: number; commissionXaf: number; payoutXaf: number;
  deliveryStep: "NONE" | "SEARCHING" | "ASSIGNED" | "ON_THE_WAY" | "FAILED"; courier: { name: string; phone: string | null } | null;
  endedBy: "CLIENT" | "RESTAURANT" | "STAFF" | null; reason: string | null; stars: number | null; ratingComment: string | null;
  createdAt: string; answerBy: string; readyAt: string | null; endedAt: string | null;
};

/** `stamp` : à renvoyer pour attendre la suite ; `now` : heure du serveur. */
export type KitchenLive = { stamp: string; now: string; accepting: boolean; open: boolean; orders: KitchenOrder[] };

export type StaffFoodOrder = {
  order: KitchenOrder; restaurantName: string; restaurantPhone: string; dropoffAddress: string; deliveryFeeXaf: number; totalXaf: number;
  deliveryId: string | null; deliveryReference: string | null; courierLate: boolean;
};

export type FoodAmounts = { restaurantId: string; name: string; phone: string; orders: number; mealsXaf: number; commissionXaf: number; payoutXaf: number };
