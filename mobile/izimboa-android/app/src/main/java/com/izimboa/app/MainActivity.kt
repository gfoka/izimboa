package com.izimboa.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.izimboa.app.data.Basket
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.data.FoodConfig
import com.izimboa.app.data.FoodOrder
import com.izimboa.app.data.LatLng
import com.izimboa.app.data.Rental
import com.izimboa.app.data.RentalCar
import com.izimboa.app.data.RentalPeriod
import com.izimboa.app.data.Ride
import com.izimboa.app.data.RideConfig
import com.izimboa.app.ui.AccountScreen
import com.izimboa.app.ui.BasketScreen
import com.izimboa.app.ui.Brand
import com.izimboa.app.ui.CarScreen
import com.izimboa.app.ui.CatalogScreen
import com.izimboa.app.ui.ComingSoonScreen
import com.izimboa.app.ui.CourseScreen
import com.izimboa.app.ui.DeliveriesScreen
import com.izimboa.app.ui.DeliveryScreen
import com.izimboa.app.ui.FoodOrderScreen
import com.izimboa.app.ui.FoodScreen
import com.izimboa.app.ui.HomeScreen
import com.izimboa.app.ui.IzimboaTheme
import com.izimboa.app.ui.LoginScreen
import com.izimboa.app.ui.MenuScreen
import com.izimboa.app.ui.MyCarsScreen
import com.izimboa.app.ui.NewRideScreen
import com.izimboa.app.ui.ParcelScreen
import com.izimboa.app.ui.Picked
import com.izimboa.app.ui.RentalRequestScreen
import com.izimboa.app.ui.RentalScreen
import com.izimboa.app.ui.RideScreen
import kotlinx.coroutines.launch

/** Écrans de l'application ; la pile garde le chemin pour le bouton Retour. */
sealed interface Route {
    data object Home : Route
    data object Deliveries : Route
    data object Account : Route
    data object NewParcel : Route
    data class Delivery(val id: String, val justCreated: Boolean = false) : Route
    data object Course : Route
    data object NewRide : Route
    data class Ride(val id: String) : Route
    data object Catalog : Route
    data class Car(val car: RentalCar) : Route
    /** [car] null : le client décrit la voiture qu'il cherche. */
    data class RentCar(val car: RentalCar?) : Route
    data class Rental(val id: String) : Route
    data object MyCars : Route
    data object Food : Route
    data class Menu(val restaurantId: String) : Route
    data class BasketOf(val restaurantId: String) : Route
    data class Meal(val id: String) : Route
    data class Soon(val service: String) : Route
    data class Login(val reason: String, val then: Route) : Route
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fonds clairs partout : icônes de la barre d'état toujours foncées, même si le téléphone est en thème sombre.
        enableEdgeToEdge(SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT), SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as App
        setContent { IzimboaTheme { Root(app) } }
    }
}

