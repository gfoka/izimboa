import Foundation

/// Formats de l'API Izimboa Delivery (mêmes champs que l'espace vendeur web et l'application Android).

struct LatLng: Codable, Equatable {
    var lat: Double
    var lng: Double
}

struct Place: Codable, Identifiable, Equatable {
    var name: String
    var detail: String = ""
    var lat: Double
    var lng: Double
    var id: String { "\(name)|\(lat)|\(lng)" }

    enum CodingKeys: String, CodingKey { case name, detail, lat, lng }
    init(name: String, detail: String = "", lat: Double, lng: Double) {
        self.name = name; self.detail = detail; self.lat = lat; self.lng = lng
    }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        name = try c.decode(String.self, forKey: .name)
        detail = try c.decodeIfPresent(String.self, forKey: .detail) ?? ""
        lat = try c.decode(Double.self, forKey: .lat)
        lng = try c.decode(Double.self, forKey: .lng)
    }
}

struct Quote: Codable, Equatable {
    var currency: String? = "XAF"
    var distanceKm: Double? = 0
    var onRequest: Bool? = false
    var basePrice: Int64? = 0
    var expressSurcharge: Int64? = 0
    var codCommission: Int64? = 0
    var total: Int64? = 0
}

struct QuoteBody: Codable {
    var pickup: LatLng
    var dropoff: LatLng
    var express: Bool
    var codAmount: Int64
}

struct NewDelivery: Codable {
    var pickup: LatLng
    var pickupAddress: String
    var pickupLandmark: String?
    var pickupPhone: String
    var dropoff: LatLng
    var dropoffAddress: String
    var dropoffLandmark: String?
    var recipientName: String
    var recipientPhone: String
    var packageDescription: String?
    var express: Bool = false
    var codAmount: Int64 = 0
    var dropoffByClient: Bool = false
}

struct Stop: Codable, Equatable {
    var lat: Double
    var lng: Double
    var address: String?
    var landmark: String?
}

struct Pricing: Codable, Equatable {
    var currency: String? = "XAF"
    var basePrice: Int64? = 0
    var expressSurcharge: Int64? = 0
    var codAmount: Int64? = 0
    var codCommission: Int64? = 0
    var totalFee: Int64? = 0
    var feePayment: String?
    var returnFee: Int64?
    var sellerPayout: Int64? = 0
}

struct Event: Codable, Equatable {
    var status: String
    var at: String
    var note: String?
}

struct Delivery: Codable, Identifiable, Equatable {
    var id: String
    var reference: String
    var status: String
    var trackingUrl: String?
    var pickup: Stop
    var pickupPhone: String?
    var dropoff: Stop
    var recipientName: String?
    var recipientPhone: String?
    var packageDescription: String?
    var express: Bool? = false
    var distanceKm: Double?
    var pricing: Pricing? = Pricing()
    var handoverCode: String?
    var courierId: String?
    var createdAt: String?
    var timeline: [Event]? = []
    var dropoffState: String?

    var price: Pricing { pricing ?? Pricing() }
}

struct DeliverySummary: Codable, Identifiable, Equatable {
    var id: String
    var reference: String
    var status: String
    var dropoffAddress: String?
    var recipientName: String?
    var express: Bool? = false
    var codAmount: Int64? = 0
    var totalFee: Int64? = 0
    var createdAt: String?
}

struct LivePosition: Codable, Equatable {
    var lat: Double
    var lng: Double
    var accuracyMeters: Double?
    var at: String?
}

struct ReasonBody: Codable { var reason: String }
struct ResolveBody: Codable { var text: String }

/// Étapes d'une livraison, avec le libellé montré à l'expéditeur.
enum Statuses {
    static let label: [String: String] = [
        "CREATED": "Recherche d'un livreur",
        "ASSIGNED": "Livreur en route vers le colis",
        "PICKED_UP": "Colis ramassé",
        "IN_TRANSIT": "En route vers le destinataire",
        "DELIVERED": "Livré",
        "FAILED": "Remise impossible",
        "RETURNED": "Retourné",
        "CANCELLED": "Annulée",
    ]
    /// Libellés courts pour les étiquettes des listes.
    static let short: [String: String] = [
        "CREATED": "Recherche", "ASSIGNED": "Livreur trouvé", "PICKED_UP": "Ramassé", "IN_TRANSIT": "En route",
        "DELIVERED": "Livré", "FAILED": "Échec", "RETURNED": "Retourné", "CANCELLED": "Annulée",
    ]
    static let progress = ["CREATED", "ASSIGNED", "PICKED_UP", "IN_TRANSIT", "DELIVERED"]
    static let final: Set<String> = ["DELIVERED", "RETURNED", "CANCELLED"]
    static let moving: Set<String> = ["ASSIGNED", "PICKED_UP", "IN_TRANSIT"]
    /// L'expéditeur peut encore annuler (gratuitement) tant que le colis n'est pas ramassé.
    static let cancellable: Set<String> = ["CREATED", "ASSIGNED"]

    static func of(_ status: String) -> String { label[status] ?? status }
}
