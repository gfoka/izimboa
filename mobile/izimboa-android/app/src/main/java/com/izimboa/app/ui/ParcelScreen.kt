package com.izimboa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.Delivery
import com.izimboa.app.data.NewDelivery
import com.izimboa.app.data.Quote
import com.izimboa.app.data.QuoteBody
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Picking { NONE, PICKUP, DROPOFF }

/**
 * Envoyer un colis dans sa ville, comme sur l'espace vendeur web : ramassage, livraison, destinataire,
 * montant éventuel à encaisser, prix affiché avant de commander.
 */
@Composable
fun ParcelScreen(api: Api, myPhone: String?, onBack: () -> Unit, onCreated: (Delivery) -> Unit) {
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(Picking.NONE) }
    var pickup by remember { mutableStateOf<Picked?>(null) }
    var dropoff by remember { mutableStateOf<Picked?>(null) }
    var pickupDetails by rememberSaveable { mutableStateOf("") }
    var pickupPhone by rememberSaveable { mutableStateOf(formatPhone(myPhone)) }
    var dropoffDetails by rememberSaveable { mutableStateOf("") }
    var recipientName by rememberSaveable { mutableStateOf("") }
    var recipientPhone by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var express by rememberSaveable { mutableStateOf(false) }
    var collect by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var quote by remember { mutableStateOf<Quote?>(null) }
    var quoteError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }
    // Une seule livraison même si l'on appuie deux fois ou si le réseau coupe pendant l'envoi.
    val idempotencyKey = rememberSaveable { UUID.randomUUID().toString() }

    val cod = if (collect) amount.filter { it.isDigit() }.toLongOrNull() ?: 0 else 0

    LaunchedEffect(pickup, dropoff, express, cod) {
        val from = pickup ?: return@LaunchedEffect
        val to = dropoff ?: return@LaunchedEffect
        delay(300)
        quoteError = null
        quote = try { api.quote(QuoteBody(from.at, to.at, express, cod)) } catch (e: ApiException) { quoteError = e.message; null }
    }

    when (picking) {
        Picking.PICKUP -> return PlacePicker(api, "Lieu de ramassage", pickup, Brand.Navy, onDone = { pickup = it; picking = Picking.NONE }, onBack = { picking = Picking.NONE })
        Picking.DROPOFF -> return PlacePicker(api, "Lieu de livraison", dropoff ?: pickup?.let { Picked(it.at, "") }, Services.Parcel,
            onDone = { dropoff = it; picking = Picking.NONE }, onBack = { picking = Picking.NONE })
        Picking.NONE -> Unit
    }

    val problems = buildMap {
        if (pickup == null) put("pickup", "Choisissez le lieu de ramassage.")
        if (!isCameroonPhone(pickupPhone)) put("pickupPhone", "Numéro camerounais à 9 chiffres (ex. 6 99 12 34 56).")
        if (dropoff == null) put("dropoff", "Choisissez le lieu de livraison.")
        if (recipientName.isBlank()) put("recipientName", "Indiquez le nom du destinataire.")
        if (!isCameroonPhone(recipientPhone)) put("recipientPhone", "Numéro camerounais à 9 chiffres : le destinataire reçoit le suivi sur WhatsApp.")
        if (collect && cod <= 0) put("amount", "Indiquez le montant à encaisser, ou désactivez l'encaissement.")
    }
    fun err(key: String) = if (showErrors) problems[key] else null

    Column(Modifier.fillMaxSize().background(Brand.Cloud).imePadding()) {
        ScreenHeader("Envoyer un colis", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                SectionTitle("Ramassage", icon = Icons.Rounded.Storefront)
                PlaceButton(pickup, "Où le livreur récupère-t-il le colis ?", Brand.Navy, err("pickup")) { picking = Picking.PICKUP }
                Field(pickupDetails, { pickupDetails = it }, "Précisions (facultatif)", placeholder = "Immeuble, étage, repère…")
                Field(pickupPhone, { pickupPhone = it }, "Téléphone au ramassage", keyboard = KeyboardType.Phone, error = err("pickupPhone"),
                    hint = "Le livreur appelle ce numéro en arrivant.")
            }
            Card {
                SectionTitle("Livraison", icon = Icons.Rounded.Home, tint = Services.Parcel)
                PlaceButton(dropoff, "Où faut-il livrer ?", Services.Parcel, err("dropoff")) { picking = Picking.DROPOFF }
                Field(dropoffDetails, { dropoffDetails = it }, "Repère (facultatif)", placeholder = "Face à la pharmacie, portail bleu…")
                Field(recipientName, { recipientName = it }, "Nom du destinataire", error = err("recipientName"))
                Field(recipientPhone, { recipientPhone = it }, "Téléphone du destinataire", keyboard = KeyboardType.Phone, error = err("recipientPhone"),
                    hint = "Il reçoit le lien de suivi et son code de remise sur WhatsApp.")
                Field(description, { description = it }, "Contenu du colis (facultatif)", placeholder = "Ex. chaussures, documents")
            }
            Card {
                ToggleRow("Course express", "+ 500 FCFA", express) { express = it }
                ToggleRow("Encaisser à la livraison", "Le livreur récupère l'argent auprès du destinataire", collect) { collect = it }
                if (collect) Field(amount, { amount = it.filter { c -> c.isDigit() }.take(9) }, "Montant à encaisser (FCFA)", keyboard = KeyboardType.Number, error = err("amount"))
            }
            Card {
                SectionTitle("Prix", icon = Icons.Rounded.Payments)
                val q = quote
                when {
                    pickup == null || dropoff == null -> Text("Le prix s'affiche dès que les deux lieux sont choisis.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    quoteError != null -> Text(quoteError!!, style = MaterialTheme.typography.bodyMedium, color = Brand.Stop)
                    q == null -> Loading("Calcul du prix…")
                    q.onRequest -> Text("Trajet de ${"%.1f".format(q.distanceKm)} km : au-delà de notre zone de prix fixes. Écrivez-nous à contact@izimboa.com.",
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Stop)
                    else -> {
                        PriceLine("Course (${"%.1f".format(q.distanceKm).replace('.', ',')} km)", fcfa(q.basePrice))
                        if (q.expressSurcharge > 0) PriceLine("Express", fcfa(q.expressSurcharge))
                        if (q.codCommission > 0) PriceLine("Commission sur l'encaissement (1,5 %)", fcfa(q.codCommission))
                        PriceLine("Total", fcfa(q.total), strong = true)
                        Text(
                            if (cod >= q.total) "Rien à avancer : les frais sont retenus sur l'argent encaissé."
                            else "Frais à régler à Izimboa. Paiement Mobile Money bientôt dans l'application.",
                            style = MaterialTheme.typography.bodyMedium, color = Brand.Slate,
                        )
                    }
                }
            }
            error?.let { Banner(it) { error = null } }
        }
        BottomBar {
            BigButton(
                text = quote?.takeIf { !it.onRequest }?.let { "Commander · ${fcfa(it.total)}" } ?: "Commander la livraison",
                loading = busy,
                enabled = quote?.onRequest != true,
                onClick = {
                    showErrors = true
                    if (problems.isNotEmpty()) { error = problems.values.first(); return@BigButton }
                    val from = pickup!!; val to = dropoff!!
                    scope.launch {
                        busy = true; error = null
                        try {
                            val created = api.create(NewDelivery(
                                pickup = from.at, pickupAddress = from.label, pickupLandmark = pickupDetails.trim().ifBlank { null },
                                pickupPhone = pickupPhone.trim(),
                                dropoff = to.at, dropoffAddress = to.label, dropoffLandmark = dropoffDetails.trim().ifBlank { null },
                                recipientName = recipientName.trim(), recipientPhone = recipientPhone.trim(),
                                packageDescription = description.trim().ifBlank { null }, express = express, codAmount = cod,
                            ), idempotencyKey)
                            onCreated(created)
                        } catch (e: ApiException) {
                            error = e.message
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
internal fun PlaceButton(value: Picked?, empty: String, color: Color, error: String?, onClick: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)).background(if (value == null) Brand.Cloud else Color.White)
                .border(1.dp, if (error != null) Brand.Stop else Brand.Line, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(Icons.Rounded.Place, color, color.copy(alpha = 0.12f), 40.dp)
            Text(value?.label ?: empty, style = MaterialTheme.typography.bodyLarge, color = if (value == null) Brand.Slate else Brand.Ink, fontWeight = if (value == null) null else FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodyMedium, color = Brand.Stop, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
    }
}

@Composable
internal fun ToggleRow(title: String, sub: String, checked: Boolean, color: Color = Services.Parcel, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = color, uncheckedTrackColor = Brand.Cloud, uncheckedThumbColor = Brand.Slate, uncheckedBorderColor = Brand.Slate))
    }
}