@Composable
private fun Root(app: App) {
    val scope = rememberCoroutineScope()
    val session by app.auth.session.collectAsState()
    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var accountNotice by remember { mutableStateOf<String?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var recent by remember { mutableStateOf<List<DeliverySummary>?>(null) }
    var course by remember { mutableStateOf<RideConfig?>(null) }
    var rides by remember { mutableStateOf<List<Ride>>(emptyList()) }
    var rentals by remember { mutableStateOf<List<Rental>>(emptyList()) }
    var period by remember { mutableStateOf(RentalPeriod()) }
    var city by remember { mutableStateOf<String?>(null) }
    var food by remember { mutableStateOf<FoodConfig?>(null) }
    var meals by remember { mutableStateOf<List<FoodOrder>>(emptyList()) }
    /** Où livrer les repas : choisi une fois, ou l'adresse de la dernière commande. */
    var mealPlace by remember { mutableStateOf<Picked?>(null) }
    /** Un panier par restaurant : en regarder un autre n'efface rien. */
    val baskets = remember { mutableStateMapOf<String, Basket>() }
    val route = stack.last()

    fun go(r: Route) { stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun tab(r: Route) { stack.clear(); stack.add(r) }
    /** Ouvre [r], en passant d'abord par la connexion si besoin. */
    fun needsLogin(r: Route, reason: String) { if (session == null) go(Route.Login(reason, r)) else go(r) }

    val login = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        scope.launch {
            app.auth.completeLogin(result.data)
                .onSuccess {
                    loginError = null
                    val pending = stack.lastOrNull() as? Route.Login
                    if (pending != null) { back(); go(pending.then) }
                }
                .onFailure { loginError = it.message }
        }
    }
    val logout = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    LaunchedEffect(session, route) {
        if (route == Route.Home) recent = if (session == null) null else runCatching { app.api.mine() }.getOrNull() ?: recent
    }
    // Course : ouverte ou fermée par le serveur ; trajets et locations relus à chaque retour sur l'accueil ou sur Course.
    LaunchedEffect(session, route) {
        if (route != Route.Home && route != Route.Course) return@LaunchedEffect
        course = runCatching { app.api.rideConfig() }.getOrNull() ?: course
        if (session == null) { rides = emptyList(); rentals = emptyList() }
        else if (course?.open == true) {
            rides = runCatching { app.api.rides() }.getOrNull() ?: rides
            if (route == Route.Course) rentals = runCatching { app.api.rentals() }.getOrNull() ?: rentals
        }
    }
    // Manger : ouvert ou fermé par le serveur ; commandes relues à chaque retour sur l'accueil ou sur Manger.
    LaunchedEffect(session, route) {
        if (route != Route.Home && route != Route.Food) return@LaunchedEffect
        food = runCatching { app.api.foodConfig() }.getOrNull() ?: food
        meals = if (session == null) emptyList() else runCatching { app.api.foodOrders() }.getOrNull() ?: meals
        if (mealPlace == null) mealPlace = meals.firstOrNull()?.dropoff?.let { Picked(LatLng(it.lat, it.lng), it.address ?: "Dernière adresse") }
    }
    BackHandler(enabled = stack.size > 1) { back() }

    val tabs = route == Route.Home || route == Route.Deliveries || route == Route.Account
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val r = route) {
                Route.Home -> HomeScreen(
                    name = session?.name, recent = recent, course = course, activeRide = rides.firstOrNull { it.active },
                    onParcel = { needsLogin(Route.NewParcel, "Pour envoyer un colis, connectez-vous une seule fois.") },
                    onRide = { go(if (course?.open == true) Route.Course else Route.Soon("Course")) },
                    onEat = { go(if (food?.open == true) Route.Food else Route.Soon("Manger")) },
                    onOpenRide = { go(Route.Ride(it)) },
                    onOpenDelivery = { go(Route.Delivery(it)) },
                    onAllDeliveries = { tab(Route.Deliveries) },
                    food = food, activeOrder = meals.firstOrNull { it.active }, onOpenOrder = { go(Route.Meal(it)) },
                )
                Route.Deliveries -> if (session == null) {
                    LoginScreen("Pour retrouver vos envois,", loginError, onLogin = { login.launch(app.auth.loginIntent()) }, onBack = null)
                } else DeliveriesScreen(app.api, onOpen = { go(Route.Delivery(it)) }, onNew = { go(Route.NewParcel) })
                Route.Account -> AccountScreen(
                    name = session?.name, phone = session?.phone, signedIn = session != null,
                    onLogin = { login.launch(app.auth.loginIntent()) },
                    onLogout = { app.auth.logoutIntent()?.let { logout.launch(it) }; recent = null },
                    onDelete = {
                        scope.launch {
                            deleting = true
                            deleteError = null
                            runCatching { app.api.deleteAccount() }
                                .onSuccess {
                                    app.auth.forget()
                                    recent = null; rides = emptyList(); rentals = emptyList(); meals = emptyList(); mealPlace = null; baskets.clear()
                                    accountNotice = "Votre compte et vos données ont été supprimés."
                                }
                                .onFailure { deleteError = it.message }
                            deleting = false
                        }
                    },
                    deleting = deleting, notice = accountNotice, deleteError = deleteError,
                )
                Route.NewParcel -> ParcelScreen(app.api, session?.phone, onBack = ::back,
                    onCreated = { d -> back(); go(Route.Delivery(d.id, justCreated = true)) })
                is Route.Delivery -> DeliveryScreen(app.api, r.id, r.justCreated, onBack = ::back)
                Route.Course -> CourseScreen(
                    config = course ?: RideConfig(), rides = rides, rentals = rentals, signedIn = session != null,
                    onRide = { needsLogin(Route.NewRide, "Pour commander un trajet, connectez-vous une seule fois.") },
                    onCatalog = { go(Route.Catalog) },
                    onMyCars = { needsLogin(Route.MyCars, "Pour proposer votre voiture, connectez-vous une seule fois.") },
                    onOpenRide = { go(Route.Ride(it)) }, onOpenRental = { go(Route.Rental(it)) }, onBack = ::back,
                )
                Route.NewRide -> NewRideScreen(app.api, session?.name, session?.phone, onBack = ::back,
                    onCreated = { ride -> back(); go(Route.Ride(ride.id)) }, onOpenRides = { back() })
                is Route.Ride -> RideScreen(app.api, r.id, onBack = ::back, onAgain = { back(); go(Route.NewRide) })
                Route.Catalog -> CatalogScreen(app.api, period, { period = it }, city, { city = it }, onOpen = { go(Route.Car(it)) },
                    onDescribe = { needsLogin(Route.RentCar(null), "Pour envoyer votre demande, connectez-vous une seule fois.") }, onBack = ::back)
                is Route.Car -> CarScreen(app.api, r.car, period, onBack = ::back,
                    onRequest = { needsLogin(Route.RentCar(r.car), "Pour louer cette voiture, connectez-vous une seule fois.") })
                is Route.RentCar -> RentalRequestScreen(app.api, r.car, period, session?.name, session?.phone, onBack = ::back,
                    onCreated = { rental -> stack.clear(); stack.add(Route.Home); stack.add(Route.Course); go(Route.Rental(rental.id)) })
                is Route.Rental -> RentalScreen(app.api, r.id, onBack = ::back)
                Route.MyCars -> MyCarsScreen(app.api, session?.name, session?.phone, onBack = ::back)
                Route.Food -> FoodScreen(app.api, testing = food?.testing == true, place = mealPlace, onPlace = { mealPlace = it }, orders = meals,
                    onOpen = { go(Route.Menu(it)) }, onOpenOrder = { go(Route.Meal(it)) }, onBack = ::back)
                is Route.Menu -> mealPlace?.let { place ->
                    MenuScreen(app.api, r.restaurantId, place, baskets[r.restaurantId], onBasket = { baskets[r.restaurantId] = it },
                        onNext = { needsLogin(Route.BasketOf(r.restaurantId), "Pour commander, connectez-vous une seule fois.") }, onBack = ::back)
                }
                is Route.BasketOf -> {
                    val place = mealPlace
                    val basket = baskets[r.restaurantId]
                    if (place != null && basket != null) BasketScreen(app.api, basket, place, session?.name, session?.phone, onBasket = { baskets[r.restaurantId] = it },
                        onCreated = { o -> baskets.remove(r.restaurantId); stack.clear(); stack.add(Route.Home); stack.add(Route.Food); go(Route.Meal(o.id)) }, onBack = ::back)
                }
                is Route.Meal -> FoodOrderScreen(app.api, r.id, onBack = ::back, onAgain = { stack.clear(); stack.add(Route.Home); stack.add(Route.Food) })
                is Route.Soon -> ComingSoonScreen(r.service, onBack = ::back)
                is Route.Login -> LoginScreen(r.reason, loginError, onLogin = { login.launch(app.auth.loginIntent()) }, onBack = ::back)
            }
        }
        if (tabs) {
            HorizontalDivider(color = Brand.Line)
            NavigationBar(containerColor = Color.White) {
                val colors = NavigationBarItemDefaults.colors(selectedIconColor = Brand.Navy, selectedTextColor = Brand.Navy, indicatorColor = Brand.SunSoft,
                    unselectedIconColor = Brand.Slate, unselectedTextColor = Brand.Slate)
                NavigationBarItem(route == Route.Home, { tab(Route.Home) }, { Icon(Icons.Rounded.Home, null) }, label = { Text("Accueil") }, colors = colors)
                NavigationBarItem(route == Route.Deliveries, { tab(Route.Deliveries) }, { Icon(Icons.Rounded.Inventory2, null) }, label = { Text("Mes envois") }, colors = colors)
                NavigationBarItem(route == Route.Account, { tab(Route.Account) }, { Icon(Icons.Rounded.Person, null) }, label = { Text("Compte") }, colors = colors)
            }
        }
    }
}
