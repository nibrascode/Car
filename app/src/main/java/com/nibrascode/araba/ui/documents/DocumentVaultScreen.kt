package com.nibrascode.araba.ui.documents

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.CountryDocumentPresets
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.DocumentCategory
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun DocumentVaultScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: DocumentVaultViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showAddDialog by remember { mutableStateOf(false) }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = viewModel::onPickVaultFile,
  )

  val deviceCredentialLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == android.app.Activity.RESULT_OK) {
      viewModel.unlockVault()
    }
  }

  val vehicle = uiState.activeVehicle
  val locked = preferences.vaultLockEnabled && !uiState.isVaultUnlocked

  uiState.previewPayload?.let { preview ->
    AlertDialog(
      onDismissRequest = viewModel::closePreview,
      title = { Text(preview.title) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          preview.bitmaps.forEach { bmp ->
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = preview.title,
              contentScale = ContentScale.FillWidth,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = viewModel::closePreview) { Text(strings.back) }
      },
    )
  }

  if (showAddDialog && vehicle != null) {
    AddDocumentDialog(
      preferences = preferences,
      attachedFileName = uiState.pendingFile?.originalFileName,
      onPickFile = {
        filePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
      },
      onDismiss = {
        viewModel.clearPendingFile()
        showAddDialog = false
      },
      onSave = { cat, title, number, issuer, issueMillis, expiryMillis, notes ->
        viewModel.saveDocument(
          vehicleId = vehicle.id,
          category = cat,
          title = title,
          documentNumber = number,
          issuer = issuer,
          issueDateMillis = issueMillis,
          expiryDateMillis = expiryMillis,
          notes = notes,
        )
        showAddDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.docSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.docTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null && !locked) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("doc_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.docAddBtn)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else if (locked) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.Lock,
            title = strings.docVaultLockedTitle,
            description = strings.docVaultTitle,
            actionLabel = strings.docVaultUnlockBtn,
            onAction = {
              requestVaultUnlock(
                context = context,
                title = strings.docVaultTitle,
                onUnlocked = viewModel::unlockVault,
                onLaunchCredential = { intent -> deviceCredentialLauncher.launch(intent) },
              )
            },
          )
        }
      } else if (vehicle == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.Description,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        Column(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        ) {
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(strings.docSearchHint) },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            item {
              FilterChip(
                selected = uiState.selectedCategory == null,
                onClick = { viewModel.setCategory(null) },
                label = { Text(strings.commonFilterAll) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
            }
            items(DocumentCategory.entries) { cat ->
              FilterChip(
                selected = uiState.selectedCategory == cat,
                onClick = { viewModel.setCategory(cat) },
                label = { Text(strings.documentCategoryLabel(cat)) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
            }
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item {
              CarCareSurfaceCard {
                Text(
                  text = strings.documentComplianceDescription(preferences.countryRegion),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (uiState.documents.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.Default.Description,
                  title = strings.docVaultTitle,
                  description = strings.docEmpty,
                  actionLabel = strings.docAddBtn,
                  onAction = { showAddDialog = true },
                )
              }
            } else {
              items(uiState.documents, key = { it.id }) { doc ->
                DocumentCard(
                  doc = doc,
                  preferences = preferences,
                  onPreview = { viewModel.openPreview(doc) },
                  onDelete = { viewModel.deleteDocument(doc) },
                )
              }
            }
            item { Spacer(modifier = Modifier.height(64.dp)) }
          }
        }
      }
    }
  }
}

