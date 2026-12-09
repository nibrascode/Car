package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType

data class AdvisoryNoteText(
  val az: String,
  val tr: String,
  val ru: String,
  val ar: String,
  val en: String,
) {
  fun resolve(lang: AppLanguage): String = when (lang) {
    AppLanguage.AZERBAIJANI -> az
    AppLanguage.TURKISH -> tr
    AppLanguage.RUSSIAN -> ru
    AppLanguage.ARABIC -> ar
    else -> en
  }
}

data class ModelAdvisoryInsight(
  val issues: List<AdvisoryNoteText>,
  val checks: List<AdvisoryNoteText>,
)

/**
 * Deep, engineering-grade model & generation knowledge base covering real engine codes,
 * gearbox weak points, recall risks, and climate/mileage vulnerabilities.
 */
object ModelSpecificKnowledgeBase {

  fun note(
    az: String,
    tr: String,
    ru: String,
    ar: String,
    en: String,
  ) = AdvisoryNoteText(az = az, tr = tr, ru = ru, ar = ar, en = en)

  fun lookup(
    makeRaw: String,
    modelRaw: String,
    year: Int,
    fuel: FuelType,
    transmission: TransmissionType,
    lang: AppLanguage,
  ): Pair<List<String>, List<String>> {
    val mk = makeRaw.trim().lowercase()
    val md = modelRaw.trim().lowercase()

    val insight: ModelAdvisoryInsight? = when {
      "toyota" in mk -> toyotaInsight(md, year, fuel)
      "lexus" in mk -> lexusInsight(md, year, fuel)
      "hyundai" in mk -> hyundaiInsight(md, year, fuel, transmission)
      "kia" in mk -> kiaInsight(md, year, fuel, transmission)
      "genesis" in mk -> genesisInsight(md, year)
      "nissan" in mk -> nissanInsight(md, year, fuel, transmission)
      "infiniti" in mk -> infinitiInsight(md, year, fuel)
      "honda" in mk || "acura" in mk -> hondaAcuraInsight(mk, md, year, fuel)
      "mazda" in mk -> mazdaInsight(md, year, fuel)
      "subaru" in mk -> subaruInsight(md, year, fuel)
      "mitsubishi" in mk -> mitsubishiInsight(md, year, fuel)
      "suzuki" in mk || "daihatsu" in mk || "isuzu" in mk -> suzukiIsuzuInsight(mk, md, fuel)
      else -> ModelSpecificKnowledgeBaseEuroUs.lookup(mk, md, year, fuel, transmission)
        ?: ModelSpecificKnowledgeBaseGlobalEv.lookup(mk, md, year, fuel, transmission)
    }

    if (insight == null) return emptyList<String>() to emptyList()
    return insight.issues.map { it.resolve(lang) } to insight.checks.map { it.resolve(lang) }
  }

