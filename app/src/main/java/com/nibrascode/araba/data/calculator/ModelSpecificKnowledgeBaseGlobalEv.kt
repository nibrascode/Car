package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.data.calculator.ModelSpecificKnowledgeBase.note

/**
 * Deep, researched model & generation advisories for Chinese, EV, CIS (Lada/UAZ/GAZ),
 * regional (Khazar, IKCO, Saipa, Togg), and emerging Asian brands.
 */
object ModelSpecificKnowledgeBaseGlobalEv {

  fun lookup(
    mk: String,
    md: String,
    year: Int,
    fuel: FuelType,
    transmission: TransmissionType,
  ): ModelAdvisoryInsight? = when {
    "byd" in mk -> bydInsight(md, fuel)
    "chery" in mk || "exeed" in mk || "omoda" in mk || "jaecoo" in mk || "jetour" in mk -> cheryGroupInsight(mk, md)
    "geely" in mk || "lynk" in mk -> geelyGroupInsight(mk, md)
    "changan" in mk || "avatr" in mk -> changanGroupInsight(mk, md, fuel)
    "haval" in mk || "tank" in mk || "great wall" in mk -> gwmGroupInsight(mk, md)
    "zeekr" in mk || "li auto" in mk || "nio" in mk || "xpeng" in mk || "voyah" in mk || "seres" in mk || "aito" in mk ->
      premiumChineseEvInsight(mk, md, fuel)
    "hongqi" in mk || "mg" in mk || "gac" in mk || "leapmotor" in mk || "dongfeng" in mk || "baic" in mk || "jac" in mk || "foton" in mk ->
      otherChineseInsight(mk, md, fuel)
    "lada" in mk || "vaz" in mk -> ladaInsight(md, year, transmission)
    "uaz" in mk || "gaz" in mk || "moskvich" in mk || "zaz" in mk -> cisRegionalInsight(mk, md)
    "khazar" in mk || "ikco" in mk || "saipa" in mk -> iranAzInsight(mk, md)
    "togg" in mk || "vinfast" in mk -> newEvMakersInsight(mk, md)
    "kgm" in mk || "ssangyong" in mk -> kgmSsangyongInsight(md, fuel)
    "tata" in mk || "mahindra" in mk || "proton" in mk || "perodua" in mk -> southAsianInsight(mk, fuel)
    else -> null
  }

