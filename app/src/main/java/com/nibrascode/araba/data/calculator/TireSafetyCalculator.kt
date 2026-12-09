package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireRecord
import java.util.Calendar

enum class TireAgeSafety {
  SAFE,
  AGING_INSPECT,
  EXPIRED_REPLACE,
}

enum class TireSeasonPhase {
  WINTER_COLD,
  SPRING_TRANSITION,
  SUMMER_WARM,
  AUTUMN_TRANSITION,
}

data class TireDotDecodeResult(
  val week: Int,
  val year: Int,
  val ageYears: Double,
  val safety: TireAgeSafety,
)

data class TireRotationPlan(
  val kmSinceLastRotation: Int,
  val targetIntervalKm: Int = 10_000,
  val progressRatio: Float,
  val isRotationDue: Boolean,
  val isDueSoon: Boolean,
  val lastRotationOdometerKm: Int?,
  val seasonPhase: TireSeasonPhase,
  val seasonalAdviceText: String,
  val latestTireSize: String?,
  val latestSafety: TireAgeSafety?,
)

/**
 * Pure-Kotlin tire sidewall DOT (WWYY) manufacturing week/year decoder and tread/rotation safety evaluator.
 * Based on international rubber-aging standards (4+ yrs inspect closely; 6+ yrs replace regardless of tread).
 */
object TireSafetyCalculator {

  fun currentYearAndWeek(nowMillis: Long = System.currentTimeMillis()): Pair<Int, Int> {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val week = cal.get(Calendar.WEEK_OF_YEAR).coerceIn(1, 53)
    return year to week
  }

  fun decodeDotCodeAtMillis(
    rawDot: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): TireDotDecodeResult? {
    val (year, week) = currentYearAndWeek(nowMillis)
    return decodeDotCode(rawDot, referenceYear = year, referenceWeek = week)
  }

  fun decodeDotCode(
    rawDot: String,
    referenceYear: Int? = null,
    referenceWeek: Int? = null,
  ): TireDotDecodeResult? {
    val digitsOnly = rawDot.filter { it.isDigit() }
    val fourDigits = when {
      digitsOnly.length == 4 -> digitsOnly
      digitsOnly.length > 4 -> digitsOnly.takeLast(4)
      else -> return null
    }
    val week = fourDigits.substring(0, 2).toIntOrNull() ?: return null
    val yy = fourDigits.substring(2, 4).toIntOrNull() ?: return null
    if (week !in 1..53) return null

    val (defaultYear, defaultWeek) = currentYearAndWeek()
    val refYear = referenceYear ?: defaultYear
    val refWeek = referenceWeek ?: defaultWeek

    val year = if (2000 + yy <= refYear + 1) 2000 + yy else 1900 + yy
    val ageYears = ((refYear - year) + (refWeek - week) / 52.0).coerceAtLeast(0.0)
    val safety = when {
      ageYears >= 6.0 -> TireAgeSafety.EXPIRED_REPLACE
      ageYears >= 4.0 -> TireAgeSafety.AGING_INSPECT
      else -> TireAgeSafety.SAFE
    }
    return TireDotDecodeResult(
      week = week,
      year = year,
      ageYears = ageYears,
      safety = safety,
    )
  }

  fun treadUrgencyStatus(treadMm: Double?): TireAgeSafety? {
    val depth = treadMm?.takeIf { it in 0.0..18.0 } ?: return null
    return when {
      depth < 2.0 -> TireAgeSafety.EXPIRED_REPLACE
      depth < 4.0 -> TireAgeSafety.AGING_INSPECT
      else -> TireAgeSafety.SAFE
    }
  }

  fun combinedSafety(
    dotResult: TireDotDecodeResult?,
    treadMm: Double?,
  ): TireAgeSafety? {
    val statuses = listOfNotNull(dotResult?.safety, treadUrgencyStatus(treadMm))
    if (statuses.isEmpty()) return null
    return when {
      TireAgeSafety.EXPIRED_REPLACE in statuses -> TireAgeSafety.EXPIRED_REPLACE
      TireAgeSafety.AGING_INSPECT in statuses -> TireAgeSafety.AGING_INSPECT
      else -> TireAgeSafety.SAFE
    }
  }

