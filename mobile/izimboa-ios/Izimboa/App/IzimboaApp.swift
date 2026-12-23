import SwiftUI

@main
struct IzimboaApp: App {
    @StateObject private var model = AppModel.make()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .environmentObject(model.auth)
                .tint(Brand.navy)
                .preferredColorScheme(.light)
        }
    }
}

/// Onglets de l'application.
enum AppTab: Hashable { case home, deliveries, account }

/// Écrans empilés dans un onglet.
enum Route: Hashable {
    case parcel
    case delivery(id: String, justCreated: Bool)
    case soon(String)
    case login(reason: String, then: LoginThen)
}

enum LoginThen: Hashable { case parcel, none }

/// État partagé : session, service, onglet et piles d'écrans.
@MainActor
final class AppModel: ObservableObject {
    let auth: Auth
    let service: IzimboaService
    let demo: Bool
    @Published var tab: AppTab = .home
    @Published var homePath: [Route] = []
    @Published var deliveriesPath: [Route] = []
    @Published var recent: [DeliverySummary]?

    init(auth: Auth, service: IzimboaService, demo: Bool) {
        self.auth = auth; self.service = service; self.demo = demo
    }

    /// Application réelle, ou démonstration sans réseau pour les captures d'écran (argument -demoScreen).
    static func make() -> AppModel {
        if let screen = UserDefaults.standard.string(forKey: "demoScreen") {
            let m = AppModel(auth: Auth(demo: Demo.session), service: DemoService(), demo: true)
            m.open(demo: screen)
            return m
        }
        let auth = Auth()
        return AppModel(auth: auth, service: Api(token: { await auth.accessToken() }), demo: false)
    }

    var signedIn: Bool { auth.session != nil }

    func refreshRecent() async {
        guard signedIn else { recent = nil; return }
        if let list = try? await service.mine() { recent = list }
    }

    /// Envoyer un colis : connexion d'abord si besoin.
    func startParcel() {
        tab = .home
        homePath = signedIn ? [.parcel] : [.login(reason: "Pour envoyer un colis, connectez-vous.", then: .parcel)]
    }

    func created(_ d: Delivery) {
        homePath = [.delivery(id: d.id, justCreated: true)]
        Task { await refreshRecent() }
    }

    private func open(demo screen: String) {
        switch screen {
        case "parcel": homePath = [.parcel]
        case "deliveries": tab = .deliveries
        case "delivery": homePath = [.delivery(id: Demo.delivery.id, justCreated: false)]
        case "account": tab = .account
        case "course": homePath = [.soon("Course")]
        case "login": homePath = [.login(reason: "Pour envoyer un colis, connectez-vous.", then: .parcel)]
        default: break
        }
        recent = Demo.summaries
    }
}

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth

    var body: some View {
        TabView(selection: $model.tab) {
            NavigationStack(path: $model.homePath) {
                HomeView()
                    .navigationDestination(for: Route.self) { RouteView(route: $0, path: $model.homePath) }
            }
            .tabItem { Label("Accueil", systemImage: "house.fill") }
            .tag(AppTab.home)

            NavigationStack(path: $model.deliveriesPath) {
                DeliveriesView()
                    .navigationDestination(for: Route.self) { RouteView(route: $0, path: $model.deliveriesPath) }
            }
            .tabItem { Label("Mes envois", systemImage: "shippingbox.fill") }
            .tag(AppTab.deliveries)

            NavigationStack {
                AccountView()
            }
            .tabItem { Label("Compte", systemImage: "person.crop.circle.fill") }
            .tag(AppTab.account)
        }
        .task(id: auth.session) { await model.refreshRecent() }
    }
}

/// Écran correspondant à une étape de navigation.
struct RouteView: View {
    let route: Route
    @Binding var path: [Route]
    @EnvironmentObject var model: AppModel

    var body: some View {
        Group {
            switch route {
            case .parcel:
                ParcelView(onCreated: { model.created($0) })
            case let .delivery(id, justCreated):
                DeliveryView(id: id, justCreated: justCreated)
            case let .soon(service):
                ComingSoonView(service: service)
            case let .login(reason, then):
                LoginView(reason: reason) {
                    path = then == .parcel ? [.parcel] : []
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
    }
}
