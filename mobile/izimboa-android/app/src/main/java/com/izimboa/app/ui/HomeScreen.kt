package com.izimboa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.data.FoodConfig
import com.izimboa.app.data.FoodOrder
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
    food: FoodConfig? = null,
    activeOrder: FoodOrder? = null,
    onOpenOrder: (String) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud).verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp)) {
        Gap(20)
        Text(if (name.isNullOrBlank()) "Bonjour" else "Bonjour $name", style = MaterialTheme.typography.headlineLarge, color = Brand.Navy)
        Text("Que voulez-vous faire aujourd'hui ?", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        Gap(20)
        if (activeRide != null) ActiveCard(vehicleIcon(activeRide.category), Services.Ride, activeRide.label, "Vers ${activeRide.dropoff.address}") { onOpenRide(activeRide.id) }
        if (activeOrder != null) ActiveCard(Icons.Rounded.Restaurant, Services.Eat, activeOrder.label, activeOrder.restaurant.name) { onOpenOrder(activeOrder.id) }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ServiceCard("Colis", "Livré en ville dès 1\u00A0000\u00A0F", Icons.Rounded.Inventory2, Services.Parcel, Color(0xFFFFE8D6), onParcel, Modifier.weight(1f))
            // Un service fermé par l'administration n'apparaît pas.
            if (course?.open == true) {
                val rideSub = when { !course.ridesOpen -> "Location de voiture"; course.rentalsOpen -> "Moto, voiture et location"; else -> "Moto et voiture" }
                ServiceCard("Course", rideSub, Icons.Rounded.DirectionsCar, Services.Ride, Color(0xFFDFE9FF), onRide, Modifier.weight(1f))
            }
        }
        if (food?.open == true || course?.eat == "SOON") {
            Gap(12)
            Card(onClick = onEat) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Restaurant, Services.Eat, Color(0xFFFDE7EB))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("Manger", style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                        Text(if (food?.open == true) "Commandez, le restaurant vous répond en direct" else "Les restaurants de votre quartier", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    }
                    if (food?.open == true) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
                    else Pill("Bientôt", Brand.Cloud, Brand.Slate)
                }
            }
        }
        Gap(28)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Mes derniers envois", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
            if (!recent.isNullOrEmpty()) TextButton(onClick = onAllDeliveries) { Text("Tout voir", style = MaterialTheme.typography.titleSmall, color = Brand.SunText) }
        }
        if (recent.isNullOrEmpty()) Card(color = Brand.Navy, spacing = 14.dp) {
            Text(if (recent == null) "Envoyez un colis dans votre ville" else "Aucun envoi pour l'instant", style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text("Douala et Yaoundé. Le prix s'affiche avant de commander, et votre destinataire suit le livreur en direct.",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            BigButton("Envoyer un colis", onParcel)
        } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { recent.take(3).forEach { DeliveryRow(it) { onOpenDelivery(it.id) } } }
        Gap(24)
    }
}

/** Trajet ou commande en cours, à retrouver d'un appui. */
@Composable
private fun ActiveCard(icon: ImageVector, color: Color, title: String, text: String, onClick: () -> Unit) {
    Card(color = color, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, Color.White, Color.White.copy(alpha = 0.2f))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
        }
    }
    Gap(12)
}

@Composable
private fun ServiceCard(title: String, sub: String, icon: ImageVector, color: Color, background: Color, onClick: () -> Unit, modifier: Modifier) {
    Card(modifier.fillMaxHeight(), color = background, onClick = onClick, spacing = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, Color.White, color, 56.dp)
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Brand.Navy)
        }
        Gap(28)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Brand.Navy)
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
    }
}

/** Une ligne de la liste des envois. */
@Composable
fun DeliveryRow(d: DeliverySummary, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Inventory2, Services.Parcel, Brand.SunSoft, 46.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.recipientName?.let { "Pour $it" } ?: d.reference, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    StatusPill(d.status)
                }
                Gap(2)
                d.dropoffAddress?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                formatDateTime(d.createdAt).ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Slate) }
            }
        }
    }
}
