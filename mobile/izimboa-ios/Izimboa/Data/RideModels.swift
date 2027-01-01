import UIKit

/// Course (décision 83) : trajets immédiats et location de véhicules. C'est le serveur qui ouvre ou ferme chaque service.
struct RideConfig: Codable, Equatable {
    var ridesOpen: Bool
    var rentalsOpen: Bool
    var testing: Bool?
    /// Manger : OPEN, SOON (« Bientôt » sur l'accueil) ou HIDDEN (masqué, comme toute autre valeur).
    var eat: String?
    var open: Bool { ridesOpen || rentalsOpen }
}

// ---- Trajets ----

struct RideQuoteBody: Codable { var pickup: LatLng; var dropoff: LatLng }

struct RideOption: Codable, Equatable { var category: String; var priceXaf: Int64 }

struct RideQuote: Codable, Equatable { var distanceMeters: Int; var options: [RideOption] }

struct NewRide: Codable {
    var category: String
    var pickup: LatLng
    var pickupAddress: String
    var dropoff: LatLng
    var dropoffAddress: String
    var note: String?
    var name: String?
    var phone: String?
    var expectedPriceXaf: Int64
}

struct RidePlace: Codable, Equatable {
    var lat: Double
    var lng: Double
    var address: String
    var at: LatLng { LatLng(lat: lat, lng: lng) }
}

struct RideDriver: Codable, Equatable {
    var name: String?
    var phone: String?
    var vehicle: String?
    var color: String?
    var plate: String?
    var rating: Double?
}

struct Ride: Codable, Identifiable, Equatable {
    var id: String
    var reference: String
    var category: String
    var status: String
    var pickup: RidePlace
    var dropoff: RidePlace
    var note: String?
    var distanceMeters: Int
    var priceXaf: Int64
    var startCode: String?
    var driver: RideDriver?
    var canCancel: Bool?
    var cancelledBy: String?
    var cancelReason: String?
    var stars: Int?
    var createdAt: String?

    var active: Bool { ["REQUESTED", "ACCEPTED", "ARRIVED", "ONGOING"].contains(status) }
    var label: String {
        switch status {
        case "REQUESTED": return "Recherche d'un chauffeur"
        case "ACCEPTED": return "Votre chauffeur arrive"
        case "ARRIVED": return "Votre chauffeur est là"
        case "ONGOING": return "En route"
        case "COMPLETED": return "Trajet terminé"
        case "NO_DRIVER": return "Aucun chauffeur disponible"
        default: return cancelledBy == "DRIVER" ? "Annulé par le chauffeur" : "Annulé"
        }
    }
}

struct RatingBody: Codable { var stars: Int; var comment: String? }

func categoryName(_ category: String) -> String { category == "MOTO" ? "Moto" : "Voiture" }
/// Le dessin de moto n'existe pas sur les anciens iOS.
func categoryIcon(_ category: String) -> String { category == "MOTO" ? (UIImage(systemName: "motorcycle") != nil ? "motorcycle" : "bicycle") : "car.fill" }

/// « 6,2 km » ou « 450 m ».
func distanceText(_ meters: Int) -> String { meters < 1000 ? "\(meters) m" : "\(km(Double(meters) / 1000)) km" }

// ---- Location ----

enum RentalUnit: String, Codable, CaseIterable, Hashable {
    case hour = "HOUR", day = "DAY", month = "MONTH"

    var one: String { self == .hour ? "heure" : self == .day ? "jour" : "mois" }
    var max: Int { self == .hour ? 72 : self == .day ? 90 : 12 }
    var title: String { self == .hour ? "À l'heure" : self == .day ? "Au jour" : "Au mois" }
    func duration(_ n: Int) -> String { "\(n) \(n > 1 && self != .month ? one + "s" : one)" }
}

/// Quand et pour combien de temps : choisi une fois, gardé du catalogue jusqu'à la demande.
struct RentalPeriod: Equatable {
    var unit = RentalUnit.day
    var quantity = 1
    var start: Date = RentalPeriod.tomorrowMorning

    var startAt: String { ISO8601DateFormatter().string(from: start) }
    var past: Bool { start < Date().addingTimeInterval(-50 * 60) }

    static var tomorrowMorning: Date {
        let c = doualaCalendar
        let tomorrow = c.date(byAdding: .day, value: 1, to: c.startOfDay(for: Date())) ?? Date()
        return c.date(byAdding: .hour, value: 8, to: tomorrow) ?? tomorrow
    }
}

/// driverOption : OPTIONAL (au choix du client), REQUIRED (toujours avec chauffeur), NEVER (sans chauffeur).
struct RentalCar: Codable, Identifiable, Hashable {
    var id: String
    var name: String
    var description: String?
    var city: String
    var seats: Int?
    var category: String?
    var year: Int?
    var transmission: String?
    var airConditioning: Bool?
    var driverOption: String
    var hourPriceXaf: Int64?
    var dayPriceXaf: Int64?
    var monthPriceXaf: Int64?
    var driverHourXaf: Int64?
    var driverDayXaf: Int64?
    var driverMonthXaf: Int64?
    var availableFrom: String?
    var availableTo: String?
    var hasPhoto: Bool

