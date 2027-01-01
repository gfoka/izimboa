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

    // Course
    static let config = RideConfig(ridesOpen: false, rentalsOpen: true, testing: false)
    static let ride = Ride(
        id: "demo-r1", reference: "CO-7K3P9Q", category: "CAR", status: "ACCEPTED", pickup: RidePlace(lat: 4.0511, lng: 9.7679, address: "Akwa, Douala"),
        dropoff: RidePlace(lat: 4.0735, lng: 9.7438, address: "Bonamoussadi, Douala"), note: "Devant la pharmacie", distanceMeters: 4200, priceXaf: 2000,
        startCode: "4821", driver: RideDriver(name: "Jean M.", phone: "+237677123456", vehicle: "Toyota Corolla", color: "Jaune", plate: "CE 123 AB", rating: 4.8),
        canCancel: true, createdAt: "2026-12-23T09:12:00Z")
    static let cars = [
        RentalCar(id: "demo-v1", name: "Toyota Prado", description: "Idéale pour la route de Kribi.", city: "Douala", seats: 7, category: "suv", year: 2019,
                  transmission: "automatic", airConditioning: true, driverOption: "OPTIONAL", dayPriceXaf: 60000, monthPriceXaf: 1_200_000,
                  driverDayXaf: 10000, driverMonthXaf: 200_000, availableFrom: "2026-12-01", availableTo: "2027-02-28", hasPhoto: false),
        RentalCar(id: "demo-v2", name: "Toyota Corolla", city: "Yaoundé", seats: 5, category: "berline", year: 2016, transmission: "manual",
                  airConditioning: true, driverOption: "REQUIRED", hourPriceXaf: 5000, dayPriceXaf: 30000, driverHourXaf: 0, driverDayXaf: 0, hasPhoto: false),
    ]
    static let rental = Rental(
        id: "demo-l1", reference: "LO-7K3P9Q", vehicleId: "demo-v1", vehicleName: "Toyota Prado", unit: "DAY", quantity: 3, startAt: "2027-01-04T07:00:00Z",
        endAt: "2027-01-07T07:00:00Z", withDriver: true, drivenBy: DrivenBy(name: "Jean Mbarga", permit: "LT-12345"), pickupAddress: "Akwa, Douala",
        estimateXaf: 210_000, status: "PROPOSED", priceXaf: 200_000, depositXaf: 100_000, conditions: "Carburant à votre charge.")
    static let owned = OwnedCar(
        id: "demo-o1", name: "Toyota Prado", city: "Douala", plate: "LT 123 AB", driverOption: "OPTIONAL", dayPriceXaf: 60000, availableFrom: "2026-12-01",
        availableTo: "2027-02-28", status: "DRAFT", active: true, photos: ["VEHICLE"], missingPhotos: ["REGISTRATION", "OWNER_ID"])

    // Manger
    static let place = Picked(at: LatLng(lat: 4.06, lng: 9.765), label: "Bonanjo, Douala")
    static let menu = RestaurantMenu(
        restaurant: Restaurant(id: "demo-m1", name: "Chez Mama", cuisine: "Camerounaise", description: "Cuisine du jour, faite maison.", address: "Rue Joss, Akwa",
                               open: true, prepMinutes: 25, rating: 4.6, ratingCount: 32, distanceMeters: 1400, deliveryFeeXaf: 1000),
        dishes: [Dish(id: "p1", section: "Plats", name: "Ndolè viande et plantain", description: "Plantain mûr ou vert", priceXaf: 2500, available: true),
                 Dish(id: "p2", section: "Plats", name: "Poulet DG", priceXaf: 3500, available: true),
                 Dish(id: "p3", section: "Plats", name: "Eru", priceXaf: 2000, available: false),
                 Dish(id: "p4", section: "Boissons", name: "Jus de bissap", priceXaf: 500, available: true)])
    static let basket = Basket(menu: menu, quantities: ["p1": 2, "p4": 1])
    static let meal = FoodOrder(
        id: "demo-c1", reference: "MA-7K3P9Q", version: 3, status: "ON_THE_WAY",
        restaurant: OrderPlace(name: "Chez Mama", phone: "+237699000001", lat: 4.0511, lng: 9.7679, address: "Rue Joss, Akwa"),
        lines: [OrderLine(name: "Ndolè viande et plantain", quantity: 2, priceXaf: 2500), OrderLine(name: "Jus de bissap", quantity: 1, priceXaf: 500)],
        mealsXaf: 5500, deliveryFeeXaf: 1000, totalXaf: 6500, dropoff: OrderDropoff(lat: 4.06, lng: 9.765, address: "Bonanjo, Douala", landmark: "Portail bleu"),
        deliveryStep: "ON_THE_WAY", courier: OrderCourier(name: "Jean M.", phone: "+237677123456"), handoverCode: "4821", canCancel: false,
        createdAt: "2027-01-04T12:05:00Z", readyAt: "2027-01-04T12:30:00Z")
}

