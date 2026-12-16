package com.example.coincoinlecture.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max

// Couvertures de livres : l'image est réduite, encodée en JPEG puis en base64 (texte)
// et stockée directement dans le livre (champ "cover").
object CoverImage {

    // Taille maximale (en pixels) du plus grand côté
    private const val MAX_SIDE = 300

    // Qualité JPEG (0 à 100)
    private const val QUALITY = 75

    // Image choisie dans la galerie du téléphone -> texte base64 (null si illisible)
    fun fromUri(context: Context, uri: Uri): String? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return fromBytes(bytes)
    }

    // Octets d'une image (jpg, png...) -> texte base64 réduit (null si illisible)
    fun fromBytes(bytes: ByteArray): String? {
        // On lit d'abord uniquement la taille, pour ne pas charger une photo de 12 Mpx en mémoire
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        // Réduction (jamais d'agrandissement) + rotation éventuelle
        val ratio = MAX_SIDE.toFloat() / max(decoded.width, decoded.height)
        val matrix = Matrix()
        if (ratio < 1f) matrix.postScale(ratio, ratio)
        matrix.postRotate(rotationOf(bytes).toFloat())
        val resized = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        // JPEG ne gère pas la transparence : on dessine l'image sur un fond blanc
        val flat = Bitmap.createBitmap(resized.width, resized.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(resized, 0f, 0f, null)

        val out = ByteArrayOutputStream()
        flat.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    // Texte base64 -> Bitmap affichable (null si invalide)
    fun toBitmap(cover: String): Bitmap? {
        return try {
            val bytes = Base64.decode(cover, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    // Les photos prises au téléphone portent leur orientation dans les données EXIF
    private fun rotationOf(bytes: ByteArray): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return 0

        return try {
            when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: Exception) {
            0
        }
    }
}