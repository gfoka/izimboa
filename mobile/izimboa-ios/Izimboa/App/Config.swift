import Foundation

/// Adresses d'Izimboa, les mêmes que l'application Android.
enum Config {
    static let apiURL = URL(string: "https://api.izimboa.com")!
    static let authURL = "https://auth.izimboa.com/realms/izimboa"
    static let clientID = "izimboa-mobile"
    /// Autorisé dans Keycloak pour le client izimboa-mobile (com.izimboa.app:/*).
    static let redirectURI = "com.izimboa.app:/callback"
    static let callbackScheme = "com.izimboa.app"
    /// Course (VTC) reste fermée tant que la licence n'est pas obtenue.
    static let ridesEnabled = false
    static let supportEmail = "contact@izimboa.com"

    static var version: String {
        let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0"
        let b = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "1"
        return "\(v) (\(b))"
    }
}
