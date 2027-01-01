import BackgroundTasks
import Network
import SwiftUI
import UserNotifications

@main
struct IzimboaProApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView(model: .shared, auth: AppModel.shared.auth, courier: AppModel.shared.courier,
                     file: AppModel.shared.file, driver: AppModel.shared.driver)
                .tint(Brand.navy)
                .dynamicTypeSize(...DynamicTypeSize.xLarge) // au-delà, les gros boutons ne tiendraient plus à l'écran
        }
        .onChange(of: phase) { phase in
            if phase == .background { AppModel.shared.scheduleSync() }
        }
        // iOS nous redonne la main de temps en temps : on envoie ce qui attendait le réseau.
        .backgroundTask(.appRefresh(AppModel.syncTask)) {
            let left = await AppModel.shared.flushInBackground()
            if left { await AppModel.shared.scheduleSync() }
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    /// Application fermée à la main alors que le livreur est en ligne : on le prévient, il ne recevrait plus rien.
    func applicationWillTerminate(_ application: UIApplication) {
        let online = MainActor.assumeIsolated { AppModel.shared.courier.state.online && !AppModel.shared.demo }
        guard online else { return }
        Alerts.closedWhileOnline()
        Thread.sleep(forTimeInterval: 0.5) // laisse le temps à iOS d'enregistrer la notification
    }

    /// Application à l'écran : elle sonne elle-même, pas de bandeau en plus.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions { [] }
}

/// Une seule instance de la connexion, de l'API, de la base et de l'état du livreur.
@MainActor
final class AppModel: ObservableObject {
    nonisolated static let syncTask = "com.izimboa.pro.sync"
    static let shared = AppModel.make()

    let auth: Auth
    let service: ProService
    let courier: Courier
    let file: CourierFile
    let driver: DriverFile
    let tracker: Tracker
    /// Démonstration (captures, tests de l'interface) : serveur simulé, aucun réseau, aucune autorisation demandée.
    let demo: Bool
    /// Capture d'un écran précis : rien ne bouge.
    private(set) var frozen = false
    @Published var showFile = false
    @Published var showDriver = false
    @Published var askSettings = false
    @Published var showAccount = false
    @Published var confirmDelete = false
    /// Résultat de la suppression du compte : confirmation, ou raison du refus.
    @Published var accountNotice: String?
    private let network = NWPathMonitor()
    private var reports: Reports?

    private init(auth: Auth, service: ProService, store: LocalStore, demo: Bool) {
        self.auth = auth
        self.service = service
        self.demo = demo
        let courier = Courier(api: service, store: store)
        self.courier = courier
        file = CourierFile(api: service, isCourier: { auth.session?.roles.contains("livreur") == true }, reloadRoles: { await auth.reloadRoles() })
        driver = DriverFile(api: service, onStatus: { courier.onDriverStatus($0) })
        let tracker = Tracker(courier: courier, driver: driver, demo: demo)
        self.tracker = tracker
        courier.startTracking = { tracker.start() }
        courier.stopTracking = { tracker.stop() }
        courier.offerGone = { Alerts.cancelOffer() }
        guard !demo else { return }
        reports = Reports(service)
        network.pathUpdateHandler = { path in
            guard path.status == .satisfied else { return }
            Task { @MainActor in if courier.sync.pending > 0 { await courier.sendNow() } } // le réseau revient : on vide la file
        }
        network.start(queue: .global(qos: .utility))
    }

    private static func make() -> AppModel {
        let args = ProcessInfo.processInfo.arguments
        if let i = args.firstIndex(of: "-demoScreen"), i + 1 < args.count { return DemoScreens.model(args[i + 1]) }
        let auth = Auth()
        return AppModel(auth: auth, service: Api(token: { await auth.accessToken() }), store: .onDevice(), demo: false)
    }

    static func demo(_ server: DemoServer, courier: Bool = true, signedIn: Bool = true, frozen: Bool) -> AppModel {
        let auth = signedIn ? Auth(demo: Session(name: "Jean", phone: "+237699123456", roles: courier ? ["livreur"] : ["client"])) : Auth(demo: nil)
        let m = AppModel(auth: auth, service: server, store: LocalStore(path: nil), demo: true)
        m.frozen = frozen
        return m
    }

    var isCourier: Bool { auth.session?.roles.contains("livreur") == true }

    /// Ouverture et retour dans l'application : on se recale sur le serveur.
    func resume() async {
        guard !frozen, auth.session != nil else { return }
        Alerts.reopened()
        await file.refresh()
        guard isCourier else { return }
        await courier.resync()
        await driver.refresh()
    }

    func toggleOnline() async {
        if courier.state.online { await courier.goOffline(); return }
        guard await tracker.requestLocation() else {
            courier.say("Sans la localisation, Izimboa ne peut pas vous proposer de courses près de vous.")
            askSettings = true
            return
        }
        askSettings = false
        if !demo { await Alerts.request() }
        await courier.goOnline()
    }

    func signOut() async {
        clear()
        await auth.logout()
    }

    /// Supprime le compte sur le serveur, puis efface tout ce que le téléphone en gardait.
    func deleteAccount() async {
        do {
            try await service.deleteAccount()
            clear()
            auth.forget()
            accountNotice = "Votre compte et vos données ont été supprimés."
        } catch { accountNotice = error.localizedDescription }
    }

    private func clear() {
        courier.reset()
        file.reset()
        driver.reset()
        showFile = false
        showDriver = false
    }

    // ---- Envoi en arrière-plan ----

    func scheduleSync() {
        guard !demo, courier.sync.pending > 0 else { return }
        let request = BGAppRefreshTaskRequest(identifier: Self.syncTask)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Vrai s'il reste quelque chose à envoyer.
    func flushInBackground() async -> Bool { !(await courier.sendNow()) }
}
