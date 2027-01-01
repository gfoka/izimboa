package com.izimboa.livreur.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.izimboa.livreur.R

@Composable
fun LoginScreen(onLogin: () -> Unit, message: String?) {
    SystemBars(darkTop = true)
    Column(
        Modifier.fillMaxSize().background(Brand.Navy).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(136.dp).background(Brand.Navy2, RoundedCornerShape(40.dp)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_symbol), contentDescription = null, modifier = Modifier.size(100.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("Izimboa Pro", style = MaterialTheme.typography.displayMedium, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Recevez des courses près de vous.", style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Promise(Icons.Rounded.Payments, "Votre gain est affiché avant d'accepter")
                Promise(Icons.Rounded.NotificationsActive, "Une course sonne comme un appel")
                Promise(Icons.Rounded.PowerSettingsNew, "Vous travaillez quand vous voulez")
            }
        }
        Spacer(Modifier.height(16.dp))
        if (message != null) {
            Banner(message)
            Spacer(Modifier.height(16.dp))
        }
        BigButton("Se connecter", onLogin)
        Spacer(Modifier.height(14.dp))
        Text(
            "Avec votre compte Izimboa : WhatsApp, Google ou e-mail.",
            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Promise(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint = Brand.Sun, background = Brand.Navy2, size = 44.dp)
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White, modifier = Modifier.weight(1f))
    }
}

/** Avant le dossier : chargement, ou réseau absent (le dossier se charge depuis le serveur). */
@Composable
fun NotCourierScreen(name: String?, onLogout: () -> Unit, onRetry: () -> Unit, phone: String? = null, message: String? = null) {
    SystemBars(darkTop = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Bonjour${name?.let { " $it" } ?: ""}", style = MaterialTheme.typography.displaySmall, color = Brand.Navy)
            Text("Trois étapes pour devenir livreur Izimboa.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
            Card(spacing = 18.dp) {
                Step(Icons.Rounded.Person, "Votre nom", "Comme sur votre carte d'identité.")
                Step(Icons.Rounded.PhotoCamera, "Votre carte d'identité", "Vous la photographiez avec ce téléphone.")
                Step(Icons.Rounded.VerifiedUser, "La vérification", "Izimboa contrôle, puis active votre compte.")
            }
            if (phone != null) Card(spacing = 2.dp) {
                Text("Numéro du compte", style = MaterialTheme.typography.labelMedium, color = Brand.Slate)
                Text(formatPhone(phone), style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
            }
            if (message != null) Banner(message)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Brand.Sun, strokeWidth = 3.dp)
                Spacer(Modifier.width(12.dp))
                Text("Chargement de votre dossier…", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
        }
        BottomBar {
            BigButton("Réessayer", onRetry)
            SecondaryButton("Se déconnecter", onLogout)
        }
    }
}

@Composable
private fun Step(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint = Brand.SunText, background = Brand.SunSoft)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
    }
}

/** Accueil : un énorme bouton rond pour passer en ligne. Orange quand il attend un appui, vert quand il est actif. */
@Composable
fun HomeScreen(name: String?, online: Boolean, busy: Boolean, message: String?, onToggle: () -> Unit, onLogout: () -> Unit, onDismiss: () -> Unit, info: String? = null, gps: GpsStatus? = null, reminder: (@Composable () -> Unit)? = null) {
    SystemBars(darkTop = online)
    val strong = if (online) Color.White else Brand.Navy
    Column(Modifier.fillMaxSize().background(if (online) Brand.Navy else Brand.Cloud).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(if (online) Brand.Navy2 else Brand.Navy, CircleShape), contentAlignment = Alignment.Center) {
                val initial = name?.trim()?.firstOrNull()?.uppercase()
                if (initial != null) Text(initial, style = MaterialTheme.typography.titleLarge, color = Color.White)
                else Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Bonjour${name?.let { " $it" } ?: ""}", style = MaterialTheme.typography.titleLarge, color = strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (online) Pill("En ligne", Color(0xFF1B5A50), Color(0xFF9BF0BF), dot = true) else Pill("Hors ligne", Brand.Line, Brand.Slate, dot = true)
            }
            if (!online) IconButton(onClick = onLogout, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Se déconnecter", tint = Brand.Slate)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            PowerButton(online, busy, minOf(224.dp, maxHeight * 0.78f, maxWidth * 0.6f), onToggle)
        }

        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!online) reminder?.invoke()
            if (message != null) Banner(message, onClose = onDismiss)
            else if (info != null) Banner(info, error = false, onClose = onDismiss)
            if (online) Column(
                Modifier.fillMaxWidth().background(Brand.Navy2, RoundedCornerShape(24.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (gps != null) GpsLine(gps)
                Note(Icons.Rounded.NotificationsActive, "Une course qui arrive sonne comme un appel. Laissez l'application ouverte ou en arrière-plan.", Color.White, Brand.Sun)
            } else Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                Note(Icons.Rounded.MyLocation, "Votre position est partagée seulement quand vous êtes en ligne.", Brand.Slate, Brand.Slate)
            }
        }
    }
}

