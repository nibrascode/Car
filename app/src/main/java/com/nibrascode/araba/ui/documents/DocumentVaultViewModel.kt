package com.nibrascode.araba.ui.documents

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.storage.PrivateDocumentVaultStorage
import com.nibrascode.araba.core.storage.StoredVaultFile
import com.nibrascode.araba.data.repository.DocumentRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class PreviewPayload(
  val title: String,
  val isPdf: Boolean,
  val bitmaps: List<Bitmap>,
)

data class DocumentVaultUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val documents: List<VehicleDocument> = emptyList(),
  val selectedCategory: DocumentCategory? = null,
  val searchQuery: String = "",
  val pendingFile: StoredVaultFile? = null,
  val previewPayload: PreviewPayload? = null,
  val isVaultUnlocked: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DocumentVaultViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val documentRepository: DocumentRepository,
  private val vaultStorage: PrivateDocumentVaultStorage,
) : ViewModel() {

  private val selectedCategoryFlow = MutableStateFlow<DocumentCategory?>(null)
  private val searchQueryFlow = MutableStateFlow("")
  private val pendingFileFlow = MutableStateFlow<StoredVaultFile?>(null)
  private val previewPayloadFlow = MutableStateFlow<PreviewPayload?>(null)
  private val vaultUnlockedFlow = MutableStateFlow(false)

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val docsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else documentRepository.observeForVehicle(v.id)
  }

  private val filterStateFlow = combine(
    selectedCategoryFlow,
    searchQueryFlow,
    pendingFileFlow,
    previewPayloadFlow,
    vaultUnlockedFlow,
  ) { cat, query, pending, preview, unlocked ->
    FilterHolder(cat, query, pending, preview, unlocked)
  }

  val uiState: StateFlow<DocumentVaultUiState> = combine(
    activeVehicleFlow,
    docsFlow,
    filterStateFlow,
  ) { vehicle, docs, filters ->
    val query = filters.query.trim().lowercase()
    val filtered = docs.filter { doc ->
      val catMatch = filters.category == null || doc.category == filters.category
      val queryMatch = query.isEmpty() ||
        doc.title.lowercase().contains(query) ||
        doc.documentNumber.lowercase().contains(query) ||
        doc.issuer.lowercase().contains(query)
      catMatch && queryMatch
    }
    DocumentVaultUiState(
      isLoading = false,
      activeVehicle = vehicle,
      documents = filtered,
      selectedCategory = filters.category,
      searchQuery = filters.query,
      pendingFile = filters.pendingFile,
      previewPayload = filters.previewPayload,
      isVaultUnlocked = filters.unlocked,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = DocumentVaultUiState(isLoading = true),
  )

  fun setCategory(category: DocumentCategory?) {
    selectedCategoryFlow.value = category
  }

  fun setSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun unlockVault() {
    vaultUnlockedFlow.value = true
  }

  fun onPickVaultFile(uri: Uri?) {
    if (uri == null) return
    viewModelScope.launch {
      pendingFileFlow.value = vaultStorage.storeEncryptedFromUri(uri)
    }
  }

  fun clearPendingFile() {
    pendingFileFlow.value = null
  }

  fun saveDocument(
    vehicleId: Long,
    category: DocumentCategory,
    title: String,
    documentNumber: String,
    issuer: String,
    issueDateMillis: Long?,
    expiryDateMillis: Long?,
    notes: String,
  ) {
    viewModelScope.launch {
      val file = pendingFileFlow.value
      documentRepository.saveDocument(
        VehicleDocument(
          vehicleId = vehicleId,
          category = category,
          title = title,
          documentNumber = documentNumber,
          issuer = issuer,
          issueDateMillis = issueDateMillis,
          expiryDateMillis = expiryDateMillis,
          vaultFilePath = file?.filePath,
          mimeType = file?.mimeType,
          originalFileName = file?.originalFileName,
          isEncrypted = file?.encrypted ?: false,
          notes = notes,
        ),
      )
      pendingFileFlow.value = null
    }
  }

  fun openPreview(doc: VehicleDocument) {
    val path = doc.vaultFilePath ?: return
    viewModelScope.launch {
      val isPdf = doc.mimeType?.contains("pdf", ignoreCase = true) == true ||
        doc.originalFileName?.endsWith(".pdf", ignoreCase = true) == true
      val bitmaps = withContext(Dispatchers.IO) {
        if (isPdf) {
          val temp = vaultStorage.decryptToTempFile(path, doc.isEncrypted, ".pdf") ?: return@withContext emptyList()
          renderPdfPages(temp)
        } else {
          val bytes = vaultStorage.decryptToBytes(path, doc.isEncrypted) ?: return@withContext emptyList()
          listOfNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        }
      }
      if (bitmaps.isNotEmpty()) {
        previewPayloadFlow.value = PreviewPayload(doc.title, isPdf, bitmaps)
      }
    }
  }

  fun closePreview() {
    previewPayloadFlow.value = null
    vaultStorage.clearPreviewCache()
  }

  fun deleteDocument(doc: VehicleDocument) {
    viewModelScope.launch {
      documentRepository.deleteDocument(doc)
    }
  }

  private fun renderPdfPages(file: java.io.File): List<Bitmap> {
    return runCatching {
      val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          val pageCount = renderer.pageCount.coerceAtMost(8)
          (0 until pageCount).map { idx ->
            renderer.openPage(idx).use { page ->
              val bmp = Bitmap.createBitmap(
                (page.width * 1.5f).toInt().coerceAtLeast(1),
                (page.height * 1.5f).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
              )
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              bmp
            }
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  private data class FilterHolder(
    val category: DocumentCategory?,
    val query: String,
    val pendingFile: StoredVaultFile?,
    val previewPayload: PreviewPayload?,
    val unlocked: Boolean,
  )
}
