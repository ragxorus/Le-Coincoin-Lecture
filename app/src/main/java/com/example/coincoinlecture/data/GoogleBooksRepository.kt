package com.example.coincoinlecture.data

import android.util.Log
import com.example.coincoinlecture.model.GoogleBookInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GoogleBooksRepository(
    private val apiKey: String
) {

    suspend fun searchByIsbn(rawIsbn: String): GoogleBookInfo? =
        withContext(Dispatchers.IO) {

            val isbn = normalizeIsbn(rawIsbn)

            if (isbn.length != 10 && isbn.length != 13) {
                return@withContext null
            }

            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val query = URLEncoder.encode("isbn:$isbn", "UTF-8")

            // 1. Recherche du livre par ISBN
            val searchUrl = URL(
                "https://www.googleapis.com/books/v1/volumes" +
                        "?q=$query&maxResults=10&key=$encodedKey"
            )

            val searchJson = requestJson(searchUrl)
                ?: return@withContext null

            val items = searchJson.optJSONArray("items")
                ?: return@withContext null

            // Recherche d'une fiche contenant exactement notre ISBN
            var volumeId: String? = null

            for (i in 0 until items.length()) {

                val item = items.optJSONObject(i) ?: continue

                val volumeInfo = item.optJSONObject("volumeInfo")
                    ?: continue

                val identifiers = volumeInfo.optJSONArray("industryIdentifiers")

                val matchesIsbn = identifiers?.let { ids ->
                    (0 until ids.length()).any { index ->
                        val identifier = ids.optJSONObject(index)
                            ?.optString("identifier")
                            .orEmpty()

                        normalizeIsbn(identifier) == isbn
                    }
                } ?: false

                if (matchesIsbn) {
                    volumeId = item.optString("id")
                        .takeIf { it.isNotBlank() && it != "null" }

                    if (volumeId != null) break
                }
            }

            val id = volumeId
                ?: return@withContext null

            Log.d("GoogleBooks", "Fiche trouvée : $id")

            // 2. Récupération complète de la fiche par son identifiant
            val detailsUrl = URL(
                "https://www.googleapis.com/books/v1/volumes/" +
                        "${URLEncoder.encode(id, "UTF-8")}?key=$encodedKey"
            )

            val detailsJson = requestJson(detailsUrl)
                ?: return@withContext null

            val volumeInfo = detailsJson.optJSONObject("volumeInfo")
                ?: return@withContext null

            // 3. Extraction du titre
            val title = volumeInfo.optString("title")
                .takeIf { it.isNotBlank() && it != "null" }

            // 4. Extraction des auteurs
            val authorsArray = volumeInfo.optJSONArray("authors")

            val author = authorsArray?.let { authors ->
                (0 until authors.length())
                    .mapNotNull { index ->
                        authors.optString(index)
                            .takeIf { it.isNotBlank() && it != "null" }
                    }
                    .joinToString(", ")
                    .takeIf { it.isNotBlank() }
            }

            // 5. Première de couverture (téléchargée, réduite et encodée en texte)
            val coverUrl = extractCoverUrl(volumeInfo)
            val cover = coverUrl?.let { downloadCover(it) }

            Log.d("GoogleBooks", "Titre final : $title")
            Log.d("GoogleBooks", "Auteur final : $author")
            Log.d("GoogleBooks", "Couverture : $coverUrl (récupérée : ${cover != null})")

            if (title == null && author == null) {
                null
            } else {
                GoogleBookInfo(title = title, author = author, cover = cover)
            }
        }

    // Effectue une requête HTTP et retourne le JSON reçu
    private fun requestJson(url: URL): JSONObject? {

        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            if (connection.responseCode !in 200..299) {
                Log.e(
                    "GoogleBooks",
                    "Erreur HTTP : ${connection.responseCode}"
                )
                return null
            }

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            return JSONObject(response)

        } finally {
            connection.disconnect()
        }
    }

    // Choisit la meilleure image disponible dans "imageLinks" (la fiche détaillée en contient plusieurs tailles)
    private fun extractCoverUrl(volumeInfo: JSONObject): String? {
        val links = volumeInfo.optJSONObject("imageLinks") ?: return null
        val url = listOf("small", "medium", "thumbnail", "smallThumbnail").firstNotNullOfOrNull { links.stringOrNull(it) } ?: return null
        // Google renvoie du http (bloqué par Android) et ajoute un effet de page cornée (edge=curl)
        return url.replace("http://", "https://").replace("&edge=curl", "")
    }

    // Télécharge l'image de couverture, ne fait jamais échouer la recherche si ça rate
    private fun downloadCover(url: String): String? {
        return try {
            val bytes = requestBytes(URL(url)) ?: return null
            CoverImage.fromBytes(bytes)
        } catch (e: Exception) {
            Log.e("GoogleBooks", "Erreur couverture", e)
            null
        }
    }

    // Effectue une requête HTTP et retourne les octets reçus (image)
    private fun requestBytes(url: URL): ByteArray? {
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            if (connection.responseCode !in 200..299) {
                Log.e("GoogleBooks", "Erreur HTTP couverture : ${connection.responseCode}")
                return null
            }

            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.stringOrNull(name: String): String? = optString(name).takeIf { it.isNotBlank() && it != "null" }

    private fun normalizeIsbn(value: String): String {
        return value
            .filter { it.isDigit() || it == 'X' || it == 'x' }
            .uppercase()
    }
}