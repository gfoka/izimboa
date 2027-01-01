package com.izimboa.livreur.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WrongLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.izimboa.livreur.data.Delivery
import com.izimboa.livreur.domain.FAILURE_REASONS
import com.izimboa.livreur.domain.NextAction
import com.izimboa.livreur.domain.Status
import com.izimboa.livreur.domain.digits
import com.izimboa.livreur.domain.fcfa
import com.izimboa.livreur.domain.headingToPickup
import com.izimboa.livreur.domain.nextAction

/** Écrans de la course en cours, une action principale à la fois. */
@Composable
fun DeliveryScreen(
    d: Delivery,
    busy: Boolean,
    message: String?,
    onPickUp: () -> Unit,
    onDepart: () -> Unit,
    onDeliver: (String) -> Unit,
    onFail: (String) -> Unit,
    onRetry: () -> Unit,
    onReturn: () -> Unit,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
    info: String? = null,
    pendingActions: Long = 0,
) {
    var mode by remember(d.id, d.status) { mutableStateOf(Mode.MAIN) }
    when {
        d.status == Status.DELIVERED || d.status == Status.RETURNED || d.status == Status.CANCELLED -> DoneScreen(d, onClose)
        mode == Mode.CODE -> CodeScreen(
            hint = if (d.pricing.codAmount > 0) "Encaissez ${fcfa(d.pricing.codAmount)}, puis demandez le code reçu sur WhatsApp."
            else "Demandez au client le code reçu sur WhatsApp.",
            button = "Valider la livraison", busy = busy, message = message, onSubmit = onDeliver, onBack = { mode = Mode.MAIN; onDismiss() })
        mode == Mode.PROBLEM -> ProblemScreen(busy, onReason = { onFail(it); mode = Mode.MAIN }, onBack = { mode = Mode.MAIN })
        else -> MainStep(d, busy, message, onPickUp, onDepart, { mode = Mode.CODE }, { mode = Mode.PROBLEM }, onRetry, onReturn, onDismiss, info, pendingActions)
    }
}

private enum class Mode { MAIN, CODE, PROBLEM }

@Composable
private fun MainStep(
    d: Delivery, busy: Boolean, message: String?,
    onPickUp: () -> Unit, onDepart: () -> Unit, onEnterCode: () -> Unit, onProblem: () -> Unit,
    onRetry: () -> Unit, onReturn: () -> Unit, onDismiss: () -> Unit,
    info: String?, pendingActions: Long,
) {
    val context = LocalContext.current
    val toPickup = headingToPickup(d.status)
    val stop = if (toPickup) d.pickup else d.dropoff
    val phone = if (toPickup) d.pickupPhone else d.recipientPhone
    val who = if (toPickup) "Vendeur" else d.recipientName

    SystemBars(darkTop = true, darkBottom = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        StepHeader(d.reference, badge = if (d.express) "Express" else null, first = "Ramassage", second = "Livraison", onSecond = !toPickup)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DestinationCard(
                icon = if (toPickup) Icons.Rounded.Storefront else Icons.Rounded.Home, action = if (toPickup) "Allez ramasser le colis" else "Allez livrer",
                address = stop.address, landmark = stop.landmark, who = who,
            ) {
                RoundAction(Icons.Rounded.Call, "Appeler", Brand.Navy, Modifier.weight(1f)) { dial(context, phone) }
                RoundAction(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", Brand.WhatsApp, Modifier.weight(1f)) { whatsapp(context, phone) }
                RoundAction(Icons.Rounded.Navigation, "Itinéraire", Brand.Sun, Modifier.weight(1f), contentColor = Brand.Navy) { navigate(context, stop.lat, stop.lng) }
            }
            if (d.pricing.codAmount > 0 && d.status != Status.ASSIGNED) CashCard("À encaisser", d.pricing.codAmount)
            if (d.packageDescription != null) InfoCard(Icons.Rounded.Inventory2, "Le colis", d.packageDescription)
            if (toPickup) InfoCard(Icons.Rounded.Home, "Ensuite, livraison à", d.dropoff.address)
            if (d.status == Status.FAILED) {
                Banner("Échec signalé. Faites une nouvelle tentative ou rapportez le colis au vendeur.")
            }
            if (message != null) Banner(message, onClose = onDismiss)
            else if (info != null) Banner(info, error = false, onClose = onDismiss)
            if (pendingActions > 0 && info == null) {
                InfoCard(Icons.Rounded.CloudOff, if (pendingActions > 1) "$pendingActions actions en attente de réseau" else "1 action en attente de réseau", "Envoi automatique dès que le réseau revient.")
            }
        }

        BottomBar {
            when (nextAction(d.status)) {
                NextAction.PICK_UP -> BigButton(NextAction.PICK_UP.label, onPickUp, icon = Icons.Rounded.Inventory2, loading = busy)
                NextAction.DEPART -> BigButton(NextAction.DEPART.label, onDepart, icon = Icons.Rounded.TwoWheeler, loading = busy)
                NextAction.ENTER_CODE -> {
                    BigButton(NextAction.ENTER_CODE.label, onEnterCode, color = Brand.Go, contentColor = Color.White, icon = Icons.Rounded.CheckCircle, enabled = !busy)
                    ProblemButton(onProblem)
                }
                NextAction.AFTER_FAILURE -> {
                    if (d.deliveryAttempts < 2) BigButton(NextAction.AFTER_FAILURE.label, onRetry, icon = Icons.Rounded.TwoWheeler, loading = busy)
                    BigButton("Rapporter au vendeur", onReturn, color = Brand.Navy, contentColor = Color.White, icon = Icons.AutoMirrored.Rounded.Undo, enabled = !busy)
                }
                NextAction.NONE -> Unit
            }
        }
    }
}

