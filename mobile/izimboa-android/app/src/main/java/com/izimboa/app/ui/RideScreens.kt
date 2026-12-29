package com.izimboa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.LatLng
import com.izimboa.app.data.LivePosition
import com.izimboa.app.data.NewRide
import com.izimboa.app.data.RatingBody
import com.izimboa.app.data.Rental
import com.izimboa.app.data.Ride
import com.izimboa.app.data.RideConfig
import com.izimboa.app.data.RideQuote
import com.izimboa.app.data.RideQuoteBody
import com.izimboa.app.data.categoryName
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Entrée du service Course : trajet tout de suite, location, proposer sa voiture, et ce qui est en cours. */
@Composable
fun CourseScreen(
    config: RideConfig, rides: List<Ride>, rentals: List<Rental>, signedIn: Boolean,
    onRide: () -> Unit, onCatalog: () -> Unit, onMyCars: () -> Unit, onOpenRide: (String) -> Unit, onOpenRental: (String) -> Unit, onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Course", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (config.testing) Banner("Service en essai : seule l'équipe Izimboa le voit.", error = false)
            if (config.ridesOpen) Entry(Icons.Rounded.TwoWheeler, "Commander un trajet", "Moto ou voiture, au prix affiché.", main = true, onRide)
            if (config.rentalsOpen) {
                Entry(Icons.Rounded.CalendarMonth, "Louer une voiture", "À l'heure, au jour ou au mois, avec ou sans chauffeur.", main = !config.ridesOpen, onCatalog)
                Entry(Icons.Rounded.Key, "Proposer ma voiture", "Vous fixez la période et les prix.", main = false, onMyCars)
            }
            if (!config.ridesOpen && config.rentalsOpen) Text("Les trajets immédiats, en moto et en voiture, arrivent bientôt.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            if (rides.isNotEmpty()) {
                SectionTitle("Mes trajets", Modifier.padding(top = 10.dp))
                rides.take(10).forEach { r ->
                    HistoryRow(vehicleIcon(r.category), "Vers ${r.dropoff.address}", "${formatDateTime(r.createdAt)} · ${fcfa(r.priceXaf)}", r.label, r.active) { onOpenRide(r.id) }
                }
            }
            if (rentals.isNotEmpty()) {
                SectionTitle("Mes locations", Modifier.padding(top = 10.dp))
                rentals.take(10).forEach { r ->
                    HistoryRow(Icons.Rounded.CalendarMonth, r.vehicleName ?: "Véhicule à trouver", "${formatDateTime(r.startAt)} · ${r.duration}", r.label,
                        r.status == "PROPOSED" || r.status == "ACCEPTED") { onOpenRental(r.id) }
                }
            }
            if (!signedIn) Text("Connectez-vous pour retrouver vos trajets et vos locations.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, text: String, main: Boolean, onClick: () -> Unit) {
    Card(color = if (main) Services.Ride else Color.White, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, if (main) Services.Ride else Brand.Navy, if (main) Color.White else Brand.BlueSoft, 56.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = if (main) Color.White else Brand.Navy)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = if (main) Color.White else Brand.Slate)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = if (main) Color.White else Brand.Slate)
        }
    }
}

@Composable
private fun HistoryRow(icon: ImageVector, title: String, sub: String, status: String, live: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(icon, Services.Ride, Color(0xFFDFE9FF), 46.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Gap(8)
                Pill(status, if (live) Brand.GoSoft else Brand.Cloud, if (live) Brand.Go else Brand.Slate, dot = live)
            }
        }
    }
}

fun vehicleIcon(category: String): ImageVector = if (category == "MOTO") Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar

private enum class RidePicking { NONE, PICKUP, DROPOFF }

