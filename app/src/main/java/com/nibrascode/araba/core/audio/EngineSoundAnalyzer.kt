package com.nibrascode.araba.core.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.nibrascode.araba.core.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class EngineSoundCondition(val key: String) {
  IDLE("idle"),
  REV_2000("rev_2000"),
  DRIVING("driving"),
  UNDER_HOOD("under_hood"),
}

enum class AcousticPatternVerdict {
  WAITING,
  NORMAL_HUM,
  DEEP_KNOCK_THUMP,
  METALLIC_TICK_CHAIN,
  BELT_BEARING_WHINE,
  HIGH_PITCH_SQUEAL;

  fun localizedLabel(lang: AppLanguage): String = when (this) {
    WAITING -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Ölçüm gözlənilir"
      AppLanguage.TURKISH -> "Ölçüm bekleniyor"
      AppLanguage.RUSSIAN -> "Ожидание замера"
      AppLanguage.ARABIC -> "بانتظار القياس"
      else -> "Ready to Measure"
    }
    NORMAL_HUM -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Sabit Mühərrik İşi"
      AppLanguage.TURKISH -> "Dengeli Motor Sesi"
      AppLanguage.RUSSIAN -> "Ровный фон работы"
      AppLanguage.ARABIC -> "صوت محرك مستقر"
      else -> "Balanced Engine Hum"
    }
    DEEP_KNOCK_THUMP -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Aşağı Tezlikli Tappıltı Riski"
      AppLanguage.TURKISH -> "Düşük Frekanslı Vuruntu Riski"
      AppLanguage.RUSSIAN -> "Признаки глубинного стука"
      AppLanguage.ARABIC -> "مؤشر طرق منخفض التردد"
      else -> "Low-Frequency Knock Pattern"
    }
    METALLIC_TICK_CHAIN -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Sep / Klapan Tıqqıltı Bandı"
      AppLanguage.TURKISH -> "Zincir / Supap Şakırtı Bandı"
      AppLanguage.RUSSIAN -> "Цокот клапанов / цепи ГРМ"
      AppLanguage.ARABIC -> "نغمة طقطقة جنزير / صمامات"
      else -> "Valve / Timing Chain Tick Band"
    }
    BELT_BEARING_WHINE -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Kəmər / Podşipnik Vızıltısı"
      AppLanguage.TURKISH -> "Kayış / Rulman Uğultusu"
      AppLanguage.RUSSIAN -> "Вой ремня / подшипника"
      AppLanguage.ARABIC -> "طنين سير أو رمان بلي"
      else -> "Belt / Bearing Whine Band"
    }
    HIGH_PITCH_SQUEAL -> when (lang) {
      AppLanguage.AZERBAIJANI -> "Yüksək Tezlikli Cığıltı"
      AppLanguage.TURKISH -> "Yüksek Frekanslı Ciyaklama"
      AppLanguage.RUSSIAN -> "Высокочастотный свист"
      AppLanguage.ARABIC -> "صفير عالي التردد"
      else -> "High-Pitch Squeal Band"
    }
  }
}

data class EngineSoundSample(
  val isRecording: Boolean = false,
  val hasMeasuredData: Boolean = false,
  val condition: EngineSoundCondition = EngineSoundCondition.IDLE,
  val currentDb: Int = 0,
  val peakDb: Int = 0,
  val avgDb: Int = 0,
  val dominantHz: Int = 0,
  val spikeCount: Int = 0,
  val spikesPerSec: Double = 0.0,
  val crestFactor: Double = 1.0,
  val knockBandPct: Int = 25,
  val chainBandPct: Int = 25,
  val whineBandPct: Int = 25,
  val squealBandPct: Int = 25,
  val patternVerdict: AcousticPatternVerdict = AcousticPatternVerdict.WAITING,
  val durationSeconds: Int = 0,
  val waveformLevels: List<Float> = List(24) { 0.05f },
  val errorMessage: String? = null,
) {
  fun toAcousticPromptSummary(): String = buildString {
    append("Condition: ${condition.key}, ")
    append("Duration: ${durationSeconds}s, ")
    append("Avg SPL: $avgDb dB, Current SPL: $currentDb dB, Peak SPL: $peakDb dB, ")
    append("Dominant Acoustic Band Peak: $dominantHz Hz, ")
    append("Transient Impulse Spikes: $spikeCount (${"%.2f".format(spikesPerSec)}/s), ")
    append("Peak-to-RMS Crest Factor: ${"%.2f".format(crestFactor)}, ")
    append("4-Band Spectral Distribution [60-180Hz Knock=$knockBandPct%, 180-550Hz Tick/Chain=$chainBandPct%, 550-1800Hz Whine=$whineBandPct%, 1800-4500Hz Squeal=$squealBandPct%], ")
    append("On-Device Classifier: ${patternVerdict.name}")
  }
}

