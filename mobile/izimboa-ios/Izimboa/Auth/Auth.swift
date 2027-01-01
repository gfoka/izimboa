import AuthenticationServices
import CryptoKit
import Foundation
import UIKit

/// Session ouverte : prénom, numéro vérifié par WhatsApp, rôles.
struct Session: Equatable {
    var name: String?
    var phone: String?
    var roles: Set<String>
}

/// Jetons Keycloak conservés dans le trousseau.
struct Tokens: Codable {
    var accessToken: String
    var refreshToken: String?
    var idToken: String?
    var expiresAt: Date
}

/**
 Connexion Izimboa (Keycloak, auth.izimboa.com) par le navigateur sécurisé d'iOS, flux « code + PKCE ».
 Session longue (scope offline_access) : on ne se reconnecte pas à chaque ouverture (décision n° 40).
 */
@MainActor
final class Auth: NSObject, ObservableObject {
    @Published private(set) var session: Session?
    private var tokens: Tokens? { didSet { save() } }
    private var refreshing: Task<String?, Never>?
    private var webSession: ASWebAuthenticationSession?
    private static let key = "tokens"

    override init() {
        super.init()
        if let data = Keychain.get(Self.key), let t = try? JSONDecoder().decode(Tokens.self, from: data) {
            tokens = t
            session = Self.session(of: t)
        }
    }

    /// Session de démonstration (captures d'écran), sans réseau.
    init(demo: Session?) {
        super.init()
        session = demo
    }

    // ---- Connexion ----

    func login() async throws {
        let verifier = Self.randomString(64)
        let challenge = Data(SHA256.hash(data: Data(verifier.utf8))).base64URL
        let state = Self.randomString(24)
        var comps = URLComponents(string: "\(Config.authURL)/protocol/openid-connect/auth")!
        comps.queryItems = [
            URLQueryItem(name: "client_id", value: Config.clientID),
            URLQueryItem(name: "response_type", value: "code"),
            URLQueryItem(name: "redirect_uri", value: Config.redirectURI),
            URLQueryItem(name: "scope", value: "openid profile email phone offline_access"),
            URLQueryItem(name: "code_challenge", value: challenge),
            URLQueryItem(name: "code_challenge_method", value: "S256"),
            URLQueryItem(name: "state", value: state),
            URLQueryItem(name: "ui_locales", value: "fr"),
        ]
        let callback = try await openBrowser(comps.url!)
        let params = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func param(_ n: String) -> String? { params.first { $0.name == n }?.value }
        if let err = param("error_description") ?? param("error") { throw ApiError(status: 0, code: "auth", message: err) }
        guard param("state") == state, let code = param("code") else {
            throw ApiError(status: 0, code: "auth", message: "Connexion interrompue. Réessayez.")
        }
        tokens = try await tokenRequest([
            "grant_type": "authorization_code", "code": code, "redirect_uri": Config.redirectURI,
            "client_id": Config.clientID, "code_verifier": verifier,
        ])
    }

    func logout() async {
        let idToken = tokens?.idToken
        tokens = nil
        guard let idToken else { return }
        var comps = URLComponents(string: "\(Config.authURL)/protocol/openid-connect/logout")!
        comps.queryItems = [URLQueryItem(name: "id_token_hint", value: idToken),
                            URLQueryItem(name: "post_logout_redirect_uri", value: Config.redirectURI)]
        _ = try? await openBrowser(comps.url!)
    }

    /// Compte supprimé : ses sessions n'existent plus sur le serveur, il reste à oublier les jetons du téléphone.
    func forget() {
        tokens = nil
        session = nil
    }

    /// Jeton d'accès valide (renouvelé si besoin), ou nil si la session est perdue.
    func accessToken() async -> String? {
        guard let t = tokens else { return nil }
        if t.expiresAt.timeIntervalSinceNow > 30 { return t.accessToken }
        if let refreshing { return await refreshing.value }
        let task = Task<String?, Never> { [weak self] in
            guard let self, let refresh = t.refreshToken else { return nil }
            do {
                let fresh = try await self.tokenRequest(["grant_type": "refresh_token", "refresh_token": refresh, "client_id": Config.clientID])
                self.tokens = fresh
                return fresh.accessToken
            } catch let e as ApiError where e.code == "invalid_grant" {
                self.tokens = nil // jeton de renouvellement refusé : reconnexion nécessaire
                return nil
            } catch {
                return nil // réseau : on réessaiera
            }
        }
        refreshing = task
        let value = await task.value
        refreshing = nil
        return value
    }

