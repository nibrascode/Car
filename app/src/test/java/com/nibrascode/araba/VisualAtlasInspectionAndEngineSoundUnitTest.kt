package com.nibrascode.araba

import com.nibrascode.araba.core.audio.AcousticPatternVerdict
import com.nibrascode.araba.core.audio.EngineSoundMath
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.InspectionStatus
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.InspectionChecklistCatalog
import com.nibrascode.araba.data.calculator.VisualAtlasCategory
import com.nibrascode.araba.data.calculator.VisualDiagnosticsAtlasCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class VisualAtlasInspectionAndEngineSoundUnitTest {

  @Test
  fun visualAtlas_containsAllCategoriesThresholdsAndLocalizedContent() {
    val entries = VisualDiagnosticsAtlasCatalog.allEntries()
    assertTrue(entries.size >= 16)
    assertTrue(entries.any { it.category == VisualAtlasCategory.TIRES })
    assertTrue(entries.any { it.category == VisualAtlasCategory.BRAKES })
    assertTrue(entries.any { it.category == VisualAtlasCategory.SPARK_PLUGS })
    assertTrue(entries.any { it.category == VisualAtlasCategory.FLUIDS })
    for (entry in entries) {
      assertTrue(entry.title.resolve(AppLanguage.AZERBAIJANI).isNotBlank())
      assertTrue(entry.healthyRefLabel.resolve(AppLanguage.AZERBAIJANI).isNotBlank())
      assertTrue(entry.faultSignalLabel.resolve(AppLanguage.AZERBAIJANI).isNotBlank())
      assertTrue(entry.whatYouSee.resolve(AppLanguage.ENGLISH).isNotBlank())
      assertTrue(entry.actionToTake.resolve(AppLanguage.TURKISH).isNotBlank())
      assertTrue(VisualDiagnosticsAtlasCatalog.thresholdFor(entry.id).resolve(AppLanguage.AZERBAIJANI).isNotBlank())
      assertTrue(VisualDiagnosticsAtlasCatalog.thresholdFor(entry.id).resolve(AppLanguage.ENGLISH).isNotBlank())
    }
  }

  @Test
  fun inspectionCatalog_buildsModelSpecificChecksAndWeightedRedFlagEvaluation() {
    val kiaSportage = Vehicle(
      id = 1L,
      manufacturer = "Kia",
      model = "Sportage",
      modelYear = 2018,
      fuelType = FuelType.PETROL,
      transmission = TransmissionType.AUTOMATIC,
      currentOdometerKm = 135_000,
      registrationPlate = "99-AA-100",
    )
    val items = InspectionChecklistCatalog.buildModelSpecificItems(kiaSportage, AppLanguage.AZERBAIJANI)
    assertTrue(items.size in 3..6)
    assertTrue(items.all { it.key.startsWith(InspectionChecklistCatalog.MODEL_SPEC_PREFIX) })
    assertTrue(items.all { it.label.isNotBlank() })

    val extraKeys = items.map { it.key }
    val allPass = InspectionChecklistCatalog.defaultStatuses(extraKeys)
    assertEquals(100, InspectionChecklistCatalog.calculateScorePercent(allPass, extraKeys))
    val cleanEval = InspectionChecklistCatalog.evaluateInspection(allPass, extraKeys)
    assertEquals(100, cleanEval.weightedScorePercent)
    assertFalse(cleanEval.isDealBreaker)
    assertEquals(0, cleanEval.suggestedDiscountPercent)

    // Standard item fail vs Critical item fail
    val stdFail = allPass.toMutableMap().apply {
      this["ext_mirrors_wipers"] = InspectionStatus.FAIL
    }
    val stdEval = InspectionChecklistCatalog.evaluateInspection(stdFail, extraKeys)
    assertFalse(stdEval.isDealBreaker)

    val criticalFail = allPass.toMutableMap().apply {
      this["ext_frame_welds"] = InspectionStatus.FAIL
      this[extraKeys.first()] = InspectionStatus.FAIL
    }
    val critEval = InspectionChecklistCatalog.evaluateInspection(criticalFail, extraKeys)
    assertTrue(critEval.isDealBreaker)
    assertEquals(2, critEval.criticalFailCount)
    assertTrue(critEval.weightedScorePercent < stdEval.weightedScorePercent)
    assertTrue(critEval.suggestedDiscountPercent >= 12)
  }

  @Test
  fun engineSoundMath_detectsQuietSpectralBandsAndTransientPatterns() {
    val sampleRate = 16_000
    val quietFrame = ShortArray(1024) { 20 }
    val quietMetrics = EngineSoundMath.analyzeFrame(quietFrame, quietFrame.size, sampleRate, 20.0)
    assertFalse(quietMetrics.isTransientSpike)
    assertTrue(quietMetrics.dbSpl in 30..65)

    // Steady ~240Hz tone should dominate chain/tick band
    val steadyHum = ShortArray(1024) { i ->
      (sin(2.0 * PI * 240.0 * i / sampleRate) * 2000.0).roundToInt().toShort()
    }
    val humMetrics = EngineSoundMath.analyzeFrame(steadyHum, steadyHum.size, sampleRate, 1400.0)
    assertTrue(humMetrics.dominantHz in 180..320)
    assertFalse(humMetrics.isTransientSpike)
    assertTrue(humMetrics.chainEnergy > humMetrics.squealEnergy)

    // Sharp knock transient above rolling baseline
    val knockFrame = ShortArray(1024) { 300 }
    knockFrame[400] = 28_000
    knockFrame[401] = -27_000
    val knockMetrics = EngineSoundMath.analyzeFrame(knockFrame, knockFrame.size, sampleRate, 350.0)
    assertTrue(knockMetrics.isTransientSpike)
    assertTrue(knockMetrics.dbSpl > quietMetrics.dbSpl)

    assertEquals(
      AcousticPatternVerdict.DEEP_KNOCK_THUMP,
      EngineSoundMath.classifyPattern(
        avgDb = 78,
        spikesPerSec = 2.5,
        crestFactor = 5.0,
        knockPct = 55,
        chainPct = 25,
        whinePct = 10,
        squealPct = 10,
      ),
    )
    assertEquals(
      AcousticPatternVerdict.HIGH_PITCH_SQUEAL,
      EngineSoundMath.classifyPattern(
        avgDb = 74,
        spikesPerSec = 0.2,
        crestFactor = 2.0,
        knockPct = 10,
        chainPct = 15,
        whinePct = 20,
        squealPct = 55,
      ),
    )
    assertEquals(
      AcousticPatternVerdict.NORMAL_HUM,
      EngineSoundMath.classifyPattern(
        avgDb = 64,
        spikesPerSec = 0.0,
        crestFactor = 1.6,
        knockPct = 30,
        chainPct = 30,
        whinePct = 25,
        squealPct = 15,
      ),
    )
  }
}