data class EngineSoundFrameMetrics(
  val rms: Double,
  val dbSpl: Int,
  val dominantHz: Int,
  val crestFactor: Double,
  val isTransientSpike: Boolean,
  val normalizedLevel: Float,
  val knockEnergy: Double,
  val chainEnergy: Double,
  val whineEnergy: Double,
  val squealEnergy: Double,
)

object EngineSoundMath {

  private val knockProbes = doubleArrayOf(80.0, 120.0, 160.0)
  private val chainProbes = doubleArrayOf(240.0, 340.0, 460.0)
  private val whineProbes = doubleArrayOf(750.0, 1100.0, 1550.0)
  private val squealProbes = doubleArrayOf(2200.0, 3000.0, 3900.0)

  fun analyzeFrame(
    samples: ShortArray,
    readCount: Int,
    sampleRateHz: Int,
    rollingAvgRms: Double,
  ): EngineSoundFrameMetrics {
    if (readCount <= 1) {
      return EngineSoundFrameMetrics(
        rms = 0.0,
        dbSpl = 30,
        dominantHz = 0,
        crestFactor = 1.0,
        isTransientSpike = false,
        normalizedLevel = 0.04f,
        knockEnergy = 0.25,
        chainEnergy = 0.25,
        whineEnergy = 0.25,
        squealEnergy = 0.25,
      )
    }

    var sumRaw = 0.0
    for (i in 0 until readCount) {
      sumRaw += samples[i].toDouble()
    }
    val dcOffset = sumRaw / readCount.toDouble()

    var sumSquares = 0.0
    var maxAbs = 0.0
    val windowed = DoubleArray(readCount)
    val denom = (readCount - 1).coerceAtLeast(1).toDouble()
    for (i in 0 until readCount) {
      val centered = samples[i].toDouble() - dcOffset
      sumSquares += centered * centered
      val a = abs(centered)
      if (a > maxAbs) maxAbs = a
      val hann = 0.5 * (1.0 - cos((2.0 * PI * i) / denom))
      windowed[i] = centered * hann
    }

    val rms = sqrt(sumSquares / readCount.toDouble())
    val dbRaw = if (rms > 1.0) {
      20.0 * log10(rms / 32767.0) + 115.0
    } else {
      30.0
    }
    val dbSpl = dbRaw.roundToInt().coerceIn(30, 115)
    val crest = if (rms > 1.0) (maxAbs / rms) else 1.0

    val safeRate = sampleRateHz.coerceAtLeast(8000).toDouble()
    // Compute Hann-windowed Goertzel spectral power across diagnostic automotive frequency bands
    var bestFreq = 0.0
    var bestPower = -1.0

    fun bandPower(freqs: DoubleArray): Double {
      var sum = 0.0
      for (f in freqs) {
        if (f < safeRate * 0.45) {
          val p = goertzelPower(windowed, readCount, f, safeRate)
          sum += p
          if (p > bestPower) {
            bestPower = p
            bestFreq = f
          }
        }
      }
      return sum / freqs.size
    }

    val knockPow = bandPower(knockProbes)
    val chainPow = bandPower(chainProbes)
    val whinePow = bandPower(whineProbes)
    val squealPow = bandPower(squealProbes)

    val dominantHz = if (rms > 55.0) bestFreq.roundToInt() else 0
    val spikeThreshold = maxOf(rollingAvgRms * 2.5, 1650.0)
    val isSpike = rollingAvgRms > 70.0 && maxAbs > spikeThreshold && crest > 2.4
    val normalizedLevel = ((dbSpl - 30) / 80f).coerceIn(0.05f, 1.0f)

    return EngineSoundFrameMetrics(
      rms = rms,
      dbSpl = dbSpl,
      dominantHz = dominantHz,
      crestFactor = crest,
      isTransientSpike = isSpike,
      normalizedLevel = normalizedLevel,
      knockEnergy = knockPow,
      chainEnergy = chainPow,
      whineEnergy = whinePow,
      squealEnergy = squealPow,
    )
  }

