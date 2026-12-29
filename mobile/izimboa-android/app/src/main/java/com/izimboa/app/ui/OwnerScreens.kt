package com.izimboa.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.CarBody
import com.izimboa.app.data.CarTypes
import com.izimboa.app.data.OwnedCar
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Mes voitures proposées à la location : la liste, la fiche, les photos et l'envoi pour vérification. */
@Composable
fun MyCarsScreen(api: Api, name: String?, myPhone: String?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var cars by remember { mutableStateOf<List<OwnedCar>?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun replace(car: OwnedCar) { cars = listOf(car) + (cars ?: emptyList()).filter { it.id != car.id } }
    fun act(then: () -> Unit = {}, action: suspend () -> OwnedCar) = scope.launch {
        busy = true; error = null
        try { val car = action(); replace(car); openId = car.id; then() } catch (e: ApiException) { error = e.message }
        busy = false
    }
    LaunchedEffect(Unit) { try { cars = api.myCars() } catch (e: ApiException) { error = e.message } }

    val car = cars?.firstOrNull { it.id == openId }
    androidx.activity.compose.BackHandler(enabled = editing || openId != null) { error = null; if (editing) editing = false else openId = null }
    when {
        editing -> CarForm(car, name, myPhone, busy, error, onBack = { editing = false; error = null }) { body -> act({ editing = false }) { api.saveCar(car?.id, body) } }
        car != null -> OwnedCarScreen(car, busy, error, onBack = { openId = null; error = null }, onEdit = { editing = true },
            onPhoto = { kind, jpeg -> act { api.uploadCarPhoto(car.id, kind, jpeg) } }, onBadPhoto = { error = "Photo illisible : reprenez-la." },
            onSubmit = { act { api.submitCar(car.id) } })
        else -> CarList(cars, error, onOpen = { openId = it }, onNew = { openId = null; editing = true }, onBack = onBack)
    }
}

@Composable
private fun CarList(cars: List<OwnedCar>?, error: String?, onOpen: (String) -> Unit, onNew: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Proposer ma voiture", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(color = Brand.Navy) {
                Text("Votre voiture travaille pour vous", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Dites du quand au quand vous la prêtez et à quel prix. Izimboa vérifie les papiers, puis elle apparaît dans le catalogue.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
            error?.let { Banner(it) }
            if (cars == null && error == null) Loading()
            cars?.forEach { c ->
                Card(onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.DirectionsCar, Services.Ride, Color(0xFFDFE9FF), 46.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                            Text(listOfNotNull(c.plate, c.city).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                        }
                        OwnedPill(c)
                    }
                }
            }
        }
        BottomBar { BigButton("Ajouter une voiture", onNew) }
    }
}

@Composable
private fun OwnedPill(c: OwnedCar) = when (c.label) {
    "En ligne" -> Pill(c.label, Brand.GoSoft, Brand.Go)
    "À corriger" -> Pill(c.label, Brand.StopSoft, Brand.Stop)
    else -> Pill(c.label, Brand.SunSoft, Brand.SunText)
}

/** Une voiture proposée : son état, ses trois photos, l'envoi. */
@Composable
fun OwnedCarScreen(
    c: OwnedCar, busy: Boolean, error: String?, onBack: () -> Unit, onEdit: () -> Unit, onPhoto: (String, ByteArray) -> Unit,
    onBadPhoto: () -> Unit, onSubmit: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(c.name, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                OwnedPill(c)
                Text(when (c.label) {
                    "À compléter" -> "Ajoutez les trois photos, puis envoyez la voiture pour vérification."
                    "En vérification" -> "Izimboa vérifie les papiers et la voiture avant de la mettre dans le catalogue."
                    "À corriger" -> c.reason ?: "Corrigez la fiche ou les photos, puis renvoyez."
                    "En pause" -> "Elle n'apparaît plus dans le catalogue. Modifiez la fiche pour la remettre."
                    else -> "Elle est visible dans le catalogue. Izimboa vous contacte dès qu'un client la demande."
                }, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                Text("Prêtée du ${formatDay(c.availableFrom)} au ${formatDay(c.availableTo)}", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
                SecondaryButton("Modifier la fiche", onEdit)
            }
            error?.let { Banner(it) }
            PhotoCard("Photo de la voiture", "De l'extérieur, en entier. C'est celle que voient les clients.", "VEHICLE" in c.photos, busy, onBadPhoto) { onPhoto("VEHICLE", it) }
            PhotoCard("Carte grise", "Vue seulement par l'équipe Izimboa.", "REGISTRATION" in c.photos, busy, onBadPhoto) { onPhoto("REGISTRATION", it) }
            PhotoCard("Votre carte d'identité", "Vue seulement par l'équipe Izimboa.", "OWNER_ID" in c.photos, busy, onBadPhoto) { onPhoto("OWNER_ID", it) }
        }
        if (c.status == "DRAFT" || c.status == "REFUSED") BottomBar {
            BigButton("Envoyer pour vérification", onSubmit, enabled = c.missingPhotos.isEmpty(), loading = busy)
        }
    }
}

