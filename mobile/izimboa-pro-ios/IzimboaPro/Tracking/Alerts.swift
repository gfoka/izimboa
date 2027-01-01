import AVFoundation
import AudioToolbox
import UIKit
import UserNotifications

/// Une course proposée sonne : notification avec sonnerie de 28 s si l'application est en arrière-plan, sonnerie et
/// vibration en boucle si elle est à l'écran.
enum Alerts {
    private static let offerId = "offer", closedId = "closed"
    private static var center: UNUserNotificationCenter { .current() }

    static func request() async { _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge]) }

    static func allowed() async -> Bool {
        let s = await center.notificationSettings()
        return s.authorizationStatus == .authorized && s.soundSetting != .disabled
    }

    @MainActor
    static func offer(title: String, text: String) {
        guard UIApplication.shared.applicationState != .active else { return } // l'écran sonne déjà
        post(offerId, title, text, sound: UNNotificationSound(named: UNNotificationSoundName("sonnerie.wav")))
    }

    static func cancelOffer() {
        center.removePendingNotificationRequests(withIdentifiers: [offerId])
        center.removeDeliveredNotifications(withIdentifiers: [offerId])
    }

    /// Le livreur a fermé l'application en étant en ligne : sur iPhone, plus rien ne peut alors lui parvenir.
    static func closedWhileOnline() {
        post(closedId, "Izimboa Pro est fermée", "Vous ne recevez plus de courses. Rouvrez l'application pour continuer.", sound: .default)
    }

    static func reopened() { center.removeDeliveredNotifications(withIdentifiers: [closedId]) }

    private static func post(_ id: String, _ title: String, _ text: String, sound: UNNotificationSound) {
        let c = UNMutableNotificationContent()
        c.title = title
        c.body = text
        c.sound = sound
        c.interruptionLevel = .timeSensitive
        center.add(UNNotificationRequest(identifier: id, content: c, trigger: nil))
    }
}

/// Sonnerie et vibration en boucle tant que l'écran de proposition est affiché.
@MainActor
final class Ringer {
    private var player: AVAudioPlayer?
    private var vibration: Task<Void, Never>?

    func start() {
        guard vibration == nil else { return }
        // « playback » : sonne même si le bouton silencieux est activé, comme un appel attendu par le livreur.
        try? AVAudioSession.sharedInstance().setCategory(.playback, options: [.duckOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        if let url = Bundle.main.url(forResource: "sonnerie", withExtension: "wav") {
            player = try? AVAudioPlayer(contentsOf: url)
            player?.numberOfLoops = -1
            player?.play()
        }
        vibration = Task {
            while !Task.isCancelled {
                AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
                try? await Task.sleep(nanoseconds: 1_200_000_000)
            }
        }
    }

    func stop() {
        guard vibration != nil else { return }
        vibration?.cancel()
        vibration = nil
        player?.stop()
        player = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}
