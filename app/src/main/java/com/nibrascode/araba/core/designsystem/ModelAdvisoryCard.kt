package com.nibrascode.araba.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.AdvisoryRiskLevel
import com.nibrascode.araba.core.model.VehicleModelAdvisory
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
fun ModelAdvisoryCard(
  advisory: VehicleModelAdvisory,
  aiAdvisoryText: String?,
  isGeneratingAi: Boolean,
  aiError: String?,
  onRequestAiDeepAudit: () -> Unit,
  onOpenAutoCareGuide: (() -> Unit)? = null,
  cardTestTag: String = "model_advisory_card",
  aiButtonTestTag: String = "model_advisory_ai_btn",
  initiallyExpanded: Boolean = true,
) {
  val strings = LocalAppStrings.current
  var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }

  val (riskBg, riskFg, riskIcon, riskLabel) = when (advisory.riskLevel) {
    AdvisoryRiskLevel.LOW -> QuadTuple(
      MaterialTheme.semanticColors.healthyContainer,
      MaterialTheme.semanticColors.onHealthyContainer,
      Icons.Default.CheckCircle,
      strings.advisoryRiskLow,
    )
    AdvisoryRiskLevel.MODERATE -> QuadTuple(
      MaterialTheme.semanticColors.attentionContainer,
      MaterialTheme.semanticColors.onAttentionContainer,
      Icons.Default.Warning,
      strings.advisoryRiskModerate,
    )
    AdvisoryRiskLevel.HIGH -> QuadTuple(
      MaterialTheme.semanticColors.overdueContainer,
      MaterialTheme.semanticColors.onOverdueContainer,
      Icons.Default.Error,
      strings.advisoryRiskHigh,
    )
  }

  CarCareSurfaceCard(modifier = Modifier.testTag(cardTestTag)) {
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
          imageVector = Icons.Default.HealthAndSafety,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = strings.advisoryCardTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      StatusPill(
        text = riskLabel,
        containerColor = riskBg,
        contentColor = riskFg,
        icon = riskIcon,
      )
      IconButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = if (expanded) strings.commonCollapse else strings.commonExpand,
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = advisory.overviewNote,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    AnimatedVisibility(visible = expanded) {
      Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Default.Factory,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = strings.advisoryOriginSpecTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = advisory.assemblyCountryNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = advisory.mileageStageNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        if (advisory.commonIssues.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Default.BuildCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = strings.advisoryKnownIssuesTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }
            advisory.commonIssues.forEach { issue ->
              Text(
                text = "• $issue",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (advisory.attentionPoints.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = strings.advisoryAttentionPointsTitle,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            advisory.attentionPoints.forEach { point ->
              Text(
                text = "✓ $point",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        advisory.oilSchedule?.let { oil ->
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                imageVector = Icons.Default.OilBarrel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = "${strings.guideEngineOilLabel}: ${oil.engineOilInterval}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "${strings.guideOilSpecLabel}: ${oil.engineOilSpec}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "${strings.guideGearboxOilLabel}: ${oil.gearboxOilInterval}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        if (onOpenAutoCareGuide != null) {
          OutlinedButton(
            onClick = onOpenAutoCareGuide,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("${cardTestTag}_guide_btn"),
          ) {
            Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(strings.guideOpenBtn)
          }
        }

        OutlinedButton(
          onClick = onRequestAiDeepAudit,
          enabled = !isGeneratingAi,
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(aiButtonTestTag),
        ) {
          if (isGeneratingAi) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.size(8.dp))
            Text(strings.aiThinkingLabel)
          } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(strings.advisoryAiDeepAuditBtn)
          }
        }

        if (!aiError.isNullOrBlank()) {
          Text(
            text = aiError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        if (!aiAdvisoryText.isNullOrBlank()) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = strings.advisoryAiDeepAuditTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = aiAdvisoryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}

private data class QuadTuple<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
