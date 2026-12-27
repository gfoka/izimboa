package com.izimboa.livreur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izimboa.livreur.data.Ride
import com.izimboa.livreur.data.RideOffer
import com.izimboa.livreur.domain.distance
import com.izimboa.livreur.domain.fcfa
import kotlinx.coroutines.delay

/** Passager proposé : même écran que pour un colis (gain en énorme, deux gros boutons, sonnerie). */
@Composable
fun RideOfferScreen(offer: RideOffer, receivedAt: Long, busy: Boolean, onAccept: () -> Unit, onDecline: () -> Unit, onExpired: () -> Unit) {
    var left by remember(offer.offerId) { mutableIntStateOf(remaining(offer.secondsLeft, receivedAt)) }
    LaunchedEffect(offer.offerId) {
        while (left > 0) {
            delay(1000)
            left = remaining(offer.secondsLeft, receivedAt)
        }
        onExpired()
    }
    Ring(offer.offerId)
    Column(Modifier.fillMaxSize().background(Brand.Navy).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NOUVEAU PASSAGER", style = MaterialTheme.typography.titleMedium, color = Brand.Sun)
                Spacer(Modifier.height(6.dp))
                Pill(if (offer.category == "MOTO") "MOTO" else "VOITURE", Brand.Sun, Brand.Navy)
            }
            Countdown(left, offer.secondsLeft.coerceAtLeast(1))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(8.dp))
            Text("Vous gagnez", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f))
            Text(fcfa(offer.driverEarningXaf), style = MaterialTheme.typography.displayLarge, color = Color.White)
            Fact(vehicleIcon(offer.category), "${distance(offer.distanceToPickupMeters)} jusqu'au client")
            Fact(Icons.Filled.Place, "Trajet de ${distance(offer.distanceMeters)}")
            Stop("DÉPART", offer.pickup.address, offer.note, Brand.Sun)
            Stop("ARRIVÉE", offer.dropoff.address, null, Color.White)
        }
        Spacer(Modifier.height(12.dp))
        BigButton("ACCEPTER", onAccept, color = Brand.Go, contentColor = Color.White, icon = Icons.Filled.Check, loading = busy)
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Refuser", onDecline, color = Color.White, enabled = !busy)
    }
}

private fun vehicleIcon(category: String) = if (category == "MOTO") Icons.Filled.TwoWheeler else Icons.Filled.DirectionsCar

class RideActions(
    val arrived: () -> Unit, val start: (String) -> Unit, val complete: () -> Unit,
    val cancel: (clientAbsent: Boolean) -> Unit, val close: () -> Unit, val dismiss: () -> Unit,
)

private enum class RideMode { MAIN, CODE, PROBLEM }

/** Trajet en cours : une action principale à la fois, comme pour une livraison. */
@Composable
fun RideScreen(r: Ride, busy: Boolean, message: String?, actions: RideActions) {
    var mode by remember(r.id, r.status) { mutableStateOf(RideMode.MAIN) }
    when {
        !r.active -> RideDone(r, actions.close)
        mode == RideMode.CODE -> CodeScreen(
            hint = "Demandez au client le code à 4 chiffres affiché dans son application Izimboa.",
            button = "DÉMARRER LE TRAJET", busy = busy, message = message, onSubmit = actions.start,
            onBack = { mode = RideMode.MAIN; actions.dismiss() },
        )
        mode == RideMode.PROBLEM -> RideProblem(r, busy, onCancel = { actions.cancel(it) }, onBack = { mode = RideMode.MAIN })
        else -> RideStep(r, busy, message, actions, onCode = { mode = RideMode.CODE }, onProblem = { mode = RideMode.PROBLEM })
    }
}

