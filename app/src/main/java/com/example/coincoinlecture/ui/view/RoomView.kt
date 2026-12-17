package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.Category
import com.example.coincoinlecture.model.Floor
import com.example.coincoinlecture.model.Room

private sealed interface RoomDialog {
    data object RenameRoom : RoomDialog
    data object DeleteRoom : RoomDialog
    data object AddCategory : RoomDialog
    data class RenameCategory(val category: Category) : RoomDialog
    data class DeleteCategory(val category: Category) : RoomDialog
}

// Une pièce : ses catégories (rayons) et les livres rangés dedans.
@Composable
fun RoomView(
    floor: Floor?,
    room: Room?,
    books: List<Book>,
    actions: BookActions,
    onBack: () -> Unit,
    onRenameRoom: (String) -> Unit,
    onDeleteRoom: () -> Unit,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (categoryId: String, name: String) -> Unit,
    onDeleteCategory: (categoryId: String) -> Unit,
    focusCategoryId: String? = null          // catégorie à montrer (arrivée depuis la recherche)
) {
    // la pièce a été supprimée (ou n'existe pas)
    if (room == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Pièce introuvable", onBack = onBack)
            Text("Cette pièce n'existe plus.", modifier = Modifier.padding(16.dp))
        }
        return
    }

    var dialog by remember { mutableStateOf<RoomDialog?>(null) }
    var menu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    // on ne défile qu'une fois : en revenant sur la page, la position est conservée
    var alreadyScrolled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(focusCategoryId) {
        val position = room.categories.indexOfFirst { it.id == focusCategoryId }
        if (position >= 0 && !alreadyScrolled) {
            alreadyScrolled = true
            // chaque catégorie occupe son en-tête + ses livres (ou le message "étagère vide")
            val index = room.categories.take(position).sumOf { category ->
                1 + maxOf(1, books.count { it.categoryId == category.id })
            }
            listState.animateScrollToItem(index)
        }
    }

    when (val d = dialog) {
        null -> Unit
        RoomDialog.RenameRoom -> NameDialog(
            title = "Renommer la pièce",
            label = "Nom",
            initial = room.name,
            onConfirm = { onRenameRoom(it); dialog = null },
            onDismiss = { dialog = null }
        )
        RoomDialog.DeleteRoom -> ConfirmDialog(
            title = "Supprimer « ${room.name} » ?",
            message = "Les catégories de cette pièce seront supprimées. " +
                    "Tes livres ne sont pas supprimés : ils redeviennent « à ranger ».",
            onConfirm = { dialog = null; onDeleteRoom() },
            onDismiss = { dialog = null }
        )
        RoomDialog.AddCategory -> NameDialog(
            title = "Nouvelle catégorie",
            label = "Nom (ex. Romans, BD, Cuisine)",
            onConfirm = { onAddCategory(it); dialog = null },
            onDismiss = { dialog = null }
        )
        is RoomDialog.RenameCategory -> NameDialog(
            title = "Renommer la catégorie",
            label = "Nom",
            initial = d.category.name,
            onConfirm = { onRenameCategory(d.category.id, it); dialog = null },
            onDismiss = { dialog = null }
        )
        is RoomDialog.DeleteCategory -> ConfirmDialog(
            title = "Supprimer « ${d.category.name} » ?",
            message = "Tes livres ne sont pas supprimés : ils redeviennent « à ranger ».",
            onConfirm = { onDeleteCategory(d.category.id); dialog = null },
            onDismiss = { dialog = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = room.name,
            subtitle = floor?.name,
            onBack = onBack,
            actions = {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Options de la pièce")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Renommer la pièce") },
                            onClick = { menu = false; dialog = RoomDialog.RenameRoom }
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer la pièce") },
                            onClick = { menu = false; dialog = RoomDialog.DeleteRoom }
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (room.categories.isEmpty()) {
                item {
                    Text("Cette pièce n'a pas encore de catégorie. Crée-en une (ex. « Romans ») pour y ranger des livres.")
                }
            }

            room.categories.forEach { category ->
                val shelfBooks = books.filter { it.categoryId == category.id }

                item(key = "cat-" + category.id) {
                    CategoryHeader(
                        category = category,
                        books = shelfBooks,
                        highlighted = category.id == focusCategoryId,
                        onRename = { dialog = RoomDialog.RenameCategory(category) },
                        onDelete = { dialog = RoomDialog.DeleteCategory(category) }
                    )
                }
                if (shelfBooks.isEmpty()) {
                    item(key = "empty-" + category.id) {
                        Text(
                            "Étagère vide : utilise « Ranger » sur un livre pour le placer ici.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                items(shelfBooks, key = { "book-" + it.id }) { book ->
                    BookCard(book = book, actions = actions)
                }
            }

            item {
                OutlinedButton(onClick = { dialog = RoomDialog.AddCategory }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Ajouter une catégorie")
                }
            }
        }
    }
}

// En-tête d'une catégorie : son nom, ses petites tranches de livres et la planche de l'étagère.
@Composable
private fun CategoryHeader(
    category: Category,
    books: List<Book>,
    highlighted: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (highlighted) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = if (highlighted) 8.dp else 0.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (books.isEmpty()) "Aucun livre" else plural(books.size, "livre", "livres"),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options de la catégorie")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Renommer") },
                        onClick = { menu = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Supprimer") },
                        onClick = { menu = false; onDelete() }
                    )
                }
            }
        }
        Spines(books, modifier = Modifier.padding(start = 4.dp))
        HorizontalDivider(thickness = 5.dp, color = WoodColor)
    }
}