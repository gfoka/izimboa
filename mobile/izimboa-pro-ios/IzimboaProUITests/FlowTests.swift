import XCTest

/// Parcours complets et captures, avec le serveur simulé (aucun réseau).
final class FlowTests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() { continueAfterFailure = false }

    private func open(_ screen: String) {
        app = XCUIApplication()
        app.launchArguments = ["-demoScreen", screen]
        app.launch()
    }

    private func shot(_ name: String) {
        Thread.sleep(forTimeInterval: 0.7) // fin des animations
        let image = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: image)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        guard let dir = ProcessInfo.processInfo.environment["SCREENS_DIR"] else { return }
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        try? image.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
    }

    private func button(_ label: String) -> XCUIElement { app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", label)).firstMatch }

    private func tap(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        let b = button(label)
        XCTAssertTrue(b.waitForExistence(timeout: 15), "« \(label) » introuvable", file: file, line: line)
        b.tap()
    }

    private func see(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        let t = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
        XCTAssertTrue(t.waitForExistence(timeout: 15), "« \(text) » introuvable", file: file, line: line)
    }

    private func type(_ code: String) { for c in code { app.buttons[String(c)].tap() } }

    private func fill(_ label: String, _ text: String) {
        let f = app.textFields[label]
        XCTAssertTrue(f.waitForExistence(timeout: 10), "champ « \(label) » introuvable")
        f.tap()
        f.typeText(text + "\n")
    }

    // ---- Parcours ----

    func testLivraisonDuDebutALaFin() {
        open("flow-delivery")
        tap("Passer en ligne")
        see("NOUVELLE COURSE")
        tap("ACCEPTER")
        see("ALLEZ RAMASSER LE COLIS")
        tap("J'AI RAMASSÉ LE COLIS")
        tap("JE PARS LIVRER")
        tap("Signaler un problème")
        shot("6b-probleme")
        tap("Destinataire absent")
        see("Échec signalé")
        tap("NOUVELLE TENTATIVE")
        tap("ARRIVÉ : SAISIR LE CODE")
        see("Code du client")
        type("9999")
        tap("VALIDER LA LIVRAISON")
        see("Code incorrect")
        type("12")
        shot("6c-code")
        type("34")
        tap("VALIDER LA LIVRAISON")
        see("Livraison réussie")
        tap("TERMINER")
        tap("En ligne, toucher pour arrêter")
        see("Vous êtes hors ligne")
    }

    func testPassagerDuDebutALaFin() {
        open("flow-ride")
        tap("Passer en ligne")
        see("NOUVEAU PASSAGER")
        tap("ACCEPTER")
        see("ALLEZ CHERCHER LE CLIENT")
        tap("JE SUIS ARRIVÉ")
        tap("CODE DU CLIENT")
        type("1234")
        tap("DÉMARRER LE TRAJET")
        see("CONDUISEZ LE CLIENT")
        tap("TRAJET TERMINÉ")
        see("Trajet terminé")
        tap("TERMINER")
        see("Vous êtes en ligne")
    }

    func testRefuserUneCourse() {
        open("flow-delivery")
        tap("Passer en ligne")
        tap("Refuser")
        see("Vous êtes en ligne")
    }

    func testDossierDuLivreur() {
        open("flow-file")
        fill("Prénom", "Jean")
        fill("Nom", "Mbarga")
        tap("CONTINUER")
        see("Votre dossier livreur")
        tap("Carte nationale d'identité")
        tap("Photographier : Recto")
        tap("Photographier : Verso")
        fill("Numéro du document", "100200300")
        tap("Date d'expiration")
        tap("VALIDER LA DATE")
        see("Expire le")
        shot("12b-document")
        tap("ENVOYER CE DOCUMENT")
        tap("Selfie")
        tap("Photographier : Votre visage")
        tap("ENVOYER CE DOCUMENT")
        see("Votre dossier livreur")
        tap("ENVOYER MON DOSSIER")
        see("Dossier envoyé")
        shot("12c-dossier-envoye")
    }

    func testDevenirChauffeur() {
        open("flow-driver")
        tap("Nouveau : transportez")
        tap("Votre véhicule")
        shot("13b-vehicule")
        tap("CONTINUER")
        tap("Assurance du véhicule")
        tap("Photographier : Attestation")
        fill("Numéro du document", "AB12")
        tap("Date d'expiration")
        tap("VALIDER LA DATE")
        tap("ENVOYER CE DOCUMENT")
        tap("Photos du véhicule")
        tap("Photographier : Avant")
        tap("ENVOYER CE DOCUMENT")
        tap("ENVOYER MA DEMANDE")
        see("Demande envoyée")
        tap("Retour à l'accueil")
        see("Demande de chauffeur en cours")
    }

    // ---- Captures d'écran (App Store et relecture) ----

    func testCaptures() {
        for (screen, name) in [
            ("login", "1-connexion"), ("home", "2-hors-ligne"), ("online", "3-en-ligne"), ("offer", "4-course-proposee"), ("pickup", "5-ramassage"),
            ("transit", "6-en-route"), ("failed", "6d-echec"), ("delivered", "7-livree"), ("rideOffer", "8-passager-propose"),
            ("rideArrived", "9-client-attendu"), ("rideOngoing", "10-trajet-en-cours"), ("rideDone", "11-trajet-termine"),
            ("file", "12-dossier-livreur"), ("driver", "13-dossier-chauffeur"),
        ] {
            open(screen)
            XCTAssertTrue(app.buttons.firstMatch.waitForExistence(timeout: 20))
            shot(name)
            app.terminate()
        }
    }
}
