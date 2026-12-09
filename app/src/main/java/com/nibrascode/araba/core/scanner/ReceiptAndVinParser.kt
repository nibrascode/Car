package com.nibrascode.araba.core.scanner

data class ParsedVinResult(
  val vin: String,
  val suggestedManufacturer: String? = null,
  val suggestedYear: Int? = null,
)

data class ParsedReceiptResult(
  val totalAmount: Double? = null,
  val liters: Double? = null,
  val pricePerLiter: Double? = null,
  val odometerKm: Int? = null,
  val stationHint: String? = null,
  val rawText: String = "",
)

object ReceiptAndVinParser {
  private val vinRegex = Regex("\\b([A-HJ-NPR-Z0-9]{17})\\b")
  private val relaxedVinRegex = Regex("\\b([A-Z0-9]{17})\\b")

  private val wmiManufacturerMap = mapOf(
    "JTD" to "Toyota", "JTE" to "Toyota", "JTM" to "Toyota", "4T1" to "Toyota", "5TD" to "Toyota", "NMT" to "Toyota", "SB1" to "Toyota",
    "JTJ" to "Lexus", "JTH" to "Lexus", "2T2" to "Lexus",
    "KMH" to "Hyundai", "KM8" to "Hyundai", "5NP" to "Hyundai", "TMA" to "Hyundai", "X7M" to "Hyundai", "Z94" to "Hyundai",
    "KNA" to "Kia", "KND" to "Kia", "5XY" to "Kia", "U5Y" to "Kia", "U6Y" to "Kia",
    "JN1" to "Nissan", "JN8" to "Nissan", "1N4" to "Nissan", "5N1" to "Nissan", "SJN" to "Nissan", "Z8N" to "Nissan",
    "WDB" to "Mercedes-Benz", "WDD" to "Mercedes-Benz", "W1K" to "Mercedes-Benz", "W1N" to "Mercedes-Benz", "4JG" to "Mercedes-Benz", "WDF" to "Mercedes-Benz",
    "WBA" to "BMW", "WBS" to "BMW", "WBX" to "BMW", "5UX" to "BMW", "WMW" to "MINI", "WMZ" to "MINI",
    "WAU" to "Audi", "WA1" to "Audi", "WUA" to "Audi",
    "WVW" to "Volkswagen", "WV1" to "Volkswagen", "WV2" to "Volkswagen", "3VW" to "Volkswagen", "TMB" to "Skoda", "VSS" to "SEAT",
    "WP0" to "Porsche", "WP1" to "Porsche",
    "SAL" to "Land Rover", "SAJ" to "Jaguar", "YV1" to "Volvo", "YV4" to "Volvo",
    "1FA" to "Ford", "1FT" to "Ford", "1FM" to "Ford", "3FA" to "Ford", "WF0" to "Ford", "X9F" to "Ford",
    "1G1" to "Chevrolet", "1GC" to "Chevrolet", "KL1" to "Chevrolet", "XWB" to "Chevrolet",
    "JHM" to "Honda", "1HG" to "Honda", "2HG" to "Honda", "SHH" to "Honda",
    "JM1" to "Mazda", "JMZ" to "Mazda", "JF1" to "Subaru", "JF2" to "Subaru",
    "L6T" to "Geely", "LB3" to "Geely", "LVV" to "Chery", "LGX" to "BYD", "LC0" to "BYD", "LS5" to "Changan", "LNB" to "BAIC", "LDC" to "Peugeot",
    "LSG" to "Chevrolet", "LVG" to "Toyota", "NLH" to "Hyundai", "KPT" to "KG Mobility", "KMF" to "Hyundai",
    "XWE" to "Kia", "UU1" to "Dacia", "YS3" to "Saab", "TRU" to "Audi", "VNK" to "Toyota", "MR0" to "Toyota",
    "5YJ" to "Tesla", "7SA" to "Tesla", "LRW" to "Tesla", "XP7" to "Tesla",
    "XTA" to "Lada", "XTT" to "UAZ", "VF1" to "Renault", "VF3" to "Peugeot", "VF7" to "Citroen", "ZFA" to "Fiat", "W0L" to "Opel",
  )