  private fun toyotaInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = when {
    "camry" in md -> ModelAdvisoryInsight(
      issues = listOf(
        if (year in 2007..2011) note(
          az = "2.4 2AZ-FE (XV40): Porşen halqalarının yapışması səbəbindən 100.000 km sonrası yüksək yağ tükənməsi və arxa blok saplamalarının zəifləməsi.",
          tr = "2.4 2AZ-FE (2007–2011): Segman kurumlanması kaynaklı yüksek yağ eksiltme ve soğukta VVT-i dişlisi sesi.",
          ru = "2.4 2AZ-FE (XV40): залегание маслосъёмных колец с повышенным расходом масла и треск муфты VVT-i.",
          ar = "محرك 2.4 (2007–2011): استهلاك الزيت بسبب التصاق الشنابر وصوت ترس VVT-i عند التشغيل البارد.",
          en = "2.4L 2AZ-FE (2007–2011): piston-ring oil consumption above 100k km and cold-start VVT-i cam gear rattle.",
        ) else if (year in 2012..2017) note(
          az = "Camry XV50 (2AR-FE / U760E 6AT): Hidrotransformatorun 60–90 km/saat sürətdə titrəməsi (shudder) və VVT-i faza muftasının soyuq işəsalma səsi.",
          tr = "Camry XV50 (U760E 6AT): 60–90 km/s arası tork konvertörü titremesi (shudder) ve su pompası sızıntısı.",
          ru = "Camry XV50 (2AR-FE / АКПП U760E): вибрация гидротрансформатора на 60–80 км/ч и быстрый износ боковых поддержек сиденья.",
          ar = "كامري XV50 (2012–2017): رعشة طنجرة القير U760E على سرعة 60–80 كم/س وتسرب طرمبة المياه.",
          en = "Camry XV50 (U760E 6-speed): torque converter shudder at 60–80 km/h and water pump seepage.",
        ) else note(
          az = "Camry XV70+ (A25A-FKS / UA80E 8AT): Elektron soyutma bypass klapanı xətası, 8-pilləli qutuda erkən sürüşdə gecikmə və hibridlərdə batareya fan filtri.",
          tr = "Camry XV70+ (2018+): Elektronik soğutma bypass valfi arızası, 8 ileri şanzımanda hafif vites kararsızlığı.",
          ru = "Camry XV70+ (2.5 A25A / 8АКПП UA80E): клапан системы охлаждения, задержка отклика 8-ступ. АКПП и загрязнение фильтра ВВБ у гибрида.",
          ar = "كامري 2018+ (UA80E): تأخير استجابة القير ذو 8 سرعات، بلف التبريد الإلكتروني، وفلتر بطارية الهجين.",
          en = "Camry XV70+ (A25A / UA80E 8AT): electronic coolant bypass valve fault, low-speed shift hesitation, and hybrid fan filter clogging.",
        ),
        note(
          az = "Ön amortizator dayaq podşipnikləri, sükan ara valı (kardançıq) taqqıltısı və ön əyləc disklərinin qızmadan əyilməsi.",
          tr = "Direksiyon ara mili boşluğu, ön amortisör üst takozları ve yüksek hız frenlemesinde disk eğilmesi.",
          ru = "Люфт/стук рулевого карданчика и склонность передних тормозных дисков к короблению при перегреве.",
          ar = "طقطقة عمود الدركسيون وتقوس أقراص الفرامل الأمامية عند الفرملة القوية المتكررة.",
          en = "Intermediate steering shaft clunk and front brake rotor heat warping.",
        ),
      ),
      checks = listOf(
        note(
          az = "AT/CVT yağını hər 50.000 km-də Toyota WS mayesi ilə yeniləyin; XV70-də əyləc/transmissiya proqram yeniləməsini yoxladın.",
          tr = "Şanzıman yağını 50.000 km'de bir orijinal Toyota WS ile yenileyin; sübap/enjektör temizliği için kaliteli yakıt kullanın.",
          ru = "Меняйте масло в АКПП частичной заменой каждые 50 тыс. км (Toyota WS); на гибридах чистите решётку охлаждения батареи под сиденьем.",
          ar = "استبدل زيت القير بزيت Toyota WS الأصلي كل 50 ألف كم ونظف فلتر بطارية الهجين أسفل المقعد الخلفي.",
          en = "Service ATF WS every 50,000 km to curb torque-converter shudder; clean hybrid under-seat intake filter.",
        ),
      ),
    )

    "corolla" in md || "auris" in md || "avensis" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Corolla / Auris / Avensis (1ZR/2ZR Valvematic): Valvematic qaldırma bloku xətası (Avropa/Yaponiya), K311/K313 CVT-də giriş valı podşipniki səs-küyü.",
          tr = "Corolla / Auris (Valvematic / K313 CVT): Valvematic aktüatör arızası ve yağı geciken CVT'de rulman uğultusu.",
          ru = "Corolla / Auris / Avensis (1ZR/2ZR): отказ блока Valvematic и износ подшипника входного вала вариатора K311/K313.",
          ar = "كورولا / أوريس: صوت رمان البلي في قير CVT عند تأخر تغيير الزيت، وأعطال وحدة Valvematic في بعض الموديلات.",
          en = "1ZR/2ZR Valvematic controller faults (EU/JP trims) and K311/K313 CVT input-shaft bearing whine if fluid is neglected.",
        ),
        note(
          az = "2007–2009 robotlaşdırılmış MMT qutu (aktüator/mufta) aşınması və ön qapı məhdudlaşdırıcılarının boşalması.",
          tr = "2007–2009 MMT yarı otomatik şanzımanda baskı-balata/aktüatör arızası ve su pompası terlemesi.",
          ru = "На роботе MMT (2007–2009) — отказы актуатора сцепления; на всех поколениях — течь помпы к 90 тыс. км.",
          ar = "في فئات القير الروبوت MMT (2007–2009) أعطال مشغّل الكلتش، مع مراقبة طرمبة المياه كل 90 ألف كم.",
          en = "2007–2009 MMT automated manual actuator wear; water pump seepage around 90,000 km across 1ZR/2ZR engines.",
        ),
      ),
      checks = listOf(
        note(
          az = "CVT FE/TC mayesini hər 40–50 min km-də karter filtri ilə birlikdə yeniləyin; hibridlərdə EGR soyuducusunu yoxladın.",
          tr = "CVT yağını her 45.000 km'de değiştirin; hibrit Corolla'da batarya soğutma ızgarasını sık temizleyin.",
          ru = "Меняйте масло в CVT каждые 40–45 тыс. км (Toyota CVT FE); на пробегах свыше 120 тыс. км промойте EGR (гибрид).",
          ar = "غيّر زيت قير CVT (Toyota FE) كل 40–45 ألف كم وافحص طرمبة المياه وصمام EGR في الفئات الهجينة.",
          en = "Change Toyota CVT FE fluid every 40–45k km and inspect water pump & hybrid EGR passage around 120k km.",
        ),
      ),
    )

    "prius" in md || "aqua" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Prius 2ZR-FXE (2010–2015 Gen 3): EGR sistemi və giriş kollektorunun hislə tutulması — silindr qapağı araqatının (head gasket) yanmasına səbəb ola bilər!",
          tr = "Prius (2010–2015 Gen 3): EGR soğutucusu ve emme manifoldu tıkanması silindir kapak contası yakma riskini artırır.",
          ru = "Prius 30 (2010–2015): забитый теплообменник EGR вызывает перегрев и пробой прокладки ГБЦ! Также дорогой блок ABS-аккумулятора.",
          ar = "بريوس (2010–2015): انسداد مبرد EGR يرفع الحرارة وقد يتلف وجه الرأس (القازقيت)، بالإضافة لتلف وحدة معزز الفرامل ABS.",
          en = "Gen 3 Prius (2010–2015): EGR cooler & intake port carbon buildup causing head gasket failure; ABS brake booster actuator pump wear.",
        ),
        note(
          az = "ABS əyləc gücləndirici nasosu (cücültü/uzun səs), inverter soyutma nasosu və yüksək gərginlikli NiMH/Li-ion batareya elementlərinin zəifləməsi.",
          tr = "ABS fren aktüatörü kaçağı, inverter su pompası yorulması ve yaşa bağlı hibrit batarya hücre dengesizliği.",
          ru = "Утечка давления в бустере тормозов ABS, помпа инвертора и деградация ячеек высоковольтной батареи после 8–10 лет.",
          ar = "ضعف مضخة البريك الكهربائية ABS ومضخة تبريد الإنفيرتر وتفاوت جهد خلايا البطارية الهجينة مع العمر.",
          en = "Brake actuator accumulator internal leak, inverter coolant pump wear, and HV cell imbalance after 8–10 years.",
        ),
      ),
      checks = listOf(
        note(
          az = "120.000 km-dən bir EGR klapanını, soyuducunu və giriş kollektorunu tam təmizlədin; akkumulyator ventilyatorunu tozdan təmizləyin.",
          tr = "Her 100.000 km'de EGR soğutucuyu temizletin; batarya fan filtresini ve her iki soğutma haznesini düzenli kontrol edin.",
          ru = "Каждые 100 тыс. км промывайте клапан/радиатор EGR и чистите вентилятор ВВБ; следите за помпой инвертора.",
          ar = "نظف مبرد EGR ومجرى التبريد كل 100 ألف كم وتأكد من دوران سائل الإنفيرتر في القربة.",
          en = "Clean EGR cooler & intake every 100k km, inspect inverter coolant turbulence, and keep HV battery fan dust-free.",
        ),
      ),
    )

    "rav4" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "RAV4 Hybrid (2019–2023 'Cablegate'): Duzlu/rütubətli yollarda arxa yüksək gərginlikli kabel konnektorunun korroziyası (AM radiosunda xışıltı əlaməti!).",
          tr = "RAV4 Hibrit (2019–2023): Kış/tuzlu yollarda arka yüksek voltaj kablo konnektörü korozyonu ve benzinli AWD arka diferansiyel kavraması.",
          ru = "RAV4 Hybrid (2019–2023): коррозия оранжевого высоковольтного разъёма у задней оси; на бензиновых AWD — износ подшипника электромуфты.",
          ar = "راف فور هجين (2019–2023): تآكل فيشة الكابل الكهربائي الخلفي مع الرطوبة والأملاح، وصوت رمانة الدبل الخلفي في فئات AWD.",
          en = "RAV4 Hybrid (2019–2023): rear HV axle cable connector corrosion ('Cablegate'); AWD electromagnetic rear coupler bearing noise.",
        ),
        note(
          az = "120–150 min km-də arxa diferensial muftasının podşipnik uğultusu, UA80E 8AT zərbələri və dam reylinglərindən (XA50) su sızması.",
          tr = "Arka diferansiyel bilyası uğultusu, su pompası terlemesi ve tavan çıtası klipslerinden sızıntı (2019–2021).",
          ru = "На 100–140 тыс. км гудит подшипник задней муфты; на XA50 (2019–2021) возможна течь клипс рейлингов крыши.",
          ar = "تهريب ماء بسيط من قواعد السقف في موديلات 2019–2021 وطنين رمانة الدفرنس الخلفي بعد 120 ألف كم.",
          en = "2019–2021 roof-rail clip water leaks, water pump seepage, and rear differential coupler bearing hum.",
        ),
      ),
      checks = listOf(
        note(
          az = "Hibrid modellərdə arxa HV kabel konnektorunu qoruyucu spreylə yoxladın; AWD modellərdə razdatka və arxa reduktor yağını 40.000 km-də dəyişin.",
          tr = "AWD modellerde arka diferansiyel ve transfer yağı 40.000 km'de yenilenmeli; hibrit arka kablo bağlantısı kontrol edilmeli.",
          ru = "Раз в 40 тыс. км меняйте масло в угловом редукторе и заднем дифференциале; на гибриде проверьте защиту заднего разъёма ВВБ.",
          ar = "بدّل زيت الدبل والدفرنس الخلفي كل 40 ألف كم وافحص غطاء وحماية كابل الهجين الخلفي.",
          en = "Change transfer-case & rear diff fluid every 40k km; inspect/protect hybrid rear HV connector on wet/salted roads.",
        ),
      ),
    )

    "land cruiser" in md || "prado" in md || "4runner" in md || "sequoia" in md || "hilux" in md || "fortuner" in md || "tundra" in md || "tacoma" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Land Cruiser / Prado / Hilux / Tundra: KDSS hidravlik klapanlarının paslanaraq tutulması (kuzovun bir tərəfə əyilməsi), ön əyləc disklərinin əyilməsi və rama korroziyası.",
          tr = "Land Cruiser / Prado / Hilux: KDSS valf bloğu korozyonu (sağ-sol dengesizlik), ön fren disk eğilmesi ve şasi alt pası.",
          ru = "Land Cruiser / Prado / Hilux: закисание клапанов KDSS (перекос кузова), коробление тормозных дисков и коррозия рамы.",
          ar = "لاندكروزر / برادو / هايلكس: تصلب صمامات KDSS مع الأتربة والأملاح، تقوس الهوبات الأمامية، وصدأ الشاصيه في الأجواء الرطبة.",
          en = "KDSS hydraulic accumulator/valve seizure causing body lean, front rotor warping on heavy SUVs, and ladder-frame rust.",
        ),
        if (fuel == FuelType.DIESEL) note(
          az = "Dizel (1VD-FTV V8 / 1KD / 1GD): 4-cü/8-ci silindr injektor aşınması, EGR qurumu, Prado/Hilux 1GD-də DPF 5-ci injektor tutulması.",
          tr = "Dizel (1VD-FTV / 1KD / 1GD): Enjektör değer sapması, turbo aktüatörü ve DPF kurum birikimi.",
          ru = "Дизели (1VD-FTV V8 / 1KD / 1GD): пробой шайб и износ форсунок (риск прогара поршня на 1KD), забитый клапан EGR и заслонки.",
          ar = "الديزل (1VD-FTV / 1KD / 1GD): تآكل البخاخات وواجهاتها النحاسية، وانسداد صمام EGR وفلتر DPF.",
          en = "Diesel (1VD/1KD/1GD): injector seal/compensation drift, EGR soot buildup, and DPF 5th-injector fouling.",
        ) else if ("tundra" in md && year >= 2022) note(
          az = "Tundra 3.4T V35A-FTS (2022–2023): Zavod istehsal qalıqlarına görə əsas yastıq (main bearing) geri çağırışı və elektron turbo wastegate xətası.",
          tr = "Tundra 3.4T (2022–2023): Ana yatak aşınması geri çağırma riski ve elektronik turbo wastegate arızası.",
          ru = "Tundra 3.4T V35A (2022–2023): отзывная кампания по коренным вкладышам и ошибки электронного вестгейта турбин.",
          ar = "تندرا 3.4 تيربو (2022–2023): استدعاء لسبائك العمود المرفقي وبوابات التيربو الكهربائية (Wastegate).",
          en = "2022–2023 Tundra 3.4L twin-turbo V35A: main-bearing debris recall and electronic turbo wastegate linkage codes.",
        ) else note(
          az = "Benzin (1GR-FE 4.0 / 2TR-FE 2.7 / 3UR-FE 5.7): Su nasosu, ikinci hava nasosu (SAIS) klapanı və kardan/krestovina yağlanmasının gecikməsi.",
          tr = "Benzin (1GR-FE / 2TR-FE / 5.7): İkincil hava pompası (SAIS) valfi arızası, şaft istavrozu boşluğu ve devirdaim terlemesi.",
          ru = "Бензин (1GR-FE / 2TR-FE / 3UR-FE): клапаны вторичного воздуха (SAIS), течь помпы и люфт крестовин кардана при отсутствии шприцевания.",
          ar = "البنزين (4.0 / 2.7 / 5.7): أعطال مضخة الهواء الثانوي SAIS، تسرب طرمبة المياه، والحاجة لتشحيم صليبات العمود.",
          en = "Petrol V6/V8: SAIS secondary air injection valve/pump faults, water pump seepage, and propshaft U-joint wear.",
        ),
      ),
      checks = listOf(
        note(
          az = "Hər 10.000 km-də kardan vallarını (krestovina) şprisləyin, 40.000 km-də korobka/razdatka/most yağını yeniləyin; dizeldə injektor korreksiyasını OBD ilə yoxladın.",
          tr = "Her bakımda şaftları gresleyin; 40.000 km'de diferansiyel/arazi yağını yenileyin; dizelde enjektör düzeltme değerlerini okutun.",
          ru = "Шприцуйте крестовины карданов на каждом ТО, меняйте масла в мостах/раздатке каждые 40 тыс. км и антикорьте раму и блок KDSS.",
          ar = "شحّم صليبات عمود الدوران مع كل صيانة، وبدّل زيوت الدفرنس والدبل كل 40 ألف كم وافحص الصدأ أسفل الشاصيه.",
          en = "Grease driveshaft U-joints at every oil change, change diff/transfer oil every 40k km, and inspect frame & KDSS corrosion.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Highlander / Sienna / Yaris Cross / C-HR: UA80E 8-pilləli qutuda zəif sürüşlərdə səs-küy (2017–2022), 2GR-FE-də rezin yağ şlanqı sızması və hibrid soyutma filtri.",
          tr = "Highlander / Sienna / C-HR: 8 ileri şanzıman uğultusu (2017–2022), 3.5 V6 yağ hortumu sızıntısı ve C-HR 1.2T kurum birikimi.",
          ru = "Highlander / Sienna / C-HR: вой 8АКПП UA80E, шланг масляного радиатора (на 2GR-FE) и закоксовка 1.2T (C-HR).",
          ar = "هايلاندر / سيينا / C-HR: صوت القير 8 سرعات UA80E (2017–2022) وتسرب لي تبريد الزيت في 3.5 V6.",
          en = "UA80E 8AT transmission whine (2017–2022 V6), 2GR-FE rubber oil cooler line leaks, and C-HR/Yaris CVT heat sensitivity.",
        ),
      ),
      checks = listOf(
        note(
          az = "Köhnə V6 modellərdə yağ soyuducu şlanqının dəmir versiya ilə dəyişildiyini yoxlayın; hibrid batareya ventilyatorunu ildə 2 dəfə təmizləyin.",
          tr = "3.5 V6'da metal yağ hortumu yükseltmesini kontrol edin; şanzıman yağını 50.000 km'de yenileyin.",
          ru = "Проверьте замену резиновой трубки масла на металлическую (V6 3.5) и меняйте масло АКПП/CVT каждые 40–50 тыс. км.",
          ar = "تأكد من استبدال لي الزيت المطاطي بالمعدني في محركات 3.5 V6 وبدّل زيت القير كل 50 ألف كم.",
          en = "Verify metal oil-cooler line upgrade on older 3.5L V6s and service ATF/CVT fluid every 40k–50k km.",
        ),
      ),
    )
  }

  private fun lexusInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = when {
    "rx" in md || "nx" in md || "ux" in md -> ModelAdvisoryInsight(
      issues = listOf(
        if ("rx" in md) note(
          az = "Lexus RX 350 / 450h: 2GR-FE-də yağ radiator şlanqının cırılması (bütün yağı boşalda bilər!), VVT-i yağ xətti sızması və 5-ci silindr toz çəkməsi (bəzi 2007–2015).",
          tr = "Lexus RX 350/450h: Kauçuk yağ soğutucu hortumu patlaması riski, VVT-i yağ hattı kaçağı ve yüksek km'de arka taşıyıcı burçları.",
          ru = "Lexus RX 350/450h (2GR-FE): обрыв резиновой трубки маслорадиатора (потеря масла), течь трубки VVT-i и износ муфт при запуске.",
          ar = "لكزس RX: انفجار لي مبرد الزيت المطاطي في الموديلات الأقدم، وتسرب أنبوب VVT-i وتلف جلد المقصات الخلفية.",
          en = "RX 350 (2GR-FE): rubber VVT-i/oil-cooler line rupture risk, cold cam gear rattle, and rear trailing-arm bushings.",
        ) else note(
          az = "Lexus NX / UX: 2.0 Turbo (8AR-FTS) wastegate membranı/vakuum requlyatoru, ön şüşə/panoram səs-küyü və hibridlərdə inverter su nasosu.",
          tr = "Lexus NX / UX: 2.0T (NX200t/300) turbo wastegate regülatörü, elektronik park freni ve hibrit batarya fan filtresi.",
          ru = "Lexus NX / UX: клапан вестгейта 2.0T (8AR-FTS), течь помпы охлаждения, актуатор стояночного тормоза и фильтр ВВБ.",
          ar = "لكزس NX / UX: صمام تيربو 2.0T، طرمبة المياه، وفلتر تبريد البطارية الهجينة.",
          en = "NX 200t/300 2.0T turbo vacuum regulator/wastegate lag, water pump seepage, and hybrid cooling fan dust buildup.",
        ),
      ),
      checks = listOf(
        note(
          az = "RX 350-də yağ şlanqlarının metal konstruksiya ilə dəyişildiyindən əmin olun; tam ötürücülü razdatka və arxa reduktor yağını 40 min km-də dəyişin.",
          tr = "RX'te yağ hortumlarının metal tipe çevrildiğinden emin olun; AWD transfer yağını 40.000 km'de değiştirin.",
          ru = "Убедитесь в замене резиновых масляных трубок на металлические (RX), обслуживайте угловой редуктор каждые 40 тыс. км.",
          ar = "تأكد من تركيب أنبوب الزيت المعدني في RX وبدّل زيوت الدبل والدفرنس كل 40 ألف كم.",
          en = "Confirm all-metal oil-cooler line upgrade on RX350 and service AWD transfer/diff oil every 40k km.",
        ),
      ),
    )

    "gx" in md || "lx" in md || "tx" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "GX460 / LX570 (1UR-FE / 3UR-FE): V-blok arası soyutma plastinası (valley plate) antifriz sızması, SAIS ikinci hava klapanları və arxa pnevma/AHC hidravlik sferaları.",
          tr = "GX460 / LX570: V-blok arası (valley plate) antifriz sızıntısı, SAIS hava valfi arızası ve AHC hidrolik süspansiyon küreleri.",
          ru = "GX460 / LX570: течь антифриза в развале блока (valley plate), коррозия/заклинивание клапанов SAIS, насос/аккумуляторы AHC и КДСС.",
          ar = "لكزس GX460 / LX570: تهريب ماء الرديتر في وسط المكينة (Valley plate)، أعطال مضخة الهواء SAIS، وهيدروليك AHC.",
          en = "GX460/LX570 V8: valley-plate coolant leak, SAIS air-injection valve failure, and AHC hydraulic accumulators/KDSS wear.",
        ),
      ),
      checks = listOf(
        note(
          az = "LX-də AHC hidravlik mayesini hər 60.000 km-də yeniləyin; V8 mühərriklərdə radiatordan çəhrayı antifriz qoxusu/azalma varsa dərhal V-hissəni yoxladın.",
          tr = "AHC hidrolik sıvısını 60.000 km'de yenileyin; soğutma sıvısı azalırsa V-blok arası valley plate sızıntısını kontrol ettirin.",
          ru = "Меняйте жидкость AHC каждые 60 тыс. км, следите за уровнем розового антифриза (признак течи valley plate) и шприцуйте карданы.",
          ar = "بدّل زيت هيدروليك AHC كل 60 ألف كم وراقب نقص سائل التبريد أسفل الثلاجة وشحّم عمود الدوران.",
          en = "Flush AHC suspension fluid every 60k km and inspect under-intake valley plate at any coolant loss.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Lexus ES / IS / GS / LS: IS/GS 250 (4GR-FSE) bilavasitə püskürtmədə klapanların şiddətli kurumlanması (missfire) və 5-ci silindr riski; LS460-da 8 qollu ön şassi və pnevma amortizatorlar.",
          tr = "Lexus ES / IS / GS / LS: 2.5 V6 (4GR-FSE) emme supabı kurum birikimi, su pompası terlemesi; LS460'da ön çok kollu burç ve körük maliyeti.",
          ru = "ES / IS / GS / LS: на IS250/GS300 сильный нагар впуска (4GR/3GR, риск задиров 5-го цилиндра), течь помпы и рычаги/пневма на LS.",
          ar = "لكزس ES / IS / GS / LS: تراكم الكربون على صمامات محركات 4GR (IS250)، تسرب طرمبة المياه، ومقصات/هيدروليك LS460.",
          en = "4GR-FSE/3GR-FSE intake valve carbon buildup (IS250/GS), water pump seepage, and multi-link/air-strut wear on LS460/500.",
        ),
      ),
      checks = listOf(
        note(
          az = "4GR/2GR mühərriklərdə şamları vaxtında dəyişin və giriş klapanlarını yoxladın; LS/GS-də orijinal alt-üst şassi qollarına diqqət yetirin.",
          tr = "Direct-injection V6'larda buji ve emme temizliğini aksatmayın; 60.000 km'de şanzıman ve diferansiyel yağını yenileyin.",
          ru = "Чистите впуск и дроссель раз в 80 тыс. км, используйте высокооктановый бензин (95+) и следите за помпой и датчиками кислорода.",
          ar = "نظف بوابات الهواء والصمامات من الكربون واستخدم بنزين 95+ مع تبديل زيت القير والدفرنس كل 60 ألف كم.",
          en = "Decarbonize direct-injection intake ports, use 95+ RON fuel, and refresh transmission & differential oils every 60k km.",
        ),
      ),
    )
  }

  private fun hyundaiInsight(md: String, year: Int, fuel: FuelType, transmission: TransmissionType): ModelAdvisoryInsight = when {
    "sonata" in md || "santa fe" in md || "azera" in md || "grandeur" in md -> ModelAdvisoryInsight(
      issues = listOf(
        if (year in 2011..2020) note(
          az = "2.4 GDI Theta-II (G4KJ) / 2.0T: Yüksək yağ azalması, şatun yastıqlarının (vkladış) aşınması və mühərrik kilidlənmə riski; yüksək təzyiqli yanacaq nasosu (HPFP) sızması.",
          tr = "2.4 GDI Theta-II (2011–2020): Aşırı yağ yakma, krank/kol yatağı sarma riski ve yüksek basınç yakıt pompası arızaları.",
          ru = "2.4 GDI (G4KJ) / 2.0T: массовый риск проворота вкладышей коленвала и повышенный угар масла после 90–120 тыс. км.",
          ar = "محرك 2.4 GDI (2011–2020): استهلاك الزيت المبكر وخطر تلف سبائك المحرك/الكرنك وأعطال طرمبة البنزين عالية الضغط.",
          en = "Theta-II 2.4 GDI / 2.0T (2011–2020): severe oil consumption and connecting-rod bearing seizure risk; HPFP fuel pump wear.",
        ) else note(
          az = "Smartstream 2.5 GDI / 1.6T: 8-pilləli yaş DCT-də sensor/yağ nasosu xəbərdarlığı (2020–2022) və ya 6AT qutuda hidrotransformator/solenoid aşınması.",
          tr = "Smartstream 2.5 GDI / 1.6T: 2020–2022 8 ileri ıslak DCT yağ pompası geri çağırması ve enjektör kurumlanması.",
          ru = "Smartstream 2.5 / 1.6T: на 8DCT возможны сбои маслонасоса КПП (2020–2022); на 2.5 MPI/GDI — контроль термомодуля ITM.",
          ar = "سمارت ستريم 2.5 / 1.6T: استدعاء مضخة زيت القير ذو 8 سرعات (2020–2022) وتراكم الكربون.",
          en = "Smartstream 2.5/1.6T: 8-speed wet-DCT high-pressure oil pump recall (2020–2022) and ITM thermal-management module faults.",
        ),
        note(
          az = "MDPS sükan elastik ulduzcuq muftasının dağılması (sükanı fırladanda 'tık' səsi) və Santa Fe tam ötürücü (AWD) şlislerinin paslanaraq sıyrılması.",
          tr = "MDPS elektrikli direksiyon kaplin burcu aşınması ve Santa Fe AWD aktarma frezesinin paslanarak boşa çıkması.",
          ru = "Износ пластиковой звёздочки ЭУР (стук в руле) и срыв шлицов раздатки AWD из-за отсутствия смазки (Santa Fe).",
          ar = "تلف جلدة عمود الدركسيون الكهربائي (طقطقة) وتآكل وتفويت أسنان دبل AWD بسبب الصدأ في سانتافي.",
          en = "MDPS steering column flexible coupler wear (clunk on turns) and Santa Fe AWD transfer spline rust stripping.",
        ),
      ),
      checks = listOf(
        note(
          az = "Theta-II G4KJ-də yağı hər 5.000–6.000 km-də dəyişin və yağ səviyyəsini həftəlik yoxlayın! Santa Fe AWD-də paylayıcı şlisləri hər 60 min km-də yağladın.",
          tr = "Theta-II motorlarda yağı 6.000 km'de değiştirip her yakıt dolumunda çubuğu kontrol edin; Santa Fe AWD şaft frezesini gresletin.",
          ru = "Меняйте масло строго каждые 5–6 тыс. км (5W-30/5W-40 ACEA A3/SP), проверяйте уровень еженедельно и смажьте шлицы полного привода.",
          ar = "غيّر الزيت كل 5,000–6,000 كم وراقب مستواه أسبوعياً، وشحّم أسنان الدبل (AWD) كل 60 ألف كم.",
          en = "Change oil every 5,000–6,000 km and check dipstick weekly on Theta-II; grease AWD splines every 60k km.",
        ),
      ),
    )

    "elantra" in md || "accent" in md || "i20" in md || "i30" in md || "getz" in md || "bayon" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "1.6 Gamma / 2.0 Nu (G4FC/G4FG/G4NA): Keramik katalizatorun 80–120 min km-də ovulub silindr divarlarını cızması ('zadiry' — yağ yemə və taqqıltı!).",
          tr = "1.6 Gamma / 2.0 Nu (Elantra/Accent/i30): Katalitik konvertör seramiğinin dağılıp silindir duvarlarını çizmesi (yağ yakma ve vuruntu).",
          ru = "1.6 Gamma / 2.0 Nu (G4FC/G4FG/G4NA): разрушение катализатора к 80–120 тыс. км (пыль затягивает в цилиндры -> задиры!) и треск поршней на холодную.",
          ar = "محركات 1.6 / 2.0 (إلنترا/أكسنت): تفتت دبة التلوث وسحب غبارها للمكينة مما يسبب خشونة السلندرات واستهلاك الزيت.",
          en = "1.6L Gamma / 2.0L Nu: catalytic converter ceramic breakup above 80k km drawing dust into cylinders (bore scoring & piston slap).",
        ),
        if (transmission == TransmissionType.DCT) note(
          az = "1.6T / 1.4T 7-pilləli quru DCT: Şəhər tıxacında muftanın tez aşınması, qızma xəbərdarlığı və qoşa nazimçarx səsi.",
          tr = "7 ileri kuru tip DCT: Yoğun trafikte kavrama aşınması, ısınma uyarısı ve volan sesi.",
          ru = "7DCT (сухое сцепление): износ дисков и выжимного актуатора в пробках.",
          ar = "قير 7DCT الجاف: تآكل الكلتش وارتفاع حرارته في الزحام المستمر.",
          en = "7-speed dry DCT clutch wear and thermal warnings in heavy traffic.",
        ) else note(
          az = "MDPS elektrik sükan muftasının boşalması, 1.6 G4FC-də sep gərginliyinin açılması və ön şüşə/qapı kilit kontaktları.",
          tr = "Direksiyon tıkırtısı (kaplin), ateşleme bobini/krank sensörü arızaları ve kalorifer peteği tıkanması.",
          ru = "Люфт рулевой муфты ЭУР, отказ датчика положения коленвала (глохнет на горячую) и быстрый износ рулевой рейки.",
          ar = "تلف جلدة الدركسيون، حساس الكرنك (تطفي السيارة وهي حارة)، وضعف علبة الدركسيون مع المطبات.",
          en = "MDPS steering coupler bushing clunk, crank-position sensor stall when hot, and steering-rack bushing wear.",
        ),
      ),
      checks = listOf(
        note(
          az = "80.000 km-dən sonra katalizatoru endoskopiya ilə yoxladın; yağ dəyişimini 7.500 km-ə salın və keyfiyyətli 95 benzin istifadə edin.",
          tr = "70–80 bin km sonrası katalizörü endoskopiyle kontrol ettirin; 7.500 km yağ bakımını aşmayın.",
          ru = "После 70 тыс. км проверьте катализатор эндоскопом; меняйте масло раз в 7,5 тыс. км и следите за состоянием свечей.",
          ar = "افحص دبة التلوث بالكاميرا (المنظار) بعد 70 ألف كم ولا تتجاوز 7,500 كم لتبديل الزيت.",
          en = "Inspect catalytic converter via borescope after 70k–80k km; maintain 7,500 km synthetic oil changes.",
        ),
      ),
    )

    "tucson" in md || "ix35" in md || "kona" in md || "creta" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Tucson / ix35 / Creta (G4KD / G4NA 2.0L): Silindrlərdə cızılma ('zadiry' — soyuqda dizel kimi taqqıltı), katalizator dağılması və 7DCT qutuda qızma (1.6T).",
          tr = "Tucson / ix35 (2.0 G4KD/G4NA & 1.6T 7DCT): Soğukta dizel benzeri piston vuruntusu, katalizör erimesi ve 7DCT kavrama titremesi.",
          ru = "Tucson / ix35 / Creta (G4KD/G4NA 2.0): задиры стенок цилиндров («дизеление» на холодную), а на 1.6T — перегрев и износ сцепления 7DCT.",
          ar = "توسان / كريتا: صوت طرق البساتم في محركات 2.0 على البارد (احتكاك السلندر)، واهتزاز قير 7DCT في فئات التيربو.",
          en = "2.0L G4KD/G4NA cylinder bore scoring (cold diesel-like knock), catalyst breakup, and 1.6T 7DCT dry-clutch judder.",
        ),
        note(
          az = "AWD tam ötürücü razdatka şlisinin yağsızlıqdan paslanıb yeyilməsi və arxa amortizator/panoram tavan səsləri.",
          tr = "AWD şaft frezesinin paslanıp boşa çıkması, panoramik tavan gıcırtısı ve arka süspansiyon burçları.",
          ru = "Коррозия и срыв шлицов полного привода AWD, поскрипывание панорамной крыши и слабые задние пружины.",
          ar = "صدأ وتفويت أسنان الدبل AWD، وأصوات فتحة السقف البانوراما وهبوط اليايات الخلفية.",
          en = "AWD transfer-case spline rust failure, panoramic sunroof creaks, and rear suspension spring sag.",
        ),
      ),
      checks = listOf(
        note(
          az = "Alışda 2.0 mühərriklərdə mütləq endoskopiya etdirin! Həmçinin tam ötürücüdə (AWD) profilaktik şlis yağlanmasını etdirin.",
          tr = "Alımda 2.0 motorda silindir endoskopisi yaptırın; AWD sistemde şaft frezesi koruyucu bakımı yaptırın.",
          ru = "Обязательная эндоскопия цилиндров на 2.0; профилактика шлицов раздатки/дифференциала каждые 60 тыс. км; мойка радиаторов летом.",
          ar = "افحص السلندرات بالمنظار عند الشراء لمحركات 2.0، وشحّم أسنان الدبل ونظف الرديترات دورياً.",
          en = "Get a cylinder borescope check on 2.0L engines, service AWD spline grease every 60k km, and clean radiators before summer.",
        ),
      ),
    )

    "ioniq 5" in md || "ioniq 6" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Ioniq 5 / Ioniq 6 (E-GMP): ICCU (İnteqrasiya Edilmiş Şarj Bloku) qısaqapanması — 12V batareyanın qəfil boşalması və hərəkətdə güc itkisi riski!",
          tr = "Ioniq 5 / 6: ICCU şarj kontrol ünitesi arızası (12V akünün bitmesi ve güç kaybı geri çağırması) ve düşük iletkenlikli soğutma sıvısı değişimi.",
          ru = "Ioniq 5 / 6: отказ блока ICCU (внезапная разрядка АКБ 12В и ограничение мощности — есть отзывная), шум редуктора.",
          ar = "أيونيك 5 / 6: عطل وحدة الشحن ICCU المسبب لتفريغ بطارية 12 فولت وفقدان العزم (يوجد تحديث/استدعاء)، وصوت مخفض السرعة.",
          en = "E-GMP ICCU (Integrated Charging Control Unit) failure causing 12V battery drain & limp-home loss; coolant flush cost.",
        ),
      ),
      checks = listOf(
        note(
          az = "Rəsmi servisdə ICCU proqram və qoruyucu (fuse) yeniləməsinin edildiyini yoxlayın; 60 min km-də aşağı keçiricilikli (blue) batareya soyuducunu dəyişdirin.",
          tr = "ICCU yazılım güncellemesini teyit edin; 12V aküyü AGM tip ile güçlendirin ve mavi EV soğutma sıvısı takvimini izleyin.",
          ru = "Убедитесь, что проведена отзывная по прошивке/замене ICCU; меняйте масло в редукторах каждые 40–50 тыс. км.",
          ar = "تأكد من إتمام تحديث/استبدال وحدة ICCU في الوكالة وبدّل زيت مخفضات الحركة كل 50 ألف كم.",
          en = "Verify ICCU recall software/hardware update is completed and change EV reduction-gear fluid at 40k–50k km.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Palisade / Staria / Starex: 3.8 GDI-də yağ yemə və yağ filtr gövdəsi sızması; Staria/Starex 2.2 CRDi-də isə DPF, turbo aktuator və sep dartıcısı.",
          tr = "Palisade / Staria / Starex: 2.2 CRDi dizelde DPF/enjektör pulları ve turbo aktüatörü; 3.8 GDI'da yüksek yağ eksiltme.",
          ru = "Palisade / Staria / Starex: на 2.2 CRDi — прогар шайб форсунок, DPF и цепь ГРМ к 150 тыс.; на 3.8 V6 — масложор и нагар.",
          ar = "باليسايد / ستاريا: استهلاك الزيت وتهريب قاعدة الفلتر في 3.8 V6، وفحص البخاخات وDPF في ديزل 2.2 CRDi.",
          en = "3.8L V6 GDI oil consumption & filter housing leaks; 2.2L CRDi diesel injector seals, turbo actuator & DPF soot load.",
        ),
      ),
      checks = listOf(
        note(
          az = "Dizel modellərdə hər 8.000 km-də ACEA C3 yağ tökün; Palisade-də tam ötürücü (HTRAC) razdatka və diferensial yağını 50.000 km-də dəyişin.",
          tr = "Dizel CRDi'de sadece C3 yağ kullanın; HTRAC AWD diferansiyel sıvısını 50.000 km'de yenileyin.",
          ru = "В 2.2 CRDi заливайте строго масло ACEA C3 каждые 7,5–8 тыс. км и вовремя меняйте медные шайбы форсунок.",
          ar = "استخدم زيت ACEA C3 لديزل 2.2 CRDi كل 8 آلاف كم وبدّل زيوت الدفرنس HTRAC كل 50 ألف كم.",
          en = "Use ACEA C3 oil on CRDi diesels every 8,000 km and service HTRAC AWD differential fluid every 50,000 km.",
        ),
      ),
    )
  }

  private fun kiaInsight(md: String, year: Int, fuel: FuelType, transmission: TransmissionType): ModelAdvisoryInsight = when {
    "k5" in md || "optima" in md || "cadenza" in md || "k7" in md || "k8" in md -> ModelAdvisoryInsight(
      issues = listOf(
        if (year in 2011..2020) note(
          az = "Optima / K5 (2.4 GDI / 2.0T): Theta-II mühərriklərdə şatun yastığı (vkladış) aşınması və yağ azalması; Koreya bazarından gələn 2.0 LPI qaz modellərində isə taksi keçmişi və silindr başlığı klapan aşınması.",
          tr = "Optima / K5 (2011–2020): 2.4 GDI/2.0T Theta-II krank yatağı arızası; ithal 2.0 LPI gazlı modellerde yüksek km taksi geçmişi ve supap aşınması.",
          ru = "Optima / K5 (2011–2020): проворот вкладышей на 2.4 G4KJ / 2.0T, риск задиров на 2.0 G4NA/KD; у корейских 2.0 LPI — скрученные пробеги и просадка клапанов.",
          ar = "أوبتيما / K5 (2011–2020): تلف سبائك محرك 2.4 GDI/2.0T واستهلاك الزيت؛ وفي سيارات 2.0 LPI الغاز الكورية فحص تآكل الصمامات وتاريخ التاكسي.",
          en = "Theta-II 2.4 GDI / 2.0T rod-bearing seizure & oil burn; imported 2.0 LPI LPG units often hide high mileage and exhaust-valve seat wear.",
        ) else note(
          az = "K5 / K8 (2021+): 1.6T / 2.5 GDI-də 8AT/8DCT gecikməsi, yüksək gərginlikli yanacaq nasosu və 1.6T-də yağ seperatoru/karbon.",
          tr = "Yeni K5 / K8 (2021+): 8 ileri şanzımanda soğuk vites sarsıntısı ve 1.6T/2.5 GDI enjektör kurumlanması.",
          ru = "K5 / K8 (2021+): на 2.5 G4KN — контроль муфт CVVT и расхода масла; на 1.6T 8АКПП — толчки на холодную и прошивка ЭБУ.",
          ar = "K5 / K8 الحديثة (2021+): خشونة تبديل القير 8 سرعات وهو بارد وتراكم الكربون على محركات 1.6T و2.5 GDI.",
          en = "Newer K5/K8 (2021+): cold-start 8-speed shift harshness, GDI injector fouling, and 1.6T oil separator checks.",
        ),
        note(
          az = "6F24 avtomatda hidrotransformator kilidlənmə titrəməsi, sükan elastik muftası səsi və ön qapı açılış düymələri/kameranın rütubətdən xarab olması.",
          tr = "MDPS direksiyon kutusu burç tıkırtısı, panoramik tavan sesi ve arka kamera nem alması.",
          ru = "Стук пластиковой муфты ЭУР, толчки 6АКПП без смены масла и окисление камеры заднего вида.",
          ar = "طقطقة جلدة عمود الدركسيون، نتعة القير 6 سرعات عند إهمال زيته، وتلف كاميرا الرجوع الخلفية.",
          en = "MDPS steering coupler clunk, 6AT shudder without fluid service, and rear backup camera moisture intrusion.",
        ),
      ),
      checks = listOf(
        note(
          az = "Koreya LPI və ABŞ GDI avtomobillərində VIN/tarixçəni yoxladın, yağı 5–6 min km-də dəyişin və sükan elastik muftasını profilaktik yeniləyin.",
          tr = "İthal K5 LPI ve ABD GDI araçlarda geçmiş sorgusu ve motor iç endoskopisi yaptırın; yağı 6.000 km'de değiştirin.",
          ru = "Для пригнанных K5 (США GDI / Корея LPI) проверьте реальный пробег и эндоскопию цилиндров; масло меняйте каждые 6 тыс. км.",
          ar = "افحص السجل والمنظار لسيارات K5 المستوردة (GDI الأمريكية أو LPI الكورية) وبدّل الزيت كل 6,000 كم.",
          en = "Run history/mileage & cylinder borescope checks on imported GDI/LPI K5s and shorten oil intervals to 6,000 km.",
        ),
      ),
    )

    "sportage" in md || "sorento" in md || "telluride" in md || "mohave" in md || "seltos" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Sportage / Sorento / Seltos: 2.0 G4KD/G4NA-da silindr cızılmaları ('zadiry'), 2.4 G4KJ-də şatun yastığı, Sorento 2.2 CRDi-də isə EGR/DPF və 8DCT/6AT temperaturu; AWD şlis paslanması!",
          tr = "Sportage / Sorento / Seltos: 2.0 motorda silindir çizilmesi, 2.4'te yatak sarma; Sorento/Sportage AWD freze sıyırması ve Seltos CVT/DCT ısınması.",
          ru = "Sportage / Sorento / Seltos: задиры на 2.0 (G4KD/G4NA), вкладыши на 2.4, срыв шлицов раздатки AWD (машина становится переднеприводной!), на Seltos 1.6/2.0 — CVT/7DCT.",
          ar = "سبورتاج / سورينتو / سيلتوس: خشونة سلندرات 2.0L، سبائك 2.4L، صدأ وتفويت أسنان الدبل AWD، وحرارة قير CVT/DCT في سيلتوس.",
          en = "2.0L bore scoring & 2.4L rod bearings; AWD transfer spline rust stripping (turns AWD into FWD-only); Seltos CVT/7DCT wear.",
        ),
        note(
          az = "Telluride / Sorento 3.8/3.5 V6: Yağ filtr korpusunun plastik hissəsindən sızma və arxa özünü-tənzimləyən (Nivomat) amortizatorların tez boşalması.",
          tr = "Telluride / Sorento V6: Arka kendini dengeleyen amortisör patlaması ve yağ kütüğü contası sızıntısı.",
          ru = "Telluride / Mohave: течь корпуса масляного фильтра (V6) и износ задних самовыравнивающихся амортизаторов; на Mohave 3.0 V6 дизель — свечи накала и пневма.",
          ar = "تيلورايد / موهافي: تسرب قاعدة فلتر الزيت في V6 وتلف المساعدات الخلفية ذاتية التوازن.",
          en = "Telluride/V6: rear self-leveling shock leaks, plastic oil filter housing seepage, and Mohave diesel glow-plug module wear.",
        ),
      ),
      checks = listOf(
        note(
          az = "AWD tam ötürücülü Sportage/Sorento-da qalxış zamanı arxa təkərlərin qoşulduğunu test edin və şlislərə suya davamlı sürtkü vurun; dizeldə 2.2 CRDi sep/injektorları yoxladın.",
          tr = "AWD sisteminin arka tekerleklere güç iletip iletmediğini lifte kaldırıp test edin ve şaft frezesini yağlatın.",
          ru = "На подъемнике проверьте работу заднего привода AWD и смажьте шлицы раздатки; масло в КПП меняйте каждые 50 тыс. км.",
          ar = "اختبر عمل الدفع الرباعي الخلفي على الرافعة وشحّم أسنان الدبل كل 60 ألف كم وبدّل زيت القير كل 50 ألف كم.",
          en = "Verify rear-axle AWD engagement on a lift (spline check), grease transfer splines every 60k km, and inspect cylinder walls on 2.0L.",
        ),
      ),
    )

    "rio" in md || "cerato" in md || "forte" in md || "ceed" in md || "k3" in md || "picanto" in md || "soul" in md || "stonic" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Rio / Cerato / Ceed / Soul (1.4/1.6 G4FA/G4FC/G4FG): Katalizatorun ovulub mühərrikə dolması (ən yayılmış ağır risk!), sükan reykasında səs və 1.6 GDI/MPI yağ azalması.",
          tr = "Rio / Cerato / Ceed / Soul: Katalizör dağılması kaynaklı motor hasarı, direksiyon kutusu boşluğu ve kapı içi kablo kopması.",
          ru = "Rio / Cerato / Ceed / Soul (1.4/1.6): разрушение сотов катализатора к 80–110 тыс. км -> задиры цилиндров! Также стук рулевой рейки и износ втулки ЭУР.",
          ar = "ريو / سيراتو / سول (1.4/1.6): تفتت دبة التلوث ودخول غبارها للمكينة، وطقطقة دودة/جلدة الدركسيون.",
          en = "1.4/1.6 Gamma: catalytic converter disintegration drawing ceramic dust into cylinders! Plus steering rack rattle & MDPS coupler wear.",
        ),
        if ("ceed" in md || "cerato" in md || "soul" in md) note(
          az = "Ceed / Soul 1.6 GDI/T-GDI (7DCT): Soyutma mayesi termostatı sızması, cüt mufta titrəməsi və ön qabaq şassi stabilizatorları.",
          tr = "Ceed / Soul 7DCT: Çift kavrama titremesi, bobin arızaları ve ön takım Z-rot aşınması.",
          ru = "На версиях 1.6T / GDI с 7DCT — износ сцепления в пробках и нагар на впускных клапанах.",
          ar = "في فئات 1.6T / GDI مع قير 7DCT: اهتزاز الكلتش في الزحام وتراكم الكربون على البلوف.",
          en = "1.6T/GDI + 7DCT: intake valve carbon, coil pack misfires, and dual-clutch shudder in heavy traffic.",
        ) else note(
          az = "Picanto / Rio: Generator qayışının səs salması, arxa qapı kilit aktüatoru və 4AT/6AT qutunun yağ gecikməsində zərbə vurması.",
          tr = "Picanto / Rio: Şarj kayışı sesi, 4AT/6AT şanzıman yağı gecikince vuruntu ve ön amortisör takozu.",
          ru = "На Picanto/Rio — пробой передних стоек на ямах, течь сальника АКПП и быстрое загрязнение дросселя.",
          ar = "في بيكانتو / ريو: ضعف المساعدات الأمامية في الحفر، وتسرب صوفة القير واتساخ بوابة الهواء.",
          en = "Front strut mount knocks on rough roads, throttle-body carbon fouling, and ATF shift bump when fluid is aged.",
        ),
      ),
      checks = listOf(
        note(
          az = "70.000 km sonrası katalizatoru endoskopla yoxladın; şüşə qızdırıcısı və soyutma radiatoru arasını hər yaz yuyun.",
          tr = "70.000 km sonrası katalizörü kontrol ettirin, direksiyon tıkırtısı varsa kaplin burcunu değiştirin.",
          ru = "Осмотрите катализатор эндоскопом после 70–80 тыс. км; меняйте масло АКПП каждые 50 тыс. км и чистите дроссель.",
          ar = "افحص دبة التلوث بالمنظار بعد 70 ألف كم وبدّل زيت القير كل 50 ألف كم.",
          en = "Borescope the catalytic converter after 70k km, replace worn MDPS couplers proactively, and refresh ATF every 50k km.",
        ),
      ),
    )

    "ev3" in md || "ev5" in md || "ev6" in md || "ev9" in md || "niro" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Kia EV6 / EV9 / Niro EV: ICCU yüksək/12V şarj modulunun nasazlığı (12V akkumulyatorun qəfil ölməsi və hərəkət limitlənməsi), Niro Hybrid-də isə qaz/hidravlik mufta mayesi sızması.",
          tr = "Kia EV6 / EV9: ICCU şarj ünitesi kaynaklı 12V akü boşalması ve güç kesintisi geri çağırması; Niro Hibrit'te hidrolik kavrama aktüatörü kaçağı.",
          ru = "EV6 / EV9: отказ блока ICCU (разряд 12В АКБ и потеря тяги — критическая отзывная); Niro Hybrid — течь актуатора сцепления.",
          ar = "كيا EV6 / EV9: عطل وحدة ICCU المسبب لتفريغ بطارية 12V وفقدان القوة؛ وفي نيرو هجين تسرب زيت مشغّل الكلتش الهيدروليكي.",
          en = "EV6/EV9 ICCU 12V charging failure recall; Niro Hybrid hydraulic clutch-actuator fluid leak & exhaust heat exchanger leak.",
        ),
      ),
      checks = listOf(
        note(
          az = "ICCU proqram yeniləməsini yoxladın; Niro Hybrid-də hidravlik aktüatorun yağ səviyyəsini və qutu yağını hər 40 min km-də nəzarətdə saxlayın.",
          tr = "ICCU güncellemesini teyit edin; EV'lerde redüktör yağını 40.000 km'de, Niro'da kavrama hidroliğini kontrol ettirin.",
          ru = "Проверьте выполнение сервисной кампании ICCU и меняйте масло в редукторе электромотора к 40–50 тыс. км.",
          ar = "تأكد من تحديث وحدة ICCU في الوكالة وافحص سائل مشغّل الكلتش في نيرو وزيت الجيربوكس الكهربائي كل 50 ألف كم.",
          en = "Confirm ICCU recall update, service EV gear-reduction oil at 40k–50k km, and inspect Niro hydraulic actuator fluid.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Carnival / Stinger / Carens / Bongo: Carnival 3.3/3.5 V6 yağ sərfiyyatı və elektrik sürgülü qapı trosları; Stinger 3.3T turbo yağ borusu; Bongo 2.5 CRDi DPF/injektor.",
          tr = "Carnival / Stinger / Bongo: Elektrikli sürgülü kapı halatı, Stinger 3.3T yağ besleme hattı ve Bongo dizelde DPF/enjektör hassasiyeti.",
          ru = "Carnival / Stinger / Bongo: тросы сдвижных дверей (Carnival), трубка подачи масла турбин (Stinger 3.3T), топливная аппаратура Bongo CRDi.",
          ar = "كارنيفال / ستينجر / بونجو: تلف سلك الباب السحاب الكهربائي (كارنيفال)، أنبوب زيت التيربو (ستينجر 3.3T)، وبخاخات الديزل.",
          en = "Carnival sliding-door cables & 3.5L carbon; Stinger 3.3T turbo oil feed line; Bongo diesel injectors & DPF clogging.",
        ),
      ),
      checks = listOf(
        note(
          az = "Elektrik sürgülü qapı relslərini təmiz saxlayın; Stinger 3.3T-də turbo yağ borusunun yenilənməsini yoxlayın.",
          tr = "Sürgülü kapı kızaklarını yağlayın; Stinger 3.3T'de turbo yağ hattı geri çağırmasını kontrol edin.",
          ru = "Очищайте полозья сдвижных дверей (Carnival); на Stinger 3.3T проверьте замену маслоподающей трубки турбины.",
          ar = "نظف مجاري الأبواب السحابة وتأكد من تحديث أنبوب زيت التيربو في ستينجر.",
          en = "Keep power sliding-door tracks clean and verify turbo oil feed line recall on 3.3T models.",
        ),
      ),
    )
  }

  private fun genesisInsight(md: String, year: Int): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Genesis G70 / G80 / GV70 / GV80: 3.3T V6 sol turbo yağ xətti sızması (yanğın riskinə görə geri çağırış!), GV70/GV80 arxa elektron diferensial uğultusu və 2.5T/3.5T yanacaq injektoru.",
        tr = "Genesis G70 / G80 / GV70 / GV80: 3.3T V6 turbo yağ besleme borusu sızıntısı (geri çağırma), GV70/GV80 arka diferansiyel sesi.",
        ru = "Genesis (G70/G80/GV70/GV80): течь трубки масла левой турбины на 3.3T (отзывная), гул заднего дифференциала (GV70/GV80) и форсунки 2.5T/3.5T.",
        ar = "جينيسيس: تهريب أنبوب زيت التيربو الأيسر في محركات 3.3T (استدعاء)، وصوت الدفرنس الخلفي في GV70/GV80.",
        en = "3.3T V6 left-turbo oil feed line leak recall, GV70/GV80 rear LSD differential hum, and 2.5T/3.5T GDI injector wear.",
      ),
    ),
    checks = listOf(
      note(
        az = "3.3T modellərdə turbo yağ borusu yeniləməsini yoxladın; arxa diferensial yağını ilk 40 min km-də dəyişdirin.",
        tr = "3.3T turbo yağ hattı yenilemesini ve arka diferansiyel yağını erken (40.000 km) kontrol ettirin.",
        ru = "Проверьте выполнение отзыва по трубке турбины (3.3T) и смените масло в заднем дифференциале к 40 тыс. км.",
        ar = "تأكد من استدعاء أنبوب زيت التيربو لمحرك 3.3T وبدّل زيت الدفرنس الخلفي كل 40 ألف كم.",
        en = "Verify turbo oil-line recall on 3.3T and change rear differential fluid early at 40,000 km.",
      ),
    ),
  )

  private fun nissanInsight(md: String, year: Int, fuel: FuelType, transmission: TransmissionType): ModelAdvisoryInsight = when {
    "patrol" in md || "armada" in md || "navara" in md || "xterra" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Patrol / Armada (VK56VD 5.6 V8): İki sep/zəncirin uzanması, yüksək təzyiqli yanacaq nasosu (TNVD), katalizatorların dağılıb mühərriki sıradan çıxarması və HBMC hidravlik asqı sızmaları.",
          tr = "Patrol / Armada (5.6 V8 VK56VD): Eksantrik zinciri uzaması, yüksek basınç yakıt pompası, katalizör dağılması ve HBMC süspansiyon sızıntıları.",
          ru = "Patrol Y62 / Armada (VK56VD): растяжение цепей ГРМ, износ ТНВД, осыпание катализаторов в цилиндры и течи гидроподвески HBMC.",
          ar = "باترول Y62 / أرمادا (5.6 V8): ارتخاء جنزير الصدر، ضعف طرمبة البنزين عالية الضغط، تفتت دبات التلوث، وتهريب نظام الهيدروليك HBMC.",
          en = "Patrol/Armada 5.6L VK56VD: timing chain stretch, HPFP wear, catalytic converter breakup into cylinders, and HBMC leaks.",
        ),
      ),
      checks = listOf(
        note(
          az = "VK56VD-də katalizatorları 100.000 km-dən sonra yoxladın, yağı 6.000 km-də dəyişin və 7AT qutu yağını 50.000 km-də yeniləyin.",
          tr = "5.6 V8'de katalizör durumunu 100.000 km'de kontrol ettirin; 7 ileri şanzıman ve diferansiyel yağlarını yenileyin.",
          ru = "Контролируйте состояние катализаторов с пробегом 100+ тыс. км, меняйте масло 5W-30/5W-40 раз в 6–7 тыс. км и следите за чистотой радиаторов.",
          ar = "افحص دبات التلوث بعد 100 ألف كم، وبدّل الزيت كل 6–7 آلاف كم مع تنظيف الرديترات باستمرار.",
          en = "Inspect catalytic converters above 100k km, use 6k–7k km oil intervals, and keep cooling radiators clean.",
        ),
      ),
    )

    "leaf" in md || "ariya" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Nissan Leaf (24 / 30 kWh 2011–2017): Aktiv maye soyutması olmadığı üçün isti iqlimdə akkumulyator tutumunun (SOH) sürətlə düşməsi; ön amortizator dayaq yuvalarının paslanması.",
          tr = "Nissan Leaf (24/30 kWh): Sıvı batarya soğutması olmadığı için sıcak iklimde hızlı batarya kapasite (SOH) kaybı ve ön kule paslanması.",
          ru = "Nissan Leaf (24/30 кВт·ч): быстрая деградация ВВБ (SOH) в жару из-за отсутствия жидкостного охлаждения, коррозия опорных стаканов стоек.",
          ar = "نيسان ليف (24/30 كيلوواط): تراجع صحة البطارية السريع في الجو الحار لعدم وجود تبريد سائل للبطارية، وصدأ قواعد المساعدات.",
          en = "Leaf 24/30 kWh: accelerated battery SOH degradation in hot climates (air-cooled pack) and front strut-tower cap rust.",
        ),
      ),
      checks = listOf(
        note(
          az = "LeafSpy proqramı ilə SOH və hüceyrə fərqini yoxlayın; tez şarjı (CHAdeMO) yay istisində məhdudlaşdırın və reduktor yağını 40.000 km-də dəyişin.",
          tr = "LeafSpy ile hücre dengesini ölçün; yaz sıcağında art arda hızlı şarjdan kaçının ve redüktör yağını değiştirin.",
          ru = "Проверяйте SOH батареи через LeafSpy, не злоупотребляйте CHAdeMO в жару и меняйте масло в редукторе каждые 40 тыс. км.",
          ar = "افحص حالة البطارية (SOH) وتجنب الشحن السريع المتكرر وقت الحر الشديد مع تبديل زيت المخفض كل 40 ألف كم.",
          en = "Check SOH cell balance via LeafSpy, minimize back-to-back DC fast charges in heat, and change reducer fluid every 40k km.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Altima / Sentra / Qashqai / X-Trail / Murano / Sunny: JATCO CVT (JF011E/JF015E/JF016E) variatorda istilənmə, qayış/konus yeyilməsi və zərbələr — Nissan modellərinin #1 riskidir.",
          tr = "Altima / Sentra / Qashqai / X-Trail / Sunny: JATCO CVT şanzımanda aşırı ısınma, solenoid/basınç hatası ve kayış aşınması (#1 kronik risk).",
          ru = "Altima / Sentra / Qashqai / X-Trail / Murano: главный риск — вариатор JATCO CVT (JF011E/15E/16E): износ редукционного клапана насоса, конусов и ремня без замены масла раз в 35–40 тыс. км.",
          ar = "ألتيما / سنترا / قشقاي / إكس تريل: الخطر الرئيسي هو قير الجاتكو CVT بسبب ارتفاع الحرارة وتلف الصمامات والجنزير عند إهمال الزيت.",
          en = "JATCO CVT (JF011E/JF015E/JF016E) is the #1 risk: pump pressure valve wear, overheating, and belt scoring when NS-2/NS-3 service exceeds 40k km.",
        ),
        if ("qashqai" in md || "juke" in md) note(
          az = "Qashqai/Juke 1.2 DIG-T (HRA2DDT): Yüksək yağ azalması, soyuqda sep uzanması; 2.0 MR20DE-də isə silindr başlığı incə divarı (şamı güclə sıxanda çatlayır!).",
          tr = "Qashqai/Juke 1.2 DIG-T: Yüksek yağ yakma ve zincir uzaması; 2.0 MR20'de buji sıkarken silindir kapağı çatlama hassasiyeti.",
          ru = "Qashqai/Juke 1.2 DIG-T: повышенный масложор и растяжение цепи; на 2.0 MR20DE — нежная резьба свечных колодцев (риск трещины ГБЦ при перетяжке).",
          ar = "قشقاي/جوك 1.2 تيربو: استهلاك زيت مرتفع وارتخاء الجنزير، وحساسية رأس المكينة عند ربط البواجي في 2.0 MR20.",
          en = "1.2 DIG-T high oil consumption & timing chain stretch; 2.0L MR20DE thin spark-plug threads (crack risk if over-torqued!).",
        ) else note(
          az = "Ön şassi şar dayaqları/alt qol oynaqları, təkər podşipnikləri və V6 3.5L VQ35DE-də yağ radiatoru sızması/katalizator.",
          tr = "Ön alt salıncak burçları, teker bilyası uğultusu ve 3.5 V6'da yağ soğutucu conta sızıntısı.",
          ru = "Быстрый износ ступичных подшипников/сайлентблоков и течь поддона/маслоохладителя; на Tiida/Sunny — слабая моторная печка.",
          ar = "تآكل رمان الفلنجات وجلد المقصات الأمامية وتسربات مبرد الزيت في فئات 3.5 V6.",
          en = "Front hub wheel bearings, lower control-arm bushings, and oil cooler O-ring leaks on V6 models.",
        ),
      ),
      checks = listOf(
        note(
          az = "Hər 35–40 min km-də CVT yağını (NS-2 / NS-3), kağız nazik filtrini və soyutma radiatorunu təmizlədin; şamları (sveça) yalnız dinamometrik açarla dəyişdirin.",
          tr = "35–40 bin km'de CVT yağı + soğutucu filtresini mutlaka değiştirin; Qashqai/X-Trail bujilerini tork anahtarıyla sıktırın.",
          ru = "Меняйте масло CVT с двумя фильтрами каждые 35–40 тыс. км и мойте радиаторы; свечи на MR20 крутите строго динамометрическим ключом!",
          ar = "بدّل زيت قير CVT مع الفلاتر كل 35–40 ألف كم ونظف الرديترات، واربط البواجي بمفتاح العزم بدقة.",
          en = "Service Nissan NS-2/NS-3 CVT fluid & both filters every 35k–40k km, and always torque spark plugs to spec.",
        ),
      ),
    )
  }

  private fun infinitiInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = if ("q50" in md || "q60" in md)
          "Infiniti Q50/Q60 3.0T (VR30DDTT): 2016–2018-ci illərdə turbin kipləşdirici sızması (turbo aşınması) və gövdəyə antifriz qarışmayan əlavə su nasosu/kəmər sürüşməsi; 2.0T (Mercedes M274) zəncir."
        else
          "Infiniti FX/QX70/QX50/QX80: VQ35/VQ37 kağız qalereya araqatının yağ təzyiqini salması (P0011/P0021 xətası!), QX60 JATCO CVT qızması və QX80 HBMC/katalizator riski.",
        tr = if ("q50" in md || "q60" in md)
          "Q50/Q60 3.0T VR30: Erken modellerde turbo yağ kaçağı, V-kayışı hiza kayması; 2.0T'de M274 zincir ve termostat."
        else
          "FX/QX70/QX80 (VQ35/VQ37): Arka yağ galerisi contası patlaması sonucu yağ basıncı düşmesi; QX60'ta CVT şanzıman.",
        ru = if ("q50" in md || "q60" in md)
          "Q50/Q60 3.0T (VR30): ранний износ турбин и перекос приводного ремня; на 2.0T — мотор Mercedes M274 (муфты/термостат)."
        else
          "FX/QX50/QX70 (VQ35/VQ37): выдавливание бумажных прокладок маслоканалов (падение давления масла!); на QX60 — вариатор CVT; на QX80 — катализаторы и цепи VK56.",
        ar = "إنفينيتي: تسرب تيربو 3.0T VR30 (2016–2018)، وتآكل وجيه مجاري الزيت الورقية في محركات VQ35/VQ37 مسببة ضعف ضغط الزيت؛ وقير CVT في QX60.",
        en = "Q50/Q60 3.0T early turbo seal & serpentine-belt alignment issues; VQ35/VQ37 paper rear gallery gasket blowout (low oil pressure); QX60 CVT wear.",
      ),
    ),
    checks = listOf(
      note(
        az = "VQ mühərriklərdə metal yağ qalereyası araqatı qoyulduğunu yoxladın; VR30 3.0T-də yağı 5.000 km-də yeniləyin və soyutmanı yüksək saxlayın.",
        tr = "VQ motorlarda metal yağ galerisi contası yükseltmesini ve QX60'ta 35–40 bin km CVT bakımını ihmal etmeyin.",
        ru = "На VQ35HR/VQ37 замените бумажные прокладки маслоканалов на усиленные металлические; на VR30 меняйте масло раз в 5–6 тыс. км.",
        ar = "استبدل وجيه مجاري الزيت الورقية بالمعدنية في VQ، وبدّل زيت 3.0T كل 5–6 آلاف كم وزيت CVT كل 40 ألف كم.",
        en = "Upgrade paper oil-gallery gaskets on VQ35HR/VQ37 to metal EPS gaskets; run 5k–6k km oil intervals on 3.0T.",
      ),
    ),
  )

  private fun hondaAcuraInsight(mk: String, md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if ("civic" in md || "accord" in md || "cr-v" in md || "hr-v" in md || "integra" in md) note(
        az = "1.5T Earth Dreams (2016+): Soyuqda qısa sürüşlərdə mühərrik yağına benzin qarışması ('oil dilution'), 100k km sonrası silindr başlığı araqatının yanması və forsunka xətaları.",
        tr = "1.5T Earth Dreams (Civic/CR-V/Accord): Kısa mesafe soğuk kullanımda yağa yakıt karışması, yüksek km'de kapak contası ve Civic X'te klima kondansatörü kaçağı.",
        ru = "1.5T Earth Dreams: разжижение масла бензином зимой, риск пробоя прокладки ГБЦ после 120 тыс. км и течь радиатора кондиционера на Civic X.",
        ar = "محرك 1.5 تيربو: اختلاط البنزين بالزيت في المشاوير القصيرة، وتآكل وجه الرأس بعد 120 ألف كم، وتسرب رديتر المكيف في سيفيك X.",
        en = "1.5L Turbo Earth Dreams (2016+): fuel-in-oil dilution in cold short trips, head-gasket seepage at high miles, and Civic A/C condenser leaks.",
      ) else note(
        az = "3.5 V6 (Pilot / Odyssey / MDX / TLX / Accord V6): VCM silindr söndürmə sisteminə görə yağ yanması/şam çirklənməsi və 2015–2020 J35Y şatun yastığı geri çağırışı!",
        tr = "3.5 V6 (Pilot/MDX/TLX): VCM silindir kapama kaynaklı yağ yakma ve 2015–2020 J35 motorlarda krank/kol yatağı geri çağırması.",
        ru = "3.5 V6 (Pilot / MDX / TLX): закоксовка колец из-за системы отключения цилиндров VCM и отзывная кампания по вкладышам коленвала (2015–2020).",
        ar = "محرك 3.5 V6 (بايلوت/MDX/TLX): استهلاك الزيت بسبب نظام VCM واستدعاء لسبائك العمود في موديلات 2015–2020.",
        en = "3.5L V6 J35 (Pilot/MDX/TLX): VCM cylinder-deactivation piston ring fouling and 2015–2020 connecting-rod bearing recall.",
      ),
      note(
        az = "2.4 i-VTEC (K24): Soyuq işəsalmada VTC faza tənzimləyicisinin cırıldaması; HR-V/Fit/Civic CVT qutusunda təzyiq həddi xətası və kondisioner kompressorunun muftası.",
        tr = "2.4 K24'te soğuk çalıştırmada VTC dişlisi sesi; Honda CVT şanzımanda 40.000 km'de HCF-2 yağı gereksinimi ve klima kavraması.",
        ru = "На 2.4 K24 — треск муфты VTC по утрам; на вариаторах HR-V/Civic — жесткая привязка к оригиналу HCF-2 каждые 40 тыс. км.",
        ar = "صوت ترس VTC الصباحي في محرك 2.4، وحساسية قير CVT للزيت الأصلي HCF-2 كل 40 ألف كم.",
        en = "K24 cold-start VTC actuator rattle, A/C compressor clutch wear, and strict HCF-2 CVT fluid intervals.",
      ),
    ),
    checks = listOf(
      note(
        az = "CVT-də yalnız orijinal Honda HCF-2 mayesini hər 40 min km-də dəyişin; 1.5T modellərdə yağı 6–7 min km-də dəyişib iyləyin (benzin qoxusu olmamalıdır).",
        tr = "Sadece orijinal Honda HCF-2 / DW-1 kullanın; 1.5T'de yağ seviyesini kontrol edin ve erken değişim yapın.",
        ru = "В вариатор — только Honda HCF-2 каждые 40 тыс. км; на 1.5T меняйте масло раз в 6–7 тыс. км и следите за уровнем антифриза.",
        ar = "استخدم زيت Honda HCF-2 الأصلي للقير كل 40 ألف كم وبدّل زيت محرك 1.5T كل 6–7 آلاف كم.",
        en = "Strictly use Honda HCF-2/DW-1 fluids every 40k km; smell/check oil on 1.5T and change every 6k–7k km.",
      ),
    ),
  )

  private fun mazdaInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if (fuel == FuelType.DIESEL) note(
        az = "Mazda 2.2 Skyactiv-D (Dizel): İnjektor mis halqalarının yanması -> qatı hisin karter yağ süzgəcini tutması və turbinin/yağ nasosunun sıradan çıxması (#1 kritik risk!).",
        tr = "2.2 Skyactiv-D (Dizel): Enjektör bakır pullarının yanmasıyla karter süzgecinin kurumla tıkanması ve turbo/eksantrik aşınması (kritik!).",
        ru = "2.2 Skyactiv-D (Дизель): прогар медных шайб форсунок -> масло превращается в гудрон, забивает сетку насоса и убивает турбину/распредвал! Плюс частые прожиги DPF.",
        ar = "ديزل 2.2 Skyactiv-D: احتراق الواجهات النحاسية للبخاخات يلوث الزيت ويسد مصفاة الطرمبة مما يتلف التيربو والعمود، مع مشاكل DPF.",
        en = "2.2L Skyactiv-D Diesel (CRITICAL): injector copper seal blow-by sludges the oil pickup screen, starving turbos & cams; DPF dilution.",
      ) else if ("cx-9" in md || "cx-5" in md || "mazda6" in md) note(
        az = "2.5 Skyactiv-G Turbo (2016–2021): Silindr başlığında ekzos kollektoru ətrafında çat (antifriz sızması) və klapan salniklərindən yağ yemə; 2.5 atmosferikdə isə ön qapaq tərləməsi.",
        tr = "2.5 Turbo (2016–2021): Silindir kapağı egzoz portu çatlağı (antifriz kaçağı) ve supap contası yağ tüketimi; atmosferiklerde ön kapak terlemesi.",
        ru = "2.5 Skyactiv-G Turbo (2016–2021): трещина ГБЦ у выпускного коллектора (течь антифриза) и колпачки; на 2.0/2.5 — потение передней крышки и натяжитель ремня.",
        ar = "محرك 2.5 تيربو (2016–2021): تشقق رأس المكينة قرب العادم (تهريب ماء) واستهلاك الزيت؛ وفي العادي تهريب غطاء التايمنج والشداد.",
        en = "2.5L Skyactiv-G Turbo (2016–2021): exhaust manifold cylinder-head crack (coolant leak) & valve stem seals; belt tensioner/timing cover seepage.",
      ) else note(
        az = "Mazda3 / CX-3 / CX-30: Elektrik qatlanan yan güzgü dişlilərinin qırılması, ön amortizator dayaq səsləri və düz püskürtmədə klapanların kurumlanması.",
        tr = "Mazda3 / CX-30: Katlanır yan ayna dişlisi arızası, ön amortisör takozu sesi ve direct-injection kurum birikimi.",
        ru = "Mazda3 / CX-3 / CX-30: поломка шестерни складывания зеркал, износ гидронатяжителя приводного ремня и передних сайлентблоков.",
        ar = "مازدا 3 / CX-30: تلف ترس طي المرايا الجانبية، شداد السير، وجلد المقصات الأمامية.",
        en = "Power-folding mirror actuator stripping, hydraulic belt tensioner leak, and direct-injection valve carbon.",
      ),
    ),
    checks = listOf(
      note(
        az = if (fuel == FuelType.DIESEL)
          "Dizel Mazda-da dərhal injektor mis şaybalarını yeniləyin və karter süzgəcini açdırıb yudurdun!"
        else
          "Skyactiv-Drive avtomat yağını hər 55–60 min km-də yeniləyin; 2.5T modellərdə antifriz səviyyəsini həftəlik izləyin.",
        tr = "Otomatik şanzıman yağını 60.000 km'de yenileyin; 2.2 dizelde karter süzgeci ve enjektör pullarını mutlaka değiştirin.",
        ru = "На 2.2 дизеле срочно проверьте/замените шайбы форсунок и очистите маслоприёмник! На бензине меняйте масло АКПП раз в 50–60 тыс. км.",
        ar = "في ديزل 2.2 بدّل واجهات البخاخات ونظف شخال الزيت فوراً؛ وفي البنزين بدّل زيت القير كل 50–60 ألف كم.",
        en = "Diesel: replace injector seals & clean oil pickup screen urgently! Petrol: refresh ATF every 50k–60k km and watch coolant on 2.5T.",
      ),
    ),
  )

  private fun subaruInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Subaru Boxer (EJ20/EJ25 / FB20/FB25 / FA24): Yağ yemə, val yatağı/klapan qapağı tərləməsi (FB), köhnə 2.5 EJ-lərdə silindr araqatının yanması və Lineartronic CVT hidrobloku/solenoidləri.",
        tr = "Subaru Boxer: FB motorlarda yağ eksiltme ve üst kapak terlemesi, eski EJ25'te conta yakma, CVT şanzımanda selenoid valf gövdesi arızası.",
        ru = "Subaru (EJ/FB/FA): угар масла на FB20/FB25 и течь постелей распредвалов, пробой прокладок ГБЦ (EJ25), износ соленоидов гидроблока Lineartronic CVT (TR580/TR690).",
        ar = "سوبارو (بوكسر): نقص الزيت وتسرب وجيه غطاء الصمامات، تلف وجه الرأس في EJ25 القديم، وأعطال بودي بلف قير Lineartronic CVT.",
        en = "Boxer engines: FB20/FB25 oil consumption & cam-carrier seepage; older EJ25 head-gasket leaks; Lineartronic TR580/TR690 CVT valve-body solenoids.",
      ),
    ),
    checks = listOf(
      note(
        az = "Yağ səviyyəsini hər 1.000–2.000 km-də yoxlayın; simmetrik AWD səbəbindən bütün 4 təkərin diametri/naxışı eyni olmalıdır, CVT yağını isə 40 min km-də yeniləyin.",
        tr = "Yağ seviyesini sık kontrol edin, AWD için 4 lastiği aynı aşınmada tutun ve CVT yağını 40.000 km'de değiştirin.",
        ru = "Регулярно проверяйте уровень масла, ставьте 4 одинаковые шины (берегите AWD) и меняйте масло в CVT/дифференциалах каждые 40 тыс. км.",
        ar = "راقب مستوى الزيت باستمرار، حافظ على 4 إطارات متطابقة لحماية الدبل، وبدّل زيت CVT والدفرنسات كل 40 ألف كم.",
        en = "Check boxer oil level regularly, keep all 4 tires matched in tread depth for Symmetrical AWD, and service CVT/diffs every 40k km.",
      ),
    ),
  )

  private fun mitsubishiInsight(md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = if ("pajero" in md || "l200" in md)
          "Pajero / Pajero Sport / L200: 3.2 Di-D / 2.5 Di-D-də yanacaq çəninin daxildən paslanıb TNVD/injektorları tutması, Super Select razdatka datçikləri və 3.8 V6 6G75 giriş kollektoru vintlərinin qırılması (3.0/3.8 şatun riski!)."
        else
          "Outlander / ASX / Lancer / Eclipse Cross: Yayda JATCO CVT qutusunun qızması (qoruyucu rejimə düşməsi), 2.0/2.4 4B11/4B12 egzoz araqatı/katalizator və arxa əyləc supportunun tutulması.",
        tr = if ("pajero" in md || "l200" in md)
          "Pajero / L200: Yakıt deposu içi pasının pompayı tıkaması, 3.8 V6 emme klape vidalarının kopması ve Super Select şalter arızası."
        else
          "Outlander / ASX / Lancer: JATCO CVT'nin yaz sıcağında aşırı ısınması, arka kaliper pim sıkışması ve egzoz flanşı korozyonu.",
        ru = if ("pajero" in md || "l200" in md)
          "Pajero / L200: ржавчина заливной горловины и бака 3.2 Di-D (убивает ТНВД!), датчики раздатки Super Select, закисание развальных болтов и винты впуска на 3.8 V6."
        else
          "Outlander / ASX / Lancer: перегрев вариатора CVT на трассе/в жару (нужен доп. радиатор!), быстрый износ колец/заслонки и закисание задних суппортов.",
        ar = "ميتسوبيشي: ارتفاع حرارة قير CVT في أوتلاندر/ASX صيفاً، صدأ تانكي الديزل في باجيرو 3.2 وإتلاف البخاخات، وتصلب مسامير الميزان والكاليبرات.",
        en = "Outlander/ASX JATCO CVT overheating on highway grades; Pajero/L200 fuel-tank internal rust clogging HPFP & 3.8 V6 intake screws; rear caliper seizure.",
      ),
    ),
    checks = listOf(
      note(
        az = if ("pajero" in md || "l200" in md)
          "Pajero-da razval boltlarını hər il yağladın ki kəsilməsin, 3.2 Di-D-də yanacaq doldurma borusunun paslanmadığını yoxlayın."
        else
          "Outlander/ASX-də CVT soyutma radiatoru təkər arkası palçıqdan tutulur — mütləq yudurdun və 40 min km-də NS-3/J4 yağ dəyişin.",
        tr = "Outlander/ASX'te sol çamurluk içi CVT soğutucusunu temizleyin; Pajero'da rot/kamber cıvatalarını gresleyin.",
        ru = "На Outlander/ASX промойте радиатор CVT за левым подкрылком; на Pajero смажьте развальные болты и проверьте горловину бака.",
        ar = "نظف مبرد قير CVT خلف الرفرف الأيسر في أوتلاندر، وشحّم مسامير الميزان في باجيرو.",
        en = "Clean the wheel-well CVT cooler on Outlander/ASX and flush J4/NS-3 every 40k km; anti-seize camber bolts on Pajero.",
      ),
    ),
  )

  private fun suzukiIsuzuInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = when {
          "grand vitara" in md -> "Grand Vitara 2.4 (J24B 2008–2010): Mühərrik blokunda mikro çat (antifriz sızması), sep gərgisi və ön körpü reduktoru salniki."
          "jimny" in md -> "Jimny: Ön təkərlərdə sürətlənmə zamanı 'Death Wobble' (şkvoren podşipnikləri/panyar qolu), razdatka zəncirinin dartılması."
          "isuzu" in mk -> "Isuzu D-Max / MU-X (1.9/3.0 Diesel): DPF/EGR hislənməsi, 1.9 RZ4E-də interkuler şlanqı və injektor təmiri."
          else -> "Vitara / Swift / SX4 / Terios: Boosterjet turbo aktuator səs-küyü, CVT/Aisin qutu yağı və asqı stabilizator rezinləri."
        },
        tr = when {
          "grand vitara" in md -> "Grand Vitara 2.4 (2008–2010): Motor bloğu kılcal çatlama riski ve ön diferansiyel keçesi sızıntısı."
          "jimny" in md -> "Jimny: Kingpin rulman boşluğundan gelen direksiyon sallanması (Death Wobble) ve arazi zinciri esnemesi."
          "isuzu" in mk -> "Isuzu D-Max / MU-X: DPF doluluğu, turbo hortumu çatlaması ve ön rotil aşınması."
          else -> "Vitara / Swift / SX4: 1.4 Boosterjet wastegate sesi, ön takım burçları ve şanzıman yağı bakımı."
        },
        ru = when {
          "grand vitara" in md -> "Grand Vitara 2.4 (2008–2010): риск трещины блока цилиндров (вытекает антифриз), сальник переднего редуктора и цепь ГРМ."
          "jimny" in md -> "Jimny: эффект «Шимми» (биение руля от износа шкворневых подшипников/сайлентблоков панары) и вытяжка цепи раздатки."
          "isuzu" in mk -> "Isuzu D-Max / MU-X: забивка EGR/DPF, трещины патрубков интеркулера и износ шаровых опор."
          else -> "Vitara / Swift / SX4 / Terios: нагар/дребезг калитки вестгейта 1.4 Boosterjet, слабые рулевые наконечники и втулки стабилизатора."
        },
        ar = "سوزوكي / إيسوزو / دايهاتسو: خطر شق سلندر غراند فيتارا 2.4 (2008–2010)، اهتزاز مقود جمني، وبخاخات/DPF في إيسوزو D-Max.",
        en = "Grand Vitara 2.4L (2008–2010) block crack risk; Jimny front kingpin shimmy ('death wobble'); Isuzu diesel EGR/DPF & Vitara Boosterjet wastegate rattle.",
      ),
    ),
    checks = listOf(
      note(
        az = "Tam ötürücülü reduktor yağını 40.000 km-də yeniləyin; Grand Vitara 2008–2010 alarkən blokun yan divarlarını antifriz izi üçün yoxladın.",
        tr = "Arazi ve diferansiyel yağlarını 40.000 km'de yenileyin; 2008–2010 Grand Vitara 2.4 alımında blok kontrolü yaptırın.",
        ru = "На 4x4 меняйте масло в мостах/раздатке каждые 40 тыс. км; на Jimny регулярно проверяйте люфт шкворневых подшипников.",
        ar = "بدّل زيوت الدبل والدفرنس كل 40 ألف كم وافحص صوف وبلوك المكينة دورياً.",
        en = "Service 4WD diff/transfer oils every 40k km; inspect Grand Vitara 2.4 block seams and Jimny kingpin bearings.",
      ),
    ),
  )
}
