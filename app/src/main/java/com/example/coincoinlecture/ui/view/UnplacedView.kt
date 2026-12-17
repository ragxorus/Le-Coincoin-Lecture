package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book

// Les livres qui n'ont pas (ou plus) de place dans la maison.
@Composable
fun UnplacedView(
    books: List<Book>,
    actions: BookActions,
    onBack: () -> Unit
) {
    val placedIds = remember(actions.house) { actions.house.allCategoryIds }
    val unplaced = books.filter { b ->
        val c = b.categoryId
        c == null || c !in placedIds
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "📦 À ranger",
            subtitle = plural(unplaced.size, "livre", "livres"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (unplaced.isEmpty()) {
                item { Text("Tous tes livres sont rangés.", modifier = Modifier.padding(8.dp)) }
            }
            items(unplaced, key = { it.id }) { book ->
                BookCard(book = book, actions = actions)
            }
        }
    }
}
