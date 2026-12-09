package com.nibrascode.araba.ui.sos

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.LiveDashboardLightLens
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.RealDashboardClusterHeroBanner
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.IncidentSeverity
import com.nibrascode.araba.core.model.RoadsideIncident
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.data.catalog.RoadsideCatalog
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun RoadsideSosScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  onOpenCameraLightScanner: () -> Unit = {},
  viewModel: RoadsideSosViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedLightId by remember { mutableStateOf(RoadsideCatalog.warningLights.first().id) }
  val listState = rememberLazyListState()
  var showAddIncidentDialog by remember { mutableStateOf(false) }

  val vehicle = uiState.activeVehicle

  if (showAddIncidentDialog && vehicle != null) {
    AddIncidentDialog(
      createTempCameraUri = viewModel::createTempIncidentPhotoUri,
      copyPhoto = viewModel::copyIncidentPhoto,
      onDismiss = { showAddIncidentDialog = false },
      onSave = { title, location, party, severity, notes, photos ->
        viewModel.saveIncident(vehicle.id, title, location, party, severity, notes, photos)
        showAddIncidentDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.sosIncidentSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.sosTitle,
        subtitle = vehicle?.displayTitle ?: strings.sosSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (selectedTab == 2 && vehicle != null) {
        FloatingActionButton(
          onClick = { showAddIncidentDialog = true },
          modifier = Modifier.testTag("sos_add_incident_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.sosAddIncidentBtn)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(strings.sosTabLights) },
          modifier = Modifier.testTag("sos_tab_lights"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text(strings.sosTabEmergency) },
          modifier = Modifier.testTag("sos_tab_emergency"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text(strings.sosTabIncidents) },
          modifier = Modifier.testTag("sos_tab_incidents"),
        )
      }

      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          when (selectedTab) {
            0 -> {
              item(key = "sos_cluster_hero") {
                RealDashboardClusterHeroBanner(
                  lights = RoadsideCatalog.warningLights,
                  selectedLightId = selectedLightId,
                  onSelectLight = { picked ->
                    selectedLightId = picked.id
                    val idx = RoadsideCatalog.warningLights.indexOfFirst { it.id == picked.id }
                    if (idx >= 0) {
                      scope.launch { listState.animateScrollToItem(idx + 2) }
                    }
                  },
                  title = strings.sosTabLights,
                  subtitle = strings.sosSubtitle,
                )
              }
              item(key = "sos_camera_diagnose_action") {
                Button(
                  onClick = onOpenCameraLightScanner,
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("sos_camera_diagnose_btn"),
                ) {
                  Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(8.dp))
                  Text(strings.scannerCameraDiagnoseBtn)
                }
              }
              itemsIndexed(RoadsideCatalog.warningLights, key = { _, it -> it.id }) { _, light ->
                val (containerColor, contentColor) = when (light.severity) {
                  WarningSeverity.CRITICAL_STOP ->
                    MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                  WarningSeverity.CAUTION_SERVICE ->
                    MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
                  WarningSeverity.INFO_ADVISORY ->
                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                }
                CarCareSurfaceCard {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    LiveDashboardLightLens(
                      lightId = light.id,
                      severity = light.severity,
                      flashing = true,
                      size = 56.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = strings.warningLightTitle(light.id),
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                          modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        StatusPill(
                          text = strings.warningSeverityLabel(light.severity),
                          containerColor = containerColor,
                          contentColor = contentColor,
                        )
                      }
                    }
                  }
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = strings.warningLightDesc(light.id),
                    style = MaterialTheme.typography.bodyMedium,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = "${strings.sosActionPrefix}: ${strings.warningLightAction(light.id)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            1 -> {
              item {
                SectionHeader(title = "${strings.sosNumbersTitle} (${strings.countryLabel(preferences.countryRegion)})")
              }
              items(RoadsideCatalog.emergencyContacts(preferences.countryRegion)) { contact ->
                CarCareSurfaceCard {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(text = contact.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                      Text(text = contact.number, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                      onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.number}"))
                        runCatching { context.startActivity(dialIntent) }
                      },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.size(6.dp))
                      Text(strings.sosDialBtn)
                    }
                  }
                }
              }

              item {
                SectionHeader(title = strings.sosInsuranceCardTitle)
              }
              if (uiState.insuranceDocs.isEmpty()) {
                item {
                  CarCareSurfaceCard {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                      Text(text = strings.sosNoInsuranceDoc, style = MaterialTheme.typography.bodyMedium)
                    }
                  }
                }
              } else {
                items(uiState.insuranceDocs, key = { it.id }) { doc ->
                  CarCareSurfaceCard {
                    Text(text = doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (doc.documentNumber.isNotBlank()) {
                      Text(text = "${strings.docNumberLabel}: ${doc.documentNumber}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (doc.issuer.isNotBlank()) {
                      Text(text = "${strings.docIssuerLabel}: ${doc.issuer}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    doc.expiryDateMillis?.let { exp ->
                      Text(
                        text = "${strings.docExpiryDateLabel}: ${FormattingUtils.formatDate(exp, preferences.language, preferences.numeralStyle)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
              }
            }

            2 -> {
              if (vehicle == null) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.ReportProblem,
                    title = strings.dashboardEmptyTitle,
                    description = strings.dashboardEmptyDesc,
                  )
                }
              } else if (uiState.incidents.isEmpty()) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.ReportProblem,
                    title = strings.sosTabIncidents,
                    description = strings.sosIncidentEmpty,
                    actionLabel = strings.sosAddIncidentBtn,
                    onAction = { showAddIncidentDialog = true },
                  )
                }
              } else {
                items(uiState.incidents, key = { it.id }) { incident ->
                  CarCareSurfaceCard {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(text = incident.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                          text = FormattingUtils.formatDate(incident.dateMillis, preferences.language, preferences.numeralStyle),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      StatusPill(
                        text = strings.incidentSeverityLabel(incident.severity),
                        containerColor = if (incident.severity == IncidentSeverity.SEVERE) {
                          MaterialTheme.colorScheme.errorContainer
                        } else {
                          MaterialTheme.semanticColors.attentionContainer
                        },
                        contentColor = if (incident.severity == IncidentSeverity.SEVERE) {
                          MaterialTheme.colorScheme.onErrorContainer
                        } else {
                          MaterialTheme.semanticColors.onAttentionContainer
                        },
                      )
                      IconButton(
                        onClick = { viewModel.deleteIncident(incident) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
                      }
                    }
                    if (incident.locationNote.isNotBlank()) {
                      Text(text = incident.locationNote, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (incident.otherPartyOrTow.isNotBlank()) {
                      Text(
                        text = "${strings.sosIncidentPartyLabel}: ${incident.otherPartyOrTow}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (incident.notes.isNotBlank()) {
                      Text(text = incident.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    if (incident.photoPaths.isNotEmpty()) {
                      Text(
                        text = "${strings.sosIncidentAttachPhoto}: ${incident.photoPaths.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
              }
            }
          }
          item { Spacer(modifier = Modifier.height(64.dp)) }
        }
      }
    }
  }
}

@Composable
private fun AddIncidentDialog(
  createTempCameraUri: () -> Uri,
  copyPhoto: suspend (Uri) -> String?,
  onDismiss: () -> Unit,
  onSave: (String, String, String, IncidentSeverity, String, List<String>) -> Unit,
) {
  val strings = LocalAppStrings.current
  val scope = rememberCoroutineScope()
  var title by remember { mutableStateOf("") }
  var locationNote by remember { mutableStateOf("") }
  var partyOrTow by remember { mutableStateOf("") }
  var severity by remember { mutableStateOf(IncidentSeverity.MINOR) }
  var notes by remember { mutableStateOf("") }
  val photoPaths = remember { mutableStateListOf<String>() }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        copyPhoto(uri)?.let { photoPaths += it }
      }
    }
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { ok ->
    val uri = pendingCameraUri
    if (ok && uri != null) {
      scope.launch {
        copyPhoto(uri)?.let { photoPaths += it }
      }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.sosAddIncidentBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.sosIncidentTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("sos_incident_title_input"),
        )
        CompactOutlinedPickerField(
          label = strings.sosTabIncidents,
          selectedValueText = strings.incidentSeverityLabel(severity),
          options = IncidentSeverity.entries.map { PickerOption(it, strings.incidentSeverityLabel(it)) },
          selectedValue = severity,
          onSelect = { severity = it },
        )
        OutlinedTextField(
          value = locationNote,
          onValueChange = { locationNote = it },
          label = { Text(strings.sosIncidentLocationLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = partyOrTow,
          onValueChange = { partyOrTow = it },
          label = { Text(strings.sosIncidentPartyLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.commonNotes) },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.scannerPickPhotoBtn, maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              val uri = createTempCameraUri()
              pendingCameraUri = uri
              cameraLauncher.launch(uri)
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.scannerCameraBtn, maxLines = 1)
          }
        }
        if (photoPaths.isNotEmpty()) {
          Text(
            text = "${strings.sosIncidentAttachPhoto}: ${photoPaths.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isNotBlank()) {
            onSave(title, locationNote, partyOrTow, severity, notes, photoPaths.toList())
          }
        },
        modifier = Modifier.testTag("sos_incident_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
