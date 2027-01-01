package com.izimboa.livreur.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izimboa.livreur.data.Country
import com.izimboa.livreur.data.DocRequirement
import com.izimboa.livreur.data.MyFile
import com.izimboa.livreur.onboarding.Photos
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Actions du dossier, fournies par l'écran principal. Chacune renvoie true si elle a réussi. */
class FileActions(
    /** Prénom, nom, e-mail, code du pays. */
    val saveProfile: suspend (String, String, String?, String?) -> Boolean,
    val upload: suspend (String, String?, String?, Map<Int, ByteArray>) -> Boolean,
    val submit: suspend () -> Boolean,
    val refresh: suspend () -> Unit,
    val account: () -> Unit,
    val dismiss: () -> Unit,
)

private val DATE_FR: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Dossier du livreur : identité, puis chaque document page par page, puis envoi. Un écran à la fois, un grand
 * bouton par écran. {@code onClose} : retour à l'accueil (livreur déjà actif qui complète son dossier), sinon null.
 */
@Composable
fun CourierFileScreen(file: MyFile, busy: Boolean, message: String?, actions: FileActions, onClose: (() -> Unit)?) {
    var screen by rememberSaveable { mutableStateOf(if (file.firstName.isNullOrBlank()) "profile" else "hub") }
    val scope = rememberCoroutineScope()
    when {
        file.status == "SUSPENDED" -> StatusScreen(
            title = "Compte suspendu", icon = Icons.Rounded.Lock, error = true,
            text = (file.reason?.let { "Motif : $it\n\n" } ?: "") + "Contactez Izimboa pour en savoir plus.",
            actions = actions, busy = busy,
        )
        file.status == "PENDING" && screen == "hub" -> StatusScreen(
            title = "Dossier envoyé", icon = Icons.Rounded.HourglassTop, error = false,
            text = "Izimboa vérifie vos documents. Dès que votre compte est validé, vous pourrez passer en ligne et recevoir des courses.",
            actions = actions, busy = busy, onEdit = { screen = "docs" },
        )
        screen == "profile" -> ProfileStep(file, busy, message, actions.dismiss,
            onBack = if (file.firstName.isNullOrBlank() && onClose == null) null else ({ screen = "hub" }),
            onSave = { f, l, e, c -> scope.launch { if (actions.saveProfile(f, l, e, c)) screen = "hub" } })
        screen.startsWith("doc:") -> {
            val req = file.documents.firstOrNull { it.type.code == screen.removePrefix("doc:") }
            if (req == null) screen = "hub"
            else DocumentStep(req, busy, message, actions.dismiss, onBack = { screen = "hub" },
                onSend = { number, expires, pages -> scope.launch { if (actions.upload(req.type.code, number, expires, pages)) screen = "hub" } })
        }
        else -> Hub(file, busy, message, actions, onClose,
            onProfile = { screen = "profile" }, onDocument = { screen = "doc:$it" },
            onSubmit = { scope.launch { if (actions.submit() && file.status == "ACTIVE") onClose?.invoke() } })
    }
}

@Composable
internal fun Page(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    onBack?.let { BackHandler(onBack = it) }
    SystemBars(darkTop = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding().imePadding()) {
        BackTitle(title, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        BottomBar { bottom() }
    }
}

@Composable
private fun StatusScreen(title: String, text: String, icon: ImageVector, error: Boolean, actions: FileActions, busy: Boolean, onEdit: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    SystemBars(darkTop = false)
    Column(Modifier.fillMaxSize().background(Brand.Cloud).statusBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            IconTile(icon, tint = if (error) Brand.Stop else Brand.SunText, background = if (error) Brand.StopSoft else Brand.SunSoft, size = 104.dp)
            Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Brand.Navy, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, textAlign = TextAlign.Center)
        }
        BottomBar {
            BigButton("Actualiser", { scope.launch { actions.refresh() } }, loading = busy)
            if (onEdit != null) SecondaryButton("Voir ou corriger mes documents", onEdit)
            SecondaryButton("Mon compte", actions.account, color = Brand.Slate)
        }
    }
}

/** « 3 sur 5 » et une barre : le livreur voit ce qu'il lui reste à faire. */
@Composable
internal fun StepsDone(done: Int, total: Int) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (done == total) "Tout est prêt" else "$done sur $total complétés", style = MaterialTheme.typography.titleMedium, color = Brand.Navy, modifier = Modifier.weight(1f))
            if (done == total) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Brand.Go)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i -> Box(Modifier.weight(1f).height(8.dp).background(if (i < done) Brand.Go else Brand.Line, CircleShape)) }
        }
    }
}

/** Ce que dit la ligne d'un document, et s'il est en ordre. */
internal fun documentState(req: DocRequirement): Pair<String, Boolean> = when (req.state) {
    "OK" -> "Fourni" to true
    "EXPIRING_SOON" -> "Expire bientôt : renouvelez-le" to true
    "EXPIRED" -> "Expiré : à renouveler" to false
    else -> (if (req.type.mandatory) "À fournir" else "Facultatif") to false
}