    /// Force un nouveau jeton : un rôle vient d'être donné ou retiré (Izimboa Pro, après la validation du dossier).
    func reloadRoles() async {
        tokens?.expiresAt = .distantPast
        _ = await accessToken()
    }

    // ---- Interne ----

    private let anchor = WindowAnchor()

    private func openBrowser(_ url: URL) async throws -> URL {
        try await withCheckedThrowingContinuation { cont in
            let s = ASWebAuthenticationSession(url: url, callbackURLScheme: Config.callbackScheme) { callback, error in
                if let callback { cont.resume(returning: callback) }
                else if let e = error as? ASWebAuthenticationSessionError, e.code == .canceledLogin {
                    cont.resume(throwing: ApiError(status: 0, code: "cancelled", message: "Connexion annulée."))
                } else {
                    cont.resume(throwing: ApiError(status: 0, code: "auth", message: "Connexion impossible. Vérifiez votre réseau et réessayez."))
                }
            }
            anchor.window = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first
            s.presentationContextProvider = anchor
            s.prefersEphemeralWebBrowserSession = false
            webSession = s
            s.start()
        }
    }

    private func tokenRequest(_ form: [String: String]) async throws -> Tokens {
        var req = URLRequest(url: URL(string: "\(Config.authURL)/protocol/openid-connect/token")!)
        req.httpMethod = "POST"
        req.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: "-._~")
        req.httpBody = form.map { "\($0.key)=\($0.value.addingPercentEncoding(withAllowedCharacters: allowed) ?? "")" }
            .joined(separator: "&").data(using: .utf8)
        let (data, response): (Data, URLResponse)
        do { (data, response) = try await URLSession.shared.data(for: req) } catch {
            throw ApiError(status: 0, code: "network", message: "Pas de réseau. Vérifiez votre connexion et réessayez.")
        }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] ?? [:]
        guard status == 200, let access = json["access_token"] as? String else {
            throw ApiError(status: status, code: json["error"] as? String, message: "Connexion impossible. Réessayez.")
        }
        let expires = (json["expires_in"] as? Double) ?? Double(json["expires_in"] as? Int ?? 300)
        return Tokens(accessToken: access, refreshToken: (json["refresh_token"] as? String) ?? tokens?.refreshToken,
                      idToken: (json["id_token"] as? String) ?? tokens?.idToken, expiresAt: Date().addingTimeInterval(expires))
    }

    private func save() {
        Keychain.set(Self.key, tokens.flatMap { try? JSONEncoder().encode($0) })
        session = tokens.flatMap(Self.session(of:))
    }

    static func session(of t: Tokens) -> Session {
        let id = jwtClaims(t.idToken) ?? [:]
        let access = jwtClaims(t.accessToken) ?? [:]
        let name = (id["given_name"] as? String) ?? (id["name"] as? String)
        let phone = (id["phone_number_verified"] as? Bool == true) ? id["phone_number"] as? String : nil
        let roles = ((access["realm_access"] as? [String: Any])?["roles"] as? [String]) ?? []
        return Session(name: name, phone: phone, roles: Set(roles))
    }

    /// Contenu d'un jeton JWT, sans vérifier la signature (l'API le fait).
    static func jwtClaims(_ token: String?) -> [String: Any]? {
        guard let part = token?.split(separator: ".").dropFirst().first else { return nil }
        var b64 = part.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        while b64.count % 4 != 0 { b64 += "=" }
        guard let data = Data(base64Encoded: b64) else { return nil }
        return (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
    }

    static func randomString(_ n: Int) -> String {
        let chars = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~")
        var g = SystemRandomNumberGenerator()
        return String((0..<n).map { _ in chars.randomElement(using: &g)! })
    }
}

extension Data {
    var base64URL: String {
        base64EncodedString().replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }
}

/// Fenêtre au-dessus de laquelle s'ouvre la page de connexion.
final class WindowAnchor: NSObject, ASWebAuthenticationPresentationContextProviding {
    var window: UIWindow?
    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor { window ?? ASPresentationAnchor() }
}
