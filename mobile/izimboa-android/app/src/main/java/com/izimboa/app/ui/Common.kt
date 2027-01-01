package com.izimboa.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
    "CREATED" -> Brand.SunSoft to Brand.SunText
    else -> Brand.BlueSoft to Brand.Navy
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
        modifier.fillMaxWidth().background(Brand.Cloud).statusBarsPadding().padding(start = if (onBack != null) 12.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Surface(onClick = onBack, shape = CircleShape, color = Color.White, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = Brand.Navy) }
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Brand.Navy, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** Chargement en cours. */
@Composable
fun Loading(text: String = "Chargement…") {
    Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(24.dp), color = Brand.Sun, strokeWidth = 3.dp)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Rien à afficher : dire pourquoi, et quoi faire. */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, tint: Color = Brand.SunText, background: Color = Brand.SunSoft, action: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconTile(icon, tint, background, 88.dp)
        Gap(20)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Brand.Navy, textAlign = TextAlign.Center)
        Gap(8)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Brand.Slate, textAlign = TextAlign.Center)
        Gap(24)
        action()
    }
}

/** Code à donner au livreur ou au chauffeur : quatre cases, lisibles à bout de bras. */
@Composable
fun CodeCard(title: String, code: String, text: String) {
    Card(color = Brand.Navy, spacing = 14.dp) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$title : ${code.toCharArray().joinToString(" ")}" },
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            code.forEach { c ->
                Box(Modifier.weight(1f).height(68.dp).background(Brand.Navy2, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                    Text(c.toString(), style = MaterialTheme.typography.displaySmall, color = Color.White)
                }
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
    }
}

/** Ligne à toucher, avec son icône (compte, aide, liens). */
@Composable
fun LinkRow(icon: ImageVector, text: String, detail: String? = null, tint: Color = Brand.Navy, background: Color = Brand.BlueSoft, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint, background, 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = if (tint == Brand.Stop) tint else Brand.Ink)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Slate) }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Brand.Slate)
    }
}

/** Initiale d'une personne dans un rond. */
@Composable
fun Avatar(name: String?, background: Color = Brand.Navy, size: Dp = 56.dp) {
    Box(Modifier.size(size).background(background, CircleShape), contentAlignment = Alignment.Center) {
        val initial = name?.trim()?.firstOrNull()?.uppercase()
        if (initial != null) Text(initial, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        else Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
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
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Navy, unfocusedBorderColor = Brand.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
        val below = error ?: hint
        if (below != null) {
            Text(below, style = MaterialTheme.typography.bodySmall, color = if (error != null) Brand.Stop else Brand.Slate, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
        }
    }
}

/** Titre de section, avec une icône quand il ouvre une carte. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = Brand.Navy) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = Brand.Navy)
    }
}

/** Ligne « libellé … montant » d'un détail de prix. Le montant ne se coupe jamais. */
@Composable
fun PriceLine(label: String, value: String, strong: Boolean = false) {
    val style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = style, color = if (strong) Brand.Navy else Brand.Slate, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Text(value, style = if (strong) MaterialTheme.typography.titleLarge else style.copy(fontWeight = FontWeight.Medium), color = Brand.Navy, maxLines = 1)
    }
}

/** Petite pastille ronde numérotée (étapes, points de la carte). */
@Composable
fun Dot(color: Color, size: Int = 14) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

@Composable
fun Gap(h: Int = 12) = Spacer(Modifier.height(h.dp))
