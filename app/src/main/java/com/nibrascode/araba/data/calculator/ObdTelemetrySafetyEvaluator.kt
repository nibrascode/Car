package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.WarningSeverity
import com.nibrascode.araba.core.obd.ObdLiveTelemetry
import kotlin.math.abs

enum class ObdSafetyAlertType {
  OVERHEAT_CRITICAL,
  OVERHEAT_CAUTION,
  VOLTAGE_LOW,
  VOLTAGE_OVERCHARGE,
  FUEL_TRIM_ANOMALY,
}

data class ObdTelemetryAlert(
  val type: ObdSafetyAlertType,
  val severity: WarningSeverity,
  val measuredValue: String,
)

object ObdTelemetrySafetyEvaluator {

  fun evaluate(telemetry: ObdLiveTelemetry?): List<ObdTelemetryAlert> {
    if (telemetry == null) return emptyList()
    val alerts = mutableListOf<ObdTelemetryAlert>()

    telemetry.coolantTempC?.let { temp ->
      when {
        temp >= 110 -> alerts += ObdTelemetryAlert(
          type = ObdSafetyAlertType.OVERHEAT_CRITICAL,
          severity = WarningSeverity.CRITICAL_STOP,
          measuredValue = "$temp °C",
        )
        temp >= 103 -> alerts += ObdTelemetryAlert(
          type = ObdSafetyAlertType.OVERHEAT_CAUTION,
          severity = WarningSeverity.CAUTION_SERVICE,
          measuredValue = "$temp °C",
        )
      }
    }

    telemetry.batteryVoltageV?.let { volts ->
      when {
        volts < 11.7 -> alerts += ObdTelemetryAlert(
          type = ObdSafetyAlertType.VOLTAGE_LOW,
          severity = WarningSeverity.CRITICAL_STOP,
          measuredValue = "%.2f V".format(volts),
        )
        volts < 12.2 -> alerts += ObdTelemetryAlert(
          type = ObdSafetyAlertType.VOLTAGE_LOW,
          severity = WarningSeverity.CAUTION_SERVICE,
          measuredValue = "%.2f V".format(volts),
        )
        volts > 15.2 -> alerts += ObdTelemetryAlert(
          type = ObdSafetyAlertType.VOLTAGE_OVERCHARGE,
          severity = WarningSeverity.CRITICAL_STOP,
          measuredValue = "%.2f V".format(volts),
        )
      }
    }

    val totalTrim = (telemetry.stftPercent ?: 0.0) + (telemetry.ltftPercent ?: 0.0)
    if ((telemetry.stftPercent != null || telemetry.ltftPercent != null) && abs(totalTrim) >= 18.0) {
      alerts += ObdTelemetryAlert(
        type = ObdSafetyAlertType.FUEL_TRIM_ANOMALY,
        severity = WarningSeverity.CAUTION_SERVICE,
        measuredValue = "${if (totalTrim >= 0) "+" else ""}%.1f%%".format(totalTrim),
      )
    }

    return alerts.sortedBy {
      when (it.severity) {
        WarningSeverity.CRITICAL_STOP -> 0
        WarningSeverity.CAUTION_SERVICE -> 1
        WarningSeverity.INFO_ADVISORY -> 2
      }
    }
  }
}
