package com.nibrascode.araba.core.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.TripType
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpenseReportExporter @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  fun buildCsv(
    items: List<UnifiedExpenseItem>,
    strings: AppStrings,
    preferences: UserPreferences,
    trips: List<TripLog> = emptyList(),
  ): String {
    val sb = StringBuilder()
    sb.appendLine("Date,Vehicle,Category,Title,Amount,Currency,OdometerKm,Source")
    for (item in items) {
      val dateStr = FormattingUtils.formatDate(item.dateMillis, preferences.language, preferences.numeralStyle)
      val catLabel = strings.expenseCategoryLabel(item.category)
      sb.append(csvEscape(dateStr)).append(',')
      sb.append(csvEscape(item.vehicleName)).append(',')
      sb.append(csvEscape(catLabel)).append(',')
      sb.append(csvEscape(item.title)).append(',')
      sb.append(item.amount).append(',')
      sb.append(item.currency.code).append(',')
      sb.append(item.odometerKm?.toString() ?: "").append(',')
      sb.append(csvEscape(item.sourceType)).append('\n')
    }
    if (trips.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("TripDate,TripTitle,TripType,DistanceKm,ExtraCosts,Currency,Notes")
      for (t in trips) {
        val dateStr = FormattingUtils.formatDate(t.startDateMillis, preferences.language, preferences.numeralStyle)
        sb.append(csvEscape(dateStr)).append(',')
        sb.append(csvEscape(t.title)).append(',')
        sb.append(csvEscape(strings.tripTypeLabel(t.tripType))).append(',')
        sb.append(t.distanceKm).append(',')
        sb.append(t.extraCosts).append(',')
        sb.append(t.currency.code).append(',')
        sb.append(csvEscape(t.notes)).append('\n')
      }
    }
    return sb.toString()
  }

  suspend fun exportCsvToUri(
    uri: Uri,
    items: List<UnifiedExpenseItem>,
    strings: AppStrings,
    preferences: UserPreferences,
    trips: List<TripLog> = emptyList(),
  ): Boolean = withContext(Dispatchers.IO) {
    val csv = buildCsv(items, strings, preferences, trips)
    runCatching {
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(csv.toByteArray(Charsets.UTF_8))
      } != null
    }.getOrDefault(false)
  }

  suspend fun exportPdfToUri(
    uri: Uri,
    reportTitle: String,
    items: List<UnifiedExpenseItem>,
    strings: AppStrings,
    preferences: UserPreferences,
    trips: List<TripLog> = emptyList(),
  ): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val pdfBytes = buildPdfBytes(reportTitle, items, strings, preferences, trips)
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(pdfBytes)
      } != null
    }.getOrDefault(false)
  }

  fun buildPdfBytes(
    reportTitle: String,
    items: List<UnifiedExpenseItem>,
    strings: AppStrings,
    preferences: UserPreferences,
    trips: List<TripLog> = emptyList(),
  ): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f

    val titlePaint = Paint().apply {
      color = Color.rgb(15, 23, 42)
      textSize = 18f
      isFakeBoldText = true
    }
    val headerPaint = Paint().apply {
      color = Color.rgb(51, 65, 85)
      textSize = 11f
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
    var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var y = margin + 12f

    fun ensureSpace(needed: Float) {
      if (y > pageHeight - margin - needed) {
        document.finishPage(page)
        pageNumber += 1
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        y = margin + 12f
      }
    }

    fun drawPageHeader() {
      canvas.drawText(reportTitle, margin, y, titlePaint)
      y += 22f
      canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
      y += 18f
      val totalSum = items.sumOf { it.amount }
      val totalStr = FormattingUtils.formatCurrency(totalSum, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
      canvas.drawText("${strings.expenseTotalTitle}: $totalStr (${items.size})", margin, y, headerPaint)
      y += 16f
      if (trips.isNotEmpty()) {
        val bizKm = trips.filter { it.tripType == TripType.BUSINESS }.sumOf { it.distanceKm }
        val personalKm = trips.filter { it.tripType == TripType.PERSONAL }.sumOf { it.distanceKm }
        canvas.drawText(
          "${strings.tripTypeBusiness}: $bizKm km  |  ${strings.tripTypePersonal}: $personalKm km",
          margin,
          y,
          bodyPaint,
        )
        y += 16f
      }
      canvas.drawText("${strings.commonDate} | ${strings.expenseVehicleCol} | ${strings.expenseCategoryLabelShort} | ${strings.commonCost}", margin, y, headerPaint)
      y += 14f
    }

    drawPageHeader()

    for (item in items) {
      ensureSpace(24f)
      val dateStr = FormattingUtils.formatDate(item.dateMillis, preferences.language, preferences.numeralStyle)
      val costStr = FormattingUtils.formatCurrency(item.amount, item.currency, preferences.language, preferences.numeralStyle)
      val line = "$dateStr  |  ${item.vehicleName.take(18)}  |  ${strings.expenseCategoryLabel(item.category).take(14)}  |  $costStr  |  ${item.title.take(24)}"
      canvas.drawText(line, margin, y, bodyPaint)
      y += 16f
    }

    if (items.isNotEmpty()) {
      ensureSpace(40f)
      y += 8f
      canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
      y += 16f
      val byCategory = items.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
      for ((cat, sum) in byCategory) {
        ensureSpace(20f)
        val sumStr = FormattingUtils.formatCurrency(sum, preferences.defaultCurrency, preferences.language, preferences.numeralStyle)
        canvas.drawText("${strings.expenseCategoryLabel(cat)}: $sumStr", margin, y, bodyPaint)
        y += 14f
      }
    }

    document.finishPage(page)
    val bos = ByteArrayOutputStream()
    document.writeTo(bos)
    document.close()
    return bos.toByteArray()
  }

  private fun csvEscape(raw: String): String {
    val clean = raw.replace("\"", "\"\"")
    return "\"$clean\""
  }
}
