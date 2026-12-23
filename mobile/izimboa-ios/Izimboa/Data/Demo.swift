import Foundation

/// Données de démonstration, pour les captures d'écran de la fiche App Store (aucun appel réseau).
enum Demo {
    static let session = Session(name: "Awa", phone: "+237699123456", roles: [])

    static let delivery = Delivery(
        id: "demo-1", reference: "IZ-48213", status: "IN_TRANSIT", trackingUrl: "https://delivery.izimboa.com/suivi/?id=demo",
        pickup: Stop(lat: 4.0511, lng: 9.7679, address: "Akwa, Douala", landmark: "Immeuble Kassap, 2e étage"),
        pickupPhone: "+237699123456",
        dropoff: Stop(lat: 4.0735, lng: 9.7438, address: "Bonamoussadi, Douala", landmark: "Derrière la boulangerie"),
        recipientName: "Paul Ndjock", recipientPhone: "+237677123456", packageDescription: "Paire de chaussures",
        express: false, distanceKm: 4.2,
        pricing: Pricing(basePrice: 1500, expressSurcharge: 0, codAmount: 15000, codCommission: 225, totalFee: 1725),
        handoverCode: "4821", courierId: "c1", createdAt: "2026-12-23T09:12:00Z",
        timeline: [Event(status: "CREATED", at: "2026-12-23T09:12:00Z"), Event(status: "ASSIGNED", at: "2026-12-23T09:14:00Z"),
                   Event(status: "PICKED_UP", at: "2026-12-23T09:31:00Z"), Event(status: "IN_TRANSIT", at: "2026-12-23T09:33:00Z")])

    static let summaries = [
        DeliverySummary(id: "demo-1", reference: "IZ-48213", status: "IN_TRANSIT", dropoffAddress: "Bonamoussadi, Douala", recipientName: "Paul Ndjock", createdAt: "2026-12-23T09:12:00Z"),
        DeliverySummary(id: "demo-2", reference: "IZ-48107", status: "DELIVERED", dropoffAddress: "Bastos, Yaoundé", recipientName: "Clarisse", createdAt: "2026-12-21T15:40:00Z"),
        DeliverySummary(id: "demo-3", reference: "IZ-47995", status: "DELIVERED", dropoffAddress: "Makepe, Douala", recipientName: "Boutique Mama Rose", createdAt: "2026-12-19T11:05:00Z"),
    ]
}

final class DemoService: IzimboaService {
    func places(_ query: String, near: LatLng?, quick: Bool) async throws -> [Place] {
        [Place(name: "Carrefour Kotto", detail: "Kotto, Douala", lat: 4.0703, lng: 9.7676),
         Place(name: "Kotto Bloc", detail: "Douala", lat: 4.0721, lng: 9.7702)]
    }
    func resolveLocation(_ text: String) async throws -> LatLng { LatLng(lat: 4.05, lng: 9.70) }
    func quote(_ body: QuoteBody) async throws -> Quote {
        Quote(distanceKm: 4.2, basePrice: 1500, expressSurcharge: body.express ? 500 : 0, codCommission: 0, total: body.express ? 2000 : 1500)
    }
    func create(_ body: NewDelivery, idempotencyKey: String) async throws -> Delivery { Demo.delivery }
    func mine() async throws -> [DeliverySummary] { Demo.summaries }
    func delivery(_ id: String) async throws -> Delivery { Demo.delivery }
    func courierPosition(_ id: String) async throws -> LivePosition? { LivePosition(lat: 4.064, lng: 9.752) }
    func cancel(_ id: String) async throws -> Delivery { Demo.delivery }
}
