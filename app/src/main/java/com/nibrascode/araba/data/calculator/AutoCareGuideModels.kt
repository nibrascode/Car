package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage

enum class SymptomCategory(val key: String) {
  ALL("all"),
  ENGINE("engine"),
  SMOKE("smoke"),
  TRANSMISSION("transmission"),
  SUSPENSION("suspension"),
  BRAKES("brakes"),
  COOLING("cooling"),
  ELECTRICAL("electrical"),
}

enum class SymptomUrgency {
  STOP_NOW,
  CHECK_SOON,
  MONITOR,
}

data class VehicleOilScheduleSummary(
  val engineOilInterval: String,
  val engineOilSpec: String,
  val gearboxOilInterval: String,
  val gearboxOilSpec: String,
  val severeConditionNote: String,
)

data class OilChangeGuideEntry(
  val id: String,
  val title: AdvisoryNoteText,
  val coveredCars: AdvisoryNoteText,
  val engineIntervalKm: AdvisoryNoteText,
  val gearboxIntervalKm: AdvisoryNoteText,
  val recommendedSpec: AdvisoryNoteText,
  val whyItMatters: AdvisoryNoteText,
)

data class CarAttentionGuideEntry(
  val id: String,
  val title: AdvisoryNoteText,
  val modelsCovered: AdvisoryNoteText,
  val criticalChecks: List<AdvisoryNoteText>,
  val buyerWarning: AdvisoryNoteText,
)

data class SymptomDiagnosisEntry(
  val id: String,
  val category: SymptomCategory,
  val urgency: SymptomUrgency,
  val symptomTitle: AdvisoryNoteText,
  val meaningAndCauses: AdvisoryNoteText,
  val actionToTake: AdvisoryNoteText,
)

internal fun guideTr(
  lang: AppLanguage,
  az: String,
  tr: String,
  ru: String,
  ar: String,
  en: String,
): String = when (lang) {
  AppLanguage.AZERBAIJANI -> az
  AppLanguage.TURKISH -> tr
  AppLanguage.RUSSIAN -> ru
  AppLanguage.ARABIC -> ar
  else -> en
}
