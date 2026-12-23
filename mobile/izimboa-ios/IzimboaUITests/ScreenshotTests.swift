import XCTest

/// Captures des écrans en mode démonstration (aucun réseau), pour la fiche App Store et la relecture.
final class ScreenshotTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    private func shot(_ screen: String, _ name: String, wait: TimeInterval = 2) {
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
    func test3Suivi() { shot("delivery", "3-suivi", wait: 4) }
    func test4Envois() { shot("deliveries", "4-envois") }
    func test5Course() { shot("course", "5-course") }
    func test6Compte() { shot("account", "6-compte") }
    func test7Connexion() { shot("login", "7-connexion") }
}
