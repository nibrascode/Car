package com.nibrascode.araba.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nibrascode.araba.R
import com.nibrascode.araba.core.model.DashboardWarningLight
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.ui.theme.MonoFontFamily

@Composable
fun RealDashboardClusterHeroBanner(
  lights: List<DashboardWarningLight>,
  selectedLightId: String,
  onSelectLight: (DashboardWarningLight) -> Unit,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color(0xFF0B0E14),
    tonalElevation = 4.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFF283040), RoundedCornerShape(20.dp)),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_dashboard_warning_cluster_1796492137742),
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  Color.Black.copy(alpha = 0.25f),
                  Color.Transparent,
                  Color(0xFF0B0E14).copy(alpha = 0.92f),
                ),
              ),
            ),
        )
        Row(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(12.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, Color(0xFFFF5252).copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PulsingLiveDot(color = Color(0xFFFF1744))
          Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFD6DCE8),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }

      LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(lights, key = { it.id }) { light ->
          val isSelected = light.id == selectedLightId
          val glowColor = severityGlowColor(light.severity)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(if (isSelected) glowColor.copy(alpha = 0.16f) else Color(0xFF141923))
              .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) glowColor else Color(0xFF262D3B),
                shape = RoundedCornerShape(14.dp),
              )
              .clickable { onSelectLight(light) }
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("hero_light_chip_${light.id}"),
          ) {
            LiveDashboardLightLens(
              lightId = light.id,
              severity = light.severity,
              flashing = isSelected || light.severity == WarningSeverity.CRITICAL_STOP,
              size = 44.dp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = light.codeLabel,
              style = MaterialTheme.typography.labelSmall,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = if (isSelected) glowColor else Color(0xFFB7C0D0),
            )
          }
        }
      }
    }
  }
}

@Composable
fun RealPhotoDiagnosticBanner(
  drawableResId: Int,
  badgeText: String,
  captionText: String,
  badgeColor: Color = Color(0xFFFFB300),
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFF0E1219),
    tonalElevation = 3.dp,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, Color(0xFF273041), RoundedCornerShape(18.dp)),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(164.dp),
    ) {
      Image(
        painter = painterResource(id = drawableResId),
        contentDescription = captionText,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color.Black.copy(alpha = 0.25f),
                Color.Black.copy(alpha = 0.10f),
                Color(0xFF0B0E14).copy(alpha = 0.90f),
              ),
            ),
          ),
      )
      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(12.dp)
          .clip(RoundedCornerShape(50))
          .background(Color.Black.copy(alpha = 0.68f))
          .border(1.dp, badgeColor.copy(alpha = 0.7f), RoundedCornerShape(50))
          .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PulsingLiveDot(color = badgeColor)
        Text(
          text = badgeText,
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Text(
        text = captionText,
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFFE7ECF5),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(14.dp),
      )
    }
  }
}

