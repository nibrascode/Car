package com.nibrascode.araba.ui.fuel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelTrendPoint
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun FuelScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: FuelViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showAddDialog by remember { mutableStateOf(false) }

  val vehicle = uiState.activeVehicle

  LaunchedEffect(uiState.scannedReceipt, vehicle?.id) {
    if (uiState.scannedReceipt != null && vehicle != null) {
      showAddDialog = true
    }
  }

  if (showAddDialog && vehicle != null) {
    AddFuelLogDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      preferences = preferences,
      isScanning = uiState.isScanningReceipt,
      scannedReceipt = uiState.scannedReceipt,
      createTempReceiptUri = viewModel::createTempReceiptUri,
      onScanReceiptUri = viewModel::scanReceiptUri,
      onConsumeScan = viewModel::clearScannedReceipt,
      onDismiss = {
        viewModel.clearScannedReceipt()
        showAddDialog = false
      },
      onSave = { odoKm, liters, ppl, total, station, fullTank, notes ->
        viewModel.addFuelLog(
          vehicleId = vehicle.id,
          dateMillis = System.currentTimeMillis(),
          odometerKm = odoKm,
          liters = liters,
          pricePerLiter = ppl,
          totalAmount = total,
          station = station,
          isFullTank = fullTank,
          notes = notes,
        )
        viewModel.clearScannedReceipt()
        showAddDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.fuelSavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.fuelTitle,
        subtitle = vehicle?.displayTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (vehicle != null) {
        FloatingActionButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.testTag("fuel_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.fuelAddLogBtn)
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
      } else if (vehicle == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.LocalGasStation,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        val summary = uiState.analytics
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TelemetryMetricTile(
                label = strings.fuelAvgL100Label,
                value = summary.averageLitersPer100Km?.let {
                  "${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} L"
                } ?: "—",
                icon = Icons.Default.LocalGasStation,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.fuelAvgKmLLabel,
                value = summary.averageKmPerLiter?.let {
                  "${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} ${strings.unitKm}/L"
                } ?: "—",
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.secondary,
              )
            }
          }

          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TelemetryMetricTile(
                label = strings.fuelMonthlySpendLabel,
                value = FormattingUtils.formatCurrency(
                  summary.monthlyCost,
                  preferences.defaultCurrency,
                  preferences.language,
                  preferences.numeralStyle,
                ),
                icon = Icons.Default.LocalGasStation,
                modifier = Modifier.weight(1f),
              )
              TelemetryMetricTile(
                label = strings.fuelEstimatedRangeLabel,
                value = summary.estimatedRemainingRangeKm?.let {
                  FormattingUtils.formatDistance(it, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
                } ?: "—",
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f),
                accentColor = MaterialTheme.colorScheme.secondary,
              )
            }
          }

          if (summary.costPerKm != null || summary.latestLitersPer100Km != null) {
            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryMetricTile(
                  label = strings.fuelCostPerKmLabel,
                  value = summary.costPerKm?.let {
                    FormattingUtils.formatCurrency(it, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
                  } ?: "—",
                  icon = Icons.Default.LocalGasStation,
                  modifier = Modifier.weight(1f),
                )
                TelemetryMetricTile(
                  label = strings.fuelLatestFillLabel,
                  value = summary.latestLitersPer100Km?.let {
                    "${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)} L"
                  } ?: "—",
                  icon = Icons.Default.Speed,
                  modifier = Modifier.weight(1f),
                  accentColor = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }

          summary.consumptionSpikePercent?.let { delta ->
            if (delta >= 12.0 || delta <= -8.0) {
              item {
                val isSpike = delta >= 12.0
                val roundedDelta = kotlin.math.round(kotlin.math.abs(delta)).toInt()
                CarCareSurfaceCard {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isSpike) MaterialTheme.semanticColors.attention else MaterialTheme.semanticColors.healthy,
                      )
                      Text(
                        text = if (isSpike) strings.fuelAnomalySpikeAlert else strings.fuelEconomyImprovedBadge,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                    StatusPill(
                      text = if (isSpike) "+$roundedDelta%" else "-$roundedDelta%",
                      containerColor = if (isSpike) MaterialTheme.semanticColors.attentionContainer else MaterialTheme.semanticColors.healthyContainer,
                      contentColor = if (isSpike) MaterialTheme.semanticColors.onAttentionContainer else MaterialTheme.semanticColors.onHealthyContainer,
                    )
                  }
                }
              }
            }
          }

          if (!summary.hasConsistentData) {
            item {
              CarCareSurfaceCard {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Text(
                    text = strings.fuelInsufficientDataNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          if (summary.hasOdometerInconsistency) {
            item {
              CarCareSurfaceCard {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.semanticColors.attention)
                  Text(
                    text = strings.fuelInconsistencyNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.semanticColors.attention,
                  )
                }
              }
            }
          }

          if (summary.trendPoints.size >= 2) {
            item {
              SectionHeader(title = strings.fuelTrendTitle)
              Spacer(modifier = Modifier.height(8.dp))
              FuelTrendChartCard(points = summary.trendPoints)
            }
          }

          if (uiState.logs.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.LocalGasStation,
                title = strings.fuelTitle,
                description = strings.fuelEmptyLogs,
                actionLabel = strings.fuelAddLogBtn,
                onAction = { showAddDialog = true },
              )
            }
          } else {
            items(uiState.logs, key = { it.id }) { log ->
              FuelLogCard(
                log = log,
                preferences = preferences,
                onDelete = { viewModel.deleteFuelLog(log.id) },
              )
            }
          }
          item { Spacer(modifier = Modifier.height(64.dp)) }
        }
      }
    }
  }
}