/** Où aller maintenant : la seule information à lire en roulant, puis trois gros boutons. */
@Composable
internal fun DestinationCard(icon: ImageVector, action: String, address: String, landmark: String?, who: String, actions: @Composable RowScope.() -> Unit) {
    Card(spacing = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint = Brand.SunText, background = Brand.SunSoft, size = 44.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(action, style = MaterialTheme.typography.labelMedium, color = Brand.SunText)
                Text(who, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(address, style = MaterialTheme.typography.headlineMedium, color = Brand.Navy)
        if (landmark != null) {
            Spacer(Modifier.height(6.dp))
            Text(landmark, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), content = actions)
    }
}

@Composable
internal fun InfoCard(icon: ImageVector, label: String, text: String) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, size = 44.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Slate)
                Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            }
        }
    }
}

@Composable
internal fun ProblemButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Brand.Stop)
        Spacer(Modifier.width(8.dp))
        Text("Signaler un problème", style = MaterialTheme.typography.titleMedium, color = Brand.Stop)
    }
}

/** En-tête : référence et les deux étapes (ramassage → livraison, ou client → arrivée). */
@Composable
internal fun StepHeader(reference: String, badge: String?, first: String, second: String, onSecond: Boolean) {
    Column(
        Modifier.fillMaxWidth().background(Brand.Navy, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
    ) {
        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(reference, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
            if (badge != null) Pill(badge, Brand.Sun, Brand.Navy)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepDot("1", first, active = !onSecond, done = onSecond)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp).height(4.dp).background(if (onSecond) Brand.Sun else Brand.Navy2, CircleShape))
            StepDot("2", second, active = onSecond, done = false)
        }
    }
}

@Composable
private fun StepDot(n: String, label: String, active: Boolean, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(34.dp).background(if (active || done) Brand.Sun else Brand.Navy2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Rounded.Check, contentDescription = "Fait", tint = Brand.Navy, modifier = Modifier.size(22.dp))
            else Text(n, style = MaterialTheme.typography.titleMedium, color = if (active) Brand.Navy else Color.White.copy(alpha = 0.75f))
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (active) Color.White else Color.White.copy(alpha = 0.75f))
    }
}

/** Saisie du code du client (remise d'un colis, départ d'un passager) : 4 grandes cases et un pavé numérique géant (utilisable avec un gant). */
@Composable
internal fun CodeScreen(hint: String, button: String, busy: Boolean, message: String?, onSubmit: (String) -> Unit, onBack: () -> Unit) {
    var code by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)
    SystemBars(darkTop = false)
    // Petit téléphone (5 pouces) : cases et touches un peu moins hautes, pour que tout tienne sans défiler.
    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding()) {
        val small = maxHeight < 720.dp
        Column {
            BackTitle("Code du client", onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { i ->
                        val c = code.getOrNull(i)
                        val color = when { message != null && code.isEmpty() -> Brand.Stop; i == code.length -> Brand.Sun; c != null -> Brand.Navy; else -> Brand.Line }
                        Box(
                            Modifier.weight(1f).height(if (small) 68.dp else 92.dp).background(Color.White, RoundedCornerShape(20.dp))
                                .border(if (i == code.length) 3.dp else 2.dp, color, RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text(c?.toString() ?: "", style = MaterialTheme.typography.displayMedium, color = Brand.Navy) }
                    }
                }
                if (message != null) Banner(message)
            }
            Keypad(
                keyHeight = if (small) 54.dp else 68.dp,
                onDigit = { if (code.length < 4) code += it },
                onDelete = { code = code.dropLast(1) },
            )
            BottomBar {
                BigButton(button, { onSubmit(code) }, color = Brand.Go, contentColor = Color.White, enabled = code.length == 4, loading = busy)
            }
        }
    }
}

