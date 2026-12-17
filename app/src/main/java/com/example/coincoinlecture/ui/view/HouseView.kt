package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.Floor
import com.example.coincoinlecture.model.GroupLoan
import com.example.coincoinlecture.model.House
import com.example.coincoinlecture.model.Room

private sealed interface HouseDialog {
    data object AddFloor : HouseDialog
    data class AddRoom(val floor: Floor) : HouseDialog
    data class RenameFloor(val floor: Floor) : HouseDialog
    data class DeleteFloor(val floor: Floor) : HouseDialog
}

// Onglet "Livres" : la maison en coupe (étages > pièces), la boîte "À ranger" et les emprunts.
@Composable
fun HouseView(
    books: List<Book>,
    house: House,
    borrowedLoans: List<GroupLoan>,
    loanToBook: (GroupLoan) -> Book?,
    onAddBook: () -> Unit,
    onSearch: () -> Unit,
    onOpenRoom: (roomId: String) -> Unit,
    onOpenUnplaced: () -> Unit,
    onAddFloor: (name: String) -> Unit,
    onRenameFloor: (floorId: String, name: String) -> Unit,
    onDeleteFloor: (floorId: String) -> Unit,
    onAddRoom: (floorId: String, name: String) -> Unit
) {
    var dialog by remember { mutableStateOf<HouseDialog?>(null) }
    // menu des boutons flottants (false = seul le bouton "..." est visible)
    var fabExpanded by remember { mutableStateOf(false) }

    val placedIds = remember(house) { house.allCategoryIds }
    // un livre est "non rangé" s'il n'a pas de catégorie, ou si sa catégorie a été supprimée
    val unplaced = remember(books, placedIds) {
        books.filter { b ->
            val c = b.categoryId
            c == null || c !in placedIds
        }
    }

    when (val d = dialog) {
        null -> Unit
        HouseDialog.AddFloor -> NameDialog(
            title = "Nouvel étage",
            label = "Nom (ex. Rez-de-chaussée)",
            onConfirm = { onAddFloor(it); dialog = null },
            onDismiss = { dialog = null }
        )
        is HouseDialog.AddRoom -> NameDialog(
            title = "Nouvelle pièce (${d.floor.name})",
            label = "Nom (ex. Salon)",
            onConfirm = { onAddRoom(d.floor.id, it); dialog = null },
            onDismiss = { dialog = null }
        )
        is HouseDialog.RenameFloor -> NameDialog(
            title = "Renommer l'étage",
            label = "Nom",
            initial = d.floor.name,
            onConfirm = { onRenameFloor(d.floor.id, it); dialog = null },
            onDismiss = { dialog = null }
        )
        is HouseDialog.DeleteFloor -> ConfirmDialog(
            title = "Supprimer « ${d.floor.name} » ?",
            message = "Les pièces et catégories de cet étage seront supprimées. " +
                    "Tes livres ne sont pas supprimés : ils redeviennent « à ranger ».",
            onConfirm = { onDeleteFloor(d.floor.id); dialog = null },
            onDismiss = { dialog = null }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Ma maison", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }

            if (house.isEmpty) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Construis ta maison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Ajoute un étage, puis des pièces et des catégories (rayons) pour ranger tes livres comme chez toi.")
                            Button(onClick = { dialog = HouseDialog.AddFloor }) {
                                Text("Créer mon premier étage")
                            }
                        }
                    }
                }
            } else {
                item {
                    HouseCutaway(
                        house = house,
                        books = books,
                        onOpenRoom = onOpenRoom,
                        onAddRoom = { dialog = HouseDialog.AddRoom(it) },
                        onRenameFloor = { dialog = HouseDialog.RenameFloor(it) },
                        onDeleteFloor = { dialog = HouseDialog.DeleteFloor(it) }
                    )
                }
                item {
                    OutlinedButton(onClick = { dialog = HouseDialog.AddFloor }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Ajouter un étage")
                    }
                }
            }

            // boîte des livres pas encore rangés
            item {
                Card(
                    onClick = onOpenUnplaced,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("📦 À ranger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (unplaced.isEmpty()) "Tout est rangé !"
                            else plural(unplaced.size, "livre n'a pas de place", "livres n'ont pas de place")
                        )
                        Spines(unplaced)
                    }
                }
            }

            // livres qu'on m'a prêtés
            if (borrowedLoans.isNotEmpty()) {
                item {
                    Text("Livres empruntés", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(borrowedLoans, key = { "loan-" + it.id }) { loan ->
                    val b: Book? = loanToBook(loan)
                    if (b != null) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BookCover(cover = b.cover, modifier = Modifier.size(width = 64.dp, height = 96.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(b.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                    Text("Auteur : ${b.author}", style = MaterialTheme.typography.labelLarge)
                                    Text("Prêté par : ${loan.ownerName}", style = MaterialTheme.typography.labelMedium)
                                    loan.startDate?.let { Text("Depuis le : $it", style = MaterialTheme.typography.labelMedium) }
                                    loan.endDate?.let { Text("À rendre avant le : $it", style = MaterialTheme.typography.labelMedium) }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (fabExpanded) {
                FloatingActionButton(onClick = onSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Rechercher")
                }
                FloatingActionButton(onClick = onAddBook) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter un livre")
                }
            }
            FloatingActionButton(onClick = { fabExpanded = !fabExpanded }) {
                Icon(
                    imageVector = if (fabExpanded) Icons.Default.Close else Icons.Default.MoreHoriz,
                    contentDescription = if (fabExpanded) "Fermer le menu" else "Ouvrir le menu"
                )
            }
        }
    }
}

// La maison vue en coupe : toit, étages empilés (le dernier ajouté est en haut), pièces côte à côte.
@Composable
private fun HouseCutaway(
    house: House,
    books: List<Book>,
    onOpenRoom: (String) -> Unit,
    onAddRoom: (Floor) -> Unit,
    onRenameFloor: (Floor) -> Unit,
    onDeleteFloor: (Floor) -> Unit
) {
    val roofColor = MaterialTheme.colorScheme.tertiary
    val wallColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // toit
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val roof = Path().apply {
                moveTo(0f, size.height)
                lineTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(roof, roofColor)
        }

        // murs
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(
                    4.dp,
                    wallColor,
                    RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                )
                .padding(8.dp)
        ) {
            house.floors.reversed().forEach { floor ->
                FloorBand(
                    floor = floor,
                    books = books,
                    onOpenRoom = onOpenRoom,
                    onAddRoom = { onAddRoom(floor) },
                    onRename = { onRenameFloor(floor) },
                    onDelete = { onDeleteFloor(floor) }
                )
            }
        }

        // jardin
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(Color(0xFF6B8F5A), RoundedCornerShape(5.dp))
        )
    }
}

