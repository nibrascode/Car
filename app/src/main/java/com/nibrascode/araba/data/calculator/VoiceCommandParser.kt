package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.MaintenanceGroup
import com.nibrascode.araba.core.model.ParsedVoiceCommand
import com.nibrascode.araba.core.model.VoiceQuickLogType
import java.util.Locale

object VoiceCommandParser {

  private val fuelKeywords = listOf(
    "fuel", "petrol", "diesel", "gas", "gasoline", "lpg", "cng", "charging",
    "benzin", "yanacaq", "dizel", "qaz", "ai92", "ai95", "ai-92", "ai-95", "şarj", "sarj",
    "yakıt", "yakit", "motorin", "mazot",
    "бензин", "топливо", "дизель", "заправ", "соляр", "зарядк",
    "بنزين", "وقود", "ديزل", "تعبئة", "شحن",
  )

  private val odoKeywords = listOf(
    "odometer", "mileage", "km", "miles", "probeg", "kilometraj",
    "odometr", "yürüş", "yurus", "kilometre",
    "пробег", "одометр", "км",
    "عداد", "مسافة", "كيلو",
  )

  private val parkKeywords = listOf(
    "park", "parking", "parking meter", "park meter", "parkovka",
    "dayanacaq", "otopark", "парковк", "стоянк", "موقف",
  )

  private val repairKeywords = listOf(
    "repair", "fixed", "replaced", "broken", "alternator", "starter", "clutch", "shock",
    "təmir", "temir", "nasazlıq", "nasazliq", "vuruntu", "amortizator", "nakladka", "kalodka", "usta",
    "tamir", "onarım", "onarim", "arıza", "ariza", "balata", "debriyaj",
    "ремонт", "починил", "поломка", "замена", "стартер", "генератор", "стойка", "колодк",
    "إصلاح", "تصليح", "عطل", "تبديل", "فحمات",
  )

  private val maintKeywords = listOf(
    "oil", "service", "maintenance", "filter", "brake", "antifreeze", "spark plug",
    "yağ", "yag", "servis", "xidmət", "xidmet", "bakım", "bakim", "antifriz", "şam", "sam", "buji",
    "масло", "сервис", "то ", "фильтр", "свечи", "антифриз",
    "زيت", "صيانة", "فرامل", "فلتر", "بواجي",
  )

  private val expenseKeywords = listOf(
    "expense", "spent", "paid", "wash", "toll", "fine", "insurance", "tax",
    "xərc", "xerc", "yuma", "yıkama", "yikama", "cərimə", "cerime", "sığorta", "sigorta", "gider", "harcama", "ceza",
    "расход", "потратил", "мойка", "штраф", "страховка", "паркинг",
    "مصروف", "غسيل", "مخالفة", "تأمين",
  )

