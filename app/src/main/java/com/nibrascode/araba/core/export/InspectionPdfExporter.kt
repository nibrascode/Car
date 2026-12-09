package com.nibrascode.araba.core.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.model.InspectionReport
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.InspectionChecklistCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InspectionPdfExporter @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  suspend fun exportToUri(
    uri: Uri,
    report: InspectionReport,
    vehicle: Vehicle,
    strings: AppStrings,
    preferences: UserPreferences,
  ): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val bytes = buildPdfBytes(report, vehicle, strings, preferences)
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(bytes)
      } != null
    }.getOrDefault(false)
  }

  fun buildPdfBytes(
    report: InspectionReport,
    vehicle: Vehicle,
    strings: AppStrings,
    preferences: UserPreferences,
  ): ByteArray {
    val doc = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f

    val titlePaint = Paint().apply {
      color = Color.rgb(15, 23, 42)
      textSize = 18f
      isFakeBoldText = true
    }
    val headerPaint = Paint().apply {
      color = Color.rgb(30, 64, 175)
      textSize = 12f
      isFakeBoldText = true
    }
    val bodyPaint = Paint().apply {
      color = Color.rgb(30, 41, 59)
      textSize = 10f
    }
    val dividerPaint = Paint().apply {
      color = Color.rgb(203, 213, 225)
      strokeWidth = 1f
    }

    var pageNumber = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var y = margin + 10f

    fun ensureSpace(needed: Float) {
      if (y > pageHeight - margin - needed) {
        doc.finishPage(page)
        pageNumber += 1
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        y = margin + 10f
      }
    }

    fun drawWrappedLine(text: String, x: Float, paint: Paint) {
      val words = text.split(' ')
      val line = StringBuilder()
      val maxWidth = pageWidth - margin - x
      for (word in words) {
        val candidate = if (line.isEmpty()) word else "$line $word"
        if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
          ensureSpace(16f)
          canvas.drawText(line.toString(), x, y, paint)
          y += 13f
          line.clear()
          line.append(word)
        } else {
          if (line.isNotEmpty()) line.append(' ')
          line.append(word)
        }
      }
      if (line.isNotEmpty()) {
        ensureSpace(16f)
        canvas.drawText(line.toString(), x, y, paint)
        y += 13f
      }
    }

    canvas.drawText("${strings.inspectionTitle}: ${report.title}", margin, y, titlePaint)
    y += 20f
    canvas.drawText(
      "${vehicle.displayTitle} (${vehicle.modelYear}) • ${vehicle.registrationPlate}",
      margin,
      y,
      bodyPaint,
    )
    y += 15f
    val dateStr = FormattingUtils.formatDate(report.inspectedAtMillis, preferences.language, preferences.numeralStyle)
    val odoStr = FormattingUtils.formatDistance(
      report.odometerKm,
      preferences.distanceUnit,
      strings.unitKm,
      strings.unitMi,
      preferences.numeralStyle,
    )
    canvas.drawText(
      "$dateStr  |  $odoStr  |  ${strings.inspectionScoreLabel}: ${report.scorePercent}%",
      margin,
      y,
      headerPaint,
    )
    y += 14f
    if (report.inspectorOrSeller.isNotBlank()) {
      canvas.drawText("${strings.inspectionPartyLabel}: ${report.inspectorOrSeller}", margin, y, bodyPaint)
      y += 14f
    }
    canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
    y += 16f

    val modelSpecificItems = InspectionChecklistCatalog.buildModelSpecificItems(vehicle, preferences.language)
    val hasModelSpecificStatuses = report.itemStatuses.keys.any {
      it.startsWith(InspectionChecklistCatalog.MODEL_SPEC_PREFIX)
    }
    if (hasModelSpecificStatuses && modelSpecificItems.isNotEmpty()) {
      ensureSpace(40f)
      canvas.drawText(strings.inspCatModelSpecific, margin, y, headerPaint)
      y += 14f
      for (spec in modelSpecificItems) {
        val status = report.itemStatuses[spec.key] ?: InspectionStatus.PASS
        val statusText = strings.inspectionStatusLabel(status)
        drawWrappedLine("• ${spec.label} — [$statusText]", margin + 8f, bodyPaint)
      }
      y += 6f
    }

    val grouped = InspectionChecklistCatalog.items.groupBy { it.category }
    for ((cat, defs) in grouped) {
      ensureSpace(40f)
      canvas.drawText(strings.inspectionCategoryLabel(cat), margin, y, headerPaint)
      y += 14f
      for (def in defs) {
        val status = report.itemStatuses[def.key] ?: InspectionStatus.PASS
        val statusText = strings.inspectionStatusLabel(status)
        drawWrappedLine("• ${strings.inspectionItemLabel(def.key)} — [$statusText]", margin + 8f, bodyPaint)
      }
      y += 6f
    }

    if (report.notes.isNotBlank()) {
      ensureSpace(30f)
      canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
      y += 16f
      canvas.drawText(strings.commonNotes, margin, y, headerPaint)
      y += 14f
      report.notes.lines().forEach { noteLine ->
        if (noteLine.isNotBlank()) {
          drawWrappedLine(noteLine, margin + 4f, bodyPaint)
        }
      }
    }

    doc.finishPage(page)
    val bos = ByteArrayOutputStream()
    doc.writeTo(bos)
    doc.close()
    return bos.toByteArray()
  }
}
