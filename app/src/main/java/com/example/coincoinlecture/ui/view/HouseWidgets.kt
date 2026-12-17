package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book

// Couleur du bois (étagères, planchers)
internal val WoodColor = Color(0xFF8D6E63)

private val SpinePalette = listOf(
    Color(0xFFC0392B), Color(0xFF2E86C1), Color(0xFF27AE60), Color(0xFFD4AC0D),
    Color(0xFF8E44AD), Color(0xFFE67E22), Color(0xFF16A085)
)

// Petites tranches de livres colorées (couleur et taille dérivées du titre : toujours les mêmes).
@Composable
fun Spines(books: List<Book>, modifier: Modifier = Modifier, max: Int = 14) {
    if (books.isEmpty()) return
    Row(
        modifier = modifier.height(30.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        books.take(max).forEach { book ->
            val h = book.title.hashCode() and 0x7fffffff
            Box(
                modifier = Modifier
                    .width((5 + h % 4).dp)
                    .height((16 + (h / 7) % 12).dp)
                    .background(
                        SpinePalette[h % SpinePalette.size],
                        RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                    )
            )
        }
        if (books.size > max) {
            Text(
                "+${books.size - max}",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

fun plural(n: Int, one: String, many: String): String = if (n <= 1) "$n $one" else "$n $many"