@Composable
private fun Note(icon: ImageVector, text: String, color: Color, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f).padding(start = 12.dp))
    }
}

@Composable
private fun PowerButton(online: Boolean, busy: Boolean, size: Dp, onToggle: () -> Unit) {
    val color = if (online) Brand.GoOnDark else Brand.Sun
    val content = if (online) Color.White else Brand.Navy
    Box(contentAlignment = Alignment.Center) {
        // En ligne : deux ondes partent du bouton, comme un radar qui cherche une course.
        if (online) {
            val t by rememberInfiniteTransition(label = "ondes").animateFloat(
                initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "onde",
            )
            Canvas(Modifier.size(size * 1.5f)) {
                listOf(t, (t + 0.5f) % 1f).forEach { p ->
                    drawCircle(Color(0xFF4BD98A).copy(alpha = 0.30f * (1f - p)), radius = this.size.minDimension / 3f * (1f + p * 0.5f))
                }
            }
        } else Box(Modifier.size(size * 1.18f).background(Brand.Sun.copy(alpha = 0.16f), CircleShape))
        Column(
            Modifier.size(size).shadow(if (online) 0.dp else 10.dp, CircleShape, ambientColor = Brand.Sun, spotColor = Brand.Sun)
                .clip(CircleShape).background(color)
                .clickable(enabled = !busy, role = Role.Switch, onClick = onToggle)
                .semantics { toggleableState = if (online) ToggleableState.On else ToggleableState.Off },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(56.dp), color = content, strokeWidth = 5.dp)
            } else {
                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.3f))
                Spacer(Modifier.height(6.dp))
                Text(if (online) "En ligne" else "Passer\nen ligne", style = MaterialTheme.typography.headlineMedium,
                    color = content, textAlign = TextAlign.Center)
                if (online) Text("Toucher pour arrêter", style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

/** État de la position, visible par le livreur quand il est en ligne : il sait tout de suite si quelque chose cloche. */
data class GpsStatus(val locationEnabled: Boolean, val gpsAt: Long?, val sentAt: Long?, val error: String?)

@Composable
private fun GpsLine(s: GpsStatus) {
    val now = System.currentTimeMillis()
    fun ago(t: Long) = ((now - t) / 1000).let { if (it < 60) "il y a $it s" else "il y a ${it / 60} min" }
    val problem = when {
        !s.locationEnabled -> "Localisation coupée : activez-la dans le menu rapide du téléphone."
        s.error != null -> s.error
        else -> null
    }
    if (problem != null) { Banner(problem); return }
    val text = when {
        s.gpsAt == null -> "Recherche de votre position…"
        s.sentAt == null -> "Position trouvée ${ago(s.gpsAt)}, envoi en cours…"
        else -> "Position envoyée ${ago(s.sentAt)}"
    }
    Note(if (s.sentAt != null) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed, text, Color.White, if (s.sentAt != null) Color(0xFF6BE3A0) else Brand.Sun)
}

/** « +237699123456 » → « +237 6 99 12 34 56 » ; autres pays : inchangé. */
fun formatPhone(e164: String): String =
    if (e164.startsWith("+237") && e164.length == 13) {
        val d = e164.substring(4)
        "+237 ${d[0]} ${d.substring(1, 3)} ${d.substring(3, 5)} ${d.substring(5, 7)} ${d.substring(7, 9)}"
    } else e164
