package com.nibrascode.araba

import com.nibrascode.araba.core.export.BackupDataSnapshot
import com.nibrascode.araba.core.export.BackupInspectionReportDto
import com.nibrascode.araba.core.export.BackupVehicleDto
import com.nibrascode.araba.core.export.BackupVehicleTechSpecDto
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.AdvisoryRiskLevel
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceSchedule
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.TripLog
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VoiceQuickLogType
import com.nibrascode.araba.data.calculator.DrivingPaceCalculator
import com.nibrascode.araba.data.calculator.InspectionChecklistCatalog
import com.nibrascode.araba.data.calculator.ModelAdvisoryEngine
import com.nibrascode.araba.data.calculator.VoiceCommandParser
import com.nibrascode.araba.data.catalog.VehicleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class PaceVoiceCatalogAndAdvisoryUnitTest {

  private val now = 1_750_000_000_000L

  private fun sampleVehicle(
    manufacturer: String = "Toyota",
    model: String = "Camry",
    year: Int = 2021,
    assemblyCountry: String = "Japan",
    fuelType: FuelType = FuelType.PETROL,
    transmission: TransmissionType = TransmissionType.AUTOMATIC,
    odoKm: Int = 85_000,
  ) = Vehicle(
    id = 1L,
    manufacturer = manufacturer,
    model = model,
    modelYear = year,
    assemblyCountry = assemblyCountry,
    registrationPlate = "77-AA-001",
    fuelType = fuelType,
    transmission = transmission,
    currentOdometerKm = odoKm,
    odometerUpdatedAt = now,
    currency = CurrencyCode.AZN,
    createdAt = now - TimeUnit.DAYS.toMillis(60),
    updatedAt = now,
  )

  @Test
  fun drivingPaceCalculator_predictsWeeklyMonthlyAndServiceDueDays() {
    val vehicle = sampleVehicle(odoKm = 48_000)
    val fuelLogs = listOf(
      FuelLog(
        id = 1L,
        vehicleId = 1L,
        dateMillis = now - TimeUnit.DAYS.toMillis(20),
        odometerKm = 46_000,
        liters = 45.0,
        pricePerLiter = 1.1,
        totalAmount = 49.5,
      ),
    )
    val schedules = listOf(
      MaintenanceSchedule(
        id = 1L,
        vehicleId = 1L,
        itemType = MaintenanceItemType.ENGINE_OIL,
        nextServiceMileageKm = 50_000,
      ),
    )

    val pred = DrivingPaceCalculator.compute(
      vehicle = vehicle,
      fuelLogs = fuelLogs,
      evSessions = emptyList(),
      trips = emptyList(),
      schedules = schedules,
      nowMillis = now,
    )

    assertNotNull(pred)
    assertEquals(100.0, pred!!.averageDailyKm, 0.5)
    assertEquals(700, pred.weeklyKm)
    assertEquals(3000, pred.monthlyKm)
    assertEquals(2_000, pred.soonestRemainingKm)
    assertEquals(20, pred.estimatedDaysUntilDue)
  }

  @Test
  fun drivingPaceCalculator_fallsBackToTripsWhenFuelLogsAbsent() {
    val vehicle = sampleVehicle(odoKm = 15_000)
    val trips = listOf(
      TripLog(
        id = 1L,
        vehicleId = 1L,
        title = "Baku - Ganja",
        startDateMillis = now - TimeUnit.DAYS.toMillis(14),
        distanceKm = 700,
      ),
    )

    val pred = DrivingPaceCalculator.compute(
      vehicle = vehicle,
      fuelLogs = emptyList(),
      evSessions = emptyList(),
      trips = trips,
      schedules = emptyList(),
      nowMillis = now,
    )

    assertNotNull(pred)
    assertTrue(pred!!.weeklyKm in 340..360)
    assertTrue(pred.monthlyKm in 1400..1600)
  }

  @Test
  fun voiceCommandParser_parsesMultilingualFuelOdometerAndExpenseCommands() {
    val fuelAz = VoiceCommandParser.parse("Benzin 40 L 65")
    assertEquals(VoiceQuickLogType.FUEL, fuelAz.actionType)
    assertEquals(40.0, fuelAz.liters ?: 0.0, 0.01)
    assertEquals(65.0, fuelAz.amount ?: 0.0, 0.01)

    val odoEn = VoiceCommandParser.parse("Odometer 125400")
    assertEquals(VoiceQuickLogType.ODOMETER, odoEn.actionType)
    assertEquals(125_400, odoEn.odometerKm)

    val expTr = VoiceCommandParser.parse("Yıkama 250")
    assertEquals(VoiceQuickLogType.EXPENSE, expTr.actionType)
    assertEquals(250.0, expTr.amount ?: 0.0, 0.01)

    val maintRu = VoiceCommandParser.parse("Масло сервис 140")
    assertEquals(VoiceQuickLogType.MAINTENANCE, maintRu.actionType)
    assertEquals(140.0, maintRu.amount ?: 0.0, 0.01)
  }

  @Test
  fun inspectionChecklistCatalog_has30ItemsAndComputesWeightedScore() {
    assertEquals(30, InspectionChecklistCatalog.items.size)
    val allPass = InspectionChecklistCatalog.defaultStatuses()
    assertEquals(100, InspectionChecklistCatalog.calculateScorePercent(allPass))

    val mixed = allPass.toMutableMap().apply {
      this["ext_paint_panels"] = InspectionStatus.ATTENTION
      this["drv_gear_shifts"] = InspectionStatus.FAIL
    }
    // 28 * 1.0 + 1 * 0.5 + 1 * 0.0 = 28.5 / 30 = 95%
    assertEquals(95, InspectionChecklistCatalog.calculateScorePercent(mixed))
  }

  @Test
  fun vehicleCatalog_containsGlobalBrandsModelsYearsAndMultiCountryOrigins() {
    assertTrue(VehicleCatalog.catalog.size >= 35)
    val camryCountries = VehicleCatalog.assemblyCountriesFor("Toyota", "Camry")
    assertTrue(camryCountries.contains("Japan"))
    assertTrue(camryCountries.contains("USA"))

    val corollaCountries = VehicleCatalog.assemblyCountriesFor("Toyota", "Corolla")
    assertTrue(corollaCountries.contains("Turkey"))
    assertTrue(corollaCountries.contains("Japan"))

    val camryYears = VehicleCatalog.yearsFor("Toyota", "Camry")
    assertTrue(camryYears.contains(2026))
    assertTrue(camryYears.contains(1995))

    val countryList = CountryRegion.entries
    assertEquals(AppLanguage.AZERBAIJANI, CountryRegion.AZERBAIJAN.defaultLanguage)
    assertEquals(AppLanguage.TURKISH, CountryRegion.TURKEY.defaultLanguage)
    assertEquals(AppLanguage.RUSSIAN, CountryRegion.RUSSIA.defaultLanguage)
    assertEquals(AppLanguage.ARABIC, CountryRegion.SAUDI_ARABIA.defaultLanguage)
    assertTrue(countryList.isNotEmpty())
  }

  @Test
  fun modelAdvisoryEngine_generatesNativeLocalizedGuidancePerLanguage() {
    val nissanCvt = sampleVehicle(
      manufacturer = "Nissan",
      model = "Qashqai",
      year = 2018,
      assemblyCountry = "UK",
      transmission = TransmissionType.CVT,
      odoKm = 135_000,
    )

    val az = ModelAdvisoryEngine.analyze(nissanCvt, AppLanguage.AZERBAIJANI, DistanceUnit.KM)
    val tr = ModelAdvisoryEngine.analyze(nissanCvt, AppLanguage.TURKISH, DistanceUnit.KM)
    val ru = ModelAdvisoryEngine.analyze(nissanCvt, AppLanguage.RUSSIAN, DistanceUnit.KM)
    val ar = ModelAdvisoryEngine.analyze(nissanCvt, AppLanguage.ARABIC, DistanceUnit.KM)
    val en = ModelAdvisoryEngine.analyze(nissanCvt, AppLanguage.ENGLISH, DistanceUnit.MILES)

    assertTrue(az.commonIssues.isNotEmpty() && az.attentionPoints.isNotEmpty())
    assertTrue(tr.commonIssues.isNotEmpty() && tr.attentionPoints.isNotEmpty())
    assertTrue(ru.commonIssues.isNotEmpty() && ru.attentionPoints.isNotEmpty())
    assertTrue(ar.commonIssues.isNotEmpty() && ar.attentionPoints.isNotEmpty())
    assertTrue(en.commonIssues.isNotEmpty() && en.attentionPoints.isNotEmpty())

    // Distinct language text
    assertNotEquals(az.overviewNote, en.overviewNote)
    assertNotEquals(tr.overviewNote, ru.overviewNote)
    assertNotEquals(ar.assemblyCountryNote, en.assemblyCountryNote)

    // CVT + overdue schedule escalates risk properly
    val overdueSchedule = MaintenanceSchedule(
      id = 2L,
      vehicleId = 1L,
      itemType = MaintenanceItemType.TRANSMISSION_OIL,
      nextServiceMileageKm = 120_000,
    )
    val escalated = ModelAdvisoryEngine.analyze(
      vehicle = nissanCvt,
      language = AppLanguage.AZERBAIJANI,
      schedules = listOf(overdueSchedule),
    )
    assertEquals(AdvisoryRiskLevel.HIGH, escalated.riskLevel)

    // Country strings helper resolves properly in all languages
    VehicleCatalog.ALL_ASSEMBLY_COUNTRIES.forEach { key ->
      AppLanguage.entries.forEach { lang ->
        assertTrue(stringsForLanguage(lang).assemblyCountryLabel(key).isNotBlank())
      }
    }
  }

  @Test
  fun backupSnapshot_preservesAssemblyCountryInspectionsAndTechSpecs() {
    val snapshot = BackupDataSnapshot(
      exportedAtMillis = now,
      vehicles = listOf(
        BackupVehicleDto(
          id = 1L,
          manufacturer = "Hyundai",
          model = "Elantra",
          modelYear = 2022,
          assemblyCountry = "South Korea",
          registrationPlate = "10-AA-202",
          fuelType = FuelType.PETROL.key,
          transmission = TransmissionType.AUTOMATIC.key,
          currentOdometerKm = 42_000,
          odometerUpdatedAt = now,
          currency = CurrencyCode.AZN.code,
          createdAt = now,
          updatedAt = now,
        ),
      ),
      schedules = emptyList(),
      maintenanceRecords = emptyList(),
      fuelLogs = emptyList(),
      expenses = emptyList(),
      repairs = emptyList(),
      tires = emptyList(),
      documents = emptyList(),
      reminders = emptyList(),
      inspectionReports = listOf(
        BackupInspectionReportDto(
          vehicleId = 1L,
          title = "Pre-Purchase",
          inspectedAtMillis = now,
          odometerKm = 42_000,
          scorePercent = 95,
          createdAt = now,
        ),
      ),
      vehicleTechSpecs = listOf(
        BackupVehicleTechSpecDto(
          vehicleId = 1L,
          oilViscosity = "5W-30",
          oilCapacityLiters = "4.2",
          updatedAt = now,
        ),
      ),
    )
    assertEquals(8, snapshot.schemaVersion)
    assertEquals("South Korea", snapshot.vehicles.first().assemblyCountry)
    assertEquals(1, snapshot.inspectionReports.size)
    assertEquals(1, snapshot.vehicleTechSpecs.size)
  }

  @Test
  fun globalLanguages_allSupportedWithTranslationsAndAdvisories() {
    assertTrue(AppLanguage.entries.size >= 40)
    val vehicle = sampleVehicle(
      manufacturer = "Toyota",
      model = "RAV4",
      year = 2023,
      assemblyCountry = "Japan",
      fuelType = FuelType.HYBRID,
      transmission = TransmissionType.CVT,
      odoKm = 48_000,
    )

    AppLanguage.entries.forEach { lang ->
      assertTrue(lang.code.isNotBlank())
      assertTrue(lang.nativeName.isNotBlank())
      assertTrue(lang.englishName.isNotBlank())

      val strings = stringsForLanguage(lang)
      assertTrue(strings.onboardingSelectLanguage.isNotBlank())
      assertTrue(strings.regModelSpecsTitle.isNotBlank())

      val advisory = ModelAdvisoryEngine.analyze(vehicle, lang, DistanceUnit.KM)
      assertTrue(advisory.overviewNote.isNotBlank())
      assertTrue(advisory.assemblyCountryNote.isNotBlank())
      assertTrue(advisory.mileageStageNote.isNotBlank())
      assertTrue(advisory.commonIssues.isNotEmpty())
      assertTrue(advisory.attentionPoints.isNotEmpty())
    }

    val deStrings = stringsForLanguage(AppLanguage.GERMAN)
    val jaStrings = stringsForLanguage(AppLanguage.JAPANESE)
    assertNotEquals(deStrings.navDashboard, jaStrings.navDashboard)
  }

  @Test
  fun vehicleCatalog_resolvesTechnicalSpecsPerModelAndYear() {
    assertTrue(VehicleCatalog.catalog.size >= 100)

    val camrySpecs = VehicleCatalog.resolveModelSpecs("Toyota", "Camry", 2024)
    assertNotNull(camrySpecs)
    assertTrue(camrySpecs!!.engineSummary.isNotBlank())
    assertTrue((camrySpecs.engineCapacityCc ?: 0) >= 2000)
    assertTrue(camrySpecs.horsePowerRange.isNotBlank())
    assertTrue(camrySpecs.drivetrain.isNotBlank())
    assertTrue(camrySpecs.oilViscosity.isNotBlank())
    assertTrue(camrySpecs.oilCapacityLiters.isNotBlank())
    assertTrue(camrySpecs.tireSizes.isNotBlank())

    val zeekrSpecs = VehicleCatalog.resolveModelSpecs("Zeekr", "001", 2025)
    assertNotNull(zeekrSpecs)
    assertEquals(FuelType.ELECTRIC, zeekrSpecs!!.fuelType)
    assertEquals(TransmissionType.SINGLE_SPEED, zeekrSpecs.transmission)

    val kiaModels = VehicleCatalog.modelsForMake("Kia")
    assertTrue(kiaModels.size >= 30)
    assertTrue("K5 / Optima" in kiaModels)
    assertTrue("Sportage" in kiaModels)
    assertTrue("Soul" in kiaModels)
    assertTrue("Stinger" in kiaModels)
    assertTrue("EV3" in kiaModels)

    assertTrue(VehicleCatalog.modelsForMake("Khazar").isNotEmpty())
    assertTrue(VehicleCatalog.modelsForMake("Togg").isNotEmpty())
    assertTrue(VehicleCatalog.modelsForMake("UAZ").isNotEmpty())
    assertTrue(VehicleCatalog.modelsForMake("NIO").isNotEmpty())

    VehicleCatalog.catalog.forEach { make ->
      val distinctNames = make.models.map { it.name.trim().lowercase() }.distinct()
      assertEquals("Duplicate models found in ${make.manufacturer}", distinctNames.size, make.models.size)
    }
  }

  @Test
  fun deepModelKnowledgeBase_returnsExactEngineAndGearboxRisks() {
    val kiaK5 = sampleVehicle(
      manufacturer = "Kia",
      model = "K5 / Optima",
      year = 2016,
      assemblyCountry = "South Korea",
      fuelType = FuelType.PETROL,
      transmission = TransmissionType.AUTOMATIC,
      odoKm = 135_000,
    )
    val kiaAz = ModelAdvisoryEngine.analyze(kiaK5, AppLanguage.AZERBAIJANI)
    assertTrue(kiaAz.commonIssues.any { "Theta-II" in it || "LPI" in it })

    val kiaEv6 = kiaK5.copy(model = "EV6", modelYear = 2023, fuelType = FuelType.ELECTRIC, transmission = TransmissionType.SINGLE_SPEED)
    val ev6En = ModelAdvisoryEngine.analyze(kiaEv6, AppLanguage.ENGLISH)
    assertTrue(ev6En.commonIssues.any { "ICCU" in it })

    val bmwN20 = kiaK5.copy(manufacturer = "BMW", model = "3 Series", modelYear = 2014, assemblyCountry = "Germany", currentOdometerKm = 115_000)
    val bmwRu = ModelAdvisoryEngine.analyze(bmwN20, AppLanguage.RUSSIAN)
    assertTrue(bmwRu.commonIssues.any { "N20" in it || "OFHG" in it })

    val khazar = kiaK5.copy(manufacturer = "Khazar", model = "SD", modelYear = 2021, assemblyCountry = "Azerbaijan", currentOdometerKm = 82_000)
    val khazarAz = ModelAdvisoryEngine.analyze(khazar, AppLanguage.AZERBAIJANI)
    assertTrue(khazarAz.commonIssues.any { "EF7" in it })

    val priusDe = ModelAdvisoryEngine.analyze(
      kiaK5.copy(manufacturer = "Toyota", model = "Prius", modelYear = 2013, fuelType = FuelType.HYBRID, assemblyCountry = "Japan"),
      AppLanguage.GERMAN,
    )
    assertTrue(priusDe.commonIssues.any { "EGR" in it || "head gasket" in it })
    assertNotNull(priusDe.oilSchedule)
  }

  @Test
  fun autoCareGuideCatalog_providesVehicleSpecificOilIntervalsAndSymptoms() {
    val kiaOil = com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog.recommendForVehicle(
      sampleVehicle(manufacturer = "Kia", model = "K5 / Optima", fuelType = FuelType.PETROL, transmission = TransmissionType.AUTOMATIC),
      AppLanguage.AZERBAIJANI,
    )
    assertTrue("5.000" in kiaOil.engineOilInterval)
    assertTrue("50.000" in kiaOil.gearboxOilInterval)

    val altimaCvtOil = com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog.recommendForVehicle(
      sampleVehicle(manufacturer = "Nissan", model = "Altima", fuelType = FuelType.PETROL, transmission = TransmissionType.CVT),
      AppLanguage.AZERBAIJANI,
    )
    assertTrue("40.000" in altimaCvtOil.gearboxOilInterval)
    assertTrue("NS-3" in altimaCvtOil.gearboxOilSpec)

    val bydEvOil = com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog.recommendForVehicle(
      sampleVehicle(manufacturer = "BYD", model = "Seal", fuelType = FuelType.ELECTRIC, transmission = TransmissionType.SINGLE_SPEED),
      AppLanguage.ENGLISH,
    )
    assertTrue("No engine oil" in bydEvOil.engineOilInterval)
    assertTrue("40,000" in bydEvOil.gearboxOilInterval)

    val symptoms = com.nibrascode.araba.data.calculator.SymptomDiagnosisCatalog.allSymptoms()
    assertTrue(symptoms.size >= 15)
    assertTrue(symptoms.any { "AĞ tüstü" in it.symptomTitle.az })
    assertTrue(symptoms.any { "60–80" in it.symptomTitle.az })

    val attentionGuides = com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog.carAttentionGuides()
    val oilGuides = com.nibrascode.araba.data.calculator.AutoCareOilAndAttentionCatalog.oilChangeIntervals()
    assertTrue(attentionGuides.size >= 7)
    assertTrue(oilGuides.size >= 7)
  }
}
