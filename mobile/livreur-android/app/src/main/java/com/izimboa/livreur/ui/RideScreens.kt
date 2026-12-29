package com.izimboa.livreur.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    OfferLayout(
        title = "Nouveau passager", badge = if (offer.category == "MOTO") "Moto" else "Voiture", left = left, total = offer.secondsLeft,
        earning = offer.driverEarningXaf, vehicle = vehicleIcon(offer.category),
        toPickup = distance(offer.distanceToPickupMeters) to "jusqu'au client", trip = distance(offer.distanceMeters) to "de trajet",
        stops = listOf(
            RouteStop("Départ", offer.pickup.address, offer.note, Brand.Sun),
            RouteStop("Arrivée", offer.dropoff.address, null, Color.White),
        ),
        cash = 0, busy = busy, onAccept = onAccept, onDecline = onDecline,
    )
}

private fun vehicleIcon(category: String) = if (category == "MOTO") Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar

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
            button = "Démarrer le trajet", busy = busy, message = message, onSubmit = actions.start,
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
    SystemBars(darkTop = true, darkBottom = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        StepHeader(r.reference, badge = null, first = "Client", second = "Arrivée", onSecond = !toClient)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DestinationCard(
                icon = if (toClient) Icons.Rounded.Person else Icons.Rounded.Flag,
                action = when (r.status) { "ACCEPTED" -> "Allez chercher le client"; "ARRIVED" -> "Attendez le client"; else -> "Conduisez le client" },
                address = place.address, landmark = if (toClient) r.note else null, who = r.clientName ?: "Client",
            ) {
                r.clientPhone?.let { phone ->
                    RoundAction(Icons.Rounded.Call, "Appeler", Brand.Navy, Modifier.weight(1f)) { dial(context, phone) }
                    RoundAction(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", Brand.WhatsApp, Modifier.weight(1f)) { whatsapp(context, phone) }
                }
                RoundAction(Icons.Rounded.Navigation, "Itinéraire", Brand.Sun, Modifier.weight(1f), contentColor = Brand.Navy) {
                    navigate(context, place.lat, place.lng, mode = if (r.category == "MOTO") 'l' else 'd')
                }
            }
            CashCard("À encaisser à l'arrivée", r.priceXaf, "dont ${fcfa(r.driverEarningXaf)} pour vous")
            if (toClient) InfoCard(Icons.Rounded.Flag, "Ensuite, arrivée à", r.dropoff.address)
            if (message != null) Banner(message, onClose = actions.dismiss)
        }
        BottomBar {
            when (r.status) {
                "ACCEPTED" -> BigButton("Je suis arrivé", actions.arrived, icon = Icons.Rounded.Place, loading = busy)
                "ARRIVED" -> BigButton("Saisir le code du client", onCode, icon = Icons.Rounded.Pin, enabled = !busy)
                else -> BigButton("Trajet terminé", actions.complete, color = Brand.Go, contentColor = Color.White, icon = Icons.Rounded.CheckCircle, loading = busy)
            }
            if (toClient) ProblemButton(onProblem)
        }
    }
}

@Composable
private fun RideProblem(r: Ride, busy: Boolean, onCancel: (Boolean) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    SystemBars(darkTop = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding()) {
        BackTitle("Que se passe-t-il ?", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (r.status == "ARRIVED") {
                Text("Appelez d'abord le client. S'il ne vient pas, le trajet est annulé.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                ReasonRow(Icons.Rounded.PersonOff, "Le client est absent", enabled = !busy) { onCancel(true) }
                Spacer(Modifier.height(8.dp))
            }
            Text("Si vous ne pouvez pas faire ce trajet, un autre chauffeur est cherché tout de suite.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
            ReasonRow(Icons.Rounded.Block, "Je ne peux pas faire ce trajet", enabled = !busy) { onCancel(false) }
        }
    }
}

@Composable
private fun RideDone(r: Ride, onClose: () -> Unit) {
    val ok = r.status == "COMPLETED"
    ResultScreen(
        ok = ok, title = if (ok) "Trajet terminé !" else "Trajet annulé",
        lines = if (ok) listOf("Encaissez auprès du client" to fcfa(r.priceXaf), "Votre gain" to fcfa(r.driverEarningXaf)) else emptyList(),
        note = null, onClose = onClose,
    )
}
