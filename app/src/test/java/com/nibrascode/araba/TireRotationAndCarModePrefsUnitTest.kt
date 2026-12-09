package com.nibrascode.araba

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.calculator.TireRotationPlan
import com.nibrascode.araba.data.calculator.TireSafetyCalculator
import com.nibrascode.araba.data.calculator.TireSeasonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class TireRotationAndCarModePrefsUnitTest {

  @Test
  fun tireRotationPlanner_detectsFreshDueSoonAndOverdue() {
    val winterJan = ZonedDateTime.of(2026, 1, 15, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
    val summerJul = ZonedDateTime.of(2026, 7, 15, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    val rotationRecord = TireRecord(
      id = 1L,
      vehicleId = 1L,
      actionType = TireActionType.ROTATION,
      size = "215/55 R17",
      dateMillis = winterJan,
      odometerKm = 50_000,
      conditionStatus = TireConditionStatus.GOOD,
    )

    val fresh: TireRotationPlan = TireSafetyCalculator.evaluateRotationAndSeason(
      records = listOf(rotationRecord),
      currentOdometerKm = 52_500,
      lang = AppLanguage.AZERBAIJANI,
      nowMillis = winterJan,
    )
    assertEquals(2_500, fresh.kmSinceLastRotation)
    assertFalse(fresh.isRotationDue)
    assertFalse(fresh.isDueSoon)
    assertEquals(TireSeasonPhase.WINTER_COLD, fresh.seasonPhase)
    assertEquals("215/55 R17", fresh.latestTireSize)

    val dueSoon = TireSafetyCalculator.evaluateRotationAndSeason(
      records = listOf(rotationRecord),
      currentOdometerKm = 58_500,
      lang = AppLanguage.ENGLISH,
      nowMillis = summerJul,
    )
    assertEquals(8_500, dueSoon.kmSinceLastRotation)
    assertFalse(dueSoon.isRotationDue)
    assertTrue(dueSoon.isDueSoon)
    assertEquals(TireSeasonPhase.SUMMER_WARM, dueSoon.seasonPhase)

    val overdue = TireSafetyCalculator.evaluateRotationAndSeason(
      records = listOf(rotationRecord),
      currentOdometerKm = 61_200,
      lang = AppLanguage.ENGLISH,
      nowMillis = summerJul,
    )
    assertEquals(11_200, overdue.kmSinceLastRotation)
    assertTrue(overdue.isRotationDue)
    assertEquals(1.0f, overdue.progressRatio, 0.001f)
  }

  @Test
  fun userPreferences_includesCarModeQuickAction() {
    assertTrue("car_mode" in UserPreferences.ALL_QUICK_ACTIONS)
    assertTrue("car_mode" in UserPreferences.DEFAULT_QUICK_ACTIONS)
  }
}