/** Commander un trajet : départ, arrivée, moto ou voiture au prix affiché. */
@Composable
fun NewRideScreen(api: Api, name: String?, myPhone: String?, onBack: () -> Unit, onCreated: (Ride) -> Unit, onOpenRides: () -> Unit) {
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(RidePicking.NONE) }
    var pickup by remember { mutableStateOf<Picked?>(null) }
    var dropoff by remember { mutableStateOf<Picked?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf(formatPhone(myPhone)) }
    var quote by remember { mutableStateOf<RideQuote?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var quoteError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    // Un seul trajet même si l'on appuie deux fois ou si le réseau coupe pendant l'envoi.
    val idempotencyKey = rememberSaveable { UUID.randomUUID().toString() }

    LaunchedEffect(pickup, dropoff, refresh) {
        val from = pickup ?: return@LaunchedEffect
        val to = dropoff ?: return@LaunchedEffect
        quote = null; quoteError = null
        try {
            val q = api.rideQuote(RideQuoteBody(from.at, to.at))
            quote = q
            if (q.options.none { it.category == category }) category = q.options.firstOrNull()?.category
        } catch (e: ApiException) { quoteError = e.message }
    }

    when (picking) {
        RidePicking.PICKUP -> return PlacePicker(api, "Où êtes-vous ?", pickup, Brand.Navy, onDone = { pickup = it; picking = RidePicking.NONE }, onBack = { picking = RidePicking.NONE })
        RidePicking.DROPOFF -> return PlacePicker(api, "Où allez-vous ?", dropoff ?: pickup?.let { Picked(it.at, "") }, Services.Ride,
            onDone = { dropoff = it; picking = RidePicking.NONE }, onBack = { picking = RidePicking.NONE })
        RidePicking.NONE -> Unit
    }

    val chosen = quote?.options?.firstOrNull { it.category == category }
    Column(Modifier.fillMaxSize().background(Brand.Cloud).imePadding()) {
        ScreenHeader("Commander un trajet", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                SectionTitle("Votre trajet", icon = Icons.Rounded.Route)
                PlaceButton(pickup, "Où êtes-vous ?", Brand.Navy, null) { picking = RidePicking.PICKUP }
                PlaceButton(dropoff, "Où allez-vous ?", Services.Ride, null) { picking = RidePicking.DROPOFF }
                Field(note, { note = it.take(300) }, "Repère au départ (facultatif)", placeholder = "Portail bleu, devant la pharmacie…")
                if (myPhone == null) Field(phone, { phone = it }, "Votre téléphone", keyboard = KeyboardType.Phone, hint = "Le chauffeur vous appelle s'il ne vous trouve pas.")
            }
            Card {
                SectionTitle("Moto ou voiture", icon = Icons.Rounded.TwoWheeler)
                val q = quote
                when {
                    pickup == null || dropoff == null -> Text("Le prix s'affiche dès que le départ et l'arrivée sont choisis.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    quoteError != null -> Text(quoteError!!, style = MaterialTheme.typography.bodyMedium, color = Brand.Stop)
                    q == null -> Loading("Calcul du prix…")
                    else -> {
                        Text("Trajet de ${km(q.distanceMeters)}", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                        q.options.forEach { o -> OptionRow(o.category, o.priceXaf, o.category == category) { category = o.category } }
                        Text("Vous payez en espèces au chauffeur, à l'arrivée.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    }
                }
            }
            error?.let { Banner(it) { error = null } }
        }
        BottomBar {
            BigButton(
                text = chosen?.let { "Commander · ${fcfa(it.priceXaf)}" } ?: "Commander", loading = busy,
                enabled = chosen != null || pickup == null || dropoff == null,
                onClick = {
                    val from = pickup; val to = dropoff
                    when {
                        from == null -> { error = "Choisissez le lieu de départ."; return@BigButton }
                        to == null -> { error = "Choisissez où vous allez."; return@BigButton }
                        !isCameroonPhone(phone) -> { error = "Indiquez un numéro camerounais à 9 chiffres."; return@BigButton }
                        chosen == null -> return@BigButton
                    }
                    scope.launch {
                        busy = true; error = null
                        try {
                            onCreated(api.createRide(NewRide(chosen!!.category, from!!.at, from.label, to!!.at, to.label, note.trim().ifBlank { null },
                                name, phone.trim(), chosen.priceXaf), idempotencyKey))
                        } catch (e: ApiException) {
                            error = e.message
                            if (e.code == "ride-price-changed") refresh++
                            if (e.code == "ride-already-active") onOpenRides()
                        } finally {
                            busy = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
internal fun OptionRow(category: String, price: Long, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) Color(0xFFEDF3FF) else Color.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) Services.Ride else Brand.Line, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(vehicleIcon(category), if (selected) Color.White else Services.Ride, if (selected) Services.Ride else Color(0xFFDFE9FF))
        Text(categoryName(category), style = MaterialTheme.typography.titleMedium, color = Brand.Navy, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        Text(fcfa(price), style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
    }
}

/** « 6,2 km » ou « 450 m ». */
fun km(meters: Int): String = if (meters < 1000) "$meters m" else "%.1f km".format(meters / 1000.0).replace('.', ',')

/** Suivi d'un trajet : actualisé toutes les 5 s tant qu'il est en cours, chauffeur sur la carte. */
@Composable
fun RideScreen(api: Api, id: String, onBack: () -> Unit, onAgain: () -> Unit) {
    val scope = rememberCoroutineScope()
    var ride by remember { mutableStateOf<Ride?>(null) }
    var driver by remember { mutableStateOf<LivePosition?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        while (true) {
            try {
                val fresh = api.ride(id)
                ride = fresh; error = null
                driver = if (fresh.active && fresh.status != "REQUESTED") runCatching { api.driverPosition(id) }.getOrNull() else null
                if (!fresh.active) break
            } catch (e: ApiException) {
                if (ride == null) error = e.message
            }
            delay(5_000)
        }
    }
    fun act(action: suspend () -> Ride) = scope.launch {
        busy = true; error = null
        try { ride = action() } catch (e: ApiException) { error = e.message }
        busy = false
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(ride?.reference ?: "Trajet", onBack)
        val r = ride
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                if (error != null) Banner(error!!) else Loading()
            }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val pins = buildList {
                add(MapPin(LatLng(r.pickup.lat, r.pickup.lng), Brand.Navy.toArgb(), "Départ"))
                add(MapPin(LatLng(r.dropoff.lat, r.dropoff.lng), Services.Ride.toArgb(), "Arrivée"))
                driver?.let { add(MapPin(LatLng(it.lat, it.lng), Brand.Go.toArgb(), "Chauffeur")) }
            }
            TrackingMap(pins, Modifier.fillMaxWidth().height(230.dp))
            RideDetails(r, live = driver != null, busy = busy, error = error, onDismiss = { error = null },
                onCancel = { act { api.cancelRide(r.id) } }, onRate = { stars -> act { api.rateRide(r.id, RatingBody(stars)) } }, onAgain = onAgain)
        }
    }
}

@Composable
fun RideDetails(
    r: Ride, live: Boolean, busy: Boolean, error: String?, onDismiss: () -> Unit, onCancel: () -> Unit, onRate: (Int) -> Unit, onAgain: () -> Unit,
) {
    val context = LocalContext.current
    var confirmCancel by remember { mutableStateOf(false) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        error?.let { Banner(it, onClose = onDismiss) }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.label, style = MaterialTheme.typography.titleLarge, color = Brand.Navy, modifier = Modifier.weight(1f))
                if (live) Pill("En direct", Brand.GoSoft, Brand.Go, dot = true)
            }
            when (r.status) {
                "REQUESTED" -> Text("Nous proposons votre trajet aux chauffeurs les plus proches. Gardez l'application ouverte.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                "NO_DRIVER" -> {
                    Text("Personne n'est libre près de vous pour l'instant. Rien n'est à payer.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    BigButton("Commander à nouveau", onAgain)
                }
                "CANCELLED" -> r.cancelReason?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            }
        }
        r.driver?.takeIf { r.status != "CANCELLED" }?.let { d ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(d.name)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(d.name ?: "Votre chauffeur", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                        d.rating?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, contentDescription = "Note", tint = Brand.Sun, modifier = Modifier.size(20.dp))
                                Text(" " + "%.1f".format(it).replace('.', ','), style = MaterialTheme.typography.labelMedium, color = Brand.Ink)
                            }
                        }
                    }
                    if (r.active) d.phone?.let { phone -> RoundAction(Icons.Rounded.Call, "Appeler", Services.Ride) { dial(context, phone) } }
                }
                Row(Modifier.fillMaxWidth().background(Brand.Cloud, RoundedCornerShape(18.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(listOfNotNull(d.vehicle, d.color).joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = Brand.Navy)
                        if (r.active) Text("Vérifiez la plaque avant de monter.", style = MaterialTheme.typography.bodySmall, color = Brand.Slate)
                    }
                    // La plaque comme sur le véhicule : c'est elle que le client compare.
                    d.plate?.let {
                        Text(it, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, maxLines = 1,
                            modifier = Modifier.background(Color.White, RoundedCornerShape(8.dp)).border(2.dp, Brand.Navy, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }
        if (!r.startCode.isNullOrBlank() && r.active && r.status != "REQUESTED") {
            CodeCard("Code de départ", r.startCode, "Donnez-le au chauffeur quand vous êtes à bord, pour démarrer le trajet.")
        }
        if (r.status == "COMPLETED") {
            Card {
                SectionTitle(if (r.stars == null) "Comment s'est passé le trajet ?" else "Merci pour votre note")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    (1..5).forEach { n ->
                        IconButton(onClick = { onRate(n) }, enabled = !busy && r.stars == null, modifier = Modifier.size(52.dp)) {
                            Icon(if (n <= (r.stars ?: 0)) Icons.Rounded.Star else Icons.Rounded.StarBorder, contentDescription = "$n sur 5", tint = Brand.Sun, modifier = Modifier.size(40.dp))
                        }
                    }
                }
            }
        }
        Card {
            RouteLine(listOf(RouteStop("Départ", r.pickup.address, r.note, Brand.Navy), RouteStop("Arrivée", r.dropoff.address, null, Services.Ride)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
            PriceLine("${categoryName(r.category)} · ${km(r.distanceMeters)}", fcfa(r.priceXaf), strong = true)
            Text("En espèces au chauffeur, à l'arrivée.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
        if (r.canCancel) {
            if (confirmCancel) Card(color = Brand.StopSoft) {
                Text("Annuler ce trajet ?", style = MaterialTheme.typography.bodyLarge, color = Brand.Stop)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Garder", { confirmCancel = false }, Modifier.weight(1f))
                    BigButton("Annuler", onCancel, Modifier.weight(1f), color = Brand.Stop, contentColor = Color.White, loading = busy)
                }
            } else SecondaryButton("Annuler le trajet", { confirmCancel = true }, color = Brand.Stop)
        }
        Gap(8)
    }
}
