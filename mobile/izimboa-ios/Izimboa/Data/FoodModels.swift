import Foundation

/// Manger (décision 89) : restaurants, carte et commandes suivies en direct.

/// testing : fermé au public, ouvert à l'équipe Izimboa pour les essais.
struct FoodConfig: Codable, Equatable { var open: Bool; var testing: Bool }

struct Restaurant: Codable, Identifiable, Equatable {
    var id: String
    var name: String
    var cuisine: String?
    var description: String?
    var address: String
    var open: Bool
    var prepMinutes: Int
    var photo: String?
    var rating: Double?
    var ratingCount: Int
    var distanceMeters: Int?
    var deliveryFeeXaf: Int64?

    /// « Camerounaise · ★ 4,6 (32) »
    var about: String {
        [cuisine, rating.map { "★ \(km($0)) (\(ratingCount))" }].compactMap { $0 }.joined(separator: " · ")
    }
    var delivery: String {
        [deliveryFeeXaf.map { "Livraison \(fcfa($0))" }, distanceMeters.map(distanceText), "prêt en \(prepMinutes) min"].compactMap { $0 }.joined(separator: " · ")
    }
}

struct Dish: Codable, Identifiable, Equatable {
    var id: String
    var section: String
    var name: String
    var description: String?
    var priceXaf: Int64
    var available: Bool
    var photo: String?
}

struct RestaurantMenu: Codable, Equatable {
    var restaurant: Restaurant
    var dishes: [Dish]

    /// Rubriques dans l'ordre de la carte.
    var sections: [String] { dishes.reduce(into: [String]()) { if !$0.contains($1.section) { $0.append($1.section) } } }
}

/// Ce que le client a choisi dans un restaurant : plat, quantité.
struct Basket: Equatable {
    var menu: RestaurantMenu
    var quantities: [String: Int] = [:]
    /// Une seule commande même si l'on appuie deux fois ou si le réseau coupe ; un panier modifié est une autre commande.
    var key = UUID().uuidString

    struct Line: Identifiable { var dish: Dish; var quantity: Int; var id: String { dish.id } }
    var lines: [Line] {
        menu.dishes.compactMap { d in
            let n = quantities[d.id] ?? 0
            return n > 0 && d.available ? Line(dish: d, quantity: n) : nil
        }
    }
    var count: Int { lines.reduce(0) { $0 + $1.quantity } }
    var mealsXaf: Int64 { lines.reduce(0) { $0 + $1.dish.priceXaf * Int64($1.quantity) } }
    var totalXaf: Int64? { menu.restaurant.deliveryFeeXaf.map { mealsXaf + $0 } }

    mutating func set(_ dishId: String, _ quantity: Int) {
        quantities[dishId] = min(max(quantity, 0), 20)
        key = UUID().uuidString
    }
}

struct OrderItem: Codable { var dishId: String; var quantity: Int }

struct NewFoodOrder: Codable {
    var restaurantId: String
    var items: [OrderItem]
    var dropoff: LatLng
    var dropoffAddress: String
    var dropoffLandmark: String?
    var note: String?
    var name: String?
    var phone: String?
    var expectedTotalXaf: Int64
}

struct OrderPlace: Codable, Equatable { var name: String; var phone: String?; var lat: Double; var lng: Double; var address: String }
struct OrderLine: Codable, Equatable { var name: String; var quantity: Int; var priceXaf: Int64 }
struct OrderCourier: Codable, Equatable { var name: String?; var phone: String? }
struct OrderDropoff: Codable, Equatable { var lat: Double; var lng: Double; var address: String; var landmark: String? }

struct FoodOrder: Codable, Identifiable, Equatable {
    var id: String
    var reference: String
    var version: Int64
    var status: String
    var restaurant: OrderPlace
    var lines: [OrderLine]
    var mealsXaf: Int64
    var deliveryFeeXaf: Int64
    var totalXaf: Int64
    var dropoff: OrderDropoff
    var note: String?
    var deliveryStep: String
    var courier: OrderCourier?
    var handoverCode: String?
    var canCancel: Bool
    var endedBy: String?
    var reason: String?
    var stars: Int?
    var createdAt: String?
    var readyAt: String?

    var active: Bool { ["SENT", "ACCEPTED", "READY", "ON_THE_WAY"].contains(status) }
    var failed: Bool { !active && status != "DELIVERED" }
    var label: String {
        switch status {
        case "SENT": return "Le restaurant va répondre"
        case "ACCEPTED": return "En préparation"
        case "READY": return "Votre repas est prêt"
        case "ON_THE_WAY": return deliveryStep == "FAILED" ? "Le livreur ne vous trouve pas" : "En route vers vous"
        case "DELIVERED": return "Livré, bon appétit"
        case "REFUSED": return "Refusée par le restaurant"
        case "MISSED": return "Le restaurant n'a pas répondu"
        case "NOT_DELIVERED": return "Non livrée"
        default: return endedBy == "CLIENT" ? "Annulée" : endedBy == "RESTAURANT" ? "Annulée par le restaurant" : "Annulée par Izimboa"
        }
    }
    /// Ce qui se passe maintenant, en une phrase.
    var explanation: String? {
        switch status {
        case "SENT": return "\(restaurant.name) a reçu votre commande et a 5 minutes pour répondre."
        case "ACCEPTED":
            let courier = deliveryStep == "SEARCHING" ? " Nous cherchons un livreur." : deliveryStep == "ASSIGNED" ? " Le livreur va au restaurant." : ""
            return "Prêt vers \(formatTime(readyAt))." + courier
        case "READY": return deliveryStep == "ASSIGNED" ? "Le livreur vient le chercher au restaurant." : "Nous cherchons un livreur près du restaurant."
        case "ON_THE_WAY": return deliveryStep == "FAILED" ? "Appelez-le : il a votre repas." : nil
        case "DELIVERED": return nil
        case "MISSED": return "Rien n'est à payer. Essayez un autre restaurant."
        default: return [reason, "Rien n'est à payer."].compactMap { $0 }.joined(separator: " · ")
        }
    }
}