  private fun bydInsight(md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if (fuel == FuelType.PLUG_IN_HYBRID || "dm-i" in md || "chazor" in md || "destroyer" in md || "qin" in md || "song" in md) note(
        az = "BYD DM-i (Song Plus / Chazor / Destroyer 05 / Qin Plus): Yalnız elektrik rejimində sürdükdə 1.5L mühərrik yağında kondensat/benzin yığılması, reduktor yağının qaralması və 12V LFP batareya xətası.",
        tr = "BYD DM-i Hibrit: Sürekli EV modunda sürüldüğünde 1.5L motor yağında nem/yakıt seyrelmesi, şanzıman redüktör yağı ve 12V akü uyarısı.",
        ru = "BYD DM-i (Song Plus / Chazor / Destroyer): разжижение масла в 1.5-л ДВС при редком запуске, быстрое потемнение масла в редукторе EHS и просадки 12В батареи.",
        ar = "بي واي دي DM-i (سونغ بلس / تشازور / تشين): اختلاط الرطوبة والوقود بزيت محرك 1.5 عند القيادة الكهربائية المستمرة، وزيت مخفض الحركة EHS.",
        en = "BYD DM-i PHEV: 1.5L engine oil condensation/fuel dilution if driven mostly in EV mode, EHS eCVT gear oil darkening, and 12V aux battery glitches.",
      ) else note(
        az = "BYD EV (Atto 3 / Seal / Dolphin / Han / Seagull): Köməkçi 12V akkumulyatorun boşalması/reset, şarj portu qapaq aktüatoru və alt qoruyucunun (Blade batareya) zədə riski.",
        tr = "BYD EV (Atto 3 / Seal / Dolphin / Han): 12V yardımcı akü boşalması, şarj kapağı kilit aktüatörü ve süspansiyon gıcırtısı.",
        ru = "BYD EV (Atto 3 / Seal / Dolphin / Han): сбои 12В LFP-аккумулятора (не открывает авто), лючок зарядки зимой и быстрый износ сайлентблоков/шин.",
        ar = "بي واي دي الكهربائية: أعطال بطارية 12V، قفل باب الشحن، وتآكل جلد المقصات مع وزن بطارية Blade.",
        en = "BYD EV: 12V auxiliary reset issues, charge-port door latch wear in frost, and rear suspension bushing wear from curb weight.",
      ),
      note(
        az = "Şassi/kuzov: Ön alt qol rezinləri (salentblok), yüksək momentə görə şinlərin tez yeyilməsi və multimedia ekranının dil/proqram donmaları.",
        tr = "Ön takım burç aşınması, tork kaynaklı hızlı lastik yıpranması ve multimedya yazılım donmaları.",
        ru = "Слабые задние/передние сайлентблоки, отсутствие заводского антикора скрытых полостей и царапины глянцевого пластика.",
        ar = "استهلاك التواير السريع بسبب العزم العالي والحاجة لحماية أسفل الهيكل.",
        en = "Control-arm bushings under high EV torque, rapid tire shoulder wear, and infotainment/ADAS calibration quirks.",
      ),
    ),
    checks = listOf(
      note(
        az = "DM-i modellərdə ayda ən azı 1–2 dəfə HEV rejimində 20–30 km sürün, reduktor/EHS yağını ilk 20–40 min km-də dəyişdirin; Blade LFP batareyanı həftədə 1 dəfə 100% balanslayın.",
        tr = "DM-i'de ayda bir HEV modunda uzun sürüş yapın; EHS şanzıman yağını 30–40 bin km'de değiştirin; Blade LFP bataryayı haftada 1 kez %100 yapın.",
        ru = "На DM-i меняйте масло в редукторе/EHS первый раз на 20–30 тыс. км! Blade LFP батарею заряжайте до 100% раз в 1–2 недели для калибровки BMS.",
        ar = "في فئات DM-i شغّل محرك البنزين شهرياً لمسافة كافية وبدّل زيت مخفض EHS مبكراً (30–40 ألف كم) واشحن Blade LFP لـ 100% أسبوعياً.",
        en = "Change DM-i/EV reducer oil early (20k–40k km), run HEV engine periodically on PHEVs, and charge Blade LFP to 100% weekly for BMS calibration.",
      ),
    ),
  )

  private fun cheryGroupInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Chery / Exeed / Omoda / Jaecoo / Jetour (1.5T / 1.6T / 2.0T TGDI): GDI sistemində yanacaq keyfiyyətinə qarşı həssaslıq (95 benzin tələbi!), 30–40 min km-də şamların yanması və giriş klapanlarında kurum.",
        tr = "Chery / Omoda / Jaecoo / Jetour: 1.5T/1.6T/2.0T TGDI motorlarda 95 oktan yakıt hassasiyeti, 30.000 km buji yıpranması ve enjektör kurumu.",
        ru = "Chery / Exeed / Omoda / Jaecoo / Jetour (1.5T/1.6T/2.0T): строгие требования к 95 бензину (иначе детонация и пропуски), ранний износ свечей (30 тыс. км) и нагар на клапанах.",
        ar = "شيري / إكسيد / أومودا / جيتور: حساسية التيربو GDI لنوع البنزين (يتطلب 95)، وتلف البواجي كل 30 ألف كم وتراكم الكربون.",
        en = "1.5T/1.6T/2.0T Acteco TGDI: sensitivity to low-octane fuel (requires 95 RON), 30k–40k km spark plug wear, and GDI valve carbon.",
      ),
      note(
        az = "7-pilləli Getrag DCT / 025CHA CVT: Aşağı sürətdə tərpəniş gecikməsi, tıxacda titrəmə (proqram yenilənməsi tələb edir!), alt şassi/arxa qapı tikişlərində erkən paslanma və multimedia donmaları.",
        tr = "7DCT / CVT şanzımanlarda kalkış gecikmesi ve trafikte sarsıntı; alt şasi pas koruması ve elektronik kamera/sensör uyarıları.",
        ru = "Робот 7DCT (Getrag) / вариатор CVT25: толчки и задумчивость на старте (лечится обновлением ПО и заменой масла каждые 40 тыс.), слабое ЛКП / антикор днища и сбои ГУ/камер 360.",
        ar = "قير 7DCT / CVT: تأخير القومة واهتزاز في الزحام (يحتاج تحديث برمجة وتبديل زيت كل 40 ألف)، وأخطاء حساسات/كاميرات 360.",
        en = "7DCT low-speed hesitation & CVT25 thermal limits; thin OEM underbody rust protection; 360-camera/ADAS sensor moisture glitches.",
      ),
    ),
    checks = listOf(
      note(
        az = "İlk DCT/CVT yağını 40.000 km-dən gec olmayaraq dəyişdirin, 95 benzin + iridium şamlardan istifadə edin və avtomobilin altını/arkalarını əlavə antikorla örtün.",
        tr = "DCT/CVT yağını ilk 40.000 km'de yenileyin, yazılım güncellemesi yaptırın ve alt şasi korozyon koruması uygulayın.",
        ru = "Меняйте масло в 7DCT/CVT строго раз в 40 тыс. км, лейте 95 бензин, ставьте свечи каждые 30–40 тыс. км и сделайте дополнительный антикор.",
        ar = "بدّل زيت قير 7DCT/CVT كل 40 ألف كم، التزم ببنزين 95 والبواجي كل 30 ألف كم مع حماية أسفل السيارة.",
        en = "Flush 7DCT/CVT fluid at 40k km, install TCM/ECM firmware updates, run 95 RON petrol, and add underbody rustproofing.",
      ),
    ),
  )

  private fun geelyGroupInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if ("monjaro" in md || "tugella" in md || "lynk" in mk || "preface" in md) note(
        az = "Geely Monjaro / Tugella / Lynk & Co (2.0T JLH-4G20TDB Volvo memarlığı): Mühərrik və Aisin 8AT çox möhkəmdir, lakin Haldex 5 tam ötürücü nasosu torunun tutulması və aşağı oktanlı benzində forsunka/şam xətası olur.",
        tr = "Monjaro / Tugella / Lynk & Co (Volvo 2.0T + Aisin 8AT): Güçlü altyapı, ancak Haldex AWD pompa süzgeci tıkanması, 95+ oktan zorunluluğu ve kışın akü/multimedya hassasiyeti.",
        ru = "Monjaro / Tugella / Lynk & Co (2.0T + Aisin 8AT): надёжная связка Volvo, но забивается сетка муфты Haldex к 40 тыс. км, глючит обогрев/омыватель камер и важно лить 95+ бензин.",
        ar = "جيلي مونجارو / توجيلا / لينك آند كو (2.0T + قير أيسين 8 سرعات): منظومة قوية ولكن ينسد فلتر مضخة الدفع الرباعي Haldex عند 40 ألف كم ويتطلب بنزين 95+.",
        en = "Volvo-derived 2.0T + Aisin 8AT: Haldex AWD pump mesh clogging (~40k km), strict 95+ RON octane demand, and camera/sensor calibration.",
      ) else note(
        az = "Geely Coolray / Atlas Pro / Emgrand: 3 silindrli 1.5T JLH-3G15TD mühərriklərində pis benzindən porşen/şam əriməsi (mütləq 95 benzin!), soyutma pəri (ventilyator) blokunun korroziyası və 7DCT titrəməsi.",
        tr = "Coolray / Atlas (3 silindir 1.5T): Kalitesiz yakıta aşırı hassasiyet (mutlaka 95 oktan!), soğutma fanı modülü korozyonu ve 7DCT yazılım/yağ ihtiyacı.",
        ru = "Coolray / Atlas Pro (1.5T 3 цилиндра): повышенная вибронагруженность, требовательность к 95–98 бензину, коррозия проводки вентилятора и течи сальников полуосей 7DCT.",
        ar = "كولراي / أطلس (3 سلندر 1.5T): حساسية شديدة لنوع البنزين (يجب 95)، صدأ وحدة مروحة التبريد، وزيت قير 7DCT.",
        en = "Coolray/Atlas 3-cyl 1.5T: strict 95 RON fuel requirement (knock hazard on 92), cooling fan module corrosion, and 7DCT axle seal seepage.",
      ),
    ),
    checks = listOf(
      note(
        az = "95/98 benzin tökün, şamları 30–40 min km-də dəyişin; Monjaro/Tugella-da Haldex filtrini 40 min km-də yudurdun, Aisin 8AT yağını 60 min km-də yeniləyin.",
        tr = "Mutlaka 95+ oktan benzin kullanın, Haldex süzgecini 40.000 km'de temizletin ve Aisin 8AT yağını 60.000 km'de yenileyin.",
        ru = "Используйте строго 95/98 бензин; на AWD мойте сетку Haldex каждые 40 тыс. км; на Coolray проверяйте контакты вентилятора охлаждения.",
        ar = "استخدم بنزين 95 دائماً؛ نظف مصفاة Haldex كل 40 ألف كم وافحص فيش مروحة التبريد.",
        en = "Strictly use 95+ RON fuel, replace plugs every 30k–40k km, clean Haldex screen every 40k km, and inspect radiator fan connectors.",
      ),
    ),
  )

  private fun changanGroupInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Changan (UNI-K / UNI-V / CS55 Plus / CS75 Plus / Deepal / Avatr): BlueCore 1.5T/2.0T GDI giriş klapanlarında tez kurumlanma, 7DCT aşağı sürət gecikməsi, UNI-K ön stupitsa podşipniki səs-küyü və asqı sərtliyi.",
        tr = "Changan (UNI-K / CS55 / CS75 / Deepal): 1.5T/2.0T GDI kurum birikimi, 7DCT düşük hız tereddütü, ön teker bilyası uğultusu ve multimedya/ADAS uyarıları.",
        ru = "Changan (UNI-K / UNI-V / CS55 / CS75): быстрый нагар на впуске GDI (нужна чистка к 60 тыс. км), подёргивания 7DCT, гул ступичных подшипников на UNI-K и ошибки датчиков.",
        ar = "شانجان (UNI-K / UNI-V / CS55 / CS75): تراكم الكربون على صمامات GDI، تأخير بسيط في قير 7DCT، وطنين رمان العجلات الأمامية في UNI-K.",
        en = "BlueCore 1.5T/2.0T GDI carbon buildup (~60k km), 7DCT low-speed shift delay, UNI-K front wheel-bearing wear, and infotainment freezes.",
      ),
    ),
    checks = listOf(
      note(
        az = "60.000 km-də giriş klapanlarını yudurdun, Aisin 8AT/7DCT yağını 40–50 min km-də yeniləyin və qabaq stupitsaları/alt örtüyü vaxtaşırı yoxlayın.",
        tr = "50–60 bin km'de emme temizliği yaptırın; 7DCT/Aisin yağını 45.000 km'de değiştirin ve teker bilyalarını kontrol ettirin.",
        ru = "На 50–60 тыс. км делайте чистку впускных клапанов, меняйте масло 7DCT каждые 40 тыс. км (Aisin 8AT — 50–60 тыс. км) и проверьте антикор порогов.",
        ar = "نظف الصمامات كل 60 ألف كم وبدّل زيت 7DCT كل 40 ألف كم (أو أيسين كل 50 ألف كم) مع فحص رمان العجلات.",
        en = "Clean GDI intake valves around 60k km, change 7DCT/Aisin transmission oil every 40k–50k km, and inspect wheel bearings & seals.",
      ),
    ),
  )

  private fun gwmGroupInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Haval / Tank / Great Wall (Jolion / H6 / Dargo / Tank 300 / Poer): 7DCT qutunun qumda/dik yoxuşda qızma xəbərdarlığı, benzin bakının doldurma borusunda paslanma, 1.5T/2.0T şam/bobin və alt antikor çatışmazlığı.",
        tr = "Haval / Tank / Great Wall (Jolion/H6/Dargo/Tank 300): 7DCT yokuş/arazide ısınma uyarısı, yakıt dolum borusu paslanması ve GDI buji/bobin hassasiyeti.",
        ru = "Haval / Tank / GWM (Jolion/H6/Dargo/Tank 300): перегрев 7DCT при пробуксовке, коррозия горловины/днища (на первых годах), износ свечей 1.5T/2.0T и слабые задние тормозные диски.",
        ar = "هافال / تانك / جريت وول: ارتفاع حرارة قير 7DCT في الرمال والصعود، صدأ أنبوب تعبئة الوقود، وحساسية البواجي والكويلات.",
        en = "Haval 7DCT thermal warning under off-road slip/steep climb, fuel filler-neck rust, GDI spark plug wear, and rear brake pad fast wear.",
      ),
    ),
    checks = listOf(
      note(
        az = "7DCT ilə dərin palçıqda/qumda təkəri uzun sürüşdürməyin (Tank 300 ZF 8AT bu baxımdan daha dözümlüdür); hər 40 min km-də qutu/most yağını yeniləyin.",
        tr = "7DCT şanzımanla ağır arazide uzun patinajdan kaçının; 40.000 km'de şanzıman ve diferansiyel yağlarını yenileyin.",
        ru = "На 7DCT избегайте долгой пробуксовки; на Tank 300/Poer меняйте масло в мостах/раздатке к 40 тыс. км и обработайте днище антикором.",
        ar = "تجنب إجهاد قير 7DCT في الرمال الغزيرة؛ وفي تانك 300 بدّل زيوت الدبل والدفرنس كل 40 ألف كم.",
        en = "Avoid prolonged wheel-spin with 7DCT; on Tank 300/Poer service diff/transfer fluids every 40k km and apply underbody protection.",
      ),
    ),
  )

  private fun premiumChineseEvInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "$mk ($md): Qış şaxtalarında pnevmatik asqı kompressorunda rütubətin donması (Zeekr 001 / Li Auto L7-L9 / Voyah Free), EREV modellərdə generator yağının su/benzin qarışması və ağıllı qapı/LiDAR sensorları.",
        tr = "$mk ($md): Kışın havalı süspansiyon kompresöründe nem donması (Zeekr/Li/Voyah), EREV menzil uzatıcı yağ seyrelmesi ve LiDAR/kamera kalibrasyon hataları.",
        ru = "$mk ($md): замерзание конденсата в пневмоподвеске зимой (Zeekr 001, Li L7/L9, Voyah Free!), разжижение масла в бензогенераторе EREV, глюки доводчиков/выдвижных ручек и привязка мастер-аккаунта!",
        ar = "$mk ($md): تجمد الرطوبة في كمبروسر الهيدروليك شتاءً، اختلاط البنزين بزيت مولد EREV (لي أوتو/فويا)، وحساسات الأبواب الذكية والليدار.",
        en = "Winter moisture freeze in air-suspension dryers (Zeekr 001/Li L7–L9/Voyah), EREV 1.5T generator oil dilution, and flush-door/LiDAR glitches.",
      ),
    ),
    checks = listOf(
      note(
        az = "Qışdan əvvəl pnevmatik sistemin qurutma blokuna (osuşitel/silikagel) qulluq etdirin, EREV-də generator yağını 7–8 min km-də dəyişin və reduktor yağını 30–40 min km-də yeniləyin.",
        tr = "Kış öncesi havalı süspansiyon kurutucu filtresini yenileyin; EREV motor yağını 8.000 km'de, EV redüktör yağını 40.000 km'de değiştirin.",
        ru = "Перед зимой обслужите осушитель пневмоподвески! Меняйте масло в редукторах каждые 30–40 тыс. км, а в ДВС EREV — каждые 7–8 тыс. км.",
        ar = "صيّن مجفف نظام الهيدروليك قبل الشتاء، وبدّل زيت المحرك المولد (EREV) كل 7–8 آلاف كم وزيت المخفضات كل 30–40 ألف كم.",
        en = "Service air-suspension desiccant dryer before winter, change EV reducer oil at 30k–40k km, and swap EREV 1.5T engine oil every 7k–8k km.",
      ),
    ),
  )

  private fun otherChineseInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "$mk ($md): Turbo/GDI modellərdə 95 benzin və erken DCT/CVT yağ yenilənməsi vacibdir; elektronika/360° kamera naqillərinin rütubətdən qorunması və alt asqı boltlarının yoxlanması tövsiyə olunur.",
        tr = "$mk ($md): 1.5T/2.0T motorlarda 95 oktan benzin hassasiyeti, 40.000 km DCT/CVT yağı ve alt şasi korozyon/sensör koruması.",
        ru = "$mk ($md): чувствительность турбомоторов GDI к октановому числу (95+), ранняя замена масла в КПП (40 тыс. км), дополнительный антикор и проверка сход-развала с завода.",
        ar = "$mk ($md): يتطلب بنزين 95 لمحركات التيربو GDI، وتبديل زيت القير مبكراً كل 40 ألف كم مع فحص الميزان وحماية أسفل الهيكل.",
        en = "95+ RON fuel demand on turbo GDI engines, early 40k km DCT/CVT oil changes, factory alignment check, and underbody rustproofing.",
      ),
    ),
    checks = listOf(
      note(
        az = "İlk 5.000–10.000 km-də razval-sxojdeniye və alt qoruma boltlarını yoxladın; şanzıman yağını 40.000 km-dən gec dəyişməyin.",
        tr = "İlk 5.000–10.000 km'de rot-balans ve alt takım civatalarını kontrol ettirin; şanzıman yağını 40.000 km'de değiştirin.",
        ru = "Проверьте углы развала-схождения, обновите прошивку мультимедиа/КПП и меняйте масло в КПП каждые 40 тыс. км.",
        ar = "افحص ميزان الأذرعة وبراغي الشاصيه مبكراً وبدّل زيت القير كل 40 ألف كم.",
        en = "Verify wheel alignment early, apply latest TCM/infotainment updates, and refresh transmission fluid every 40k km.",
      ),
    ),
  )

  private fun ladaInsight(md: String, year: Int, transmission: TransmissionType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Lada Vesta / Granta / Priora / Largus / Niva: QRM kəmər gərgi rolikinin və su nasosunun (pompa) qəfil tutulub kəməri qırması — 16-klapanlılarda klapanları əyir (#1 ağır risk!); 1.8 VAZ-21179 mühərrikində yüksək yağ yemə.",
        tr = "Lada (Vesta/Granta/Largus/Niva): Triger rulmanı ve su pompası erken bozulması (16V motorlarda supap eğme riski!); 1.8 motorda yüksek yağ tüketimi.",
        ru = "Lada (Vesta/Granta/Priora/Largus): обрыв/заклинивание ролика или помпы ГРМ (гнёт клапаны на 16V 21126/21129 до 2018 г.!), высокий масложор 1.8 (21179) и течи термостата.",
        ar = "لادا (فيستا/جرانتا/لارجوس/نيفا): تلف بكرة وطرمبة سير التايمنج (انحناء البلوف في محركات 16V!) واستهلاك الزيت العالي في محرك 1.8.",
        en = "Timing-belt tensioner/water-pump seizure snapping belts (bends valves on pre-2019 16V!); heavy 1.8L (21179) oil burn; Vesta H4M/JATCO CVT heat sensitivity.",
      ),
      note(
        az = if ("niva" in md)
          "Niva Legend / Travel: Ön təkər podşipniklərinin tənzimlənməsi, razdatka vibrasiyası, reduktor/kardan salniklərindən yağ sızması və qapı/arka paslanması."
        else
          "Vesta / Granta: Ön stabilizator rezinlərinin ('yumurta' cırıldaması), eqzos qofra sızması, qapı/alt qanad tikişlərində erkən paslanma və AMT/CVT nasazlıqları.",
        tr = if ("niva" in md)
          "Niva: Arazi şanzımanı titreşimi, keçe/aks yağ sızıntıları ve kaporta alt paslanması."
        else
          "Vesta / Granta: Ön viraj demiri lastiği gıcırtısı, egzoz esnek borusu kaçağı ve marşpiyel/çamurluk pası.",
        ru = if ("niva" in md)
          "Niva: вибрации и вой раздатки/мостов, течи сальников, износ ступичных подшипников и быстрая коррозия кузова."
        else
          "Vesta / Granta: скрип втулок стабилизатора, прогар гофры глушителя, сбои робота АМТ / перегрев CVT на Vesta H4M и очаги ржавчины.",
        ar = "نيفا: اهتزاز الدبل وتسرب صوف الدفرنس والصدأ؛ وفيستا/جرانتا: صرير جلد التوازن، تسرب العادم والصدأ المبكر.",
        en = "Niva: transfer-case vibration, axle seal leaks & hub bearing play; Vesta/Granta: sway-bar creaks, flex-pipe leaks, and sill rust.",
      ),
    ),
    checks = listOf(
      note(
        az = "QRM kəmərini, rolikləri və pompanı maksimum hər 45–50 min km-də yeniləyin; kuzovun altını/qapı içlərini antikor etdirin; Vesta CVT-də 40 min km-də yağı dəyişin.",
        tr = "Triger kayışı + rulman + devirdaim pompasını 45.000 km'de mutlaka değiştirin; alt şasi pas koruması yaptırın.",
        ru = "Меняйте комплект ГРМ с помпой (INA/Gates) строго каждые 45–50 тыс. км! На Niva шприцуйте карданы, на Vesta CVT меняйте масло раз в 40 тыс. км.",
        ar = "بدّل طقم سير التايمنج مع البكرات وطرمبة المياه كل 45–50 ألف كم بانتظام واحمِ الهيكل من الصدأ.",
        en = "Replace timing belt + tensioner + water pump every 45k–50k km! Grease Niva propshafts and flush Vesta CVT every 40k km.",
      ),
    ),
  )

  private fun cisRegionalInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = if ("uaz" in mk)
          "UAZ (Patriot / Hunter / Bukhanka): ZMZ-409/Pro mühərrikdə tək cərgəli zəncir dartıcısının uzanması, plastik radiator kənarlarının sızması, ön şkvorenlərin boşalması və ciddi kuzov/rama paslanması."
        else if ("gaz" in mk)
          "GAZ / Gazelle (Cummins 2.8 / Evotech): 5-ci ötürmə podşipniki səs-küyü, Cummins 2.8 EGR/injektor və turbo, Evotech 2.7 silindr qapağı araqatı qızması və rama çatlaması."
        else
          "$mk ($md): Çin JAC platformasında 1.5T şam/CVT qulluğu, elektrik naqilləri/kamera və əlavə alt pas qoruması tələb edir.",
        tr = if ("uaz" in mk)
          "UAZ: ZMZ-409 zincir gergisi uzaması, soğutma hortumu/radyatör kaçağı, ön aks mafsalları ve yoğun şasi/gövde paslanması."
        else if ("gaz" in mk)
          "GAZ / Gazelle: 5. vites rulman uğultusu, Cummins 2.8 EGR/enjektör hassasiyeti ve Evotech conta hararet riski."
        else
          "$mk ($md): 1.5T buji/CVT bakımı, alt şasi pas koruması ve elektronik yazılım güncellemeleri.",
        ru = if ("uaz" in mk)
          "UAZ (Patriot/Hunter): вытяжка однорядной цепи ГРМ (ставить двухрядную!), течи патрубков/радиатора, шкворни, хабы и агрессивная коррозия кузова/рамы."
        else if ("gaz" in mk)
          "ГАЗель / ГАЗ: износ подшипников 5-й передачи КПП, на Cummins ISF 2.8 — ЕГР/форсунки/сапун, на Evotech 2.7 — перегрев и пробой ГБЦ."
        else
          "$mk ($md): ранняя замена масла в CVT (каждые 40 тыс. км), 95-й бензин для 1.5T и обязательный дополнительный антикор.",
        ar = "UAZ / GAZ / Moskvich: تمدد جنزير ZMZ-409 وتسربات الرديتر والصدأ في UAZ؛ ورمان الغيار الخامس في غازيل؛ وصيانة قير CVT كل 40 ألف كم في موسكفيتش.",
        en = "UAZ: ZMZ-409 single-row timing chain stretch, coolant hose/radiator leaks & aggressive rust; GAZ: 5th-gear bearing & Cummins 2.8 EGR/injectors; Moskvich: 1.5T + CVT 40k fluid.",
      ),
    ),
    checks = listOf(
      note(
        az = "Soyutma şlanqlarını silikon şlanqlara dəyişin, iki cərgəli QRM zəncir dəstinə keçin (UAZ) və kuzovu mütləq antikorla qoruyun.",
        tr = "Soğutma hortumlarını güçlendirin, diferansiyel/şanzıman yağlarını sık yenileyin ve kapsamlı pas önleme yaptırın.",
        ru = "Поставьте силиконовые патрубки охлаждения и хорошие хомуты, усиленный комплект ГРМ и проводите ежегодную антикор-обработку.",
        ar = "استبدل خراطيم التبريد بالسيليكون مع حماية سنوية ضد الصدأ وتبديل زيوت الدفرنسات.",
        en = "Upgrade coolant hoses to silicone with constant-tension clamps, refresh gear oils often, and apply heavy rustproofing.",
      ),
    ),
  )

  private fun iranAzInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Khazar / IKCO (Samand / Dena / Pars / Runna) / Saipa: 1.7 EF7 mühərrikində yağ soyuducu araqatının sızması və yayda soyutma sisteminin hava yığaraq qızması (silindr başlığı araqatı yanma riski!).",
        tr = "Khazar / IKCO / Saipa: 1.7 EF7 yağ soğutucu conta kaçağı, yaz sıcağında hararet/silindir kapak contası riski ve TU5 triger kayışı hassasiyeti.",
        ru = "Khazar / IKCO / Saipa: на 1.7 EF7 — течь теплообменника (масло в антифризе) и риск перегрева ГБЦ в пробках; на 1.6 TU5 — строго следить за ремнём ГРМ!",
        ar = "خزر / إيران خودرو / سايبا: تهريب مبرد الزيت في EF7 (اختلاط الزيت بالماء!) وخطر ارتفاع الحرارة في الصيف، وحساسية سير التايمنج في TU5.",
        en = "1.7L EF7 oil-cooler O-ring leak (oil in coolant) and summer cooling-system air-lock overheating risk; TU5 strict timing-belt interval.",
      ),
      note(
        az = "Ön şassi şar dayaqları (şarovoy), arxa torsiyon tir podşipnikləri (Peugeot 405/Pars platformasında əyrilik!), mufta trosu və şüşəqaldıran mexanizmi.",
        tr = "Ön rotiller, arka torsiyon dingil rulmanları (arka teker açılması!), debriyaj teli ve cam kriko mekanizması.",
        ru = "Быстрый износ передних шаровых/наконечников, подшипников задней торсионной балки (колёса «домиком»!), тросика сцепления и реле вентиляторов.",
        ar = "تآكل الجوزات الأمامية، رمان الجسر الخلفي (Torsion beam)، سلك الكلتش، وريليهات مروحة التبريد.",
        en = "Front ball joints, rear torsion-beam axle bearings (wheels tilting inward!), clutch cable/fork, and cooling fan relays.",
      ),
    ),
    checks = listOf(
      note(
        az = "Hər yaz radiator qapağını və antifriz təmizliyini yoxlayın, ventilyator relelərini nəzarətdə saxlayın; TU5/EF7 QRM kəmərini 50 min km-də dəyişin və arxa təkərləri əyilməyə görə yoxladın.",
        tr = "Radyatör kapağı ve fan rölelerini yaz öncesi kontrol edin; triger kayışını 50.000 km'de değiştirin ve arka torsiyon boşluğunu izleyin.",
        ru = "Перед летом проверьте крышку расширительного бачка и реле вентиляторов; ремень ГРМ меняйте каждые 50 тыс. км и следите за задней балкой.",
        ar = "افحص غطاء الرديتر وكتاوت المروحة قبل الصيف، وبدّل سير التايمنج كل 50 ألف كم وراقب رمان الدنجل الخلفي.",
        en = "Test cooling fan relays & pressure cap before summer, replace timing belt every 50k km, and inspect rear torsion-beam camber.",
      ),
    ),
  )

  private fun newEvMakersInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "$mk ($md): Yeni nəsil elektrik arxitekturasında proqram/ADAS yeniləmələri, 12V akkumulyatorun yüklənmə məntiqi, qapı tutacaqları və ağır çəkiyə görə asqı/şin aşınması əsas diqqət nöqtəsidir.",
        tr = "$mk ($md): ADAS/multimedya yazılım güncellemeleri, 12V akü şarj yönetimi, hızlı lastik omuz aşınması ve şarj portu sensörü.",
        ru = "$mk ($md): важность обновлений ПО электроники/ADAS, контроль 12В АКБ, закисание тормозных суппортов от рекуперации и нагрузка на сайлентблоки.",
        ar = "$mk ($md): أهمية تحديثات أنظمة المساعدة ADAS، مراقبة بطارية 12V، وتآكل جلد المقصات والتواير بسبب الوزن.",
        en = "ADAS/infotainment OTA updates, 12V aux charging logic, heavy-EV suspension bushing & tire wear, and caliper pin lubrication.",
      ),
    ),
    checks = listOf(
      note(
        az = "Rəsmi proqram yeniləmələrini izləyin, ildə 1 dəfə əyləc supportlarını yağladın və reduktor yağını ilk 40 min km-də dəyişin.",
        tr = "Yetkili servis yazılım güncellemelerini takip edin, yılda bir kaliper pimlerini yağlatın ve redüktör yağını 40.000 km'de yenileyin.",
        ru = "Устанавливайте актуальные обновления ПО, обслуживайте тормозные механизмы раз в год и меняйте масло в редукторе к 40 тыс. км.",
        ar = "حافظ على تحديثات النظام، شحّم مسامير الفرامل سنوياً وبدّل زيت مخفض السرعة كل 40 ألف كم.",
        en = "Keep dealer OTA firmware current, lubricate brake slide pins annually, and service EV reducer fluid around 40k km.",
      ),
    ),
  )

  private fun kgmSsangyongInsight(md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "KGM / SsangYong (Torres / Korando / Rexton / Tivoli): Köhnə 2.0/2.7 XDi dizellərdə Delphi injektorların ilişməsi (çıxaranda qırılma riski!), Aisin/DSI 6AT zərbələri və Rexton alt şar dayaqları.",
        tr = "KGM / SsangYong: Eski XDi dizellerde enjektör sıkışması/çekiş kaybı, 6 ileri DSI/Aisin şanzıman yağı hassasiyeti ve ön rotil boşluğu.",
        ru = "KGM / SsangYong: на старых дизелях XDi — прикипание 4-й/5-й форсунки Delphi в ГБЦ и клапан EGR; на бензиновых 1.5T/1.6 — цепь/термостат и толчки DSI 6AT.",
        ar = "سانغ يونغ / KGM: تصلب بخاخات ديزل XDi في الرأس، ونتعة قير DSI 6 سرعات مع تأخر تبديل الزيت.",
        en = "Legacy XDi diesel injector seizure in cylinder head & Delphi fuel issues; DSI 6AT harsh shifts; 1.5T carbon & front ball-joint wear.",
      ),
    ),
    checks = listOf(
      note(
        az = "Avtomat korobka yağını 45–50 min km-də yeniləyin; XDi dizeldə yanacaq filtrini yalnız orijinal Delphi qoyun və 10 min km-də dəyişin.",
        tr = "Otomatik şanzıman yağını 45–50 bin km'de yenileyin; dizelde sadece orijinal yakıt filtresi (2 mikron) kullanın.",
        ru = "На дизеле ставьте только оригинальный топливный фильтр (Delphi 2 мкм); масло АКПП меняйте раз в 45–50 тыс. км.",
        ar = "استخدم فلتر ديزل أصلي (2 ميكرون) وبدّل زيت القير الأوتوماتيك كل 45–50 ألف كم.",
        en = "Use genuine 2-micron fuel filters on XDi diesels and service automatic transmission fluid every 45k–50k km.",
      ),
    ),
  )

  private fun southAsianInsight(mk: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "$mk: Dizel modellərdə DPF/EGR şəhər tıxacı tutulması, DCT/CVT yağının isti havada yenilənməsi və ön şassi şar dayaqları/amortizator dayaqlarının aşınması.",
        tr = "$mk: Dizel araçlarda DPF/EGR tıkanması, sıcak iklimde şanzıman yağı bakımı ve ön süspansiyon burç aşınması.",
        ru = "$mk: на дизелях — быстрая забивка EGR/DPF в городе, перегрев DCT/CVT в жару и износ элементов передней подвески.",
        ar = "$mk: انسداد EGR/DPF في الديزل، حرارة قير DCT/CVT في الجو الحار، وتآكل جلد المقصات الأمامية.",
        en = "Urban DPF/EGR soot buildup on diesels, DCT/CVT heat management, and front suspension bushing wear.",
      ),
    ),
    checks = listOf(
      note(
        az = "Transmissiya yağını 40.000 km-də yeniləyin və hər 10.000 km-də ön şassini yoxladın.",
        tr = "Şanzıman yağını 40.000 km'de yenileyin ve her bakımda ön takımı kontrol ettirin.",
        ru = "Меняйте масло КПП каждые 40 тыс. км и проводите осмотр ходовой на каждом ТО.",
        ar = "بدّل زيت القير كل 40 ألف كم وافحص نظام التعليق مع كل صيانة.",
        en = "Service transmission fluid every 40k km and inspect suspension mounts at each oil change.",
      ),
    ),
  )
}
