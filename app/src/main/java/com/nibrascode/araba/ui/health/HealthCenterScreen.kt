package com.nibrascode.araba.ui.health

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.HealthAreaAssessment
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.data.calculator.ClimateSeason
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
fun HealthCenterScreen(
  onNavigateBack: (() -> Unit)? = null,
  viewModel: HealthCenterViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val vehicle = uiState.activeVehicle
  val report = uiState.report

  val sortedAreas = remember(report) {
    report?.areas.orEmpty().sortedBy {
      when (it.state) {
        HealthState.OVERDUE -> 0
        HealthState.ATTENTION_REQUIRED -> 1
        HealthState.UNKNOWN -> 2
        HealthState.HEALTHY -> 3
      }
    }
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.healthTitle,
        subtitle = vehicle?.displayTitle,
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
      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else if (vehicle == null || report == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.HealthAndSafety,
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
            val (bg, fg, icon) = healthColors(report.overallState)
            val barColor = when (report.overallState) {
              HealthState.OVERDUE -> MaterialTheme.colorScheme.error
              HealthState.ATTENTION_REQUIRED -> MaterialTheme.semanticColors.attention
              else -> MaterialTheme.semanticColors.healthy
            }
            CarCareSurfaceCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = strings.healthScoreLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${report.overallScorePercent}%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily,
                    color = barColor,
                  )
                }
                StatusPill(
                  text = strings.healthStateLabel(report.overallState),
                  containerColor = bg,
                  contentColor = fg,
                  icon = icon,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              LinearProgressIndicator(
                progress = { (report.overallScorePercent / 100f).coerceIn(0f, 1f) },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = viewModel::requestAiHealthPlan,
                enabled = !uiState.isGeneratingAiPlan,
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("health_ai_plan_btn"),
              ) {
                if (uiState.isGeneratingAiPlan) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.healthAiBriefingBtn, maxLines = 1)
              }
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Column {
                  Text(text = strings.healthDisclaimerTitle, style = MaterialTheme.typography.labelLarge)
                  Text(
                    text = strings.healthDisclaimerBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          if (uiState.isGeneratingAiPlan || uiState.aiPlanText.isNotBlank() || !uiState.aiPlanError.isNullOrBlank()) {
            item {
              CarCareSurfaceCard(modifier = Modifier.testTag("health_ai_plan_card")) {
                SectionHeader(title = strings.healthAiBriefingBtn, icon = Icons.Default.AutoAwesome)
                Spacer(modifier = Modifier.height(8.dp))
                if (uiState.isGeneratingAiPlan && uiState.aiPlanText.isBlank()) {
                  Text(strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                } else if (!uiState.aiPlanError.isNullOrBlank() && uiState.aiPlanText.isBlank()) {
                  Text(uiState.aiPlanError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                } else {
                  Text(uiState.aiPlanText, style = MaterialTheme.typography.bodyMedium)
                }
              }
            }
          }

          if (uiState.modelWeakPoints.isNotEmpty()) {
            item {
              CarCareSurfaceCard {
                SectionHeader(title = "${strings.healthModelRisksLabel} • ${vehicle.displayTitle}", icon = Icons.Default.Warning)
                Spacer(modifier = Modifier.height(6.dp))
                uiState.modelWeakPoints.forEach { issue ->
                  Text(
                    text = "• $issue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp),
                  )
                }
              }
            }
          }

          uiState.seasonalReport?.let { seasonal ->
            item {
              CarCareSurfaceCard(modifier = Modifier.testTag("health_seasonal_card")) {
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
                      imageVector = Icons.Default.Thermostat,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = strings.seasonalGuardTitle,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                  StatusPill(
                    text = "${seasonal.scorePercent}%",
                    containerColor = if (seasonal.scorePercent >= 75) MaterialTheme.semanticColors.healthyContainer else MaterialTheme.semanticColors.attentionContainer,
                    contentColor = if (seasonal.scorePercent >= 75) MaterialTheme.semanticColors.onHealthyContainer else MaterialTheme.semanticColors.onAttentionContainer,
                  )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(ClimateSeason.entries) { season ->
                    val label = when (season) {
                      ClimateSeason.WINTER_FROST -> strings.seasonWinterLabel
                      ClimateSeason.SUMMER_HEAT -> strings.seasonSummerLabel
                      ClimateSeason.RAIN_WET -> strings.seasonRainLabel
                    }
                    FilterChip(
                      selected = uiState.selectedSeason == season,
                      onClick = { viewModel.selectSeason(season) },
                      label = { Text(label) },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("season_chip_${season.name}"),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  seasonal.checks.forEach { itemCheck ->
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.Top,
                    ) {
                      Icon(
                        imageVector = if (itemCheck.isReady) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (itemCheck.isReady) MaterialTheme.semanticColors.healthy else MaterialTheme.semanticColors.attention,
                        modifier = Modifier.size(18.dp),
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = itemCheck.title,
                          style = MaterialTheme.typography.bodySmall,
                          fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                          text = itemCheck.detail,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          items(sortedAreas, key = { it.area.name }) { area ->
            HealthAreaCard(assessment = area)
          }
          item { Spacer(modifier = Modifier.height(16.dp)) }
        }
      }
    }
  }
}

@Composable
private fun HealthAreaCard(assessment: HealthAreaAssessment) {
  val strings = LocalAppStrings.current
  val (bg, fg, icon) = healthColors(assessment.state)
  val horizonNote = buildList {
    assessment.kmRemaining?.let { add("$it ${strings.unitKm}") }
    assessment.daysRemaining?.let { add(strings.reminderDaysRemaining.replace("{d}", it.toString())) }
  }.joinToString(" • ")

  CarCareSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.healthAreaLabel(assessment.area),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = if (horizonNote.isNotBlank()) {
            "${strings.healthDetailLabel(assessment.detailKey)} • $horizonNote"
          } else {
            strings.healthDetailLabel(assessment.detailKey)
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = strings.healthStateLabel(assessment.state),
        containerColor = bg,
        contentColor = fg,
        icon = icon,
      )
    }
  }
}

@Composable
private fun healthColors(state: HealthState) = when (state) {
  HealthState.HEALTHY -> Triple(
    MaterialTheme.semanticColors.healthyContainer,
    MaterialTheme.semanticColors.onHealthyContainer,
    Icons.Default.CheckCircle,
  )
  HealthState.ATTENTION_REQUIRED -> Triple(
    MaterialTheme.semanticColors.attentionContainer,
    MaterialTheme.semanticColors.onAttentionContainer,
    Icons.Default.Warning,
  )
  HealthState.OVERDUE -> Triple(
    MaterialTheme.semanticColors.overdueContainer,
    MaterialTheme.semanticColors.onOverdueContainer,
    Icons.Default.Error,
  )
  HealthState.UNKNOWN -> Triple(
    MaterialTheme.semanticColors.unknownContainer,
    MaterialTheme.colorScheme.onSurfaceVariant,
    Icons.AutoMirrored.Filled.HelpOutline,
  )
}
