package com.izimboa.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izimboa.app.BuildConfig

const val SUPPORT_PHONE = "+237699786514"
const val SUPPORT_PHONE_DISPLAY = "+237 6 99 78 65 14"

/** Connexion demandée avant d'envoyer un colis ou de voir ses envois. */
@Composable
fun LoginScreen(reason: String, error: String?, onLogin: () -> Unit, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Connexion", onBack)
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Connectez-vous avec votre numéro", style = MaterialTheme.typography.headlineMedium, color = Brand.Navy)
            Text("$reason Vous recevez un code sur WhatsApp : pas de mot de passe à retenir.", style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
            error?.let { Banner(it) }
            Gap(8)
            BigButton("Recevoir mon code WhatsApp", onClick = onLogin, color = Brand.WhatsApp, contentColor = Color.White)
            Text("En continuant, vous acceptez les conditions d'utilisation et la politique de confidentialité d'Izimboa.",
                style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
        }
    }
}

/** Compte : numéro, aide, informations, déconnexion. */
@Composable
fun AccountScreen(name: String?, phone: String?, signedIn: Boolean, onLogin: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader("Mon compte", onBack = null)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card {
                if (signedIn) {
                    Text(name ?: "Client Izimboa", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                    phone?.let { Text(formatPhone(it), style = MaterialTheme.typography.bodyLarge, color = Brand.Slate) }
                } else {
                    Text("Vous n'êtes pas connecté", style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
                    BigButton("Se connecter", onClick = onLogin)
                }
            }
            Card {
                SectionTitle("Besoin d'aide ?")
                Text("Appelez-nous ou écrivez-nous sur WhatsApp au $SUPPORT_PHONE_DISPLAY, ou à contact@izimboa.com.", style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                SecondaryButton("Écrire sur WhatsApp", { open(context, "https://wa.me/${SUPPORT_PHONE.drop(1)}") }, color = Brand.WhatsApp)
                SecondaryButton("Appeler", { open(context, "tel:$SUPPORT_PHONE", Intent.ACTION_DIAL) })
            }
            Card {
                SectionTitle("À propos")
                LinkLine("Politique de confidentialité") { open(context, "https://izimboa.com/cm/fr/confidentialite/") }
                LinkLine("Supprimer mon compte et mes données") { open(context, "https://izimboa.com/cm/fr/confidentialite/#suppression-compte") }
                LinkLine("Site izimboa.com") { open(context, "https://izimboa.com/cm/fr/") }
                Text("Izimboa ${BuildConfig.VERSION_NAME} · Data Engineering Consulting, Douala", style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
            }
            if (signedIn) SecondaryButton("Se déconnecter", onLogout, color = Brand.Stop)
            Gap(8)
        }
    }
}

@Composable
private fun LinkLine(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.Navy,
        modifier = Modifier.clickableNoRipple(onClick).padding(vertical = 6.dp))
}

/** Service pas encore ouvert (Course tant que la licence VTC n'est pas obtenue, Manger plus tard). */
@Composable
fun ComingSoonScreen(service: String, onBack: () -> Unit) {
    val ride = service == "Course"
    val icon: ImageVector = if (ride) Icons.Filled.DirectionsCar else Icons.Filled.Restaurant
    val color = if (ride) Services.Ride else Services.Eat
    Column(Modifier.fillMaxSize().background(Brand.Cloud)) {
        ScreenHeader(service, onBack)
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(84.dp).background(color.copy(alpha = 0.12f), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(44.dp))
            }
            Gap(20)
            Text("$service arrive bientôt", style = MaterialTheme.typography.headlineMedium, color = Brand.Navy, textAlign = TextAlign.Center)
            Gap(10)
            Text(
                if (ride) "Commander une moto ou une voiture avec un prix fixe, un chauffeur vérifié et le trajet suivi en direct. Nous ouvrirons ce service dès que toutes les autorisations seront obtenues."
                else "Commander auprès des restaurants de votre quartier et suivre votre repas jusqu'à votre porte.",
                style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, textAlign = TextAlign.Center,
            )
            Gap(24)
            SecondaryButton("Retour à l'accueil", onBack)
        }
    }
}

fun open(context: Context, url: String, action: String = Intent.ACTION_VIEW) {
    runCatching { context.startActivity(Intent(action, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