  private val vinYearCharMap = mapOf(
    '1' to 2001, '2' to 2002, '3' to 2003, '4' to 2004, '5' to 2005,
    '6' to 2006, '7' to 2007, '8' to 2008, '9' to 2009,
    'A' to 2010, 'B' to 2011, 'C' to 2012, 'D' to 2013, 'E' to 2014,
    'F' to 2015, 'G' to 2016, 'H' to 2017, 'J' to 2018, 'K' to 2019,
    'L' to 2020, 'M' to 2021, 'N' to 2022, 'P' to 2023, 'R' to 2024,
    'S' to 2025, 'T' to 2026, 'V' to 2027, 'W' to 2028, 'X' to 2029, 'Y' to 2030,
  )

  private val iso3779Weights = intArrayOf(8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2)
  private val iso3779Transliteration = mapOf(
    'A' to 1, 'B' to 2, 'C' to 3, 'D' to 4, 'E' to 5, 'F' to 6, 'G' to 7, 'H' to 8,
    'J' to 1, 'K' to 2, 'L' to 3, 'M' to 4, 'N' to 5, 'P' to 7, 'R' to 9,
    'S' to 2, 'T' to 3, 'U' to 4, 'V' to 5, 'W' to 6, 'X' to 7, 'Y' to 8, 'Z' to 9,
  )

  fun isValidIso3779Vin(vin: String): Boolean {
    val clean = vin.trim().uppercase()
    if (clean.length != 17 || !vinRegex.matches(clean)) return false
    var sum = 0
    for (i in 0 until 17) {
      val ch = clean[i]
      val value = when {
        ch.isDigit() -> ch - '0'
        else -> iso3779Transliteration[ch] ?: return false
      }
      sum += value * iso3779Weights[i]
    }
    val rem = sum % 11
    val expectedCheckDigit = if (rem == 10) 'X' else ('0' + rem)
    return clean[8] == expectedCheckDigit
  }

  fun extractVin(barcodes: List<String>, ocrText: String): ParsedVinResult? {
    val barcodeCandidates = collectVinCandidates(barcodes)
    val ocrCandidates = collectVinCandidates(ocrText.lines())
    val chosen = barcodeCandidates.firstOrNull { isValidIso3779Vin(it) }
      ?: ocrCandidates.firstOrNull { isValidIso3779Vin(it) }
      ?: barcodeCandidates.firstOrNull()
      ?: ocrCandidates.firstOrNull()
      ?: return null

    val wmi = chosen.take(3)
    val make = wmiManufacturerMap[wmi]
    val year = vinYearCharMap[chosen[9]]
    return ParsedVinResult(
      vin = chosen,
      suggestedManufacturer = make,
      suggestedYear = year,
    )
  }

  private fun collectVinCandidates(inputs: List<String>): List<String> {
    val exact = mutableListOf<String>()
    val relaxed = mutableListOf<String>()
    for (raw in inputs) {
      val upper = raw.uppercase().replace("VIN", " ").replace(":", " ").trim()
      vinRegex.findAll(upper).forEach { m ->
        val token = m.groupValues[1]
        if (token.any { it.isDigit() } && token.any { it.isLetter() }) {
          exact += token
        }
      }
      relaxedVinRegex.findAll(upper).forEach { m ->
        val normalized = m.groupValues[1]
          .replace('O', '0')
          .replace('Q', '0')
          .replace('I', '1')
        if (vinRegex.matches(normalized) && normalized.any { it.isDigit() } && normalized.any { it.isLetter() }) {
          relaxed += normalized
        }
      }
    }
    return (exact + relaxed).distinct()
  }

  private val spacedThousandsRegex = Regex("(\\d{1,3})\\s+(\\d{3}(?:[.,]\\d{1,3})?)")
  private val octaneTokenRegex = Regex("\\b(?:AI|Aİ|RON|E|EUR)[-\\s]?(?:92|95|98|100)\\b", RegexOption.IGNORE_CASE)
  private val dateTimePatternRegex = Regex("\\b(?:\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}|\\d{1,2}:\\d{2}(?::\\d{2})?)\\b")
  private val taxLineRegex = Regex("(?:ƏDV|EDV|KDV|VAT|НДС|TAX|ضريبة)", RegexOption.IGNORE_CASE)

