package com.izimboa.livreur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.izimboa.livreur.data.DocRequirement
import com.izimboa.livreur.data.DriverBody
import com.izimboa.livreur.data.DriverProfile
import kotlinx.coroutines.launch

class DriverActions(
    val upload: suspend (String, String?, String?, Map<Int, ByteArray>) -> Boolean,
    val submit: suspend (DriverBody) -> Boolean,
    val dismiss: () -> Unit,
)

/**
 * Devenir chauffeur (décision 83), au même format que le dossier de livreur : le véhicule, puis chaque document,
 * puis l'envoi. {@code fileComplete} : l'identité et la CNI du livreur sont déjà fournies.
 */
@Composable
fun DriverFileScreen(
    profile: DriverProfile, documents: List<DocRequirement>, fileComplete: Boolean, busy: Boolean, message: String?,
    actions: DriverActions, onOpenFile: () -> Unit, onClose: () -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf("hub") }
    // Le véhicule reste sur le téléphone jusqu'à l'envoi : le serveur ne reçoit qu'une demande complète.
    var category by rememberSaveable { mutableStateOf(profile.category) }
    var vehicle by rememberSaveable { mutableStateOf(profile.vehicle ?: "") }
    var color by rememberSaveable { mutableStateOf(profile.color ?: "") }
    var plate by rememberSaveable { mutableStateOf(profile.plate ?: "") }
    val scope = rememberCoroutineScope()
    val chosen = category
    val vehicleDone = chosen != null && vehicle.isNotBlank() && color.isNotBlank() && plate.isNotBlank()
    val vehicleChanged = category != profile.category || vehicle != (profile.vehicle ?: "") || color != (profile.color ?: "") || plate != (profile.plate ?: "")

    if (screen == "vehicle") {
        Page("Votre véhicule", onBack = { screen = "hub" }, content = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice(Icons.Filled.TwoWheeler, "Moto", category == "MOTO", Modifier.weight(1f)) { category = "MOTO" }
                Choice(Icons.Filled.DirectionsCar, "Voiture", category == "CAR", Modifier.weight(1f)) { category = "CAR" }
            }
            Field("Marque et modèle", vehicle, { vehicle = it.take(80) }, KeyboardType.Text, KeyboardCapitalization.Words)
            Field("Couleur", color, { color = it.take(30) }, KeyboardType.Text, KeyboardCapitalization.Sentences)
            Field("Plaque", plate, { plate = it.take(20) }, KeyboardType.Ascii, KeyboardCapitalization.Characters)
            Text("Le client voit ces informations pour reconnaître votre véhicule.", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }, bottom = { BigButton("CONTINUER", { screen = "hub" }, enabled = vehicleDone) })
        return
    }
    if (screen.startsWith("doc:")) {
        val req = documents.firstOrNull { it.type.code == screen.removePrefix("doc:") }
        if (req != null) {
            DocumentStep(req, busy, message, actions.dismiss, onBack = { screen = "hub" }, onSend = { number, expires, pages ->
                scope.launch { if (actions.upload(req.type.code, number, expires, pages)) screen = "hub" }
            })
            return
        }
    }

    Page("Transporter des passagers", onBack = onClose, content = {
        when {
            profile.status == "SUSPENDED" -> Banner("Trajets suspendus" + (profile.reason?.let { " : $it" } ?: ".") + " Contactez Izimboa.")
            profile.status == "REFUSED" -> Banner("À corriger" + (profile.reason?.let { " : $it" } ?: "."))
            profile.canDrive -> Banner("Vous êtes autorisé : en ligne, vous recevez aussi des passagers.", error = false)
            profile.status == "APPROVED" && !profile.documentsReady -> Banner("Un document manque ou a expiré : renouvelez-le pour reprendre les trajets.")
            profile.status != "NONE" -> Banner("Demande envoyée. Izimboa vérifie vos documents avant votre premier trajet.", error = false)
            else -> Text("Ajoutez votre véhicule et vos documents. Izimboa les vérifie, puis vous recevez des passagers en plus des colis.",
                style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
        }
        if (message != null) Banner(message, onClose = actions.dismiss)
        if (!fileComplete) Row_("Votre identité", "À compléter d'abord", done = false, onClick = onOpenFile)
        Row_("Votre véhicule", if (vehicleDone) "$vehicle · $plate" else "Moto ou voiture, plaque", vehicleDone) { screen = "vehicle" }
        documents.forEach { req ->
            val (label, done) = when (req.state) {
                "OK" -> "Fourni" to true
                "EXPIRING_SOON" -> "Expire bientôt : renouvelez-le" to true
                "EXPIRED" -> "Expiré : à renouveler" to false
                else -> (if (req.type.mandatory) "À fournir" else "Facultatif") to false
            }
            Row_(req.type.name, label, done) { screen = "doc:${req.type.code}" }
        }
    }, bottom = {
        val sent = (profile.status == "PENDING" || profile.status == "APPROVED") && !vehicleChanged
        if (profile.status == "SUSPENDED" || sent) SecondaryButton("Retour à l'accueil", onClose)
        else {
            BigButton("ENVOYER MA DEMANDE", {
                scope.launch { if (chosen != null) actions.submit(DriverBody(chosen, vehicle.trim(), color.trim(), plate.trim())) }
            }, enabled = vehicleDone && profile.documentsReady, loading = busy)
            if (!vehicleDone || !profile.documentsReady) Text("Complétez les lignes marquées « À fournir » pour envoyer votre demande.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
    })
}

@Composable
private fun Choice(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) Brand.SunSoft else Color.White)
            .border(3.dp, if (selected) Brand.Sun else Brand.Line, RoundedCornerShape(20.dp))
            .clickableNoRipple(onClick).semantics { role = Role.RadioButton; this.selected = selected }.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = Brand.Navy, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
    }
}

/** Accueil : inviter à devenir chauffeur, ou dire où en est la demande. Rien si tout est en ordre. */
@Composable
fun DriverReminder(p: DriverProfile, onOpen: () -> Unit) {
    if (!p.available) return
    val text = when {
        p.canDrive -> "Passagers : vous êtes autorisé."
        p.status == "NONE" -> "Nouveau : transportez aussi des passagers, en moto ou en voiture."
        p.status == "REFUSED" -> "Votre demande de chauffeur est à corriger."
        p.status == "SUSPENDED" -> "Vos trajets de passagers sont suspendus."
        p.status == "APPROVED" && !p.documentsReady -> "Un document de chauffeur est à renouveler."
        else -> "Demande de chauffeur en cours de vérification."
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickableNoRipple(onOpen).padding(16.dp)) {
        Text("$text  Toucher ici ›", style = MaterialTheme.typography.bodyLarge, color = Brand.Navy)
    }
}