@Composable
private fun DocumentCard(
  doc: VehicleDocument,
  preferences: UserPreferences,
  onPreview: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val now = System.currentTimeMillis()
  val expiry = doc.expiryDateMillis
  val daysLeft = expiry?.let { TimeUnit.MILLISECONDS.toDays(it - now).toInt() }

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          text = strings.documentCategoryLabel(doc.category),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (daysLeft != null) {
        val (bg, fg, label) = when {
          daysLeft < 0 -> Triple(MaterialTheme.semanticColors.overdueContainer, MaterialTheme.semanticColors.onOverdueContainer, strings.healthStateOverdue)
          daysLeft <= 30 -> Triple(MaterialTheme.semanticColors.attentionContainer, MaterialTheme.semanticColors.onAttentionContainer, strings.reminderDaysRemaining.replace("{d}", daysLeft.toString()))
          else -> Triple(MaterialTheme.semanticColors.healthyContainer, MaterialTheme.semanticColors.onHealthyContainer, FormattingUtils.formatDate(expiry, preferences.language, preferences.numeralStyle))
        }
        StatusPill(text = label, containerColor = bg, contentColor = fg)
      }
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }
    if (doc.documentNumber.isNotBlank() || doc.issuer.isNotBlank()) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = listOf(doc.documentNumber, doc.issuer).filter { it.isNotBlank() }.joinToString(" • "),
        style = MaterialTheme.typography.bodySmall,
      )
    }
    if (doc.vaultFilePath != null) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (doc.isEncrypted) {
          StatusPill(
            text = strings.docEncryptedBadge,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Default.Lock,
          )
        }
        OutlinedButton(onClick = onPreview, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(strings.docPreviewBtn)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDocumentDialog(
  preferences: UserPreferences,
  attachedFileName: String?,
  onPickFile: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (DocumentCategory, String, String, String, Long?, Long?, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var category by remember { mutableStateOf(DocumentCategory.REGISTRATION) }
  var title by remember { mutableStateOf(CountryDocumentPresets.suggestedTitle(preferences.countryRegion, category, strings)) }
  var docNumber by remember { mutableStateOf("") }
  var issuer by remember { mutableStateOf("") }
  var expiryMillis by remember { mutableStateOf<Long?>(null) }
  var notes by remember { mutableStateOf("") }
  var showExpiryPicker by remember { mutableStateOf(false) }

  if (showExpiryPicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = expiryMillis)
    DatePickerDialog(
      onDismissRequest = { showExpiryPicker = false },
      confirmButton = {
        TextButton(onClick = {
          expiryMillis = state.selectedDateMillis
          showExpiryPicker = false
        }) { Text(strings.confirm) }
      },
      dismissButton = { TextButton(onClick = { showExpiryPicker = false }) { Text(strings.cancel) } },
    ) { DatePicker(state = state) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.docAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.expenseCategoryLabelShort,
          selectedValueText = strings.documentCategoryLabel(category),
          options = DocumentCategory.entries.map { PickerOption(it, strings.documentCategoryLabel(it)) },
          selectedValue = category,
          onSelect = { newCat ->
            category = newCat
            title = CountryDocumentPresets.suggestedTitle(preferences.countryRegion, newCat, strings)
          },
          fieldTestTag = "doc_category_picker",
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.docNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("doc_title_input"),
        )
        OutlinedTextField(
          value = docNumber,
          onValueChange = { docNumber = it },
          label = { Text(strings.docNumberLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = issuer,
          onValueChange = { issuer = it },
          label = { Text(strings.docIssuerLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
          onClick = { showExpiryPicker = true },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          val dateStr = expiryMillis?.let {
            FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)
          } ?: strings.regSelectDate
          Text("${strings.docExpiryDateLabel}: $dateStr")
        }
        OutlinedButton(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(attachedFileName ?: strings.docAttachPdfOrImage)
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.commonNotes) },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isNotBlank()) {
            onSave(category, title, docNumber, issuer, null, expiryMillis, notes)
          }
        },
        modifier = Modifier.testTag("doc_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}

private fun requestVaultUnlock(
  context: Context,
  title: String,
  onUnlocked: () -> Unit,
  onLaunchCredential: (android.content.Intent) -> Unit,
) {
  val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
  if (keyguard == null || !keyguard.isDeviceSecure) {
    onUnlocked()
    return
  }
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
    runCatching {
      val executor = ContextCompat.getMainExecutor(context)
      val builder = BiometricPrompt.Builder(context).setTitle(title)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        builder.setDeviceCredentialAllowed(true)
      }
      val prompt = builder.build()
      prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
            onUnlocked()
          }
        },
      )
      return
    }
  }
  @Suppress("DEPRECATION")
  val credIntent = keyguard.createConfirmDeviceCredentialIntent(title, null)
  if (credIntent != null) {
    onLaunchCredential(credIntent)
  } else {
    onUnlocked()
  }
}
