package com.izimboa.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Api
import com.izimboa.app.data.ApiException
import com.izimboa.app.data.CarTypes
import com.izimboa.app.data.NewRental
import com.izimboa.app.data.Rental
import com.izimboa.app.data.RentalCar
import com.izimboa.app.data.RentalPeriod
import com.izimboa.app.data.RentalUnit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

private val DAY_FR: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRANCE)
fun formatDay(d: LocalDate): String = DAY_FR.format(d)
fun formatDay(iso: String?): String = iso?.let { runCatching { formatDay(LocalDate.parse(it)) }.getOrNull() } ?: ""

/** Catalogue : la période et la ville d'abord, puis les voitures libres, avec photo et prix pour cette durée. */
@Composable
fun CatalogScreen(
    api: Api, period: RentalPeriod, onPeriod: (RentalPeriod) -> Unit, city: String?, onCity: (String?) -> Unit,
    onOpen: (RentalCar) -> Unit, onDescribe: () -> Unit, onBack: () -> Unit,
) {
    var cars by remember { mutableStateOf<List<RentalCar>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(period, city) {
        if (period.past) { cars = emptyList(); error = "La date de début est passée."; return@LaunchedEffect }
        error = null; cars = null
        try { cars = api.cars(period, city) } catch (e: ApiException) { error = e.message; cars = emptyList() }
    }
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Louer une voiture", onBack)
        CatalogList(api, cars, error, period, onPeriod, city, onCity, onOpen, onDescribe)
    }
}

