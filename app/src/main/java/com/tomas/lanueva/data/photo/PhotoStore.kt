package com.tomas.lanueva.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * Fotos de productos y categorías. Se guardan recortadas en cuadrado y achicadas en
 * filesDir/photos; en la base solo va el nombre del archivo.
 */
@Singleton
class PhotoStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
    private val cache = LruCache<String, Bitmap>(CACHE_SIZE)

    /** Archivo temporal donde la app de cámara deja la foto, y su Uri para pasárselo. */
    fun newCameraUri(): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(cameraDir, "captura.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Copia la imagen elegida (galería o cámara) como foto cuadrada de [SIZE] px. ImageDecoder ya
     * respeta la rotación que guarda la cámara. Devuelve el nombre del archivo, o null si falla.
     */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val shortSide = min(info.size.width, info.size.height)
                val scale = SIZE.toFloat() / shortSide
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(SIZE),
                        (info.size.height * scale).toInt().coerceAtLeast(SIZE),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val side = min(decoded.width, decoded.height)
            val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
            val name = "${UUID.randomUUID()}.jpg"
            File(dir, name).outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            name
        }.getOrNull()
    }

    suspend fun load(name: String): Bitmap? {
        cache.get(name)?.let { return it }
        return withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(File(dir, name).path)?.also { cache.put(name, it) }
        }
    }

    fun delete(name: String) {
        cache.remove(name)
        File(dir, name).delete()
    }

    companion object {
        const val PHOTOS_DIR = "photos"
        private const val SIZE = 384
        private const val JPEG_QUALITY = 85
        private const val CACHE_SIZE = 200
    }
}
