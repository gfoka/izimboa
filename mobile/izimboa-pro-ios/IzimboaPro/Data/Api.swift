import Foundation

/// Erreur lisible par le livreur (message en français venant de l'API, ou générique).
struct ApiError: LocalizedError, Equatable {
    var status: Int
    var code: String?
    var message: String
    var errorDescription: String? { message }

    static let offline = ApiError(status: 0, code: "network", message: "Pas de réseau. Réessayez dans un instant.")
    /// Réseau absent, session à renouveler ou panne du serveur : on garde et on réessaiera. Sinon c'est un vrai refus.
    var retryable: Bool { status == 0 || status == 401 || status >= 500 }
}

/// Tout ce que l'application demande au serveur. Une version simulée sert aux tests et aux captures d'écran.
@MainActor
protocol ProService: SyncRemote {
    /// Suppression définitive de son compte et de ses données (décision 87).
    func deleteAccount() async throws
    func report(_ r: Report) async throws
    func status() async throws -> CourierStatus
    func online(at: PointBody?) async throws

    func currentOffer(wait: Int) async throws -> Offer?
    func accept(_ offerId: String) async throws -> Accepted
    func decline(_ offerId: String) async throws
    func assigned() async throws -> [DeliverySummary]
    func delivery(_ id: String) async throws -> Delivery

    func myFile() async throws -> MyFile
    func saveProfile(_ body: ProfileBody) async throws -> MyFile
    func submitFile() async throws -> MyFile
    func uploadDocument(_ doc: DocUpload) async throws -> MyFile

    func driverProfile() async throws -> DriverProfile
    func driverDocuments() async throws -> DriverDocuments
    func submitDriver(_ body: DriverBody) async throws
    func currentRideOffer(wait: Int) async throws -> RideOffer?
    func acceptRide(_ offerId: String) async throws -> Ride
    func declineRide(_ offerId: String) async throws
    func currentRide() async throws -> Ride?
    func rideArrived(_ id: String) async throws -> Ride
    func startRide(_ id: String, code: String) async throws -> Ride
    func completeRide(_ id: String) async throws -> Ride
    func cancelRide(_ id: String, clientAbsent: Bool) async throws
}

/// Client de l'API Izimboa. Réseau mobile instable : délais courts, l'appelant réessaie au tour suivant.
final class Api: ProService {
    private let token: () async -> String?
    private let session: URLSession
    /// Attente longue des courses : la connexion reste ouverte jusqu'à 25 s côté serveur.
    private let longPoll: URLSession
    private let uploads: URLSession

    init(token: @escaping () async -> String?) {
        self.token = token
        session = Self.makeSession(15)
        longPoll = Self.makeSession(40)
        uploads = Self.makeSession(60, total: 180)
    }

    private static func makeSession(_ timeout: TimeInterval, total: TimeInterval? = nil) -> URLSession {
        let cfg = URLSessionConfiguration.ephemeral // rien n'est gardé sur le disque (adresses, téléphones des clients)
        cfg.timeoutIntervalForRequest = timeout
        cfg.timeoutIntervalForResource = total ?? timeout + 15
        return URLSession(configuration: cfg)
    }

    func report(_ r: Report) async throws { try await send("POST", "/v1/mobile/reports", r) }

    func deleteAccount() async throws { let _: Ignored? = try await call("DELETE", "/v1/me") }

    // ---- En ligne, positions ----

    func status() async throws -> CourierStatus { try await get("/v1/delivery/courier/status") }
    func online(at: PointBody?) async throws { try await send("POST", "/v1/delivery/courier/online", OnlineBody(position: at)) }
    func goOffline() async throws { try await send("POST", "/v1/delivery/courier/offline", Empty()) }
    func positions(_ points: [PointBody]) async throws {
        try await send("POST", "/v1/delivery/courier/positions", PositionsBody(points: points))
    }

    // ---- Colis ----