final class DemoService: IzimboaService {
    func deleteAccount() async throws {}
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

    func rideConfig() async throws -> RideConfig { Demo.config }
    func rideQuote(_ body: RideQuoteBody) async throws -> RideQuote {
        RideQuote(distanceMeters: 4200, options: [RideOption(category: "MOTO", priceXaf: 1000), RideOption(category: "CAR", priceXaf: 2000)])
    }
    func createRide(_ body: NewRide, idempotencyKey: String) async throws -> Ride { Demo.ride }
    func rides() async throws -> [Ride] { [] }
    func ride(_ id: String) async throws -> Ride { Demo.ride }
    func driverPosition(_ id: String) async throws -> LivePosition? { LivePosition(lat: 4.056, lng: 9.772) }
    func cancelRide(_ id: String) async throws -> Ride { Demo.ride }
    func rateRide(_ id: String, _ body: RatingBody) async throws -> Ride { Demo.ride }
    func cars(_ period: RentalPeriod, city: String?) async throws -> [RentalCar] { Demo.cars.filter { city == nil || $0.city == city } }
    func createRental(_ body: NewRental, idempotencyKey: String) async throws -> Rental { Demo.rental }
    func rentals() async throws -> [Rental] { [Demo.rental] }
    func rental(_ id: String) async throws -> Rental { Demo.rental }
    func acceptRental(_ id: String) async throws -> Rental { Demo.rental }
    func cancelRental(_ id: String) async throws -> Rental { Demo.rental }
    func myCars() async throws -> [OwnedCar] { [Demo.owned] }
    func saveCar(_ id: String?, _ body: CarBody) async throws -> OwnedCar { Demo.owned }
    func uploadCarPhoto(_ id: String, kind: String, jpeg: Data) async throws -> OwnedCar { Demo.owned }
    func submitCar(_ id: String) async throws -> OwnedCar { Demo.owned }

    // Fermé, comme pour le public : les images de la fiche App Store ne montrent pas Manger.
    func foodConfig() async throws -> FoodConfig { FoodConfig(open: false, testing: false) }
    func restaurants(near at: LatLng) async throws -> [Restaurant] { [Demo.menu.restaurant] }
    func menu(_ id: String, near at: LatLng) async throws -> RestaurantMenu { Demo.menu }
    func createOrder(_ body: NewFoodOrder, idempotencyKey: String) async throws -> FoodOrder { Demo.meal }
    func foodOrders() async throws -> [FoodOrder] { [Demo.meal] }
    func foodOrder(_ id: String, known: Int64?) async throws -> FoodOrder { Demo.meal }
    func mealPosition(_ id: String) async throws -> LivePosition? { LivePosition(lat: 4.056, lng: 9.772) }
    func cancelOrder(_ id: String) async throws -> FoodOrder { Demo.meal }
    func rateOrder(_ id: String, _ body: RatingBody) async throws -> FoodOrder { Demo.meal }
}
