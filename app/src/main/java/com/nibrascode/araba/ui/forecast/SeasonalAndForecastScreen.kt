package com.nibrascode.araba.ui.forecast

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.nibrascode.araba.core.model.PrepSeason
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.OwnershipForecastCalculator
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeasonalAndForecastScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: SeasonalAndForecastViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedSeason by remember { mutableStateOf(PrepSeason.SUMMER) }

  val checkedMap = remember { mutableStateMapOf<String, Boolean>() }
  val keysForSeason = remember(selectedSeason) {
    if (selectedSeason == PrepSeason.SUMMER) OwnershipForecastCalculator.summerKeys else OwnershipForecastCalculator.winterKeys
  }

  LaunchedEffect(selectedSeason, uiState.seasonalRecords, uiState.activeVehicle?.id) {
    val existing = uiState.seasonalRecords.firstOrNull {
      it.season == selectedSeason && it.seasonYear == uiState.currentYear
    }
    checkedMap.clear()
    keysForSeason.forEach { key ->
      checkedMap[key] = existing?.checkedKeys?.contains(key) == true
    }
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.forecastTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.forecastSubtitle,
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
      val vehicle = uiState.activeVehicle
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
        Column(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        ) {
          TabRow(selectedTabIndex = selectedTab) {
            Tab(
              selected = selectedTab == 0,
              onClick = { selectedTab = 0 },
              text = { Text(strings.forecastTabProjection) },
              modifier = Modifier.testTag("forecast_tab_projection"),
            )
            Tab(
              selected = selectedTab == 1,
              onClick = { selectedTab = 1 },
              text = { Text(strings.forecastTabSeasonal) },
              modifier = Modifier.testTag("forecast_tab_seasonal"),
            )
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (selectedTab == 0) {
              val f = uiState.forecast
              if (!f.hasReliableTelemetry) {
                item {
                  EmptyStatePanel(
                    icon = Icons.Default.AutoGraph,
                    title = strings.forecastTabProjection,
                    description = strings.forecastInsufficientData,
                  )
                }
              } else {
                item {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    TelemetryMetricTile(
                      label = strings.forecastMonthlyKmLabel,
                      value = FormattingUtils.formatDistance(
                        km = f.estimatedMonthlyKm,
                        distanceUnit = preferences.distanceUnit,
                        kmLabel = strings.unitKm,
                        milesLabel = strings.unitMi,
                        numeralStyle = preferences.numeralStyle,
                      ),
                      icon = Icons.Default.Speed,
                      modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                      label = strings.forecastDueServicesLabel,
                      value = FormattingUtils.formatInt(f.estimatedDueItemsNext6M, preferences.numeralStyle),
                      icon = Icons.Default.Build,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
                item {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    TelemetryMetricTile(
                      label = strings.forecastProjected6mLabel,
                      value = FormattingUtils.formatCurrency(f.projectedTotal6M, vehicle.currency, preferences.language, preferences.numeralStyle),
                      icon = Icons.Default.AttachMoney,
                      modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                      label = strings.forecastProjected12mLabel,
                      value = FormattingUtils.formatCurrency(f.projectedTotal12M, vehicle.currency, preferences.language, preferences.numeralStyle),
                      icon = Icons.Default.AutoGraph,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
                item {
                  CarCareSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      Text(strings.forecastProjected12mLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                      val total12 = f.projectedTotal12M.coerceAtLeast(1.0)
                      val fuelShare = (f.projectedFuelCost12M / total12).toFloat().coerceIn(0f, 1f)
                      val fuelColor = MaterialTheme.colorScheme.primary
                      val maintColor = MaterialTheme.semanticColors.attention
                      Canvas(
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(22.dp),
                      ) {
                        val fuelW = size.width * fuelShare
                        drawRoundRect(
                          color = fuelColor,
                          topLeft = Offset.Zero,
                          size = Size(fuelW, size.height),
                          cornerRadius = CornerRadius(6.dp.toPx()),
                        )
                        drawRoundRect(
                          color = maintColor,
                          topLeft = Offset(fuelW, 0f),
                          size = Size((size.width - fuelW).coerceAtLeast(0f), size.height),
                          cornerRadius = CornerRadius(6.dp.toPx()),
                        )
                      }
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = "${strings.forecastFuelPortionLabel} (6M): ${FormattingUtils.formatCurrency(f.projectedFuelCost6M, vehicle.currency, preferences.language, preferences.numeralStyle)}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = "${strings.forecastMaintPortionLabel} (6M): ${FormattingUtils.formatCurrency(f.projectedMaintenanceCost6M, vehicle.currency, preferences.language, preferences.numeralStyle)}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = "${strings.forecastFuelPortionLabel} (12M): ${FormattingUtils.formatCurrency(f.projectedFuelCost12M, vehicle.currency, preferences.language, preferences.numeralStyle)}",
                          style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                          text = "${strings.forecastMaintPortionLabel} (12M): ${FormattingUtils.formatCurrency(f.projectedMaintenanceCost12M, vehicle.currency, preferences.language, preferences.numeralStyle)}",
                          style = MaterialTheme.typography.bodySmall,
                        )
                      }
                    }
                  }
                }
                if (f.dueItemTypesNext6M.isNotEmpty()) {
                  item {
                    CarCareSurfaceCard {
                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                          text = strings.forecastDueServicesLabel,
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                          verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          f.dueItemTypesNext6M.forEach { itemType ->
                            StatusPill(
                              text = strings.maintenanceItemLabel(itemType),
                              containerColor = MaterialTheme.semanticColors.attentionContainer,
                              contentColor = MaterialTheme.semanticColors.attention,
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }

              item {
                val insight = uiState.costInsight
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  TelemetryMetricTile(
                    label = strings.forecastAnnualRepairAvgLabel,
                    value = FormattingUtils.formatCurrency(
                      insight.repairSpendLast12M,
                      vehicle.currency,
                      preferences.language,
                      preferences.numeralStyle,
                    ),
                    icon = Icons.Default.Build,
                    modifier = Modifier.weight(1f),
                  )
                  TelemetryMetricTile(
                    label = strings.forecastCostPerKmLabel,
                    value = insight.projectedCostPerKm?.let {
                      FormattingUtils.formatCurrency(it, vehicle.currency, preferences.language, preferences.numeralStyle)
                    } ?: "—",
                    icon = Icons.Default.AttachMoney,
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              item {
                Button(
                  onClick = viewModel::requestAiOwnershipForecast,
                  enabled = !uiState.isGeneratingAiForecast,
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("forecast_ai_plan_btn"),
                ) {
                  if (uiState.isGeneratingAiForecast) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
                  Spacer(modifier = Modifier.size(8.dp))
                  Text(strings.forecastAiOptimizerBtn, maxLines = 1)
                }
              }

              if (uiState.isGeneratingAiForecast || uiState.aiForecastText.isNotBlank() || !uiState.aiForecastError.isNullOrBlank()) {
                item {
                  CarCareSurfaceCard(modifier = Modifier.testTag("forecast_ai_plan_card")) {
                    SectionHeader(title = strings.forecastAiOptimizerBtn, icon = Icons.Default.AutoAwesome)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.isGeneratingAiForecast && uiState.aiForecastText.isBlank()) {
                      Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                    } else if (!uiState.aiForecastError.isNullOrBlank() && uiState.aiForecastText.isBlank()) {
                      Text(
                        text = uiState.aiForecastError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                      )
                    } else {
                      Text(uiState.aiForecastText, style = MaterialTheme.typography.bodyMedium)
                    }
                  }
                }
              }
            } else {
              item {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilterChip(
                    selected = selectedSeason == PrepSeason.SUMMER,
                    onClick = { selectedSeason = PrepSeason.SUMMER },
                    leadingIcon = { Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.seasonSummerLabel) },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("season_summer_chip"),
                  )
                  FilterChip(
                    selected = selectedSeason == PrepSeason.WINTER,
                    onClick = { selectedSeason = PrepSeason.WINTER },
                    leadingIcon = { Icon(Icons.Default.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.seasonWinterLabel) },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("season_winter_chip"),
                  )
                }
              }

              item {
                val existingRecord = uiState.seasonalRecords.firstOrNull {
                  it.season == selectedSeason && it.seasonYear == uiState.currentYear
                }
                val doneCount = keysForSeason.count { checkedMap[it] == true }
                CarCareSurfaceCard {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column {
                        Text(
                          text = "${strings.prepSeasonLabel(selectedSeason)} (${uiState.currentYear})",
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                        )
                        if (existingRecord != null) {
                          Text(
                            text = FormattingUtils.formatDate(existingRecord.updatedAtMillis, preferences.language, preferences.numeralStyle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      Text(
                        text = "${FormattingUtils.formatInt(doneCount, preferences.numeralStyle)} / ${FormattingUtils.formatInt(keysForSeason.size, preferences.numeralStyle)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    LinearProgressIndicator(
                      progress = { doneCount / keysForSeason.size.toFloat().coerceAtLeast(1f) },
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }
              }

              item {
                CarCareSurfaceCard {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    keysForSeason.forEach { key ->
                      val checked = checkedMap[key] == true
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .minimumInteractiveComponentSize()
                          .clickable { checkedMap[key] = !checked }
                          .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Checkbox(
                          checked = checked,
                          onCheckedChange = { checkedMap[key] = it },
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                          text = strings.seasonalItemLabel(selectedSeason, key),
                          style = MaterialTheme.typography.bodyMedium,
                        )
                      }
                    }
                  }
                }
              }

              item {
                Button(
                  onClick = {
                    val selected = checkedMap.filterValues { it }.keys.toSet()
                    viewModel.saveSeasonalProgress(selectedSeason, selected) {
                      scope.launch { snackbarHostState.showSnackbar(strings.seasonalSavedMsg) }
                    }
                  },
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("seasonal_save_btn"),
                ) {
                  Text(strings.seasonalSaveBtn)
                }
              }
            }
          }
        }
      }
    }
  }
}
