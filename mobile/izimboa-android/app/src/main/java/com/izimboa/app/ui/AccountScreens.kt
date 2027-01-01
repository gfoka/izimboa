package com.izimboa.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izimboa.app.BuildConfig
import com.izimboa.app.R

const val SUPPORT_EMAIL = "contact@izimboa.com"

/** Connexion demandée avant d'envoyer un colis ou de voir ses envois. */
@Composable
fun LoginScreen(reason: String, error: String?, onLogin: () -> Unit, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Connexion", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(104.dp).background(Color.White, RoundedCornerShape(32.dp)).border(1.dp, Brand.Line, RoundedCornerShape(32.dp)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_symbol), contentDescription = "Izimboa", modifier = Modifier.size(72.dp))
            }
            Gap(24)
            Text("Connectez-vous avec votre numéro", style = MaterialTheme.typography.headlineLarge, color = Brand.Navy, textAlign = TextAlign.Center)
            Gap(10)
            Text(reason, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, textAlign = TextAlign.Center)
            Gap(24)
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.AutoMirrored.Rounded.Chat, Brand.Go, Brand.GoSoft)
                    Text("Vous recevez un code sur WhatsApp. Aucun mot de passe à retenir.", style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.padding(start = 14.dp))
                }
            }
            error?.let { Gap(14); Banner(it) }
            Gap(16)
        }
        BottomBar {
            BigButton("Recevoir mon code WhatsApp", onClick = onLogin, color = Brand.WhatsApp, contentColor = Color.White)
            Text("En continuant, vous acceptez les conditions d'utilisation et la politique de confidentialité d'Izimboa.",
                style = MaterialTheme.typography.bodySmall, color = Brand.Slate, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Compte : numéro, aide, informations, déconnexion. */
@Composable
fun AccountScreen(
    name: String?, phone: String?, signedIn: Boolean, onLogin: () -> Unit, onLogout: () -> Unit,
    onDelete: () -> Unit = {}, deleting: Boolean = false, notice: String? = null, deleteError: String? = null,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Mon compte", onBack = null)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (signedIn) Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(name ?: "Client Izimboa", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                        phone?.let { Text(formatPhone(it), style = MaterialTheme.typography.bodyLarge, color = Brand.Slate) }
                    }
                }
            } else notice?.let { Banner(it, error = false) }
            if (!signedIn) Card(color = Brand.Navy, spacing = 14.dp) {
                Text("Vous n'êtes pas connecté", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Votre numéro WhatsApp suffit pour commander et retrouver vos envois.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                BigButton("Se connecter", onClick = onLogin)
            }
            Card(spacing = 4.dp) {
                SectionTitle("Besoin d'aide ?")
                LinkRow(Icons.Rounded.Mail, "Écrire un e-mail", SUPPORT_EMAIL) { open(context, "mailto:$SUPPORT_EMAIL", Intent.ACTION_SENDTO) }
                LinkRow(Icons.Rounded.SupportAgent, "Formulaire de contact", "Sur izimboa.com") { open(context, "https://izimboa.com/cm/fr/contact/") }
            }
            Card(spacing = 4.dp) {
                SectionTitle("À propos")
                LinkRow(Icons.Rounded.Language, "Site izimboa.com") { open(context, "https://izimboa.com/cm/fr/") }
                LinkRow(Icons.Rounded.Shield, "Politique de confidentialité") { open(context, "https://izimboa.com/cm/fr/confidentialite/") }
            }
            if (signedIn) {
                SecondaryButton("Se déconnecter", onLogout, icon = Icons.AutoMirrored.Rounded.Logout)
                deleteError?.let { Banner(it) }
                TextButton(onClick = { confirmDelete = true }, enabled = !deleting, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    if (deleting) CircularProgressIndicator(Modifier.size(22.dp), color = Brand.Stop, strokeWidth = 2.5.dp)
                    else Icon(Icons.Rounded.Delete, contentDescription = null, tint = Brand.Stop)
                    Text("Supprimer mon compte et mes données", style = MaterialTheme.typography.bodyLarge, color = Brand.Stop, modifier = Modifier.padding(start = 10.dp))
                }
            }
            Text("Izimboa ${BuildConfig.VERSION_NAME} · Data Engineering Consulting, Douala", style = MaterialTheme.typography.bodySmall, color = Brand.Slate,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Gap(8)
        }
    }
    if (confirmDelete) DeleteAccountDialog(onConfirm = { confirmDelete = false; onDelete() }, onDismiss = { confirmDelete = false })
}

/** Dernière question avant la suppression définitive du compte. */
@Composable
fun DeleteAccountDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Color.White,
        title = { Text("Supprimer votre compte ?", style = MaterialTheme.typography.titleLarge, color = Brand.Navy) },
        text = {
            Text("Votre nom, votre numéro, vos adresses, vos documents et vos photos sont effacés tout de suite. C'est définitif.\n\n" +
                "Seuls les montants et les dates des opérations passées sont gardés pour la comptabilité, sans votre nom.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Supprimer définitivement", color = Brand.Stop) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", color = Brand.Navy) } },
    )
}

/** Service pas encore ouvert (décidé par le serveur pour Course ; Manger plus tard). */
@Composable
fun ComingSoonScreen(service: String, onBack: () -> Unit) {
    val ride = service == "Course"
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(service, onBack)
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            EmptyState(
                icon = if (ride) Icons.Rounded.DirectionsCar else Icons.Rounded.Restaurant, title = "$service arrive bientôt",
                text = if (ride) "Commander une moto ou une voiture avec un prix fixe, un chauffeur vérifié et le trajet suivi en direct."
                else "Commander auprès des restaurants de votre quartier et suivre votre repas jusqu'à votre porte.",
                tint = if (ride) Services.Ride else Services.Eat, background = if (ride) Color(0xFFDFE9FF) else Color(0xFFFDE7EB),
            ) { SecondaryButton("Retour à l'accueil", onBack) }
        }
    }
}

fun open(context: Context, url: String, action: String = Intent.ACTION_VIEW) {
    runCatching { context.startActivity(Intent(action, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
