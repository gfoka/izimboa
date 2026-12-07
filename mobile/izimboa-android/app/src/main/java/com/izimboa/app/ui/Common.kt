package com.izimboa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.izimboa.app.data.Statuses
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FR = Locale.FRANCE
private val dateTime = DateTimeFormatter.ofPattern("d MMM à HH:mm", FR).withZone(ZoneId.of("Africa/Douala"))
private val time = DateTimeFormatter.ofPattern("HH:mm", FR).withZone(ZoneId.of("Africa/Douala"))

/** « 1 725 FCFA ». */
fun fcfa(amount: Long): String = NumberFormat.getIntegerInstance(FR).format(amount).replace(' ', ' ') + " FCFA"

fun formatDateTime(iso: String?): String = iso?.let { runCatching { dateTime.format(Instant.parse(it)) }.getOrNull() } ?: ""
fun formatTime(iso: String?): String = iso?.let { runCatching { time.format(Instant.parse(it)) }.getOrNull() } ?: ""

/** « +237 6 99 78 65 14 » à partir de n'importe quelle saisie camerounaise. */
fun formatPhone(raw: String?): String {
    val digits = raw?.filter { it.isDigit() } ?: return ""
    val local = if (digits.startsWith("237") && digits.length == 12) digits.drop(3) else digits
    return if (local.length == 9) "+237 ${local[0]} ${local.substring(1, 3)} ${local.substring(3, 5)} ${local.substring(5, 7)} ${local.substring(7)}" else raw
}

/** Numéro camerounais valable : 9 chiffres commençant par 6 ou 2 (avec ou sans +237). */
fun isCameroonPhone(raw: String): Boolean {
    val digits = raw.filter { it.isDigit() }
    val local = if (digits.startsWith("237") && digits.length == 12) digits.drop(3) else digits
    return local.length == 9 && (local[0] == '6' || local[0] == '2')
}

/** Couleurs d'un statut : en attente, en mouvement, terminé, problème. */
fun statusColors(status: String): Pair<Color, Color> = when (status) {
    "DELIVERED" -> Brand.GoSoft to Brand.Go
    "FAILED" -> Brand.StopSoft to Brand.Stop
    "CANCELLED", "RETURNED" -> Brand.Cloud to Brand.Slate
    "CREATED" -> Brand.SunSoft to Color(0xFF8A4B0B)
    else -> Color(0xFFE8F0FB) to Brand.Navy
}

@Composable
fun StatusPill(status: String, short: Boolean = true) {
    val (bg, fg) = statusColors(status)
    Pill(if (short) Statuses.short[status] ?: status else Statuses.of(status), bg, fg)
}

/** En-tête d'écran : retour + titre. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color.White).statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Brand.Navy) }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    error: String? = null,
    singleLine: Boolean = true,
    hint: String? = null,
) {
    Column(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            placeholder = placeholder?.let { { Text(it, color = Brand.Slate.copy(alpha = 0.7f)) } },
            singleLine = singleLine,
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Navy, unfocusedBorderColor = Brand.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
        val below = error ?: hint
        if (below != null) {
            Text(below, style = MaterialTheme.typography.bodyMedium, color = if (error != null) Brand.Stop else Brand.Slate, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
        }
    }
}

/** Titre de section, petit et lisible. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Brand.Navy, modifier = modifier)
}

/** Ligne « libellé … montant » d'un détail de prix. */
@Composable
fun PriceLine(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = if (strong) Brand.Navy else Brand.Slate)
        Text(value, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = Brand.Navy)
    }
}

/** Petite pastille ronde numérotée (étapes, points de la carte). */
@Composable
fun Dot(color: Color, size: Int = 14) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

@Composable
fun Gap(h: Int = 12) = Spacer(Modifier.height(h.dp))
