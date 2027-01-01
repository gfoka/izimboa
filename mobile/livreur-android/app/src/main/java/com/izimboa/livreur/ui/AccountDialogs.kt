package com.izimboa.livreur.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Étapes du menu « Mon compte ». */
enum class AccountStep { MENU, CONFIRM, DELETING, NOTICE }

/** Menu du compte, puis question avant la suppression, puis résultat ([notice]). */
@Composable
fun AccountDialogs(
    step: AccountStep, title: String, notice: String?,
    onPrivacy: () -> Unit, onLogout: () -> Unit, onAskDelete: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit,
) {
    when (step) {
        AccountStep.MENU -> AlertDialog(
            onDismissRequest = onDismiss, containerColor = Color.White,
            title = { Title(title.ifBlank { "Mon compte" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Choice("Confidentialité", Brand.Navy, onPrivacy)
                    Choice("Se déconnecter", Brand.Navy, onLogout)
                    Choice("Supprimer mon compte et mes données", Brand.Stop, onAskDelete)
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer", color = Brand.Navy) } },
        )
        AccountStep.CONFIRM -> AlertDialog(
            onDismissRequest = onDismiss, containerColor = Color.White,
            title = { Title("Supprimer votre compte ?") },
            text = {
                Body("Votre nom, votre numéro, vos documents, vos photos et vos positions sont effacés tout de suite. C'est définitif.\n\n" +
                    "Seuls les montants et les dates des courses passées sont gardés pour la comptabilité, sans votre nom.")
            },
            confirmButton = { TextButton(onClick = onDelete) { Text("Supprimer définitivement", color = Brand.Stop) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", color = Brand.Navy) } },
        )
        AccountStep.DELETING -> AlertDialog(
            onDismissRequest = {}, containerColor = Color.White, title = { Title("Suppression en cours…") },
            text = { Body("Gardez l'application ouverte.") }, confirmButton = {},
        )
        AccountStep.NOTICE -> AlertDialog(
            onDismissRequest = onDismiss, containerColor = Color.White, title = { Title("Votre compte") },
            text = { Body(notice.orEmpty()) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("D'accord", color = Brand.Navy) } },
        )
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, color = Brand.Navy)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink)

@Composable
private fun Choice(text: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.fillMaxWidth())
    }
}
