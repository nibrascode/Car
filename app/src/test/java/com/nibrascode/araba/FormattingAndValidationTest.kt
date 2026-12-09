package com.nibrascode.araba

import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.NumeralStyle
import com.nibrascode.araba.ui.vehicle.RegistrationErrorKey
import com.nibrascode.araba.ui.vehicle.VehicleFormState
import com.nibrascode.araba.ui.vehicle.VehicleRegistrationViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattingAndValidationTest {

  @Test
  fun `arabic indic numerals convert digits accurately`() {
    assertEquals("١٢٥,٤٠٠", FormattingUtils.formatInt(125400, NumeralStyle.ARABIC_INDIC))
    assertEquals("2025", FormattingUtils.formatInt(2025, NumeralStyle.WESTERN, withGrouping = false))
    assertEquals("٢٠٢٥", FormattingUtils.formatInt(2025, NumeralStyle.ARABIC_INDIC, withGrouping = false))
  }

  @Test
  fun `currency formatting respects language and numeral style`() {
    val aznAz = FormattingUtils.formatCurrency(45000.0, CurrencyCode.AZN, AppLanguage.AZERBAIJANI, NumeralStyle.WESTERN)
    assertEquals("45,000 ₼", aznAz)

    val sarAr = FormattingUtils.formatCurrency(125000.0, CurrencyCode.SAR, AppLanguage.ARABIC, NumeralStyle.ARABIC_INDIC)
    assertEquals("١٢٥,٠٠٠ ر.س", sarAr)

    val eurTr = FormattingUtils.formatCurrency(99.5, CurrencyCode.EUR, AppLanguage.TURKISH, NumeralStyle.WESTERN)
    assertEquals("99.5 €", eurTr)
  }

  @Test
  fun `distance formatting and km-miles conversion work accurately`() {
    assertEquals("10,000 km", FormattingUtils.formatDistance(10000, DistanceUnit.KM, "km", "mi", NumeralStyle.WESTERN))
    assertEquals("62,137 mi", FormattingUtils.formatDistance(100000, DistanceUnit.MILES, "km", "mi", NumeralStyle.WESTERN))
    val km = FormattingUtils.displayValueToKm(100, DistanceUnit.MILES)
    assertEquals(161, km)
  }

  @Test
  fun `vehicle form validation rejects invalid inputs and accepts valid inputs`() {
    val invalid = VehicleFormState(
      manufacturer = "",
      model = "",
      modelYear = "1899",
      registrationPlate = "",
      currentOdometerKm = "",
      vin = "INVALID_IOQ_12345",
      engineCapacityCc = "0",
    )
    val errors = VehicleRegistrationViewModel.validate(invalid)
    assertEquals(RegistrationErrorKey.MANUFACTURER_REQUIRED, errors["manufacturer"])
    assertEquals(RegistrationErrorKey.MODEL_REQUIRED, errors["model"])
    assertEquals(RegistrationErrorKey.YEAR_INVALID, errors["year"])
    assertEquals(RegistrationErrorKey.PLATE_REQUIRED, errors["plate"])
    assertEquals(RegistrationErrorKey.ODOMETER_INVALID, errors["odometer"])
    assertEquals(RegistrationErrorKey.VIN_INVALID, errors["vin"])
    assertEquals(RegistrationErrorKey.ENGINE_CAPACITY_INVALID, errors["capacity"])

    val valid = VehicleFormState(
      manufacturer = "Toyota",
      model = "Land Cruiser",
      modelYear = "2024",
      registrationPlate = "99 AA 001",
      currentOdometerKm = "18500",
      vin = "JTMHV05J004123456",
      engineCapacityCc = "3500",
      purchasePrice = "315000",
    )
    assertTrue(VehicleRegistrationViewModel.validate(valid).isEmpty())
  }

  @Test
  fun `all five languages define non-empty strings for all country regions`() {
    assertTrue(AppLanguage.ARABIC.isRtl)
    assertFalse(AppLanguage.ENGLISH.isRtl)
    assertFalse(AppLanguage.AZERBAIJANI.isRtl)
    assertFalse(AppLanguage.TURKISH.isRtl)
    assertFalse(AppLanguage.RUSSIAN.isRtl)

    AppLanguage.entries.forEach { lang ->
      val s = stringsForLanguage(lang)
      assertTrue(s.dashboardTitle.isNotBlank())
      assertTrue(s.garageTitle.isNotBlank())
      assertTrue(s.onboardingGetStarted.isNotBlank())
      CountryRegion.entries.forEach { region ->
        assertTrue(s.countryLabel(region).isNotBlank())
        assertTrue(s.documentComplianceDescription(region).isNotBlank())
      }
    }
  }
}
