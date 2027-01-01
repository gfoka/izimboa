package com.izimboa.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.Delivery
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.data.LatLng
import com.izimboa.app.data.LivePosition
import com.izimboa.app.data.Statuses
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mes envois, du plus récent au plus ancien. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DeliveriesScreen(api: Api, onOpen: (String) -> Unit, onNew: () -> Unit) {
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<DeliverySummary>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    suspend fun load() {
        try { list = api.mine(); error = null } catch (e: ApiException) { error = e.message; if (list == null) list = emptyList() }
    }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Mes envois", onBack = null)
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } }, modifier = Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { item { Box(Modifier.padding(vertical = 12.dp)) { Banner(it) { error = null } } } }
                val l = list
                when {
                    l == null -> item { Loading() }
                    l.isEmpty() -> item {
                        EmptyState(Icons.Rounded.Inventory2, "Aucun envoi pour l'instant", "Votre premier colis part en quelques minutes.") { BigButton("Envoyer un colis", onClick = onNew) }
                    }
                    else -> items(l, key = { it.id }) { d -> DeliveryRow(d) { onOpen(d.id) } }
                }
            }
        }
    }
}

/** Suivi d'un envoi : étapes, livreur en direct sur la carte, code de remise, prix, annulation. */
@Composable
fun DeliveryScreen(api: Api, id: String, justCreated: Boolean, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf<Delivery?>(null) }
    var courier by remember { mutableStateOf<LivePosition?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Actualisation : toutes les 10 s tant que la livraison est en cours (position du livreur comprise).
    LaunchedEffect(id) {
        while (true) {
            try {
                val fresh = api.delivery(id)
                d = fresh; error = null
                courier = if (fresh.status in setOf("ASSIGNED", "PICKED_UP", "IN_TRANSIT")) runCatching { api.courierPosition(id) }.getOrNull() else null
                if (fresh.status in Statuses.final) break
            } catch (e: ApiException) {
                if (d == null) error = e.message
            }
            delay(10_000)
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(d?.reference ?: "Envoi", onBack)
        val x = d
        if (x == null) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                if (error != null) Banner(error!!) else Loading()
            }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val pins = buildList {
                add(MapPin(LatLng(x.pickup.lat, x.pickup.lng), Brand.Navy.toArgb(), "Ramassage"))
                add(MapPin(LatLng(x.dropoff.lat, x.dropoff.lng), Services.Parcel.toArgb(), "Livraison"))
                courier?.let { add(MapPin(LatLng(it.lat, it.lng), Brand.Go.toArgb(), "Livreur")) }
            }
            TrackingMap(pins, Modifier.fillMaxWidth().height(230.dp))
            DeliveryDetails(x, live = courier != null, justCreated = justCreated, busy = busy, error = error, onDismiss = { error = null }, onCancel = {
                scope.launch {
                    busy = true
                    try { d = api.cancel(x.id) } catch (e: ApiException) { error = e.message }
                    busy = false
                }
            })
        }
    }
}

/** Tout ce qui est sous la carte : état, code, adresses, prix, annulation. */
@Composable
fun DeliveryDetails(x: Delivery, live: Boolean, justCreated: Boolean, busy: Boolean, error: String?, onDismiss: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var confirmCancel by remember { mutableStateOf(false) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (justCreated) Banner("Livraison commandée. Nous cherchons le livreur le plus proche, et votre destinataire reçoit le suivi sur WhatsApp.", error = false)
        error?.let { Banner(it, onClose = onDismiss) }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Statuses.of(x.status), style = MaterialTheme.typography.titleLarge, color = Brand.Navy, modifier = Modifier.weight(1f))
                if (live) Pill("En direct", Brand.GoSoft, Brand.Go, dot = true)
            }
            Progress(x.status)
            x.timeline.lastOrNull()?.let { Text("Mis à jour à ${formatTime(it.at)}", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
        }
        if (!x.handoverCode.isNullOrBlank() && x.status !in Statuses.final) {
            CodeCard("Code de remise", x.handoverCode, "Le destinataire le donne au livreur à la remise. Il l'a reçu sur WhatsApp ; ne le donnez qu'à lui.")
        }
        Card {
            RouteLine(listOf(
                RouteStop("Ramassage", x.pickup.address ?: "", x.pickup.landmark, Brand.Navy),
                RouteStop("Livraison", x.dropoff.address ?: "", x.dropoff.landmark, Services.Parcel),
            ))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
            Text(listOfNotNull(x.recipientName, formatPhone(x.recipientPhone).ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            x.packageDescription?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                x.recipientPhone?.let { phone -> SecondaryButton("Appeler", { dial(context, phone) }, Modifier.weight(1f), icon = Icons.Rounded.Call) }
                x.trackingUrl?.let { url -> SecondaryButton("Suivi", { share(context, x, url) }, Modifier.weight(1f), icon = Icons.Rounded.Share) }
            }
        }
        Card {
            SectionTitle("Prix", icon = Icons.Rounded.Payments)
            PriceLine("Course", fcfa(x.pricing.basePrice))
            if (x.pricing.expressSurcharge > 0) PriceLine("Express", fcfa(x.pricing.expressSurcharge))
            if (x.pricing.codCommission > 0) PriceLine("Commission sur l'encaissement", fcfa(x.pricing.codCommission))
            PriceLine("Frais Izimboa", fcfa(x.pricing.totalFee), strong = true)
            if (x.pricing.codAmount > 0) PriceLine("À encaisser auprès du destinataire", fcfa(x.pricing.codAmount))
        }
        if (x.status in Statuses.cancellable) {
            if (confirmCancel) {
                Card(color = Brand.StopSoft) {
                    Text("Annuler cette livraison ? C'est gratuit tant que le colis n'est pas ramassé.", style = MaterialTheme.typography.bodyLarge, color = Brand.Stop)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryButton("Garder", { confirmCancel = false }, Modifier.weight(1f))
                        BigButton("Annuler", onCancel, Modifier.weight(1f), color = Brand.Stop, contentColor = Color.White, loading = busy)
                    }
                }
            } else {
                SecondaryButton("Annuler la livraison", { confirmCancel = true }, color = Brand.Stop)
            }
        }
        Gap(8)
    }
}

@Composable
private fun Progress(status: String) {
    val i = Statuses.progress.indexOf(status)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Statuses.progress.forEachIndexed { k, _ ->
            val on = i >= k
            Box(Modifier.weight(1f).height(6.dp).background(if (on) Services.Parcel else Brand.Line, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
internal fun StopLine(label: String, address: String?, detail: String?, color: Color) = RouteLine(listOf(RouteStop(label, address ?: "", detail, color)))

internal fun dial(context: Context, phone: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))) }
}

private fun share(context: Context, d: Delivery, url: String) {
    val text = "Votre colis Izimboa ${d.reference} est en route. Suivez le livreur ici : $url"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, "Envoyer le suivi au destinataire")) }
}
