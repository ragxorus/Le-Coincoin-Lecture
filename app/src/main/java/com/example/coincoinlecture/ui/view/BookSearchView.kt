package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.House

@Composable
fun BookSearchView(
    books: List<Book>,
    house: House,
    onOpenCategory: (roomId: String, categoryId: String) -> Unit,
    onBack: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }

    // seuls les tags réellement utilisés servent de filtre
    val usedTags = books.flatMap { it.tags }.distinctBy { it.lowercase() }
    val text = query.trim()
    val results = books.filter { book ->
        (book.title.contains(text, ignoreCase = true) || book.author.contains(text, ignoreCase = true)) &&
                (selected.isEmpty() || book.tags.any { tag -> selected.any { it.equals(tag, ignoreCase = true) } })
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            Text("Rechercher un livre", style = MaterialTheme.typography.titleLarge)
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Titre ou auteur") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TagChips(usedTags, selected) { selected = selected.toggle(it) }
        }

        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (results.isEmpty()) {
                item { Text("Aucun livre trouvé.") }
            }
            items(results, key = { it.id }) { book ->
                // étage, pièce et catégorie du livre (null = non rangé)
                val place = house.locate(book.categoryId)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardDefaults.shape)
                        .clickable(enabled = place != null) {
                            place?.let { (_, room, category) -> onOpenCategory(room.id, category.id) }
                        }
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BookCover(cover = book.cover, modifier = Modifier.size(width = 64.dp, height = 96.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(book.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                            Text("Auteur : ${book.author}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                if (place != null) "📍 ${place.first.name} › ${place.second.name} › ${place.third.name}"
                                else "📦 Non rangé",
                                style = MaterialTheme.typography.labelMedium
                            )
                            if (book.tags.isNotEmpty()) {
                                Text(book.tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}