@Composable
private fun FloorBand(
    floor: Floor,
    books: List<Book>,
    onOpenRoom: (String) -> Unit,
    onAddRoom: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                floor.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options de l'étage")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Ajouter une pièce") },
                        onClick = { menu = false; onAddRoom() }
                    )
                    DropdownMenuItem(
                        text = { Text("Renommer l'étage") },
                        onClick = { menu = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Supprimer l'étage") },
                        onClick = { menu = false; onDelete() }
                    )
                }
            }
        }

        if (floor.rooms.isEmpty()) {
            OutlinedButton(onClick = onAddRoom) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Ajouter une pièce")
            }
        }

        // deux pièces par ligne
        floor.rooms.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pair.forEach { room ->
                    RoomCell(
                        room = room,
                        books = books,
                        onClick = { onOpenRoom(room.id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        // le plancher
        HorizontalDivider(
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            thickness = 4.dp,
            color = WoodColor
        )
    }
}

@Composable
private fun RoomCell(
    room: Room,
    books: List<Book>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryIds = room.categories.map { it.id }.toSet()
    val roomBooks = books.filter { b ->
        val c = b.categoryId
        c != null && c in categoryIds
    }

    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                room.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (roomBooks.isEmpty()) "Vide" else plural(roomBooks.size, "livre", "livres"),
                style = MaterialTheme.typography.labelMedium
            )
            Spines(roomBooks)
        }
    }
}
