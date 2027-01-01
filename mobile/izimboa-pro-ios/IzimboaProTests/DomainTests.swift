import XCTest
#if canImport(UIKit)
import UIKit
#endif
@testable import IzimboaPro

final class DomainTests: XCTestCase {
    func testUneSeuleActionParEtape() {
        XCTAssertEqual(Status.assigned.nextAction, .pickUp)
        XCTAssertEqual(Status.pickedUp.nextAction, .depart)
        XCTAssertEqual(Status.inTransit.nextAction, .enterCode)
        XCTAssertEqual(Status.failed.nextAction, .afterFailure)
        XCTAssertEqual(Status.delivered.nextAction, NextAction.none)
        XCTAssertTrue(Status.assigned.headingToPickup)
        XCTAssertFalse(Status.inTransit.headingToPickup)
        XCTAssertTrue(Status.failed.isActive)
        XCTAssertFalse(Status.delivered.isActive)
    }

    func testFormats() {
        XCTAssertEqual(fcfa(12775), "12\u{00A0}775\u{00A0}FCFA")
        XCTAssertEqual(fcfa(650), "650\u{00A0}FCFA")
        XCTAssertEqual(distanceText(600), "600\u{00A0}m")
        XCTAssertEqual(distanceText(1450), "1,5\u{00A0}km")
        XCTAssertEqual(digits("+237 6 99 12 34 56"), "237699123456")
        XCTAssertEqual(formatPhone("+237699123456"), "+237 6 99 12 34 56")
        XCTAssertEqual(formatPhone("+33612345678"), "+33612345678")
        XCTAssertEqual(frenchDay("2027-01-04"), "04/01/2027")
        XCTAssertEqual(isoDay(parseDay("2027-01-04")!), "2027-01-04")
        XCTAssertEqual(isoInstant(Date(timeIntervalSince1970: 0)), "1970-01-01T00:00:00.000Z")
    }

    func testCompteARebours() {
        let t = Date()
        XCTAssertEqual(remaining(30, since: t, now: t.addingTimeInterval(12.4)), 18)
        XCTAssertEqual(remaining(30, since: t, now: t.addingTimeInterval(40)), 0)
    }

    /// 0,001° de latitude ≈ 111 m.
    func testChoixDesPositions() {
        let t = Date()
        func fix(_ meters: Double, _ seconds: Double, accuracy: Double = 10) -> Fix {
            Fix(lat: 4 + meters / 111_195, lng: 9.7, accuracy: accuracy, speed: nil, heading: nil, at: t.addingTimeInterval(seconds))
        }
        var working = FixFilter()
        XCTAssertTrue(working.keep(fix(0, 0), working: true))
        XCTAssertFalse(working.keep(fix(5, 10), working: true), "à l'arrêt : rien")
        XCTAssertTrue(working.keep(fix(20, 12), working: true))
        XCTAssertFalse(working.keep(fix(60, 13), working: true), "au plus un point toutes les 3 s")
        XCTAssertFalse(working.keep(fix(400, 20, accuracy: 900), working: true), "position trop vague")
        var waiting = FixFilter()
        XCTAssertTrue(waiting.keep(fix(0, 0), working: false))
        XCTAssertFalse(waiting.keep(fix(200, 10), working: false))
        XCTAssertTrue(waiting.keep(fix(200, 31), working: false))
        XCTAssertFalse(waiting.keep(fix(200, 70), working: false))
        XCTAssertTrue(waiting.keep(fix(200, 92), working: false))
    }

    /// Réponses telles que le serveur les envoie : champs en plus, champs absents.
    func testReponsesDuServeur() throws {
        let delivery = """
        {"id":"a","reference":"IZ-1","status":"ASSIGNED","pickup":{"lat":4.0,"lng":9.7,"address":"Akwa","landmark":null},"pickupPhone":"+237699000001",
         "dropoff":{"lat":4.1,"lng":9.8,"address":"Kotto"},"recipientName":"Awa","recipientPhone":"+237677123456","express":false,"distanceKm":6.2,
         "pricing":{"basePrice":1500,"codAmount":0,"totalFee":1500,"feePayment":"PREPAID"},"unknownField":true}
        """
        let d = try JSONDecoder().decode(Delivery.self, from: Data(delivery.utf8))
        XCTAssertEqual(d.status, .assigned)
        XCTAssertEqual(d.attempts, 0)
        let offer = """
        {"offerId":"o","secondsLeft":27,"distanceToPickupMeters":450,"courierEarning":975,"delivery":{"id":"a","reference":"IZ-1","express":true,
         "pickupLat":4.0,"pickupLng":9.7,"pickupAddress":"Akwa","dropoffAddress":"Kotto","distanceMeters":6200,"courseFee":1500,"codAmount":15000}}
        """
        XCTAssertEqual(try JSONDecoder().decode(Offer.self, from: Data(offer.utf8)).courierEarning, 975)
    }

    func testErreursDuServeur() {
        let refused = Api.problem(422, Data(#"{"code":"wrong-code","detail":"Code incorrect."}"#.utf8))
        XCTAssertEqual(refused.message, "Code incorrect.")
        XCTAssertFalse(refused.retryable)
        XCTAssertEqual(Api.problem(403, Data()).message, "Votre compte n'est pas encore activé comme livreur.")
        XCTAssertTrue(Api.problem(503, Data("<html>".utf8)).retryable)
        XCTAssertTrue(Api.problem(401, Data()).retryable)
    }

    func testDocumentEnvoyeParPages() {
        let doc = DocUpload(code: "CNI", number: "123", expiresOn: nil, pages: [2: Data("BB".utf8), 1: Data("AA".utf8)])
        let form = String(decoding: multipart(doc, boundary: "b"), as: UTF8.self)
        XCTAssertTrue(form.contains("name=\"number\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n123\r\n"))
        XCTAssertFalse(form.contains("expiresOn"))
        XCTAssertTrue(form.contains("name=\"page-1\"; filename=\"page-1.jpg\"\r\nContent-Type: image/jpeg\r\n\r\nAA\r\n--b\r\n"))
        XCTAssertTrue(form.hasSuffix("BB\r\n--b--\r\n"))
    }

    #if canImport(UIKit)
    func testPolicesEmbarquees() {
        for name in ["Outfit-SemiBold", "Outfit-Bold", "Outfit-ExtraBold", "Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold"] {
            XCTAssertNotNil(UIFont(name: name, size: 16), name)
        }
    }
    #endif
}
