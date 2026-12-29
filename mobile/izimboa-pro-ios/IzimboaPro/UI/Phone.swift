import UIKit

/// Applications du téléphone : appel, WhatsApp, itinéraire.
@MainActor
enum Phone {
    private static func open(_ url: String) { if let u = URL(string: url) { UIApplication.shared.open(u) } }

    static func call(_ phone: String) { open("tel:+\(digits(phone))") }
    static func whatsApp(_ phone: String) { open("https://wa.me/\(digits(phone))") }

    /// Google Maps s'il est installé (le mieux renseigné à Douala et Yaoundé), sinon Plans d'Apple.
    static func navigate(_ lat: Double, _ lng: Double) {
        let google = "comgooglemaps://?daddr=\(lat),\(lng)&directionsmode=driving"
        if let u = URL(string: google), UIApplication.shared.canOpenURL(u) { UIApplication.shared.open(u) }
        else { open("https://maps.apple.com/?daddr=\(lat),\(lng)&dirflg=d") }
    }

    static func settings() { open(UIApplication.openSettingsURLString) }
}
