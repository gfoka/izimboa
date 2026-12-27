import XCTest

/// Captures des écrans en mode démonstration (aucun réseau), pour la fiche App Store et la relecture.
final class ScreenshotTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    private func shot(_ screen: String, _ name: String, wait: TimeInterval = 4) {
        let app = XCUIApplication()
        app.launchArguments = ["-demoScreen", screen]
        app.launch()
        sleep(UInt32(wait))
        let image = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: image)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        if let dir = ProcessInfo.processInfo.environment["SCREENS_DIR"] {
            try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
            try? image.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
        }
        app.terminate()
    }

    func test1Accueil() { shot("home", "1-accueil") }
    func test2Colis() { shot("parcel", "2-colis") }
    func test3Suivi() { shot("delivery", "3-suivi", wait: 6) }
    func test4Envois() { shot("deliveries", "4-envois") }
    func test5Course() { shot("course", "5-course") }
    func test5bTrajet() { shot("newRide", "5b-trajet") }
    func test5cSuiviTrajet() { shot("ride", "5c-suivi-trajet", wait: 6) }
    func test5dCatalogue() { shot("catalog", "5d-catalogue") }
    func test5eVoiture() { shot("car", "5e-voiture") }
    func test5fDemande() { shot("rentCar", "5f-demande") }
    func test5gOffre() { shot("rental", "5g-offre") }
    func test5hMesVoitures() { shot("myCars", "5h-mes-voitures") }
    func test6Compte() { shot("account", "6-compte") }
    func test7Connexion() { shot("login", "7-connexion") }
}
