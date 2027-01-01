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
    /// Suppression définitive de son compte et de ses données (décision 87).
    func deleteAccount() async throws
    func places(_ query: String, near: LatLng?, quick: Bool) async throws -> [Place]
    func resolveLocation(_ text: String) async throws -> LatLng
    func quote(_ body: QuoteBody) async throws -> Quote
    func create(_ body: NewDelivery, idempotencyKey: String) async throws -> Delivery
    func mine() async throws -> [DeliverySummary]
    func delivery(_ id: String) async throws -> Delivery
    func courierPosition(_ id: String) async throws -> LivePosition?
    func cancel(_ id: String) async throws -> Delivery

    // Course (décision 83)
    func rideConfig() async throws -> RideConfig
    func rideQuote(_ body: RideQuoteBody) async throws -> RideQuote
    func createRide(_ body: NewRide, idempotencyKey: String) async throws -> Ride
    func rides() async throws -> [Ride]
    func ride(_ id: String) async throws -> Ride
    func driverPosition(_ id: String) async throws -> LivePosition?
    func cancelRide(_ id: String) async throws -> Ride
    func rateRide(_ id: String, _ body: RatingBody) async throws -> Ride
    func cars(_ period: RentalPeriod, city: String?) async throws -> [RentalCar]
    func createRental(_ body: NewRental, idempotencyKey: String) async throws -> Rental
    func rentals() async throws -> [Rental]
    func rental(_ id: String) async throws -> Rental
    func acceptRental(_ id: String) async throws -> Rental
    func cancelRental(_ id: String) async throws -> Rental
    func myCars() async throws -> [OwnedCar]
    func saveCar(_ id: String?, _ body: CarBody) async throws -> OwnedCar
    func uploadCarPhoto(_ id: String, kind: String, jpeg: Data) async throws -> OwnedCar
    func submitCar(_ id: String) async throws -> OwnedCar

    // Manger (décision 89)
    func foodConfig() async throws -> FoodConfig
    func restaurants(near at: LatLng) async throws -> [Restaurant]
    func menu(_ id: String, near at: LatLng) async throws -> RestaurantMenu
    func createOrder(_ body: NewFoodOrder, idempotencyKey: String) async throws -> FoodOrder
    func foodOrders() async throws -> [FoodOrder]
    func foodOrder(_ id: String, known: Int64?) async throws -> FoodOrder
    func mealPosition(_ id: String) async throws -> LivePosition?
    func cancelOrder(_ id: String) async throws -> FoodOrder
    func rateOrder(_ id: String, _ body: RatingBody) async throws -> FoodOrder
}

/// Client de l'API Izimboa (api.izimboa.com). Réseau mobile instable : délais courts, l'écran propose de réessayer.
final class Api: IzimboaService {
    private let token: () async -> String?
    private let session: URLSession
    /// Photos sur un réseau mobile lent, et suivi en direct (le serveur répond quand la commande avance) : plus de temps.
    private let uploads: URLSession
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    init(token: @escaping () async -> String?) {
        self.token = token
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 20
        cfg.timeoutIntervalForResource = 40
        cfg.waitsForConnectivity = false
        session = URLSession(configuration: cfg)
        let slow = URLSessionConfiguration.default
        slow.timeoutIntervalForRequest = 60
        slow.timeoutIntervalForResource = 180
        uploads = URLSession(configuration: slow)
    }

