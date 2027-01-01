package com.izimboa.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.Basket
import com.izimboa.app.data.Dish
import com.izimboa.app.data.FoodOrder
import com.izimboa.app.data.LatLng
import com.izimboa.app.data.LivePosition
import com.izimboa.app.data.NewFoodOrder
import com.izimboa.app.data.OrderItem
import com.izimboa.app.data.RatingBody
import com.izimboa.app.data.Restaurant
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val EatSoft = Color(0xFFFDE7EB)

/** Entrée de Manger : où livrer, restaurants qui y livrent, commandes passées. */
@Composable
fun FoodScreen(
    api: Api, testing: Boolean, place: Picked?, onPlace: (Picked) -> Unit, orders: List<FoodOrder>, onOpen: (String) -> Unit, onOpenOrder: (String) -> Unit, onBack: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<Restaurant>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(place) {
        val at = place?.at ?: return@LaunchedEffect
        rows = null
        // Relu chaque minute : un restaurant ouvre ou ferme à tout moment.
        while (true) {
            try { rows = api.restaurants(at); error = null } catch (e: ApiException) { if (rows == null) error = e.message }
            delay(if (rows == null) 5_000 else 60_000)
        }
    }
    if (picking) return PlacePicker(api, "Où livrer ?", place, Services.Eat, onDone = { onPlace(it); picking = false }, onBack = { picking = false })
    FoodList(api, testing, place, rows, error, orders, { picking = true }, onOpen, onOpenOrder, onBack)
}

@Composable
fun FoodList(
    api: Api, testing: Boolean, place: Picked?, rows: List<Restaurant>?, error: String?, orders: List<FoodOrder>,
    onPick: () -> Unit, onOpen: (String) -> Unit, onOpenOrder: (String) -> Unit, onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Manger", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (testing) Banner("Service en essai : seule l'équipe Izimboa le voit.", error = false)
            val (active, past) = orders.partition { it.active }
            active.forEach { o -> MealRow(o) { onOpenOrder(o.id) } }
            Card {
                SectionTitle("Livrer à", icon = Icons.Rounded.Place, tint = Services.Eat)
                PlaceButton(place, "Choisissez votre adresse", Services.Eat, null, onPick)
            }
            when {
                place == null -> Text("Nous montrons les restaurants qui livrent chez vous, avec le prix de la livraison.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                error != null -> Banner(error)
                rows == null -> Loading("Recherche des restaurants…")
                rows.isEmpty() -> EmptyState(Icons.Rounded.Restaurant, "Pas encore de restaurant ici", "Aucun restaurant ne livre à cette adresse pour l'instant.", Services.Eat, EatSoft)
                else -> rows.forEach { r -> RestaurantCard(api, r) { onOpen(r.id) } }
            }
            if (past.isNotEmpty()) {
                SectionTitle("Mes commandes", Modifier.padding(top = 10.dp))
                past.take(10).forEach { o -> MealRow(o) { onOpenOrder(o.id) } }
            }
        }
    }
}

@Composable
private fun MealRow(o: FoodOrder, onClick: () -> Unit) =
    HistoryRow(Icons.Rounded.Restaurant, o.restaurant.name, "${formatDateTime(o.createdAt)} · ${fcfa(o.totalXaf)}", o.label, o.active, Services.Eat, EatSoft, onClick)

@Composable
private fun RestaurantCard(api: Api, r: Restaurant, onClick: () -> Unit) {
    Card(onClick = onClick) {
        if (r.photo != null) FoodPhoto(api, r.photo, r.name, Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(16.dp)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.name, style = MaterialTheme.typography.titleLarge, color = Brand.Navy, modifier = Modifier.weight(1f).padding(end = 10.dp))
            OpenPill(r.open)
        }
        val about = listOfNotNull(r.cuisine, rating(r)).joinToString(" · ")
        if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        Text(delivery(r), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
    }
}

@Composable
private fun OpenPill(open: Boolean) = if (open) Pill("Ouvert", Brand.GoSoft, Brand.Go, dot = true) else Pill("Fermé", Brand.Cloud, Brand.Slate)

private fun rating(r: Restaurant) = r.rating?.let { "★ " + "%.1f".format(it).replace('.', ',') + " (${r.ratingCount})" }

private fun delivery(r: Restaurant) =
    listOfNotNull(r.deliveryFeeXaf?.let { "Livraison ${fcfa(it)}" }, r.distanceMeters?.let { km(it) }, "prêt en ${r.prepMinutes} min").joinToString(" · ")

@Composable
private fun FoodPhoto(api: Api, path: String?, name: String, modifier: Modifier, iconSize: Dp = 48.dp) =
    PublicPhoto(api, path, name, Icons.Rounded.Restaurant, Services.Eat, EatSoft, iconSize, modifier)

