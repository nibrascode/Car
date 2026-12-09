package com.nibrascode.araba.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.data.calculator.VisualAtlasEntry
import com.nibrascode.araba.data.calculator.VisualAtlasVisualKind
import com.nibrascode.araba.data.calculator.VisualDiagnosticsAtlasCatalog
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
fun VisualDiagnosticComparisonCard(
  entry: VisualAtlasEntry,
  lang: AppLanguage,
  strings: AppStrings,
) {
  val (pillBg, pillFg, pillIcon, pillLabel) = if (entry.isCritical) {
    QuadAtlas(
      MaterialTheme.semanticColors.overdueContainer,
      MaterialTheme.semanticColors.onOverdueContainer,
      Icons.Default.Error,
      strings.guideUrgencyStop,
    )
  } else if (entry.visualKind == VisualAtlasVisualKind.TIRE_HEALTHY ||
    entry.visualKind == VisualAtlasVisualKind.BRAKE_HEALTHY ||
    entry.visualKind == VisualAtlasVisualKind.PLUG_HEALTHY_TAN
  ) {
    QuadAtlas(
      MaterialTheme.semanticColors.healthyContainer,
      MaterialTheme.semanticColors.onHealthyContainer,
      Icons.Default.CheckCircle,
      strings.inspectionStatusPass,
    )
  } else {
    QuadAtlas(
      MaterialTheme.semanticColors.attentionContainer,
      MaterialTheme.semanticColors.onAttentionContainer,
      Icons.Default.Warning,
      strings.guideUrgencySoon,
    )
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("atlas_card_${entry.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = entry.title.resolve(lang),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.width(8.dp))
      StatusPill(
        text = pillLabel,
        containerColor = pillBg,
        contentColor = pillFg,
        icon = pillIcon,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Dark workshop diagnostic viewport with custom cross-section / vial comparison
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(126.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(Color(0xFF0E131B))
        .border(1.dp, Color(0xFF253042), RoundedCornerShape(14.dp)),
    ) {
      VisualAtlasDiagramCanvas(
        visualKind = entry.visualKind,
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 14.dp, vertical = 12.dp),
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Healthy vs Fault reference comparison pills
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.semanticColors.healthyContainer.copy(alpha = 0.72f),
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = "✓ ${entry.healthyRefLabel.resolve(lang)}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.semanticColors.onHealthyContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
      Surface(
        shape = MaterialTheme.shapes.small,
        color = if (entry.isCritical) {
          MaterialTheme.semanticColors.overdueContainer.copy(alpha = 0.78f)
        } else {
          MaterialTheme.semanticColors.attentionContainer.copy(alpha = 0.78f)
        },
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = "! ${entry.faultSignalLabel.resolve(lang)}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = if (entry.isCritical) {
            MaterialTheme.semanticColors.onOverdueContainer
          } else {
            MaterialTheme.semanticColors.onAttentionContainer
          },
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    val thresholdText = VisualDiagnosticsAtlasCatalog.thresholdFor(entry.id).resolve(lang)
    Surface(
      shape = MaterialTheme.shapes.small,
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    ) {
      Text(
        text = "${strings.atlasLimitThresholdLabel}: $thresholdText",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
      )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = entry.whatYouSee.resolve(lang),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "${strings.guideMeaningLabel}: ${entry.rootCause.resolve(lang)}",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Surface(
      shape = MaterialTheme.shapes.small,
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
    ) {
      Text(
        text = "${strings.guideActionLabel}: ${entry.actionToTake.resolve(lang)}",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
          .fillMaxWidth()
          .padding(10.dp),
      )
    }
  }
}

@Composable
fun VisualAtlasDiagramCanvas(
  visualKind: VisualAtlasVisualKind,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "atlas_pulse")
  val pulse by transition.animateFloat(
    initialValue = 0.55f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(1050, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "atlas_glow",
  )

  Canvas(modifier = modifier) {
    when (visualKind) {
      VisualAtlasVisualKind.TIRE_HEALTHY -> drawTireTreadProfile(leftFactor = 1f, centerFactor = 1f, rightFactor = 1f, cupped = false, pulse = pulse, ok = true)
      VisualAtlasVisualKind.TIRE_CENTER_WEAR -> drawTireTreadProfile(leftFactor = 0.95f, centerFactor = 0.2f, rightFactor = 0.95f, cupped = false, pulse = pulse, ok = false)
      VisualAtlasVisualKind.TIRE_SHOULDER_WEAR -> drawTireTreadProfile(leftFactor = 0.22f, centerFactor = 0.95f, rightFactor = 0.22f, cupped = false, pulse = pulse, ok = false)
      VisualAtlasVisualKind.TIRE_ONE_SIDE_WEAR -> drawTireTreadProfile(leftFactor = 0.14f, centerFactor = 0.62f, rightFactor = 0.98f, cupped = false, pulse = pulse, ok = false)
      VisualAtlasVisualKind.TIRE_CUPPING_WEAR -> drawTireTreadProfile(leftFactor = 0.8f, centerFactor = 0.72f, rightFactor = 0.8f, cupped = true, pulse = pulse, ok = false)
      VisualAtlasVisualKind.BRAKE_HEALTHY -> drawBrakeAssembly(padRatio = 0.88f, lip = false, blueSpots = false, pulse = pulse)
      VisualAtlasVisualKind.BRAKE_SCORED_LIP -> drawBrakeAssembly(padRatio = 0.45f, lip = true, blueSpots = false, pulse = pulse)
      VisualAtlasVisualKind.BRAKE_BLUE_HEAT -> drawBrakeAssembly(padRatio = 0.52f, lip = false, blueSpots = true, pulse = pulse)
      VisualAtlasVisualKind.BRAKE_THIN_PAD -> drawBrakeAssembly(padRatio = 0.16f, lip = true, blueSpots = false, pulse = pulse)
      VisualAtlasVisualKind.PLUG_HEALTHY_TAN -> drawSparkPlugDiagram(insulatorColor = Color(0xFFD7B899), tipState = 0, pulse = pulse)
      VisualAtlasVisualKind.PLUG_CARBON_SOOT -> drawSparkPlugDiagram(insulatorColor = Color(0xFF2B2E36), tipState = 1, pulse = pulse)
      VisualAtlasVisualKind.PLUG_OIL_FOULED -> drawSparkPlugDiagram(insulatorColor = Color(0xFF15171C), tipState = 2, pulse = pulse)
      VisualAtlasVisualKind.PLUG_OVERHEATED_LEAN -> drawSparkPlugDiagram(insulatorColor = Color(0xFFF3F6FA), tipState = 3, pulse = pulse)
      VisualAtlasVisualKind.FLUID_ENGINE_OIL -> drawFluidComparisonVials(healthyColor = Color(0xFFE6A100), faultColor = Color(0xFFD7BE9B), isSwirled = true, pulse = pulse)
      VisualAtlasVisualKind.FLUID_COOLANT -> drawFluidComparisonVials(healthyColor = Color(0xFFFF4D94), faultColor = Color(0xFF8B5A2B), isSwirled = true, pulse = pulse)
      VisualAtlasVisualKind.FLUID_ATF_TRANSMISSION -> drawFluidComparisonVials(healthyColor = Color(0xFFD92638), faultColor = Color(0xFF3E2723), isSwirled = false, pulse = pulse)
      VisualAtlasVisualKind.FLUID_BRAKE_HYDRAULIC -> drawFluidComparisonVials(healthyColor = Color(0xFFFFDF73), faultColor = Color(0xFF4A3B22), isSwirled = false, pulse = pulse)
    }
  }
}

private fun DrawScope.drawTireTreadProfile(
  leftFactor: Float,
  centerFactor: Float,
  rightFactor: Float,
  cupped: Boolean,
  pulse: Float,
  ok: Boolean,
) {
  val w = size.width
  val h = size.height
  val carcassTop = h * 0.62f
  val maxBlockH = h * 0.42f

  // Tire rubber carcass base
  drawRoundRect(
    color = Color(0xFF202733),
    topLeft = Offset(w * 0.08f, carcassTop),
    size = Size(w * 0.84f, h * 0.28f),
    cornerRadius = CornerRadius(12f, 12f),
  )
  // Steel belt ply highlight inside carcass
  drawLine(
    color = Color(0xFF54637A),
    start = Offset(w * 0.12f, carcassTop + h * 0.12f),
    end = Offset(w * 0.88f, carcassTop + h * 0.12f),
    strokeWidth = 3f,
  )

  val blockCount = 7
  val gap = w * 0.025f
  val totalInnerW = w * 0.78f
  val blockW = (totalInnerW - gap * (blockCount - 1)) / blockCount
  val startX = w * 0.11f

  for (i in 0 until blockCount) {
    val t = i / (blockCount - 1f)
    val baseFactor = when {
      t < 0.5f -> leftFactor + (centerFactor - leftFactor) * (t / 0.5f)
      else -> centerFactor + (rightFactor - centerFactor) * ((t - 0.5f) / 0.5f)
    }
    val factor = if (cupped && i % 2 == 1) (baseFactor * 0.45f) else baseFactor
    val blockH = (maxBlockH * factor).coerceAtLeast(h * 0.05f)
    val x = startX + i * (blockW + gap)
    val topY = carcassTop - blockH
    val blockColor = when {
      ok -> Color(0xFF4ADE80).copy(alpha = 0.88f)
      factor < 0.35f -> Color(0xFFFF3B4E).copy(alpha = 0.65f + 0.35f * pulse)
      else -> Color(0xFF64748B)
    }
    drawRoundRect(
      color = blockColor,
      topLeft = Offset(x, topY),
      size = Size(blockW, blockH),
      cornerRadius = CornerRadius(6f, 6f),
    )
  }

  // 1.6mm TWI dashed reference line
  val twiY = carcassTop - maxBlockH * 0.24f
  drawLine(
    color = Color(0xFFFFB300).copy(alpha = 0.7f),
    start = Offset(w * 0.06f, twiY),
    end = Offset(w * 0.94f, twiY),
    strokeWidth = 2f,
  )
}

private fun DrawScope.drawBrakeAssembly(
  padRatio: Float,
  lip: Boolean,
  blueSpots: Boolean,
  pulse: Float,
) {
  val w = size.width
  val h = size.height
  val centerLeft = Offset(w * 0.32f, h * 0.5f)
  val rOuter = minOf(w, h) * 0.44f

  // Rotor disc face (left side)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(Color(0xFF475569), Color(0xFF94A3B8), Color(0xFF64748B)),
      center = centerLeft,
      radius = rOuter,
    ),
    radius = rOuter,
    center = centerLeft,
  )
  // Center hub
  drawCircle(color = Color(0xFF1E293B), radius = rOuter * 0.36f, center = centerLeft)

  if (lip) {
    drawCircle(
      color = Color(0xFFFF3B4E).copy(alpha = 0.55f + 0.45f * pulse),
      radius = rOuter,
      center = centerLeft,
      style = Stroke(width = 6f),
    )
    // Grooves
    drawCircle(color = Color(0xFF1E293B), radius = rOuter * 0.68f, center = centerLeft, style = Stroke(width = 3f))
    drawCircle(color = Color(0xFF1E293B), radius = rOuter * 0.82f, center = centerLeft, style = Stroke(width = 2.5f))
  }
  if (blueSpots) {
    val glow = 0.5f + 0.5f * pulse
    drawCircle(
      color = Color(0xFF6366F1).copy(alpha = 0.72f * glow),
      radius = rOuter * 0.22f,
      center = Offset(centerLeft.x + rOuter * 0.45f, centerLeft.y - rOuter * 0.35f),
    )
    drawCircle(
      color = Color(0xFF38BDF8).copy(alpha = 0.65f * glow),
      radius = rOuter * 0.18f,
      center = Offset(centerLeft.x - rOuter * 0.48f, centerLeft.y + rOuter * 0.3f),
    )
  }

  // Right side: Pad thickness side profile against rotor
  val rotorX = w * 0.66f
  drawRoundRect(
    color = Color(0xFF94A3B8),
    topLeft = Offset(rotorX, h * 0.14f),
    size = Size(w * 0.055f, h * 0.72f),
    cornerRadius = CornerRadius(4f, 4f),
  )
  val frictionMaxW = w * 0.14f
  val frictionW = (frictionMaxW * padRatio).coerceAtLeast(4f)
  val frictionColor = when {
    padRatio >= 0.55f -> Color(0xFF22C55E)
    padRatio >= 0.28f -> Color(0xFFFFB300)
    else -> Color(0xFFFF1744).copy(alpha = 0.6f + 0.4f * pulse)
  }
  val padX = rotorX + w * 0.065f
  drawRoundRect(
    color = frictionColor,
    topLeft = Offset(padX, h * 0.22f),
    size = Size(frictionW, h * 0.56f),
    cornerRadius = CornerRadius(4f, 4f),
  )
  // Steel backing plate
  drawRoundRect(
    color = Color(0xFF334155),
    topLeft = Offset(padX + frictionW, h * 0.18f),
    size = Size(w * 0.045f, h * 0.64f),
    cornerRadius = CornerRadius(4f, 4f),
  )
}

private fun DrawScope.drawSparkPlugDiagram(
  insulatorColor: Color,
  tipState: Int, // 0=ok, 1=soot, 2=wet oil, 3=lean/melted
  pulse: Float,
) {
  val w = size.width
  val h = size.height
  val cy = h * 0.5f

  // White ceramic ribbed upper body
  drawRoundRect(
    color = Color(0xFFE2E8F0),
    topLeft = Offset(w * 0.12f, cy - h * 0.16f),
    size = Size(w * 0.28f, h * 0.32f),
    cornerRadius = CornerRadius(8f, 8f),
  )
  // Metal hex + threads
  drawRoundRect(
    color = Color(0xFF64748B),
    topLeft = Offset(w * 0.40f, cy - h * 0.23f),
    size = Size(w * 0.24f, h * 0.46f),
    cornerRadius = CornerRadius(6f, 6f),
  )
  for (i in 0..3) {
    val tx = w * (0.50f + i * 0.035f)
    drawLine(color = Color(0xFF1E293B), start = Offset(tx, cy - h * 0.2f), end = Offset(tx, cy + h * 0.2f), strokeWidth = 3f)
  }

  // Insulator nose
  val nosePath = Path().apply {
    moveTo(w * 0.64f, cy - h * 0.14f)
    lineTo(w * 0.77f, cy - h * 0.08f)
    lineTo(w * 0.77f, cy + h * 0.08f)
    lineTo(w * 0.64f, cy + h * 0.14f)
    close()
  }
  drawPath(nosePath, color = insulatorColor)

  // Center electrode + ground strap
  drawLine(
    color = Color(0xFFCBD5E1),
    start = Offset(w * 0.77f, cy),
    end = Offset(w * 0.83f, cy),
    strokeWidth = 6f,
    cap = StrokeCap.Round,
  )
  val strapPath = Path().apply {
    moveTo(w * 0.64f, cy - h * 0.16f)
    lineTo(w * 0.86f, cy - h * 0.16f)
    lineTo(w * 0.86f, cy - h * 0.04f)
  }
  drawPath(
    strapPath,
    color = Color(0xFF94A3B8),
    style = Stroke(width = 6f, cap = StrokeCap.Round),
  )

  // Diagnostic condition indicator glow on tip
  val tipColor = when (tipState) {
    0 -> Color(0xFF4ADE80)
    1 -> Color(0xFFFFB300)
    2 -> Color(0xFFFF1744)
    else -> Color(0xFFFF6D00)
  }
  drawCircle(
    color = tipColor.copy(alpha = 0.28f + 0.35f * pulse),
    radius = h * 0.28f,
    center = Offset(w * 0.81f, cy),
  )
  if (tipState == 2) {
    // Wet oil droplets
    drawCircle(color = Color(0xFF0A0A0D), radius = 8f, center = Offset(w * 0.75f, cy + h * 0.09f))
    drawCircle(color = Color(0xFF0A0A0D), radius = 6f, center = Offset(w * 0.82f, cy + h * 0.06f))
  }
}

private fun DrawScope.drawFluidComparisonVials(
  healthyColor: Color,
  faultColor: Color,
  isSwirled: Boolean,
  pulse: Float,
) {
  val w = size.width
  val h = size.height

  // Healthy glass vial on left
  drawSingleVial(
    x = w * 0.24f,
    w = w * 0.18f,
    h = h,
    liquidColor = healthyColor,
    ringGlow = Color(0xFF22C55E).copy(alpha = 0.55f),
    swirl = false,
  )

  // Divider arrow indicator
  drawLine(
    color = Color(0xFF475569),
    start = Offset(w * 0.46f, h * 0.5f),
    end = Offset(w * 0.54f, h * 0.5f),
    strokeWidth = 4f,
    cap = StrokeCap.Round,
  )

  // Fault glass vial on right
  drawSingleVial(
    x = w * 0.58f,
    w = w * 0.18f,
    h = h,
    liquidColor = faultColor,
    ringGlow = Color(0xFFFF3B4E).copy(alpha = 0.45f + 0.45f * pulse),
    swirl = isSwirled,
  )
}

private fun DrawScope.drawSingleVial(
  x: Float,
  w: Float,
  h: Float,
  liquidColor: Color,
  ringGlow: Color,
  swirl: Boolean,
) {
  val top = h * 0.12f
  val vialH = h * 0.78f
  drawRoundRect(
    color = ringGlow,
    topLeft = Offset(x - 4f, top - 4f),
    size = Size(w + 8f, vialH + 8f),
    cornerRadius = CornerRadius(24f, 24f),
    style = Stroke(width = 3f),
  )
  drawRoundRect(
    color = Color(0xFF1C2430),
    topLeft = Offset(x, top),
    size = Size(w, vialH),
    cornerRadius = CornerRadius(20f, 20f),
  )
  drawRoundRect(
    color = liquidColor,
    topLeft = Offset(x + 4f, top + vialH * 0.24f),
    size = Size(w - 8f, vialH * 0.72f),
    cornerRadius = CornerRadius(16f, 16f),
  )
  if (swirl) {
    drawCircle(
      color = Color(0xFF111827).copy(alpha = 0.45f),
      radius = w * 0.18f,
      center = Offset(x + w * 0.42f, top + vialH * 0.52f),
    )
    drawCircle(
      color = Color(0xFF111827).copy(alpha = 0.35f),
      radius = w * 0.14f,
      center = Offset(x + w * 0.62f, top + vialH * 0.74f),
    )
  }
}

private data class QuadAtlas<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