internal fun documentIcon(code: String): ImageVector = when {
    "PERMIS" in code -> Icons.Rounded.Badge
    "GRISE" in code -> Icons.Rounded.Description
    "ASSURANCE" in code -> Icons.Rounded.Shield
    "VEHICULE" in code -> Icons.Rounded.PhotoCamera
    else -> Icons.Rounded.Badge
}

@Composable
private fun Hub(
    file: MyFile, busy: Boolean, message: String?, actions: FileActions, onClose: (() -> Unit)?,
    onProfile: () -> Unit, onDocument: (String) -> Unit, onSubmit: () -> Unit,
) {
    Page("Votre dossier livreur", onBack = onClose, content = {
        Text("Pour recevoir des courses, Izimboa vérifie votre identité. Touchez chaque ligne pour la compléter.",
            style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        if (file.status == "REJECTED") Banner("Dossier à corriger" + (file.reason?.let { " : $it" } ?: "."))
        file.deadline?.let { Banner("À compléter avant le ${LocalDate.parse(it).format(DATE_FR)} pour continuer à recevoir des courses.") }
        if (message != null) Banner(message, onClose = actions.dismiss)
        val named = !file.firstName.isNullOrBlank() && !file.lastName.isNullOrBlank()
        val required = file.documents.filter { it.type.mandatory }
        StepsDone(required.count { documentState(it).second } + if (named) 1 else 0, required.size + 1)
        TaskRow(
            icon = Icons.Rounded.Person, title = "Votre identité",
            detail = listOfNotNull(file.firstName, file.lastName).joinToString(" ").ifBlank { "Prénom, nom et pays" },
            done = named, onClick = onProfile,
        )
        file.documents.forEach { req ->
            val (label, done) = documentState(req)
            TaskRow(documentIcon(req.type.code), req.type.name, label, done) { onDocument(req.type.code) }
        }
    }, bottom = {
        BigButton(if (file.status == "ACTIVE") "Terminer" else "Envoyer mon dossier", onSubmit, enabled = file.complete, loading = busy)
        if (!file.complete) Text("Complétez les lignes marquées « À fournir » pour envoyer votre dossier.",
            style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        if (onClose == null) SecondaryButton("Mon compte", actions.account, color = Brand.Slate)
    })
}

@Composable
internal fun TaskRow(icon: ImageVector, title: String, detail: String, done: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint = if (done) Brand.Go else Brand.SunText, background = if (done) Brand.GoSoft else Brand.SunSoft)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (done) Brand.Go else Brand.SunText)
            }
            Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight, contentDescription = null,
                tint = if (done) Brand.Go else Brand.Slate, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun ProfileStep(file: MyFile, busy: Boolean, message: String?, dismiss: () -> Unit, onBack: (() -> Unit)?,
                        onSave: (String, String, String?, String?) -> Unit) {
    var first by rememberSaveable { mutableStateOf(file.firstName ?: "") }
    var last by rememberSaveable { mutableStateOf(file.lastName ?: "") }
    var email by rememberSaveable { mutableStateOf(file.email ?: "") }
    // Un seul pays ouvert : rien à choisir, il est déjà rempli.
    var chosen by rememberSaveable { mutableStateOf(file.country) }
    val country = file.countries.firstOrNull { it.code == chosen } ?: file.countries.singleOrNull()
    Page("Votre identité", onBack, content = {
        Text("Comme sur votre carte d'identité.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        Field("Prénom", first, { first = it }, KeyboardType.Text, KeyboardCapitalization.Words)
        Field("Nom", last, { last = it }, KeyboardType.Text, KeyboardCapitalization.Words)
        Field("E-mail (facultatif)", email, { email = it }, KeyboardType.Email, KeyboardCapitalization.None)
        if (file.countries.isNotEmpty()) CountryField(country, file.countries) { chosen = it.code }
        if (message != null) Banner(message, onClose = dismiss)
    }, bottom = {
        BigButton("Continuer", { onSave(first, last, email, country?.code) },
            enabled = first.isNotBlank() && last.isNotBlank() && (country != null || file.countries.isEmpty()), loading = busy)
    })
}

/** « CM » → drapeau du Cameroun. */
internal fun flag(code: String): String = code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

/** Pays où la personne veut travailler, parmi ceux que l'administration a autorisés (décision 90). */
@Composable
private fun CountryField(value: Country?, countries: List<Country>, onChoose: (Country) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val choice = countries.size > 1
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)
            .border(1.dp, Brand.Line, RoundedCornerShape(18.dp))
            .clickable(enabled = choice, role = Role.Button) { open = true }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Pays", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            Text(value?.let { "${flag(it.code)}  ${it.name}" } ?: "Choisir votre pays", style = MaterialTheme.typography.titleMedium,
                color = if (value == null) Brand.SunText else Brand.Navy)
        }
        if (choice) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false }, containerColor = Color.White,
        title = { Title("Votre pays") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                countries.forEach { c -> Choice("${flag(c.code)}  ${c.name}", Brand.Navy) { onChoose(c); open = false } }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Fermer", color = Brand.Navy) } },
    )
}