@Composable
private fun RideStep(r: Ride, busy: Boolean, message: String?, actions: RideActions, onCode: () -> Unit, onProblem: () -> Unit) {
    val context = LocalContext.current
    val toClient = r.status != "ONGOING"
    val place = if (toClient) r.pickup else r.dropoff
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding().navigationBarsPadding()) {
        StepHeader(r.reference, badge = null, first = "Client", second = "Arrivée", onSecond = !toClient)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card {
                Text(
                    when (r.status) { "ACCEPTED" -> "ALLEZ CHERCHER LE CLIENT"; "ARRIVED" -> "ATTENDEZ LE CLIENT"; else -> "CONDUISEZ LE CLIENT" },
                    style = MaterialTheme.typography.bodyMedium, color = Brand.Slate,
                )
                Text(place.address, style = MaterialTheme.typography.headlineMedium, color = Brand.Navy)
                if (toClient && r.note != null) Text(r.note, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                Text(r.clientName ?: "Client", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    r.clientPhone?.let { phone ->
                        RoundAction(Icons.Filled.Call, "Appeler", Brand.Navy) { dial(context, phone) }
                        RoundAction(Icons.Filled.Chat, "WhatsApp", Brand.WhatsApp) { whatsapp(context, phone) }
                    }
                    RoundAction(Icons.Filled.Navigation, "Itinéraire", Brand.Sun) {
                        navigate(context, place.lat, place.lng, mode = if (r.category == "MOTO") 'l' else 'd')
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Brand.SunSoft, RoundedCornerShape(20.dp)).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Payments, contentDescription = null, tint = Brand.Navy, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("À ENCAISSER À L'ARRIVÉE", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    Text(fcfa(r.priceXaf), style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
                    Text("dont ${fcfa(r.driverEarningXaf)} pour vous", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                }
            }
            if (message != null) Banner(message, onClose = actions.dismiss)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (r.status) {
                "ACCEPTED" -> BigButton("JE SUIS ARRIVÉ", actions.arrived, icon = Icons.Filled.Place, loading = busy)
                "ARRIVED" -> BigButton("LE CLIENT EST LÀ : SAISIR LE CODE", onCode, icon = Icons.Filled.Person, enabled = !busy)
                else -> BigButton("TRAJET TERMINÉ", actions.complete, color = Brand.Go, contentColor = Color.White, icon = Icons.Filled.CheckCircle, loading = busy)
            }
            if (toClient) TextButton(onClick = onProblem, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Brand.Stop)
                Spacer(Modifier.width(8.dp))
                Text("Signaler un problème", style = MaterialTheme.typography.titleMedium, color = Brand.Stop)
            }
        }
    }
}

@Composable
private fun RideProblem(r: Ride, busy: Boolean, onCancel: (Boolean) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Retour", style = MaterialTheme.typography.titleMedium, color = Brand.Navy) }
        Text("Que se passe-t-il ?", style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
        if (r.status == "ARRIVED") {
            Text("Appelez d'abord le client. S'il ne vient pas, le trajet est annulé.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
            SecondaryButton("Le client est absent", { onCancel(true) }, color = Brand.Stop, enabled = !busy)
        }
        Text("Si vous ne pouvez pas faire ce trajet, un autre chauffeur est cherché tout de suite.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        SecondaryButton("Je ne peux pas faire ce trajet", { onCancel(false) }, color = Brand.Stop, enabled = !busy)
    }
}

@Composable
private fun RideDone(r: Ride, onClose: () -> Unit) {
    val ok = r.status == "COMPLETED"
    Column(
        Modifier.fillMaxSize().background(if (ok) Brand.Go else Brand.Navy).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Undo, contentDescription = null, tint = Color.White, modifier = Modifier.size(120.dp))
        Spacer(Modifier.height(16.dp))
        Text(if (ok) "Trajet terminé !" else "Trajet annulé", style = MaterialTheme.typography.displayMedium, color = Color.White, textAlign = TextAlign.Center)
        if (ok) {
            Spacer(Modifier.height(12.dp))
            Text("Encaissez ${fcfa(r.priceXaf)} auprès du client.\nVotre gain : ${fcfa(r.driverEarningXaf)}.",
                style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        BigButton("TERMINER", onClose, color = Color.White, contentColor = if (ok) Brand.Go else Brand.Navy)
    }
}
