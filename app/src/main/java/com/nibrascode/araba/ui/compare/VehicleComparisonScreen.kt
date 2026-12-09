package com.nibrascode.araba.ui.compare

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PlateBadge
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.RepairVsKeepAdvice
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.VehicleComparisonMetrics
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
fun VehicleComparisonScreen(
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  viewModel: VehicleComparisonViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.compareTitle,
        subtitle = strings.compareSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when {
        uiState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        uiState.metrics.isEmpty() -> {
          LazyColumn(
            modifier = Modifier
              .widthIn(max = 720.dp)
              .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
          ) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.DirectionsCar,
                title = strings.garageEmptyActiveTitle,
                description = strings.compareNeedTwoVehicles,
                modifier = Modifier.testTag("compare_empty_panel"),
              )
            }
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier
              .widthIn(max = 760.dp)
              .fillMaxSize()
              .testTag("compare_metrics_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (uiState.metrics.size < 2) {
              item {
                CarCareSurfaceCard(elevated = true) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Info,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                      text = strings.compareNeedTwoVehicles,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            item {
              Button(
                onClick = viewModel::requestAiFleetVerdict,
                enabled = !uiState.isGeneratingAiVerdict,
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("compare_ai_verdict_btn"),
              ) {
                if (uiState.isGeneratingAiVerdict) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.compareAiVerdictBtn, maxLines = 1)
              }
            }

            if (uiState.isGeneratingAiVerdict || uiState.aiVerdictText.isNotBlank() || !uiState.aiVerdictError.isNullOrBlank()) {
              item {
                CarCareSurfaceCard(modifier = Modifier.testTag("compare_ai_verdict_card")) {
                  SectionHeader(title = strings.compareAiVerdictBtn, icon = Icons.Default.AutoAwesome)
                  Spacer(modifier = Modifier.height(8.dp))
                  if (uiState.isGeneratingAiVerdict && uiState.aiVerdictText.isBlank()) {
                    Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                  } else if (!uiState.aiVerdictError.isNullOrBlank() && uiState.aiVerdictText.isBlank()) {
                    Text(
                      text = uiState.aiVerdictError.orEmpty(),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.error,
                    )
                  } else {
                    Text(uiState.aiVerdictText, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }

            items(uiState.metrics, key = { it.vehicle.id }) { metrics ->
              VehicleComparisonCard(
                metrics = metrics,
                preferences = preferences,
                isLowestCost = metrics.vehicle.id == uiState.lowestCostVehicleId,
                isBestHealth = metrics.vehicle.id == uiState.bestHealthVehicleId,
                isMostEfficient = metrics.vehicle.id == uiState.mostEfficientVehicleId,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleComparisonCard(
  metrics: VehicleComparisonMetrics,
  preferences: UserPreferences,
  isLowestCost: Boolean,
  isBestHealth: Boolean,
  isMostEfficient: Boolean,
) {
  val strings = LocalAppStrings.current
  val vehicle = metrics.vehicle
  val currency = vehicle.currency

  CarCareSurfaceCard(
    modifier = Modifier.testTag("compare_vehicle_card_${vehicle.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = vehicle.displayTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${
            FormattingUtils.formatInt(vehicle.modelYear, preferences.numeralStyle, withGrouping = false)
          } • ${strings.fuelLabel(vehicle.fuelType)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      PlateBadge(plateText = vehicle.registrationPlate)
    }

    if (isLowestCost || isBestHealth || isMostEfficient) {
      Spacer(modifier = Modifier.height(10.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isLowestCost) {
          StatusPill(
            text = strings.compareLowestCostBadge,
            containerColor = MaterialTheme.semanticColors.healthyContainer,
            contentColor = MaterialTheme.semanticColors.onHealthyContainer,
            icon = Icons.Default.Savings,
          )
        }
        if (isBestHealth) {
          StatusPill(
            text = strings.compareBestHealthBadge,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Default.HealthAndSafety,
          )
        }
        if (isMostEfficient) {
          StatusPill(
            text = strings.compareMostEfficientBadge,
            containerColor = MaterialTheme.semanticColors.healthyContainer,
            contentColor = MaterialTheme.semanticColors.onHealthyContainer,
            icon = Icons.Default.LocalGasStation,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    val totalSpendStr = FormattingUtils.formatCurrency(
      metrics.totalOwnershipCost,
      currency,
      preferences.language,
      preferences.numeralStyle,
    )
    val costPer100Str = metrics.costPer100Km?.let {
      FormattingUtils.formatCurrency(it, currency, preferences.language, preferences.numeralStyle)
    } ?: "—"

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryMetricTile(
        label = strings.compareTotalCostLabel,
        value = totalSpendStr,
        icon = Icons.Default.AttachMoney,
        modifier = Modifier.weight(1f),
      )
      TelemetryMetricTile(
        label = strings.compareCostPer100Label,
        value = costPer100Str,
        icon = Icons.Default.CompareArrows,
        modifier = Modifier.weight(1f),
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    val efficiencyValue = when {
      metrics.avgKwhPer100Km != null -> "${
        FormattingUtils.formatDecimal(metrics.avgKwhPer100Km, 1, preferences.numeralStyle)
      } kWh"
      metrics.avgLitersPer100Km != null -> "${
        FormattingUtils.formatDecimal(metrics.avgLitersPer100Km, 1, preferences.numeralStyle)
      } L"
      else -> "—"
    }
    val repairCostFormatted = FormattingUtils.formatCurrency(
      metrics.repairCost,
      currency,
      preferences.language,
      preferences.numeralStyle,
    )
    val repairCountValue = "${
      FormattingUtils.formatInt(metrics.repairCount, preferences.numeralStyle)
    } ($repairCostFormatted)"

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryMetricTile(
        label = strings.compareEfficiencyLabel,
        value = efficiencyValue,
        icon = Icons.Default.LocalGasStation,
        modifier = Modifier.weight(1f),
      )
      TelemetryMetricTile(
        label = strings.compareRepairCountLabel,
        value = repairCountValue,
        icon = Icons.Default.Build,
        modifier = Modifier.weight(1f),
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    val healthPercentFormatted = "${
      FormattingUtils.formatInt(metrics.healthScorePercent, preferences.numeralStyle)
    }%"
    val healthBarColor = when {
      metrics.healthScorePercent >= 75 -> MaterialTheme.semanticColors.healthy
      metrics.healthScorePercent >= 50 -> MaterialTheme.semanticColors.attention
      else -> MaterialTheme.semanticColors.overdue
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = strings.compareHealthScoreLabel,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = healthPercentFormatted,
        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
        color = healthBarColor,
        fontWeight = FontWeight.Bold,
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { (metrics.healthScorePercent / 100f).coerceIn(0f, 1f) },
      color = healthBarColor,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp),
    )

    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(12.dp))

    SectionHeader(title = strings.compareRepairVsKeepTitle, icon = Icons.Default.HealthAndSafety)
    Spacer(modifier = Modifier.height(8.dp))

    val estValueStr = metrics.estimatedMarketValue?.let {
      FormattingUtils.formatCurrency(it, currency, preferences.language, preferences.numeralStyle)
    } ?: strings.profileNotSpecified

    val ratioStr = metrics.repairToValueRatioPercent?.let {
      "${FormattingUtils.formatDecimal(it, 1, preferences.numeralStyle)}%"
    } ?: "—"

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.compareEstValueLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = estValueStr,
          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
          fontWeight = FontWeight.SemiBold,
        )
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = strings.compareRepairRatioLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = ratioStr,
          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
          fontWeight = FontWeight.SemiBold,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    val (adviceContainer, adviceContent, adviceIcon) = when (metrics.advice) {
      RepairVsKeepAdvice.KEEP_HEALTHY -> Triple(
        MaterialTheme.semanticColors.healthyContainer,
        MaterialTheme.semanticColors.onHealthyContainer,
        Icons.Default.CheckCircle,
      )
      RepairVsKeepAdvice.MONITOR_COSTS -> Triple(
        MaterialTheme.semanticColors.attentionContainer,
        MaterialTheme.semanticColors.onAttentionContainer,
        Icons.Default.Info,
      )
      RepairVsKeepAdvice.CONSIDER_REPLACEMENT -> Triple(
        MaterialTheme.semanticColors.overdueContainer,
        MaterialTheme.semanticColors.onOverdueContainer,
        Icons.Default.Warning,
      )
    }

    StatusPill(
      text = strings.repairVsKeepAdviceLabel(metrics.advice),
      containerColor = adviceContainer,
      contentColor = adviceContent,
      icon = adviceIcon,
      modifier = Modifier.testTag("compare_advice_pill_${vehicle.id}"),
    )
  }
}