/** Retour et titre, sur fond clair. */
@Composable
internal fun BackTitle(title: String, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = if (onBack != null) 6.dp else 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = Brand.Navy, modifier = Modifier.size(28.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Brand.Navy, modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun Keypad(keyHeight: Dp, onDigit: (Char) -> Unit, onDelete: () -> Unit) {
    val rows = listOf("123", "456", "789", " 0<")
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val mod = Modifier.weight(1f).height(keyHeight)
                    val shape = RoundedCornerShape(18.dp)
                    when (k) {
                        ' ' -> Spacer(mod)
                        '<' -> Button(onClick = onDelete, modifier = mod, shape = shape,
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.Line, contentColor = Brand.Navy)) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Effacer", modifier = Modifier.size(28.dp))
                        }
                        else -> Button(onClick = { onDigit(k) }, modifier = mod, shape = shape, border = BorderStroke(1.dp, Brand.Line), contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Brand.Navy)) {
                            Text(k.toString(), style = MaterialTheme.typography.headlineLarge)
                        }
                    }
                }
            }
        }
    }
}

/** Motif d'échec en un appui. */
@Composable
private fun ProblemScreen(busy: Boolean, onReason: (String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    SystemBars(darkTop = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding()) {
        BackTitle("Que se passe-t-il ?", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Touchez le motif. Votre position est enregistrée avec le signalement.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
            Spacer(Modifier.height(4.dp))
            FAILURE_REASONS.forEach { r -> ReasonRow(reasonIcon(r), r, enabled = !busy) { onReason(r) } }
        }
    }
}

private fun reasonIcon(reason: String): ImageVector = when (reason) {
    "Destinataire absent" -> Icons.Rounded.PersonOff
    "Destinataire injoignable" -> Icons.Rounded.PhoneDisabled
    "Refuse le colis" -> Icons.Rounded.Block
    "Adresse introuvable" -> Icons.Rounded.WrongLocation
    "Pas l'argent pour payer" -> Icons.Rounded.MoneyOff
    else -> Icons.Rounded.Warning
}

@Composable
internal fun ReasonRow(icon: ImageVector, text: String, enabled: Boolean, onClick: () -> Unit) {
    Card(onClick = { if (enabled) onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint = Brand.Stop, background = Brand.StopSoft)
            Text(text, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
        }
    }
}

@Composable
private fun DoneScreen(d: Delivery, onClose: () -> Unit) {
    val ok = d.status == Status.DELIVERED
    ResultScreen(
        ok = ok,
        title = when (d.status) {
            Status.DELIVERED -> "Livraison réussie !"
            Status.RETURNED -> "Colis rapporté au vendeur"
            else -> "Course annulée"
        },
        lines = if (ok && d.pricing.codAmount > 0) listOf("Vous avez encaissé" to fcfa(d.pricing.codAmount)) else emptyList(),
        note = if (ok && d.pricing.codAmount > 0) "Gardez cet argent pour le reversement du soir." else null,
        onClose = onClose,
    )
}

/** Fin d'une livraison ou d'un trajet : le résultat en grand, puis l'argent, comme sur un reçu. */
@Composable
internal fun ResultScreen(ok: Boolean, title: String, lines: List<Pair<String, String>>, note: String?, onClose: () -> Unit) {
    SystemBars(darkTop = true)
    Column(
        Modifier.fillMaxSize().background(if (ok) Brand.Go else Brand.Navy).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(148.dp).background(Color.White.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(112.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (ok) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Undo, contentDescription = null,
                        tint = if (ok) Brand.Go else Brand.Navy, modifier = Modifier.size(68.dp))
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(title, style = MaterialTheme.typography.displayMedium, color = Color.White, textAlign = TextAlign.Center)
            if (lines.isNotEmpty() || note != null) {
                Spacer(Modifier.height(26.dp))
                Card(spacing = 14.dp) {
                    lines.forEachIndexed { i, (label, amount) ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
                        Column {
                            Text(label, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                            Text(amount, style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
                        }
                    }
                    if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        BigButton("Terminer", onClose, color = Color.White, contentColor = if (ok) Brand.Go else Brand.Navy)
    }
}

// ---- Applications du téléphone ----

internal fun dial(context: Context, phone: String) =
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }

internal fun whatsapp(context: Context, phone: String) =
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${digits(phone)}"))) }

/** Itinéraire (deux-roues par défaut) dans Google Maps, sinon n'importe quelle application de carte. */
internal fun navigate(context: Context, lat: Double, lng: Double, mode: Char = 'l') {
    val maps = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lng&mode=$mode")).setPackage("com.google.android.apps.maps")
    if (runCatching { context.startActivity(maps) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))) }
    }
}