  fun classifyPattern(
    avgDb: Int,
    spikesPerSec: Double,
    crestFactor: Double,
    knockPct: Int,
    chainPct: Int,
    whinePct: Int,
    squealPct: Int,
  ): AcousticPatternVerdict {
    if (squealPct >= 42 && avgDb >= 62) return AcousticPatternVerdict.HIGH_PITCH_SQUEAL
    if (whinePct >= 44 && avgDb >= 60) return AcousticPatternVerdict.BELT_BEARING_WHINE
    if (spikesPerSec >= 1.2 || crestFactor >= 4.2) {
      return if (knockPct >= chainPct) {
        AcousticPatternVerdict.DEEP_KNOCK_THUMP
      } else {
        AcousticPatternVerdict.METALLIC_TICK_CHAIN
      }
    }
    if (chainPct >= 45 && avgDb >= 66) return AcousticPatternVerdict.METALLIC_TICK_CHAIN
    if (knockPct >= 52 && avgDb >= 72) return AcousticPatternVerdict.DEEP_KNOCK_THUMP
    return AcousticPatternVerdict.NORMAL_HUM
  }

  private fun goertzelPower(
    samples: DoubleArray,
    count: Int,
    targetFreqHz: Double,
    sampleRateHz: Double,
  ): Double {
    val k = (0.5 + (count * targetFreqHz) / sampleRateHz).toInt()
    val omega = (2.0 * PI * k) / count
    val coeff = 2.0 * cos(omega)
    var q0: Double
    var q1 = 0.0
    var q2 = 0.0
    for (i in 0 until count) {
      q0 = coeff * q1 - q2 + samples[i]
      q2 = q1
      q1 = q0
    }
    return (q1 * q1 + q2 * q2 - q1 * q2 * coeff).coerceAtLeast(0.0)
  }
}

