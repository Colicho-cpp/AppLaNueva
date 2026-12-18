package com.tomas.lanueva.data.backup

import android.content.Context
import android.net.Uri
import com.tomas.lanueva.data.AppDatabase
import com.tomas.lanueva.data.photo.PhotoStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/**
 * Respaldo completo en un .zip: la base SQLite tal cual (se abre con cualquier herramienta de
 * datos, útil para el análisis futuro) y la carpeta de fotos.
 */
class BackupExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
) {
    suspend fun export(target: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            // Room escribe primero en un archivo aparte (WAL); esto lo vuelca a la base principal.
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
            val dbFile = context.getDatabasePath(AppDatabase.NAME)
            val photos = File(context.filesDir, PhotoStore.PHOTOS_DIR).listFiles().orEmpty()
            val output = context.contentResolver.openOutputStream(target) ?: error("No se pudo abrir el destino")
            ZipOutputStream(output.buffered()).use { zip ->
                zip.addFile(dbFile, AppDatabase.NAME)
                photos.forEach { zip.addFile(it, "${PhotoStore.PHOTOS_DIR}/${it.name}") }
            }
        }.isSuccess
    }

    private fun ZipOutputStream.addFile(file: File, name: String) {
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }
}
