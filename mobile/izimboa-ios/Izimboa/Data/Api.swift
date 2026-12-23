import Foundation

/// Erreur lisible par l'utilisateur (message en français venant de l'API, ou générique).
struct ApiError: LocalizedError, Equatable {
    var status: Int
    var code: String?
    var message: String
    var errorDescription: String? { message }
}

/// Ce dont les écrans ont besoin. Une version de démonstration sert aux captures d'écran.
protocol IzimboaService {
    func places(_ query: String, near: LatLng?, quick: Bool) async throws -> [Place]
    func resolveLocation(_ text: String) async throws -> LatLng
    func quote(_ body: QuoteBody) async throws -> Quote
    func create(_ body: NewDelivery, idempotencyKey: String) async throws -> Delivery
    func mine() async throws -> [DeliverySummary]
    func delivery(_ id: String) async throws -> Delivery
    func courierPosition(_ id: String) async throws -> LivePosition?
    func cancel(_ id: String) async throws -> Delivery
}

/// Client de l'API Izimboa (api.izimboa.com). Réseau mobile instable : délais courts, l'écran propose de réessayer.
final class Api: IzimboaService {
    private let token: () async -> String?
    private let session: URLSession
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    init(token: @escaping () async -> String?) {
        self.token = token
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 20
        cfg.timeoutIntervalForResource = 40
        cfg.waitsForConnectivity = false
        session = URLSession(configuration: cfg)
    }

    // ---- Lieux et prix (publics) ----

    func places(_ query: String, near: LatLng?, quick: Bool) async throws -> [Place] {
        var items = [URLQueryItem(name: "q", value: query)]
        if let near { items += [URLQueryItem(name: "lat", value: "\(near.lat)"), URLQueryItem(name: "lng", value: "\(near.lng)")] }
        if quick { items.append(URLQueryItem(name: "quick", value: "true")) }
        return try await call("GET", "/v1/delivery/places", query: items, auth: false) ?? []
    }

    /// Coordonnées d'une localisation collée (lien Google Maps ou WhatsApp, coordonnées).
    func resolveLocation(_ text: String) async throws -> LatLng {
        try await required(call("POST", "/v1/delivery/locations/resolve", body: ResolveBody(text: text)))
    }

    func quote(_ body: QuoteBody) async throws -> Quote {
        try await required(call("POST", "/v1/delivery/quotes", body: body, auth: false))
    }

    // ---- Mes envois ----

    /// La même clé ne crée jamais deux livraisons (double appui, réseau qui coupe).
    func create(_ body: NewDelivery, idempotencyKey: String) async throws -> Delivery {
        try await required(call("POST", "/v1/delivery/deliveries", body: body, headers: ["Idempotency-Key": idempotencyKey]))
    }

    func mine() async throws -> [DeliverySummary] {
        try await call("GET", "/v1/delivery/deliveries", query: [URLQueryItem(name: "scope", value: "SENT")]) ?? []
    }

    func delivery(_ id: String) async throws -> Delivery {
        try await required(call("GET", "/v1/delivery/deliveries/\(id)"))
    }

    func courierPosition(_ id: String) async throws -> LivePosition? {
        try await call("GET", "/v1/delivery/deliveries/\(id)/courier-position")
    }

    func cancel(_ id: String) async throws -> Delivery {
        try await required(call("POST", "/v1/delivery/deliveries/\(id)/cancel", body: ReasonBody(reason: "Annulée depuis l'application Izimboa")))
    }

    // ---- Interne ----

    private struct Empty: Encodable {}

    private func required<T>(_ value: T?) throws -> T {
        guard let value else { throw ApiError(status: 0, code: nil, message: "Réponse vide du service. Réessayez.") }
        return value
    }

    private func call<T: Decodable>(_ method: String, _ path: String, query: [URLQueryItem] = [], auth: Bool = true,
                                    headers: [String: String] = [:]) async throws -> T? {
        try await call(method, path, query: query, body: Optional<Empty>.none, auth: auth, headers: headers)
    }

    private func call<T: Decodable, B: Encodable>(_ method: String, _ path: String, query: [URLQueryItem] = [], body: B?,
                                                  auth: Bool = true, headers: [String: String] = [:]) async throws -> T? {
        var comps = URLComponents(url: Config.apiURL.appendingPathComponent(path), resolvingAgainstBaseURL: false)!
        if !query.isEmpty { comps.queryItems = query }
        var req = URLRequest(url: comps.url!)
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        req.setValue("fr", forHTTPHeaderField: "Accept-Language")
        if auth, let t = await token() { req.setValue("Bearer \(t)", forHTTPHeaderField: "Authorization") }
        headers.forEach { req.setValue($0.value, forHTTPHeaderField: $0.key) }
        if let body {
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
            req.httpBody = try encoder.encode(body)
        }
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: req)
        } catch {
            throw ApiError(status: 0, code: "network", message: "Pas de réseau. Vérifiez votre connexion et réessayez.")
        }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        if (200..<300).contains(status) {
            if status == 204 || data.isEmpty { return nil }
            do { return try decoder.decode(T.self, from: data) } catch {
                throw ApiError(status: status, code: "decode", message: "Réponse inattendue du service. Mettez l'application à jour.")
            }
        }
        let problem = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
        let code = problem?["code"] as? String
        let detail = problem?["detail"] as? String
        let message: String
        if code != nil, let detail { message = detail }
        else if status == 401 { message = "Session expirée : reconnectez-vous." }
        else if status == 403 { message = "Cette action n'est pas possible avec votre compte." }
        else if status == 404 { message = "Introuvable." }
        else if status == 409 { message = "Cette action n'est plus possible à cette étape." }
        else if (400..<500).contains(status) { message = "Certaines informations sont manquantes ou incorrectes." }
        else { message = "Le service ne répond pas. Réessayez dans un instant." }
        throw ApiError(status: status, code: code, message: message)
    }
}
