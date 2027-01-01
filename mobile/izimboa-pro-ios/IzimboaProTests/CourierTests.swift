import XCTest
@testable import IzimboaPro

/// Le livreur, sa base et un serveur simulé : hors connexion rien n'est perdu, tout part dans l'ordre.
@MainActor
final class CourierTests: XCTestCase {
    private func make(_ server: DemoServer) -> (Courier, LocalStore, DemoServer) {
        let store = LocalStore(path: nil)
        return (Courier(api: server, store: store), store, server)
    }

    private func fix(_ i: Int = 0) -> Fix { Fix(lat: 4 + Double(i) / 1000, lng: 9.7, accuracy: 8, speed: nil, heading: nil, at: Date()) }

    /// En ligne, course acceptée.
    private func delivering() async throws -> (Courier, LocalStore, DemoServer) {
        let server = DemoServer()
        server.offer = Demo.offer
        let (c, store, _) = make(server)
        await c.goOnline()
        let offer = try await c.waitForOffer(seconds: 0)
        XCTAssertEqual(offer?.offerId, "o1")
        await c.accept()
        XCTAssertEqual(c.state.delivery?.status, .assigned)
        return (c, store, server)
    }

    // ---- Synchronisation ----

    func testSansReseauToutResteEtRepartDansLOrdre() async throws {
        let (c, store, server) = try await delivering()
        for i in 0..<450 { c.record(fix(i)) }
        server.networkUp = false
        await c.pickUp()
        await c.depart()
        XCTAssertEqual(c.state.delivery?.status, .inTransit, "l'écran avance sans réseau")
        XCTAssertNotNil(c.state.info)
        XCTAssertEqual(c.state.pendingActions, 2)
        XCTAssertEqual(c.sync.pending, 452)

        server.networkUp = true
        let before = server.received.count
        let sent = await c.sendNow()
        XCTAssertTrue(sent)
        XCTAssertEqual(c.sync.pending, 0)
        XCTAssertEqual(Array(server.received[before...]), ["positions:200", "positions:200", "positions:50", "pickup", "depart"])
        XCTAssertEqual(server.current?.status, .inTransit)
        XCTAssertEqual(store.pendingActions(), 0)
    }

    func testUnRefusDuServeurNeBloquePasLaFile() async throws {
        let (c, _, server) = try await delivering()
        server.networkUp = false
        await c.pickUp()
        server.networkUp = true
        server.current = nil // course retirée par l'équipe entre-temps
        let sent = await c.sendNow()
        XCTAssertTrue(sent)
        XCTAssertEqual(c.state.pendingActions, 0)
    }

    func testEnvoisSimultanesSansDoublon() async throws {
        let (c, _, server) = try await delivering()
        c.record(fix())
        let before = server.received.count
        async let a = c.sendNow()
        async let b = c.sendNow()
        _ = await (a, b)
        XCTAssertEqual(Array(server.received[before...]), ["positions:1"])
    }

    func testRedemarrageHorsReseau() async throws {
        let (c, store, server) = try await delivering()
        server.networkUp = false
        await c.pickUp()
        let restarted = Courier(api: server, store: store)
        XCTAssertTrue(restarted.state.online)
        XCTAssertEqual(restarted.state.delivery?.status, .pickedUp)
        XCTAssertEqual(restarted.state.pendingActions, 1)
        server.networkUp = true
        await restarted.resync()
        XCTAssertEqual(server.current?.status, .pickedUp)
    }

    // ---- Colis ----

    func testLivraisonComplete() async throws {
        let (c, _, server) = try await delivering()
        c.record(fix())
        await c.pickUp()
        await c.depart()
        await c.deliver("9999")
        XCTAssertEqual(c.state.message, "Code incorrect. Redemandez-le au client.")
        XCTAssertEqual(c.state.delivery?.status, .inTransit)
        server.networkUp = false
        await c.deliver("1234")
        XCTAssertEqual(c.state.message, Courier.needNetwork)
        server.networkUp = true
        await c.deliver("1234")
        XCTAssertEqual(c.state.delivery?.status, .delivered)
        try await c.refreshDelivery()
        XCTAssertEqual(c.state.delivery?.status, .delivered, "l'écran « réussie » reste jusqu'à sa fermeture")
        c.closeFinishedDelivery()
        XCTAssertNil(c.state.delivery)
    }

