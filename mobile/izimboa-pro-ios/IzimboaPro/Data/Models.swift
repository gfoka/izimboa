import Foundation

/// Formats de l'API (api.izimboa.com), limités à ce dont l'application des livreurs et chauffeurs a besoin.

struct CourierStatus: Codable { var online: Bool }

struct OfferDelivery: Codable, Equatable {
    var id: String
    var reference: String
    var express: Bool
    var pickupLat: Double
    var pickupLng: Double
    var pickupAddress: String
    var pickupLandmark: String?
    var dropoffAddress: String
    var dropoffLandmark: String?
    var distanceMeters: Int
    var codAmount: Int64
}

struct Offer: Codable, Equatable {
    var offerId: String
    var secondsLeft: Int
    var distanceToPickupMeters: Int
    var courierEarning: Int64
    var delivery: OfferDelivery
}

struct Accepted: Codable { var deliveryId: String }

struct DeliverySummary: Codable { var id: String; var status: Status }

struct Stop: Codable, Equatable {
    var lat: Double
    var lng: Double
    var address: String
    var landmark: String?
}

struct Pricing: Codable, Equatable { var codAmount: Int64 }

struct Delivery: Codable, Equatable {
    var id: String
    var reference: String
    var status: Status
    var pickup: Stop
    var pickupPhone: String
    var dropoff: Stop
    var recipientName: String
    var recipientPhone: String
    var packageDescription: String?
    var express: Bool
    var pricing: Pricing
    var deliveryAttempts: Int?

    var attempts: Int { deliveryAttempts ?? 0 }
}

struct PointBody: Codable, Equatable {
    var lat: Double
    var lng: Double
    var accuracy: Double?
    var speed: Double?
    var heading: Double?
    var recordedAt: String

    init(lat: Double, lng: Double, accuracy: Double? = nil, speed: Double? = nil, heading: Double? = nil, recordedAt: String) {
        self.lat = lat; self.lng = lng; self.accuracy = accuracy; self.speed = speed; self.heading = heading; self.recordedAt = recordedAt
    }

    init(_ f: Fix) {
        self.init(lat: f.lat, lng: f.lng, accuracy: f.accuracy, speed: f.speed, heading: f.heading, recordedAt: isoInstant(f.at))
    }
}

struct PositionsBody: Encodable { var points: [PointBody] }
struct OnlineBody: Encodable { var position: PointBody? }

/// occurredAt : heure réelle de l'action (elle peut partir plus tard, après une coupure réseau).
struct StepBody: Codable, Equatable {
    var code: String?
    var reason: String?
    var lat: Double?
    var lng: Double?
    var occurredAt: String?
}

// ---- Dossier du livreur (décision 74) ----

struct DocPage: Codable, Equatable, Identifiable { var id: Int; var name: String; var camera: String }

struct DocType: Codable, Equatable {
    var id: Int
    var code: String
    var name: String
    var help: String?
    var mandatory: Bool
    /// NONE, OPTIONAL, REQUIRED.
    var numberRequirement: String
    var expiryRequired: Bool
    var pages: [DocPage]
}

struct DocSubmitted: Codable, Equatable { var id: String; var number: String?; var expiresOn: String? }

/// state : MISSING, EXPIRED, EXPIRING_SOON, OK.
struct DocRequirement: Codable, Equatable, Identifiable {
    var type: DocType
    var submitted: DocSubmitted?
    var state: String
    var id: String { type.code }

    /// Ligne du dossier : texte et « fait ou pas ».
    var summary: (text: String, done: Bool) {
        switch state {
        case "OK": return ("Fourni", true)
        case "EXPIRING_SOON": return ("Expire bientôt : renouvelez-le", true)
        case "EXPIRED": return ("Expiré : à renouveler", false)
        default: return (type.mandatory ? "À fournir" : "Facultatif", false)
        }
    }
}

/// status : DRAFT, PENDING, ACTIVE, REJECTED, SUSPENDED.
struct MyFile: Codable, Equatable {
    var status: String
    var reason: String?
    var firstName: String?
    var lastName: String?
    var email: String?
    var documents: [DocRequirement]
    var complete: Bool
    var canWork: Bool
    var deadline: String?
    var country: String? = nil
    /// Pays que la personne peut choisir, autorisés par l'administration (décision 90).
    var countries: [Country]? = nil

    var hasName: Bool { !(firstName ?? "").isBlank && !(lastName ?? "").isBlank }
}

/// `code` : « CM ».
struct Country: Codable, Equatable {
    var code: String
    var name: String

    /// Drapeau et nom : « 🇨🇲 Cameroun ».
    var label: String { String(String.UnicodeScalarView(code.unicodeScalars.compactMap { UnicodeScalar(127_397 + $0.value) })) + " " + name }
}

struct ProfileBody: Encodable { var firstName: String; var lastName: String; var email: String?; var country: String? }

/// Un document à envoyer : ses photos par page (JPEG réduits).
struct DocUpload { var code: String; var number: String?; var expiresOn: String?; var pages: [Int: Data] }

// ---- Passagers (décision 83) ----

struct RidePlace: Codable, Equatable { var lat: Double; var lng: Double; var address: String }

struct RideOffer: Codable, Equatable {
    var offerId: String
    var secondsLeft: Int
    var distanceToPickupMeters: Int
    var category: String
    var pickup: RidePlace
    var dropoff: RidePlace
    var note: String?
    var distanceMeters: Int
    var driverEarningXaf: Int64
}

/// status : ACCEPTED (en approche), ARRIVED (au point de départ), ONGOING (en route), COMPLETED, CANCELLED.
struct Ride: Codable, Equatable {
    var id: String
    var reference: String
    var category: String
    var status: String
    var pickup: RidePlace
    var dropoff: RidePlace
    var note: String?
    var priceXaf: Int64
    var driverEarningXaf: Int64
    var clientName: String?
    var clientPhone: String?

    var active: Bool { ["ACCEPTED", "ARRIVED", "ONGOING"].contains(status) }
}

struct RideStartBody: Encodable { var code: String }
struct RideCancelBody: Encodable { var clientAbsent: Bool }

/// status : NONE (pas encore demandé), PENDING, APPROVED, REFUSED, SUSPENDED.
struct DriverProfile: Codable, Equatable {
    var available: Bool
    var status: String
    var reason: String?
    var category: String?
    var vehicle: String?
    var color: String?
    var plate: String?
    var documentsReady: Bool
    var canDrive: Bool
}

struct DriverBody: Encodable { var category: String; var vehicle: String; var color: String; var plate: String }

/// Documents demandés en plus à un chauffeur : permis, carte grise, assurance, photos du véhicule.
struct DriverDocuments: Codable { var documents: [DocRequirement] }

/// Rapport technique (démarrage, plantage), sans donnée personnelle.
struct Report: Encodable {
    var kind: String
    var app = "pro-ios"
    var version: String
    var device: String
    var providers: String?
    var locationEnabled: Bool?
    var stack: String?
}

extension String {
    var isBlank: Bool { allSatisfy(\.isWhitespace) }
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
}