    /// Attend jusqu'à `wait` secondes qu'une course arrive (une requête au lieu de plusieurs : économie de batterie).
    func currentOffer(wait: Int) async throws -> Offer? { try await poll("/v1/delivery/courier/offers/current", wait) }
    func accept(_ offerId: String) async throws -> Accepted { try await post("/v1/delivery/courier/offers/\(offerId)/accept", Empty()) }
    func decline(_ offerId: String) async throws { try await send("POST", "/v1/delivery/courier/offers/\(offerId)/decline", Empty()) }
    func assigned() async throws -> [DeliverySummary] {
        try await get("/v1/delivery/deliveries", query: [URLQueryItem(name: "scope", value: "ASSIGNED")])
    }
    func delivery(_ id: String) async throws -> Delivery { try await get("/v1/delivery/deliveries/\(id)") }

    /// Étape (pickup, depart, deliver, fail, retry, return). Corps déjà préparé au moment de l'action.
    func step(_ id: String, _ action: String, body: Data) async throws -> Delivery {
        try required(await call("POST", "/v1/delivery/deliveries/\(id)/\(action)", body: body))
    }

    // ---- Dossier ----

    func myFile() async throws -> MyFile { try await get("/v1/delivery/onboarding") }
    func saveProfile(_ body: ProfileBody) async throws -> MyFile {
        try required(await call("PUT", "/v1/delivery/onboarding/profile", body: encode(body)))
    }
    func submitFile() async throws -> MyFile { try await post("/v1/delivery/onboarding/submit", Empty()) }
    func uploadDocument(_ doc: DocUpload) async throws -> MyFile {
        let boundary = "izimboa-\(UUID().uuidString)"
        return try required(await call("POST", "/v1/delivery/onboarding/documents/\(doc.code)", body: multipart(doc, boundary: boundary),
                                       contentType: "multipart/form-data; boundary=\(boundary)", on: uploads))
    }

    // ---- Passagers (décision 83) ----

    func driverProfile() async throws -> DriverProfile { try await get("/v1/rides/driver/profile") }
    func driverDocuments() async throws -> DriverDocuments { try await get("/v1/delivery/onboarding/ride") }
    func submitDriver(_ body: DriverBody) async throws { try await send("PUT", "/v1/rides/driver/profile", body) }
    func currentRideOffer(wait: Int) async throws -> RideOffer? { try await poll("/v1/rides/driver/offers/current", wait) }
    func acceptRide(_ offerId: String) async throws -> Ride { try await post("/v1/rides/driver/offers/\(offerId)/accept", Empty()) }
    func declineRide(_ offerId: String) async throws { try await send("POST", "/v1/rides/driver/offers/\(offerId)/decline", Empty()) }
    func currentRide() async throws -> Ride? { try await call("GET", "/v1/rides/driver/current") }
    func rideArrived(_ id: String) async throws -> Ride { try await post("/v1/rides/driver/rides/\(id)/arrived", Empty()) }
    func startRide(_ id: String, code: String) async throws -> Ride {
        try await post("/v1/rides/driver/rides/\(id)/start", RideStartBody(code: code))
    }
    func completeRide(_ id: String) async throws -> Ride { try await post("/v1/rides/driver/rides/\(id)/complete", Empty()) }
    func cancelRide(_ id: String, clientAbsent: Bool) async throws {
        try await send("POST", "/v1/rides/driver/rides/\(id)/cancel", RideCancelBody(clientAbsent: clientAbsent))
    }

    // ---- Interne ----

    private struct Empty: Codable {}
    /// Réponse dont le contenu ne nous intéresse pas.
    private struct Ignored: Decodable { init(from decoder: Decoder) throws {} }

    private func encode<B: Encodable>(_ body: B) throws -> Data { try JSONEncoder().encode(body) }

    private func required<T>(_ value: T?) throws -> T {
        guard let value else { throw ApiError(status: 200, code: "decode", message: "Réponse vide du service. Réessayez.") }
        return value
    }

