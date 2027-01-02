package com.izimboa.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.izimboa.app.data.Api
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Photos envoyées (voiture, carte grise, pièce d'identité) : réduites (1600 px, JPEG) avant l'envoi, jamais gardées. */
object Photos {

    private const val MAX_SIDE = 1600

    private fun temp(context: Context) =
        File(File(context.cacheDir, "photos").apply { mkdirs() }, "photo-${System.currentTimeMillis()}.jpg")

    /** Fichier temporaire où l'appareil photo écrit la photo. */
    fun newCapture(context: Context): Pair<File, Uri> {
        val file = temp(context)
        return file to FileProvider.getUriForFile(context, context.packageName + ".photos", file)
    }

    /** Photo choisie dans la galerie. */
    suspend fun fromGallery(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        val file = temp(context)
        runCatching { context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } } }
        shrink(file)
    }

    /** Réduit la photo, la remet droite et efface le fichier temporaire. */
    suspend fun shrink(file: File): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val raw = decode(MAX_SIDE) { BitmapFactory.decodeFile(file.path, it) } ?: return@withContext null
            val rotation = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(raw.width, raw.height))
            val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
            val bmp = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out); out.toByteArray() }
        } catch (e: Exception) {
            null
        } finally {
            file.delete()
        }
    }

    /** Lit une image en la réduisant d'emblée : une photo entière remplirait la mémoire d'un petit téléphone. */
    fun decode(maxSide: Int, read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSide || bounds.outHeight / (sample * 2) >= maxSide) sample *= 2
        return read(BitmapFactory.Options().apply { inSampleSize = sample })
    }

    val cache = LruCache<String, ImageBitmap>(24)
}

/** Photo d'une voiture du catalogue, ou un dessin en attendant. */
@Composable
fun CarPhoto(api: Api, id: String, hasPhoto: Boolean, name: String, modifier: Modifier = Modifier) =
    PublicPhoto(api, "/v1/rentals/vehicles/$id/photo".takeIf { hasPhoto }, name, Icons.Rounded.DirectionsCar, Services.Ride, Color(0xFFDFE9FF), 84.dp, modifier)

/** Photo publique lue à [path] dans l'API ; sans photo, l'icône du service. */
@Composable
fun PublicPhoto(api: Api, path: String?, name: String, icon: ImageVector, tint: Color, background: Color, iconSize: Dp, modifier: Modifier = Modifier) {
    var image by remember(path) { mutableStateOf(path?.let { Photos.cache.get(it) }) }
    LaunchedEffect(path) {
        if (image != null || path == null) return@LaunchedEffect
        val bytes = api.photo(path) ?: return@LaunchedEffect
        image = withContext(Dispatchers.Default) {
            Photos.decode(900) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }?.asImageBitmap()
        }?.also { Photos.cache.put(path, it) }
    }
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        val img = image
        if (img != null) Image(img, contentDescription = name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.55f), modifier = Modifier.size(iconSize))
    }
}
