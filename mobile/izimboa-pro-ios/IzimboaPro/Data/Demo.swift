import Foundation

/// Données d'exemple : captures d'écran de l'App Store et tests de l'interface, sans réseau.
enum Demo {
    static let pickup = Stop(lat: 4.0511, lng: 9.7679, address: "Rue Joss, Akwa", landmark: "Face à la pharmacie du Port")
    static let dropoff = Stop(lat: 4.088, lng: 9.75, address: "Bonamoussadi, carrefour Kotto", landmark: "Derrière la boulangerie, portail bleu")

    static func delivery(_ status: Status) -> Delivery {
        Delivery(id: "d1", reference: "IZ-7K3P9Q", status: status, pickup: pickup, pickupPhone: "+237699000001", dropoff: dropoff,
                 recipientName: "Awa Ngo", recipientPhone: "+237677123456", packageDescription: "Une paire de chaussures", express: true,
                 pricing: Pricing(codAmount: 15000), deliveryAttempts: status == .failed ? 1 : 0)
    }

    static let offer = Offer(offerId: "o1", secondsLeft: 30, distanceToPickupMeters: 450, courierEarning: 975, delivery: OfferDelivery(
        id: "d1", reference: "IZ-7K3P9Q", express: true, pickupLat: 4.0511, pickupLng: 9.7679, pickupAddress: pickup.address,
        pickupLandmark: pickup.landmark, dropoffAddress: dropoff.address, dropoffLandmark: "Derrière la boulangerie", distanceMeters: 6200, codAmount: 15000))

    private static let from = RidePlace(lat: 4.0511, lng: 9.7679, address: "Rue Joss, Akwa")
    private static let to = RidePlace(lat: 4.088, lng: 9.75, address: "Bonamoussadi, carrefour Kotto")

    static func ride(_ status: String) -> Ride {
        Ride(id: "r1", reference: "CO-7K3P9Q", category: "CAR", status: status, pickup: from, dropoff: to, note: "Devant la pharmacie du Port",
             priceXaf: 2000, driverEarningXaf: 1600, clientName: "Awa Ngo", clientPhone: "+237677123456")
    }

    static let rideOffer = RideOffer(offerId: "o2", secondsLeft: 30, distanceToPickupMeters: 450, category: "CAR", pickup: from, dropoff: to,
                                     note: "Devant la pharmacie du Port", distanceMeters: 6200, driverEarningXaf: 1600)

    static func doc(_ id: Int, _ code: String, _ name: String, _ state: String, pages: [DocPage], number: Bool = true, expiry: Bool = true) -> DocRequirement {
        DocRequirement(type: DocType(id: id, code: code, name: name, help: nil, mandatory: true, numberRequirement: number ? "REQUIRED" : "NONE",
                                     expiryRequired: expiry, pages: pages), submitted: nil, state: state)
    }

    static let twoSides = [DocPage(id: 1, name: "Recto", camera: "BACK"), DocPage(id: 2, name: "Verso", camera: "BACK")]

    static func file(_ status: String, name: Bool = true, cni: String = "OK", selfie: String = "OK") -> MyFile {
        MyFile(status: status, reason: nil, firstName: name ? "Jean" : nil, lastName: name ? "Mbarga" : nil, email: nil,
               documents: [doc(1, "CNI", "Carte nationale d'identité", cni, pages: twoSides),
                           doc(2, "SELFIE", "Selfie", selfie, pages: [DocPage(id: 3, name: "Votre visage", camera: "FRONT")], number: false, expiry: false)],
               complete: name && cni == "OK" && selfie == "OK", canWork: status == "ACTIVE", deadline: nil,
               country: name ? "CM" : nil, countries: [Country(code: "CM", name: "Cameroun"), Country(code: "GA", name: "Gabon")])
    }

    static let driverDocuments = [
        doc(3, "COURSE_PERMIS", "Permis de conduire", "OK", pages: twoSides),
        doc(4, "COURSE_CARTE_GRISE", "Carte grise", "OK", pages: twoSides),
        doc(5, "COURSE_ASSURANCE", "Assurance du véhicule", "MISSING", pages: [DocPage(id: 9, name: "Attestation", camera: "BACK")]),
        doc(6, "COURSE_VEHICULE", "Photos du véhicule", "MISSING", pages: [DocPage(id: 10, name: "Avant", camera: "BACK")], number: false, expiry: false),
    ]

    static func driver(_ status: String) -> DriverProfile {
        let ok = status == "APPROVED"
        return DriverProfile(available: true, status: status, reason: nil, category: "CAR", vehicle: "Toyota Corolla", color: "Jaune",
                             plate: "CE 123 AB", documentsReady: ok, canDrive: ok)
    }
}

/**
 Serveur simulé, en mémoire : il fait vivre une course du début à la fin comme le vrai (étapes dans l'ordre, code du
 client vérifié, propositions seulement en ligne). Le code du client est toujours 1234.
 */
final class DemoServer: ProService {
    var isOnline = false
    var networkUp = true
    var offer: Offer?
    var rideOffer: RideOffer?
    var current: Delivery?
    var ride: Ride?
    var file = Demo.file("ACTIVE")
    var driver = Demo.driver("NONE")
    var docs = Demo.driverDocuments
    /// Délai avant de répondre à l'attente d'une course (0 dans les tests).
    var offerDelay: Double = 0
    private(set) var received: [String] = []

    private func reach(_ what: String) throws {
        guard networkUp else { throw ApiError.offline }
        received.append(what)
    }

