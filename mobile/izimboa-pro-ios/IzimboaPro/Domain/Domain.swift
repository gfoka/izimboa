import Foundation

/// Logique pure, identique à l'application Android : testée sans téléphone.

enum Status: String, Codable {
    case created = "CREATED", assigned = "ASSIGNED", pickedUp = "PICKED_UP", inTransit = "IN_TRANSIT"
    case delivered = "DELIVERED", failed = "FAILED", returned = "RETURNED", cancelled = "CANCELLED"

    var isActive: Bool { self == .assigned || self == .pickedUp || self == .inTransit || self == .failed }
    /// Vers où le livreur roule : le vendeur avant le ramassage, le destinataire ensuite.
    var headingToPickup: Bool { self == .assigned }

    var nextAction: NextAction {
        switch self {
        case .assigned: return .pickUp
        case .pickedUp: return .depart
        case .inTransit: return .enterCode
        case .failed: return .afterFailure
        default: return .none
        }
    }
}

/// L'unique action principale proposée au livreur à chaque étape (« une seule action à la fois »).
enum NextAction: String {
    case pickUp = "J'AI RAMASSÉ LE COLIS"
    case depart = "JE PARS LIVRER"
    case enterCode = "ARRIVÉ : SAISIR LE CODE"
    case afterFailure = "NOUVELLE TENTATIVE"
    case none = ""
}

/// Motifs d'échec proposés en gros boutons (pas de saisie au guidon).
let failureReasons = [
    "Destinataire absent",
    "Destinataire injoignable",
    "Refuse le colis",
    "Adresse introuvable",
    "Pas l'argent pour payer",
]

/// 12775 → « 12 775 FCFA » (espaces insécables : un montant n'est jamais coupé en deux lignes).
func fcfa(_ amount: Int64) -> String {
    let f = NumberFormatter()
    f.locale = Locale(identifier: "fr_FR")
    f.numberStyle = .decimal
    f.maximumFractionDigits = 0
    let s = f.string(from: NSNumber(value: amount)) ?? "\(amount)"
    return s.replacingOccurrences(of: "\u{202F}", with: "\u{00A0}") + "\u{00A0}FCFA"
}

/// 1450 m → « 1,5 km » ; 600 m → « 600 m ».
func distanceText(_ meters: Int) -> String {
    if meters < 1000 { return "\(meters)\u{00A0}m" }
    let tenths = (meters + 50) / 100
    return "\(tenths / 10),\(tenths % 10)\u{00A0}km"
}

/// « +237 699 12 34 56 » → « 237699123456 » pour les liens wa.me.
func digits(_ phone: String) -> String { phone.filter { $0.isASCII && $0.isNumber } }

/// « +237699123456 » → « +237 6 99 12 34 56 » ; autres pays : inchangé.
func formatPhone(_ e164: String) -> String {
    guard e164.hasPrefix("+237"), e164.count == 13 else { return e164 }
    let d = Array(e164.dropFirst(4)).map(String.init)
    return "+237 \(d[0]) \(d[1])\(d[2]) \(d[3])\(d[4]) \(d[5])\(d[6]) \(d[7])\(d[8])"
}

/// Heure échangée avec le serveur (« 2026-12-29T02:10:02.000Z »).
func isoInstant(_ date: Date) -> String {
    let f = ISO8601DateFormatter()
    f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
    return f.string(from: date)
}

private func dayFormatter(_ pattern: String) -> DateFormatter {
    let f = DateFormatter()
    f.calendar = Calendar(identifier: .gregorian)
    f.locale = Locale(identifier: "en_US_POSIX")
    f.timeZone = TimeZone(identifier: "Africa/Douala")
    f.dateFormat = pattern
    return f
}

func isoDay(_ d: Date) -> String { dayFormatter("yyyy-MM-dd").string(from: d) }
func parseDay(_ iso: String?) -> Date? { iso.flatMap { dayFormatter("yyyy-MM-dd").date(from: $0) } }
/// « 2027-01-04 » → « 04/01/2027 ».
func frenchDay(_ iso: String) -> String { parseDay(iso).map { dayFormatter("dd/MM/yyyy").string(from: $0) } ?? iso }

/// Secondes restantes pour répondre à une course.
func remaining(_ secondsLeft: Int, since: Date, now: Date = Date()) -> Int {
    max(0, secondsLeft - Int(now.timeIntervalSince(since)))
}

/// Une position du téléphone, indépendante de Core Location.
struct Fix: Equatable {
    var lat: Double
    var lng: Double
    var accuracy: Double?
    var speed: Double?
    var heading: Double?
    var at: Date

    func distance(to o: Fix) -> Double {
        let r = 6_371_000.0, p = Double.pi / 180
        let a = pow(sin((o.lat - lat) * p / 2), 2) + cos(lat * p) * cos(o.lat * p) * pow(sin((o.lng - lng) * p / 2), 2)
        return 2 * r * asin(min(1, sqrt(a)))
    }
}

/**
 Choix des positions à garder (décision 63) : en course, une tous les 15 m ; en attente, une par minute, ou toutes les
 30 s si le livreur a bougé de 50 m. iOS exige de recevoir toutes les positions pour laisser l'application travailler
 écran éteint (depuis iOS 16.4) : le tri se fait donc ici, et non dans les réglages du GPS.
 */
struct FixFilter {
    private(set) var last: Fix?

    mutating func keep(_ fix: Fix, working: Bool) -> Bool {
        if let a = fix.accuracy, a > (working ? 100 : 1000), last != nil { return false }
        if let last {
            let moved = last.distance(to: fix), elapsed = fix.at.timeIntervalSince(last.at)
            let wanted = working ? moved >= 15 && elapsed >= 3 : elapsed >= 60 || (elapsed >= 30 && moved >= 50)
            if !wanted { return false }
        }
        last = fix
        return true
    }
}