@Singleton
class EngineSoundAnalyzer @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var captureJob: Job? = null

  private val _sample = MutableStateFlow(EngineSoundSample())
  val sample: StateFlow<EngineSoundSample> = _sample.asStateFlow()

  fun setCondition(condition: EngineSoundCondition) {
    _sample.value = _sample.value.copy(condition = condition)
  }

  fun hasRecordPermission(): Boolean =
    ContextCompat.checkSelfPermission(
      context,
      android.Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  fun start() {
    if (!hasRecordPermission()) {
      _sample.value = _sample.value.copy(
        isRecording = false,
        errorMessage = "microphone_permission_required",
      )
      return
    }
    if (captureJob?.isActive == true) return

    val sampleRate = 16_000
    val minBufBytes = AudioRecord.getMinBufferSize(
      sampleRate,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(sampleRate / 5 * 2)

    val audioRecord = try {
      AudioRecord(
        MediaRecorder.AudioSource.MIC,
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        minBufBytes * 2,
      )
    } catch (se: SecurityException) {
      _sample.value = _sample.value.copy(
        isRecording = false,
        errorMessage = se.localizedMessage ?: "microphone_permission_required",
      )
      return
    } catch (e: Exception) {
      _sample.value = _sample.value.copy(
        isRecording = false,
        errorMessage = e.localizedMessage ?: "AudioRecord unavailable",
      )
      return
    }

    if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
      audioRecord.release()
      _sample.value = _sample.value.copy(
        isRecording = false,
        errorMessage = "Microphone hardware failed to initialize",
      )
      return
    }

    val currentCond = _sample.value.condition
    _sample.value = EngineSoundSample(
      isRecording = true,
      hasMeasuredData = false,
      condition = currentCond,
      currentDb = 35,
      peakDb = 35,
      avgDb = 35,
    )

    captureJob = scope.launch {
      val frameSize = 1024
      val buffer = ShortArray(frameSize)
      val waveBars = ArrayDeque<Float>(24).apply { repeat(24) { add(0.05f) } }
      val startedAt = System.currentTimeMillis()
      var rollingRms = 120.0
      var peakDb = 0
      var dbSum = 0L
      var frameCount = 0L
      var spikeCount = 0
      var cooldownFrames = 0
      var knockTotal = 1e-6
      var chainTotal = 1e-6
      var whineTotal = 1e-6
      var squealTotal = 1e-6
      var crestAccum = 0.0

      try {
        audioRecord.startRecording()
        while (isActive) {
          val read = audioRecord.read(buffer, 0, frameSize)
          if (read > 0) {
            val metrics = EngineSoundMath.analyzeFrame(
              samples = buffer,
              readCount = read,
              sampleRateHz = sampleRate,
              rollingAvgRms = rollingRms,
            )
            rollingRms = rollingRms * 0.85 + metrics.rms * 0.15
            if (metrics.dbSpl > peakDb) peakDb = metrics.dbSpl
            dbSum += metrics.dbSpl
            frameCount++
            crestAccum += metrics.crestFactor

            if (cooldownFrames > 0) {
              cooldownFrames--
            } else if (metrics.isTransientSpike) {
              spikeCount++
              cooldownFrames = 4
            }

            knockTotal += sqrt(metrics.knockEnergy)
            chainTotal += sqrt(metrics.chainEnergy)
            whineTotal += sqrt(metrics.whineEnergy)
            squealTotal += sqrt(metrics.squealEnergy)

            val totalBands = (knockTotal + chainTotal + whineTotal + squealTotal).coerceAtLeast(1.0)
            val kPct = ((knockTotal / totalBands) * 100.0).roundToInt()
            val cPct = ((chainTotal / totalBands) * 100.0).roundToInt()
            val wPct = ((whineTotal / totalBands) * 100.0).roundToInt()
            val sPct = (100 - kPct - cPct - wPct).coerceAtLeast(0)

            if (waveBars.size >= 24) waveBars.removeFirst()
            waveBars.addLast(metrics.normalizedLevel)

            val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(250L)
            val elapsedSec = (elapsedMs / 1000L).toInt().coerceAtLeast(1)
            val spikesPerSec = spikeCount / (elapsedMs / 1000.0)
            val avgDb = (dbSum / frameCount).toInt()
            val avgCrest = crestAccum / frameCount.toDouble()

            val verdict = EngineSoundMath.classifyPattern(
              avgDb = avgDb,
              spikesPerSec = spikesPerSec,
              crestFactor = avgCrest,
              knockPct = kPct,
              chainPct = cPct,
              whinePct = wPct,
              squealPct = sPct,
            )

            _sample.value = EngineSoundSample(
              isRecording = true,
              hasMeasuredData = true,
              condition = _sample.value.condition,
              currentDb = metrics.dbSpl,
              peakDb = peakDb,
              avgDb = avgDb,
              dominantHz = metrics.dominantHz,
              spikeCount = spikeCount,
              spikesPerSec = spikesPerSec,
              crestFactor = avgCrest,
              knockBandPct = kPct,
              chainBandPct = cPct,
              whineBandPct = wPct,
              squealBandPct = sPct,
              patternVerdict = verdict,
              durationSeconds = elapsedSec,
              waveformLevels = waveBars.toList(),
              errorMessage = null,
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _sample.value = _sample.value.copy(
          isRecording = false,
          errorMessage = e.localizedMessage ?: "Audio capture error",
        )
      } finally {
        runCatching { audioRecord.stop() }
        runCatching { audioRecord.release() }
        _sample.value = _sample.value.copy(isRecording = false)
      }
    }
  }

  fun stop() {
    captureJob?.cancel()
    captureJob = null
    _sample.value = _sample.value.copy(isRecording = false)
  }
}
