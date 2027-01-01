import SwiftUI

@main
struct IzimboaApp: App {
    @StateObject private var model = AppModel.make()

    init() { Fonts.register() }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .environmentObject(model.auth)
                .tint(Brand.navy)
                .font(Typo.body)
                // Au-delà, les boutons et les montants ne tiennent plus sur un petit iPhone.
                .dynamicTypeSize(...DynamicTypeSize.accessibility1)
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
    case course
    case newRide
    case ride(String)
    case catalog
    case car(RentalCar)
    /// Sans voiture : le client décrit celle qu'il cherche.
    case rentCar(RentalCar?)
    case rental(String)
    case myCars
    case food
    case menu(String)
    case basket(String)
    case meal(String)
    case soon(String)
    case login(reason: String, then: LoginThen)
}

enum LoginThen: Hashable {
    case parcel, newRide, myCars, none
    case rentCar(RentalCar?)
    case basket(String)

    var route: Route? {
        switch self {
        case .parcel: return .parcel
        case .newRide: return .newRide
        case .myCars: return .myCars
        case let .rentCar(car): return .rentCar(car)
        case let .basket(id): return .basket(id)
        case .none: return nil
        }
    }
}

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
    /// Course : ouverte ou fermée par le serveur.
    @Published var course: RideConfig?
    @Published var rides: [Ride] = []
    @Published var rentals: [Rental] = []
    /// Manger : ouvert ou fermé par le serveur, commandes, adresse de livraison, et un panier par restaurant.
    @Published var food: FoodConfig?
    @Published var meals: [FoodOrder] = []
    @Published var mealPlace: Picked?
    @Published var baskets: [String: Basket] = [:]
    @Published var period = RentalPeriod()
    @Published var city: String?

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

    /// Supprime le compte sur le serveur, puis efface tout ce que le téléphone en gardait.
    func deleteAccount() async throws {
        try await service.deleteAccount()
        auth.forget()
        recent = nil
        rides = []
        rentals = []
        meals = []
        mealPlace = nil
        baskets = [:]
        homePath = []
        deliveriesPath = []
    }

    func refreshRecent() async {
        guard signedIn else { recent = nil; return }
        if let list = try? await service.mine() { recent = list }
    }

    func refreshCourse() async {
        if let c = try? await service.rideConfig() { course = c }
        guard signedIn, course?.open == true else {
            if !signedIn { rides = []; rentals = [] }
            return
        }
        if let list = try? await service.rides() { rides = list }
        if let list = try? await service.rentals() { rentals = list }
    }

    func refreshFood() async {
        if let c = try? await service.foodConfig() { food = c }
        guard signedIn else { meals = []; return }
        guard food?.open == true || !meals.isEmpty else { return }
        if let list = try? await service.foodOrders() { meals = list }
        if mealPlace == nil, let d = meals.first?.dropoff { mealPlace = Picked(at: LatLng(lat: d.lat, lng: d.lng), label: d.address) }
    }

    /// Lit la carte d'un restaurant en gardant ce qui est déjà au panier.
    func loadMenu(_ id: String) async throws {
        guard let at = mealPlace?.at else { return }
        let menu = try await service.menu(id, near: at)
        if baskets[id] == nil { baskets[id] = Basket(menu: menu) } else { baskets[id]?.menu = menu }
    }

    func ordered(_ order: FoodOrder, from restaurantId: String) {
        baskets[restaurantId] = nil
        homePath = [.food, .meal(order.id)]
    }

    func openCourse() { homePath = course?.open == true ? [.course] : [.soon("Course")] }

    /// Ouvre un écran de Course, en passant d'abord par la connexion si besoin.
    func openSigned(_ then: LoginThen, reason: String) {
        guard let route = then.route else { return }
        homePath.append(signedIn ? route : .login(reason: reason, then: then))
    }

    func rented(_ r: Rental) {
        homePath = [.course, .rental(r.id)]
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
        case "course": homePath = [.course]
        case "newRide": homePath = [.course, .newRide]
        case "ride": homePath = [.course, .ride(Demo.ride.id)]
        case "catalog": homePath = [.course, .catalog]
        case "car": homePath = [.course, .catalog, .car(Demo.cars[0])]
        case "rentCar": homePath = [.course, .rentCar(Demo.cars[0])]
        case "rental": homePath = [.course, .rental(Demo.rental.id)]
        case "myCars": homePath = [.course, .myCars]
        case "food", "menu", "basket", "meal":
            mealPlace = Demo.place
            baskets = [Demo.menu.restaurant.id: Demo.basket]
            homePath = [.food] + (screen == "menu" ? [.menu(Demo.menu.restaurant.id)] : screen == "basket" ? [.basket(Demo.menu.restaurant.id)]
                                  : screen == "meal" ? [.meal(Demo.meal.id)] : [])
        case "soon": homePath = [.soon("Manger")]
        case "login": homePath = [.login(reason: "Pour envoyer un colis, connectez-vous.", then: .parcel)]
        default: break
        }
        recent = Demo.summaries
        course = Demo.config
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
        .task(id: auth.session) {
            await model.refreshRecent()
            await model.refreshCourse()
            await model.refreshFood()
        }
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
            case .course:
                CourseView()
            case .newRide:
                NewRideView { ride in path = Array(path.dropLast()) + [.ride(ride.id)] }
            case let .ride(id):
                RideView(id: id) { path = Array(path.dropLast()) + [.newRide] }
            case .catalog:
                CatalogView()
            case let .car(car):
                CarView(car: car)
            case let .rentCar(car):
                RentalRequestView(car: car)
            case let .rental(id):
                RentalView(id: id)
            case .myCars:
                MyCarsView()
            case .food:
                FoodView()
            case let .menu(id):
                MenuView(restaurantId: id)
            case let .basket(id):
                BasketView(restaurantId: id)
            case let .meal(id):
                MealView(id: id)
            case let .soon(service):
                ComingSoonView(service: service)
            case let .login(reason, then):
                LoginView(reason: reason) {
                    path = Array(path.dropLast()) + [then.route].compactMap { $0 }
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        // Comme sur Android : les onglets laissent la place au bouton du bas, surtout sur un petit iPhone.
        .toolbar(.hidden, for: .tabBar)
    }
}