    func testEchecPuisRetour() async throws {
        let (c, _, server) = try await delivering()
        await c.pickUp()
        await c.depart()
        await c.fail("Destinataire absent")
        await c.retry()
        XCTAssertEqual(c.state.delivery?.attempts, 2)
        await c.fail("Refuse le colis")
        await c.returnToSender()
        XCTAssertEqual(server.current?.status, .returned)
    }

    func testAnnulationParLEquipe() async throws {
        let (c, _, server) = try await delivering()
        server.current = nil
        try await c.refreshDelivery()
        XCTAssertNil(c.state.delivery)
    }

    // ---- Propositions ----

    func testUnePropositionSonneUneSeuleFois() async throws {
        let server = DemoServer()
        server.offer = Demo.offer
        let (c, _, _) = make(server)
        await c.goOnline()
        let first = try await c.waitForOffer(seconds: 0)
        let second = try await c.waitForOffer(seconds: 0)
        XCTAssertNotNil(first)
        XCTAssertNil(second)
        c.offerExpired()
        XCTAssertNil(c.state.offer)
        let late = try await c.waitForOffer(seconds: 0) // le serveur ne l'a pas encore retirée
        XCTAssertNil(late)
        XCTAssertNil(c.state.offer)
    }

    func testCourseDejaPrise() async throws {
        let server = DemoServer()
        server.offer = Demo.offer
        let (c, _, _) = make(server)
        await c.goOnline()
        _ = try await c.waitForOffer(seconds: 0)
        server.offer = nil
        await c.accept()
        XCTAssertNil(c.state.offer, "ne sonne plus")
        XCTAssertEqual(c.state.message, "Cette course n'est plus disponible.")
    }

    func testRienHorsLigne() async throws {
        let server = DemoServer()
        let (c, _, _) = make(server)
        server.networkUp = false
        await c.goOnline()
        XCTAssertFalse(c.state.online)
        XCTAssertNotNil(c.state.message)
        server.networkUp = true
        await c.goOnline()
        XCTAssertTrue(c.state.online)
        server.networkUp = false
        await c.goOffline()
        XCTAssertFalse(c.state.online)
        XCTAssertTrue(server.isOnline)
        server.networkUp = true
        await c.sendNow()
        XCTAssertFalse(server.isOnline, "le serveur est prévenu au retour du réseau")
    }

    // ---- Passagers ----

    func testTrajetComplet() async throws {
        let server = DemoServer()
        server.rideOffer = Demo.rideOffer
        let (c, store, _) = make(server)
        await c.goOnline()
        _ = try await c.waitForRide(seconds: 0)
        await c.acceptRide()
        XCTAssertEqual(c.state.ride?.status, "ACCEPTED")
        XCTAssertTrue(c.state.working)
        await c.rideArrived()
        await c.startRide("0000")
        XCTAssertEqual(c.state.ride?.status, "ARRIVED")
        XCTAssertNotNil(c.state.message)
        await c.startRide("1234")
        XCTAssertEqual(Courier(api: server, store: store).state.ride?.status, "ONGOING", "retrouvé après un redémarrage")
        await c.completeRide()
        XCTAssertEqual(c.state.ride?.status, "COMPLETED")
        await c.refreshRide()
        XCTAssertEqual(c.state.ride?.status, "COMPLETED")
        c.closeFinishedRide()
        XCTAssertNil(c.state.ride)
    }

