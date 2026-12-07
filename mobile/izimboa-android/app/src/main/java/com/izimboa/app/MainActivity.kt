package com.izimboa.app

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.ui.AccountScreen
import com.izimboa.app.ui.Brand
import com.izimboa.app.ui.ComingSoonScreen
import com.izimboa.app.ui.DeliveriesScreen
import com.izimboa.app.ui.DeliveryScreen
import com.izimboa.app.ui.HomeScreen
import com.izimboa.app.ui.IzimboaTheme
import com.izimboa.app.ui.LoginScreen
import com.izimboa.app.ui.ParcelScreen
import kotlinx.coroutines.launch

/** Écrans de l'application ; la pile garde le chemin pour le bouton Retour. */
sealed interface Route {
    data object Home : Route
    data object Deliveries : Route
    data object Account : Route
    data object NewParcel : Route
    data class Delivery(val id: String, val justCreated: Boolean = false) : Route
    data class Soon(val service: String) : Route
    data class Login(val reason: String, val then: Route) : Route
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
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
    var recent by remember { mutableStateOf<List<DeliverySummary>?>(null) }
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
    BackHandler(enabled = stack.size > 1) { back() }

    val tabs = route == Route.Home || route == Route.Deliveries || route == Route.Account
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val r = route) {
                Route.Home -> HomeScreen(
                    name = session?.name, recent = recent, ridesOpen = BuildConfig.RIDES_ENABLED,
                    onParcel = { needsLogin(Route.NewParcel, "Pour envoyer un colis, connectez-vous une seule fois.") },
                    onRide = { go(Route.Soon("Course")) },
                    onEat = { go(Route.Soon("Manger")) },
                    onOpenDelivery = { go(Route.Delivery(it)) },
                    onAllDeliveries = { tab(Route.Deliveries) },
                )
                Route.Deliveries -> if (session == null) {
                    LoginScreen("Pour retrouver vos envois,", loginError, onLogin = { login.launch(app.auth.loginIntent()) }, onBack = null)
                } else DeliveriesScreen(app.api, onOpen = { go(Route.Delivery(it)) }, onNew = { go(Route.NewParcel) })
                Route.Account -> AccountScreen(
                    name = session?.name, phone = session?.phone, signedIn = session != null,
                    onLogin = { login.launch(app.auth.loginIntent()) },
                    onLogout = { app.auth.logoutIntent()?.let { logout.launch(it) }; recent = null },
                )
                Route.NewParcel -> ParcelScreen(app.api, session?.phone, onBack = ::back,
                    onCreated = { d -> back(); go(Route.Delivery(d.id, justCreated = true)) })
                is Route.Delivery -> DeliveryScreen(app.api, r.id, r.justCreated, onBack = ::back)
                is Route.Soon -> ComingSoonScreen(r.service, onBack = ::back)
                is Route.Login -> LoginScreen(r.reason, loginError, onLogin = { login.launch(app.auth.loginIntent()) }, onBack = ::back)
            }
        }
        if (tabs) {
            NavigationBar(containerColor = Color.White) {
                val colors = NavigationBarItemDefaults.colors(selectedIconColor = Brand.Navy, selectedTextColor = Brand.Navy, indicatorColor = Brand.SunSoft)
                NavigationBarItem(route == Route.Home, { tab(Route.Home) }, { Icon(Icons.Filled.Home, null) }, label = { Text("Accueil") }, colors = colors)
                NavigationBarItem(route == Route.Deliveries, { tab(Route.Deliveries) }, { Icon(Icons.Filled.Inventory2, null) }, label = { Text("Mes envois") }, colors = colors)
                NavigationBarItem(route == Route.Account, { tab(Route.Account) }, { Icon(Icons.Filled.Person, null) }, label = { Text("Compte") }, colors = colors)
            }
        }
    }
}