@Composable
fun LiveDashboardLightLens(
  lightId: String,
  severity: WarningSeverity,
  flashing: Boolean = true,
  size: Dp = 58.dp,
  modifier: Modifier = Modifier,
) {
  val ledColor = severityGlowColor(severity)
  val transition = rememberInfiniteTransition(label = "dash_led_$lightId")
  val pulse by transition.animateFloat(
    initialValue = if (flashing) 0.35f else 0.78f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = if (severity == WarningSeverity.CRITICAL_STOP) 650 else 1050,
        easing = FastOutSlowInEasing,
      ),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "led_glow",
  )

  val showTextBadge = lightId in setOf("abs", "epc", "tpms", "dpf")
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0xFF07090D))
      .border(1.2.dp, Color(0xFF2B3240), RoundedCornerShape(14.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val c = Offset(this.size.width / 2f, this.size.height / 2f)
      val r = this.size.minDimension * 0.52f
      // Ambient illuminated cluster backlight glow
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            ledColor.copy(alpha = 0.58f * pulse),
            ledColor.copy(alpha = 0.22f * pulse),
            Color.Transparent,
          ),
          center = c,
          radius = r * 1.15f,
        ),
        radius = r * 1.15f,
        center = c,
      )
      // Subtle cockpit glass reflection arc at top
      drawArc(
        color = Color.White.copy(alpha = 0.09f),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(this.size.width * 0.14f, this.size.height * 0.10f),
        size = Size(this.size.width * 0.72f, this.size.height * 0.45f),
        style = Stroke(width = 1.5f, cap = StrokeCap.Round),
      )

      val ink = ledColor.copy(alpha = 0.72f + 0.28f * pulse)
      val glowStroke = (this.size.minDimension * 0.065f).coerceAtLeast(2.2f)
      when (lightId) {
        "oil_pressure" -> drawOilCanPictogram(ink, glowStroke)
        "coolant_temp" -> drawCoolantPictogram(ink, glowStroke)
        "brake_system" -> drawBrakePictogram(ink, glowStroke)
        "battery" -> drawBatteryPictogram(ink, glowStroke)
        "check_engine" -> drawCheckEnginePictogram(ink, glowStroke)
        "airbag" -> drawAirbagPictogram(ink, glowStroke)
        "abs" -> drawBrakeRingOnly(ink, glowStroke)
        "steering" -> drawSteeringPictogram(ink, glowStroke)
        "epc" -> drawEpcFramePictogram(ink, glowStroke)
        "dpf" -> drawDpfPictogram(ink, glowStroke)
        "tpms" -> drawTpmsPictogram(ink, glowStroke)
        "esc" -> drawEscPictogram(ink, glowStroke)
        else -> drawCheckEnginePictogram(ink, glowStroke)
      }
    }
    if (showTextBadge) {
      val badgeLabel = when (lightId) {
        "abs" -> "ABS"
        "epc" -> "EPC"
        "dpf" -> "DPF"
        else -> "!"
      }
      Text(
        text = badgeLabel,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = if (size >= 52.dp) 10.sp else 8.sp,
        color = ledColor.copy(alpha = 0.75f + 0.25f * pulse),
      )
    }
  }
}

@Composable
private fun PulsingLiveDot(color: Color) {
  val transition = rememberInfiniteTransition(label = "live_dot")
  val alpha by transition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
    label = "dot_alpha",
  )
  Box(
    modifier = Modifier
      .size(8.dp)
      .clip(CircleShape)
      .background(color.copy(alpha = alpha)),
  )
}

private fun severityGlowColor(severity: WarningSeverity): Color = when (severity) {
  WarningSeverity.CRITICAL_STOP -> Color(0xFFFF2442)
  WarningSeverity.CAUTION_SERVICE -> Color(0xFFFFAB00)
  WarningSeverity.INFO_ADVISORY -> Color(0xFFFFD54F)
}

private fun DrawScope.drawOilCanPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  val p = Path().apply {
    moveTo(w * 0.24f, h * 0.56f)
    lineTo(w * 0.58f, h * 0.56f)
    lineTo(w * 0.74f, h * 0.42f)
    lineTo(w * 0.62f, h * 0.68f)
    lineTo(w * 0.24f, h * 0.68f)
    close()
  }
  drawPath(p, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
  // Handle left
  drawArc(
    color = color,
    startAngle = 110f,
    sweepAngle = 210f,
    useCenter = false,
    topLeft = Offset(w * 0.14f, h * 0.44f),
    size = Size(w * 0.16f, h * 0.18f),
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
  )
  // Top cap
  drawLine(color, Offset(w * 0.41f, h * 0.48f), Offset(w * 0.41f, h * 0.56f), strokeWidth)
  drawLine(color, Offset(w * 0.33f, h * 0.48f), Offset(w * 0.49f, h * 0.48f), strokeWidth, cap = StrokeCap.Round)
  // Dripping oil drop on right
  val drop = Path().apply {
    moveTo(w * 0.80f, h * 0.52f)
    lineTo(w * 0.74f, h * 0.67f)
    lineTo(w * 0.86f, h * 0.67f)
    close()
  }
  drawPath(drop, color = color)
  drawCircle(color = color, radius = w * 0.055f, center = Offset(w * 0.80f, h * 0.68f))
}

