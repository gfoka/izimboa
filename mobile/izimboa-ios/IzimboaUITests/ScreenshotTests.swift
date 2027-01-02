import XCTest

/// Captures des écrans en mode démonstration (aucun réseau), pour la fiche App Store et la relecture.
final class ScreenshotTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    private func shot(_ screen: String, _ name: String, wait: TimeInterval = 4, largeText: Bool = false) {
        let app = XCUIApplication()
        app.launchArguments = ["-demoScreen", screen]
        // Taille de texte agrandie dans les réglages : rien ne doit être coupé.
        if largeText { app.launchArguments += ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryXXXL"] }
        app.launch()
        // Sur une machine lente, l'application met parfois plus de temps à s'afficher que le délai ci-dessous.
        XCTAssertTrue(app.staticTexts.firstMatch.waitForExistence(timeout: 180), "Écran vide : \(screen)")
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
    func test8Bientot() { shot("soon", "8-bientot") }
    func test8bRestaurants() { shot("food", "8b-restaurants") }
    func test8cCarte() { shot("menu", "8c-carte") }
    func test8dPanier() { shot("basket", "8d-panier") }
    func test8eRepas() { shot("meal", "8e-repas", wait: 6) }
    func test9TexteAgrandi() {
        shot("home", "9-texte-agrandi-accueil", largeText: true)
        shot("ride", "9-texte-agrandi-trajet", wait: 6, largeText: true)
        shot("menu", "9-texte-agrandi-carte", largeText: true)
        shot("newRide", "9-texte-agrandi-commande", largeText: true)
    }
}