  private val literRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:l|lt|ltr|liter|liters|litr|litre|литр\w*|л|لتر)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
  private val odoRegex = Regex("""(\d{3,7})\s*(?:km|mi|miles|км|كم)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
  private val currencyTokensPattern = """manat|azn|usd|eur|tl|try|sar|aed|qar|kwd|bhd|omr|rub|руб\w*|uah|грн|gel|kzt|uzs|inr|pkr|egp|gbp|jpy|درهم|ريال|جنيه|\$|€|₺|₽|£|₹|¥"""
  private val currencyAfterRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:$currencyTokensPattern)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
  private val currencyBeforeRegex = Regex("""(?:$currencyTokensPattern)\s*(\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE)
  private val numberRegex = Regex("""\d+(?:[.,]\d+)?""")

  fun parse(rawInput: String): ParsedVoiceCommand {
    val clean = rawInput.trim()
    val lower = clean.lowercase(Locale.ROOT)
    if (clean.isEmpty()) {
      return ParsedVoiceCommand(rawText = clean, actionType = VoiceQuickLogType.UNKNOWN)
    }

    val isOdo = odoKeywords.any { lower.contains(it) } &&
      !fuelKeywords.any { lower.contains(it) } &&
      !expenseKeywords.any { lower.contains(it) } &&
      !repairKeywords.any { lower.contains(it) }

    val action = when {
      fuelKeywords.any { lower.contains(it) } -> VoiceQuickLogType.FUEL
      parkKeywords.any { lower.contains(it) } -> VoiceQuickLogType.PARKING
      repairKeywords.any { lower.contains(it) } -> VoiceQuickLogType.REPAIR
      maintKeywords.any { lower.contains(it) } -> VoiceQuickLogType.MAINTENANCE
      isOdo -> VoiceQuickLogType.ODOMETER
      expenseKeywords.any { lower.contains(it) } -> VoiceQuickLogType.EXPENSE
      else -> {
        val nums = extractAllNumbers(clean)
        val hasCurrency = currencyAfterRegex.containsMatchIn(clean) || currencyBeforeRegex.containsMatchIn(clean)
        if (!hasCurrency && nums.any { it >= 10_000.0 && !lower.contains(".") } && nums.size == 1) {
          VoiceQuickLogType.ODOMETER
        } else if (nums.isNotEmpty()) {
          VoiceQuickLogType.EXPENSE
        } else {
          VoiceQuickLogType.UNKNOWN
        }
      }
    }

    val liters = literRegex.find(clean)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
    val explicitOdo = odoRegex.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val explicitCurrencyAmount = (
      currencyAfterRegex.find(clean)?.groupValues?.getOrNull(1)
        ?: currencyBeforeRegex.find(clean)?.groupValues?.getOrNull(1)
      )?.replace(',', '.')?.toDoubleOrNull()

    val allNums = extractAllNumbers(clean)
    val inferredOdo = when (action) {
      VoiceQuickLogType.ODOMETER -> explicitOdo ?: allNums.firstOrNull { it != liters && it != explicitCurrencyAmount }?.toInt()
      else -> explicitOdo ?: allNums.firstOrNull { num ->
        num >= 10_000.0 &&
          num % 1.0 == 0.0 &&
          num != liters &&
          num != explicitCurrencyAmount
      }?.toInt()
    }

    val amountCandidate = when (action) {
      VoiceQuickLogType.ODOMETER -> null
      else -> explicitCurrencyAmount?.takeIf { it in 0.1..500_000.0 }
        ?: allNums.firstOrNull { num ->
          val isExplicitOdoMatch = explicitOdo != null && num == explicitOdo.toDouble()
          val isInferredOdoMatch = inferredOdo != null && explicitCurrencyAmount == null && num == inferredOdo.toDouble()
          num != liters && !isExplicitOdoMatch && !isInferredOdoMatch && num in 0.1..500_000.0
        }
    }

    val repairCat = if (action == VoiceQuickLogType.REPAIR) inferMaintenanceGroup(lower) else null

    return ParsedVoiceCommand(
      rawText = clean,
      actionType = action,
      amount = amountCandidate,
      liters = if (action == VoiceQuickLogType.FUEL) liters else null,
      odometerKm = inferredOdo,
      titleOrNote = clean.take(120),
      repairCategory = repairCat,
    )
  }

  private fun inferMaintenanceGroup(lower: String): MaintenanceGroup = when {
    listOf("brake", "pad", "rotor", "caliper", "əyləc", "eylec", "nakladka", "kalodka", "fren", "balata", "тормоз", "колод", "суппорт", "فرامل", "فحمات").any { it in lower } ->
      MaintenanceGroup.BRAKES
    listOf("gear", "trans", "cvt", "dsg", "clutch", "sürət qutusu", "karobka", "şanzıman", "debriyaj", "коробк", "кпп", "вариатор", "сцеплен", "قير").any { it in lower } ->
      MaintenanceGroup.TRANSMISSION
    listOf("tire", "tyre", "wheel", "alignment", "rim", "şin", "teker", "təkər", "lastik", "jant", "шина", "колес", "развал", "إطار", "كفر").any { it in lower } ->
      MaintenanceGroup.TIRES
    listOf("engine", "timing", "alternator", "starter", "spark", "coolant", "turbo", "injector", "mühərrik", "motor", "muherrik", "sep", "generator", "двигател", "стартер", "генератор", "турбин", "грм", "محرك", "دينامو").any { it in lower } ->
      MaintenanceGroup.ENGINE
    else -> MaintenanceGroup.OTHER
  }

  private fun extractAllNumbers(text: String): List<Double> =
    numberRegex.findAll(text)
      .mapNotNull { it.value.replace(',', '.').toDoubleOrNull() }
      .toList()
}