@Composable
private fun FuelTrendChartCard(points: List<FuelTrendPoint>) {
  val lineColor = MaterialTheme.colorScheme.primary
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  CarCareSurfaceCard {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(140.dp),
    ) {
      val maxVal = (points.maxOfOrNull { it.litersPer100Km } ?: 15.0).coerceAtLeast(1.0)
      val minVal = (points.minOfOrNull { it.litersPer100Km } ?: 0.0).coerceAtLeast(0.0)
      val span = (maxVal - minVal).coerceAtLeast(1.0)
      val pad = 16f
      val w = size.width - pad * 2
      val h = size.height - pad * 2

      drawLine(gridColor, Offset(pad, pad), Offset(size.width - pad, pad), strokeWidth = 1f)
      drawLine(gridColor, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), strokeWidth = 1f)

      val path = Path()
      points.forEachIndexed { idx, p ->
        val x = pad + (idx.toFloat() / (points.size - 1).coerceAtLeast(1)) * w
        val normY = ((p.litersPer100Km - minVal) / span).toFloat()
        val y = size.height - pad - normY * h
        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
      }
      drawPath(path = path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
  }
}

@Composable
private fun FuelLogCard(
  log: FuelLog,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dateStr = FormattingUtils.formatDate(log.dateMillis, preferences.language, preferences.numeralStyle)
  val odoStr = FormattingUtils.formatDistance(log.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
  val litersStr = "${FormattingUtils.formatDecimal(log.liters, 2, preferences.numeralStyle)} L"
  val totalStr = FormattingUtils.formatCurrency(log.totalAmount, log.currency, preferences.language, preferences.numeralStyle)

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = "$litersStr • $totalStr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          text = "$dateStr • $odoStr",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = if (log.isFullTank) strings.fuelFullTankLabel else strings.fuelPartialRefillLabel,
        containerColor = if (log.isFullTank) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (log.isFullTank) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
      }
    }
    if (log.station.isNotBlank() || log.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      val extra = listOf(log.station, log.notes).filter { it.isNotBlank() }.joinToString(" • ")
      Text(text = extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun AddFuelLogDialog(
  currentOdometerKm: Int,
  preferences: UserPreferences,
  isScanning: Boolean,
  scannedReceipt: com.nibrascode.araba.core.scanner.ParsedReceiptResult?,
  createTempReceiptUri: () -> Uri,
  onScanReceiptUri: (Uri) -> Unit,
  onConsumeScan: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (Int, Double, Double, Double, String, Boolean, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var odometerInput by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }
  var litersInput by remember { mutableStateOf("") }
  var pricePerLiterInput by remember { mutableStateOf("") }
  var totalInput by remember { mutableStateOf("") }
  var station by remember { mutableStateOf("") }
  var isFullTank by remember { mutableStateOf(true) }
  var notes by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

  val galleryScannerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri -> if (uri != null) onScanReceiptUri(uri) }

  val cameraScannerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { ok ->
    val uri = pendingPhotoUri
    if (ok && uri != null) onScanReceiptUri(uri)
  }

  LaunchedEffect(scannedReceipt) {
    if (scannedReceipt != null) {
      scannedReceipt.liters?.let { litersInput = String.format(Locale.US, "%.2f", it) }
      scannedReceipt.pricePerLiter?.let { pricePerLiterInput = String.format(Locale.US, "%.3f", it) }
      scannedReceipt.totalAmount?.let { totalInput = String.format(Locale.US, "%.2f", it) }
      scannedReceipt.odometerKm?.let {
        odometerInput = FormattingUtils.kmToDisplayValue(it, preferences.distanceUnit).toString()
      }
      scannedReceipt.stationHint?.let { if (station.isBlank()) station = it }
      onConsumeScan()
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.fuelAddLogBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              galleryScannerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            enabled = !isScanning,
            modifier = Modifier.weight(1f).testTag("fuel_scan_receipt_btn"),
          ) {
            if (isScanning) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp))
            } else {
              Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.scannerPickPhotoBtn, maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              val uri = createTempReceiptUri()
              pendingPhotoUri = uri
              cameraScannerLauncher.launch(uri)
            },
            enabled = !isScanning,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.scannerCameraBtn, maxLines = 1)
          }
        }
        OutlinedTextField(
          value = odometerInput,
          onValueChange = { if (it.all(Char::isDigit)) odometerInput = it },
          label = { Text(strings.dashboardCurrentOdometer) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fuel_odometer_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = litersInput,
            onValueChange = {
              if (it.isEmpty() || it.matches(Regex("^\\d{0,6}(\\.\\d{0,2})?$"))) {
                litersInput = it
                val l = it.toDoubleOrNull()
                val p = pricePerLiterInput.toDoubleOrNull()
                if (l != null && p != null && l > 0) {
                  totalInput = String.format(Locale.US, "%.2f", l * p)
                }
              }
            },
            label = { Text(strings.fuelLitersLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("fuel_liters_input"),
          )
          OutlinedTextField(
            value = pricePerLiterInput,
            onValueChange = {
              if (it.isEmpty() || it.matches(Regex("^\\d{0,6}(\\.\\d{0,3})?$"))) {
                pricePerLiterInput = it
                val l = litersInput.toDoubleOrNull()
                val p = it.toDoubleOrNull()
                if (l != null && p != null && l > 0) {
                  totalInput = String.format(Locale.US, "%.2f", l * p)
                }
              }
            },
            label = { Text(strings.fuelPricePerLiterLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = totalInput,
          onValueChange = {
            if (it.isEmpty() || it.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) {
              totalInput = it
            }
          },
          label = { Text("${strings.fuelTotalAmountLabel} (${preferences.defaultCurrency.code})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("fuel_total_input"),
        )
        OutlinedTextField(
          value = station,
          onValueChange = { station = it },
          label = { Text(strings.fuelStationLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = strings.fuelFullTankLabel, style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isFullTank, onCheckedChange = { isFullTank = it })
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.commonNotes) },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
          Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val odoVal = odometerInput.toIntOrNull()
          val liters = litersInput.toDoubleOrNull()
          val total = totalInput.toDoubleOrNull()
          if (odoVal == null || odoVal < 0 || liters == null || liters <= 0.0 || total == null || total <= 0.0) {
            errorMsg = strings.fuelInvalidInputErr
          } else {
            val ppl = pricePerLiterInput.toDoubleOrNull() ?: (total / liters)
            val odoKm = FormattingUtils.displayValueToKm(odoVal, preferences.distanceUnit)
            onSave(odoKm, liters, ppl, total, station, isFullTank, notes)
          }
        },
        modifier = Modifier.testTag("fuel_save_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
