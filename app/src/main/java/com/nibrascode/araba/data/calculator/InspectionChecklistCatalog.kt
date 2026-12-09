package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.InspectionChecklistCategory
import com.nibrascode.araba.core.model.InspectionChecklistItemDef
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.Vehicle
import kotlin.math.roundToInt

enum class InspectionItemWeight(val weight: Double) {
  CRITICAL(3.0),
  MAJOR(2.0),
  STANDARD(1.0),
}

data class InspectionEvaluationSummary(
  val rawScorePercent: Int = 100,
  val weightedScorePercent: Int = 100,
  val criticalFailCount: Int = 0,
  val majorFailCount: Int = 0,
  val criticalAttentionCount: Int = 0,
  val suggestedDiscountPercent: Int = 0,
  val isDealBreaker: Boolean = false,
)

data class ModelSpecificInspectionItem(
  val key: String,
  val label: String,
)

object InspectionChecklistCatalog {

  const val MODEL_SPEC_PREFIX = "model_spec_"

  private val CRITICAL_KEYS = setOf(
    "ext_frame_welds",
    "eng_oil_cap",
    "eng_exhaust_smoke",
    "drv_gear_shifts",
    "int_warning_lights",
    "int_obd_scan",
    "doc_vin_match",
    "doc_title_liens",
    "model_spec_0",
    "model_spec_1",
  )

  private val MAJOR_KEYS = setOf(
    "ext_rust_underbody",
    "eng_cold_start",
    "eng_idle_sound",
    "eng_leaks",
    "drv_clutch_awd",
    "drv_steering_play",
    "tb_tread_wear",
    "tb_brake_pads_rotors",
    "tb_abs_vibration",
    "model_spec_2",
    "model_spec_3",
  )

  fun weightForKey(key: String): InspectionItemWeight = when (key) {
    in CRITICAL_KEYS -> InspectionItemWeight.CRITICAL
    in MAJOR_KEYS -> InspectionItemWeight.MAJOR
    else -> InspectionItemWeight.STANDARD
  }

  val items: List<InspectionChecklistItemDef> = listOf(
    // Exterior & Body
    InspectionChecklistItemDef("ext_paint_panels", InspectionChecklistCategory.EXTERIOR),
    InspectionChecklistItemDef("ext_frame_welds", InspectionChecklistCategory.EXTERIOR),
    InspectionChecklistItemDef("ext_rust_underbody", InspectionChecklistCategory.EXTERIOR),
    InspectionChecklistItemDef("ext_glass_lights", InspectionChecklistCategory.EXTERIOR),
    InspectionChecklistItemDef("ext_mirrors_wipers", InspectionChecklistCategory.EXTERIOR),
    // Engine & Fluids
    InspectionChecklistItemDef("eng_cold_start", InspectionChecklistCategory.ENGINE_FLUIDS),
    InspectionChecklistItemDef("eng_idle_sound", InspectionChecklistCategory.ENGINE_FLUIDS),
    InspectionChecklistItemDef("eng_oil_cap", InspectionChecklistCategory.ENGINE_FLUIDS),
    InspectionChecklistItemDef("eng_leaks", InspectionChecklistCategory.ENGINE_FLUIDS),
    InspectionChecklistItemDef("eng_exhaust_smoke", InspectionChecklistCategory.ENGINE_FLUIDS),
    // Drivetrain & Suspension
    InspectionChecklistItemDef("drv_gear_shifts", InspectionChecklistCategory.DRIVETRAIN_SUSPENSION),
    InspectionChecklistItemDef("drv_clutch_awd", InspectionChecklistCategory.DRIVETRAIN_SUSPENSION),
    InspectionChecklistItemDef("drv_shocks_knocks", InspectionChecklistCategory.DRIVETRAIN_SUSPENSION),
    InspectionChecklistItemDef("drv_steering_play", InspectionChecklistCategory.DRIVETRAIN_SUSPENSION),
    InspectionChecklistItemDef("drv_alignment_pull", InspectionChecklistCategory.DRIVETRAIN_SUSPENSION),
    // Tires & Brakes
    InspectionChecklistItemDef("tb_tread_wear", InspectionChecklistCategory.TIRES_BRAKES),
    InspectionChecklistItemDef("tb_brake_pads_rotors", InspectionChecklistCategory.TIRES_BRAKES),
    InspectionChecklistItemDef("tb_handbrake", InspectionChecklistCategory.TIRES_BRAKES),
    InspectionChecklistItemDef("tb_abs_vibration", InspectionChecklistCategory.TIRES_BRAKES),
    InspectionChecklistItemDef("tb_spare_tools", InspectionChecklistCategory.TIRES_BRAKES),
    // Interior & Electrical
    InspectionChecklistItemDef("int_warning_lights", InspectionChecklistCategory.INTERIOR_ELECTRICAL),
    InspectionChecklistItemDef("int_obd_scan", InspectionChecklistCategory.INTERIOR_ELECTRICAL),
    InspectionChecklistItemDef("int_ac_heater", InspectionChecklistCategory.INTERIOR_ELECTRICAL),
    InspectionChecklistItemDef("int_windows_locks", InspectionChecklistCategory.INTERIOR_ELECTRICAL),
    InspectionChecklistItemDef("int_seats_odometer_wear", InspectionChecklistCategory.INTERIOR_ELECTRICAL),
    // Documents & Identity
    InspectionChecklistItemDef("doc_vin_match", InspectionChecklistCategory.DOCUMENTS),
    InspectionChecklistItemDef("doc_title_liens", InspectionChecklistCategory.DOCUMENTS),
    InspectionChecklistItemDef("doc_service_history", InspectionChecklistCategory.DOCUMENTS),
    InspectionChecklistItemDef("doc_keys_spare", InspectionChecklistCategory.DOCUMENTS),
    InspectionChecklistItemDef("doc_recall_fines", InspectionChecklistCategory.DOCUMENTS),
  )

