package com.example.coincoinlecture.ui.view

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.data.CoverImage
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.GoogleBookInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BookFormView(
    newBook: (Book) -> Unit,
    onAdd: () -> Unit,
    searchBookInfo: suspend (String) -> GoogleBookInfo?,
    initialIsbn: String? = null,
    onBack: () -> Unit,
    onScanIsbn: () -> Unit,
    availableTags: List<String>
) {
    var isbn by rememberSaveable(initialIsbn) {
        mutableStateOf(initialIsbn.orEmpty())
    }
    var title by rememberSaveable(initialIsbn) {
        mutableStateOf("") }
    var author by rememberSaveable(initialIsbn) { mutableStateOf("")
    }
    var isSearching by rememberSaveable(initialIsbn) {
        mutableStateOf(false)
    }
    var lookupMessage by rememberSaveable(initialIsbn) {
        mutableStateOf<String?>(null)
    }

    // Couverture du livre : image réduite et encodée en base64 (voir CoverImage), null = aucune
    var cover by rememberSaveable(initialIsbn) { mutableStateOf<String?>(null) }

    var tags by rememberSaveable { mutableStateOf(listOf<String>()) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Sélecteur d'image du téléphone (aucune permission nécessaire)
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) { CoverImage.fromUri(context, uri) }

                if (picked != null) cover = picked else lookupMessage = "Impossible de lire cette image."
            }
        }
    }

    // Recherche automatique lorsque le formulaire reçoit un ISBN scanné
    LaunchedEffect(initialIsbn) {
        val scannedIsbn = initialIsbn?.trim().orEmpty()

        if (scannedIsbn.isNotEmpty()) {
            isbn = scannedIsbn
            isSearching = true
            lookupMessage = null

            try {
                val info = searchBookInfo(scannedIsbn)

                if (info != null) {
                    info.title?.let { title = it }
                    info.author?.let { author = it }

                    // On ne remplace pas une image que l'utilisateur aurait déjà choisie pendant la recherche
                    info.cover?.let { if (cover == null) cover = it }

                    if (info.title == null && info.author == null) {
                        lookupMessage = "Aucune information trouvée."
                    }
                } else {
                    lookupMessage = "Livre introuvable. Tu peux remplir les champs manuellement."
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lookupMessage = "Erreur lors de la recherche. Remplis les champs manuellement."
            } finally {
                isSearching = false
            }
        }
    }

    // Seuls le titre et l'auteur sont obligatoires : l'ISBN et la couverture sont facultatifs
    val canSubmit = !isSearching && title.isNotBlank() && author.isNotBlank()

    val submit = {
        newBook(Book("", isbn.trim(), title.trim(), author.trim(), cover = cover.orEmpty(), tags = tags))
        onAdd()
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {

        // En-tête : retour + titre
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            Text(text = "Ajouter un livre", style = MaterialTheme.typography.titleLarge)
        }

        // Contenu défilant (le bouton Valider reste visible en bas)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {

            // Départ facultatif avec l'ISBN : scan ou saisie, puis remplissage automatique
            FilledTonalButton(onClick = onScanIsbn, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text("Ajouter avec l'ISBN (scan ou saisie)")
            }

            Text(text = "Facultatif : remplit le titre, l'auteur et la couverture.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(text = "ou remplis à la main", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

            // Couverture : aperçu à gauche, boutons à droite
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BookCover(cover = cover, modifier = Modifier.size(width = 100.dp, height = 150.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) { Text(if (cover == null) "Choisir une image" else "Changer l'image") }

                    if (cover != null) {
                        TextButton(onClick = { cover = null }, modifier = Modifier.fillMaxWidth()) { Text("Retirer l'image") }
                    }
                }
            }

            // Le champ ISBN n'apparaît que si le formulaire vient du scanner (ISBN déjà connu)
            if (!initialIsbn.isNullOrBlank()) {
                OutlinedTextField(value = isbn, onValueChange = { isbn = it }, label = { Text("ISBN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre") }, modifier = Modifier.fillMaxWidth())

            OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Auteur") }, modifier = Modifier.fillMaxWidth())

            TagSelector(available = availableTags, selected = tags, onChange = { tags = it })

            if (isSearching) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Recherche du livre...")
                }
            }

            lookupMessage?.let {
                Text(it)
            }
        }

        Button(onClick = submit, enabled = canSubmit, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Valider") }
    }
}