@Composable
private fun PhotoCard(title: String, text: String, done: Boolean, busy: Boolean, onBad: () -> Unit, onPhoto: (ByteArray) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Le chemin survit si Android ferme l'application pendant la prise de vue.
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    fun deliver(read: suspend () -> ByteArray?) { scope.launch { read()?.let(onPhoto) ?: onBad() } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = capture
        if (ok && path != null) deliver { Photos.shrink(File(path)) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) deliver { Photos.fromGallery(context, uri) }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.PhotoCamera, if (done) Brand.Go else Brand.SunText, if (done) Brand.GoSoft else Brand.SunSoft, 46.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(if (done) "Reprendre" else "Photo", {
                val (file, uri) = Photos.newCapture(context)
                capture = file.path
                runCatching { camera.launch(uri) }.onFailure { onBad() }
            }, Modifier.weight(1f), enabled = !busy)
            SecondaryButton("Galerie", { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), enabled = !busy)
        }
    }
}

/** Fiche de la voiture : ce qu'elle est, qui conduit, la période, les prix. */
@Composable
fun CarForm(c: OwnedCar?, ownerName: String?, myPhone: String?, busy: Boolean, error: String?, onBack: () -> Unit, onSave: (CarBody) -> Unit) {
    var name by rememberSaveable { mutableStateOf(c?.name ?: "") }
    var city by rememberSaveable { mutableStateOf(c?.city ?: "Douala") }
    var plate by rememberSaveable { mutableStateOf(c?.plate ?: "") }
    var category by rememberSaveable { mutableStateOf(c?.category) }
    var transmission by rememberSaveable { mutableStateOf(c?.transmission) }
    var seats by rememberSaveable { mutableStateOf(c?.seats?.toString() ?: "") }
    var year by rememberSaveable { mutableStateOf(c?.year?.toString() ?: "") }
    var air by rememberSaveable { mutableStateOf(c?.airConditioning ?: false) }
    var description by rememberSaveable { mutableStateOf(c?.description ?: "") }
    var driver by rememberSaveable { mutableStateOf(c?.driverOption ?: "OPTIONAL") }
    var hour by rememberSaveable { mutableStateOf(c?.hourPriceXaf?.toString() ?: "") }
    var day by rememberSaveable { mutableStateOf(c?.dayPriceXaf?.toString() ?: "") }
    var month by rememberSaveable { mutableStateOf(c?.monthPriceXaf?.toString() ?: "") }
    var dHour by rememberSaveable { mutableStateOf(c?.driverHourXaf?.toString() ?: "") }
    var dDay by rememberSaveable { mutableStateOf(c?.driverDayXaf?.toString() ?: "") }
    var dMonth by rememberSaveable { mutableStateOf(c?.driverMonthXaf?.toString() ?: "") }
    var from by rememberSaveable { mutableStateOf(c?.availableFrom ?: LocalDate.now().toString()) }
    var to by rememberSaveable { mutableStateOf(c?.availableTo) }
    var active by rememberSaveable { mutableStateOf(c?.active ?: true) }
    var owner by rememberSaveable { mutableStateOf(c?.ownerName ?: ownerName ?: "") }
    var phone by rememberSaveable { mutableStateOf(formatPhone(c?.ownerPhone ?: myPhone)) }
    var local by remember { mutableStateOf<String?>(null) }

    fun problem(): String? = when {
        name.isBlank() -> "Indiquez la marque et le modèle."
        plate.isBlank() -> "Indiquez la plaque d'immatriculation."
        to == null -> "Indiquez jusqu'à quand vous prêtez votre voiture."
        LocalDate.parse(to).isBefore(LocalDate.parse(from)) -> "La fin de la période est avant le début."
        listOf(hour, day, month).all { (it.toLongOrNull() ?: 0) <= 0 } -> "Indiquez au moins un prix : à l'heure, au jour ou au mois."
        owner.isBlank() -> "Indiquez votre nom."
        !isCameroonPhone(phone) -> "Indiquez un numéro camerounais à 9 chiffres."
        else -> null
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud).imePadding()) {
        ScreenHeader(if (c == null) "Ajouter une voiture" else "Modifier la fiche", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                SectionTitle("La voiture", icon = Icons.Rounded.DirectionsCar)
                Field(name, { name = it.take(80) }, "Marque et modèle", placeholder = "Toyota Corolla")
                Field(plate, { plate = it.take(20).uppercase() }, "Plaque d'immatriculation", hint = "Vue seulement par l'équipe Izimboa.")
                Chips(CarTypes.cities.map { it to it }, city) { city = it }
                Chips(CarTypes.categories.map { it.key to it.value }, category) { category = it }
                Chips(CarTypes.transmissions.map { it.key to it.value }, transmission) { transmission = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(seats, { seats = digits(it, 2) }, "Places", Modifier.weight(1f), keyboard = KeyboardType.Number)
                    Field(year, { year = digits(it, 4) }, "Année", Modifier.weight(1f), keyboard = KeyboardType.Number)
                }
                ToggleRow("Climatisation", if (air) "Oui" else "Non", air, Services.Ride) { air = it }
                Field(description, { description = it.take(500) }, "Description (facultatif)", singleLine = false)
            }
            Card {
                SectionTitle("Quand la prêtez-vous ?", icon = Icons.Rounded.CalendarMonth)
                DateField("Du", LocalDate.parse(from)) { from = it.toString() }
                DateField("Au", to?.let { LocalDate.parse(it) }) { to = it.toString() }
                if (c != null) ToggleRow("Visible dans le catalogue", if (active) "Les clients peuvent la demander" else "En pause", active, Services.Ride) { active = it }
            }
            Card {
                SectionTitle("Vos prix (FCFA)", icon = Icons.Rounded.Payments)
                Text("Remplissez ceux qui vous conviennent, un seul suffit.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                PriceRow("À l'heure", hour) { hour = it }
                PriceRow("Au jour", day) { day = it }
                PriceRow("Au mois", month) { month = it }
            }
            Card {
                SectionTitle("Qui conduit ?", icon = Icons.Rounded.Person)
                Chips(CarTypes.driverOptions.map { it.key to it.value }, driver) { driver = it }
                if (driver != "NEVER") {
                    Text("Prix du chauffeur, en plus de la voiture. 0 s'il est compris.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    if (hour.isNotBlank()) PriceRow("Chauffeur, à l'heure", dHour) { dHour = it }
                    if (day.isNotBlank()) PriceRow("Chauffeur, au jour", dDay) { dDay = it }
                    if (month.isNotBlank()) PriceRow("Chauffeur, au mois", dMonth) { dMonth = it }
                }
            }
            Card {
                SectionTitle("Vous")
                Field(owner, { owner = it.take(120) }, "Votre nom")
                if (myPhone == null) Field(phone, { phone = it }, "Votre téléphone", keyboard = KeyboardType.Phone)
            }
            (local ?: error)?.let { Banner(it) }
        }
        BottomBar {
            BigButton(if (c == null) "Continuer" else "Enregistrer", loading = busy, onClick = {
                local = problem()
                if (local != null) return@BigButton
                fun price(car: String, value: String) = if (driver != "NEVER" && car.isNotBlank()) value.toLongOrNull() else null
                onSave(CarBody(name.trim(), description.trim().ifBlank { null }, city, seats.toIntOrNull(), category, year.toIntOrNull(), transmission, air,
                    plate.trim(), driver, hour.toLongOrNull(), day.toLongOrNull(), month.toLongOrNull(), price(hour, dHour), price(day, dDay), price(month, dMonth),
                    from, to!!, active, owner.trim(), phone.trim()))
            })
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, onChange: (String) -> Unit) =
    Field(value, { onChange(digits(it, 9)) }, label, keyboard = KeyboardType.Number)

private fun digits(s: String, max: Int) = s.filter { it.isDigit() }.take(max)
