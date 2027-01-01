import Foundation

/// Adresses d'Izimboa, les mêmes que l'application Android des livreurs.
enum Config {
    static let apiURL = URL(string: "https://api.izimboa.com")!
    static let authURL = "https://auth.izimboa.com/realms/izimboa"
    static let clientID = "izimboa-mobile"
    /// Déjà autorisé dans Keycloak pour Izimboa Pro (izimboa://*).
    static let redirectURI = "izimboa://livreur/callback"
    static let callbackScheme = "izimboa"
    static let accountDeletionURL = URL(string: "https://izimboa.com/cm/fr/confidentialite/#suppression-compte")!
    static let privacyURL = URL(string: "https://izimboa.com/cm/fr/confidentialite/")!

    static var version: String { Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0" }
    static var build: String { Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "1" }
}
