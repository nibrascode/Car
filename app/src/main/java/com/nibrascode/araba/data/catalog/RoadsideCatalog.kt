package com.nibrascode.araba.data.catalog

import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.DashboardWarningLight
import com.nibrascode.araba.core.model.WarningSeverity

data class EmergencyServiceContact(
  val label: String,
  val number: String,
)

object RoadsideCatalog {
  val warningLights: List<DashboardWarningLight> = listOf(
    DashboardWarningLight("oil_pressure", WarningSeverity.CRITICAL_STOP, "OIL"),
    DashboardWarningLight("coolant_temp", WarningSeverity.CRITICAL_STOP, "TEMP"),
    DashboardWarningLight("brake_system", WarningSeverity.CRITICAL_STOP, "BRAKE"),
    DashboardWarningLight("battery", WarningSeverity.CRITICAL_STOP, "BATT"),
    DashboardWarningLight("check_engine", WarningSeverity.CAUTION_SERVICE, "MIL"),
    DashboardWarningLight("airbag", WarningSeverity.CAUTION_SERVICE, "SRS"),
    DashboardWarningLight("abs", WarningSeverity.CAUTION_SERVICE, "ABS"),
    DashboardWarningLight("steering", WarningSeverity.CAUTION_SERVICE, "EPS"),
    DashboardWarningLight("epc", WarningSeverity.CAUTION_SERVICE, "EPC"),
    DashboardWarningLight("dpf", WarningSeverity.CAUTION_SERVICE, "DPF"),
    DashboardWarningLight("tpms", WarningSeverity.INFO_ADVISORY, "TPMS"),
    DashboardWarningLight("esc", WarningSeverity.INFO_ADVISORY, "ESC"),
  )

  fun emergencyContacts(region: CountryRegion): List<EmergencyServiceContact> = when (region) {
    CountryRegion.AZERBAIJAN -> listOf(
      EmergencyServiceContact("Unified Emergency (FHN)", "112"),
      EmergencyServiceContact("Police / Traffic (DYP)", "102"),
      EmergencyServiceContact("Medical Ambulance", "103"),
      EmergencyServiceContact("Traffic Police Hotline", "902"),
    )
    CountryRegion.SAUDI_ARABIA -> listOf(
      EmergencyServiceContact("Unified Emergency", "911"),
      EmergencyServiceContact("Traffic Police (Muroor)", "993"),
      EmergencyServiceContact("Red Crescent Ambulance", "997"),
      EmergencyServiceContact("Civil Defense", "998"),
      EmergencyServiceContact("Najm Accident Support", "920000560"),
    )
    CountryRegion.TURKEY -> listOf(
      EmergencyServiceContact("Unified Emergency", "112"),
      EmergencyServiceContact("Police", "155"),
      EmergencyServiceContact("Highways Roadside Info", "159"),
    )
    CountryRegion.UAE -> listOf(
      EmergencyServiceContact("Police / Traffic", "999"),
      EmergencyServiceContact("Ambulance", "998"),
      EmergencyServiceContact("Civil Defense", "997"),
    )
    CountryRegion.QATAR -> listOf(
      EmergencyServiceContact("Unified Emergency", "999"),
    )
    CountryRegion.KUWAIT -> listOf(
      EmergencyServiceContact("Unified Emergency", "112"),
    )
    CountryRegion.RUSSIA -> listOf(
      EmergencyServiceContact("Unified Emergency", "112"),
      EmergencyServiceContact("Police", "102"),
      EmergencyServiceContact("Ambulance", "103"),
    )
    CountryRegion.UNITED_KINGDOM -> listOf(
      EmergencyServiceContact("Emergency Police / Fire / Med", "999"),
      EmergencyServiceContact("EU Unified Emergency", "112"),
      EmergencyServiceContact("Police Non-Emergency", "101"),
    )
    CountryRegion.UNITED_STATES -> listOf(
      EmergencyServiceContact("Emergency 911", "911"),
    )
    CountryRegion.EUROPE, CountryRegion.GLOBAL -> listOf(
      EmergencyServiceContact("European / International SOS", "112"),
      EmergencyServiceContact("North America / Global 911", "911"),
    )
  }
}
