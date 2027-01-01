package com.izimboa.livreur.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.izimboa.livreur.R

/** Couleurs Izimboa (docs/07-identite-visuelle.md), contrastes forts pour la lecture en plein soleil. */
object Brand {
    val Navy = Color(0xFF0B2545)
    val Navy2 = Color(0xFF16365F)      // cartes posées sur le bleu nuit
    val Sun = Color(0xFFF28C28)        // fonds et icônes ; jamais de texte orange sur blanc (illisible au soleil)
    val SunSoft = Color(0xFFFFF1E0)
    val SunText = Color(0xFF9A4A00)    // le même orange, assez foncé pour du texte sur fond clair
    val Cloud = Color(0xFFF4F6F9)
    val Line = Color(0xFFE1E7EF)
    val Slate = Color(0xFF4A5A70)
    val Ink = Color(0xFF14243A)
    val Go = Color(0xFF0E7C45)         // « Accepter », « En ligne »
    val GoOnDark = Color(0xFF14944F)   // le même vert, plus lumineux sur le bleu nuit
    val GoSoft = Color(0xFFE4F5EB)
    val Stop = Color(0xFFB42318)
    val StopSoft = Color(0xFFFDECEA)
    val StopOnDark = Color(0xFFFF7A6B) // alerte sur le bleu nuit
    val WhatsApp = Color(0xFF0F8043)
    val BlueSoft = Color(0xFFE8F0FB)
}

private val colors = lightColorScheme(
    primary = Brand.Navy,
    onPrimary = Color.White,
    primaryContainer = Brand.BlueSoft,
    onPrimaryContainer = Brand.Navy,
    secondary = Brand.Sun,
    onSecondary = Brand.Navy,
    secondaryContainer = Brand.SunSoft,
    onSecondaryContainer = Brand.Navy,
    background = Brand.Cloud,
    onBackground = Brand.Ink,
    surface = Color.White,
    onSurface = Brand.Ink,
    surfaceVariant = Brand.Cloud,
    onSurfaceVariant = Brand.Slate,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Brand.Cloud,
    outline = Color(0xFF8A96A8),
    outlineVariant = Brand.Line,
    error = Brand.Stop,
)

/** Outfit : titres, montants et boutons. Inter : textes. Embarquées, réduites aux caractères latins. */
val Outfit = FontFamily(
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold),
)
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun title(size: Int, line: Int, weight: FontWeight = FontWeight.Bold, spacing: Double = -0.1) =
    TextStyle(fontFamily = Outfit, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)

private val type = Typography(
    displayLarge = title(58, 62, FontWeight.ExtraBold, -0.5),
    displayMedium = title(38, 43, FontWeight.ExtraBold, -0.4),
    displaySmall = title(34, 40, FontWeight.ExtraBold, -0.5),
    headlineLarge = title(30, 36, spacing = 0.0),
    headlineMedium = title(25, 31),
    headlineSmall = title(22, 28, spacing = 0.0),
    titleLarge = title(21, 27, spacing = 0.0),
    titleMedium = title(18, 24, FontWeight.SemiBold, 0.0),
    titleSmall = title(16, 21, FontWeight.SemiBold, 0.0),
    bodyLarge = text(17, 25),
    bodyMedium = text(16, 22),
    bodySmall = text(14, 19),
    labelLarge = title(20, 25, FontWeight.Bold, 0.1),
    labelMedium = text(14, 19, FontWeight.SemiBold),
    labelSmall = text(13, 17, FontWeight.SemiBold),
)

@Composable
fun IzimboaTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, typography = type, content = content)