    private func wait(_ seconds: Double) async throws {
        if seconds > 0 { do { try await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000)) } catch { throw ApiError.offline } }
    }

    func report(_ r: Report) async throws {}
    func deleteAccount() async throws { try reach("delete-account") }
    func status() async throws -> CourierStatus { try reach("status"); return CourierStatus(online: isOnline) }
    func online(at: PointBody?) async throws { try reach("online"); isOnline = true }
    func goOffline() async throws { try reach("offline"); isOnline = false }
    func positions(_ points: [PointBody]) async throws { try reach("positions:\(points.count)") }

    func currentOffer(wait seconds: Int) async throws -> Offer? {
        try reach("offers")
        guard isOnline, let offer else { try await wait(Double(seconds)); return nil }
        try await wait(offerDelay)
        return offer
    }

    func accept(_ offerId: String) async throws -> Accepted {
        try reach("accept")
        guard offer?.offerId == offerId else { throw ApiError(status: 409, code: "offer-expired", message: "Cette course n'est plus disponible.") }
        offer = nil
        current = Demo.delivery(.assigned)
        return Accepted(deliveryId: "d1")
    }

    func decline(_ offerId: String) async throws { try reach("decline"); offer = nil }
    func assigned() async throws -> [DeliverySummary] {
        try reach("assigned")
        return current.map { [DeliverySummary(id: $0.id, status: $0.status)] } ?? []
    }

    func delivery(_ id: String) async throws -> Delivery {
        try reach("delivery")
        guard let current, current.id == id else { throw ApiError(status: 404, code: nil, message: "Course introuvable.") }
        return current
    }

    func step(_ id: String, _ action: String, body: Data) async throws -> Delivery {
        try reach(action)
        let allowed: [String: (from: Status, to: Status)] = [
            "pickup": (.assigned, .pickedUp), "depart": (.pickedUp, .inTransit), "deliver": (.inTransit, .delivered),
            "fail": (.inTransit, .failed), "retry": (.failed, .inTransit), "return": (.failed, .returned),
        ]
        guard var d = current, d.id == id, let move = allowed[action], d.status == move.from else {
            throw ApiError(status: 409, code: "invalid-transition", message: "Étape impossible.")
        }
        if action == "deliver", (try? JSONDecoder().decode(StepBody.self, from: body))?.code != "1234" {
            throw ApiError(status: 422, code: "wrong-code", message: "Code incorrect. Redemandez-le au client.")
        }
        d.status = move.to
        if action == "depart" || action == "retry" { d.deliveryAttempts = d.attempts + 1 }
        current = d
        return d
    }

    // ---- Dossier ----

    private func filled(_ doc: DocRequirement, _ up: DocUpload) -> DocRequirement {
        guard doc.type.code == up.code else { return doc }
        var d = doc
        d.state = "OK"
        d.submitted = DocSubmitted(id: "s", number: up.number, expiresOn: up.expiresOn)
        return d
    }

    func myFile() async throws -> MyFile { try reach("file"); return file }
    func saveProfile(_ body: ProfileBody) async throws -> MyFile {
        try reach("profile")
        file.firstName = body.firstName
        file.lastName = body.lastName
        file.email = body.email
        file.country = body.country
        return completed()
    }

    func uploadDocument(_ doc: DocUpload) async throws -> MyFile {
        try reach("document:\(doc.code):\(doc.pages.count)")
        file.documents = file.documents.map { filled($0, doc) }
        docs = docs.map { filled($0, doc) }
        driver.documentsReady = docs.allSatisfy { $0.state == "OK" }
        return completed()
    }

    private func completed() -> MyFile {
        file.complete = file.hasName && file.documents.allSatisfy { $0.state == "OK" }
        return file
    }

    func submitFile() async throws -> MyFile { try reach("submit"); file.status = "PENDING"; return file }

    // ---- Passagers ----

    func driverProfile() async throws -> DriverProfile { try reach("driver"); return driver }
    func driverDocuments() async throws -> DriverDocuments { DriverDocuments(documents: docs) }
    func submitDriver(_ body: DriverBody) async throws {
        try reach("submitDriver:\(body.plate)")
        driver.status = "PENDING"
        driver.category = body.category
        driver.vehicle = body.vehicle
        driver.color = body.color
        driver.plate = body.plate
    }

    func currentRideOffer(wait seconds: Int) async throws -> RideOffer? {
        try reach("rideOffers")
        guard isOnline, let rideOffer else { try await wait(Double(seconds)); return nil }
        try await wait(offerDelay)
        return rideOffer
    }

    func acceptRide(_ offerId: String) async throws -> Ride {
        try reach("acceptRide")
        rideOffer = nil
        let r = Demo.ride("ACCEPTED")
        ride = r
        return r
    }

    func declineRide(_ offerId: String) async throws { try reach("declineRide"); rideOffer = nil }
    func currentRide() async throws -> Ride? { try reach("ride"); return ride?.active == true ? ride : nil }
    func rideArrived(_ id: String) async throws -> Ride { try move("arrived", "ACCEPTED", "ARRIVED") }
    func startRide(_ id: String, code: String) async throws -> Ride {
        guard code == "1234" else { throw ApiError(status: 422, code: "ride-wrong-code", message: "Code incorrect. Redemandez-le au client.") }
        return try move("start", "ARRIVED", "ONGOING")
    }

    func completeRide(_ id: String) async throws -> Ride { try move("complete", "ONGOING", "COMPLETED") }
    func cancelRide(_ id: String, clientAbsent: Bool) async throws { try reach("cancelRide:\(clientAbsent)"); ride = nil }

    private func move(_ what: String, _ from: String, _ to: String) throws -> Ride {
        try reach(what)
        guard var r = ride, r.status == from else { throw ApiError(status: 409, code: "ride-invalid-step", message: "Étape impossible.") }
        r.status = to
        ride = r
        return r
    }
}