    func price(_ u: RentalUnit) -> Int64? { u == .hour ? hourPriceXaf : u == .day ? dayPriceXaf : monthPriceXaf }
    func driverPrice(_ u: RentalUnit) -> Int64? { u == .hour ? driverHourXaf : u == .day ? driverDayXaf : driverMonthXaf }

    /// Estimation ; nil = sur devis (un prix manque). Izimboa confirme toujours le prix avant l'accord du client.
    func estimate(_ u: RentalUnit, _ quantity: Int, withDriver: Bool) -> Int64? {
        guard let car = price(u) else { return nil }
        if !withDriver { return car * Int64(quantity) }
        guard let driver = driverPrice(u) else { return nil }
        return (car + driver) * Int64(quantity)
    }

    /// « Berline · 5 places · Automatique · Climatisée ».
    var features: String {
        var parts: [String] = []
        if let c = CarTypes.name(category, in: CarTypes.categories) { parts.append(c) }
        if let seats { parts.append("\(seats) places") }
        if let t = CarTypes.name(transmission, in: CarTypes.transmissions) { parts.append(t) }
        if airConditioning == true { parts.append("Climatisée") }
        if let year { parts.append(String(year)) }
        return parts.joined(separator: " · ")
    }
}

/// Choix proposés, avec la valeur envoyée au serveur.
struct Choice: Identifiable, Hashable {
    var value: String?
    var title: String
    var id: String { title }
}

enum CarTypes {
    static let categories = [Choice(value: "citadine", title: "Citadine"), Choice(value: "berline", title: "Berline"), Choice(value: "suv", title: "SUV / 4x4"),
                             Choice(value: "pickup", title: "Pick-up"), Choice(value: "van", title: "Van / minibus")]
    static let transmissions = [Choice(value: "manual", title: "Manuelle"), Choice(value: "automatic", title: "Automatique")]
    static let driverOptions = [Choice(value: "OPTIONAL", title: "Au choix"), Choice(value: "REQUIRED", title: "Avec chauffeur"), Choice(value: "NEVER", title: "Sans chauffeur")]
    static let cities = [Choice(value: "Douala", title: "Douala"), Choice(value: "Yaoundé", title: "Yaoundé")]

    static func name(_ value: String?, in choices: [Choice]) -> String? { choices.first { $0.value == value && value != nil }?.title }
}

struct NewRental: Codable {
    var vehicleId: String?
    var unit: String
    var quantity: Int
    var startAt: String
    var withDriver: Bool
    var driverName: String?
    var driverPermit: String?
    var pickupAddress: String
    var note: String?
    var name: String?
    var phone: String?
}

struct DrivenBy: Codable, Equatable { var name: String; var permit: String?; var phone: String? }

struct Rental: Codable, Identifiable, Equatable {
    var id: String
    var reference: String
    var vehicleId: String?
    var vehicleName: String?
    var unit: String
    var quantity: Int
    var startAt: String
    var endAt: String
    var withDriver: Bool
    var drivenBy: DrivenBy?
    var pickupAddress: String?
    var note: String?
    var estimateXaf: Int64?
    var status: String
    var priceXaf: Int64?
    var depositXaf: Int64?
    var conditions: String?
    var reason: String?
    var createdAt: String?

    var label: String {
        switch status {
        case "REQUESTED": return "Demande envoyée"
        case "PROPOSED": return "Offre à accepter"
        case "ACCEPTED": return "Location confirmée"
        case "COMPLETED": return "Terminée"
        case "DECLINED": return "Refusée"
        default: return "Annulée"
        }
    }
    var duration: String { RentalUnit(rawValue: unit)?.duration(quantity) ?? "\(quantity)" }
}

// ---- Proposer sa voiture ----

struct CarBody: Codable {
    var name: String
    var description: String?
    var city: String
    var seats: Int?
    var category: String?
    var year: Int?
    var transmission: String?
    var airConditioning: Bool
    var plate: String
    var driverOption: String
    var hourPriceXaf: Int64?
    var dayPriceXaf: Int64?
    var monthPriceXaf: Int64?
    var driverHourXaf: Int64?
    var driverDayXaf: Int64?
    var driverMonthXaf: Int64?
    var availableFrom: String
    var availableTo: String
    var active: Bool
    var ownerName: String?
    var ownerPhone: String?
}

/// status : DRAFT (photos à ajouter), PENDING (vérification), APPROVED (dans le catalogue), REFUSED (à corriger).
struct OwnedCar: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var description: String?
    var city: String
    var seats: Int?
    var category: String?
    var year: Int?
    var transmission: String?
    var airConditioning: Bool?
    var plate: String?
    var driverOption: String
    var hourPriceXaf: Int64?
    var dayPriceXaf: Int64?
    var monthPriceXaf: Int64?
    var driverHourXaf: Int64?
    var driverDayXaf: Int64?
    var driverMonthXaf: Int64?
    var availableFrom: String?
    var availableTo: String?
    var status: String
    var reason: String?
    var active: Bool
    var photos: [String]
    var missingPhotos: [String]
    var ownerName: String?
    var ownerPhone: String?

    var label: String {
        switch status {
        case "DRAFT": return "À compléter"
        case "PENDING": return "En vérification"
        case "REFUSED": return "À corriger"
        default: return active ? "En ligne" : "En pause"
        }
    }
}