@Composable
internal fun Field(label: String, value: String, onChange: (String) -> Unit, type: KeyboardType, caps: KeyboardCapitalization) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Navy, unfocusedBorderColor = Brand.Line,
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
        keyboardOptions = KeyboardOptions(capitalization = caps, keyboardType = type, imeAction = ImeAction.Next),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentStep(req: DocRequirement, busy: Boolean, message: String?, dismiss: () -> Unit, onBack: () -> Unit,
                         onSend: (String?, String?, Map<Int, ByteArray>) -> Unit) {
    val t = req.type
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var number by rememberSaveable { mutableStateOf(req.submitted?.number ?: "") }
    var expires by rememberSaveable { mutableStateOf(req.submitted?.expiresOn) }
    var picking by remember { mutableStateOf(false) }
    val photos = remember { mutableStateMapOf<Int, ByteArray>() }
    var pending by remember { mutableStateOf<Pair<Int, File>?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(Photos.TakePhoto()) { ok ->
        val p = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (!ok) { p.second.delete(); return@rememberLauncherForActivityResult }
        scope.launch {
            val bytes = withContext(Dispatchers.IO) { Photos.shrink(p.second) }
            if (bytes == null) photoError = "Photo illisible : reprenez-la." else photos[p.first] = bytes
        }
    }

    Page(t.name, onBack, content = {
        Text(t.help ?: "Photographiez le document en entier, bien lisible, sans reflet.",
            style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        if (req.submitted != null) Text("Déjà envoyé. Reprenez les photos pour le remplacer.",
            style = MaterialTheme.typography.bodyMedium, color = Brand.Go)
        t.pages.forEach { page ->
            val shot = photos[page.id]
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)
                    .border(if (shot != null) 2.dp else 1.dp, if (shot != null) Brand.Go else Brand.Line, RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button) {
                        try {
                            val (f, uri) = Photos.newCapture(context)
                            pending = page.id to f
                            camera.launch(Photos.TakePhoto.Request(uri, page.camera == "FRONT"))
                        } catch (e: Exception) {
                            photoError = "Impossible d'ouvrir l'appareil photo."
                        }
                    }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(if (shot != null) Icons.Rounded.CheckCircle else Icons.Rounded.PhotoCamera,
                        tint = if (shot != null) Brand.Go else Brand.SunText, background = if (shot != null) Brand.GoSoft else Brand.SunSoft)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(page.name, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                        Text(if (shot != null) "Toucher pour reprendre la photo" else "Toucher pour photographier", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
                    }
                }
                if (shot != null) {
                    val bmp = remember(shot) { BitmapFactory.decodeByteArray(shot, 0, shot.size)?.asImageBitmap() }
                    if (bmp != null) Image(bmp, contentDescription = page.name, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)))
                }
            }
        }
        if (t.numberRequirement != "NONE") {
            Field(if (t.numberRequirement == "REQUIRED") "Numéro du document" else "Numéro (facultatif)",
                number, { number = it }, KeyboardType.Ascii, KeyboardCapitalization.Characters)
        }
        if (t.expiryRequired) {
            SecondaryButton(expires?.let { "Expire le ${LocalDate.parse(it).format(DATE_FR)}" } ?: "Date d'expiration : choisir",
                { picking = true })
        }
        photoError?.let { Banner(it, onClose = { photoError = null }) }
        if (message != null) Banner(message, onClose = dismiss)
    }, bottom = {
        val ready = t.pages.all { photos.containsKey(it.id) } &&
            (t.numberRequirement != "REQUIRED" || number.isNotBlank()) && (!t.expiryRequired || expires != null)
        BigButton("Envoyer ce document", { onSend(number.ifBlank { null }, expires, photos.toMap()) }, enabled = ready, loading = busy)
    })

    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expires?.let { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { expires = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Annuler") } },
        ) { DatePicker(state = state) }
    }
}

/** Bandeau de l'accueil : dossier à compléter (livreur déjà actif) ou document qui expire bientôt. */
@Composable
fun FileReminder(file: MyFile, onOpen: () -> Unit) {
    val expiring = file.documents.any { it.state == "EXPIRING_SOON" && it.type.mandatory }
    val text = when {
        !file.complete -> "Complétez votre dossier" + (file.deadline?.let { " avant le ${LocalDate.parse(it).format(DATE_FR)}" } ?: "") + "."
        expiring -> "Un document expire bientôt : renouvelez-le."
        else -> return
    }
    ReminderCard(Icons.Rounded.Badge, "Votre dossier", text, warn = true, onOpen)
}

/** Rappel sur l'accueil : une ligne à toucher. */
@Composable
internal fun ReminderCard(icon: ImageVector, title: String, text: String, warn: Boolean, onOpen: () -> Unit) {
    Card(onClick = onOpen, color = if (warn) Brand.SunSoft else Color.White) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint = Brand.Navy, background = if (warn) Brand.Sun else Brand.BlueSoft)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
        }
    }
}