private fun DrawScope.drawCoolantPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  drawLine(color, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.56f), strokeWidth * 1.15f, cap = StrokeCap.Round)
  drawCircle(color, radius = w * 0.085f, center = Offset(w * 0.50f, h * 0.58f))
  listOf(0.28f, 0.38f, 0.48f).forEach { y ->
    drawLine(color, Offset(w * 0.52f, h * y), Offset(w * 0.64f, h * y), strokeWidth * 0.85f, cap = StrokeCap.Round)
  }
  listOf(0.72f, 0.82f).forEach { y ->
    val wave = Path().apply {
      moveTo(w * 0.22f, h * y)
      quadraticTo(w * 0.36f, h * (y - 0.06f), w * 0.50f, h * y)
      quadraticTo(w * 0.64f, h * (y + 0.06f), w * 0.78f, h * y)
    }
    drawPath(wave, color = color, style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round))
  }
}

private fun DrawScope.drawBrakePictogram(color: Color, strokeWidth: Float) {
  drawBrakeRingOnly(color, strokeWidth)
  val w = size.width
  val h = size.height
  drawLine(color, Offset(w * 0.50f, h * 0.33f), Offset(w * 0.50f, h * 0.56f), strokeWidth * 1.1f, cap = StrokeCap.Round)
  drawCircle(color, radius = strokeWidth * 0.6f, center = Offset(w * 0.50f, h * 0.67f))
}

private fun DrawScope.drawBrakeRingOnly(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  drawCircle(
    color = color,
    radius = w * 0.25f,
    center = Offset(w * 0.5f, h * 0.5f),
    style = Stroke(width = strokeWidth),
  )
  drawArc(
    color = color,
    startAngle = 128f,
    sweepAngle = 104f,
    useCenter = false,
    topLeft = Offset(w * 0.14f, h * 0.14f),
    size = Size(w * 0.72f, h * 0.72f),
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
  )
  drawArc(
    color = color,
    startAngle = -52f,
    sweepAngle = 104f,
    useCenter = false,
    topLeft = Offset(w * 0.14f, h * 0.14f),
    size = Size(w * 0.72f, h * 0.72f),
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
  )
}

private fun DrawScope.drawBatteryPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = color,
    topLeft = Offset(w * 0.20f, h * 0.34f),
    size = Size(w * 0.60f, h * 0.42f),
    cornerRadius = CornerRadius(4f, 4f),
    style = Stroke(width = strokeWidth),
  )
  // Terminals
  drawRect(color, Offset(w * 0.29f, h * 0.25f), Size(w * 0.10f, h * 0.09f))
  drawRect(color, Offset(w * 0.61f, h * 0.25f), Size(w * 0.10f, h * 0.09f))
  // Minus & Plus
  drawLine(color, Offset(w * 0.30f, h * 0.55f), Offset(w * 0.42f, h * 0.55f), strokeWidth, cap = StrokeCap.Round)
  drawLine(color, Offset(w * 0.58f, h * 0.55f), Offset(w * 0.70f, h * 0.55f), strokeWidth, cap = StrokeCap.Round)
  drawLine(color, Offset(w * 0.64f, h * 0.47f), Offset(w * 0.64f, h * 0.63f), strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawCheckEnginePictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  val body = Path().apply {
    moveTo(w * 0.30f, h * 0.38f)
    lineTo(w * 0.62f, h * 0.38f)
    lineTo(w * 0.67f, h * 0.47f)
    lineTo(w * 0.78f, h * 0.47f)
    lineTo(w * 0.78f, h * 0.68f)
    lineTo(w * 0.64f, h * 0.68f)
    lineTo(w * 0.58f, h * 0.74f)
    lineTo(w * 0.34f, h * 0.74f)
    lineTo(w * 0.30f, h * 0.65f)
    lineTo(w * 0.24f, h * 0.65f)
    lineTo(w * 0.24f, h * 0.46f)
    lineTo(w * 0.30f, h * 0.46f)
    close()
  }
  drawPath(body, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
  // Top valve cover T-bar
  drawLine(color, Offset(w * 0.46f, h * 0.28f), Offset(w * 0.46f, h * 0.38f), strokeWidth)
  drawLine(color, Offset(w * 0.36f, h * 0.28f), Offset(w * 0.56f, h * 0.28f), strokeWidth, cap = StrokeCap.Round)
  // Left fan post
  drawLine(color, Offset(w * 0.17f, h * 0.44f), Offset(w * 0.17f, h * 0.68f), strokeWidth, cap = StrokeCap.Round)
  drawLine(color, Offset(w * 0.17f, h * 0.56f), Offset(w * 0.24f, h * 0.56f), strokeWidth)
}

private fun DrawScope.drawAirbagPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  // Head
  drawCircle(color, radius = w * 0.075f, center = Offset(w * 0.66f, h * 0.28f))
  // Seated person body + legs
  val seat = Path().apply {
    moveTo(w * 0.64f, h * 0.38f)
    lineTo(w * 0.64f, h * 0.62f)
    lineTo(w * 0.40f, h * 0.74f)
  }
  drawPath(seat, color, style = Stroke(width = strokeWidth * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
  // Inflated airbag circle
  drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.36f, h * 0.44f), style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawSteeringPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  drawCircle(color, radius = w * 0.24f, center = Offset(w * 0.42f, h * 0.50f), style = Stroke(width = strokeWidth))
  drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.42f, h * 0.50f))
  drawLine(color, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.64f, h * 0.50f), strokeWidth)
  drawLine(color, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.42f, h * 0.73f), strokeWidth)
  // Exclamation on right
  drawLine(color, Offset(w * 0.78f, h * 0.30f), Offset(w * 0.78f, h * 0.56f), strokeWidth * 1.05f, cap = StrokeCap.Round)
  drawCircle(color, radius = strokeWidth * 0.6f, center = Offset(w * 0.78f, h * 0.68f))
}