/** Carte d'un restaurant : on ajoute les plats au panier. */
@Composable
fun MenuScreen(api: Api, restaurantId: String, place: Picked, basket: Basket?, onBasket: (Basket) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    val current by rememberUpdatedState(basket)
    LaunchedEffect(restaurantId, place) {
        // Carte relue à chaque passage : prix, plats épuisés et livraison à jour, panier gardé.
        try { api.menu(restaurantId, place.at).let { onBasket(current?.copy(menu = it) ?: Basket(it)) } } catch (e: ApiException) { error = e.message }
    }
    if (basket == null) Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Carte", onBack)
        Box(Modifier.padding(16.dp)) { error?.let { Banner(it) } ?: Loading() }
    } else MenuList(api, basket, onBasket, onNext, onBack)
}

@Composable
fun MenuList(api: Api, basket: Basket, onBasket: (Basket) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    val r = basket.menu.restaurant
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(r.name, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                if (r.photo != null) FoodPhoto(api, r.photo, r.name, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(listOfNotNull(r.cuisine, rating(r)).joinToString(" · ").ifEmpty { r.address }, style = MaterialTheme.typography.titleMedium, color = Brand.Navy,
                        modifier = Modifier.weight(1f).padding(end = 10.dp))
                    OpenPill(r.open)
                }
                r.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
                Text(delivery(r), style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
            }
            if (!r.open) Banner("Ce restaurant est fermé pour l'instant. Vous pouvez regarder sa carte.")
            else if (r.deliveryFeeXaf == null) Banner("Ce restaurant est trop loin de votre adresse.")
            basket.menu.dishes.groupBy { it.section }.forEach { (section, dishes) ->
                Card(spacing = 16.dp) {
                    SectionTitle(section)
                    dishes.forEach { d -> DishRow(api, d, basket.quantities[d.id] ?: 0, r.open && r.deliveryFeeXaf != null) { n -> onBasket(basket.with(d.id, n)) } }
                }
            }
        }
        if (basket.count > 0 && r.open && r.deliveryFeeXaf != null) BottomBar {
            BigButton("Panier (${basket.count}) · ${fcfa(basket.mealsXaf)}", onNext, icon = Icons.Rounded.ShoppingBasket)
        }
    }
}

@Composable
private fun DishRow(api: Api, d: Dish, quantity: Int, canOrder: Boolean, onQuantity: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (d.photo != null) FoodPhoto(api, d.photo, d.name, Modifier.padding(end = 14.dp).size(72.dp).clip(RoundedCornerShape(16.dp)), 32.dp)
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(d.name, style = MaterialTheme.typography.titleMedium, color = if (d.available) Brand.Ink else Brand.Slate)
            d.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            Text(if (d.available) fcfa(d.priceXaf) else "Épuisé", style = MaterialTheme.typography.titleSmall, color = if (d.available) Brand.Navy else Brand.Slate)
        }
        if (d.available && canOrder) Stepper(d.name, quantity, onQuantity)
    }
}

/** Moins, quantité, plus. À zéro, seul le plus est montré. */
@Composable
private fun Stepper(name: String, quantity: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (quantity > 0) {
            FilledIconButton({ onChange(quantity - 1) }, Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(EatSoft, Services.Eat)) { Icon(Icons.Rounded.Remove, contentDescription = "Retirer un $name") }
            Text("$quantity", style = MaterialTheme.typography.titleMedium, color = Brand.Navy, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 32.dp).semantics { contentDescription = "$quantity $name dans le panier" })
        }
        FilledIconButton({ onChange(quantity + 1) }, Modifier.size(48.dp), enabled = quantity < 20, shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(Services.Eat, Color.White)) { Icon(Icons.Rounded.Add, contentDescription = "Ajouter un $name") }
    }
}

