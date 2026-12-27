package com.izimboa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.data.Ride
import com.izimboa.app.data.RideConfig

object Services {
    val Ride = Color(0xFF2F6FED)
    val Parcel = Color(0xFFE0640E)
    val Eat = Color(0xFFD9344E)
}

/** Accueil : les services d'Izimboa et les derniers envois. */
@Composable
fun HomeScreen(
    name: String?,
    recent: List<DeliverySummary>?,
    course: RideConfig?,
    activeRide: Ride?,
    onParcel: () -> Unit,
    onRide: () -> Unit,
    onEat: () -> Unit,
    onOpenRide: (String) -> Unit,
    onOpenDelivery: (String) -> Unit,
    onAllDeliveries: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp)) {
        Gap(16)
        Text(if (name.isNullOrBlank()) "Bonjour" else "Bonjour $name", style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
        Text("Que voulez-vous faire aujourd'hui ?", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        Gap(20)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ServiceCard("Colis", "Dès 1 000 F", Icons.Filled.Inventory2, Services.Parcel, true, onParcel, Modifier.weight(1f))
            val rideSub = when { course?.ridesOpen == true -> "Trajet, location"; course?.rentalsOpen == true -> "Location"; else -> "Bientôt" }
            ServiceCard("Course", rideSub, Icons.Filled.DirectionsCar, Services.Ride, course?.open == true, onRide, Modifier.weight(1f))
            ServiceCard("Manger", "Bientôt", Icons.Filled.Restaurant, Services.Eat, false, onEat, Modifier.weight(1f))
        }
        if (activeRide != null) {
            Gap(16)
            Surface(shape = RoundedCornerShape(20.dp), color = Services.Ride, modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenRide(activeRide.id) }) {
                Column(Modifier.padding(18.dp)) {
                    Text(activeRide.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text("Vers ${activeRide.dropoff.address}. Toucher pour suivre.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
                }
            }
        }
        Gap(20)
        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Navy, modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onParcel)) {
            Column(Modifier.padding(18.dp)) {
                Text("Envoyez un colis dans votre ville", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Douala et Yaoundé. Le prix s'affiche avant de commander, et votre destinataire suit le livreur en direct.",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
        Gap(24)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Mes derniers envois")
            if (!recent.isNullOrEmpty()) {
                Text("Tout voir", style = MaterialTheme.typography.bodyMedium, color = Services.Parcel,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onAllDeliveries).padding(8.dp))
            }
        }
        when {
            recent == null -> Text("Connectez-vous pour retrouver vos envois.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, modifier = Modifier.padding(vertical = 8.dp))
            recent.isEmpty() -> Text("Aucun envoi pour l'instant. Touchez « Colis » pour commencer.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, modifier = Modifier.padding(vertical = 8.dp))
            else -> recent.take(3).forEach { DeliveryRow(it) { onOpenDelivery(it.id) } }
        }
        Gap(24)
    }
}

@Composable
private fun ServiceCard(title: String, sub: String, icon: ImageVector, color: Color, open: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (open) color else color.copy(alpha = 0.55f),
        modifier = modifier.heightIn(min = 128.dp).clickable(enabled = true, role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(sub, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = Color.White.copy(alpha = 0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Une ligne de la liste des envois. */
@Composable
fun DeliveryRow(d: DeliverySummary, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(Brand.SunSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Services.Parcel, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(d.recipientName?.let { "Pour $it" } ?: d.reference, style = MaterialTheme.typography.titleMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(d.dropoffAddress, formatDateTime(d.createdAt).ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        StatusPill(d.status)
    }
}