    func testTrajetAnnuleParLeClient() async throws {
        let server = DemoServer()
        server.rideOffer = Demo.rideOffer
        let (c, _, _) = make(server)
        await c.goOnline()
        _ = try await c.waitForRide(seconds: 0)
        await c.acceptRide()
        server.networkUp = false
        await c.refreshRide()
        XCTAssertEqual(c.state.ride?.status, "ACCEPTED", "sans réseau, rien ne change")
        server.networkUp = true
        server.ride = nil
        await c.refreshRide()
        XCTAssertEqual(c.state.ride?.status, "CANCELLED")
    }

    func testClientAbsent() async throws {
        let server = DemoServer()
        server.rideOffer = Demo.rideOffer
        let (c, _, _) = make(server)
        await c.goOnline()
        _ = try await c.waitForRide(seconds: 0)
        await c.acceptRide()
        await c.rideArrived()
        await c.cancelRide(clientAbsent: true)
        XCTAssertNil(c.state.ride)
        XCTAssertEqual(server.received.last, "cancelRide:true")
        XCTAssertEqual(c.state.info, "Trajet annulé : client absent.")
    }

    // ---- Dossier ----

    func testDrapeauDuPays() { XCTAssertEqual(Country(code: "CM", name: "Cameroun").label, "🇨🇲 Cameroun") }

    func testDossierJusquALActivation() async {
        let server = DemoServer()
        server.file = Demo.file("DRAFT", name: false, cni: "MISSING", selfie: "MISSING")
        var courier = false
        let f = CourierFile(api: server, isCourier: { courier }, reloadRoles: { courier = true })
        await f.refresh()
        _ = await f.saveProfile(" Jean ", "Mbarga", "", country: "CM")
        XCTAssertEqual(f.file?.country, "CM")
        XCTAssertEqual(f.file?.firstName, "Jean")
        XCTAssertNil(f.file?.email)
        _ = await f.upload(DocUpload(code: "CNI", number: "1", expiresOn: "2030-01-01", pages: [1: Data(), 2: Data()]))
        XCTAssertEqual(f.file?.complete, false)
        _ = await f.upload(DocUpload(code: "SELFIE", number: nil, expiresOn: nil, pages: [3: Data()]))
        XCTAssertEqual(f.file?.complete, true)
        _ = await f.submit()
        XCTAssertEqual(f.file?.status, "PENDING")
        XCTAssertFalse(courier)
        server.file.status = "ACTIVE"
        await f.refresh()
        XCTAssertTrue(courier, "dossier validé : le jeton est renouvelé")
        server.networkUp = false
        let ok = await f.refresh()
        XCTAssertFalse(ok)
        XCTAssertNil(f.message, "relecture silencieuse")
    }

    // ---- Base du téléphone ----

    func testBaseSurDisque() async {
        let path = NSTemporaryDirectory() + "test-\(UUID().uuidString).db"
        var store: LocalStore? = LocalStore(path: path)
        for i in 0..<10 { store?.addPosition(PointBody(fix(i))) }
        store?.trimPositions(max: 4)
        XCTAssertEqual(store?.pendingPositions(), 4)
        XCTAssertEqual(store?.oldestPositions(1).first?.point.lat ?? 0, 4.006, accuracy: 1e-9)
        store?.enqueue("pickup", deliveryId: "d1", body: Data(#"{"é":1}"#.utf8))
        store?.put("delivery", Demo.delivery(.inTransit))
        store = nil
        let again = LocalStore(path: path)
        XCTAssertEqual(again.nextOutgoing()?.body, Data(#"{"é":1}"#.utf8))
        XCTAssertEqual(again.get("delivery", Delivery.self), Demo.delivery(.inTransit))
        again.clear()
        XCTAssertEqual(again.pendingActions() + again.pendingPositions(), 0)
        XCTAssertNil(again.get("delivery", Delivery.self))
    }

    func testBaseAbimeeRecreee() async throws {
        let path = NSTemporaryDirectory() + "test-\(UUID().uuidString).db"
        try Data(repeating: 7, count: 4096).write(to: URL(fileURLWithPath: path))
        let store = LocalStore(path: path)
        store.enqueue("pickup", deliveryId: "d1", body: Data("{}".utf8))
        XCTAssertEqual(store.pendingActions(), 1)
    }
}
