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
        see("Nouvelle course")
        shot("4b-course-proposee")
        tap("Accepter")
        see("Allez ramasser le colis")
        shot("5b-ramassage")
        tap("J'ai ramassé le colis")
        tap("Je pars livrer")
        tap("Signaler un problème")
        shot("6b-probleme")
        tap("Destinataire absent")
        see("Échec signalé")
        tap("Nouvelle tentative")
        tap("Arrivé : saisir le code")
        see("Code du client")
        type("9999")
        tap("Valider la livraison")
        see("Code incorrect")
        type("12")
        shot("6c-code")
        type("34")
        tap("Valider la livraison")
        see("Livraison réussie")
        tap("Terminer")
        tap("En ligne, toucher pour arrêter")
        see("Hors ligne")
    }

    func testPassagerDuDebutALaFin() {
        open("flow-ride")
        tap("Passer en ligne")
        see("Nouveau passager")
        tap("Accepter")
        see("Allez chercher le client")
        tap("Je suis arrivé")
        tap("Saisir le code du client")
        type("1234")
        tap("Démarrer le trajet")
        see("Conduisez le client")
        tap("Trajet terminé")
        see("Trajet terminé")
        tap("Terminer")
        see("Une course qui arrive sonne")
    }

    func testRefuserUneCourse() {
        open("flow-delivery")
        _ = button("Passer en ligne").waitForExistence(timeout: 15)
        shot("2b-accueil")
        tap("Passer en ligne")
        tap("Refuser")
        see("Une course qui arrive sonne")
    }

    func testDossierDuLivreur() {
        open("flow-file")
        fill("Prénom", "Jean")
        fill("Nom", "Mbarga")
        tap("Pays")
        tap("🇨🇲 Cameroun")
        shot("12a-identite")
        tap("Continuer")
        see("Votre dossier livreur")
        tap("Carte nationale d'identité")
        tap("Recto")
        tap("Verso")
        fill("Numéro du document", "100200300")
        tap("Date d'expiration")
        tap("Valider la date")
        XCTAssertTrue(button("Expire le").waitForExistence(timeout: 15), "date non reprise")
        shot("12b-document")
        tap("Envoyer ce document")
        tap("Selfie")
        tap("Votre visage")
        tap("Envoyer ce document")
        see("Votre dossier livreur")
        tap("Envoyer mon dossier")
        see("Dossier envoyé")
        shot("12c-dossier-envoye")
    }

    func testDevenirChauffeur() {
        open("flow-driver")
        tap("Transportez des passagers")
        tap("Votre véhicule")
        shot("13b-vehicule")
        tap("Continuer")
        tap("Assurance du véhicule")
        tap("Attestation")
        fill("Numéro du document", "AB12")
        tap("Date d'expiration")
        tap("Valider la date")
        tap("Envoyer ce document")
        tap("Photos du véhicule")
        tap("Avant")
        tap("Envoyer ce document")
        tap("Envoyer ma demande")
        see("Demande envoyée")
        tap("Retour à l'accueil")
        see("Demande de chauffeur en cours")
    }

    func testSupprimerMonCompte() {
        open("flow-delivery")
        tap("Mon compte")
        tap("Supprimer mon compte")
        see("C'est définitif")
        tap("Supprimer définitivement")
        see("ont été supprimés")
        tap("D'accord")
        see("Recevez des courses près de vous")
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
            XCTAssertTrue(app.buttons.firstMatch.waitForExistence(timeout: 180)) // machine de test parfois très lente
            shot(name)
            app.terminate()
        }
    }
}
