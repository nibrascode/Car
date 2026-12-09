package com.nibrascode.araba.data.repository

import android.graphics.Bitmap
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelAnalyticsSummary
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.scanner.ParsedReceiptResult
import com.nibrascode.araba.data.calculator.ModelSpecificKnowledgeBase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import org.json.JSONObject

data class AiChatTurn(
  val isUser: Boolean,
  val text: String,
)

data class DashboardLightDiagnosisResult(
  val matchedLightId: String,
  val secondaryLightIds: List<String> = emptyList(),
  val detectedLightName: String,
  val severity: WarningSeverity,
  val canDriveSafely: Boolean,
  val confidenceLevel: String = "MEDIUM",
  val urgencyWindow: String = "",
  val combinedFaultPattern: String = "",
  val meaningSummary: String,
  val likelyCauses: List<String>,
  val immediateActions: List<String>,
  val workshopVerification: String,
)

data class VehicleDamageDiagnosisResult(
  val detectedArea: String,
  val severity: WarningSeverity,
  val canDriveSafely: Boolean,
  val confidenceLevel: String = "MEDIUM",
  val urgencyWindow: String = "",
  val visualFindings: String,
  val likelyCauses: List<String>,
  val immediateActions: List<String>,
  val workshopVerification: String,
)

internal object AiPromptAndSchemaSupport {
  private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
  private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
  private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

  val KNOWN_LIGHT_IDS = listOf(
    "oil_pressure",
    "coolant_temp",
    "brake_system",
    "battery",
    "check_engine",
    "airbag",
    "abs",
    "steering",
    "epc",
    "dpf",
    "tpms",
    "esc",
    "other",
  )

  fun buildSystemInstruction(): Content = content {
    text(
      """
      You are CarCare Automotive Assistant, a grounded vehicle maintenance, symptom-triage, and ownership advisor.
      Follow these rules strictly:
      1. Respond strictly in the user's selected app language specified in the context.
      2. Clearly separate:
         - Confirmed Vehicle Records (from the supplied vehicle profile, maintenance, fuel, repair, and health data)
         - User-Reported Symptoms
         - Possible Causes & Practical Next Checks
         - Unknown / Requires Certified Workshop Inspection
      3. Never claim certainty without OBD-II or physical workshop inspection. If safety-critical (brakes, steering, overheating, fuel leak, airbags), prioritize safety and advise professional inspection promptly.
      4. If an image is attached, treat it strictly as a visual cue (dashboard warning light, visible wear/leak, invoice/label) and explicitly state visual limits.
      5. Keep responses concise, structured, and actionable.
      """.trimIndent(),
    )
  }

  val dashLightSchema: Schema by lazy {
    Schema.obj(
      properties = mapOf(
        "matchedLightId" to Schema.enumeration(
          values = KNOWN_LIGHT_IDS,
          description = "Primary glowing dashboard warning symbol ID, or 'other'",
        ),
        "secondaryLightIds" to Schema.array(
          items = Schema.enumeration(values = KNOWN_LIGHT_IDS),
          description = "Any additional glowing warning symbol IDs visible simultaneously on the cluster (empty if only one)",
        ),
        "detectedLightName" to Schema.string(description = "Localized human-readable name of the warning symbol(s)"),
        "severity" to Schema.enumeration(
          values = listOf("CRITICAL_STOP", "CAUTION_SERVICE", "INFO_ADVISORY"),
          description = "Urgency severity level",
        ),
        "canDriveSafely" to Schema.boolean(description = "False if red/flashing critical warning requiring immediate stop"),
        "confidenceLevel" to Schema.enumeration(
          values = listOf("HIGH", "MEDIUM", "LOW"),
          description = "Visual recognition confidence based on image sharpness, angle, and clarity",
        ),
        "urgencyWindow" to Schema.string(description = "Localized concise action timeframe, e.g. 'Stop immediately / Tow' or 'Inspect within 48 hours'"),
        "combinedFaultPattern" to Schema.string(description = "If 2+ lights appear together (e.g. ABS + ESC, or Battery + Brake), explain the shared root fault; otherwise empty string"),
        "meaningSummary" to Schema.string(description = "Clear explanation of what this indicator means"),
        "likelyCauses" to Schema.array(
          items = Schema.string(),
          description = "2 to 4 likely mechanical or electrical causes for this specific vehicle",
        ),
        "immediateActions" to Schema.array(
          items = Schema.string(),
          description = "2 to 4 immediate actionable checks or safety steps",
        ),
        "workshopVerification" to Schema.string(description = "Exact diagnostic test a mechanic should perform"),
      ),
    )
  }

