package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.HealthArea
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.core.model.MaintenanceItemType
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleHealthReport

enum class ClimateSeason {
  WINTER_FROST,
  SUMMER_HEAT,
  RAIN_WET,
}

data class SeasonalCheckItem(
  val title: String,
  val detail: String,
  val isReady: Boolean,
)

data class SeasonalReadinessReport(
  val season: ClimateSeason,
  val scorePercent: Int,
  val checks: List<SeasonalCheckItem>,
)

object SeasonalReadinessCalculator {

  fun evaluate(
    season: ClimateSeason,
    vehicle: Vehicle,
    healthReport: VehicleHealthReport?,
    tires: List<TireRecord>,
    maintenanceRecords: List<MaintenanceRecord>,
    lang: AppLanguage,
    nowMillis: Long = System.currentTimeMillis(),
  ): SeasonalReadinessReport {
    val areas = healthReport?.areas.orEmpty().associateBy { it.area }
    val batteryAreaOk = areas[HealthArea.BATTERY]?.state == HealthState.HEALTHY
    val tireAreaOk = areas[HealthArea.TIRES]?.state == HealthState.HEALTHY
    val brakeAreaOk = areas[HealthArea.BRAKES]?.state == HealthState.HEALTHY
    val maintAreaOk = areas[HealthArea.MAINTENANCE]?.state == HealthState.HEALTHY

    val coolantServiced = maintenanceRecords.any {
      it.itemType == MaintenanceItemType.COOLANT &&
        (nowMillis - it.serviceDateMillis) <= 730L * 24 * 60 * 60 * 1000L
    } || maintAreaOk

    val hasExpiredDot = tires
      .mapNotNull { TireSafetyCalculator.decodeDotCodeAtMillis(it.dotCode, nowMillis) }
      .any { it.safety == TireAgeSafety.EXPIRED_REPLACE }

    val hasRecentAcService = maintenanceRecords.any {
      it.itemType == MaintenanceItemType.AC_MAINTENANCE &&
        (nowMillis - it.serviceDateMillis) <= 365L * 24 * 60 * 60 * 1000L
    }
    val hasRecentWiperService = maintenanceRecords.any {
      it.itemType == MaintenanceItemType.WIPERS &&
        (nowMillis - it.serviceDateMillis) <= 365L * 24 * 60 * 60 * 1000L
    }
    val isEvOrHybrid = vehicle.fuelType.key.contains("ev", ignoreCase = true) ||
      vehicle.fuelType.key.contains("hybrid", ignoreCase = true) ||
      vehicle.fuelType.key.contains("electric", ignoreCase = true)

    val checks = when (season) {
      ClimateSeason.WINTER_FROST -> listOf(
        SeasonalCheckItem(
          title = localized(lang, "12V Battery Cold-Cranking", "12V Akkumulyator (Soyuq Başlanğıc)", "12V Akü Soğuk Marş Gücü", "АКБ 12В (холодный пуск)", "بطارية 12 فولت (التشغيل البارد)"),
          detail = localized(lang, "Cold weather halves 12V cranking amps. Test resting voltage >= 12.5V.", "Şaxtada akkumulyator gücü 40% düşür. Sükunətdə gərginlik ≥ 12.5V olmalıdır.", "Don havada akü gücü düşer. Voltaj ≥ 12.5V olmalı.", "На морозе ёмкость АКБ падает вдвое. Проверьте напряжение ≥ 12.5В.", "البرد يضعف البطارية. تأكد أن الفولت ≥ 12.5 فولت."),
          isReady = batteryAreaOk,
        ),
        SeasonalCheckItem(
          title = localized(lang, "Antifreeze Freeze-Point (-35°C)", "Antifriz Donma Həddi (-35°C)", "Antifriz Donma Derecesi (-35°C)", "Антифриз (плотность до -35°C)", "سائل التبريد المضاد للتجمد"),
          detail = localized(lang, "Verify coolant concentration so block/radiator never freezes.", "Su qarışığı əvəzinə düzgün konsentrasiyalı G12/G13/OAT antifriz istifadə edin.", "Su karışımı değil uygun G12/G13/OAT antifriz kullanın.", "Проверьте температуру замерзания и уровень антифриза.", "تأكد من تركيز سائل التبريد لمنع التجمد."),
          isReady = coolantServiced,
        ),
        SeasonalCheckItem(
          title = localized(lang, "Winter Tire Compound & DOT Age", "Qış/4-Fəsil Təkər & DOT Yaşı", "Kış Lastiği ve DOT Yaşı", "Зимняя резина и возраст DOT", "الإطارات وتاريخ التصنيع DOT"),
          detail = localized(lang, "Keep tread >= 4 mm and tire age under 6 years on cold asphalt.", "Soyuq asfaltda protektor ≥ 4 mm, təkər yaşı 6 ildən az olmalıdır.", "Soğuk zeminde diş ≥ 4 mm, yaş < 6 yıl olmalı.", "Протектор от 4 мм и возраст шин моложе 6 лет.", "حافظ على عمق مداس ≥ 4 مم وعمر أقل من 6 سنوات."),
          isReady = tireAreaOk && !hasExpiredDot,
        ),
        SeasonalCheckItem(
          title = if (isEvOrHybrid) {
            localized(lang, "HV Battery Preconditioning & Seals", "Batareya Qızdırması & Rezinlər", "Batarya Ön Isıtma & Fitiller", "Подогрев ВВБ и уплотнители", "تسخين البطارية العالية")
          } else {
            localized(lang, "Wipers & Sub-Zero Washer Fluid", "Şüşəsilənlər & Donmayan Şüşə Suyu", "Silecek & Antifrizli Cam Suyu", "Щётки и незамерзайка", "المساحات وسوائل الزجاج")
          },
          detail = localized(lang, "Replace summer washer water with -20°C alcohol blend and silicone door seals.", "Adi suyu -20°C donmayan maye ilə əvəzləyin, qapı rezinlərini silikonlayın.", "Yaz suyunu -20°C antifrizli cam suyuyla değiştirin.", "Залейте незамерзайку -20°C и обработайте уплотнители силиконом.", "استخدم سائل مساحات مقاوم للتجمد -20°م."),
          isReady = hasRecentWiperService,
        ),
      )

      ClimateSeason.SUMMER_HEAT -> listOf(
        SeasonalCheckItem(
          title = localized(lang, "Cooling System & Radiator Fins", "Soyutma Sistemi & Radiator Təmizliyi", "Soğutma Sistemi & Radyatör", "Система охлаждения и радиатор", "نظام التبريد والرديتر"),
          detail = localized(lang, "Clean debris between AC condenser & radiator to prevent idle overheat.", "Kondisioner və radiator arasındakı tozu yudurdun ki, tıxacda qızmasın.", "Trafikte hararet olmaması için radyatör peteklerini temizletin.", "Промойте радиаторы от пуха и проверьте крышку бачка.", "نظف الرديتر وتأكد من عمل المراوح لمنع السخونة."),
          isReady = coolantServiced,
        ),
        SeasonalCheckItem(
          title = localized(lang, "A/C Refrigerant & Cabin Filter", "Kondisioner & Salon Filtri", "Klima Gazı & Polen Filtresi", "Кондиционер и салонный фильтр", "التكييف وفلتر المقصورة"),
          detail = localized(lang, "Annual cabin filter & A/C compressor check keeps cabin cool without straining engine.", "Təmiz salon filtri kompressor yükünü azaldır və sərinliyi artırır.", "Temiz polen filtresi klima kompresörünü korur.", "Чистый фильтр снижает нагрузку на компрессор в жару.", "نظافة فلتر المقصورة تخفف الحمل على كمبريسور المكيف."),
          isReady = hasRecentAcService,
        ),
        SeasonalCheckItem(
          title = localized(lang, "High-Temp Brake Fluid & Boiling Point", "Əyləc Mayesi (Qaynama Nöqtəsi)", "Fren Hidroliği Kaynama Noktası", "Тормозная жидкость и перегрев", "زيت الفرامل ونقطة الغليان"),
          detail = localized(lang, "Old moisture-soaked DOT 4 fluid boils on hot mountain descents.", "Köhnə əyləc mayesi rütubət çəkir və isti havada əyləc tutmasını zəiflədir.", "Eski hidrolik sıcak inişlerde kaynama yapar, 2 yılda bir değişmeli.", "Старая жидкость с влагой вскипает при затяжных торможениях.", "تغيير زيت الفرامل كل سنتين يحمي من فقدان الكبح بالحرارة."),
          isReady = brakeAreaOk,
        ),
        SeasonalCheckItem(
          title = localized(lang, "Heat-Stress 12V Battery Check", "İstidə Akkumulyator Yoxlaması", "Sıcakta Akü Kontrolü", "Проверка АКБ в летнюю жару", "فحص البطارية في الحر الشديد"),
          detail = localized(lang, "Extreme engine-bay heat accelerates lead-acid plate degradation.", "Yay istisi akkumulyatorun daxili lövhələrini ən çox zədələyən amildir.", "Yüksek sıcaklık akü plakalarını hızla yıpratır.", "Высокая температура под капотом ускоряет сульфатацию АКБ.", "الحرارة المرتفعة تسرع تلف ألواح البطارية."),
          isReady = batteryAreaOk,
        ),
      )

      ClimateSeason.RAIN_WET -> listOf(
        SeasonalCheckItem(
          title = localized(lang, "Hydroplaning Tread Depth Margin", "Akvaplaninq Əleyhinə Təkər Dərinliyi", "Suda Kızaklama Lastik Diş Derinliği", "Запас протектора от аквапланирования", "عمق مداس الإطارات ضد الانزلاق"),
          detail = localized(lang, "Avoid standing-water skids by keeping groove depth > 3 mm.", "Sulu yolda sürüşməmək üçün təkər kanalları 3 mm-dən dərin olmalıdır.", "Islak zeminde kaymamak için diş derinliği > 3 mm olmalı.", "Для отвода воды глубина канавок должна быть > 3 мм.", "تأكد من عمق المداس > 3 مم لمنع الانزلاق المائي."),
          isReady = tireAreaOk && !hasExpiredDot,
        ),
        SeasonalCheckItem(
          title = localized(lang, "Wiper Blades & Windshield Film", "Şüşəsilən Rezinlər & Görünüş", "Silecek Lastikleri & Görüş", "Щётки и обзорность в дождь", "كفاءة المساحات والرؤية"),
          detail = localized(lang, "Replace streaking wiper blades every 6–12 months for night rain safety.", "Gecə yağışında iz qoymayan görünüş üçün şüşəsilənləri yeniləyin.", "Gece yağışta iz bırakmayan silecekler sürüş güvenliği sağlar.", "Замените полосящие щётки перед сезоном дождей.", "استبدل المساحات المتآكلة لضمان رؤية واضحة في المطر."),
          isReady = hasRecentWiperService,
        ),
        SeasonalCheckItem(
          title = localized(lang, "Wet-Grip Brakes & ABS Readiness", "Yaş Yolda Əyləc & ABS Hazırlığı", "Islak Zemin Fren & ABS", "Тормоза и ABS на мокрой дороге", "كفاءة الفرامل ومانع الانغلاق ABS"),
          detail = localized(lang, "Inspect pad thickness and rotor edges so wet stopping distance stays short.", "Əyləc bəndlərini və diskləri yoxlayın ki, yağışda tormoz yolu uzanmasın.", "Fren balataları ve diskler ıslak duruş mesafesi için kritik.", "Проверьте колодки и диски для стабильного торможения на мокром.", "افحص الفحمات والهوبات لضمان توقف آمن على الطرق المبتلة."),
          isReady = brakeAreaOk,
        ),
      )
    }

    val readyCount = checks.count { it.isReady }
    val score = if (checks.isEmpty()) 0 else ((readyCount * 100) / checks.size)
    return SeasonalReadinessReport(
      season = season,
      scorePercent = score,
      checks = checks,
    )
  }

  private fun localized(
    lang: AppLanguage,
    en: String,
    az: String,
    tr: String,
    ru: String,
    ar: String,
  ): String = when (lang) {
    AppLanguage.AZERBAIJANI -> az
    AppLanguage.TURKISH -> tr
    AppLanguage.RUSSIAN -> ru
    AppLanguage.ARABIC -> ar
    else -> en
  }
}
