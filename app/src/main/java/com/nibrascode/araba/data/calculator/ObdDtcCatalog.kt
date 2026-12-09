package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.WarningSeverity

data class ObdDtcDefinition(
  val code: String,
  val system: String,
  val severity: WarningSeverity,
  val title: AdvisoryNoteText,
  val causeSummary: AdvisoryNoteText,
  val nextAction: AdvisoryNoteText,
)

data class DecodedObdDtc(
  val code: String,
  val system: String,
  val severity: WarningSeverity,
  val title: String,
  val causeSummary: String,
  val nextAction: String,
  val isExactCatalogMatch: Boolean,
)

/**
 * Offline OBD-II Diagnostic Trouble Code (DTC) engineering decoder with curated high-frequency
 * powertrain/chassis/network fault knowledge plus SAE J2012 generic subsystem fallback.
 */
object ObdDtcCatalog {

  private val DTC_TOKEN_REGEX = Regex("\\b[PCBU][0-9A-F]{4}\\b")

  fun normalizeCodes(rawInput: String): List<String> =
    DTC_TOKEN_REGEX.findAll(rawInput.uppercase())
      .map { it.value }
      .distinct()
      .toList()

  fun decode(rawCode: String, lang: AppLanguage): DecodedObdDtc? {
    val clean = rawCode.trim().uppercase()
    if (!clean.matches(Regex("^[PCBU][0-9A-F]{4}$"))) return null
    val exact = CURATED[clean]
    if (exact != null) {
      return DecodedObdDtc(
        code = exact.code,
        system = exact.system,
        severity = exact.severity,
        title = exact.title.resolve(lang),
        causeSummary = exact.causeSummary.resolve(lang),
        nextAction = exact.nextAction.resolve(lang),
        isExactCatalogMatch = true,
      )
    }
    return decodeGenericSaeJ2012(clean, lang)
  }

  private fun decodeGenericSaeJ2012(code: String, lang: AppLanguage): DecodedObdDtc {
    val domain = code[0]
    val originChar = code[1]
    val subChar = code[2]

    val isManufacturerSpecific = originChar == '1' || originChar == '3'
    val domainNote = when (domain) {
      'P' -> n(
        az = "Güc aqreqatı (Mühərrik / Transmissiya)",
        tr = "Güç Aktarma (Motor / Şanzıman)",
        ru = "Силовая установка (Двигатель / КПП)",
        ar = "منظومة القوة (المحرك / القير)",
        en = "Powertrain (Engine / Transmission)",
      )
      'C' -> n(
        az = "Şassi (ABS / ESC / Sükan / Asqı)",
        tr = "Şasi (ABS / ESC / Direksiyon)",
        ru = "Шасси (ABS / ESC / Рулевое)",
        ar = "الشاسيه (ABS / الثبات / التوجيه)",
        en = "Chassis (ABS / ESC / Steering)",
      )
      'B' -> n(
        az = "Kuzov (Airbag / İqlim / Komfort)",
        tr = "Gövde (Airbag / Klima / Konfor)",
        ru = "Кузов (Airbag / Климат / Комфорт)",
        ar = "الهيكل (الوسائد / التكييف / الراحة)",
        en = "Body (Airbag / Climate / Comfort)",
      )
      else -> n(
        az = "CAN Şəbəkəsi (ECU əlaqə xətti)",
        tr = "CAN Ağı (Beyin Haberleşme Hattı)",
        ru = "Сеть CAN (Шина связи ЭБУ)",
        ar = "شبكة الاتصال CAN بين الكمبيوترات",
        en = "Network / CAN Bus Communication",
      )
    }

    val subNote = when {
      domain == 'P' && subChar in listOf('1', '2') -> n(
        az = "Yanacaq və hava ölçmə dövrəsi",
        tr = "Yakıt ve hava ölçüm devresi",
        ru = "Топливно-воздушный тракт",
        ar = "دائرة الوقود والهواء",
        en = "Fuel & air metering circuit",
      )
      domain == 'P' && subChar == '3' -> n(
        az = "Alışdırma sistemi və ya silindr alışmama (misfire)",
        tr = "Ateşleme sistemi veya silindir tekleme",
        ru = "Система зажигания или пропуски воспламенения",
        ar = "نظام الإشعال أو التفتفة (Misfire)",
        en = "Ignition system or cylinder misfire",
      )
      domain == 'P' && subChar == '4' -> n(
        az = "Katalizator / EGR / EVAP emissiya nəzarəti",
        tr = "Katalizör / EGR / EVAP emisyon kontrolü",
        ru = "Контроль токсичности (катализатор / EGR / EVAP)",
        ar = "منظومة الانبعاثات (دبة التلوث / EGR / EVAP)",
        en = "Auxiliary emission control (Cat / EGR / EVAP)",
      )
      domain == 'P' && subChar == '5' -> n(
        az = "Sürət siqnalı, boş gediş və akkumulyator gərginliyi",
        tr = "Hız sinyali, rölanti ve akü voltajı",
        ru = "Скорость, холостой ход и напряжение питания",
        ar = "سرعة المركبة والسلانسيه وفولتية البطارية",
        en = "Vehicle speed, idle control & system voltage",
      )
      domain == 'P' && (subChar == '7' || subChar == '8') -> n(
        az = "Sürətlər qutusu / transmissiya hidravlika və ya sensor xətası",
        tr = "Şanzıman hidrolik veya sensör arızası",
        ru = "Неисправность трансмиссии (КПП)",
        ar = "عطل ناقل الحركة (القير)",
        en = "Transmission gearbox circuit",
      )
      else -> n(
        az = "Elektron idarəetmə modulu / sensor siqnalı",
        tr = "Elektronik kontrol modülü / sensör sinyali",
        ru = "Электронный модуль / цепь датчика",
        ar = "وحدة التحكم الإلكترونية أو الحساس",
        en = "Control module / sensor circuit",
      )
    }

    val scopeLabel = if (isManufacturerSpecific) {
      n(
        az = "İstehsalçıya xas (OEM) xəta kodu",
        tr = "Üreticiye özel (OEM) arıza kodu",
        ru = "Заводской (OEM) код неисправности",
        ar = "كود خاص بالشركة المصنعة (OEM)",
        en = "Manufacturer-specific (OEM) code",
      )
    } else {
      n(
        az = "Standart SAE OBD-II xəta kodu",
        tr = "Standart SAE OBD-II arıza kodu",
        ru = "Стандартный код SAE OBD-II",
        ar = "كود OBD-II قياسي عام",
        en = "Generic SAE OBD-II fault code",
      )
    }

    val severity = when {
      domain == 'C' || domain == 'B' || (domain == 'P' && (subChar == '3' || subChar == '7' || subChar == '8')) ->
        WarningSeverity.CAUTION_SERVICE
      else -> WarningSeverity.INFO_ADVISORY
    }

    return DecodedObdDtc(
      code = code,
      system = domainNote.resolve(lang),
      severity = severity,
      title = "${scopeLabel.resolve(lang)}: ${subNote.resolve(lang)}",
      causeSummary = n(
        az = "Konnektor oksidləşməsi, naqil qopması, sensor sıradan çıxması və ya müvafiq mexaniki qovşaqda təzyiq/axın kənaraçıxması.",
        tr = "Soket oksitlenmesi, kablo temassızlığı, sensör arızası veya ilgili sistemde mekanik sapma.",
        ru = "Окисление разъёма, обрыв проводки, отказ датчика или механическое отклонение в данном узле.",
        ar = "أكسدة الفيش أو تلف الأسلاك أو تعطل الحساس أو خلل ميكانيكي في هذه الدائرة.",
        en = "Wiring/connector fault, failing sensor, or mechanical/pressure deviation in this subsystem.",
      ).resolve(lang),
      nextAction = n(
        az = "Freeze-frame məlumatlarını və canlı OBD sensorlarını yoxlayın; əgər işıq yanıb-sönürsə və ya performans düşübsə ustaya müraciət edin.",
        tr = "Dondurulmuş veri (Freeze Frame) ve canlı sensör değerlerini kontrol edip uzman OBD taraması yaptırın.",
        ru = "Проверьте стоп-кадр (Freeze Frame) и живые параметры OBD; при потере тяги обратитесь на диагностику.",
        ar = "افحص بيانات التجميد (Freeze Frame) والقراءات الحية بالماسح الضوئي وراجع فني مختص.",
        en = "Inspect freeze-frame & live PID data; visit a workshop with OEM scan tool if drivability changes.",
      ).resolve(lang),
      isExactCatalogMatch = false,
    )
  }

  private fun n(az: String, tr: String, ru: String, ar: String, en: String) =
    AdvisoryNoteText(az = az, tr = tr, ru = ru, ar = ar, en = en)

