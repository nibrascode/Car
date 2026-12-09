package com.nibrascode.araba.ui.passport

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.ResaleReadinessCalculator
import com.nibrascode.araba.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun ResalePassportScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: ResalePassportViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val createPdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportPdf(uri) { ok ->
        scope.launch {
          snackbarHostState.showSnackbar(if (ok) strings.passportExportSuccess else strings.passportExportFailed)
        }
      }
    }
  }

  val vehicle = uiState.vehicle

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.passportTitle,
        subtitle = vehicle?.displayTitle ?: strings.passportSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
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
      } else if (vehicle == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.DirectionsCar,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            CarCareSurfaceCard(modifier = Modifier.testTag("passport_readiness_card")) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = vehicle.displayTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                  Text(text = strings.passportSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                  text = "${uiState.readinessScore}%",
                  style = MaterialTheme.typography.titleLarge,
                  fontFamily = MonoFontFamily,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = strings.passportReadinessScoreLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(4.dp))
              LinearProgressIndicator(
                progress = { (uiState.readinessScore / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(7.dp),
              )
            }
          }

          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TelemetryMetricTile(
                label = strings.maintTabHistory,
                value = FormattingUtils.formatInt(uiState.maintenanceRecords.size, preferences.numeralStyle),
                icon = Icons.Default.VerifiedUser,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.repairTitle,
                value = FormattingUtils.formatInt(uiState.repairRecords.size, preferences.numeralStyle),
                icon = Icons.Default.VerifiedUser,
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.secondary,
              )
            }
          }

          item {
            SectionHeader(title = strings.passportTitle)
            Spacer(modifier = Modifier.height(8.dp))
            CarCareSurfaceCard {
              OptionToggleRow(
                label = strings.passportMaskIdsLabel,
                checked = uiState.options.maskPlateAndVin,
                onCheckedChange = { checked -> viewModel.updateOptions { it.copy(maskPlateAndVin = checked) } },
                testTag = "passport_mask_switch",
              )
              Spacer(modifier = Modifier.height(8.dp))
              OptionToggleRow(
                label = strings.passportIncludeCostsLabel,
                checked = uiState.options.includeFinancialCosts,
                onCheckedChange = { checked -> viewModel.updateOptions { it.copy(includeFinancialCosts = checked) } },
                testTag = "passport_costs_switch",
              )
              Spacer(modifier = Modifier.height(8.dp))
              OptionToggleRow(
                label = strings.passportIncludeWorkshopsLabel,
                checked = uiState.options.includeWorkshops,
                onCheckedChange = { checked -> viewModel.updateOptions { it.copy(includeWorkshops = checked) } },
                testTag = "passport_workshops_switch",
              )
            }
          }

          item {
            Button(
              onClick = {
                val safeName = vehicle.displayTitle.lowercase().replace(" ", "_")
                createPdfLauncher.launch("nibras_araba_passport_${safeName}.pdf")
              },
              enabled = !uiState.isExporting,
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("passport_export_pdf_btn"),
            ) {
              if (uiState.isExporting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
              } else {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.size(8.dp))
              Text(strings.passportExportBtn)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = {
                val summary = ResaleReadinessCalculator.buildShareableSummary(
                  vehicle = vehicle,
                  readinessScore = uiState.readinessScore,
                  health = uiState.health,
                  maintenanceCount = uiState.maintenanceRecords.size,
                  repairCount = uiState.repairRecords.size,
                  tireCount = uiState.tireRecords.size,
                  docCount = uiState.documents.size,
                  options = uiState.options,
                  strings = strings,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, vehicle.displayTitle)
                  putExtra(Intent.EXTRA_TEXT, summary)
                }
                runCatching {
                  context.startActivity(Intent.createChooser(shareIntent, strings.passportShareSummaryBtn))
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("passport_share_text_btn"),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(8.dp))
              Text(strings.passportShareSummaryBtn)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OptionToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