/** Panier : quantités, précisions, adresse, total, et commande. */
@Composable
fun BasketScreen(
    api: Api, basket: Basket, place: Picked, name: String?, myPhone: String?, onBasket: (Basket) -> Unit, onCreated: (FoodOrder) -> Unit, onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var note by rememberSaveable { mutableStateOf("") }
    var landmark by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf(formatPhone(myPhone)) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Une seule commande même si l'on appuie deux fois ou si le réseau coupe pendant l'envoi ; un panier modifié est une autre commande.
    val key = rememberSaveable(basket.quantities.toString()) { UUID.randomUUID().toString() }
    val r = basket.menu.restaurant
    val total = basket.totalXaf

    Column(Modifier.fillMaxSize().background(Brand.Cloud).imePadding()) {
        ScreenHeader("Votre panier", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(spacing = 14.dp) {
                SectionTitle(r.name, icon = Icons.Rounded.Restaurant, tint = Services.Eat)
                basket.lines.forEach { (d, n) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(d.name, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                            Text(fcfa(d.priceXaf * n), style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                        }
                        Stepper(d.name, n) { onBasket(basket.with(d.id, it)) }
                    }
                }
                if (basket.count == 0) Text("Votre panier est vide.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                Field(note, { note = it.take(300) }, "Message au restaurant (facultatif)", placeholder = "Sans piment, couverts…", singleLine = false)
            }
            Card {
                SectionTitle("Livrer à", icon = Icons.Rounded.Place, tint = Services.Eat)
                Text(place.label, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                Field(landmark, { landmark = it.take(300) }, "Repère (facultatif)", placeholder = "Portail bleu, 2e étage…")
                if (myPhone == null) Field(phone, { phone = it }, "Votre téléphone", keyboard = KeyboardType.Phone, hint = "Le livreur vous appelle s'il ne vous trouve pas.")
            }
            Card {
                PriceLine("Repas", fcfa(basket.mealsXaf))
                r.deliveryFeeXaf?.let { PriceLine("Livraison", fcfa(it)) }
                if (total != null) PriceLine("Total", fcfa(total), strong = true)
                Text("Vous payez en espèces au livreur, à la réception.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
            error?.let { Banner(it) { error = null } }
        }
        BottomBar {
            BigButton(total?.takeIf { basket.count > 0 }?.let { "Commander · ${fcfa(it)}" } ?: "Commander", loading = busy, enabled = basket.count > 0 && total != null, onClick = {
                if (!isCameroonPhone(phone)) { error = "Indiquez un numéro camerounais à 9 chiffres."; return@BigButton }
                scope.launch {
                    busy = true; error = null
                    try {
                        onCreated(api.createOrder(NewFoodOrder(r.id, basket.lines.map { (d, n) -> OrderItem(d.id, n) }, place.at, place.label,
                            landmark.trim().ifBlank { null }, note.trim().ifBlank { null }, name, phone.trim(), total!!), key))
                    } catch (e: ApiException) {
                        error = e.message
                        // Prix, plat ou ouverture changés : on relit la carte, le client revoit le vrai total.
                        if (e.status == 409) runCatching { api.menu(r.id, place.at) }.getOrNull()?.let { onBasket(basket.copy(menu = it)) }
                    } finally {
                        busy = false
                    }
                }
            })
        }
    }
}

/** Suivi d'une commande en direct : l'écran change dès que le restaurant ou le livreur avance. */
@Composable
fun FoodOrderScreen(api: Api, id: String, onBack: () -> Unit, onAgain: () -> Unit) {
    val scope = rememberCoroutineScope()
    var order by remember { mutableStateOf<FoodOrder?>(null) }
    var rider by remember { mutableStateOf<LivePosition?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }

    LaunchedEffect(id, round) {
        while (order?.active != false) {
            try {
                order = api.foodOrder(id, order?.version)
                error = null
            } catch (e: ApiException) {
                if (order == null) error = e.message
                delay(3_000)
            }
        }
    }
    val moving = order?.status == "ON_THE_WAY"
    LaunchedEffect(id, moving) {
        while (moving) {
            rider = runCatching { api.mealPosition(id) }.getOrNull()
            delay(5_000)
        }
        rider = null
    }
    fun act(action: suspend () -> FoodOrder) = scope.launch {
        busy = true; error = null
        try { order = action() } catch (e: ApiException) { error = e.message }
        busy = false
        round++
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(order?.reference ?: "Commande", onBack)
        val o = order
        if (o == null) {
            Box(Modifier.fillMaxSize().padding(16.dp)) { error?.let { Banner(it) } ?: Loading() }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (moving) {
                val pins = listOfNotNull(
                    MapPin(LatLng(o.restaurant.lat, o.restaurant.lng), Services.Eat.toArgb(), o.restaurant.name),
                    MapPin(LatLng(o.dropoff.lat, o.dropoff.lng), Brand.Navy.toArgb(), "Chez vous"),
                    rider?.let { MapPin(LatLng(it.lat, it.lng), Brand.Go.toArgb(), "Livreur") },
                )
                TrackingMap(pins, Modifier.fillMaxWidth().height(230.dp))
            }
            FoodOrderDetails(o, busy, error, onDismiss = { error = null }, onCancel = { act { api.cancelOrder(o.id) } },
                onRate = { stars -> act { api.rateOrder(o.id, RatingBody(stars)) } }, onAgain = onAgain)
        }
    }
}

private val STEPS = listOf("SENT" to "Envoyée", "ACCEPTED" to "Préparée", "ON_THE_WAY" to "En route", "DELIVERED" to "Livrée")

@Composable
fun FoodOrderDetails(
    o: FoodOrder, busy: Boolean, error: String?, onDismiss: () -> Unit, onCancel: () -> Unit, onRate: (Int) -> Unit, onAgain: () -> Unit,
) {
    val context = LocalContext.current
    var confirmCancel by remember { mutableStateOf(false) }
    val failed = o.status in setOf("REFUSED", "MISSED", "CANCELLED", "NOT_DELIVERED")
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        error?.let { Banner(it, onClose = onDismiss) }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.label, style = MaterialTheme.typography.titleLarge, color = Brand.Navy, modifier = Modifier.weight(1f).padding(end = 10.dp))
                if (o.active) Pill("En direct", Brand.GoSoft, Brand.Go, dot = true)
            }
            if (!failed) Progress(o.status)
            explain(o)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            if (failed && o.endedBy != "CLIENT") BigButton("Choisir un autre restaurant", onAgain)
        }
        if (!o.handoverCode.isNullOrBlank() && o.active) CodeCard("Code de remise", o.handoverCode, "Donnez-le au livreur quand vous avez votre repas en main.")
        if (!failed) o.courier?.let { c ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.name)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(c.name ?: "Votre livreur", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                        Text("Il apporte votre repas", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    }
                    c.phone?.let { RoundAction(Icons.Rounded.Call, "Appeler", Services.Eat) { dial(context, it) } }
                }
            }
        }
        if (o.status == "DELIVERED") Card {
            SectionTitle(if (o.stars == null) "Comment était votre repas ?" else "Merci pour votre note")
            StarRow(o.stars, enabled = !busy, onRate)
        }
        Card {
            SectionTitle(o.restaurant.name, icon = Icons.Rounded.Restaurant, tint = Services.Eat)
            o.lines.forEach { PriceLine("${it.quantity} × ${it.name}", fcfa(it.priceXaf * it.quantity)) }
            PriceLine("Livraison", fcfa(o.deliveryFeeXaf))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
            PriceLine("Total", fcfa(o.totalXaf), strong = true)
            if (o.active) Text("En espèces au livreur, à la réception.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            o.note?.let { Text("Message : $it", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            o.dropoff.address?.let { Text("Livrer à : " + listOfNotNull(it, o.dropoff.landmark).joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            if (o.active) o.restaurant.phone?.let { phone -> SecondaryButton("Appeler le restaurant", { dial(context, phone) }, icon = Icons.Rounded.Call) }
        }
        if (o.canCancel) {
            if (confirmCancel) Card(color = Brand.StopSoft) {
                Text("Annuler cette commande ?", style = MaterialTheme.typography.bodyLarge, color = Brand.Stop)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Garder", { confirmCancel = false }, Modifier.weight(1f))
                    BigButton("Annuler", onCancel, Modifier.weight(1f), color = Brand.Stop, contentColor = Color.White, loading = busy)
                }
            } else SecondaryButton("Annuler la commande", { confirmCancel = true }, color = Brand.Stop)
        }
        Gap(8)
    }
}