    private func get<T: Decodable>(_ path: String, query: [URLQueryItem] = []) async throws -> T {
        try required(await call("GET", path, query: query))
    }

    private func post<T: Decodable, B: Encodable>(_ path: String, _ body: B) async throws -> T {
        try required(await call("POST", path, body: encode(body)))
    }

    private func send<B: Encodable>(_ method: String, _ path: String, _ body: B) async throws {
        let _: Ignored? = try await call(method, path, body: encode(body))
    }

    private func poll<T: Decodable>(_ path: String, _ wait: Int) async throws -> T? {
        try await call("GET", path, query: [URLQueryItem(name: "wait", value: "\(wait)")], on: wait > 0 ? longPoll : session)
    }

    /// Retourne nil pour une réponse 204 (rien à montrer).
    private func call<T: Decodable>(_ method: String, _ path: String, query: [URLQueryItem] = [], body: Data? = nil,
                                    contentType: String = "application/json", on client: URLSession? = nil) async throws -> T? {
        var comps = URLComponents(url: Config.apiURL.appendingPathComponent(path), resolvingAgainstBaseURL: false)!
        if !query.isEmpty { comps.queryItems = query }
        var req = URLRequest(url: comps.url!)
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        req.setValue("fr", forHTTPHeaderField: "Accept-Language")
        if let t = await token() { req.setValue("Bearer \(t)", forHTTPHeaderField: "Authorization") }
        if let body {
            req.setValue(contentType, forHTTPHeaderField: "Content-Type")
            req.httpBody = body
        }
        let data: Data, response: URLResponse
        do { (data, response) = try await (client ?? session).data(for: req) } catch { throw ApiError.offline }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        if (200..<300).contains(status) {
            if T.self == Ignored.self || status == 204 || data.isEmpty { return nil }
            do { return try JSONDecoder().decode(T.self, from: data) } catch {
                throw ApiError(status: status, code: "decode", message: "Réponse inattendue du service. Mettez l'application à jour.")
            }
        }
        throw Self.problem(status, data)
    }

    /// Erreur du serveur (« problem+json ») traduite en message pour le livreur.
    nonisolated static func problem(_ status: Int, _ data: Data) -> ApiError {
        let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
        let code = json?["code"] as? String
        if code != nil, let detail = json?["detail"] as? String { return ApiError(status: status, code: code, message: detail) }
        let message: String
        switch status {
        case 401: message = "Session expirée : reconnectez-vous."
        case 403: message = "Votre compte n'est pas encore activé comme livreur."
        case 404: message = "Course introuvable."
        case 409: message = "Action déjà faite ou plus possible. Actualisez."
        default: message = "Le service ne répond pas. Réessayez."
        }
        return ApiError(status: status, code: code, message: message)
    }
}

/// Un document : son numéro, sa date de validité et une photo par page (« page-<id> »).
func multipart(_ doc: DocUpload, boundary: String) -> Data {
    var form = Data()
    func part(_ headers: String, _ content: Data) {
        form.append(Data("--\(boundary)\r\n\(headers)\r\n\r\n".utf8))
        form.append(content)
        form.append(Data("\r\n".utf8))
    }
    func field(_ name: String, _ value: String?) {
        guard let value, !value.isBlank else { return }
        part("Content-Disposition: form-data; name=\"\(name)\"\r\nContent-Type: text/plain; charset=utf-8", Data(value.utf8))
    }
    field("number", doc.number)
    field("expiresOn", doc.expiresOn)
    for (id, jpeg) in doc.pages.sorted(by: { $0.key < $1.key }) {
        part("Content-Disposition: form-data; name=\"page-\(id)\"; filename=\"page-\(id).jpg\"\r\nContent-Type: image/jpeg", jpeg)
    }
    form.append(Data("--\(boundary)--\r\n".utf8))
    return form
}