  fun defaultStatuses(extraKeys: List<String> = emptyList()): Map<String, InspectionStatus> = buildMap {
    items.forEach { put(it.key, InspectionStatus.PASS) }
    extraKeys.forEach { put(it, InspectionStatus.PASS) }
  }

  fun calculateScorePercent(
    statuses: Map<String, InspectionStatus>,
    extraKeys: List<String> = emptyList(),
  ): Int {
    val allKeys = items.map { it.key } + extraKeys
    if (allKeys.isEmpty()) return 100
    var earned = 0.0
    for (key in allKeys) {
      earned += when (statuses[key] ?: InspectionStatus.PASS) {
        InspectionStatus.PASS -> 1.0
        InspectionStatus.ATTENTION -> 0.5
        InspectionStatus.FAIL -> 0.0
      }
    }
    return ((earned / allKeys.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
  }

  fun evaluateInspection(
    statuses: Map<String, InspectionStatus>,
    extraKeys: List<String> = emptyList(),
  ): InspectionEvaluationSummary {
    val allKeys = (items.map { it.key } + extraKeys).distinct()
    if (allKeys.isEmpty()) return InspectionEvaluationSummary()

    var rawEarned = 0.0
    var weightedEarned = 0.0
    var totalWeight = 0.0
    var criticalFailCount = 0
    var majorFailCount = 0
    var criticalAttentionCount = 0
    var majorAttentionCount = 0

    for (key in allKeys) {
      val st = statuses[key] ?: InspectionStatus.PASS
      val w = weightForKey(key)
      totalWeight += w.weight
      val multiplier = when (st) {
        InspectionStatus.PASS -> 1.0
        InspectionStatus.ATTENTION -> 0.5
        InspectionStatus.FAIL -> 0.0
      }
      rawEarned += multiplier
      weightedEarned += w.weight * multiplier

      when {
        w == InspectionItemWeight.CRITICAL && st == InspectionStatus.FAIL -> criticalFailCount++
        w == InspectionItemWeight.CRITICAL && st == InspectionStatus.ATTENTION -> criticalAttentionCount++
        w == InspectionItemWeight.MAJOR && st == InspectionStatus.FAIL -> majorFailCount++
        w == InspectionItemWeight.MAJOR && st == InspectionStatus.ATTENTION -> majorAttentionCount++
      }
    }

    val rawScore = ((rawEarned / allKeys.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    val baseWeighted = if (totalWeight > 0.0) (weightedEarned / totalWeight) * 100.0 else 100.0
    val redFlagPenalty = (criticalFailCount * 6.0) + (criticalAttentionCount * 2.0)
    val weightedScore = (baseWeighted - redFlagPenalty).roundToInt().coerceIn(0, 100)
    val discountPercent = (
      (criticalFailCount * 7) +
        (majorFailCount * 3) +
        (criticalAttentionCount * 2) +
        majorAttentionCount
      ).coerceIn(0, 25)

    return InspectionEvaluationSummary(
      rawScorePercent = rawScore,
      weightedScorePercent = weightedScore,
      criticalFailCount = criticalFailCount,
      majorFailCount = majorFailCount,
      criticalAttentionCount = criticalAttentionCount,
      suggestedDiscountPercent = discountPercent,
      isDealBreaker = criticalFailCount > 0,
    )
  }

  fun buildModelSpecificItems(
    vehicle: Vehicle,
    language: AppLanguage,
  ): List<ModelSpecificInspectionItem> {
    val (_, kbChecks) = ModelSpecificKnowledgeBase.lookup(
      makeRaw = vehicle.manufacturer,
      modelRaw = vehicle.model,
      year = vehicle.modelYear,
      fuel = vehicle.fuelType,
      transmission = vehicle.transmission,
      lang = language,
    )
    val advisory = ModelAdvisoryEngine.analyze(
      vehicle = vehicle,
      language = language,
    )
    val oil = advisory.oilSchedule
      ?: AutoCareOilAndAttentionCatalog.recommendForVehicle(vehicle, language)

    val fluidVerificationLine = when (language) {
      AppLanguage.AZERBAIJANI ->
        "Yağ & qutu tarixçəsini yoxlayın: Mühərrik ${oil.engineOilInterval} (${oil.engineOilSpec}), Qutu ${oil.gearboxOilInterval}"
      AppLanguage.TURKISH ->
        "Yağ & şanzıman geçmişini doğrulayın: Motor ${oil.engineOilInterval} (${oil.engineOilSpec}), Şanzıman ${oil.gearboxOilInterval}"
      AppLanguage.RUSSIAN ->
        "Проверьте историю замены масел: ДВС ${oil.engineOilInterval} (${oil.engineOilSpec}), КПП ${oil.gearboxOilInterval}"
      AppLanguage.ARABIC ->
        "تحقق من سجل الزيوت: المحرك ${oil.engineOilInterval} (${oil.engineOilSpec})، الناقل ${oil.gearboxOilInterval}"
      else ->
        "Verify oil & fluid records: Engine ${oil.engineOilInterval} (${oil.engineOilSpec}), Gearbox ${oil.gearboxOilInterval}"
    }

    val combined = buildList {
      addAll(kbChecks)
      advisory.attentionPoints.forEach { if (it !in this) add(it) }
      advisory.commonIssues.take(2).forEach { if (it !in this) add(it) }
      add(fluidVerificationLine)
    }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6)

    return combined.mapIndexed { idx, label ->
      ModelSpecificInspectionItem(
        key = "$MODEL_SPEC_PREFIX$idx",
        label = label,
      )
    }
  }
}
