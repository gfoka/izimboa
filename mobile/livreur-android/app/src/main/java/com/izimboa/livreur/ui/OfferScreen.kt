package com.izimboa.livreur.ui

import android.content.Context
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.izimboa.livreur.data.Offer
import com.izimboa.livreur.domain.distance
import com.izimboa.livreur.domain.fcfa
import kotlinx.coroutines.delay

/**
 * Course proposée, en plein écran : le gain en énorme, où ramasser, où livrer,
 * et deux gros boutons. Sonne et vibre jusqu'à la réponse ou la fin du compte à rebours.
 */
@Composable
fun OfferScreen(offer: Offer, receivedAt: Long, busy: Boolean, onAccept: () -> Unit, onDecline: () -> Unit, onExpired: () -> Unit) {
    var left by remember(offer.offerId) { mutableIntStateOf(remaining(offer.secondsLeft, receivedAt)) }
    LaunchedEffect(offer.offerId) {
        while (left > 0) {
            delay(1000)
            left = remaining(offer.secondsLeft, receivedAt)
        }
        onExpired()
    }
    Ring(offer.offerId)

    val d = offer.delivery
    OfferLayout(
        title = "Nouvelle course", badge = if (d.express) "Express" else null, left = left, total = offer.secondsLeft,
        earning = offer.courierEarning, vehicle = Icons.Rounded.TwoWheeler,
        toPickup = distance(offer.distanceToPickupMeters) to "jusqu'au colis", trip = distance(d.distanceMeters) to "de course",
        stops = listOf(
            RouteStop("Ramassage", d.pickupAddress, d.pickupLandmark, Brand.Sun),
            RouteStop("Livraison", d.dropoffAddress, d.dropoffLandmark, Color.White),
        ),
        cash = d.codAmount, busy = busy, onAccept = onAccept, onDecline = onDecline,
    )
}

/** Proposition d'un colis ou d'un passager : même écran, pour décider en deux secondes. */
@Composable
internal fun OfferLayout(
    title: String, badge: String?, left: Int, total: Int, earning: Long, vehicle: ImageVector,
    toPickup: Pair<String, String>, trip: Pair<String, String>, stops: List<RouteStop>, cash: Long,
    busy: Boolean, onAccept: () -> Unit, onDecline: () -> Unit,
) {
    SystemBars(darkTop = true)
    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Navy).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp)) {
    // Petit téléphone : tout est resserré pour que le gain et les deux adresses se lisent sans défiler.
    val small = maxHeight < 720.dp
    Column {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                if (badge != null) Pill(badge, Brand.Sun, Brand.Navy)
            }
            Countdown(left, total.coerceAtLeast(1))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (small) 8.dp else 12.dp)) {
            Column(Modifier.padding(horizontal = 4.dp).padding(top = if (small) 2.dp else 14.dp, bottom = if (small) 0.dp else 4.dp)) {
                Text("Vous gagnez", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f))
                // Le montant tient toujours sur une ligne, même à cinq chiffres sur un petit téléphone.
                BasicText(fcfa(earning), style = MaterialTheme.typography.displayLarge.copy(color = Brand.Sun), maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 34.sp, maxFontSize = if (small) 42.sp else 58.sp))
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(vehicle, toPickup.first, toPickup.second, small, Modifier.weight(1f))
                Metric(Icons.Rounded.Route, trip.first, trip.second, small, Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().background(Brand.Navy2, RoundedCornerShape(24.dp)).padding(if (small) 14.dp else 20.dp)) { RouteLine(stops, onDark = true) }
            if (cash > 0) CashCard("À encaisser à la livraison", cash)
        }
        Spacer(Modifier.height(if (small) 10.dp else 14.dp))
        val accept = @Composable { m: Modifier -> BigButton("Accepter", onAccept, m, color = Brand.GoOnDark, contentColor = Color.White, icon = Icons.Rounded.Check, loading = busy) }
        val decline = @Composable { m: Modifier -> SecondaryButton("Refuser", onDecline, m, color = Color.White, enabled = !busy) }
        if (small) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            decline(Modifier.weight(0.75f).height(72.dp))
            accept(Modifier.weight(1.25f))
        } else {
            accept(Modifier)
            Spacer(Modifier.height(10.dp))
            decline(Modifier)
        }
    }
    }
}

@Composable
private fun Metric(icon: ImageVector, value: String, label: String, small: Boolean, modifier: Modifier) {
    val box = modifier.fillMaxHeight().background(Brand.Navy2, RoundedCornerShape(if (small) 18.dp else 24.dp))
    if (small) Row(box.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Brand.Sun, modifier = Modifier.size(24.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        }
    } else Column(box.padding(horizontal = 18.dp, vertical = 16.dp)) {
        Icon(icon, contentDescription = null, tint = Brand.Sun, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

/** Argent liquide à prendre au client : toujours la même carte, pour la reconnaître d'un coup d'œil. */
@Composable
internal fun CashCard(label: String, amount: Long, detail: String? = null) {
    Row(
        Modifier.fillMaxWidth().background(Brand.SunSoft, RoundedCornerShape(24.dp)).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(Icons.Rounded.Payments, tint = Brand.Navy, background = Brand.Sun, size = 52.dp)
        Column(Modifier.padding(start = 16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.SunText)
            Text(fcfa(amount), style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
    }
}

internal fun remaining(secondsLeft: Int, receivedAt: Long): Int =
    (secondsLeft - ((System.currentTimeMillis() - receivedAt) / 1000).toInt()).coerceAtLeast(0)

@Composable
internal fun Countdown(left: Int, total: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
        CircularProgressIndicator(
            progress = { left / total.toFloat() },
            modifier = Modifier.size(76.dp), color = if (left <= 10) Brand.StopOnDark else Brand.Sun,
            trackColor = Brand.Navy2, strokeWidth = 7.dp,
        )
        Text("$left", style = MaterialTheme.typography.headlineMedium, color = Color.White)
    }
}

/** Sonnerie + vibration en boucle tant que l'écran de proposition est affiché. */
@Composable
internal fun Ring(key: String) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    DisposableEffect(key) {
        val ringtone = runCatching {
            RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                ?.apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true; play() }
        }.getOrNull()
        val vibrator = vibrator(context)
        runCatching { vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0)) }
        onDispose {
            runCatching { ringtone?.stop() }
            runCatching { vibrator.cancel() }
        }
    }
}

@Suppress("DEPRECATION")
private fun vibrator(context: Context): Vibrator =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getSystemService(VibratorManager::class.java).defaultVibrator
    else context.getSystemService(Vibrator::class.java)
