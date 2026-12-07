package com.izimboa.app.ui

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.LatLng
import com.izimboa.app.data.Place
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Lieu choisi : coordonnées et libellé lisible (« Carrefour Kotto, Douala »). */
data class Picked(val at: LatLng, val label: String)

/**
 * Choix d'un lieu : recherche d'un quartier ou d'un repère (décision 77), « Ma position », localisation collée
 * depuis WhatsApp, puis ajustement en déplaçant la carte sous l'épingle.
 */
@Composable
fun PlacePicker(api: Api, title: String, initial: Picked?, pinColor: Color, onDone: (Picked) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var center by remember { mutableStateOf(initial?.at ?: DOUALA) }
    var zoom by remember { mutableStateOf(if (initial != null) 17.0 else 13.0) }
    var current by remember { mutableStateOf(center) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun goTo(at: LatLng, name: String) {
        center = at; current = at; zoom = 17.0; label = name; results = emptyList(); query = name
    }

    // Suggestions pendant la saisie (index local des quartiers et repères), la dernière frappe l'emporte.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2 || q == label) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        results = runCatching { api.places(q, current, quick = true) }.getOrDefault(emptyList())
    }

    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) scope.launch {
            busy = true
            val at = currentLocation(context)
            busy = false
            if (at != null) goTo(at, "Ma position") else message = "Position introuvable. Activez la localisation, ou cherchez le lieu."
        } else message = "Sans accès à la position, cherchez le lieu ou déplacez la carte."
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(title, onBack)
        Column(Modifier.background(Color.White).padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; message = null },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Brand.Slate) },
                placeholder = { Text("Quartier, carrefour, commerce… ex. Carrefour Kotto") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Navy, unfocusedBorderColor = Brand.Line),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                    scope.launch {
                        busy = true
                        results = try { api.places(query.trim(), current, quick = false) } catch (e: ApiException) { message = e.message; emptyList() }
                        if (results.isEmpty() && message == null) message = "Aucun lieu trouvé. Essayez un autre nom, ou déplacez la carte."
                        busy = false
                    }
                }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { locationPermission.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)) },
                    label = { Text("Ma position") },
                    leadingIcon = { Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = Brand.Navy, leadingIconContentColor = Brand.Navy),
                )
                AssistChip(
                    onClick = {
                        val text = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                        if (text.isNullOrBlank()) {
                            message = "Copiez d'abord la localisation envoyée sur WhatsApp (lien Google Maps), puis touchez « Coller »."
                        } else scope.launch {
                            busy = true
                            try { goTo(api.resolveLocation(text), "Localisation partagée") } catch (e: ApiException) { message = e.message }
                            busy = false
                        }
                    },
                    label = { Text("Coller une localisation") },
                    leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = Brand.Navy, leadingIconContentColor = Brand.Navy),
                )
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Stop, modifier = Modifier.padding(top = 6.dp)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PickerMap(center, zoom, onMove = { current = it }, modifier = Modifier.fillMaxSize())
            // Épingle fixe au centre : on déplace la carte dessous.
            Icon(Icons.Filled.Place, contentDescription = null, tint = pinColor,
                modifier = Modifier.align(Alignment.Center).offset(y = (-22).dp).size(48.dp))
            if (results.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(16.dp), shadowElevation = 6.dp, modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                    LazyColumn(Modifier.padding(vertical = 4.dp)) {
                        items(results) { p ->
                            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { goTo(LatLng(p.lat, p.lng), placeLabel(p)) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (p.detail.isNotBlank()) Text(p.detail, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.background(Color.White).navigationBarsPadding().padding(16.dp)) {
            Text(
                if (label.isBlank()) "Cherchez le lieu ou déplacez la carte pour placer l'épingle." else "$label · glissez la carte pour ajuster",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Slate, maxLines = 2,
            )
            Gap(10)
            BigButton("Valider ce lieu", onClick = { onDone(Picked(current, label.ifBlank { "Point sur la carte" })) }, loading = busy)
        }
    }
}

/** « Carrefour Kotto, Douala » à partir d'un résultat de recherche. */
fun placeLabel(p: Place): String {
    val city = p.detail.split(",").map { it.trim() }.lastOrNull { it.isNotBlank() }
    return if (city != null && city != p.name) "${p.name}, $city" else p.name
}

/** Position actuelle précise, ou dernière connue ; null si la localisation est coupée. */
@SuppressLint("MissingPermission")
private suspend fun currentLocation(context: Context): LatLng? {
    val client = LocationServices.getFusedLocationProviderClient(context)
    return suspendCancellableCoroutine { cont ->
        val cancel = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancel.token)
            .addOnSuccessListener { loc -> cont.resume(loc?.let { LatLng(it.latitude, it.longitude) }) }
            .addOnFailureListener { cont.resume(null) }
        cont.invokeOnCancellation { cancel.cancel() }
    }
}