  fun evaluateRotationAndSeason(
    records: List<TireRecord>,
    currentOdometerKm: Int,
    lang: AppLanguage,
    nowMillis: Long = System.currentTimeMillis(),
    targetIntervalKm: Int = 10_000,
  ): TireRotationPlan {
    val rotationRecords = records
      .filter { it.actionType == TireActionType.ROTATION || it.actionType == TireActionType.REPLACEMENT }
      .sortedByDescending { it.odometerKm }

    val lastRotationOdo = rotationRecords.firstOrNull()?.odometerKm
      ?: records.maxOfOrNull { it.odometerKm }
    val kmSince = if (lastRotationOdo != null && currentOdometerKm >= lastRotationOdo) {
      currentOdometerKm - lastRotationOdo
    } else if (lastRotationOdo == null && currentOdometerKm > 0) {
      currentOdometerKm.coerceAtMost(targetIntervalKm)
    } else {
      0
    }

    val safeTarget = targetIntervalKm.coerceAtLeast(1_000)
    val progress = (kmSince.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
    val isDue = kmSince >= safeTarget
    val isDueSoon = !isDue && kmSince >= (safeTarget * 0.8f).toInt()

    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val month = cal.get(Calendar.MONTH) + 1 // 1..12
    val seasonPhase = when (month) {
      12, 1, 2 -> TireSeasonPhase.WINTER_COLD
      3, 4 -> TireSeasonPhase.SPRING_TRANSITION
      5, 6, 7, 8, 9 -> TireSeasonPhase.SUMMER_WARM
      else -> TireSeasonPhase.AUTUMN_TRANSITION
    }

    val advice = seasonalAdviceFor(seasonPhase, lang)
    val latest = records.maxByOrNull { it.dateMillis }
    val latestDot = latest?.dotCode?.takeIf { it.isNotBlank() }?.let { decodeDotCodeAtMillis(it, nowMillis) }
    val latestSafety = combinedSafety(latestDot, latest?.treadDepthMm)

    return TireRotationPlan(
      kmSinceLastRotation = kmSince,
      targetIntervalKm = safeTarget,
      progressRatio = progress,
      isRotationDue = isDue,
      isDueSoon = isDueSoon,
      lastRotationOdometerKm = lastRotationOdo,
      seasonPhase = seasonPhase,
      seasonalAdviceText = advice,
      latestTireSize = latest?.size?.takeIf { it.isNotBlank() },
      latestSafety = latestSafety,
    )
  }

  private fun seasonalAdviceFor(phase: TireSeasonPhase, lang: AppLanguage): String = when (phase) {
    TireSeasonPhase.WINTER_COLD -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Soyuq mövsüm: qış təkəri (4+ mm protektor) və soyuqda düşən təzyiqi (+2 PSI) yoxlayın."
      AppLanguage.TURKISH -> "Kış dönemi: 7°C altında kış lastiği (4+ mm diş) ve soğukta düşen basıncı kontrol edin."
      AppLanguage.RUSSIAN -> "Зимний сезон: проверьте протектор (4+ мм для зимы) и давление, падающее на морозе."
      AppLanguage.ARABIC -> "موسم البرد: افحص عمق النقشة (4+ مم) وضغط الإطارات لأنه ينخفض مع البرودة."
      else -> "Cold season: verify winter/all-season tread (4+ mm) and re-check cold tire pressure."
    }
    TireSeasonPhase.SPRING_TRANSITION -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Yaz keçidi: temperatur +7°C-dən yuxarı stabilləşdikdə yay təkərinə keçin və balans etdirin."
      AppLanguage.TURKISH -> "Bahar geçişi: sıcaklık +7°C üzerinde kalıcı olunca yaz lastiğine geçip balans yaptırın."
      AppLanguage.RUSSIAN -> "Весенний переход: при стабильных +7°C переходите на летние шины и сделайте балансировку."
      AppLanguage.ARABIC -> "فترة انتقالية: عند استقرار الحرارة فوق 7°م بدّل لإطارات الصيف وافحص التوازن."
      else -> "Spring switch window: swap to summer tires once temps stay above 7°C and check wheel balance."
    }
    TireSeasonPhase.SUMMER_WARM -> when (lang) {
      AppLanguage.AZERBAIJANI -> "İsti mövsüm: yüksək sürət və asfalt istisində təzyiq artımına və yan divar çatlarına baxın."
      AppLanguage.TURKISH -> "Sıcak sezon: uzun yolda aşırı basınç artışını ve yanak çatlaklarını kontrol edin."
      AppLanguage.RUSSIAN -> "Летний сезон: на жаре следите за давлением на трассе и состоянием боковин."
      AppLanguage.ARABIC -> "الموسم الحار: راقب ارتفاع الضغط على الطرق السريعة وتشققات الجوانب."
      else -> "Warm season: check highway cold-tire PSI and inspect sidewalls for heat cracks."
    }
    TireSeasonPhase.AUTUMN_TRANSITION -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Payız/Qış hazırlığı: yağışda akvaplaninq riskinə qarşı protektoru ölçün, qış təkərlərini hazırlayın."
      AppLanguage.TURKISH -> "Sonbahar hazırlığı: ıslak zeminde kızaklamaya karşı diş derinliğini ölçüp kışlıkları hazırlayın."
      AppLanguage.RUSSIAN -> "Осенняя подготовка: проверьте водоотводные канавки перед дождями и подготовьте зимний комплект."
      AppLanguage.ARABIC -> "تحضير الخريف: افحص عمق الأخاديد قبل الأمطار وجهّز الإطارات الشتوية."
      else -> "Autumn prep: check wet-grip tread depth for rain safety and prepare winter tires below 7°C."
    }
  }
}
