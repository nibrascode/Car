package com.nibrascode.araba.core.storage

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrivateImageStorage @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val photosDir: File
    get() = File(context.filesDir, "vehicle_photos").apply {
      if (!exists()) mkdirs()
    }

  suspend fun copyFromUri(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
      val fileName = "vehicle_${UUID.randomUUID()}.jpg"
      val destFile = File(photosDir, fileName)
      context.contentResolver.openInputStream(sourceUri)?.use { input ->
        destFile.outputStream().use { output ->
          input.copyTo(output)
        }
      } ?: return@withContext null
      destFile.absolutePath
    }.getOrNull()
  }

  suspend fun deleteIfInternal(path: String?) = withContext(Dispatchers.IO) {
    if (path.isNullOrBlank()) return@withContext
    runCatching {
      val file = File(path)
      val base = photosDir.canonicalPath
      if (file.exists() && file.canonicalPath.startsWith(base)) {
        file.delete()
      }
    }
  }
}