  fun parseReceiptText(ocrText: String): ParsedReceiptResult {
    val lines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return ParsedReceiptResult(rawText = ocrText)

    val stationHint = lines.firstOrNull { line ->
      line.length in 3..42 &&
        line.any { it.isLetter() } &&
        !line.contains("RECEIPT", ignoreCase = true) &&
        !line.contains("TOTAL", ignoreCase = true) &&
        !line.contains("CƏMİ", ignoreCase = true) &&
        !line.contains("ИТОГ", ignoreCase = true) &&
        !line.contains("TAX", ignoreCase = true)
    }

    var totalAmount: Double? = null
    var liters: Double? = null
    var pricePerLiter: Double? = null
    var odometerKm: Int? = null

    val decimalRegex = Regex("(\\d{1,6}[.,]\\d{1,3})")
    val odoRegex = Regex("(?:ODO|KM|MILES|YÜRÜŞ|ПРОБЕГ|العداد)[:\\s]*([1-9]\\d{3,6})(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    val litersKeywordRegex = Regex("(\\d{1,4}(?:[.,]\\d{1,3})?)\\s*(?:L|LT|LTR|LITRE|LITERS|LITR|Л|ЛИТР|لتر)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    val totalKeywordRegex = Regex("(?:GRAND TOTAL|NET TOTAL|ÖDƏNİLƏN|ÖDƏNİŞ|ÖDENEN|TOTAL|AMOUNT|SUM|CƏMİ|CƏM|YEKUN|MƏBLƏĞ|TOPLAM|TUTAR|ИТОГО|ОПЛАТА|СУММА|ВСЕГО|К ОПЛАТЕ|الإجمالي|المجموع|صافي|المبلغ)[^\\d]*(\\d{1,6}[.,]\\d{1,2})", RegexOption.IGNORE_CASE)
    val priceKeywordRegex = Regex("(?:PRICE|RATE|PPL|QIYMƏT|QİYMƏT|FİYAT|BİRİM|ЦЕНА|السعر)[^\\d]*(\\d{1,4}[.,]\\d{1,3})", RegexOption.IGNORE_CASE)

    val nonTaxDecimals = mutableListOf<Double>()
    val allDecimals = mutableListOf<Double>()

    for (rawLine in lines) {
      val lineWithoutDates = dateTimePatternRegex.replace(rawLine, " ")
      val line = octaneTokenRegex.replace(
        spacedThousandsRegex.replace(lineWithoutDates, "$1$2"),
        " ",
      )
      val isTaxLine = taxLineRegex.containsMatchIn(line)

      if (odometerKm == null) {
        odoRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
          if (it in 100..2_000_000) odometerKm = it
        }
      }
      if (liters == null) {
        litersKeywordRegex.find(line)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()?.let {
          if (it in 0.5..500.0) liters = it
        }
      }
      if (totalAmount == null && !isTaxLine) {
        totalKeywordRegex.find(line)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()?.let {
          if (it in 0.1..50_000.0) totalAmount = it
        }
      }
      if (pricePerLiter == null && !isTaxLine) {
        priceKeywordRegex.find(line)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()?.let {
          if (it in 0.1..1000.0) pricePerLiter = it
        }
      }
      decimalRegex.findAll(line).forEach { m ->
        m.groupValues[1].replace(',', '.').toDoubleOrNull()?.let { d ->
          if (d in 0.1..50_000.0) {
            allDecimals += d
            if (!isTaxLine) nonTaxDecimals += d
          }
        }
      }
    }

    if (totalAmount == null) {
      val l = liters
      val p = pricePerLiter
      val candidates = nonTaxDecimals.ifEmpty { allDecimals }
      if (l != null && p != null && l > 0.0 && p > 0.0) {
        val expected = l * p
        totalAmount = candidates.minByOrNull { kotlin.math.abs(it - expected) }
          ?.takeIf { kotlin.math.abs(it - expected) <= expected * 0.03 }
          ?: (kotlin.math.round(expected * 100.0) / 100.0)
      } else if (candidates.isNotEmpty()) {
        totalAmount = candidates.maxOrNull()
      }
    }
    if (liters != null && totalAmount != null && pricePerLiter == null && liters > 0.0) {
      pricePerLiter = (totalAmount / liters)
    } else if (pricePerLiter != null && totalAmount != null && liters == null && pricePerLiter > 0.0) {
      liters = (totalAmount / pricePerLiter)
    }

    return ParsedReceiptResult(
      totalAmount = totalAmount,
      liters = liters,
      pricePerLiter = pricePerLiter,
      odometerKm = odometerKm,
      stationHint = stationHint,
      rawText = ocrText,
    )
  }
}
