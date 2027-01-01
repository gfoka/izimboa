import XCTest
@testable import Izimboa

final class FormatTests: XCTestCase {
    func testPhones() {
        XCTAssertTrue(isCameroonPhone("6 99 12 34 56"))
        XCTAssertTrue(isCameroonPhone("+237699123456"))
        XCTAssertTrue(isCameroonPhone("233 42 12 34"))
        XCTAssertFalse(isCameroonPhone("12345"))
        XCTAssertFalse(isCameroonPhone("599123456"))
        XCTAssertEqual(formatPhone("699123456"), "+237 6 99 12 34 56")
        XCTAssertEqual(formatPhone("+237 699-12-34-56"), "+237 6 99 12 34 56")
    }

    func testMoney() {
        XCTAssertEqual(fcfa(1725), "1\u{00A0}725\u{00A0}FCFA")
        XCTAssertEqual(fcfa(500), "500\u{00A0}FCFA")
        XCTAssertEqual(km(4.21), "4,2")
    }

    func testPlaceLabel() {
        XCTAssertEqual(placeLabel(Place(name: "Carrefour Kotto", detail: "Kotto, Douala", lat: 0, lng: 0)), "Carrefour Kotto, Douala")
        XCTAssertEqual(placeLabel(Place(name: "Douala", detail: "Douala", lat: 0, lng: 0)), "Douala")
    }

    func testDates() {
        XCTAssertEqual(formatTime("2026-12-23T09:12:00Z"), "10:12")
        XCTAssertEqual(formatTime("2026-12-23T09:12:00.123Z"), "10:12")
    }

    func testDecodeDelivery() throws {
        let json = """
        {"id":"a","reference":"IZ-1","status":"CREATED","pickup":{"lat":4.0,"lng":9.7},"dropoff":{"lat":4.1,"lng":9.8,"address":"Akwa"},
         "pricing":{"basePrice":1500,"totalFee":1500},"unknownField":true}
        """
        let d = try JSONDecoder().decode(Delivery.self, from: Data(json.utf8))
        XCTAssertEqual(d.price.totalFee, 1500)
        XCTAssertEqual(d.dropoff.address, "Akwa")
        let places = try JSONDecoder().decode([Place].self, from: Data(#"[{"name":"Kotto","lat":4,"lng":9}]"#.utf8))
        XCTAssertEqual(places.first?.detail, "")
    }

    @MainActor func testJwtRoles() {
        // {"realm_access":{"roles":["client","vendeur"]}}
        let payload = Data(#"{"realm_access":{"roles":["client","vendeur"]},"given_name":"Awa"}"#.utf8).base64URL
        let token = "x.\(payload).y"
        let s = Auth.session(of: Tokens(accessToken: token, refreshToken: nil, idToken: token, expiresAt: Date()))
        XCTAssertEqual(s.roles, ["client", "vendeur"])
        XCTAssertEqual(s.name, "Awa")
        XCTAssertNil(s.phone)
    }

    func testRentalEstimate() {
        let car = Demo.cars[0]
        XCTAssertEqual(car.estimate(.day, 3, withDriver: false), 180_000)
        XCTAssertEqual(car.estimate(.day, 3, withDriver: true), 210_000)
        XCTAssertNil(car.estimate(.hour, 3, withDriver: false))
        XCTAssertEqual(RentalUnit.month.duration(2), "2 mois")
        XCTAssertEqual(isoDay(parseDay("2027-01-04")!), "2027-01-04")
    }

    func testDecodeRide() throws {
        let json = """
        {"id":"a","reference":"CO-1","category":"MOTO","status":"NO_DRIVER","pickup":{"lat":4.0,"lng":9.7,"address":"Akwa"},
         "dropoff":{"lat":4.1,"lng":9.8,"address":"Kotto"},"distanceMeters":4200,"priceXaf":1000,"canCancel":false,"unknownField":true}
        """
        let r = try JSONDecoder().decode(Ride.self, from: Data(json.utf8))
        XCTAssertFalse(r.active)
        XCTAssertEqual(r.label, "Aucun chauffeur disponible")
        XCTAssertEqual(distanceText(r.distanceMeters), "4,2 km")
    }

    /// Une police absente ne provoque aucune erreur : iOS affiche la sienne à la place, sans prévenir.
    func testFontsAreEmbedded() {
        for name in ["Outfit-SemiBold", "Outfit-Bold", "Outfit-ExtraBold", "Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold"] {
            XCTAssertNotNil(UIFont(name: name, size: 17), name)
        }
    }
}