private fun DrawScope.drawEpcFramePictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = color,
    topLeft = Offset(w * 0.14f, h * 0.30f),
    size = Size(w * 0.72f, h * 0.40f),
    cornerRadius = CornerRadius(6f, 6f),
    style = Stroke(width = strokeWidth * 0.85f),
  )
}

private fun DrawScope.drawDpfPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  val chamber = Path().apply {
    moveTo(w * 0.22f, h * 0.36f)
    lineTo(w * 0.72f, h * 0.36f)
    lineTo(w * 0.84f, h * 0.50f)
    lineTo(w * 0.72f, h * 0.64f)
    lineTo(w * 0.22f, h * 0.64f)
    lineTo(w * 0.14f, h * 0.50f)
    close()
  }
  drawPath(chamber, color, style = Stroke(width = strokeWidth * 0.85f, join = StrokeJoin.Round))
}

private fun DrawScope.drawTpmsPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  val tire = Path().apply {
    moveTo(w * 0.32f, h * 0.26f)
    quadraticTo(w * 0.14f, h * 0.55f, w * 0.30f, h * 0.73f)
    lineTo(w * 0.70f, h * 0.73f)
    quadraticTo(w * 0.86f, h * 0.55f, w * 0.68f, h * 0.26f)
  }
  drawPath(tire, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawEscPictogram(color: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  // Small car silhouette on top
  val car = Path().apply {
    moveTo(w * 0.26f, h * 0.46f)
    lineTo(w * 0.33f, h * 0.30f)
    lineTo(w * 0.67f, h * 0.30f)
    lineTo(w * 0.74f, h * 0.46f)
    close()
  }
  drawPath(car, color, style = Stroke(width = strokeWidth * 0.9f, join = StrokeJoin.Round))
  // Skid tracks below
  val track1 = Path().apply {
    moveTo(w * 0.36f, h * 0.53f)
    quadraticTo(w * 0.26f, h * 0.64f, w * 0.40f, h * 0.78f)
  }
  val track2 = Path().apply {
    moveTo(w * 0.64f, h * 0.53f)
    quadraticTo(w * 0.54f, h * 0.64f, w * 0.68f, h * 0.78f)
  }
  drawPath(track1, color, style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round))
  drawPath(track2, color, style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round))
}