  val damageSchema: Schema by lazy {
    Schema.obj(
      properties = mapOf(
        "detectedArea" to Schema.string(description = "Component or area visible in photo (tire tread, brake rotor, oil leak, scratch/dent, spark plug, etc.)"),
        "severity" to Schema.enumeration(
          values = listOf("CRITICAL_STOP", "CAUTION_SERVICE", "INFO_ADVISORY"),
          description = "Urgency severity level",
        ),
        "canDriveSafely" to Schema.boolean(description = "False if unsafe to drive due to tire cord, brake damage, heavy leak, or safety defect"),
        "confidenceLevel" to Schema.enumeration(
          values = listOf("HIGH", "MEDIUM", "LOW"),
          description = "Visual recognition confidence based on lighting, focus, and view angle",
        ),
        "urgencyWindow" to Schema.string(description = "Localized concise timeframe for repair or inspection"),
        "visualFindings" to Schema.string(description = "Detailed visual assessment of condition shown in photo, noting visual limits"),
        "likelyCauses" to Schema.array(
          items = Schema.string(),
          description = "2 to 4 likely causes of the visible wear, leak, or damage",
        ),
        "immediateActions" to Schema.array(
          items = Schema.string(),
          description = "2 to 4 practical next steps",
        ),
        "workshopVerification" to Schema.string(description = "Recommended hands-on measurement or workshop check"),
      ),
    )
  }

  val receiptSchema: Schema by lazy {
    Schema.obj(
      properties = mapOf(
        "totalAmount" to Schema.double(description = "Total amount paid on the fuel receipt", nullable = true),
        "liters" to Schema.double(description = "Fuel volume in liters", nullable = true),
        "pricePerLiter" to Schema.double(description = "Price per liter of fuel", nullable = true),
        "odometerKm" to Schema.integer(description = "Odometer mileage in km if written or printed on receipt", nullable = true),
        "stationName" to Schema.string(description = "Fuel station brand or name (e.g. SOCAR, Azpetrol, Shell, Opet, Lukoil)", nullable = true),
      ),
      optionalProperties = listOf("totalAmount", "liters", "pricePerLiter", "odometerKm", "stationName"),
    )
  }

  fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  fun buildKnownModelRiskHint(vehicle: Vehicle?, language: AppLanguage): String {
    if (vehicle == null) return ""
    val (issues, checks) = ModelSpecificKnowledgeBase.lookup(
      makeRaw = vehicle.manufacturer,
      modelRaw = vehicle.model,
      year = vehicle.modelYear,
      fuel = vehicle.fuelType,
      transmission = vehicle.transmission,
      lang = language,
    )
    if (issues.isEmpty() && checks.isEmpty()) return ""
    return buildString {
      appendLine("Known Engineering Risks for ${vehicle.modelYear} ${vehicle.displayTitle}:")
      issues.take(3).forEach { appendLine("- $it") }
      checks.take(2).forEach { appendLine("- Check: $it") }
    }.trim()
  }

  fun buildVehicleContext(
    language: AppLanguage,
    vehicle: Vehicle?,
    schedules: List<MaintenanceSchedule>,
    repairs: List<RepairRecord>,
    fuelSummary: FuelAnalyticsSummary?,
    healthReport: VehicleHealthReport?,
  ): String = buildString {
    appendLine("Response Language: ${language.nativeName} (${language.code})")
    if (vehicle == null) {
      appendLine("Active Vehicle: None registered yet.")
    } else {
      appendLine("Active Vehicle: ${vehicle.modelYear} ${vehicle.displayTitle} (${vehicle.trim})")
      if (vehicle.assemblyCountry.isNotBlank()) {
        appendLine("Assembly / Production Country: ${vehicle.assemblyCountry}")
      }
      appendLine("Fuel Type: ${vehicle.fuelType.key}, Transmission: ${vehicle.transmission.key}, Engine: ${vehicle.engineType} ${vehicle.engineCapacityCc ?: ""}cc")
      appendLine("Current Odometer: ${vehicle.currentOdometerKm} km")
    }
    if (schedules.isNotEmpty()) {
      appendLine("Maintenance Schedules (${schedules.size}):")
      schedules.take(8).forEach { s ->
        appendLine("- ${s.customTitle.ifBlank { s.itemType.key }}: last=${s.lastServiceOdometerKm ?: "?"}km, next=${s.nextServiceMileageKm ?: "?"}km")
      }
    }
    if (repairs.isNotEmpty()) {
      appendLine("Recent Repairs (${repairs.size}):")
      repairs.take(5).forEach { r ->
        appendLine("- ${r.odometerKm}km [${r.systemCategory.key}]: ${r.problemDescription} -> ${r.confirmedDiagnosis.ifBlank { r.repairPerformed }}")
      }
    }
    if (fuelSummary != null && fuelSummary.hasConsistentData) {
      appendLine("Fuel Consumption: ${"%.1f".format(fuelSummary.averageLitersPer100Km ?: 0.0)} L/100km")
    }
    if (healthReport != null) {
      appendLine("Health Summary: ${healthReport.overallState.name}")
    }
  }

  fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
    val maxDim = 1280
    if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
    val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
  }

  fun parseDashboardLightResult(jsonStr: String): DashboardLightDiagnosisResult {
    val json = JSONObject(jsonStr)
    val lightId = json.optString("matchedLightId", "check_engine").let {
      if (it in KNOWN_LIGHT_IDS) it else "check_engine"
    }
    val secondaryIds = jsonArrayToList(json, "secondaryLightIds")
      .filter { it in KNOWN_LIGHT_IDS && it != lightId }
      .distinct()
    val confidence = normalizeConfidence(json.optString("confidenceLevel", "MEDIUM"))
    return DashboardLightDiagnosisResult(
      matchedLightId = lightId,
      secondaryLightIds = secondaryIds,
      detectedLightName = json.optString("detectedLightName").ifBlank { lightId },
      severity = parseSeverity(json.optString("severity")),
      canDriveSafely = json.optBoolean("canDriveSafely", true),
      confidenceLevel = confidence,
      urgencyWindow = json.optString("urgencyWindow"),
      combinedFaultPattern = json.optString("combinedFaultPattern"),
      meaningSummary = json.optString("meaningSummary"),
      likelyCauses = jsonArrayToList(json, "likelyCauses"),
      immediateActions = jsonArrayToList(json, "immediateActions"),
      workshopVerification = json.optString("workshopVerification"),
    )
  }

  fun parseVehicleDamageResult(jsonStr: String): VehicleDamageDiagnosisResult {
    val json = JSONObject(jsonStr)
    val confidence = normalizeConfidence(json.optString("confidenceLevel", "MEDIUM"))
    return VehicleDamageDiagnosisResult(
      detectedArea = json.optString("detectedArea"),
      severity = parseSeverity(json.optString("severity")),
      canDriveSafely = json.optBoolean("canDriveSafely", true),
      confidenceLevel = confidence,
      urgencyWindow = json.optString("urgencyWindow"),
      visualFindings = json.optString("visualFindings"),
      likelyCauses = jsonArrayToList(json, "likelyCauses"),
      immediateActions = jsonArrayToList(json, "immediateActions"),
      workshopVerification = json.optString("workshopVerification"),
    )
  }

  fun parseFuelReceiptResult(jsonStr: String): ParsedReceiptResult {
    val json = JSONObject(jsonStr)
    val totalAmount = if (json.isNull("totalAmount")) null else json.optDouble("totalAmount").takeIf { it > 0.0 && !it.isNaN() }
    val liters = if (json.isNull("liters")) null else json.optDouble("liters").takeIf { it > 0.0 && !it.isNaN() }
    val pricePerLiter = if (json.isNull("pricePerLiter")) null else json.optDouble("pricePerLiter").takeIf { it > 0.0 && !it.isNaN() }
    val odometerKm = if (json.isNull("odometerKm")) null else json.optInt("odometerKm", -1).takeIf { it in 100..2_000_000 }
    val station = if (json.isNull("stationName")) null else json.optString("stationName").takeIf { it.isNotBlank() }

    val resolvedPpl = pricePerLiter ?: if (liters != null && totalAmount != null && liters > 0.0) totalAmount / liters else null
    val resolvedLiters = liters ?: if (resolvedPpl != null && totalAmount != null && resolvedPpl > 0.0) totalAmount / resolvedPpl else null

    return ParsedReceiptResult(
      totalAmount = totalAmount,
      liters = resolvedLiters,
      pricePerLiter = resolvedPpl,
      odometerKm = odometerKm,
      stationHint = station,
      rawText = "",
    )
  }

  private fun normalizeConfidence(raw: String): String {
    val upper = raw.uppercase()
    return if (upper in listOf("HIGH", "MEDIUM", "LOW")) upper else "MEDIUM"
  }

  private fun parseSeverity(raw: String): WarningSeverity = when (raw.uppercase()) {
    "CRITICAL_STOP" -> WarningSeverity.CRITICAL_STOP
    "CAUTION_SERVICE" -> WarningSeverity.CAUTION_SERVICE
    else -> WarningSeverity.INFO_ADVISORY
  }

  private fun jsonArrayToList(json: JSONObject, key: String): List<String> {
    val arr = json.optJSONArray(key) ?: return emptyList()
    return (0 until arr.length()).mapNotNull { idx ->
      arr.optString(idx).takeIf { it.isNotBlank() }
    }
  }
}
