package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.coincoinlecture.model.Group
import com.example.coincoinlecture.model.GroupLoan
import com.example.coincoinlecture.model.House
import com.example.coincoinlecture.model.Member

// Tout ce dont une carte de livre a besoin pour agir (prêter, ranger, supprimer...).
class BookActions(
    val groups: List<Group>,
    val currentUid: String,
    val house: House,
    val onLend: (book: Book, groupId: String, member: Member, maxDays: Int?) -> Unit,
    val onLendToUser: (bookId: String) -> Unit,
    val onReturn: (bookId: String) -> Unit,
    val onDelete: (bookId: String) -> Unit,
    val onMove: (bookId: String, categoryId: String?) -> Unit,
    val onMoveToNewCategory: (bookId: String, roomId: String, name: String) -> Unit,
    val onUpdateTags: (bookId: String, tags: List<String>) -> Unit,
    val availableTags: List<String>,
    val bookToLoan: (Book) -> GroupLoan?
)

@Composable
fun BookCard(
    book: Book,
    actions: BookActions,
    modifier: Modifier = Modifier
) {
    var showLend by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val loan: GroupLoan? = actions.bookToLoan(book)
    val place = actions.house.locate(book.categoryId)

    if (showLend) {
        LendDialog(
            book = book,
            groups = actions.groups,
            currentUid = actions.currentUid,
            onConfirm = { groupId, member, maxDays ->
                actions.onLend(book, groupId, member, maxDays)
                showLend = false
            },
            onDismiss = { showLend = false }
        )
    }

    if (showMove) {
        MoveBookDialog(
            book = book,
            house = actions.house,
            onMove = { categoryId ->
                actions.onMove(book.id, categoryId)
                showMove = false
            },
            onMoveToNew = { roomId, name ->
                actions.onMoveToNewCategory(book.id, roomId, name)
                showMove = false
            },
            onDismiss = { showMove = false }
        )
    }

    if (showTags) {
        EditTagsDialog(
            book = book,
            available = actions.availableTags,
            onConfirm = { tags ->
                actions.onUpdateTags(book.id, tags)
                showTags = false
            },
            onDismiss = { showTags = false }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Supprimer ce livre ?",
            message = "« ${book.title} » sera retiré de ta bibliothèque.",
            onConfirm = {
                actions.onDelete(book.id)
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false }
        )
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        BookCover(cover = book.cover, modifier = Modifier.size(width = 64.dp, height = 96.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(book.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text("Auteur : ${book.author}", style = MaterialTheme.typography.labelLarge)
            if (book.tags.isNotEmpty()) {
                Text(book.tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
            }
            Text(
                if (place != null) "📍 ${place.first.name} › ${place.second.name} › ${place.third.name}"
                else "📦 Non rangé",
                style = MaterialTheme.typography.labelMedium
            )

            if (loan != null) {
                Text("Prêté à : ${loan.borrowerName}", style = MaterialTheme.typography.labelMedium)
                loan.startDate?.let {
                    Text("Depuis le : $it", style = MaterialTheme.typography.labelMedium)
                }
                loan.maxDays?.let {
                    Text("Durée max : $it jours", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loan != null) {
                    Button(onClick = { actions.onReturn(book.id) }) { Text("Récupérer") }
                } else {
                    Button(onClick = { showLend = true }) { Text("Prêter") }
                }
                OutlinedButton(onClick = { showMove = true }) { Text("Ranger") }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Plus d'actions")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (loan == null) {
                            DropdownMenuItem(
                                text = { Text("Prêter à un compte") },
                                onClick = {
                                    showMenu = false
                                    actions.onLendToUser(book.id)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Modifier les tags") },
                            onClick = {
                                showMenu = false
                                showTags = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer") },
                            onClick = {
                                showMenu = false
                                confirmDelete = true
                            }
                        )
                    }
                }
            }
        }
        }
    }
}
