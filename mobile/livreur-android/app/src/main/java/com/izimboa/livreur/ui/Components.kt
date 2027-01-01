package com.izimboa.livreur.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** Bouton principal, pleine largeur : utilisable avec un gant, au soleil. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Brand.Sun,
    contentColor: Color = Brand.Navy,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        // Désactivé : gris franc, pour ne pas ressembler à un bouton orange un peu pâle. En attente : la couleur reste.
        colors = ButtonDefaults.buttonColors(
            containerColor = color, contentColor = contentColor,
            disabledContainerColor = if (loading) color else Brand.Line, disabledContentColor = if (loading) contentColor else Brand.Slate,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(28.dp), color = contentColor, strokeWidth = 3.dp)
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** Action secondaire : contour fin, ou fond translucide sur le bleu nuit. */
@Composable
fun SecondaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Brand.Navy, enabled: Boolean = true, icon: ImageVector? = null,
) {
    val onDark = color == Color.White
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        border = BorderStroke(1.5.dp, if (onDark) Color.White.copy(alpha = 0.35f) else color.copy(alpha = if (enabled) 0.3f else 0.15f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color, containerColor = if (onDark) Color.Transparent else Color.White,
            disabledContentColor = color.copy(alpha = 0.5f)),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Gros bouton rond avec libellé dessous (Appeler, WhatsApp, Itinéraire). */
@Composable
fun RoundAction(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier, contentColor: Color = Color.White, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = onClick,
            modifier = Modifier.size(68.dp),
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = contentColor),
        ) { Icon(icon, contentDescription = label, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Ink, textAlign = TextAlign.Center)
    }
}

/** Carte : fond blanc et bord fin (une ombre disparaît en plein soleil, un bord non). */
@Composable
fun Card(modifier: Modifier = Modifier, color: Color = Color.White, onClick: (() -> Unit)? = null, spacing: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier.fillMaxWidth().clip(shape).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = shape, color = color, border = if (color == Color.White) BorderStroke(1.dp, Brand.Line) else null,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(spacing)) { content() }
    }
}

@Composable
fun Pill(text: String, background: Color, color: Color, dot: Boolean = false) {
    Row(Modifier.background(background, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Icône dans un carré arrondi teinté : le repère visuel de chaque ligne et de chaque carte. */
@Composable
fun IconTile(icon: ImageVector, tint: Color = Brand.Navy, background: Color = Brand.BlueSoft, size: Dp = 48.dp) {
    Box(Modifier.size(size).background(background, RoundedCornerShape(size * 0.32f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.54f))
    }
}

/** Un arrêt d'un trajet. */
data class RouteStop(val label: String, val address: String, val detail: String? = null, val color: Color)

/** Départ et arrivée reliés par un trait, comme sur une carte. */
@Composable
fun RouteLine(stops: List<RouteStop>, onDark: Boolean = false) {
    val strong = if (onDark) Color.White else Brand.Ink
    val soft = if (onDark) Color.White.copy(alpha = 0.75f) else Brand.Slate
    Column {
        stops.forEachIndexed { i, s ->
            val last = i == stops.lastIndex
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(Modifier.width(18.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.size(16.dp).background(s.color.copy(alpha = if (onDark) 0.35f else 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(10.dp).background(s.color, if (last && stops.size > 1) RoundedCornerShape(2.dp) else CircleShape))
                    }
                    if (!last) Box(Modifier.padding(top = 3.dp).width(2.dp).weight(1f).background(if (onDark) Color.White.copy(alpha = 0.25f) else Brand.Line))
                }
                Column(Modifier.padding(start = 12.dp, bottom = if (last) 0.dp else 16.dp)) {
                    Text(s.label, style = MaterialTheme.typography.labelMedium, color = soft)
                    Text(s.address, style = MaterialTheme.typography.titleMedium, color = strong)
                    if (!s.detail.isNullOrBlank()) Text(s.detail, style = MaterialTheme.typography.bodyMedium, color = soft)
                }
            }
        }
    }
}

/** Bandeau d'information ou d'erreur, bien visible. */
@Composable
fun Banner(text: String, error: Boolean = true, onClose: (() -> Unit)? = null) {
    val tint = if (error) Brand.Stop else Brand.Go
    Row(
        Modifier.fillMaxWidth().background(if (error) Brand.StopSoft else Brand.GoSoft, RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = if (onClose != null) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (error) Icons.Rounded.Error else Icons.Rounded.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = tint,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 14.dp))
        if (onClose != null) IconButton(onClose) { Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = tint) }
    }
}

/** Barre d'action du bas : toujours visible, séparée du contenu qui défile. */
@Composable
fun BottomBar(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** Heure, réseau et batterie lisibles : icônes claires sur fond foncé, foncées sur fond clair. */
@Composable
fun SystemBars(darkTop: Boolean, darkBottom: Boolean = darkTop) {
    val view = LocalView.current
    SideEffect {
        val window = view.context.activity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTop
            isAppearanceLightNavigationBars = !darkBottom
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
