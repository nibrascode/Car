package com.nibrascode.araba.core.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class StoredVaultFile(
  val filePath: String,
  val originalFileName: String,
  val mimeType: String,
  val encrypted: Boolean,
)

@Singleton
class PrivateDocumentVaultStorage @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val vaultDir: File
    get() = File(context.filesDir, "document_vault").apply { mkdirs() }

  private val previewDir: File
    get() = File(context.cacheDir, "vault_preview").apply { mkdirs() }

  suspend fun storeEncryptedFromUri(uri: Uri): StoredVaultFile? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri) ?: "application/octet-stream"
    val originalName = queryDisplayName(uri) ?: "document"
    val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null

    val key = getOrCreateDeviceKey()
    val encryptedBytes = if (key != null) {
      encryptBytes(rawBytes, key)
    } else {
      rawBytes
    }
    val dest = File(vaultDir, "doc_${UUID.randomUUID()}.vault")
    dest.writeBytes(encryptedBytes)
    StoredVaultFile(
      filePath = dest.absolutePath,
      originalFileName = originalName,
      mimeType = mimeType,
      encrypted = key != null,
    )
  }

  suspend fun decryptToBytes(filePath: String, encrypted: Boolean): ByteArray? = withContext(Dispatchers.IO) {
    val file = File(filePath)
    if (!file.exists()) return@withContext null
    val bytes = file.readBytes()
    if (!encrypted) return@withContext bytes
    val key = getOrCreateDeviceKey() ?: return@withContext null
    runCatching { decryptBytes(bytes, key) }.getOrNull()
  }

  suspend fun decryptToTempFile(filePath: String, encrypted: Boolean, suffix: String): File? = withContext(Dispatchers.IO) {
    val plain = decryptToBytes(filePath, encrypted) ?: return@withContext null
    val tmp = File(previewDir, "preview_${UUID.randomUUID()}$suffix")
    tmp.writeBytes(plain)
    tmp
  }

  suspend fun deleteVaultFile(filePath: String?) = withContext(Dispatchers.IO) {
    if (filePath.isNullOrBlank()) return@withContext
    runCatching {
      val file = File(filePath)
      if (file.exists() && file.absolutePath.startsWith(vaultDir.absolutePath)) {
        file.delete()
      }
    }
  }

  fun clearPreviewCache() {
    runCatching {
      previewDir.listFiles()?.forEach { it.delete() }
    }
  }

  private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
      }
    }.getOrNull()
  }

  private fun getOrCreateDeviceKey(): SecretKey? {
    return runCatching {
      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      val alias = "carcare_vault_aes_key"
      val existing = ks.getKey(alias, null) as? SecretKey
      if (existing != null) return@runCatching existing

      val spec = KeyGenParameterSpec.Builder(
        alias,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
      val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
      generator.init(spec)
      generator.generateKey()
    }.getOrElse {
      // Fallback for JVM unit-test/Robolectric environments without AndroidKeyStore
      val fallbackFile = File(context.noBackupFilesDir, ".vault_key")
      if (fallbackFile.exists()) {
        SecretKeySpec(fallbackFile.readBytes(), "AES")
      } else {
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        fallbackFile.writeBytes(raw)
        SecretKeySpec(raw, "AES")
      }
    }
  }

  private fun encryptBytes(plain: ByteArray, key: SecretKey): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plain)
    return byteArrayOf(iv.size.toByte()) + iv + ciphertext
  }

  private fun decryptBytes(payload: ByteArray, key: SecretKey): ByteArray {
    val ivLen = payload[0].toInt() and 0xFF
    val iv = payload.copyOfRange(1, 1 + ivLen)
    val ciphertext = payload.copyOfRange(1 + ivLen, payload.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
    return cipher.doFinal(ciphertext)
  }
}
