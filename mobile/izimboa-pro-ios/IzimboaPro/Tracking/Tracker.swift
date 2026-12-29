import Combine
import CoreLocation
import Foundation
import UIKit

/**
 Suivi « en ligne », l'équivalent du service de premier plan d'Android. Démarré depuis l'écran, il garde l'application
 active écran éteint grâce à la localisation (iOS affiche l'indicateur bleu), et :

 - garde les positions utiles (FixFilter) et les envoie groupées : toutes les 20 s en course, 45 s en attente ;
 - attend les courses par une requête longue (20 s côté serveur) et fait sonner chaque nouvelle proposition ;
 - relit la course en cours, que le client ou l'équipe a pu annuler.
 */
@MainActor
final class Tracker: NSObject, CLLocationManagerDelegate {
    private let courier: Courier
    private let driver: DriverFile
    private let demo: Bool
    private let manager = CLLocationManager()
    private var filter = FixFilter()
    private var loops: [Task<Void, Never>] = []
    private var changes: AnyCancellable?
    private var permission: [CheckedContinuation<Bool, Never>] = []
    /// iOS 17 et plus : session qui protège le suivi d'une mise en veille de l'application.
    private var backgroundSession: AnyObject?
    private(set) var running = false

    init(courier: Courier, driver: DriverFile, demo: Bool = false) {
        self.courier = courier
        self.driver = driver
        self.demo = demo
        super.init()
        if !demo { manager.delegate = self }
    }

    // ---- Autorisations ----

    var locationDenied: Bool { !demo && [.denied, .restricted].contains(manager.authorizationStatus) }

    /// Demande la localisation si besoin ; vrai si elle est accordée.
    func requestLocation() async -> Bool {
        if demo { return true }
        switch manager.authorizationStatus {
        case .authorizedAlways, .authorizedWhenInUse: return true
        case .notDetermined:
            return await withCheckedContinuation { cont in
                permission.append(cont)
                if permission.count == 1 { manager.requestWhenInUseAuthorization() }
            }
        default: return false
        }
    }

    // ---- Démarrage, arrêt ----

    func start() {
        guard !running else { return }
        running = true
        filter = FixFilter()
        if demo { courier.record(Fix(lat: 4.0511, lng: 9.7679, accuracy: 10, speed: 0, heading: nil, at: Date())) } else {
            manager.pausesLocationUpdatesAutomatically = false
            manager.allowsBackgroundLocationUpdates = true
            manager.showsBackgroundLocationIndicator = true
            manager.distanceFilter = kCLDistanceFilterNone // exigé par iOS 16.4+ pour rester actif écran éteint
            manager.activityType = .otherNavigation
            tune(working: courier.state.working)
            manager.startUpdatingLocation()
            if #available(iOS 17.0, *) { backgroundSession = CLBackgroundActivitySession() }
            changes = courier.$state.map(\.working).removeDuplicates().sink { [weak self] working in self?.tune(working: working) }
        }
        loops = [Task { await self.uploadLoop() }, Task { await self.offersLoop() }, Task { await self.ridesLoop() }]
    }

    func stop() {
        guard running else { return }
        running = false
        loops.forEach { $0.cancel() }
        loops = []
        changes = nil
        guard !demo else { return }
        manager.stopUpdatingLocation()
        manager.allowsBackgroundLocationUpdates = false
        if #available(iOS 17.0, *) { (backgroundSession as? CLBackgroundActivitySession)?.invalidate() }
        backgroundSession = nil
    }

    /// En course : GPS précis. En attente : précision « quartier », la moins gourmande qui garde l'application active.
    private func tune(working: Bool) {
        manager.desiredAccuracy = working ? kCLLocationAccuracyBest : kCLLocationAccuracyHundredMeters
    }

    /// Réglages à corriger, montrés au livreur en ligne.
    func checkSettings() async {
        guard !demo else { return }
        if locationDenied {
            courier.setSettingsProblem("Localisation coupée : vous ne recevez pas de courses. Autorisez-la dans les réglages.")
        } else if manager.accuracyAuthorization == .reducedAccuracy {
            courier.setSettingsProblem("Position approximative : activez « Position exacte » dans les réglages pour recevoir les courses proches.")
        } else if await !Alerts.allowed() {
            courier.setSettingsProblem("Notifications coupées : écran éteint, une course ne sonnera pas. Activez-les dans les réglages.")
        } else {
            courier.setSettingsProblem(nil)
        }
    }

    // ---- Boucles ----

    private func pause(_ seconds: Double) async { try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000)) }

    private func uploadLoop() async {
        await pause(5)
        while !Task.isCancelled {
            await checkSettings()
            if !courier.state.working { courier.heartbeat(every: 55) }
            await courier.sendNow()
            await pause(courier.state.working ? 20 : 45)
        }
    }

    private func offersLoop() async {
        while !Task.isCancelled {
            do {
                if courier.state.working {
                    await pause(30)
                    if !Task.isCancelled { try await courier.refreshDelivery() } // attribution ou annulation par un opérateur
                } else if let offer = try await courier.waitForOffer(seconds: 20) {
                    Alerts.offer(title: "Nouvelle course : \(fcfa(offer.courierEarning))", text: "Ramassage : \(offer.delivery.pickupAddress)")
                } else {
                    await pause(0.5) // garde-fou si le serveur répond sans attendre
                }
            } catch { await pause(10) } // pas de réseau : on réessaie plus tard, sans s'acharner
        }
    }

    /// Trajets de passagers, seulement pour un chauffeur autorisé (les autres n'ouvrent pas de deuxième connexion).
    private func ridesLoop() async {
        while !Task.isCancelled {
            do {
                let s = courier.state
                if s.ride?.active == true {
                    await pause(10)
                    if !Task.isCancelled { await courier.refreshRide() } // annulation par le client
                } else if s.working {
                    await pause(15)
                } else if !s.canDrive {
                    await driver.refresh() // autorisé par l'équipe pendant qu'il est en ligne
                    if !courier.state.canDrive { await pause(300) }
                } else if let offer = try await courier.waitForRide(seconds: 20) {
                    Alerts.offer(title: "Passager : \(fcfa(offer.driverEarningXaf))", text: "Départ : \(offer.pickup.address)")
                } else {
                    await pause(0.5)
                }
            } catch { await pause(10) }
        }
    }

    // ---- Core Location (appelé sur le fil principal, où le gestionnaire est créé) ----

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        MainActor.assumeIsolated {
            let status = self.manager.authorizationStatus
            guard status != .notDetermined else { return }
            let granted = status == .authorizedAlways || status == .authorizedWhenInUse
            permission.forEach { $0.resume(returning: granted) }
            permission = []
            if running { Task { await checkSettings() } }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let fixes = locations.filter { $0.horizontalAccuracy >= 0 && -$0.timestamp.timeIntervalSinceNow < 120 }.map {
            Fix(lat: $0.coordinate.latitude, lng: $0.coordinate.longitude, accuracy: $0.horizontalAccuracy,
                speed: $0.speed >= 0 ? $0.speed : nil, heading: $0.course >= 0 ? $0.course : nil, at: $0.timestamp)
        }
        MainActor.assumeIsolated {
            guard running else { return }
            for fix in fixes where filter.keep(fix, working: courier.state.working) { courier.record(fix) }
        }
    }

    /// Erreur passagère (tunnel, immeuble) : iOS continue d'essayer, l'écran montre l'âge de la dernière position.
    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}
