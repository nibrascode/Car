package com.nibrascode.araba.core.scanner

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class SmartScanOutput(
  val rawText: String,
  val barcodes: List<String>,
  val vinResult: ParsedVinResult?,
  val receiptResult: ParsedReceiptResult,
)

@Singleton
class SmartScannerManager @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  fun createTempCameraUri(prefix: String = "scan"): Uri {
    val dir = File(context.cacheDir, "scanner").apply { mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  suspend fun scanImageUri(uri: Uri): Result<SmartScanOutput> = withContext(Dispatchers.Default) {
    runCatching {
      val image = InputImage.fromFilePath(context, uri)
      val barcodes = detectBarcodes(image)
      val rawText = detectText(image)
      val vinResult = ReceiptAndVinParser.extractVin(barcodes, rawText)
      val receiptResult = ReceiptAndVinParser.parseReceiptText(rawText)
      SmartScanOutput(
        rawText = rawText,
        barcodes = barcodes,
        vinResult = vinResult,
        receiptResult = receiptResult,
      )
    }
  }

  private suspend fun detectText(image: InputImage): String = suspendCancellableCoroutine { cont ->
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    recognizer.process(image)
      .addOnSuccessListener { result ->
        recognizer.close()
        if (cont.isActive) cont.resume(result.text.orEmpty())
      }
      .addOnFailureListener {
        recognizer.close()
        if (cont.isActive) cont.resume("")
      }
  }

  private suspend fun detectBarcodes(image: InputImage): List<String> = suspendCancellableCoroutine { cont ->
    val scanner = BarcodeScanning.getClient()
    scanner.process(image)
      .addOnSuccessListener { barcodes ->
        scanner.close()
        if (cont.isActive) {
          cont.resume(barcodes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotEmpty() })
        }
      }
      .addOnFailureListener {
        scanner.close()
        if (cont.isActive) cont.resume(emptyList())
      }
  }
}