@Composable
fun CatalogList(
    api: Api, cars: List<RentalCar>?, error: String?, period: RentalPeriod, onPeriod: (RentalPeriod) -> Unit, city: String?, onCity: (String?) -> Unit,
    onOpen: (RentalCar) -> Unit, onDescribe: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card {
                PeriodPicker(period, onPeriod)
                Chips(listOf<Pair<String?, String>>(null to "Toutes les villes") + CarTypes.cities.map { it to it }, city, onCity)
            }
        }
        error?.let { item { Banner(it) } }
        when {
            cars == null -> item { Loading("Recherche des voitures libres…") }
            cars.isEmpty() && error == null -> item { Text("Aucune voiture libre sur cette période. Changez les dates, ou décrivez-nous votre besoin.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate) }
            else -> items(cars, key = { it.id }) { CarCard(api, it, period) { onOpen(it) } }
        }
        item {
            Card(color = Brand.SunSoft) {
                Text("Vous ne trouvez pas ?", style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                Text("Dites-nous la voiture qu'il vous faut : nous la cherchons et vous proposons un prix.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                SecondaryButton("Décrire mon besoin", onDescribe)
            }
            Gap(24)
        }
    }
}

@Composable
private fun CarCard(api: Api, c: RentalCar, period: RentalPeriod, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Surface(onClick = onClick, shape = shape, color = Color.White, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Column {
            Box {
                CarPhoto(api, c.id, c.hasPhoto, c.name, Modifier.fillMaxWidth().height(180.dp))
                Box(Modifier.padding(12.dp)) {
                    Pill(CarTypes.driverOptions[c.driverOption]?.let { if (c.driverOption == "OPTIONAL") "Chauffeur au choix" else it } ?: "", Color.White, Brand.Navy)
                }
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(c.name, style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                Text(listOf(c.city, c.features).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                Gap(6)
                val total = c.estimate(period.unit, period.quantity, c.driverOption == "REQUIRED")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (total != null) fcfa(total) else "Prix sur demande", style = MaterialTheme.typography.headlineSmall, color = Brand.Navy)
                        if (total != null) Text("pour ${period.unit.duration(period.quantity)}", style = MaterialTheme.typography.bodySmall, color = Brand.Slate)
                    }
                    IconTile(Icons.AutoMirrored.Rounded.ArrowForward, Color.White, Services.Ride, 44.dp)
                }
            }
        }
    }
}

/** Unité, durée, jour et heure de départ. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodPicker(p: RentalPeriod, onChange: (RentalPeriod) -> Unit) {
    Chips(listOf(RentalUnit.HOUR to "À l'heure", RentalUnit.DAY to "Au jour", RentalUnit.MONTH to "Au mois"), p.unit) { onChange(p.copy(unit = it, quantity = minOf(p.quantity, it.max))) }
    Stepper("Durée", p.unit.duration(p.quantity), p.quantity > 1, p.quantity < p.unit.max, { onChange(p.copy(quantity = p.quantity - 1)) }, { onChange(p.copy(quantity = p.quantity + 1)) })
    DateField("Début", p.date) { onChange(p.copy(date = it)) }
    Stepper("Heure", "%02d:00".format(p.hour), p.hour > 0, p.hour < 23, { onChange(p.copy(hour = p.hour - 1)) }, { onChange(p.copy(hour = p.hour + 1)) })
}

@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected, onClick = { onSelect(value) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 4.dp, vertical = 11.dp)) },
                shape = CircleShape, border = FilterChipDefaults.filterChipBorder(enabled = true, selected = value == selected, borderColor = Brand.Line),
                colors = FilterChipDefaults.filterChipColors(containerColor = Color.White, labelColor = Brand.Ink, selectedContainerColor = Brand.Navy, selectedLabelColor = Color.White),
            )
        }
    }
}

@Composable
fun Stepper(label: String, value: String, canLess: Boolean, canMore: Boolean, onLess: () -> Unit, onMore: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, modifier = Modifier.weight(1f))
        StepButton(Icons.Rounded.Remove, "$label : moins", canLess, onLess)
        Text(value, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 92.dp))
        StepButton(Icons.Rounded.Add, "$label : plus", canMore, onMore)
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(onClick, enabled = enabled, modifier = Modifier.size(44.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Brand.BlueSoft, contentColor = Brand.Navy, disabledContainerColor = Brand.Cloud, disabledContentColor = Color(0xFFA9B4C2))) {
        Icon(icon, contentDescription = label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: LocalDate?, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Brand.Line), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Brand.Slate, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(value?.let { formatDay(it) } ?: "Choisir", style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
        }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (value ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("Valider") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Annuler") } },
        ) { DatePicker(state) }
    }
}

/** Fiche d'une voiture : photo, équipement, prix à l'heure, au jour, au mois. */
@Composable
fun CarScreen(api: Api, car: RentalCar, period: RentalPeriod, onRequest: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(car.name, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            CarPhoto(api, car.id, car.hasPhoto, car.name, Modifier.fillMaxWidth().height(250.dp))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Card {
                    Text(car.city, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                    if (car.features.isNotBlank()) Text(car.features, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                    Text(when (car.driverOption) {
                        "REQUIRED" -> "Louée avec chauffeur."
                        "NEVER" -> "Louée sans chauffeur : la personne qui conduit doit avoir son permis."
                        else -> "Avec ou sans chauffeur, au choix."
                    }, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                    car.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
                    if (car.availableTo != null) Text("Disponible " + (car.availableFrom?.let { "du ${formatDay(it)} " } ?: "") + "au ${formatDay(car.availableTo)}",
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                }
                Card {
                    SectionTitle("Prix", icon = Icons.Rounded.Payments)
                    RentalUnit.entries.forEach { u -> car.price(u)?.let { PriceLine("Par ${u.one}", fcfa(it)) } }
                    if (RentalUnit.entries.all { car.price(it) == null }) Text("Sur demande : nous vous répondons avec un prix.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    if (car.driverOption != "NEVER") RentalUnit.entries.forEach { u -> car.driverPrice(u)?.takeIf { it > 0 }?.let { PriceLine("Chauffeur, par ${u.one}", "+ ${fcfa(it)}") } }
                    car.estimate(period.unit, period.quantity, car.driverOption == "REQUIRED")?.let { PriceLine("Pour ${period.unit.duration(period.quantity)}", fcfa(it), strong = true) }
                }
            }
        }
        BottomBar { BigButton("Louer cette voiture", onRequest) }
    }
}

/** Demande de location, pour une voiture choisie ou pour un besoin à décrire ([car] null). */
@Composable
fun RentalRequestScreen(api: Api, car: RentalCar?, initial: RentalPeriod, name: String?, myPhone: String?, onBack: () -> Unit, onCreated: (Rental) -> Unit) {
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf(initial) }
    var withDriver by rememberSaveable { mutableStateOf(car?.driverOption != "NEVER") }
    var driverName by rememberSaveable { mutableStateOf("") }
    var driverPermit by rememberSaveable { mutableStateOf("") }
    var pickup by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf(formatPhone(myPhone)) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val idempotencyKey = rememberSaveable { UUID.randomUUID().toString() }

    fun problem(): String? = when {
        period.past -> "La date de début est passée."
        car == null && note.isBlank() -> "Décrivez la voiture dont vous avez besoin."
        pickup.isBlank() -> "Indiquez où vous voulez récupérer la voiture."
        !withDriver && driverName.isBlank() -> "Indiquez le nom de la personne qui conduira."
        !withDriver && driverPermit.isBlank() -> "Indiquez le numéro de son permis de conduire."
        !isCameroonPhone(phone) -> "Indiquez un numéro camerounais à 9 chiffres."
        else -> null
    }

    Column(Modifier.fillMaxSize().background(Brand.Cloud).imePadding()) {
        ScreenHeader(car?.name ?: "Décrire mon besoin", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (car == null) Card {
                SectionTitle("Votre besoin")
                Field(note, { note = it.take(500) }, "Quelle voiture, pour quoi faire ?", placeholder = "Ex. 4x4 pour 5 personnes, voyage à Kribi", singleLine = false)
            }
            Card {
                SectionTitle("Période", icon = Icons.Rounded.CalendarMonth)
                PeriodPicker(period) { period = it }
            }
            Card {
                SectionTitle("Qui conduit ?", icon = Icons.Rounded.Person)
                when (car?.driverOption) {
                    "REQUIRED" -> Text("Le chauffeur vient avec la voiture. Son nom vous est donné avec l'offre.", style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                    "NEVER" -> Text("Cette voiture se loue sans chauffeur.", style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                    else -> ToggleRow("Avec chauffeur", if (withDriver) "Son nom vous est donné avec l'offre" else "Vous conduisez, ou une personne que vous indiquez", withDriver, Services.Ride) { withDriver = it }
                }
                if (!withDriver) {
                    Field(driverName, { driverName = it.take(120) }, "Nom de la personne qui conduit")
                    Field(driverPermit, { driverPermit = it.take(60) }, "Numéro de son permis de conduire", hint = "Le permis est vérifié à la remise des clés.")
                }
            }
            Card {
                Field(pickup, { pickup = it.take(300) }, "Où récupérer la voiture ?", placeholder = "Quartier, hôtel, aéroport…")
                if (car != null) Field(note, { note = it.take(500) }, "Message (facultatif)", singleLine = false)
                if (myPhone == null) Field(phone, { phone = it }, "Votre téléphone", keyboard = KeyboardType.Phone)
            }
            Card {
                val total = car?.estimate(period.unit, period.quantity, withDriver)
                PriceLine("Estimation", total?.let { fcfa(it) } ?: "Sur devis", strong = true)
                Text("Izimboa vérifie la voiture et vous envoie une offre avec le prix, la caution et les conditions. Rien n'est conclu avant votre accord.",
                    style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
            error?.let { Banner(it) { error = null } }
        }
        BottomBar {
            BigButton("Envoyer ma demande", loading = busy, onClick = {
                error = problem()
                if (error != null) return@BigButton
                scope.launch {
                    busy = true
                    try {
                        onCreated(api.createRental(NewRental(car?.id, period.unit.name, period.quantity, period.startAt.toString(), withDriver,
                            if (withDriver) null else driverName.trim(), if (withDriver) null else driverPermit.trim(), pickup.trim(),
                            note.trim().ifBlank { null }, name, phone.trim()), idempotencyKey))
                    } catch (e: ApiException) { error = e.message }
                    busy = false
                }
            })
        }
    }
}

/** Une location : la demande, puis l'offre d'Izimboa à accepter. */
@Composable
fun RentalScreen(api: Api, id: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rental by remember { mutableStateOf<Rental?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun act(action: suspend () -> Rental) = scope.launch {
        busy = true; error = null
        try { rental = action() } catch (e: ApiException) { error = e.message }
        busy = false
    }
    LaunchedEffect(id) { act { api.rental(id) } }
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(rental?.reference ?: "Location", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val r = rental
            if (r != null) RentalDetails(r, busy, error, onAccept = { act { api.acceptRental(r.id) } }, onCancel = { act { api.cancelRental(r.id) } })
            else Box(Modifier.padding(16.dp)) { if (error != null) Banner(error!!) else Loading() }
        }
    }
}

@Composable
fun RentalDetails(r: Rental, busy: Boolean, error: String?, onAccept: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var confirmCancel by remember { mutableStateOf(false) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        error?.let { Banner(it) }
        Card(color = when (r.status) { "PROPOSED" -> Brand.SunSoft; "ACCEPTED" -> Brand.GoSoft; else -> Color.White }) {
            Text(r.label, style = MaterialTheme.typography.headlineSmall, color = Brand.Navy)
            Text(when (r.status) {
                "REQUESTED" -> "Izimboa vérifie la voiture et prépare votre offre. Revenez ici pour la voir."
                "PROPOSED" -> "Lisez le prix et les conditions, puis acceptez pour réserver."
                "ACCEPTED" -> "Tout est réservé. Izimboa vous contacte pour la remise de la voiture."
                "DECLINED" -> r.reason ?: "Cette demande n'a pas pu aboutir."
                "COMPLETED" -> "Merci d'avoir loué avec Izimboa."
                else -> "Vous avez annulé cette demande."
            }, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
        }
        Card {
            Text(r.vehicleName ?: "Véhicule à trouver", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
            PriceLine("Début", formatDateTime(r.startAt))
            PriceLine("Fin", formatDateTime(r.endAt))
            PriceLine("Durée", r.duration)
            r.pickupAddress?.let { StopLine("Remise de la voiture", it, r.note, Services.Ride) }
        }
        Card {
            SectionTitle("Qui conduit", icon = Icons.Rounded.Person)
            val d = r.drivenBy
            Text(when { d != null -> d.name; r.withDriver -> "Chauffeur donné avec l'offre"; else -> "Vous" }, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            d?.permit?.let { Text("Permis n° $it", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
            d?.phone?.let { phone -> RoundAction(Icons.Rounded.Call, "Appeler", Services.Ride) { dial(context, phone) } }
        }
        Card {
            SectionTitle("Prix", icon = Icons.Rounded.Payments)
            if (r.priceXaf != null) {
                PriceLine("Location", fcfa(r.priceXaf), strong = true)
                r.depositXaf?.takeIf { it > 0 }?.let { PriceLine("Caution, rendue au retour", fcfa(it)) }
            } else PriceLine("Estimation", r.estimateXaf?.let { fcfa(it) } ?: "Sur devis")
            r.conditions?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
        }
        if (r.status == "PROPOSED") BigButton("Accepter · ${fcfa(r.priceXaf ?: 0)}", onAccept, color = Brand.Go, contentColor = Color.White, loading = busy)
        if (r.status == "PROPOSED" || r.status == "REQUESTED") {
            if (confirmCancel) SecondaryButton("Confirmer l'annulation", onCancel, color = Brand.Stop, enabled = !busy)
            else SecondaryButton(if (r.status == "PROPOSED") "Refuser l'offre" else "Annuler ma demande", { confirmCancel = true }, color = Brand.Stop)
        }
        Gap(8)
    }
}