  private val CURATED: Map<String, ObdDtcDefinition> = listOf(
    ObdDtcDefinition(
      code = "P0300",
      system = "Ignition / Combustion",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Çoxsaylı / təsadüfi silindr alışmama (Random Misfire)",
        tr = "Rastgele / Çoklu Silindir Tekleme (Misfire)",
        ru = "Случайные / множественные пропуски воспламенения",
        ar = "تفتفة عشوائية متعددة في الأسطوانات",
        en = "Random / Multiple Cylinder Misfire Detected",
      ),
      causeSummary = n(
        az = "Köhnəlmiş şamlar, zəif bobinlər, vakuum sızması, aşağı yanacaq təzyiqi, çirkli forsunkalar və ya qapaq arası kiplik (kompressiya) itkisi.",
        tr = "Bujiler, ateşleme bobinleri, emme vakum kaçağı, düşük yakıt basıncı veya enjektör kirliliği.",
        ru = "Износ свечей, пробой катушек, подсос воздуха, падение давления топлива или компрессии.",
        ar = "تلف البواجي أو الكويلات، تسريب هواء، ضعف طرمبة البنزين أو انسداد البخاخات.",
        en = "Worn spark plugs, failing ignition coils, vacuum leak, low fuel pressure, fouled injectors, or low compression.",
      ),
      nextAction = n(
        az = "Check Engine yanıb-sönürsə SÜRÜŞÜ DAYANDIRIN (yanmamış yanacaq katalizatoru əridə bilər). STFT/LTFT dəyərlərinə və şam/bobinlərə baxın.",
        tr = "Motor lambası yanıp sönüyorsa aracı durdurun (katalizör eriyebilir). Bujileri, bobinleri ve yakıt düzeltmesini kontrol edin.",
        ru = "Если индикатор мигает — прекратите движение (опасно для катализатора). Проверьте свечи, катушки и коррекции топлива.",
        ar = "إذا كانت اللمبة تومض أوقف القيادة فوراً لحماية دبة التلوث. افحص البواجي والكويلات وضغط الوقود.",
        en = "If MIL flashes, stop driving to avoid catalytic converter meltdown; inspect plugs, coils & fuel trims.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0301",
      system = "Ignition / Combustion",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "1-ci silindrdə alışmama (Cylinder 1 Misfire)",
        tr = "1. Silindir Ateşleme Teklemesi",
        ru = "Пропуски воспламенения в 1-м цилиндре",
        ar = "تفتفة في الأسطوانة رقم 1",
        en = "Cylinder 1 Misfire Detected",
      ),
      causeSummary = n(
        az = "1-ci silindrin şamı, alışdırma bobini, forsunka tıxanması və ya naqil zədələnməsi.",
        tr = "1. silindir buji, bobin veya enjektör arızası.",
        ru = "Свеча, катушка, форсунка или компрессия 1-го цилиндра.",
        ar = "بوجي أو كويل أو بخاخ الأسطوانة الأولى.",
        en = "Cylinder 1 spark plug, coil pack, fuel injector, or compression issue.",
      ),
      nextAction = n(
        az = "1-ci və 2-ci bobinləri yerini dəyişib xətanın P0302-yə keçib-keçmədiyini yoxlayın.",
        tr = "1. ve 2. bobini yer değiştirip arızanın P0302'ye taşınıp taşınmadığını test edin.",
        ru = "Поменяйте местами катушки 1 и 2 цилиндров — если код сменится на P0302, виновата катушка.",
        ar = "بدّل كويل 1 مع 2 للتحقق من انتقال الكود إلى P0302.",
        en = "Swap coil #1 with coil #2; if fault follows to P0302, replace the coil.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0302",
      system = "Ignition / Combustion",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "2-ci silindrdə alışmama (Cylinder 2 Misfire)",
        tr = "2. Silindir Ateşleme Teklemesi",
        ru = "Пропуски воспламенения во 2-м цилиндре",
        ar = "تفتفة في الأسطوانة رقم 2",
        en = "Cylinder 2 Misfire Detected",
      ),
      causeSummary = n(
        az = "2-ci silindr şamı, bobini, forsunkası və ya klapan/kompressiya problemi.",
        tr = "2. silindir buji, bobin veya enjektör arızası.",
        ru = "Свеча, катушка, форсунка или компрессия 2-го цилиндра.",
        ar = "بوجي أو كويل أو بخاخ الأسطوانة الثانية.",
        en = "Cylinder 2 spark plug, coil pack, injector, or mechanical compression defect.",
      ),
      nextAction = n(
        az = "Bobin dəyişmə testi aparın və şam ucluğunda yağ/antifriz izi olub-olmadığına baxın.",
        tr = "Bobin çapraz test yapın ve buji ucunda yağ/su izi kontrol edin.",
        ru = "Проведите перекрёстную проверку катушки и осмотрите свечу на масло и нагар.",
        ar = "بدّل الكويل وافحص البوجي للتأكد من عدم وجود زيت أو ماء.",
        en = "Cross-swap ignition coil and inspect spark plug fouling.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0303",
      system = "Ignition / Combustion",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "3-cü silindrdə alışmama (Cylinder 3 Misfire)",
        tr = "3. Silindir Ateşleme Teklemesi",
        ru = "Пропуски воспламенения в 3-м цилиндре",
        ar = "تفتفة في الأسطوانة رقم 3",
        en = "Cylinder 3 Misfire Detected",
      ),
      causeSummary = n(
        az = "3-cü silindr alışdırma bobini, şam aralığı, forsunka və ya vakuum sızması.",
        tr = "3. silindir bobin, buji veya enjektör arızası.",
        ru = "Катушка, свеча, форсунка или подсос в 3-м цилиндре.",
        ar = "بوجي أو كويل أو بخاخ الأسطوانة الثالثة.",
        en = "Cylinder 3 coil, spark plug gap, fuel injector, or intake gasket leak.",
      ),
      nextAction = n(
        az = "Mühərrik titrəyirsə yüksək dövrdən qaçının; şam və bobini test edin.",
        tr = "Motor titriyorsa yüksek devirden kaçının; buji ve bobini kontrol edin.",
        ru = "Избегайте высоких нагрузок при вибрации двигателя; проверьте катушку и свечу.",
        ar = "تجنب السرعة العالية إذا كان هناك اهتزاز واضح وافحص الكويل والبوجي.",
        en = "Avoid high load under vibration; test coil #3 and inspect spark plug.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0304",
      system = "Ignition / Combustion",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "4-cü silindrdə alışmama (Cylinder 4 Misfire)",
        tr = "4. Silindir Ateşleme Teklemesi",
        ru = "Пропуски воспламенения в 4-м цилиндре",
        ar = "تفتفة في الأسطوانة رقم 4",
        en = "Cylinder 4 Misfire Detected",
      ),
      causeSummary = n(
        az = "4-cü silindr bobini, şam, yanacaq forsunkası və ya silindr kompressiyası.",
        tr = "4. silindir bobin, buji veya enjektör arızası.",
        ru = "Катушка, свеча, форсунка или компрессия 4-го цилиндра.",
        ar = "بوجي أو كويل أو بخاخ الأسطوانة الرابعة.",
        en = "Cylinder 4 coil, spark plug, injector, or cylinder sealing loss.",
      ),
      nextAction = n(
        az = "Bobini digər silindrlə dəyişib yoxlayın; davam edərsə kompressiya ölçülməlidir.",
        tr = "Bobini diğer silindirle değiştirip test edin; düzelmezse kompresyon ölçtürün.",
        ru = "Переставьте катушку; если пропуск остаётся в 4-м — измерьте компрессию.",
        ar = "بدّل الكويل وإذا استمر الخطأ قم بقياس ضغط الأسطوانة.",
        en = "Swap coil #4 to verify; measure cylinder compression if fault remains on #4.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0420",
      system = "Emissions / Catalyst",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Katalizator səmərəliliyi həddən aşağı (Bank 1)",
        tr = "Katalitik Konvertör Verimliliği Düşük (Bank 1)",
        ru = "Низкая эффективность катализатора (Банк 1)",
        ar = "انخفاض كفاءة دبة التلوث / المحول الحفاز (Bank 1)",
        en = "Catalyst System Efficiency Below Threshold (Bank 1)",
      ),
      causeSummary = n(
        az = "Katalizatorun köhnəlməsi/əriməsi, arxa O2 lambda sensorunun zəifləməsi, eqzos sızması və ya uzun müddətli yağ yanması / misfire.",
        tr = "Katalizör yıpranması, arka oksijen sensörü arızası, egzoz kaçağı veya yağ yakma.",
        ru = "Деградация катализатора, неисправность 2-го лямбда-зонда, негерметичность выпуска или угар масла.",
        ar = "تلف دبة التلوث أو حساس الشكمان الخلفي أو تسريب عادم أو حرق زيت متكرر.",
        en = "Degraded catalytic converter, sluggish downstream O2 sensor, exhaust leak before sensor, or chronic oil burning.",
      ),
      nextAction = n(
        az = "Ön və arxa O2 gərginlik qrafiklərini müqayisə edin və egzoz kollektorunda sızıntı olub-olmadığını yoxlayın; katalizatoru kəsməzdən əvvəl diaqnostika edin.",
        tr = "Ön ve arka O2 sensör grafiklerini karşılaştırın ve egzoz kaçağı kontrolü yaptırın.",
        ru = "Сравните осциллограммы переднего и заднего лямбда-зондов и проверьте герметичность выхлопа.",
        ar = "قارن قراءات حساس الشكمان الأمامي والخلفي وتأكد من عدم وجود تنسيم عادم.",
        en = "Compare upstream vs downstream O2 waveforms and inspect for exhaust leaks before replacing the converter.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0430",
      system = "Emissions / Catalyst",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Katalizator səmərəliliyi həddən aşağı (Bank 2)",
        tr = "Katalitik Konvertör Verimliliği Düşük (Bank 2)",
        ru = "Низкая эффективность катализатора (Банк 2)",
        ar = "انخفاض كفاءة المحول الحفاز (Bank 2)",
        en = "Catalyst System Efficiency Below Threshold (Bank 2)",
      ),
      causeSummary = n(
        az = "V6/V8 mühərriklərdə 2-ci sıra katalizatorun yorulması, O2 sensor xətası və ya qarışıq pozuntusu.",
        tr = "V6/V8 motorlarda Bank 2 katalizör verim kaybı, O2 sensör veya egzoz kaçağı.",
        ru = "Снижение ресурса катализатора 2-й головки (V6/V8) или отказ лямбда-зонда.",
        ar = "ضعف دبة التلوث للجهة الثانية أو حساس الأكسجين الخلفي.",
        en = "Bank 2 catalytic converter aging, rear O2 fault, or exhaust leak on V6/V8 engines.",
      ),
      nextAction = n(
        az = "STFT/LTFT yanacaq balansını və Bank 2 O2 siqnallarını yoxlayın.",
        tr = "Bank 2 O2 sensörlerini ve yakıt düzeltme değerlerini kontrol edin.",
        ru = "Проверьте топливные коррекции и графики лямбда-зондов по Банк 2.",
        ar = "افحص توازن الوقود وقراءات حساسات الأكسجين للجهة الثانية.",
        en = "Check Bank 2 fuel trims and downstream O2 voltage traces.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0171",
      system = "Fuel / Air Metering",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Qarışıq çox kasıbdır (System Too Lean - Bank 1)",
        tr = "Sistem Çok Fakir Karışım (Bank 1)",
        ru = "Слишком бедная топливовоздушная смесь (Банк 1)",
        ar = "خليط الوقود فقير جداً - هواء زائد (Bank 1)",
        en = "System Too Lean (Bank 1)",
      ),
      causeSummary = n(
        az = "Qəbul traktında vakuum sızması (şlanq/PCV klapan), çirkli MAF hava ölçən, zəif benzin nasosu və ya tıxanmış forsunkalar (yüksək müsbət LTFT > +15%).",
        tr = "Emme manifoldu vakum kaçağı, PCV valfi yırtığı, kirli MAF sensörü veya zayıf yakıt pompası.",
        ru = "Подсос неучтённого воздуха (шланг/КВКГ), загрязнение ДМРВ (MAF), просадка давления топливного насоса.",
        ar = "تسريب هواء في الثلاجة أو بلف التبخير PCV أو اتساخ حساس الهواء MAF أو ضعف طرمبة البنزين.",
        en = "Unmetered vacuum/PCV air leak, dirty MAF sensor, weak fuel pump pressure, or clogged injectors (high positive LTFT).",
      ),
      nextAction = n(
        az = "Canlı LTFT + STFT faizlərinə baxın: boş gedişdə yüksək olub dövr artdıqca düşürsə duman testi (smoke test) ilə hava sızması axtarın.",
        tr = "Canlı LTFT değerini izleyin; rölantide yüksekse duman testi ile vakum kaçağı arayın.",
        ru = "Если LTFT резко падает при повышении оборотов — ищите подсос воздуха дымогенератором.",
        ar = "راقب LTFT؛ إذا كان مرتفعاً على السلانسيه وينخفض مع الدعس فابحث عن تسريب هواء بجهاز الدخان.",
        en = "Watch live LTFT/STFT: if trims drop under load, run a smoke test for vacuum leaks; otherwise check fuel pressure & MAF.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0174",
      system = "Fuel / Air Metering",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Qarışıq çox kasıbdır (System Too Lean - Bank 2)",
        tr = "Sistem Çok Fakir Karışım (Bank 2)",
        ru = "Слишком бедная смесь (Банк 2)",
        ar = "خليط الوقود فقير جداً (Bank 2)",
        en = "System Too Lean (Bank 2)",
      ),
      causeSummary = n(
        az = "P0171 ilə birlikdədirsə ümumi hava sızması və ya MAF/nasos problemidir; təkdirsə Bank 2 kollektor araqatı sızması.",
        tr = "P0171 ile birlikteyse ortak MAF veya vakum kaçağı; tekse Bank 2 emme contası.",
        ru = "В паре с P0171 — общий ДМРВ/подсос/насос; отдельно — прокладка коллектора Банк 2.",
        ar = "مع P0171 يدل على تسريب عام أو MAF؛ بمفرده يدل على وجيه ثلاجة الجهة الثانية.",
        en = "If paired with P0171, shared MAF/fuel pump/intake leak; alone points to Bank 2 intake gasket or O2 sensor.",
      ),
      nextAction = n(
        az = "Duman testi və yanacaq rayı təzyiq yoxlaması aparın.",
        tr = "Duman testi ve yakıt hattı basıncı kontrolü yaptırın.",
        ru = "Выполните проверку дымогенератором и замер давления в топливной рампе.",
        ar = "افحص تسريب الهواء وضغط مسطرة البنزين.",
        en = "Perform intake smoke test and measure fuel rail pressure.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0172",
      system = "Fuel / Air Metering",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Qarışıq çox zəngindir (System Too Rich - Bank 1)",
        tr = "Sistem Çok Zengin Karışım (Bank 1)",
        ru = "Слишком богатая топливная смесь (Банк 1)",
        ar = "خليط الوقود غني جداً - وقود زائد (Bank 1)",
        en = "System Too Rich (Bank 1)",
      ),
      causeSummary = n(
        az = "Damcılayan forsunka, yüksək yanacaq təzyiqi (GDI Yüksək Təzyiq Nasosu keçirə bilər), ilişmiş EVAP purge klapanı və ya tıxanmış hava filtri (mənfi LTFT < -15%).",
        tr = "İşeyen enjektör, açık kalmış EVAP valfi, kirli hava filtresi veya GDI yüksek basınç pompası kaçağı.",
        ru = "Текущая форсунка, заклинивший клапан EVAP, забитый фильтр или течь ТНВД в масло (GDI).",
        ar = "تسييل بخاخ أو تعليق بلف التبخير EVAP أو تسريب طرمبة الضغط العالي أو انسداد فلتر الهواء.",
        en = "Leaking fuel injector, stuck-open EVAP purge valve, restricted air filter, or GDI HPFP fuel-in-oil dilution (negative LTFT).",
      ),
      nextAction = n(
        az = "Mühərrik yağ çubuğunda benzin qoxusu olub-olmadığını yoxlayın, hava filtrinə və LTFT/STFT mənfi dəyərlərinə baxın.",
        tr = "Yağ çubuğunda benzin kokusu olup olmadığını kontrol edin, hava filtresine ve LTFT'ye bakın.",
        ru = "Понюхайте масло на щупе (нет ли бензина), проверьте воздушный фильтр и клапан EVAP.",
        ar = "تحقق من رائحة البنزين في عيار الزيت وافحص فلتر الهواء وبلف التبخير.",
        en = "Sniff dipstick for fuel dilution, inspect air filter, EVAP purge valve & negative fuel trims.",
      ),
    ),
    ObdDtcDefinition(
      code = "P2187",
      system = "Fuel / Air Metering",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Boş gedişdə qarışıq kasıbdır (Lean at Idle - Bank 1)",
        tr = "Rölantide Fakir Karışım (Bank 1)",
        ru = "Бедная смесь на холостом ходу (Банк 1)",
        ar = "خليط فقير على السلانسيه (Bank 1)",
        en = "System Too Lean at Idle (Bank 1)",
      ),
      causeSummary = n(
        az = "Tipik olaraq PCV membranı, yağ qapağı/çubuğu kipliyi və ya interkuler/qəbul şlanqı çatından boş gedişdə hava sızması.",
        tr = "Genellikle PCV diyaframı, yağ kapağı/çubuğu contası veya turbo hortum çatlağı kaynaklı vakum kaçağı.",
        ru = "Классический подсос на холостом ходу: мембрана КВКГ (PCV), уплотнение щупа или трещина патрубка.",
        ar = "تسريب هواء على السلانسيه غالباً من جلد بلف التبخير PCV أو خرطوم الهواء.",
        en = "Classic idle vacuum leak via torn PCV diaphragm, oil cap/dipstick seal, or intake boot crack.",
      ),
      nextAction = n(
        az = "Mühərrik işləyərkən yağ qapağını açanda güclü vakuum çəkilişi varsa PCV membranını yoxladın.",
        tr = "Motor çalışırken yağ kapağında aşırı vakum veya ıslık sesi varsa PCV valfini kontrol edin.",
        ru = "Проверьте клапан КВКГ и выполните дымление впуска на холодном двигателе.",
        ar = "افحص بلف التبخير PCV واختبر التسريب بالدخان.",
        en = "Inspect PCV valve/diaphragm and perform intake smoke test.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0128",
      system = "Cooling / Thermostat",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Soyutma mayesi temperaturu termostat həddindən aşağıdır",
        tr = "Soğutma Suyu Termostat Açma Sıcaklığının Altında",
        ru = "Температура ОЖ ниже температуры открытия термостата",
        ar = "حرارة سائل التبريد أقل من الحد المطلوب (الثرموستات)",
        en = "Coolant Thermostat (Coolant Temperature Below Regulating Temperature)",
      ),
      causeSummary = n(
        az = "Termostat açıq vəziyyətdə ilişib (mühərrik gec qızır və ya trasda soyuyur), yaxud ECT temperatur sensoru səhv oxuyur.",
        tr = "Termostat açık kalmış (motor geç ısınıyor / yakıt artıyor) veya hararet sensörü hatalı.",
        ru = "Заклинил термостат в открытом положении (долгий прогрев, рост расхода) либо врёт датчик ОЖ.",
        ar = "بلف الحرارة (الثرموستات) عالق مفتوحاً أو عطل حساس الحرارة.",
        en = "Thermostat stuck open (engine runs cold, higher fuel burn) or faulty coolant temperature sensor.",
      ),
      nextAction = n(
        az = "Canlı OBD soyutma temperaturunu (Coolant °C) izləyin: 10–15 dəq sürüşdə 80–90 °C-yə çatmırsa termostatı dəyişin.",
        tr = "Canlı hararet verisini izleyin: 10–15 dk sürüşte 85–90 °C'ye çıkmıyorsa termostatı değiştirin.",
        ru = "Проследите за температурой ОЖ по OBD: если на трассе падает ниже 75–80 °C — замените термостат.",
        ar = "راقب حرارة المحرك الحية؛ إذا لم تصل إلى 85-90 درجة خلال 15 دقيقة استبدل الثرموستات.",
        en = "Monitor live coolant °C; if it stays below ~80°C after 15 min driving, replace thermostat.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0101",
      system = "Air / MAF Sensor",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "MAF hava kütləsi sensoru diapazon/performans xətası",
        tr = "MAF Hava Akış Sensörü Aralık/Performans Hatası",
        ru = "Некорректный сигнал датчика массового расхода воздуха (MAF)",
        ar = "خلل في قراءة حساس الهواء MAF",
        en = "Mass or Volume Air Flow Sensor 'A' Circuit Range/Performance",
      ),
      causeSummary = n(
        az = "Çirkli MAF sensoru, cırıq hava şlanqı, tıxanmış hava filtri və ya EGR qaz axını pozuntusu.",
        tr = "Kirli MAF sensörü, yırtık emme hortumu veya tıkalı hava filtresi.",
        ru = "Загрязнение ДМРВ, трещина гофры после датчика или забитый воздушный фильтр.",
        ar = "اتساخ حساس الهواء أو قطع في لي القربة أو انسداد الفلتر.",
        en = "Contaminated MAF hot-wire, torn air intake duct after MAF, or clogged air filter.",
      ),
      nextAction = n(
        az = "MAF sensorunu yalnız xüsusi MAF spreyi ilə təmizləyin və filtri/şlanqları yoxlayın.",
        tr = "Hava filtresini ve emme hortumlarını kontrol edin; sensörü sadece özel MAF spreyi ile temizleyin.",
        ru = "Проверьте патрубок на трещины и промойте ДМРВ только спец-очистителем MAF.",
        ar = "افحص لي الهواء ونظف حساس MAF بمنظف مخصص فقط.",
        en = "Inspect air boot after filter; clean sensor strictly with dedicated MAF cleaner.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0113",
      system = "Air / IAT Sensor",
      severity = WarningSeverity.INFO_ADVISORY,
      title = n(
        az = "Daxil olan hava temperaturu (IAT) siqnalı yüksəkdir",
        tr = "Emme Havası Sıcaklık Sensörü (IAT) Yüksek Giriş",
        ru = "Высокий уровень сигнала датчика температуры впускного воздуха",
        ar = "إشارة عالية من حساس حرارة الهواء الداخل IAT",
        en = "Intake Air Temperature Sensor 1 Circuit High",
      ),
      causeSummary = n(
        az = "IAT/MAF ştekeri çıxıb/kəsilib (adətən -40 °C göstərir) və ya sensorun özü sıradan çıxıb.",
        tr = "IAT/MAF soketi çıkmış/kopuk (genelde -40 °C okur) veya sensör arızalı.",
        ru = "Обрыв цепи/разъёма ДТВВ (обычно показывает -40 °C) или отказ датчика.",
        ar = "انفصال فيش حساس الهواء أو انقطاع السلك (يظهر -40 درجة مئوية).",
        en = "Open circuit / unplugged IAT-MAF connector (often reads -40°C) or failed sensor.",
      ),
      nextAction = n(
        az = "Canlı 'Daxil olan hava °C' göstəricisinə və hava filtri qutusu üzərindəki ştekerə baxın.",
        tr = "Canlı emme havası sıcaklığını ve hava filtresi kutusundaki soketi kontrol edin.",
        ru = "Проверьте показания Intake °C и плотность посадки разъёма на корпусе воздушного фильтра.",
        ar = "راجع قراءة حرارة الهواء وتأكد من تركيب الفيش بإحكام.",
        en = "Check live Intake Temp °C reading and inspect connector at air filter box.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0335",
      system = "Crankshaft / Timing",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Dirsəkli val (Krank) mövqe sensoru dövrə xətası",
        tr = "Krank Mili Konum Sensörü Devre Arızası",
        ru = "Неисправность цепи датчика положения коленвала (ДПКВ)",
        ar = "عطل دائرة حساس الكرنك CKP",
        en = "Crankshaft Position Sensor 'A' Circuit",
      ),
      causeSummary = n(
        az = "Krank sensoru sıradan çıxıb (qızanda sönmə və çətin işəsalma yaradır), naqil qopub və ya reductor dişlisində problem var.",
        tr = "Krank sensörü arızalı (sıcakken stop etme / geç çalışma), kablo kopukluğu veya volan okuyucu hatası.",
        ru = "Отказ ДПКВ (глохнет на горячую, не заводится), обрыв жгута или повреждение задающего диска.",
        ar = "تعطل حساس الكرنك (يسبب تطفئة مفاجئة وصعوبة تشغيل) أو تلف أسلاكه.",
        en = "Failing CKP sensor (stalling when hot, crank-no-start), damaged harness, or reluctor wheel issue.",
      ),
      nextAction = n(
        az = "Yolda qəfil sönmə riski yüksəkdir! Sensor müqavimətini/siqnalını və ştekerini təcili yoxladın.",
        tr = "Yolda ani stop etme riski yüksektir! Sensör ve soket bağlantısını acilen kontrol ettirin.",
        ru = "Высокий риск заглохнуть в движении — срочно проверьте разъём, проводку и ДПКВ.",
        ar = "خطر توقف السيارة فجأة أثناء السير! افحص حساس الكرنك وظفيرته فوراً.",
        en = "High risk of sudden stalling—inspect CKP harness and replace faulty sensor promptly.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0340",
      system = "Camshaft / Timing",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Paylayıcı val (Raspredval) mövqe sensoru xətası",
        tr = "Eksantrik Mili Konum Sensörü Arızası (Bank 1)",
        ru = "Неисправность датчика распредвала (ДПРВ)",
        ar = "عطل حساس عمود الكامات CMP",
        en = "Camshaft Position Sensor 'A' Circuit (Bank 1)",
      ),
      causeSummary = n(
        az = "Raspredval sensoru, aşağı yağ təzyiqi, dartılmış zəncir/kəmər və ya VVT-i faza tənzimləyicisi.",
        tr = "Eksantrik sensörü, uzamış triger zinciri, düşük yağ basıncı veya VVT selenoidi.",
        ru = "Датчик распредвала, растяжение цепи ГРМ, нагар на фазорегуляторе или проводка.",
        ar = "حساس الكامات، ضعف ضغط الزيت، ارتخاء جنزير الصدر أو بلف التايمن VVT.",
        en = "Cam sensor fault, stretched timing chain, dirty VVT solenoid, or low oil pressure.",
      ),
      nextAction = n(
        az = "Soyuq işəsalmada zəncir səsi varsa zəncir metkalarını da yoxladın; təkcə sensor deyil.",
        tr = "Soğuk çalışmada zincir sesi varsa triger sentesini de kontrol ettirin.",
        ru = "При постороннем шуме ГРМ проверьте метки и вылет натяжителя цепи.",
        ar = "إذا كان هناك صوت طقطقة بالصدر افحص جنزير الصدر قبل الاكتفاء بتغيير الحساس.",
        en = "Inspect wiring/CMP sensor and check timing chain stretch if rattling is present.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0401",
      system = "Emissions / EGR",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "EGR qaz dövriyyəsi axını kifayət deyil",
        tr = "EGR Akışı Yetersiz Tespit Edildi",
        ru = "Недостаточный поток рециркуляции отработавших газов (EGR)",
        ar = "تدفق غير كافٍ لصمام تدوير العادم EGR",
        en = "Exhaust Gas Recirculation 'A' Flow Insufficient Detected",
      ),
      causeSummary = n(
        az = "Qurumla tutulmuş EGR klapanı və ya kollektor kanalları (xüsusən dizel və Toyota/Honda benzin mühərriklərində).",
        tr = "Kurumla tıkanmış EGR valfi veya emme kanalları (özellikle dizel ve hibritlerde).",
        ru = "Закоксованность клапана EGR и каналов впускного коллектора (часто на дизелях и гибридах).",
        ar = "انسداد بلف EGR أو مجاري الثلاجة بالكربون.",
        en = "Carbon-clogged EGR valve, blocked cooler passages, or faulty DPFE/position sensor.",
      ),
      nextAction = n(
        az = "EGR klapanı və soyuducu kanalları təmizlənməlidir; əks halda yanma kamerası qızması arta bilər.",
        tr = "EGR valfi ve soğutucu kanalları temizlenmelidir.",
        ru = "Требуется чистка клапана и каналов EGR; запущенный нагар ведёт к детонации.",
        ar = "يجب تنظيف بلف EGR وممرات التبريد لتجنب ارتفاع حرارة الاحتراق.",
        en = "Clean EGR valve and passages; prolonged blockage elevates combustion temperatures.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0442",
      system = "EVAP Vapor System",
      severity = WarningSeverity.INFO_ADVISORY,
      title = n(
        az = "EVAP yanacaq buxarı sistemində kiçik sızıntı",
        tr = "EVAP Yakıt Buharı Sisteminde Küçük Kaçak",
        ru = "Небольшая утечка в системе улавливания паров топлива (EVAP)",
        ar = "تسريب بسيط في منظومة تبخير الوقود EVAP",
        en = "Evaporative Emission System Leak Detected (Small Leak)",
      ),
      causeSummary = n(
        az = "Boş bağlanmış və ya rezini köhnəlmiş yanacaq bakı qapağı, çatlamış EVAP şlanqı və ya purge klapanı.",
        tr = "Gevşek veya contası sertleşmiş depo kapağı, çatlak EVAP hortumu.",
        ru = "Неплотная или изношенная крышка бензобака, микротрещина трубок абсорбера.",
        ar = "غطاء التانكي غير محكم أو تلف جلدته أو تشقق لي البخار.",
        en = "Loose/worn fuel filler cap seal, cracked EVAP hose, or weeping purge valve.",
      ),
      nextAction = n(
        az = "Əvvəlcə benacaq bakı qapağını klik səsinədək sıxın və rezinini yoxlayın.",
        tr = "İlk olarak yakıt depo kapağını tam kapatıp lastik contasını kontrol edin.",
        ru = "Сперва проверьте и плотно закрутите пробку топливного бака.",
        ar = "تحقق أولاً من إغلاق غطاء البنزين وسلامة جلده المطاطي.",
        en = "Start by tightening/inspecting the gas cap seal before smoke-testing EVAP lines.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0455",
      system = "EVAP Vapor System",
      severity = WarningSeverity.INFO_ADVISORY,
      title = n(
        az = "EVAP yanacaq buxarı sistemində böyük sızıntı",
        tr = "EVAP Sisteminde Büyük Kaçak",
        ru = "Крупная утечка в системе EVAP",
        ar = "تسريب كبير في منظومة تبخير الوقود EVAP",
        en = "Evaporative Emission System Leak Detected (Large Leak)",
      ),
      causeSummary = n(
        az = "Açıq qalmış bak qapağı, çıxmış EVAP borusu və ya açıq ilişmiş ventilyasiya solenoidi.",
        tr = "Açık unutulmuş depo kapağı, çıkmış EVAP borusu veya arızalı vent valfi.",
        ru = "Незакрытая крышка бака, соскочивший шланг или негерметичный клапан адсорбера.",
        ar = "غطاء الوقود مفتوح أو لي التبخير مفصول.",
        en = "Missing/unsealed gas cap, disconnected EVAP line, or stuck-open vent valve.",
      ),
      nextAction = n(
        az = "Bak qapağını və kapot altındakı EVAP şlanq birləşmələrini yoxlayın.",
        tr = "Depo kapağını ve kaput altı EVAP hortum bağlantılarını kontrol edin.",
        ru = "Проверьте крышку бака и целостность магистралей абсорбера.",
        ar = "تأكد من غطاء التانكي وتوصيلات ليات البخار.",
        en = "Check fuel cap and EVAP purge/vent hose connections.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0500",
      system = "Speed / ABS",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Avtomobilin sürət sensoru (VSS) xətası",
        tr = "Araç Hız Sensörü (VSS) Arızası",
        ru = "Неисправность датчика скорости автомобиля (VSS)",
        ar = "عطل حساس سرعة المركبة VSS",
        en = "Vehicle Speed Sensor 'A'",
      ),
      causeSummary = n(
        az = "Təkər ABS/sürət sensoru, naqil qopması (gəmirici/yol zədəsi) və ya sürətlər qutusu çıxış sensoru.",
        tr = "ABS/hız sensörü arızası, kablo kopukluğu veya şanzıman çıkış sensörü.",
        ru = "Датчик скорости КПП или колёсный датчик ABS, обрыв провода у ступицы.",
        ar = "حساس سرعة القير أو حساس ABS أو انقطاع سلك عند العجل.",
        en = "Faulty transmission output speed sensor, wheel ABS sensor, or damaged wheel-well wiring.",
      ),
      nextAction = n(
        az = "Spidometr sıfıra düşürsə və qutu pillələri sərt dəyişirsə ABS + VSS ştekerlərini yoxladın.",
        tr = "Hız göstergesi düşüyorsa ve vites geçişleri sertleştiyse sensör ve kabloları kontrol edin.",
        ru = "Если падает спидометр и пинается КПП — проверьте датчики ABS и выходной датчик скорости.",
        ar = "إذا توقف عداد السرعة أو خشن القير افحص حساسات ABS وحساس السرعة.",
        en = "Inspect wheel ABS / output speed sensors especially if speedometer drops or shifts turn harsh.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0562",
      system = "Electrical / Charging",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Sistem gərginliyi kritik aşağıdır (< 11.8V)",
        tr = "Sistem Akü Voltajı Düşük (< 11.8V)",
        ru = "Низкое напряжение бортовой сети (< 11.8 В)",
        ar = "انخفاض حاد في فولتية النظام الكهربائي (< 11.8 فولت)",
        en = "System Voltage Low",
      ),
      causeSummary = n(
        az = "Generator (dinamo) şarj etmir, akkumulyator hüceyrəsi ölüb, kəmər qırılıb və ya şassi kütlə kabeli oksidləşib.",
        tr = "Şarj dinamosu arızalı, akü zayıf, kayış kopuk veya şasi kablosu oksitli.",
        ru = "Нет зарядки от генератора, севший/замкнутый АКБ, проскальзывание ремня или плохая «масса».",
        ar = "ضعف الدينامو، تلف البطارية، انقطاع السير أو ارتخاء/أكسدة سلك الأرضي.",
        en = "Failing alternator, weak battery, slipping/broken drive belt, or corroded ground strap.",
      ),
      nextAction = n(
        az = "Yuxarıdakı canlı OBD 'Batareya Gərginliyi' göstəricisinə baxın: mühərrik işləyərkən 13.5–14.6V olmalıdır, 12.2V altındadırsa generator şarj etmir!",
        tr = "Canlı OBD Akü Voltajına bakın: motor çalışırken 13.5–14.6V olmalı, altındaysa şarj etmiyor demektir!",
        ru = "Сверьте живое напряжение выше: на заведённом ДВС должно быть 13.5–14.6 В, ниже 12.4 В — нет зарядки!",
        ar = "راقب الفولتية الحية أعلاه: يجب أن تكون 13.5–14.6 فولت أثناء التشغيل؛ أقل من ذلك يعني تعطل الشحن.",
        en = "Check live OBD Battery Voltage above: running voltage must be 13.5–14.6V; below ~12.4V indicates failed charging.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0700",
      system = "Transmission (TCM)",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Transmissiya idarəetmə bloku (TCM) qəza siqnalı",
        tr = "Şanzıman Kontrol Sistemi (TCM) Arıza Talebi",
        ru = "Запрос неисправности блока управления КПП (TCM)",
        ar = "إشارة عطل في وحدة تحكم ناقل الحركة TCM",
        en = "Transmission Control System (MIL Request)",
      ),
      causeSummary = n(
        az = "P0700 ümumi xəbərdarlıqdır — əsas spesifik xəta (solenoid, yağ təzyiqi, sürət sensoru və ya mexatronika) TCM yaddaşındadır.",
        tr = "P0700 genel uyarıdır; asıl arıza kodu (selenoid, basınç, sensör, mekatronik) şanzıman beynindedir.",
        ru = "P0700 — общий флаг: конкретный код (соленоид, давление, датчик, мехатроник) сохранён в модуле КПП.",
        ar = "كود عام يشير إلى وجود كود تفصيلي مخزن داخل كمبيوتر القير (حساس، صمام، مكاترونيك).",
        en = "Summary flag requested by TCM—the specific fault (solenoid, pressure, speed sensor, mechatronic) is stored in TCM memory.",
      ),
      nextAction = n(
        az = "Avtomobil qəza rejimində (limp mode) ola bilər. Qutu yağ səviyyəsini yoxlayın və bütün modulları (TCM) oxuyan skanerlə oxudun.",
        tr = "Araç acil (limp) modda olabilir; şanzıman yağını kontrol edip TCM modülünü okutun.",
        ru = "КПП может перейти в аварийный режим. Проверьте уровень ATF и считайте ошибки именно блока TCM.",
        ar = "قد يدخل القير في وضع الطوارئ؛ افحص مستوى زيت القير واقرأ كمبيوتر القير TCM بجهاز احترافي.",
        en = "Check transmission fluid level/leaks and scan TCM specifically with an all-module diagnostic tool.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0715",
      system = "Transmission (TCM)",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Transmissiya giriş / turbin sürət sensoru xətası",
        tr = "Şanzıman Giriş / Türbin Hız Sensörü Arızası",
        ru = "Неисправность датчика входного вала / турбины КПП",
        ar = "عطل حساس سرعة عمود الإدخال في القير",
        en = "Input/Turbine Speed Sensor 'A' Circuit",
      ),
      causeSummary = n(
        az = "Giriş valı sürət sensoru, metal yonqarı yapışması, CVT/AT daxili naqil zədələnməsi.",
        tr = "Giriş mili hız sensörü arızası, sensöre metal talaşı yapışması veya soket temassızlığı.",
        ru = "Отказ датчика входного вала (часто на CVT/АКПП), стружка на магните или обрыв проводки.",
        ar = "تعطل حساس الدوران الداخلي للقير أو تراكم برادة حديد عليه.",
        en = "Failed input turbine speed sensor, metallic debris buildup, or internal transmission harness fault.",
      ),
      nextAction = n(
        az = "Pillə dəyişmə zərbələri və ya CVT sürüşməsi varsa yağı qoxu/yonqar üçün yoxladın.",
        tr = "Vites vuruntusu veya kaydırma varsa şanzıman yağını talaş açısından kontrol ettirin.",
        ru = "При толчках или пробуксовке проверьте поддон/масло КПП на наличие стружки и замените датчик.",
        ar = "افحص زيت القير للتأكد من خلوه من البرادة واستبدل الحساس.",
        en = "Inspect ATF for metal debris if slipping/harsh shifts occur; test input sensor signal.",
      ),
    ),
    ObdDtcDefinition(
      code = "P2002",
      system = "Diesel Particulate Filter",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Dizel DPF süzgəci səmərəliliyi aşağıdır / tutulub",
        tr = "Dizel Partikül Filtresi (DPF) Tıkanıklığı / Verimsizliği",
        ru = "Низкая эффективность / забитость сажевого фильтра (DPF)",
        ar = "انسداد أو ضعف كفاءة فلتر البيئة للديزل DPF",
        en = "Diesel Particulate Filter Efficiency Below Threshold (Bank 1)",
      ),
      causeSummary = n(
        az = "Qısa şəhər sürüşlərinə görə DPF regenerasiyasının tamamlanmaması, diferensial təzyiq sensoru və ya eqzos temperatur sensoru.",
        tr = "Kısa şehir içi sürüşler nedeniyle rejenerasyonun yarıda kalması, DPF basınç sensörü arızası.",
        ru = "Незавершённые регенерации из-за коротких поездок по городу, датчик дифф. давления сажевого.",
        ar = "عدم اكتمال حرق الكربون بسبب المشاوير القصيرة أو عطل حساس فرق الضغط.",
        en = "Interrupted regens from short urban trips, faulty differential pressure sensor, or cracked DPF substrate.",
      ),
      nextAction = n(
        az = "Çek işığı qırmızı deyilsə 20–30 dəq sabit 2000–2500 dövr/dəq tras sürüşü ilə regenerasiya şəraiti yaradın, yoxsa servisdə məcburi regenerasiya etdirin.",
        tr = "Kritik kırmızı ikaz yoksa 20–30 dk 2000–2500 devir sabit otoyol sürüşü yapın veya serviste rejenerasyon uygulatın.",
        ru = "Если нет красной ошибки — проедьте 25 мин по трассе на 2200+ об/мин или запустите сервисную регенерацию.",
        ar = "قُد السيارة على طريق سريع بسرعة ثابتة لمدة 25 دقيقة لإتمام التنظيف أو نفّذ تنظيفاً بالورشة.",
        en = "If no red warning, try 25-min steady highway drive above 2,200 RPM or schedule workshop DPF diagnostics.",
      ),
    ),
    ObdDtcDefinition(
      code = "P2135",
      system = "Throttle / Electronic ETC",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Drossel qapağı mövqe sensoru A/B gərginlik uyğunsuzluğu",
        tr = "Gaz Kelebeği Konum Sensörü A/B Voltaj Uyumsuzluğu",
        ru = "Рассогласование датчиков положения дроссельной заслонки (A/B)",
        ar = "تعارض إشارة حساس الثروتل / الدعسة A و B",
        en = "Throttle/Pedal Position Sensor/Switch 'A'/'B' Voltage Correlation",
      ),
      causeSummary = n(
        az = "Çirkli/yağlanmış elektron drossel (zaslonka), drossel korpusunun aşınması və ya ştekerdə oksidləşmə (mühərrik qəza rejiminə düşür).",
        tr = "Kirli elektronik gaz kelebeği, kelebek sensörü aşınması veya soket temassızlığı (limp mode).",
        ru = "Загрязнение или износ электронной дроссельной заслонки, окисление контактов разъёма (падение в аварию).",
        ar = "اتساخ أو تلف بوابة الهواء الإلكترونية (الثروتل) أو أكسدة الفيش مما يضعف عزم السيارة.",
        en = "Fouled or worn electronic throttle body, damaged TPS/APS tracks, or loose throttle connector causing limp mode.",
      ),
      nextAction = n(
        az = "Qaz pedalı reaksiya vermirsə kənara çəkin; drossel qapağını təmizləyin, adaptasiya edin və şteker kontaktlarını yoxlayın.",
        tr = "Gaz tepkisi kesilirse güvenli yere çekin; boğaz kelebeğini temizletip adaptasyon ve soket kontrolü yaptırın.",
        ru = "При потере реакции на газ остановитесь безопасно; очистите и адаптируйте дроссель, проверьте разъём.",
        ar = "توقف بأمان عند فقدان استجابة الدعسة؛ نظف الثروتل وأعد برمجته وافحص الفيش.",
        en = "Pull over if pedal response drops; clean & relearn throttle body and inspect TPS connector pins.",
      ),
    ),
    ObdDtcDefinition(
      code = "C0035",
      system = "Chassis / ABS",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Ön sol təkər ABS sürət sensoru dövrəsi",
        tr = "Ön Sol Tekerlek Hız (ABS) Sensörü Devresi",
        ru = "Цепь переднего левого датчика скорости (ABS)",
        ar = "عطل حساس سرعة العجلة الأمامية اليسرى (ABS)",
        en = "Left Front Wheel Speed Sensor Circuit",
      ),
      causeSummary = n(
        az = "Ön sol ABS sensoru, maqnitli stupisa podşipniki halqası və ya qırılmış sensor naqili.",
        tr = "Ön sol ABS sensörü, poyra manyetik okuyucu halkası veya kablo kopukluğu.",
        ru = "Датчик ABS слева спереди, обрыв провода при повороте руля или повреждение магнитной ленты ступицы.",
        ar = "تلف حساس ABS الأمامي الأيسر أو سلكه أو رمان الفلنجة المغناطيسي.",
        en = "Front-left wheel speed sensor, damaged hub tone ring, or chafed flex wiring.",
      ),
      nextAction = n(
        az = "ABS/ESC söndüyü üçün sürüş məsafəsini artırın; təkər arxası naqil və sensoru yoxladın.",
        tr = "ABS/ESP devre dışı kalabileceği için takip mesafesini artırın; sensör kablosunu kontrol ettirin.",
        ru = "Увеличьте дистанцию (ABS/ESP отключены) и проверьте датчик/проводку переднего левого колеса.",
        ar = "حافظ على مسافة أمان لعدم عمل نظام ABS وافحص الحساس وسلكه.",
        en = "Increase braking distance (ABS/ESC disabled) and inspect front-left sensor & wiring.",
      ),
    ),
    ObdDtcDefinition(
      code = "U0100",
      system = "CAN Network",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Mühərrik bloku (ECM/PCM) ilə CAN əlaqə kəsintisi",
        tr = "Motor Kontrol Modülü (ECM) ile İletişim Kaybı",
        ru = "Потеря связи с блоком управления двигателем (ECM)",
        ar = "فقدان الاتصال بكمبيوتر المحرك ECM (شبكة CAN)",
        en = "Lost Communication With ECM/PCM 'A'",
      ),
      causeSummary = n(
        az = "Zəif akkumulyator gərginliyi, yanmış ECU qoruyucusu, nəmlənmiş şteker və ya CAN-High/CAN-Low xəttində qısaqapanma.",
        tr = "Düşük akü voltajı, atmış ECU sigortası, oksitli soket veya CAN hattı kopukluğu.",
        ru = "Просадка АКБ, сгоревший предохранитель ЭБУ, влага в разъёмах или обрыв шины CAN.",
        ar = "ضعف البطارية، احتراق فيوز الكمبيوتر، رطوبة في الأفياش أو عطل ضفيرة CAN.",
        en = "Low battery voltage, blown ECM fuse/relay, water intrusion in harness plugs, or shorted CAN bus lines.",
      ),
      nextAction = n(
        az = "Mühərrik işə düşməyə bilər! Batareya gərginliyini, kütlə kabellərini və ECU qoruyucularını dərhal yoxlayın.",
        tr = "Araç çalışmayabilir! Akü voltajını, ana sigortaları ve şasi kablolarını hemen kontrol edin.",
        ru = "Двигатель может не запускаться! Срочно проверьте заряд АКБ, предохранители ЭБУ и разъёмы.",
        ar = "قد لا يعمل المحرك! افحص البطارية وفيوزات الكمبيوتر والأفياش فوراً.",
        en = "Vehicle may not start—inspect battery charge, ECM fuses/relays, and ground connections immediately.",
      ),
    ),
    ObdDtcDefinition(
      code = "U0101",
      system = "CAN Network",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Transmissiya bloku (TCM) ilə CAN əlaqə kəsintisi",
        tr = "Şanzıman Kontrol Modülü (TCM) ile İletişim Kaybı",
        ru = "Потеря связи с блоком управления КПП (TCM)",
        ar = "فقدان الاتصال بكمبيوتر القير TCM",
        en = "Lost Communication With TCM",
      ),
      causeSummary = n(
        az = "TCM qida/qoruyucu kəsintisi, qutu ştekerində yağ/nəm sızması və ya aşağı sistem gərginliyi.",
        tr = "TCM besleme/sigorta kesintisi, sokete yağ/su girmesi veya düşük akü voltajı.",
        ru = "Питание/предохранитель блока КПП, масло/влага в разъёме КПП или просадка напряжения.",
        ar = "تلف فيوز القير، تسرب زيت أو ماء إلى فيش القير، أو ضعف البطارية.",
        en = "Loss of TCM power/ground, ATF/moisture contamination in gearbox plug, or failing TCM module.",
      ),
      nextAction = n(
        az = "Sürətlər qutusu P/D rejimlərinə keçməyə bilər — maşını zorlamayın, qoruyucu və ştekeri yoxladın.",
        tr = "Vites geçişleri kilitlenebilir — aracı zorlamayın, sigorta ve şanzıman soketini kontrol ettirin.",
        ru = "Возможна блокировка селектора — проверьте предохранители КПП и сухость разъёма.",
        ar = "قد لا يستجيب القير للتبديل — افحص الفيوزات وفيش القير ولا تضغط على السيارة.",
        en = "Avoid forcing gear selection; check TCM fuses, charging voltage & gearbox connector.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0118",
      system = "Cooling / ECT",
      severity = WarningSeverity.CRITICAL_STOP,
      title = n(
        az = "Soyuducu maye temperatur sensoru (ECT) yüksək siqnal",
        tr = "Motor Soğutma Suyu Sıcaklık Sensörü (ECT) Yüksek Giriş",
        ru = "Высокий уровень сигнала датчика температуры ОЖ (ECT)",
        ar = "ارتفاع إشارة حساس حرارة سائل التبريد (ECT)",
        en = "Engine Coolant Temperature (ECT) Circuit High",
      ),
      causeSummary = n(
        az = "Açıq ECT sensor dövrəsi, qırılmış şteker naqili və ya soyuducu maye qıtlığı / sensor nasazlığı.",
        tr = "Açık ECT sensör devresi, kopuk soket kablosu veya sensör arızası.",
        ru = "Обрыв цепи/разъёма ДТОЖ, окисление контактов или неисправный датчик температуры.",
        ar = "انقطاع سلك حساس الحرارة، تلف الفيش، أو عطل الحساس نفسه.",
        en = "Unplugged/open ECT sensor harness, corroded terminal, or failed coolant temperature sensor.",
      ),
      nextAction = n(
        az = "Soyuducu maye səviyyəsini yoxlayın, ventilyatorun fasiləsiz işlədiyini izləyin və ECT ştekerini yoxladın.",
        tr = "Antifriz seviyesini kontrol edin; fan sürekli çalışıyorsa ECT sensör ve soketini test ettirin.",
        ru = "Проверьте уровень антифриза, разъём ДТОЖ и его сопротивление на холодном и горячем моторе.",
        ar = "افحص مستوى سائل التبريد وفيش الحساس وتأكد من عمل مراوح التبريد.",
        en = "Verify coolant level, inspect ECT plug/wiring, and check sensor resistance curve.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0135",
      system = "Emissions / O2 Sensor",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Oksigen sensoru (Bank 1 Sensor 1) qızdırıcı dövrəsi",
        tr = "Oksijen Sensörü (Bank 1 Sensör 1) Isıtıcı Devresi Arızası",
        ru = "Неисправность цепи подогрева датчика кислорода (B1S1)",
        ar = "عطل دائرة تسخين حساس الأكسجين (Bank 1 Sensor 1)",
        en = "O2 Sensor Heater Circuit Malfunction (Bank 1 Sensor 1)",
      ),
      causeSummary = n(
        az = "Ön lambda zondunun daxili qızdırıcı spiralının yanması, qoruyucu atması və ya ştekerdə nəmlənmə.",
        tr = "Ön oksijen sensörü ısıtıcı rezistansının yanması, sigorta atması veya soket oksitlenmesi.",
        ru = "Перегорел нагревательный элемент первого лямбда-зонда, сгорел предохранитель или повреждён жгут.",
        ar = "تلف سخان حساس الشكمان الأمامي أو احتراق الفيوز أو قطع في الضفيرة.",
        en = "Open upstream O2 sensor heating element, blown heater fuse, or damaged underbody harness.",
      ),
      nextAction = n(
        az = "Qızdırıcı qoruyucusunu və sensorun müqavimətini (adətən 3–15 Om) yoxlayın; yanacaq sərfi arta bilər.",
        tr = "Isıtıcı sigortasını ve sensör direncini ölçtürün; yakıt tüketiminde artış görülebilir.",
        ru = "Проверьте предохранитель подогрева и сопротивление нити лямбды; при обрыве замените датчик.",
        ar = "افحص فيوز السخان ومقاومة الحساس؛ استهلاك الوقود قد يرتفع لحين الإصلاح.",
        en = "Check heater fuse and O2 heater resistance (typically 3–15 ohms); replace sensor if open.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0299",
      system = "Turbocharger / Boost",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Turbo / Kompressor təzyiq çatışmazlığı (Underboost)",
        tr = "Turbo / Süperşarj Düşük Basınç (Underboost)",
        ru = "Недодув турбокомпрессора (Turbocharger Underboost)",
        ar = "انخفاض ضغط شاحن التيربو عن المطلوب (Underboost)",
        en = "Turbocharger / Supercharger Underboost Condition",
      ),
      causeSummary = n(
        az = "İnterkuler şlanqında cırıq/sızma, N75/wastegate aktüator nasazlığı, tıxanmış DPF/katalizator və ya turbo boşluğu.",
        tr = "İntercooler hortum kaçağı, wastegate/N75 valf arızası, DPF tıkanıklığı veya turbo aşınması.",
        ru = "Утечка наддува в патрубках интеркулера, заклинивший вестгейт/клапан N75 или забит сажевый фильтр.",
        ar = "تهريب هواء من ليات الإنتركولر، عطل صمام التيربو (الويست غيت)، أو انسداد دبة التلوث.",
        en = "Boost leak in charge pipes/intercooler hose, sticking wastegate/diverter valve, or worn turbo.",
      ),
      nextAction = n(
        az = "Sərt sürətlənmədən qaçının; interkuler borularında yağlı iz/cırıq və tüstü testi (smoke test) etdirin.",
        tr = "Yüksek devirli yüklenmeden kaçının; intercooler borularında duman testi ile kaçak arayın.",
        ru = "Избегайте резких обгонов; выполните опрессовку впуска дымогенератором и проверьте актуатор.",
        ar = "تجنب الضغط العالي على المحرك وافحص ليات الإنتركولر باختبار الدخان وصمام التيربو.",
        en = "Avoid heavy load; smoke-test charge pipes/intercooler and inspect boost control solenoid & wastegate.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0325",
      system = "Ignition / Knock",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Detonasiya sensoru (Knock Sensor) 1 dövrəsi nasazlığı",
        tr = "Vuruntu Sensörü (Knock Sensor 1) Devre Arızası",
        ru = "Неисправность цепи датчика детонации (Knock Sensor 1)",
        ar = "عطل دائرة حساس الطرق (Knock Sensor 1)",
        en = "Knock Sensor 1 Circuit Malfunction",
      ),
      causeSummary = n(
        az = "Detonasiya sensorunun çatlaması, blok altında gəmirici/istilikdən naqil zədələnməsi və ya aşağı oktanlı yanacaq.",
        tr = "Vuruntu sensörü çatlağı, motor bloğu altında kablo hasarı veya kalitesiz yakıt.",
        ru = "Неисправный датчик детонации, обрыв экранированного провода или сильная детонация.",
        ar = "تلف حساس الطرق، قطع سلك الحساس أسفل الثلاجة، أو رداءة الوقود.",
        en = "Failed piezoelectric knock sensor, damaged shielded wire under intake, or wrong torque on sensor bolt.",
      ),
      nextAction = n(
        az = "ECU alışmanı gecikdirdiyi üçün gücü azaldar — aşağı yüksəklikdə keyfiyyətli oktan istifadə edib naqili yoxladın.",
        tr = "ECU avansı kısacağı için çekiş düşebilir; sensör kablo soketini ve bağlantı torkunu kontrol ettirin.",
        ru = "ЭБУ уводит зажигание в откат — проверьте проводку датчика детонации и момент его затяжки.",
        ar = "قد يضعف العزم لتأخير الشرارة؛ افحص سلك الحساس واستخدم وقوداً بالأوكتان الموصى به.",
        en = "ECM retards timing in failsafe; inspect knock sensor harness and replace/torque sensor to spec.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0440",
      system = "EVAP / Fuel Vapor",
      severity = WarningSeverity.INFO_ADVISORY,
      title = n(
        az = "Yanacaq buxarı sistemi (EVAP) ümumi nasazlığı",
        tr = "Evaporatif Emisyon Kontrol Sistemi (EVAP) Arızası",
        ru = "Неисправность системы улавливания паров топлива (EVAP)",
        ar = "عطل عام في نظام تبخير الوقود (EVAP)",
        en = "Evaporative Emission Control System Malfunction",
      ),
      causeSummary = n(
        az = "Boş bağlanmış/rezini aşınmış çən qapağı, çatlamış EVAP buxar şlanqı və ya karbon kanistr klapanı.",
        tr = "Gevşek/contası eskimiş depo kapağı, çatlak EVAP hortumu veya kanister valfi arızası.",
        ru = "Неплотная пробка бензобака, трещина в трубках абсорбера или заклинивший клапан вентиляции бака.",
        ar = "غطاء التانكي غير محكم أو جلدة تالفة، أو تشقق لي البخار أو صمام الفحامة.",
        en = "Loose or cracked fuel filler cap, leaking vapor hose, or malfunctioning charcoal canister vent valve.",
      ),
      nextAction = n(
        az = "Çən qapağını bərk sıxıb rezin halqasını yoxlayın; kod qalarsa EVAP şlanq və klapanlarını yoxladın.",
        tr = "Yakıt depo kapağını tam kapatıp contayı kontrol edin; kod sürerse EVAP hattını test ettirin.",
        ru = "Плотно закрутите крышку бензобака и осмотрите уплотнитель; при повторе проверьте клапан абсорбера.",
        ar = "أغلق غطاء الوقود بإحكام وافحص الجلد؛ وإذا استمر العطل افحص ليات وصمام EVAP.",
        en = "Re-seat and inspect fuel cap seal first; if code returns, test purge/vent valves and lines.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0441",
      system = "EVAP / Fuel Vapor",
      severity = WarningSeverity.INFO_ADVISORY,
      title = n(
        az = "EVAP təmizləmə klapanında yanlış axın (Purge Flow)",
        tr = "EVAP Tahliye Sistemi Yanlış Akış",
        ru = "Некорректная продувка адсорбера (EVAP Purge Flow)",
        ar = "تدفق غير صحيح لصمام تنظيف أبخرة الوقود (EVAP Purge)",
        en = "Evaporative Emission System Incorrect Purge Flow",
      ),
      causeSummary = n(
        az = "Daimi açıq və ya qapalı qalmış EVAP purge solenoid klapanı, yaxud tıxanmış buxar xətti.",
        tr = "Açık/kapalı takılı kalmış EVAP purge selenoid valfi veya tıkalı buhar hattı.",
        ru = "Заклинивший клапан продувки адсорбера (N80) или засор магистрали паров бензина.",
        ar = "تعليق صمام تنظيف البخار (Purge Valve) مفتوحاً أو مغلقاً، أو انسداد في اللي.",
        en = "Stuck-open/closed EVAP purge solenoid valve or obstructed vapor line between canister and intake.",
      ),
      nextAction = n(
        az = "Yanacaq doldurandan sonra çətin işə düşmə varsa purge klapanının hermetikliyini yoxlayın.",
        tr = "Yakıt aldıktan sonra zor çalışma varsa EVAP purge valfinin hava kaçırıp kaçırmadığını kontrol edin.",
        ru = "Если мотор плохо заводится сразу после заправки — проверьте герметичность клапана продувки N80.",
        ar = "إذا لاحظت صعوبة تشغيل بعد التعبئة، افحص إحكام صمام التبخير واستبدله عند التلف.",
        en = "Especially if hard starting after refueling, bench-test the purge solenoid for vacuum leak and replace if stuck.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0507",
      system = "Idle Control / Air",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Boş gediş dövriyyəsi (RPM) gözləniləndən yüksəkdir",
        tr = "Rölanti Kontrol Sistemi Beklenenden Yüksek Devir",
        ru = "Обороты холостого хода выше нормы",
        ar = "سرعة الخمول (السلانسيه) أعلى من المتوقع",
        en = "Idle Air Control System RPM Higher Than Expected",
      ),
      causeSummary = n(
        az = "Giriş kollektorundan sonra vakuum sızması, çirklənmiş drossel qapağı və ya adaptasiya itkisi.",
        tr = "Emme hattında vakum kaçağı, kirli boğaz kelebeği veya rölanti adaptasyon kaybı.",
        ru = "Подсос неучтённого воздуха во впуске, загрязнённый дроссель или сбой адаптации холостого хода.",
        ar = "تنسييم هواء بعد حساس الهواء، اتساخ بوابة الدعسة (الثروتل)، أو حاجة لإعادة برمجة.",
        en = "Unmetered vacuum leak downstream of MAF, carbon-fouled throttle plate, or PCV valve leak.",
      ),
      nextAction = n(
        az = "Vakuum şlanqlarını və PCV klapanını yoxlayın, drossel qapağını təmizləyib adaptasiya edin.",
        tr = "Vakum hortumlarını ve PCV valfini kontrol edin; boğaz kelebeğini temizleyip adaptasyon yapın.",
        ru = "Проверьте герметичность впуска и клапана ВКГ (PCV), промойте дроссель и сделайте адаптацию.",
        ar = "افحص ليات الهواء وصمام التبخير PCV، نظف الثروتل وأعد برمجة الخمول.",
        en = "Inspect vacuum hoses & PCV valve for leaks, clean throttle body, and perform idle air relearn.",
      ),
    ),
    ObdDtcDefinition(
      code = "P0741",
      system = "Transmission / TCC",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Hidrotransformator kilidlənmə muftası (TCC) performansı",
        tr = "Tork Konvertörü Kavrama (TCC) Performansı / Takılı Kapalı Değil",
        ru = "Эффективность блокировки гидротрансформатора (TCC)",
        ar = "ضعف أو تعطل قفل محول العزم في القير (TCC)",
        en = "Torque Converter Clutch Circuit Performance / Stuck Off",
      ),
      causeSummary = n(
        az = "Avtomat qutu yağının köhnəlməsi/səviyyə azlığı, TCC kilid solenoidi və ya hidrotransformator friksion aşınması.",
        tr = "ATF yağı eksikliği/eskimesi, TCC selenoid arızası veya tork konvertörü balata aşınması.",
        ru = "Старое/низкое масло АКПП, неисправный соленоид блокировки или износ фрикциона гидротрансформатора.",
        ar = "نقص أو تلف زيت القير ATF، عطل سولينويد القفل، أو تآكل كلتش البطيخة.",
        en = "Degraded/low ATF, sticky TCC lock-up solenoid, valve body wear, or worn torque converter clutch.",
      ),
      nextAction = n(
        az = "Magistral sürətdə RPM yüksək qalırsa qutu yağının rəngini/səviyyəsini və TCC solenoidini yoxladın.",
        tr = "Sabit hızda devir yüksek kalıyorsa şanzıman yağ seviyesini ve TCC selenoidini kontrol ettirin.",
        ru = "Проверьте уровень/состояние масла АКПП и работу соленоида блокировки ГДТ во избежание перегрева КПП.",
        ar = "افحص مستوى وحالة زيت القير وصمام TCC لتجنب ارتفاع حرارة القير.",
        en = "Check ATF level/condition and scan TCC lock-up slip/solenoid before overheating transmission.",
      ),
    ),
    ObdDtcDefinition(
      code = "P2096",
      system = "Fuel / Exhaust",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Katalizatordan sonra yanacaq korreksiyası çox kasıb (Bank 1)",
        tr = "Katalizör Sonrası Yakıt Trim Sistemi Çok Fakir (Bank 1)",
        ru = "Слишком бедная смесь после катализатора (Банк 1)",
        ar = "خليط الوقود فقير جداً بعد دبة البيئة (Bank 1)",
        en = "Post Catalyst Fuel Trim System Too Lean (Bank 1)",
      ),
      causeSummary = n(
        az = "İki O2 sensoru arasındakı egzoz flansında sızma, zəif arxa O2 sensoru və ya ön vakuum sızması.",
        tr = "Egzoz manifoldu/orta susturucu flanşında kaçak, arka O2 sensörü sapması veya emme kaçağı.",
        ru = "Подсос воздуха в выпускном тракте перед второй лямбдой, старый датчик O2 или бедная смесь.",
        ar = "تنسيم في وصلات الشكمان قرب دبة البيئة، ضعف حساس الشكمان الخلفي، أو ضعف ضغط الوقود.",
        en = "Exhaust leak upstream of downstream O2 sensor, skewed rear/front O2 sensor, or vacuum/fuel pressure issue.",
      ),
      nextAction = n(
        az = "Egzoz borusu birləşmələrində his izi/səs yoxlayın və ön-arxa O2 gərginlik qrafiklərini müqayisə edin.",
        tr = "Egzoz ek yerlerinde is/kaçak arayın ve ön-arka O2 sensör sinyallerini karşılaştırın.",
        ru = "Осмотрите гофру и фланцы выхлопа на утечки газов и сравните показания обоих датчиков O2.",
        ar = "افحص لحامات ووصلات الشكمان من التهريب وقارن قراءة حساس الشكمان الأمامي والخلفي.",
        en = "Inspect exhaust flex pipe & gaskets for leaks and compare upstream/downstream O2 waveforms.",
      ),
    ),
    ObdDtcDefinition(
      code = "U0155",
      system = "CAN Network",
      severity = WarningSeverity.CAUTION_SERVICE,
      title = n(
        az = "Cihazlar paneli (IPC) ilə CAN əlaqə kəsintisi",
        tr = "Gösterge Paneli Modülü (IPC) ile İletişim Kaybı",
        ru = "Потеря связи с приборной панелью (IPC)",
        ar = "فقدان الاتصال بوحدة لوحة العدادات (IPC)",
        en = "Lost Communication With Instrument Panel Cluster (IPC)",
      ),
      causeSummary = n(
        az = "Zəif akkumulyator gərginliyi, panel arxasındakı şteker boşluğu və ya CAN-bus xəttində qısaqapanma.",
        tr = "Düşük akü voltajı, gösterge arkası soket gevşekliği veya CAN hattı arızası.",
        ru = "Просадка бортового напряжения, плохой контакт разъёма щитка приборов или сбой CAN-шины.",
        ar = "ضعف البطارية، ارتخاء فيش الطبلون الخلفي، أو خلل في شبكة CAN.",
        en = "Low battery voltage transients, loose instrument cluster harness plug, or CAN communication glitch.",
      ),
      nextAction = n(
        az = "Akkumulyator və kütlə kontaktlarını test edin; panel sönüb-yanırsa IPC qoruyucu və ştekerini yoxladın.",
        tr = "Akü sağlığını ve şasi bağlantılarını ölçün; gösterge kesintisi varsa sigorta ve soketi kontrol ettirin.",
        ru = "Проверьте напряжение АКБ, предохранители и разъём приборной панели перед дорогостоящей заменой.",
        ar = "افحص البطارية وفيوزات وأسلاك لوحة العدادات وإذا تكرر افحص شبكة CAN.",
        en = "Test battery/charging health and check IPC fuse/grounding and cluster connector seating.",
      ),
    ),
  ).associateBy { it.code }
}