private fun explain(o: FoodOrder): String? = when (o.status) {
    "SENT" -> "${o.restaurant.name} a reçu votre commande et a 5 minutes pour répondre."
    "ACCEPTED" -> "Prêt vers ${formatTime(o.readyAt)}." + courierText(o)
    "READY" -> if (o.deliveryStep == "ASSIGNED") "Le livreur vient le chercher au restaurant." else "Nous cherchons un livreur près du restaurant."
    "ON_THE_WAY" -> if (o.deliveryStep == "FAILED") "Appelez-le : il a votre repas." else null
    "REFUSED", "CANCELLED", "NOT_DELIVERED" -> listOfNotNull(o.reason, "Rien n'est à payer.").joinToString(" · ")
    "MISSED" -> "Rien n'est à payer. Essayez un autre restaurant."
    else -> null
}

private fun courierText(o: FoodOrder) = when (o.deliveryStep) {
    "SEARCHING" -> " Nous cherchons un livreur."
    "ASSIGNED" -> " Le livreur va au restaurant."
    else -> ""
}

/** Quatre étapes, remplies au fur et à mesure. */
@Composable
private fun Progress(status: String) {
    val at = when (status) { "READY" -> 1; else -> STEPS.indexOfFirst { it.first == status } }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Étape ${at + 1} sur ${STEPS.size} : ${STEPS[at].second}" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        STEPS.forEachIndexed { i, (_, label) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(6.dp).background(if (i <= at) Services.Eat else Brand.Line, CircleShape))
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (i <= at) Brand.Navy else Brand.Slate, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
