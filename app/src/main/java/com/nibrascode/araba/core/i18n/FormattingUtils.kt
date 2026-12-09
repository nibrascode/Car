package com.nibrascode.araba.core.i18n

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.NumeralStyle
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object FormattingUtils {
  private val arabicIndicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
  private const val KM_PER_MILE = 1.609344

  fun applyNumeralStyle(input: String, numeralStyle: NumeralStyle): String {
    if (numeralStyle != NumeralStyle.ARABIC_INDIC) return input
    val sb = StringBuilder(input.length)
    for (ch in input) {
      if (ch in '0'..'9') {
        sb.append(arabicIndicDigits[ch - '0'])
      } else {
        sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun formatInt(value: Int, numeralStyle: NumeralStyle, withGrouping: Boolean = true): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val pattern = if (withGrouping) "#,##0" else "0"
    val formatted = DecimalFormat(pattern, symbols).format(value)
    return applyNumeralStyle(formatted, numeralStyle)
  }

  fun formatDecimal(value: Double, decimals: Int = 1, numeralStyle: NumeralStyle): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val fraction = if (decimals <= 0) "" else "." + "0".repeat(decimals)
    val formatted = DecimalFormat("#,##0$fraction", symbols).format(value)
    return applyNumeralStyle(formatted, numeralStyle)
  }

  fun kmToDisplayValue(km: Int, distanceUnit: DistanceUnit): Int {
    return if (distanceUnit == DistanceUnit.MILES) {
      (km / KM_PER_MILE).roundToInt()
    } else {
      km
    }
  }

  fun displayValueToKm(value: Int, distanceUnit: DistanceUnit): Int {
    return if (distanceUnit == DistanceUnit.MILES) {
      (value * KM_PER_MILE).roundToInt()
    } else {
      value
    }
  }

  fun formatDistance(
    km: Int,
    distanceUnit: DistanceUnit,
    kmLabel: String,
    milesLabel: String,
    numeralStyle: NumeralStyle,
  ): String {
    val displayValue = kmToDisplayValue(km, distanceUnit)
    val unitLabel = if (distanceUnit == DistanceUnit.MILES) milesLabel else kmLabel
    return "${formatInt(displayValue, numeralStyle)} $unitLabel"
  }

  fun formatKm(km: Int, unitLabel: String, numeralStyle: NumeralStyle): String {
    return "${formatInt(km, numeralStyle)} $unitLabel"
  }

  fun formatCurrency(
    amount: Double,
    currency: CurrencyCode,
    language: AppLanguage,
    numeralStyle: NumeralStyle,
  ): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val formatted = DecimalFormat("#,##0.##", symbols).format(amount)
    val digits = applyNumeralStyle(formatted, numeralStyle)
    val unit = if (language == AppLanguage.ARABIC) currency.symbolAr else currency.symbolEn
    return "$digits $unit"
  }

  fun formatDate(
    epochMillis: Long,
    language: AppLanguage,
    numeralStyle: NumeralStyle,
  ): String {
    val locale = Locale.forLanguageTag(language.code)
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", locale)
    return applyNumeralStyle(date.format(formatter), numeralStyle)
  }

  fun localDateToEpochMillis(date: LocalDate): Long {
    return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
  }
}
