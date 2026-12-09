package com.nibrascode.araba.core.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.ResalePassportOptions
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleDocument
import com.nibrascode.araba.core.model.VehicleHealthReport
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ResalePassportExporter @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  suspend fun exportPassportPdfToUri(
    uri: Uri,
    vehicle: Vehicle,
    health: VehicleHealthReport,
    maintenanceRecords: List<MaintenanceRecord>,
    repairRecords: List<RepairRecord>,
    tireRecords: List<TireRecord>,
    documents: List<VehicleDocument>,
    options: ResalePassportOptions,
    strings: AppStrings,
    preferences: UserPreferences,
  ): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val bytes = buildPassportPdfBytes(
        vehicle = vehicle,
        health = health,
        maintenanceRecords = maintenanceRecords,
        repairRecords = repairRecords,
        tireRecords = tireRecords,
        documents = documents,
        options = options,
        strings = strings,
        preferences = preferences,
      )
      context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
    }.getOrDefault(false)
  }

  data class PassportLine(
    val text: String,
    val isHeader: Boolean = false,
    val isTitle: Boolean = false,
  )

  fun buildPassportLines(
    vehicle: Vehicle,
    health: VehicleHealthReport,
    maintenanceRecords: List<MaintenanceRecord>,
    repairRecords: List<RepairRecord>,
    tireRecords: List<TireRecord>,
    documents: List<VehicleDocument>,
    options: ResalePassportOptions,
    strings: AppStrings,
    preferences: UserPreferences,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<PassportLine> {
    val lines = mutableListOf<PassportLine>()
    lines += PassportLine("${strings.passportTitle} — ${vehicle.displayTitle} (${vehicle.modelYear})", isTitle = true)
    val generatedDate = FormattingUtils.formatDate(nowMillis, preferences.language, preferences.numeralStyle)
    lines += PassportLine("${strings.commonDate}: $generatedDate")

    // 1. Identity & Technical Profile
    lines += PassportLine(strings.profileTechnicalSpecs, isHeader = true)
    val plateText = if (options.maskPlateAndVin) maskTail(vehicle.registrationPlate) else vehicle.registrationPlate
    val vinText = if (vehicle.vin.isBlank()) "-" else if (options.maskPlateAndVin) maskTail(vehicle.vin) else vehicle.vin
    lines += PassportLine("${strings.regPlate}: $plateText   |   ${strings.regVin}: $vinText")
    val odoStr = FormattingUtils.formatDistance(vehicle.currentOdometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
    lines += PassportLine("${strings.dashboardCurrentOdometer}: $odoStr   |   ${strings.regFuelType}: ${strings.fuelLabel(vehicle.fuelType)}   |   ${strings.regTransmission}: ${strings.transmissionLabel(vehicle.transmission)}")
    if (options.includeFinancialCosts && vehicle.purchasePrice != null) {
      val price = FormattingUtils.formatCurrency(vehicle.purchasePrice, vehicle.currency, preferences.language, preferences.numeralStyle)
      lines += PassportLine("${strings.regPurchasePrice}: $price")
    }

    // 2. Vehicle Health Summary
    lines += PassportLine("${strings.healthTitle}: ${strings.healthStateLabel(health.overallState)}", isHeader = true)
    for (area in health.areas) {
      lines += PassportLine("• ${strings.healthAreaLabel(area.area)}: ${strings.healthStateLabel(area.state)} (${strings.healthDetailLabel(area.detailKey)})")
    }

    // 3. Maintenance History
    lines += PassportLine("${strings.maintTabHistory} (${maintenanceRecords.size})", isHeader = true)
    if (maintenanceRecords.isEmpty()) {
      lines += PassportLine("—")
    } else {
      for (rec in maintenanceRecords.take(30)) {
        val date = FormattingUtils.formatDate(rec.serviceDateMillis, preferences.language, preferences.numeralStyle)
        val dist = FormattingUtils.formatDistance(rec.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
        val label = rec.customTitle.ifBlank { strings.maintenanceItemLabel(rec.itemType) }
        val ws = if (options.includeWorkshops && rec.workshop.isNotBlank()) " | ${rec.workshop}" else ""
        val cost = if (options.includeFinancialCosts && rec.cost > 0) {
          " | ${FormattingUtils.formatCurrency(rec.cost, rec.currency, preferences.language, preferences.numeralStyle)}"
        } else ""
        lines += PassportLine("$date | $dist | $label$ws$cost")
      }
    }

    // 4. Repair History
    lines += PassportLine("${strings.repairTitle} (${repairRecords.size})", isHeader = true)
    if (repairRecords.isEmpty()) {
      lines += PassportLine("—")
    } else {
      for (rep in repairRecords.take(20)) {
        val date = FormattingUtils.formatDate(rep.dateMillis, preferences.language, preferences.numeralStyle)
        val dist = FormattingUtils.formatDistance(rep.odometerKm, preferences.distanceUnit, strings.unitKm, strings.unitMi, preferences.numeralStyle)
        val ws = if (options.includeWorkshops && rep.workshop.isNotBlank()) " | ${rep.workshop}" else ""
        val cost = if (options.includeFinancialCosts && rep.totalCost > 0) {
          " | ${FormattingUtils.formatCurrency(rep.totalCost, rep.currency, preferences.language, preferences.numeralStyle)}"
        } else ""
        lines += PassportLine("$date | $dist | ${rep.problemDescription}$ws$cost")
      }
    }

    // 5. Tire & Document Status Summary
    lines += PassportLine("${strings.tireTitle} (${tireRecords.size})", isHeader = true)
    if (tireRecords.isEmpty()) {
      lines += PassportLine("—")
    } else {
      for (tire in tireRecords.take(10)) {
        val date = FormattingUtils.formatDate(tire.dateMillis, preferences.language, preferences.numeralStyle)
        lines += PassportLine("$date | ${strings.tireActionLabel(tire.actionType)} | ${tire.brand} ${tire.size} | ${strings.tireConditionLabel(tire.conditionStatus)}")
      }
    }

    lines += PassportLine("${strings.docTitle} (${documents.size})", isHeader = true)
    if (documents.isEmpty()) {
      lines += PassportLine("—")
    } else {
      for (doc in documents.take(15)) {
        val exp = doc.expiryDateMillis?.let {
          FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)
        } ?: "-"
        lines += PassportLine("• ${strings.documentCategoryLabel(doc.category)}: ${doc.title} (${strings.docExpiryDateLabel}: $exp)")
      }
    }

    return lines
  }

  fun buildPassportPdfBytes(
    vehicle: Vehicle,
    health: VehicleHealthReport,
    maintenanceRecords: List<MaintenanceRecord>,
    repairRecords: List<RepairRecord>,
    tireRecords: List<TireRecord>,
    documents: List<VehicleDocument>,
    options: ResalePassportOptions,
    strings: AppStrings,
    preferences: UserPreferences,
  ): ByteArray {
    val lines = buildPassportLines(
      vehicle = vehicle,
      health = health,
      maintenanceRecords = maintenanceRecords,
      repairRecords = repairRecords,
      tireRecords = tireRecords,
      documents = documents,
      options = options,
      strings = strings,
      preferences = preferences,
    )

    val pdf = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f

    val titlePaint = Paint().apply {
      color = Color.rgb(15, 23, 42)
      textSize = 18f
      isFakeBoldText = true
    }
    val sectionPaint = Paint().apply {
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

    var pageNum = 1
    var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
    var canvas = page.canvas
    var y = margin + 12f

    fun ensureSpace(needed: Float) {
      if (y + needed > pageHeight - margin) {
        pdf.finishPage(page)
        pageNum += 1
        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        canvas = page.canvas
        y = margin + 12f
      }
    }

    lines.forEachIndexed { index, line ->
      val paint = when {
        line.isTitle -> titlePaint
        line.isHeader -> sectionPaint
        else -> bodyPaint
      }
      val step = when {
        line.isTitle -> 22f
        line.isHeader -> 18f
        else -> 15f
      }
      if (line.isHeader && index > 0) {
        y += 6f
      }
      ensureSpace(step)
      canvas.drawText(line.text.take(92), margin, y, paint)
      y += step
      if (index == 1) {
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 16f
      }
    }

    pdf.finishPage(page)
    val bos = ByteArrayOutputStream()
    pdf.writeTo(bos)
    pdf.close()
    return bos.toByteArray()
  }

  private fun maskTail(value: String): String {
    if (value.length <= 4) return "****"
    return "${value.take(3)}***${value.takeLast(2)}"
  }
}
