package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.House

// Saisie d'un nom (étage, pièce, catégorie), pour créer ou renommer.
@Composable
fun NameDialog(
    title: String,
    label: String,
    initial: String = "",
    confirmLabel: String = "OK",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text.trim()) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Supprimer",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

// Choix de l'endroit où ranger un livre : Étage > Pièce > Catégorie.
// On peut aussi créer une nouvelle catégorie directement dans une pièce.
@Composable
fun MoveBookDialog(
    book: Book,
    house: House,
    onMove: (categoryId: String?) -> Unit,
    onMoveToNew: (roomId: String, name: String) -> Unit,
    onDismiss: () -> Unit
) {
    // catégorie actuelle (ignorée si elle n'existe plus)
    var selected by remember { mutableStateOf(book.categoryId?.takeIf { it in house.allCategoryIds }) }
    // pièce dans laquelle on est en train de créer une nouvelle catégorie (null = aucune)
    var creatingIn by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }

    val hasRoom = house.floors.any { it.rooms.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ranger « ${book.title} »") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                ChoiceRow("📦 Non rangé (À ranger)", selected == null && creatingIn == null) {
                    selected = null
                    creatingIn = null
                }

                if (!hasRoom) {
                    Text(
                        "Il te faut au moins une pièce : crée-en une avec le menu ⋮ d'un étage, dans l'onglet Livres.",
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                house.floors.reversed().forEach { floor ->
                    floor.rooms.forEach { room ->
                        Text(
                            "${floor.name} › ${room.name}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        room.categories.forEach { category ->
                            ChoiceRow(category.name, selected == category.id && creatingIn == null) {
                                selected = category.id
                                creatingIn = null
                            }
                        }
                        if (creatingIn == room.id) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                label = { Text("Nom de la nouvelle catégorie") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            TextButton(onClick = {
                                creatingIn = room.id
                                newName = ""
                            }) {
                                Text("＋ Nouvelle catégorie")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val roomId = creatingIn
            TextButton(
                enabled = roomId == null || newName.isNotBlank(),
                onClick = {
                    if (roomId != null) onMoveToNew(roomId, newName.trim()) else onMove(selected)
                }
            ) { Text("Ranger") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
