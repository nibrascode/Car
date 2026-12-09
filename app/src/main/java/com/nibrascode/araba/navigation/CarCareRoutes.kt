package com.nibrascode.araba.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
  @Serializable
  data object Onboarding : AppRoute

  @Serializable
  data object Dashboard : AppRoute

  @Serializable
  data object Garage : AppRoute

  @Serializable
  data object ServicesHub : AppRoute

  @Serializable
  data object ExpenseAnalytics : AppRoute

  @Serializable
  data object ToolsHub : AppRoute

  @Serializable
  data class VehicleRegistration(val vehicleId: Long? = null) : AppRoute

  @Serializable
  data class VehicleProfile(val vehicleId: Long) : AppRoute

  @Serializable
  data object Maintenance : AppRoute

  @Serializable
  data object Fuel : AppRoute

  @Serializable
  data object Repairs : AppRoute

  @Serializable
  data object Tires : AppRoute

  @Serializable
  data object Documents : AppRoute

  @Serializable
  data object Reminders : AppRoute

  @Serializable
  data object HealthCenter : AppRoute

  @Serializable
  data object AiAssistant : AppRoute

  @Serializable
  data object ObdLab : AppRoute

  @Serializable
  data object Backup : AppRoute

  @Serializable
  data object RoadsideSos : AppRoute

  @Serializable
  data class ResalePassport(val vehicleId: Long? = null) : AppRoute

  @Serializable
  data object TripLogbook : AppRoute

  @Serializable
  data class SmartScanner(val initialMode: String = "receipt") : AppRoute

  @Serializable
  data object Parking : AppRoute

  @Serializable
  data object EvCharging : AppRoute

  @Serializable
  data object SeasonalForecast : AppRoute

  @Serializable
  data object Settings : AppRoute

  @Serializable
  data object AboutPrivacy : AppRoute

  @Serializable
  data object VehicleComparison : AppRoute

  @Serializable
  data object WorkshopsAndWarranty : AppRoute

  @Serializable
  data object FinesAndClaims : AppRoute

  @Serializable
  data object SharedGarage : AppRoute

  @Serializable
  data object GlobalSearch : AppRoute

  @Serializable
  data object InspectionChecklist : AppRoute

  @Serializable
  data class AutoCareGuide(val initialTab: Int = 0) : AppRoute

  @Serializable
  data object DriveVoiceLab : AppRoute

  @Serializable
  data object CarMode : AppRoute
}
