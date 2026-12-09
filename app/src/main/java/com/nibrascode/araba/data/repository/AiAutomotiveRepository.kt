package com.nibrascode.araba.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.nibrascode.araba.BuildConfig
import com.nibrascode.araba.core.firebase.FirebaseAvailability
import com.nibrascode.araba.core.i18n.LocalizedStringsProvider
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelAnalyticsSummary
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.OwnershipForecastSummary
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleComparisonMetrics
import com.nibrascode.araba.core.model.VehicleHealthReport
import com.nibrascode.araba.core.obd.ObdLiveTelemetry
import com.nibrascode.araba.core.scanner.ParsedReceiptResult
import com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog
import com.nibrascode.araba.data.calculator.ObdDtcCatalog
import com.nibrascode.araba.data.calculator.OemPartsCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "AiAutomotiveRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

@Singleton
class AiAutomotiveRepository @Inject constructor(
  private val firebaseAvailability: FirebaseAvailability,
  private val rateLimiter: AiRateLimiter,
  private val localizedStrings: LocalizedStringsProvider,
) {

  /** Model ids are configurable via gradle properties araba.ai.primaryModel / araba.ai.fallbackModel. */
  private val primaryModelName = BuildConfig.AI_PRIMARY_MODEL
  private val fallbackModelName = BuildConfig.AI_FALLBACK_MODEL

  val isConfigured: Boolean get() = firebaseAvailability.isConfigured

  /** Fails fast with a localized message when AI is not configured or the user is rate limited. */
  private suspend fun ensureAiAvailable() {
    if (!firebaseAvailability.isConfigured) {
      throw AiUnavailableException(localizedStrings.current().privacy.aiNotConfigured)
    }
    if (!rateLimiter.tryAcquire()) {
      throw AiUnavailableException(localizedStrings.current().privacy.aiRateLimited)
    }
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = AiPromptAndSchemaSupport.buildSystemInstruction(),
    )

  private val primaryModel by lazy { createModel(primaryModelName, ThinkingLevel.LOW) }
  private val fallbackModel by lazy { createModel(fallbackModelName, ThinkingLevel.MINIMAL) }

  private fun createStructuredModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
    )

  private val primaryDashLightModel by lazy {
    createStructuredModel(primaryModelName, ThinkingLevel.LOW, AiPromptAndSchemaSupport.dashLightSchema)
  }
  private val fallbackDashLightModel by lazy {
    createStructuredModel(fallbackModelName, ThinkingLevel.MINIMAL, AiPromptAndSchemaSupport.dashLightSchema)
  }
  private val primaryDamageModel by lazy {
    createStructuredModel(primaryModelName, ThinkingLevel.LOW, AiPromptAndSchemaSupport.damageSchema)
  }
  private val fallbackDamageModel by lazy {
    createStructuredModel(fallbackModelName, ThinkingLevel.MINIMAL, AiPromptAndSchemaSupport.damageSchema)
  }
  private val primaryReceiptModel by lazy {
    createStructuredModel(primaryModelName, ThinkingLevel.LOW, AiPromptAndSchemaSupport.receiptSchema)
  }
  private val fallbackReceiptModel by lazy {
    createStructuredModel(fallbackModelName, ThinkingLevel.MINIMAL, AiPromptAndSchemaSupport.receiptSchema)
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T =
    runWithFallback({ primaryModel }, { fallbackModel }, block)

  private suspend fun <T> runWithFallback(
    primary: () -> GenerativeModel,
    fallback: () -> GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    ensureAiAvailable()
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary()) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!AiPromptAndSchemaSupport.isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback()) }
  }

  private suspend fun FlowCollector<String>.streamTextPrompt(
    prompt: String,
    emptyError: String,
  ) {
    val finalText = runWithFallback { model ->
      val accumulated = StringBuilder()
      model.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
      accumulated.toString()
    }
    if (finalText.isBlank()) throw IllegalStateException(emptyError)
  }

  private suspend fun FlowCollector<String>.streamContentPrompt(
    payload: Content,
    emptyError: String,
  ) {
    val finalText = runWithFallback { model ->
      val accumulated = StringBuilder()
      model.generateContentStream(payload).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
      accumulated.toString()
    }
    if (finalText.isBlank()) throw IllegalStateException(emptyError)
  }

  suspend fun analyzeDashboardLightPhoto(
    bitmap: Bitmap,
    vehicle: Vehicle?,
    language: AppLanguage,
    userContextNote: String = "",
  ): DashboardLightDiagnosisResult {
    val scaled = AiPromptAndSchemaSupport.scaleDownIfNeeded(bitmap)
    val vehicleLabel = vehicle?.let {
      "${it.modelYear} ${it.displayTitle} (${it.fuelType.key}, ${it.transmission.key}, ${it.currentOdometerKm} km)"
    } ?: "Unspecified vehicle"
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val promptText = buildString {
      appendLine("Analyze this car instrument cluster / dashboard warning light photograph.")
      appendLine("Write ALL localized text fields strictly in ${language.nativeName} (${language.code}), keeping confidenceLevel as HIGH/MEDIUM/LOW.")
      appendLine("Vehicle context: $vehicleLabel.")
      if (modelRisks.isNotBlank()) appendLine(modelRisks)
      if (userContextNote.isNotBlank()) appendLine("Driver symptom/context note: $userContextNote")
      appendLine("Identify the primary warning light (matchedLightId) and any additional simultaneous warning lights (secondaryLightIds) in [${AiPromptAndSchemaSupport.KNOWN_LIGHT_IDS.joinToString(", ")}].")
      appendLine("If 2+ lights appear together (e.g. ABS+ESC or Battery+Coolant/Brake) or the driver reports flashing light / limp mode, populate combinedFaultPattern accurately. Specify urgencyWindow, confidenceLevel, practical causes tailored to this exact powertrain, and exact workshop tests.")
    }
    val payload = content {
      image(scaled)
      text(promptText)
    }
    val jsonStr = runWithFallback({ primaryDashLightModel }, { fallbackDashLightModel }) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(payload).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
      buffer.toString()
    }
    if (jsonStr.isBlank()) throw IllegalStateException("Empty response from vision model")
    return AiPromptAndSchemaSupport.parseDashboardLightResult(jsonStr)
  }

  suspend fun analyzeVehicleDamagePhoto(
    bitmap: Bitmap,
    vehicle: Vehicle?,
    language: AppLanguage,
    userContextNote: String = "",
  ): VehicleDamageDiagnosisResult {
    val scaled = AiPromptAndSchemaSupport.scaleDownIfNeeded(bitmap)
    val vehicleLabel = vehicle?.let {
      "${it.modelYear} ${it.displayTitle} (${it.fuelType.key}, ${it.transmission.key}, ${it.currentOdometerKm} km)"
    } ?: "Unspecified vehicle"
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val promptText = buildString {
      appendLine("Inspect this automotive photo (exterior scratch/dent, tire wear, brake rotor/pad, spark plug, or fluid leak).")
      appendLine("Write ALL localized text fields strictly in ${language.nativeName} (${language.code}), keeping confidenceLevel as HIGH/MEDIUM/LOW.")
      appendLine("Vehicle context: $vehicleLabel.")
      if (modelRisks.isNotBlank()) appendLine(modelRisks)
      if (userContextNote.isNotBlank()) appendLine("Driver inspection focus/symptom: $userContextNote")
      appendLine("Assess severity, whether it is safe to drive, confidenceLevel, urgencyWindow, what is visually visible (honestly noting any lighting/angle ambiguity), likely mechanical or physical causes, immediate steps, and workshop measurements.")
    }
    val payload = content {
      image(scaled)
      text(promptText)
    }
    val jsonStr = runWithFallback({ primaryDamageModel }, { fallbackDamageModel }) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(payload).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
      buffer.toString()
    }
    if (jsonStr.isBlank()) throw IllegalStateException("Empty response from vision model")
    return AiPromptAndSchemaSupport.parseVehicleDamageResult(jsonStr)
  }

  fun streamInspectionNegotiationAdvice(
    language: AppLanguage,
    vehicle: Vehicle?,
    evaluationSummaryText: String,
    flaggedItemsText: String,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), emptyList(), null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val prompt = buildString {
      appendLine(contextBlock)
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      appendLine()
      appendLine("Pre-Purchase Inspection Evaluation:")
      appendLine(evaluationSummaryText)
      if (flaggedItemsText.isNotBlank()) {
        appendLine()
        appendLine("Flagged (Attention / Fail) Items:")
        appendLine(flaggedItemsText)
      }
      appendLine()
      appendLine("Task: Write a crisp, practical pre-purchase Buy / Negotiate / Walk Away verdict strictly in ${language.nativeName} (${language.code}). Give 3 short sections: 1) Clear Verdict & Why, 2) Top Expensive Risks Found, 3) Exact Negotiation Leverage / Workshop Confirmation Steps.")
    }
    streamTextPrompt(prompt, "Model returned an empty verdict.")
  }

  fun streamObdDtcDiagnosis(
    language: AppLanguage,
    vehicle: Vehicle?,
    dtcCodes: List<String>,
    telemetry: ObdLiveTelemetry? = null,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), emptyList(), null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val decodedBlock = dtcCodes.mapNotNull { code ->
      ObdDtcCatalog.decode(code, AppLanguage.ENGLISH)?.let { d ->
        "- ${d.code} [${d.system}, ${d.severity.name}]: ${d.title} | Likely causes: ${d.causeSummary}"
      }
    }.joinToString("\n")

    val telemetryBlock = telemetry?.let { t ->
      buildString {
        appendLine("Live OBD-II Telemetry Snapshot:")
        t.rpm?.let { appendLine("- Engine RPM: $it") }
        t.speedKmh?.let { appendLine("- Vehicle Speed: $it km/h") }
        t.coolantTempC?.let { appendLine("- Coolant Temp: $it °C") }
        t.intakeTempC?.let { appendLine("- Intake Air Temp: $it °C") }
        t.throttlePercent?.let { appendLine("- Throttle Position: $it%") }
        t.batteryVoltageV?.let { appendLine("- Battery/Alternator Voltage: ${"%.2f".format(it)} V") }
        t.engineLoadPercent?.let { appendLine("- Calculated Engine Load: $it%") }
        t.stftPercent?.let { appendLine("- Short-Term Fuel Trim (STFT): ${"%.1f".format(it)}%") }
        t.ltftPercent?.let { appendLine("- Long-Term Fuel Trim (LTFT): ${"%.1f".format(it)}%") }
      }.trim()
    }

    val prompt = buildString {
      appendLine(contextBlock)
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      if (!telemetryBlock.isNullOrBlank()) { appendLine(); appendLine(telemetryBlock) }
      appendLine()
      appendLine("Active / Queried OBD-II Trouble Codes (DTC):")
      appendLine(decodedBlock.ifBlank { dtcCodes.joinToString(", ") })
      appendLine()
      appendLine("Task: Write an authoritative, workshop-ready OBD-II root-cause diagnosis strictly in ${language.nativeName} (${language.code}). Correlate ALL supplied trouble codes with live telemetry (e.g. battery voltage, STFT/LTFT, coolant temp) and this specific vehicle's known weak points. Organize concisely into: 1) Safety & Drivability Verdict, 2) Top Correlated Root Causes for This Model, 3) Exact DIY & Workshop Verification Tests (multimeter/smoke/pressure/oscilloscope).")
    }
    streamTextPrompt(prompt, "Model returned an empty OBD diagnosis.")
  }

  fun streamVoiceOrSoundDiagnosis(
    language: AppLanguage,
    userPrompt: String,
    vehicle: Vehicle?,
    acousticSummary: String? = null,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), emptyList(), null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val prompt = buildString {
      appendLine(contextBlock)
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      if (!acousticSummary.isNullOrBlank()) {
        appendLine()
        appendLine("Measured Microphone Engine Acoustics:")
        appendLine(acousticSummary)
      }
      appendLine()
      appendLine("Driver Spoken Question / Sound Check Request:")
      appendLine(userPrompt)
      appendLine()
      appendLine("Keep the reply clear, practical, and easy to understand if read aloud while parked/driving (max 5-7 concise sentences). Include safety guidance if urgent.")
    }
    streamTextPrompt(prompt, "Model returned an empty response.")
  }

  fun streamDiagnosis(
    language: AppLanguage,
    userPrompt: String,
    history: List<AiChatTurn>,
    vehicle: Vehicle?,
    schedules: List<MaintenanceSchedule>,
    repairs: List<RepairRecord>,
    fuelSummary: FuelAnalyticsSummary?,
    healthReport: VehicleHealthReport?,
    attachedBitmap: Bitmap? = null,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, schedules, repairs, fuelSummary, healthReport)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val chatHistory = history.takeLast(8).map { turn ->
      content(role = if (turn.isUser) "user" else "model") { text(turn.text) }
    }
    val fullUserContent = content("user") {
      val riskSection = if (modelRisks.isNotBlank()) "\n\n$modelRisks" else ""
      text("$contextBlock$riskSection\n\nUser Question / Symptoms:\n$userPrompt")
      if (attachedBitmap != null) image(AiPromptAndSchemaSupport.scaleDownIfNeeded(attachedBitmap))
    }
    val finalText = runWithFallback { model ->
      val chat = model.startChat(history = chatHistory)
      val accumulated = StringBuilder()
      chat.sendMessageStream(fullUserContent).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
      accumulated.toString()
    }
    if (finalText.isBlank()) throw IllegalStateException("Model returned an empty response.")
  }

  suspend fun generateModelAdvisory(
    language: AppLanguage,
    vehicle: Vehicle,
    schedules: List<MaintenanceSchedule>,
    repairs: List<RepairRecord>,
  ): Result<String> = runCatching {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, schedules, repairs, null, null)
    val prompt = """
      $contextBlock

      Task:
      Write a concise, clearly structured reliability & buyer/owner attention briefing strictly in ${language.nativeName} (${language.code}) for this exact vehicle (${vehicle.modelYear} ${vehicle.displayTitle}, assembled in ${vehicle.assemblyCountry.ifBlank { "unspecified country" }}, ${vehicle.currentOdometerKm} km).
      Include 3 brief bulleted sections:
      1) Known Weak Points & Common Issues for this make/model/year/powertrain and production origin.
      2) Key Preventive Checks to Watch at ${vehicle.currentOdometerKm} km.
      3) Practical Fluid / Inspection Intervals to stay safe.
    """.trimIndent()
    val response = runWithFallback { model -> model.generateContent(prompt) }
    response.text?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("Empty advisory response")
  }

  fun streamHealthAndServicePlan(
    language: AppLanguage,
    vehicle: Vehicle?,
    healthReport: VehicleHealthReport?,
    schedules: List<MaintenanceSchedule>,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, schedules, emptyList(), null, healthReport)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val oilGuide = vehicle?.let { AutoCareOilAndAttentionCatalog.recommendForVehicle(it, language) }
    val areasText = healthReport?.areas.orEmpty().joinToString("\n") { a ->
      "- ${a.area.name}: ${a.state.name} (${a.detailKey}, kmRemaining=${a.kmRemaining}, daysRemaining=${a.daysRemaining})"
    }
    val prompt = buildString {
      appendLine(contextBlock)
      if (healthReport != null) appendLine("Health Score: ${healthReport.overallScorePercent}% (${healthReport.overallState.name})")
      if (areasText.isNotBlank()) { appendLine("Evaluated Vehicle Areas:"); appendLine(areasText) }
      if (oilGuide != null) {
        appendLine("Engine Oil Spec: ${oilGuide.engineOilInterval} | ${oilGuide.engineOilSpec}")
        appendLine("Gearbox Oil Spec: ${oilGuide.gearboxOilInterval} | ${oilGuide.gearboxOilSpec}")
      }
      if (modelRisks.isNotBlank()) appendLine(modelRisks)
      appendLine()
      appendLine("Task: Write a crisp, prioritized Vehicle Health & Preventive Action Plan strictly in ${language.nativeName} (${language.code}). Order strictly by: 1) Immediate Red/Overdue Fixes, 2) Upcoming 1,000–5,000 km Fluid & Filter Actions tailored to this model's specs, 3) Model-Specific Preventive Checks to prevent expensive failures.")
    }
    streamTextPrompt(prompt, "Model returned an empty health plan.")
  }

  fun streamRepairPatternAudit(
    language: AppLanguage,
    vehicle: Vehicle?,
    repairs: List<RepairRecord>,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), repairs, null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val repairBreakdown = repairs.take(12).joinToString("\n") { r ->
      "- ${r.odometerKm}km [${r.systemCategory.key}] '${r.problemDescription}' | symptoms='${r.symptoms}' | diag='${r.confirmedDiagnosis}' | labor=${r.laborCost} parts=${r.partsCost} ${r.currency.code}"
    }
    val prompt = buildString {
      appendLine(contextBlock)
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      if (repairBreakdown.isNotBlank()) {
        appendLine()
        appendLine("Logged Repair History (${repairs.size} total):")
        appendLine(repairBreakdown)
      }
      appendLine()
      appendLine("Task: Perform a Root-Cause & Cost-Efficiency Audit of this vehicle's repair history strictly in ${language.nativeName} (${language.code}). Address: 1) Recurring Fault Clusters & Root Causes (check if multiple repairs trace to one unaddressed root defect or known model issue), 2) Cost & Parts-Quality Check, 3) Preventive Steps so the same component stops failing.")
    }
    streamTextPrompt(prompt, "Model returned an empty repair audit.")
  }

  suspend fun extractFuelReceiptWithAi(
    bitmap: Bitmap,
    language: AppLanguage,
  ): ParsedReceiptResult {
    val scaled = AiPromptAndSchemaSupport.scaleDownIfNeeded(bitmap)
    val payload = content {
      image(scaled)
      text(
        "Read this fuel/gas station receipt (could be Azerbaijani, Turkish, Russian, Arabic, or English). Extract exact totalAmount paid, fuel volume in liters, pricePerLiter, stationName, and odometerKm if present. Output null for any field not visible. User language: ${language.nativeName}.",
      )
    }
    val jsonStr = runWithFallback({ primaryReceiptModel }, { fallbackReceiptModel }) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(payload).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
      buffer.toString()
    }
    if (jsonStr.isBlank()) throw IllegalStateException("Empty response from receipt AI model")
    return AiPromptAndSchemaSupport.parseFuelReceiptResult(jsonStr)
  }

  fun streamOemPartsLookup(
    language: AppLanguage,
    vehicle: Vehicle?,
    searchFilter: String = "",
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), emptyList(), null, null)
    val oemHint = OemPartsCatalog.recommendForVehicle(vehicle)
    val prompt = buildString {
      appendLine(contextBlock)
      appendLine("Closest platform baseline: ${oemHint.platformTitle} | Oil filter baseline: ${oemHint.oilFilterCode}")
      if (searchFilter.isNotBlank()) appendLine("User specific part query: $searchFilter")
      appendLine()
      appendLine(
        "Task: Provide a practical OEM Consumables & Spare Parts Reference strictly in ${language.nativeName} (${language.code}) for this exact vehicle. List: 1) Engine Oil Viscosity + Capacity (liters) + OEM/Mann/Mahle Oil Filter reference, 2) Air & Cabin Filter specs, 3) Spark Plugs / Glow Plugs (torque/gap), 4) Battery group/Ah/CCA & Wiper sizes, 5) Braking/Coolant fluid spec. Always remind user to confirm exact VIN fitment with parts supplier before purchase if chassis split exists.",
      )
    }
    streamTextPrompt(prompt, "Model returned an empty OEM lookup.")
  }

  fun streamOwnershipCostForecast(
    language: AppLanguage,
    vehicle: Vehicle?,
    forecast: OwnershipForecastSummary,
    repairs: List<RepairRecord>,
    repairSpend12M: Double,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), repairs, null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val currencyCode = vehicle?.currency?.code ?: "USD"
    val dueLabels = forecast.dueItemTypesNext6M.joinToString(", ") { it.key }
    val prompt = buildString {
      appendLine(contextBlock)
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      appendLine()
      appendLine("Computed Ownership Forecast & Spend Telemetry:")
      appendLine("- Estimated Monthly Distance: ${forecast.estimatedMonthlyKm} km/mo")
      appendLine("- Projected 6-Month Fuel/EV: ${"%.2f".format(forecast.projectedFuelCost6M)} $currencyCode | Maint: ${"%.2f".format(forecast.projectedMaintenanceCost6M)} $currencyCode")
      appendLine("- Projected 12-Month Fuel/EV: ${"%.2f".format(forecast.projectedFuelCost12M)} $currencyCode | Maint: ${"%.2f".format(forecast.projectedMaintenanceCost12M)} $currencyCode")
      appendLine("- Recent 12-Month Repair Outlays: ${"%.2f".format(repairSpend12M)} $currencyCode")
      if (dueLabels.isNotBlank()) appendLine("- Scheduled Services Due Next 6 Months (${forecast.estimatedDueItemsNext6M}): $dueLabels")
      appendLine()
      appendLine("Task: Write a crisp, numbers-driven Ownership Cost & Savings Plan strictly in ${language.nativeName} (${language.code}). Cover: 1) Budget Reality & Biggest Cost Driver for this vehicle, 2) High-Cost Mileage Risks coming up for this exact model, 3) Concrete Preventive Actions to cut annual running & repair expenses.")
    }
    streamTextPrompt(prompt, "Model returned an empty forecast briefing.")
  }

  fun streamFleetComparisonVerdict(
    language: AppLanguage,
    metricsList: List<VehicleComparisonMetrics>,
  ): Flow<String> = flow {
    val fleetBlock = buildString {
      metricsList.forEachIndexed { idx, m ->
        val v = m.vehicle
        val cur = v.currency.code
        appendLine("Vehicle ${idx + 1}: ${v.modelYear} ${v.displayTitle} (${v.fuelType.key}, ${v.transmission.key}, ${v.currentOdometerKm} km)")
        appendLine("  - Total Spend: ${"%.2f".format(m.totalOwnershipCost)} $cur | Cost/100km: ${m.costPer100Km?.let { "%.2f $cur".format(it) } ?: "N/A"}")
        appendLine("  - Fuel/EV Efficiency: ${m.avgLitersPer100Km?.let { "%.1f L/100km".format(it) } ?: m.avgKwhPer100Km?.let { "%.1f kWh/100km".format(it) } ?: "N/A"}")
        appendLine("  - Health Score: ${m.healthScorePercent}% | Repairs: ${m.repairCount} (${"%.2f".format(m.repairCost)} $cur) | Repair/Value Ratio: ${m.repairToValueRatioPercent?.let { "%.1f%%".format(it) } ?: "N/A"} | System Verdict: ${m.advice.name}")
        val risks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(v, language)
        if (risks.isNotBlank()) appendLine("  - $risks")
      }
    }
    val prompt = buildString {
      appendLine("Response Language: ${language.nativeName} (${language.code})")
      appendLine()
      appendLine(fleetBlock)
      appendLine("Task: Compare these garage vehicles strictly in ${language.nativeName} (${language.code}) and deliver an objective financial & mechanical verdict. Address: 1) Most Cost-Effective vs Highest-Risk Vehicle, 2) Keep vs Sell/Upgrade Recommendation per vehicle based on repair-to-value ratio and known model issues, 3) Smartest Priority Action for the next 6 months.")
    }
    streamTextPrompt(prompt, "Model returned an empty fleet comparison verdict.")
  }

  fun streamWorkshopQuoteAudit(
    language: AppLanguage,
    vehicle: Vehicle?,
    quoteText: String,
    repairs: List<RepairRecord>,
    attachedBitmap: Bitmap? = null,
  ): Flow<String> = flow {
    val contextBlock = AiPromptAndSchemaSupport.buildVehicleContext(language, vehicle, emptyList(), repairs, null, null)
    val modelRisks = AiPromptAndSchemaSupport.buildKnownModelRiskHint(vehicle, language)
    val oemHint = OemPartsCatalog.recommendForVehicle(vehicle)
    val promptBody = buildString {
      appendLine(contextBlock)
      appendLine("Closest platform baseline: ${oemHint.platformTitle} | Oil filter: ${oemHint.oilFilterCode} | Sparks: ${oemHint.sparkPlugSpec}")
      if (modelRisks.isNotBlank()) { appendLine(); appendLine(modelRisks) }
      if (quoteText.isNotBlank()) {
        appendLine()
        appendLine("Workshop Repair Quote / Estimate to Audit:")
        appendLine(quoteText)
      }
      appendLine()
      appendLine(
        "Task: Act as an independent master automotive service advisor auditing a mechanic's repair quote strictly in ${language.nativeName} (${language.code}). Analyze the quote (and attached estimate/invoice photo if provided) against this exact vehicle's history and known specs. Structure concisely as: 1) Essential vs Optional/Upsell Items (flag redundant flushes, premature replacements, or duplicate labor), 2) Price & Labor Reasonableness + Compatible OEM/Quality Aftermarket Spec Alternatives, 3) Exact Questions & Proof to Request From the Mechanic (old parts return, fault codes, warranty terms).",
      )
    }
    val payload = content("user") {
      text(promptBody)
      if (attachedBitmap != null) image(AiPromptAndSchemaSupport.scaleDownIfNeeded(attachedBitmap))
    }
    streamContentPrompt(payload, "Model returned an empty workshop quote audit.")
  }
}