    func deleteAccount() async throws {
        let _: Empty? = try await call("DELETE", "/v1/me")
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

    // ---- Course : trajets (décision 83) ----

    /// Services ouverts, décidé par le serveur. Avec la session : l'équipe voit un service encore en essai.
    func rideConfig() async throws -> RideConfig { try await required(call("GET", "/v1/rides/config")) }
    func rideQuote(_ body: RideQuoteBody) async throws -> RideQuote { try await required(call("POST", "/v1/rides/quotes", body: body)) }
    func createRide(_ body: NewRide, idempotencyKey: String) async throws -> Ride {
        try await required(call("POST", "/v1/rides", body: body, headers: ["Idempotency-Key": idempotencyKey]))
    }
    func rides() async throws -> [Ride] { try await call("GET", "/v1/rides") ?? [] }
    func ride(_ id: String) async throws -> Ride { try await required(call("GET", "/v1/rides/\(id)")) }
    func driverPosition(_ id: String) async throws -> LivePosition? { try await call("GET", "/v1/rides/\(id)/driver-position") }
    func cancelRide(_ id: String) async throws -> Ride {
        try await required(call("POST", "/v1/rides/\(id)/cancel", body: ReasonBody(reason: "Annulé depuis l'application Izimboa")))
    }
    func rateRide(_ id: String, _ body: RatingBody) async throws -> Ride { try await required(call("POST", "/v1/rides/\(id)/rating", body: body)) }

    // ---- Course : location ----

    /// Véhicules libres du début à la fin de la période.
    func cars(_ period: RentalPeriod, city: String?) async throws -> [RentalCar] {
        var items = [URLQueryItem(name: "unit", value: period.unit.rawValue), URLQueryItem(name: "quantity", value: "\(period.quantity)"),
                     URLQueryItem(name: "startAt", value: period.startAt)]
        if let city { items.append(URLQueryItem(name: "city", value: city)) }
        return try await call("GET", "/v1/rentals/vehicles", query: items) ?? []
    }

    static func carPhotoURL(_ id: String) -> URL { Config.apiURL.appendingPathComponent("/v1/rentals/vehicles/\(id)/photo") }

    func createRental(_ body: NewRental, idempotencyKey: String) async throws -> Rental {
        try await required(call("POST", "/v1/rentals", body: body, headers: ["Idempotency-Key": idempotencyKey]))
    }
    func rentals() async throws -> [Rental] { try await call("GET", "/v1/rentals") ?? [] }
    func rental(_ id: String) async throws -> Rental { try await required(call("GET", "/v1/rentals/\(id)")) }
    func acceptRental(_ id: String) async throws -> Rental { try await required(call("POST", "/v1/rentals/\(id)/accept")) }
    func cancelRental(_ id: String) async throws -> Rental { try await required(call("POST", "/v1/rentals/\(id)/cancel")) }

    // ---- Course : proposer sa voiture ----

    func myCars() async throws -> [OwnedCar] { try await call("GET", "/v1/rentals/mine") ?? [] }
    func saveCar(_ id: String?, _ body: CarBody) async throws -> OwnedCar {
        if let id { return try await required(call("PUT", "/v1/rentals/mine/\(id)", body: body)) }
        return try await required(call("POST", "/v1/rentals/mine", body: body))
    }

    /// kind : VEHICLE, REGISTRATION (carte grise) ou OWNER_ID (pièce d'identité du propriétaire).
    func uploadCarPhoto(_ id: String, kind: String, jpeg: Data) async throws -> OwnedCar {
        let boundary = "izimboa-\(UUID().uuidString)"
        var form = Data()
        form.append(Data("--\(boundary)\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".utf8))
        form.append(jpeg)
        form.append(Data("\r\n--\(boundary)--\r\n".utf8))
        return try await required(call("POST", "/v1/rentals/mine/\(id)/photos/\(kind)", body: Optional<Empty>.none,
                                       form: (form, "multipart/form-data; boundary=\(boundary)")))
    }
    func submitCar(_ id: String) async throws -> OwnedCar { try await required(call("POST", "/v1/rentals/mine/\(id)/submit")) }

    // ---- Manger (décision 89) ----

    private func point(_ at: LatLng) -> [URLQueryItem] { [URLQueryItem(name: "lat", value: "\(at.lat)"), URLQueryItem(name: "lng", value: "\(at.lng)")] }
    /// Photo publique d'un restaurant ou d'un plat : chemin donné par l'API.
    static func photoURL(_ path: String) -> URL? { URL(string: path, relativeTo: Config.apiURL) }

    func foodConfig() async throws -> FoodConfig { try await required(call("GET", "/v1/food/config")) }
    /// Restaurants qui livrent à cette adresse, ouverts d'abord.
    func restaurants(near at: LatLng) async throws -> [Restaurant] { try await call("GET", "/v1/food/restaurants", query: point(at)) ?? [] }
    func menu(_ id: String, near at: LatLng) async throws -> RestaurantMenu { try await required(call("GET", "/v1/food/restaurants/\(id)", query: point(at))) }
    func createOrder(_ body: NewFoodOrder, idempotencyKey: String) async throws -> FoodOrder {
        try await required(call("POST", "/v1/food/orders", body: body, headers: ["Idempotency-Key": idempotencyKey]))
    }
    func foodOrders() async throws -> [FoodOrder] { try await call("GET", "/v1/food/orders") ?? [] }
    /// known : version déjà affichée ; la réponse attend alors que la commande avance, 25 secondes au plus.
    func foodOrder(_ id: String, known: Int64?) async throws -> FoodOrder {
        let wait = known.map { [URLQueryItem(name: "wait", value: "25"), URLQueryItem(name: "known", value: "\($0)")] }
        return try await required(call("GET", "/v1/food/orders/\(id)", query: wait ?? [], slow: wait != nil))
    }
    func mealPosition(_ id: String) async throws -> LivePosition? { try await call("GET", "/v1/food/orders/\(id)/courier-position") }
    func cancelOrder(_ id: String) async throws -> FoodOrder {
        try await required(call("POST", "/v1/food/orders/\(id)/cancel"))
    }
    func rateOrder(_ id: String, _ body: RatingBody) async throws -> FoodOrder { try await required(call("POST", "/v1/food/orders/\(id)/rating", body: body)) }

    // ---- Interne ----

    private struct Empty: Codable {}

    private func required<T>(_ value: T?) throws -> T {
        guard let value else { throw ApiError(status: 0, code: nil, message: "Réponse vide du service. Réessayez.") }
        return value
    }

    private func call<T: Decodable>(_ method: String, _ path: String, query: [URLQueryItem] = [], auth: Bool = true,
                                    headers: [String: String] = [:], slow: Bool = false) async throws -> T? {
        try await call(method, path, query: query, body: Optional<Empty>.none, auth: auth, headers: headers, slow: slow)
    }

    private func call<T: Decodable, B: Encodable>(_ method: String, _ path: String, query: [URLQueryItem] = [], body: B?,
                                                  auth: Bool = true, headers: [String: String] = [:],
                                                  form: (data: Data, type: String)? = nil, slow: Bool = false) async throws -> T? {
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
        if let form {
            req.setValue(form.type, forHTTPHeaderField: "Content-Type")
            req.httpBody = form.data
        }
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await (form == nil && !slow ? session : uploads).data(for: req)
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
