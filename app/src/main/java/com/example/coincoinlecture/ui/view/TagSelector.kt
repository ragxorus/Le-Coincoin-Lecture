package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book

// Tags proposés d'office ; les tags créés sont ceux déjà portés par les livres
private val DefaultTags = listOf("SF", "Policier", "Romance", "Fantasy", "Horreur", "Historique", "BD")

fun allTags(books: List<Book>): List<String> =
    (DefaultTags + books.flatMap { it.tags }).distinctBy { it.lowercase() }

fun List<String>.toggle(tag: String): List<String> = if (tag in this) this - tag else this + tag

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagChips(tags: List<String>, selected: List<String>, onToggle: (String) -> Unit) {
    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { tag ->
            FilterChip(selected = tag in selected, onClick = { onToggle(tag) }, label = { Text(tag) })
        }
    }
}

@Composable
fun TagSelector(available: List<String>, selected: List<String>, onChange: (List<String>) -> Unit) {
    var newTag by rememberSaveable { mutableStateOf("") }
    val tags = (available + selected).distinctBy { it.lowercase() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Tags", style = MaterialTheme.typography.labelLarge)
        TagChips(tags, selected) { onChange(selected.toggle(it)) }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = newTag, onValueChange = { newTag = it }, label = { Text("Nouveau tag") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(enabled = newTag.isNotBlank(), onClick = {
                val typed = newTag.trim()
                // évite les doublons du type "sf" / "SF"
                val tag = tags.firstOrNull { it.equals(typed, ignoreCase = true) } ?: typed
                if (tag !in selected) onChange(selected + tag)
                newTag = ""
            }) { Text("Créer") }
        }
    }
}

@Composable
fun EditTagsDialog(book: Book, available: List<String>, onConfirm: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var selected by remember(book.id) { mutableStateOf(book.tags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(book.title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                TagSelector(available, selected) { selected = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}