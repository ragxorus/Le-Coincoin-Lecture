package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.data.CoverImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Affiche la première de couverture d'un livre (image en base64), ou une icône si le livre n'en a pas
@Composable
fun BookCover(cover: String?, modifier: Modifier = Modifier) {
    // Le décodage se fait hors du thread principal
    val bitmap by produceState<ImageBitmap?>(null, cover) { value = if (cover.isNullOrBlank()) null else withContext(Dispatchers.Default) { CoverImage.toBitmap(cover)?.asImageBitmap() } }

    Box(modifier = modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val image = bitmap

        if (image != null) {
            Image(bitmap = image, contentDescription = "Couverture", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Default.Book, contentDescription = null)
        }
    }
}