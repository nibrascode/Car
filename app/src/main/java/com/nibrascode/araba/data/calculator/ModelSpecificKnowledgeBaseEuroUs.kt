package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.data.calculator.ModelSpecificKnowledgeBase.note

/**
 * Deep, researched model & generation advisories for European, American,
 * and Western luxury/exotic manufacturers.
 */
object ModelSpecificKnowledgeBaseEuroUs {

  fun lookup(
    mk: String,
    md: String,
    year: Int,
    fuel: FuelType,
    transmission: TransmissionType,
  ): ModelAdvisoryInsight? = when {
    "mercedes" in mk || "smart" in mk -> mercedesInsight(mk, md, year, fuel)
    "bmw" in mk || "mini" in mk || "rolls-royce" in mk -> bmwInsight(mk, md, year, fuel)
    "audi" in mk || "volkswagen" in mk || mk == "vw" || "skoda" in mk || "seat" in mk || "cupra" in mk || "porsche" in mk || "bentley" in mk || "lamborghini" in mk ->
      vagInsight(mk, md, year, fuel, transmission)
    "opel" in mk -> opelInsight(md, fuel)
    "renault" in mk || "dacia" in mk -> renaultDaciaInsight(md, fuel, transmission)
    "peugeot" in mk || "citroen" in mk -> psaInsight(md, fuel)
    "fiat" in mk || "alfa" in mk || "lancia" in mk || "maserati" in mk -> italianInsight(mk, md, fuel)
    "volvo" in mk || "land rover" in mk || "jaguar" in mk || "saab" in mk -> nordicBritishInsight(mk, md, fuel)
    "ford" in mk || "lincoln" in mk -> fordInsight(md, year, fuel, transmission)
    "chevrolet" in mk || "gmc" in mk || "cadillac" in mk || "buick" in mk || "daewoo" in mk || "ravon" in mk ->
      gmInsight(mk, md, year)
    "jeep" in mk || "dodge" in mk || "ram" in mk || "chrysler" in mk -> chryslerStellantisInsight(md, fuel)
    "tesla" in mk || "rivian" in mk || "polestar" in mk -> westernEvInsight(mk, md)
    "ferrari" in mk || "aston" in mk || "mclaren" in mk || "lotus" in mk -> exoticInsight(mk, fuel)
    else -> null
  }

  private fun mercedesInsight(mk: String, md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = when {
    "s-class" in md || "gls" in md || "gl" == md || "gle" in md || "ml" in md || "g-class" in md || "maybach" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = if ("g-class" in md)
            "G-Class: Ön şüşə çərçivəsi və qapı menteşələrində korroziya, ön körpü dönmə yumrusu (kulak) salnikləri və M176/M177 turbo/V8 qızması."
          else
            "S-Class / GLE / GLS / ML: Airmatic pnevma amortizatorlarının hava qaçırması/kompressorun yanması, pnevma klapan bloku və 4MATIC qabaq kardançıq.",
          tr = "S-Class / GLE / GLS: Airmatic havalı süspansiyon körük kaçağı/kompresör arızası, 4MATIC ön şaft istavrozu ve kapı vakum motoru.",
          ru = "S-Class / GLE / GLS / G-Class: проседание пневмобаллонов и износ компрессора Airmatic, обрыв переднего кардана 4MATIC, на G-Class — коррозия рамки лобового стекла.",
          ar = "فئة S / GLE / GLS / G-Class: تهريب هيدروليك وكمبروسر Airmatic، تلف عمود الدوران الأمامي 4MATIC، ومشاكل الـ G-Class في صوف المحاور الأمامية.",
          en = "Airmatic air-strut leaks & compressor burnout, 4MATIC front driveshaft U-joint wear; G-Class windshield frame & door hinge rust.",
        ),
        if (fuel == FuelType.DIESEL) note(
          az = "OM642 3.0 V6 / OM651 Dizel: V-hissədə yağ soyuducusunun bənövşəyi araqatından yağ sızması (#1 baha təmir!), girdab klapanları (swirl flaps) və AdBlue/NOx sensorları.",
          tr = "OM642 V6 Dizel: V-yatak içi yağ soğutucu contası sızıntısı (en maliyetli arıza), emme kelebekleri ve AdBlue/NOx sensör arızaları.",
          ru = "Дизель OM642 V6 / OM654: течь теплообменника в развале блока (масло на защите!), датчики NOx/AdBlue и износ рокеров на OM654.",
          ar = "ديزل OM642 V6: تهريب مبرد الزيت في وسط المكينة (أشهر عطل)، أعطال حساسات AdBlue/NOx، وبوابات الثلاجة.",
          en = "OM642 V6 diesel oil-cooler seal leak in engine valley, intake swirl-flap motor faults, and BlueTEC AdBlue/NOx sensors.",
        ) else note(
          az = "M276 / M278 / M176 V6-V8: M278-də silindr divarlarında cızılma (Alusil) və zəncir dartıcısı səsi; M276-da eksantrik maqnitlərindən naqilə yağ sızması!",
          tr = "M276 / M278 / M176: M278 V8'de silindir duvarı çizilmesi; M276'da eksantrik sensörlerinden tesisata yağ yürümesi (ECU riski!).",
          ru = "M276 / M278 / M176: задиры цилиндров на M278 (4.7 BiTurbo) к 100 тыс. км; подтекание масла из магнитов распредвала прямо в проводку ЭБУ!",
          ar = "محركات M276 / M278: تسرب الزيت من حساسات الكامات عبر الضفيرة إلى كمبيوتر المكينة! وخشونة السلندرات في M278 V8.",
          en = "M276/M278/M176: cam-magnet oil wicking into engine ECU harness! Check M278 cylinder walls for scoring & cam adjuster rattle.",
        ),
      ),
      checks = listOf(
        note(
          az = "Eksantrik maqnit fişlərini açıb yağ olub-olmadığını dərhal yoxlayın! Airmatic-də qoruyucu/kompressor filtrini dəyişin və 9G-Tronic yağını 60 min km-də yeniləyin.",
          tr = "Eksantrik manyetik soketlerinde yağ yürümesi kontrolü yaptırın; 7G/9G-Tronic yağını 60.000 km'de yenileyin.",
          ru = "Срочно проверьте фишки магнитов распредвала на масло и поставьте жертвенные переходники! На Airmatic меняйте фильтр компрессора раз в год.",
          ar = "افحص فيش حساسات الكامات فوراً للتأكد من عدم وصول الزيت للضفيرة، وبدّل فلتر كمبروسر الهيدروليك وزيت القير كل 60 ألف كم.",
          en = "Inspect cam-position/magnet connectors for oil wicking and install sacrificial pigtails; change 7G/9G-Tronic ATF every 60k km.",
        ),
      ),
    )

    "vito" in md || "sprinter" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Vito / V-Class / Sprinter (OM651 / OM642): İnjektorların mis şaybalarının yanması ('Qara ölüm' — başlıqda qatran yığılması), DPF/EGR və elektron sükan kilidi (ELV).",
          tr = "Vito / Sprinter: Enjektör bakır pul kaçağı ('Black Death' katranlaşma), OM651 zincir/su pompası sızıntısı ve DPF/AdBlue arızaları.",
          ru = "Vito / Sprinter (OM651 / OM642): прогар шайб форсунок («чёрная смерть»), течь пластикового топливного/водяного фланца, сажевый фильтр и подшипники кардана.",
          ar = "فيتو / سبرينتر (OM651/OM642): احتراق واجهات البخاخات وتكون الترسبات (Black Death)، تسربات طرمبة المياه، وانسداد DPF.",
          en = "Injector copper seal blow-by ('Black Death' tar buildup under cover), OM651 plastic water-pump/fuel-filter leaks, and AdBlue/DPF issues.",
        ),
      ),
      checks = listOf(
        note(
          az = "Üst plastik qapağı açıb injektor ətrafında qara qatran olub-olmadığını yoxlayın; OM651-də yağı 8.000 km-dən gec dəyişməyin (229.51/229.52).",
          tr = "Üst kapağı açıp enjektör diplerinde kurum/katran kontrolü yapın; MB 229.51/52 onaylı yağ ile 8.000 km bakımı uygulayın.",
          ru = "Регулярно осматривайте колодцы форсунок под крышкой на нагар; используйте строго масло MB 229.51/229.52.",
          ar = "افحص قواعد البخاخات دورياً للتأكد من عدم وجود تسرب، واستخدم زيت MB 229.51/229.52 كل 8 آلاف كم.",
          en = "Inspect injector wells regularly for black carbon tar and use strictly MB 229.51/229.52 Low-SAPS oil.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        if (year <= 2013) note(
          az = "W204/W212 (M271 1.8 Kompressor / CGI): 80–120 min km-də QRM zəncirinin uzanması və eksantrik ulduzlarının dişlərinin yeyilməsi (ən baha risk!) + sükan kilidi (ESL).",
          tr = "W204/W212 (M271 1.8): 90–120 bin km'de eksantrik zinciri ve dişli (yıldız) aşınması, ESL elektronik direksiyon kilidi motoru arızası.",
          ru = "W204/W212 (M271): растяжение цепи ГРМ и износ звёзд распредвалов к 90–120 тыс. км, отказ блокиратора руля ESL (машина не реагирует на ключ!).",
          ar = "W204/W212 (M271): تمدد جنزير الصدر وتآكل تروس الكامات، وعطل قفل الدركسيون الإلكتروني ESL (السيارة لا تدق سلف).",
          en = "M271 1.8 Kompressor/CGI (W204/W212): timing chain stretch & cam-gear tooth wear (90k–120k km) plus ESL steering lock motor failure.",
        ) else note(
          az = "W205/W213/CLA/GLC (M274 / M264): Termostat və karter ventilyasiya (PCV) borusunun sızması, M264 48V EQ-Boost akkumulyator/starter xətaları və əlavə akkumulyator.",
          tr = "W205/W213/CLA/GLC (M274/M264): Termostat kaçağı, karter havalandırma valfi, yardımcı akü uyarısı ve M264'te 48V sistem/supap yatağı.",
          ru = "W205/W213/GLC (M274/M264): течь помпы/термостата, проворот импульсного диска на M274, сбои 48В EQ-Boost на M264 и разряд доп. АКБ.",
          ar = "W205/W213/GLC (M274/M264): تسرب الترموستات وطرمبة المياه، أعطال البطارية الإضافية، ونظام 48V EQ-Boost في M264.",
          en = "M274/M264: thermostat housing leaks, M274 cam reluctor/wrist-pin knock, 48V mild-hybrid DC-DC faults, and auxiliary battery warnings.",
        ),
        note(
          az = "7G-Tronic / 9G-Tronic elektron plata sürət sensoru, ön alt alüminium qollar və CLA/A-Class 7G-DCT mufta qızması.",
          tr = "7G/9G-Tronic kart sensörleri, alt alüminyum salıncaklar ve CLA/GLA 7G-DCT şanzıman mekatroniği.",
          ru = "Отказ датчиков платы 7G/9G-Tronic, выход из строя доп. аккумулятора (Hold/Start-Stop) и износ рычагов передней подвески.",
          ar = "حساسات شريحة القير 7G/9G-Tronic، وتآكل أذرعة التعليق الأمامية المصنوعة من الألمنيوم.",
          en = "7G/9G-Tronic conductor plate speed sensors, front aluminum control-arm bushings, and 7G-DCT mechatronic wear on compact trims.",
        ),
      ),
      checks = listOf(
        note(
          az = "M271/M274-də zəncir səsini soyuqda dinlədin; 7G/9G-Tronic yağını filtrlə birlikdə hər 60.000 km-də yeniləyin və yağ temperaturunu izləyin.",
          tr = "Soğuk marşta zincir/dişli sesini dinleyin; şanzıman yağı ve filtresini 60.000 km'de değiştirin.",
          ru = "На M271/M274 проверьте метки ГРМ и цепь; меняйте масло 7G/9G-Tronic каждые 60 тыс. км (с поддоном/фильтром).",
          ar = "افحص صوت الجنزير عند التشغيل البارد وبدّل زيت وفلتر القير 7G/9G كل 60 ألف كم.",
          en = "Listen for cold-start timing chain rattle on M271/M274 and replace 7G/9G-Tronic fluid + pan filter every 60k km.",
        ),
      ),
    )
  }

  private fun bmwInsight(mk: String, md: String, year: Int, fuel: FuelType): ModelAdvisoryInsight = when {
    "mini" in mk -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "MINI Cooper / Countryman: Köhnə N14/N18-də sep dartıcısı, HPFP və yağ yanması; yeni B38/B48-də isə üst sağ mühərrik yastığının cırılması və plastik yağ filtr korpusu sızması.",
          tr = "MINI (N14/N18 vs B38/B48): N14/N18'de zincir/HPFP/yağ yakma; yeni B38/B48'de sağ motor kulağı yırtılması ve plastik yağ kütüğü kaçağı.",
          ru = "MINI: на N14/N18 — растяжение цепи, ТНВД и нагар; на B38/B48 (2014+) — обрыв верхней правой подушки двигателя и течь пластикового стакана/помпы.",
          ar = "ميني كوبر: في N14/N18 تمدد الجنزير واستهلاك الزيت؛ وفي B38/B48 الحديثة تلف كرسي المكينة العلوي الأيمن وتهريب قاعدة الفلتر البلاستيكية.",
          en = "Legacy N14/N18: timing tensioner, HPFP & oil burn; modern B38/B48: torn upper-right engine mount and leaking plastic oil-filter housing.",
        ),
      ),
      checks = listOf(
        note(
          az = "Sağ mühərrik yastığını və plastik soyutma qovşaqlarını hər 50–60 min km-də yoxlayın; avtomat/DCT qutu yağını 50 min km-də yeniləyin.",
          tr = "Sağ motor takozu ve plastik soğutma flanşlarını kontrol ettirin; şanzıman yağını 50.000 km'de yenileyin.",
          ru = "Меняйте правую опору ДВС при первых вибрациях и следите за герметичностью теплообменника и помпы.",
          ar = "افحص كرسي المكينة الأيمن ومبرد الزيت كل 50 ألف كم وبدّل زيت القير بانتظام.",
          en = "Inspect the upper engine mount for fluid leakage and service transmission oil every 50k km.",
        ),
      ),
    )

    "x5" in md || "x6" in md || "x7" in md || "7 series" in md || "5 series" in md -> ModelAdvisoryInsight(
      issues = listOf(
        if (year in 2011..2017) note(
          az = "N20/N55/N63 (2011–2017): 2.0T N20-də plastik zəncir yönləndiricilərinin və yağ nasosu zəncirinin qırılması (#1 ağır risk!); V8 N63-də yüksək istilikdən klapan salnikləri və turbo yağ xətləri.",
          tr = "N20 / N55 / N63 (2011–2017): 2.0T N20'de zincir paleti/yağ pompası kırılması (kritik!); V8 N63'te sübap lastiği/yağ yakma ve turbo hatları.",
          ru = "BMW (2011–2017): на N20 (520i/528i/X3) разрушается пластик цепи маслонасоса к 90–120 тыс. км! На N63 V8 — задубевшие колпачки и закоксовка от «горячего развала».",
          ar = "BMW (2011–2017): خطر انقطاع جنزير الصدر وطرمبة الزيت في محرك N20، وحرارة N63 V8 المسببة لتلف جلد البلوف واستهلاك الزيت.",
          en = "N20 2.0T (2011–2016) timing & oil-pump chain guide failure! N63 Hot-V V8 valve stem seals & turbo coolant line baking; N55 OFHG belt hazard.",
        ) else note(
          az = "B48 / B58 / S63 (G-seriya): Plastik yağ filtr korpusunun (OFHG) və soyutma qolunun çatlaması (antifriz + yağ qarışması), aktiv radiator jalüzləri və xDrive paylayıcı qutu (VTG) yağı.",
          tr = "B48 / B58 (G Kasa): Plastik yağ kütüğü ve soğutma modülü çatlaması, ön aktif panjur motoru ve xDrive arazi şanzımanı VTG yağı.",
          ru = "B48 / B58 (G30/G05/G01): трескается пластиковый масляный стакан (OFHG) и фланец ГБЦ к 70–100 тыс. км, глючат активные жалюзи радиатора, износ раздатки xDrive.",
          ar = "محركات B48/B58 (جيل G): تشقق قاعدة فلتر الزيت البلاستيكية وموزع التبريد (Heat Management Module)، وأعطال ستائر الشبك ودبل xDrive.",
          en = "B48/B58: plastic oil filter housing (OFHG) & heat-management module cracking at 70k–100k km; active grille shutters; xDrive VTG shudder.",
        ),
        note(
          az = "Yağ sızması V-kəmərinə düşərsə kəmər qırılıb krank salnikindən mühərrikə sovrulur! xDrive-da təkərlər fərqli aşınarsa razdatka zədələnir.",
          tr = "Ön yağ kütüğünden sızan yağ V-kayışına damlayıp kayışı krank kasnağının içine çekebilir; xDrive'da farklı lastik aşınması transfer kutusunu bozar.",
          ru = "Течь масляного стакана грозит попаданием масла на ремень -> обрыв ремня и затягивание под передний сальник коленвала! Разная резина убивает раздатку xDrive.",
          ar = "تسرب الزيت على السير الأمامي قد يؤدي لانقطاعه وسحبه داخل المكينة! واختلاف التواير يتلف دبل xDrive.",
          en = "Oil dripping from OFHG onto serpentine belt risks sucking shredded belt into crank seal! Mismatched tires destroy xDrive transfer cases.",
        ),
      ),
      checks = listOf(
        note(
          az = "B48/B58-də OFHG-ni alüminium korpusla əvəz edin, ZF 8HP yağını 60 min km-də, xDrive razdatka yağını isə 50 min km-də dəyişin (bütün təkərlər BMW ulduzlu/eyni ölçüdə olmalıdır).",
          tr = "OFHG sızıntısı varsa alüminyum tip ile değiştirin; ZF 8HP yağını 60.000 km'de, xDrive VTG yağını 50.000 km'de yenileyin.",
          ru = "На B48/B58 замените пластиковый стакан на алюминиевый, меняйте масло ZF 8HP (с поддоном) раз в 60 тыс. км и следите за раздаткой xDrive.",
          ar = "استبدل قاعدة فلتر الزيت البلاستيكية بالألمنيوم في B48/B58، وبدّل زيت القير ZF كل 60 ألف كم وزيت دبل xDrive كل 50 ألف كم.",
          en = "Upgrade B48/B58 plastic OFHG to aluminum, replace ZF 8HP pan/fluid every 60k km, and change xDrive transfer fluid every 50k km.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "BMW 1 / 2 / 3 / 4 Series / X1 / X3: N20 zəncir/yağ nasosu (2012–2016), N46/N52 Valvetronic/VANOS və elektrik su nasosu; B48 plastik soyutma boyunları və CHARGE PIPE çatlaması.",
          tr = "1 / 2 / 3 / 4 Serisi / X1 / X3: N20 zincir riski (2012–2016), N46/N52 elektrikli su pompası/VANOS, B48 plastik soğutma bağlantıları ve turbo borusu.",
          ru = "1/3/4 Series & X1/X3: на N20 (до 2016) — цепь ГРМ/маслонасоса; на N46/N52 — электропомпа и колпачки; на B48 — пластиковые патрубки охлаждения и теплообменник.",
          ar = "الفئة 1/3/4 وX1/X3: جنزير N20 حتى 2016، طرمبة المياه الكهربائية في N52، ومواسير التبريد البلاستيكية وبايب التيربو في B48.",
          en = "N20 timing/oil-pump chain (2012–2016); N52 electric water pump & VANOS; B48 brittle coolant neck/OFHG and turbo charge-pipe splits.",
        ),
        if (fuel == FuelType.DIESEL) note(
          az = "N47 / B47 Dizel: Mühərrikin arxa tərəfində yerləşən zəncirin səsi (~150 min km) və EGR soyuducu daxili sızması (yanğın riski üzrə geri çağırış!).",
          tr = "N47 / B47 Dizel: Arkada konumlanan zincirin şıkırtısı (150 bin km) ve EGR soğutucu sızıntısı (yangın riski geri çağırma!).",
          ru = "Дизели N47 / B47: замена задней цепи ГРМ к 150–180 тыс. км (дорого) и отзывная кампания по течи радиатора EGR (риск возгорания!).",
          ar = "ديزل N47 / B47: صوت الجنزير الخلفي للمكينة واستدعاء تسرب مبرد EGR.",
          en = "N47/B47 diesels: rear-mounted timing chain wear (~150k km) and critical EGR cooler internal leak recall.",
        ) else note(
          az = "Elektrik/xüsusi: Klapan qapağı araqatı yağ sızması, termostat gövdəsi və ön alüminium asqı rezinləri.",
          tr = "Külbütör kapak contası terlemesi, plastik genleşme kabı kapağı ve ön alt salıncak hidrolik burçları.",
          ru = "Течь прокладки клапанной крышки (запах гари в салоне), крышка расширительного бачка и гидросайлентблоки передних рычагов.",
          ar = "تهريب وجه غطاء البلوف على العادم، وتآكل جلد المقصات الأمامية الهيدروليكية.",
          en = "Valve cover gasket oil seepage onto exhaust, coolant expansion cap/tank fatigue, and front thrust-arm bushings.",
        ),
      ),
      checks = listOf(
        note(
          az = "Soyutma antifrizini 2–3 ildən bir yeniləyin, 95–100°C işçi rejimə görə qorxulu olan qapaq/boruları hər texniki baxışda sıxıb yoxladın; B47/N47 EGR geri çağırışını yoxlayın.",
          tr = "Soğutma sistemindeki plastik bağlantıları her bakımda kontrol ettirin; N47/B47 için BMW EGR geri çağırmasını sorgulayın.",
          ru = "При каждом ТО осматривайте пластиковые фланцы и бачок охлаждения; на N20/N47 проверяйте цепь; проверяйте отзывную по EGR.",
          ar = "افحص خراطيم التبريد البلاستيكية مع كل صيانة، وتأكد من استدعاء EGR للديزل وتبديل زيت ZF كل 60 ألف كم.",
          en = "Pressure-check plastic cooling joints at every service; verify EGR recall on N47/B47 and N20 chain guides.",
        ),
      ),
    )
  }

  private fun vagInsight(
    mk: String,
    md: String,
    year: Int,
    fuel: FuelType,
    transmission: TransmissionType,
  ): ModelAdvisoryInsight = when {
    "touareg" in md || "q7" in md || "q8" in md || "cayenne" in md || "panamera" in md || "macan" in md || "bentley" in mk || "lamborghini" in mk -> ModelAdvisoryInsight(
      issues = listOf(
        if (fuel == FuelType.DIESEL) note(
          az = "3.0 TDI V6 (Touareg / Q7 / Cayenne): V-hissədə soyutma/yağ sızması, mühərrikin arxasındakı 4 zəncirin dartıcı şaqqıltısı (~180 min km) və AdBlue/DPF sensorları.",
          tr = "3.0 TDI V6 (Touareg/Q7/Cayenne): V-yatak içi soğutucu/yağ sızıntısı, arka zincir gergisi sesi ve AdBlue/DPF sensörleri.",
          ru = "3.0 TDI V6: течь теплообменника/антифриза в развале блока, стук натяжителей задней цепи ГРМ при запуске и закоксовка впуска/EGR.",
          ar = "ديزل 3.0 TDI V6: تهريب التبريد والزيت وسط المحرك، صوت شداد الجنزير الخلفي، وانسداد بوابات الهواء وDPF.",
          en = "3.0 TDI V6: V-valley oil/coolant housing leaks, rear timing-chain tensioner rattle on cold start, and DPF/AdBlue faults.",
        ) else note(
          az = "V6 / V8 (3.0 TFSI / 2.9T / Cayenne / Macan): Macan ön zəncir qapağı yağ sızması, Porsche Cayenne köhnə V8 silindr cızılması ('zadiry'), 3.0T-də kompressor/su nasosu + PCV.",
          tr = "3.0 TFSI / Porsche V6-V8: Macan ön kapak cıvata sızıntısı, eski Cayenne V8 silindir çizilmesi ve su pompası/PCV valfi.",
          ru = "V6 / V8 VAG & Porsche: на 3.0 TFSI — задиры алюмисиловых блоков и течь термостата/PCV; на Macan — течь болтов крышки ГРМ и рывки раздатки.",
          ar = "محركات V6/V8 (أودي/بورش): خشونة سلندرات كايين القديم، تهريب غطاء التايمنج في ماكان، وطرمبة المياه وPCV في 3.0T.",
          en = "3.0 TFSI/V6/V8: water pump/PCV failure under supercharger/V-valley, Macan timing cover oil leak & transfer case shudder; older V8 bore scoring.",
        ),
        note(
          az = "Pnevmatik asqı (air suspension) klapan bloku/qoruyucu kompressoru, panoram drenaj borularının tutulması (ayaqaltına su axması!) və razdatka.",
          tr = "Havalı süspansiyon valf bloğu/kompresörü, tıkalı sunroof giderlerinden ayak altına su dolması ve transfer kutusu.",
          ru = "Отказ клапанов/компрессора пневмоподвески и забитые дренажи панорамной крыши (заливает блоки электроники под сиденьем!).",
          ar = "أعطال كمبروسر وبلف الهيدروليك، وانسداد تصريف الفتحة البانوراما المسبب لتسرب الماء للكمبيوترات تحت المقاعد.",
          en = "Air-suspension valve block/compressor faults and clogged sunroof drains flooding under-seat electronics.",
        ),
      ),
      checks = listOf(
        note(
          az = "Panoram damın su axıdan kanallarını ildə 2 dəfə təmizlədin; Macan/Cayenne razdatka yağını 40 min km-də, Aisin/ZF korobka yağını 60 min km-də yeniləyin.",
          tr = "Sunroof tahliye kanallarını yılda iki kez temizletin; transfer/arazi şanzımanı yağını 40.000 km'de değiştirin.",
          ru = "Чистите дренажи люка/панорамы перед каждым сезоном дождей; масло в раздатке меняйте каждые 40 тыс. км.",
          ar = "نظف مجاري تصريف فتحة السقف مرتين سنوياً وبدّل زيت الدبل كل 40 ألف كم.",
          en = "Clear sunroof drain tubes twice a year and change transfer-case fluid every 40k km (prevents shudder).",
        ),
      ),
    )

    "id." in md || "enyaq" in md || "born" in md || "e-tron" in md || "taycan" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = if ("e-tron" in md || "taycan" in md)
            "Audi e-tron / Porsche Taycan: Elektrik mühərrikinin daxili soyutma salnikinin buraxması nəticəsində statora antifriz dolması (baha təmir!), Taycan əyləc şlanqı & qızdırıcı."
          else
            "VW ID.3 / ID.4 / ID.6 / Skoda Enyaq / Cupra Born (MEB): Köməkçi 12V akkumulyator/proqram donması, qabaq stabilizator çubuqları (stoyka) və istilik nasosu klapanları.",
          tr = if ("e-tron" in md || "taycan" in md)
            "e-tron / Taycan: Motor içi soğutma keçesi kaçağı nedeniyle elektrik motoruna antifriz sızması riski ve yüksek voltaj ısıtıcı modülü."
          else
            "ID.3 / ID.4 / Enyaq: 12V akü/multimedya yazılım hataları, ön Z-rot burçları ve ısı pompası valf arızaları.",
          ru = if ("e-tron" in md || "taycan" in md)
            "e-tron / Taycan: протечка уплотнения охлаждения в задний/передний электромотор (антифриз убивает мотор!) и поломки HV-обогревателя салона."
          else
            "ID.3 / ID.4 / Enyaq: сбои ПО мультимедиа, стуки стоек переднего стабилизатора и датчики теплового насоса.",
          ar = if ("e-tron" in md || "taycan" in md)
            "أودي e-tron / تايكان: تسرب سائل التبريد لداخل المحرك الكهربائي (عطل مكلف) وسخان المقصورة HV."
          else
            "VW ID.4 / ID.6 / Enyaq: تحديثات نظام الشاشة، بطارية 12V، وتآكل مسامير التوازن الأمامية.",
          en = if ("e-tron" in md || "taycan" in md)
            "Motor coolant seal leak allowing coolant into drive motor! Check rear coolant collection bottle & HV cabin heater."
          else
            "MEB EV (ID.4/Enyaq): infotainment/12V software glitches, front sway-bar end-link wear, and heat-pump valve faults.",
        ),
      ),
      checks = listOf(
        note(
          az = "e-tron modellərində hər servisdə elektrik mühərrikinin alt antifriz qabını boşaltdırıb yoxladın; ID seriyada son proqram təminatı yenilənməsini yoxlayın.",
          tr = "e-tron'da her bakımda motor altı soğutma tahliye kabını kontrol ettirin; ID serisinde güncel yazılımı doğrulayın.",
          ru = "На Audi e-tron при каждом ТО проверяйте/сливайте контрольный бачок антифриза у электромоторов!",
          ar = "في أودي e-tron افحص وأفرغ علبة تصريف التبريد السفلية للمحرك الكهربائي مع كل صيانة!",
          en = "Audi e-tron: inspect/drain the rear motor coolant catch tank at every service; MEB: apply latest OTA/dealer software.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = if (year in 2008..2015)
            "EA888 Gen2 / EA111 (1.2/1.4/1.8/2.0 TSI): Yüksək yağ sərfiyyatı (porşen halqaları), QRM zəncirinin atması/uzanması, plastik su nasosu sızması və PCV membranı."
          else
            "EA888 Gen3 / EA211 (1.4/1.5/2.0 TSI): Termostat/su nasosu gövdəsinin (~70 min km) antifriz buraxması, giriş klapanlarında kurum və 1.4/1.5 turbo aktüatorun tutulması.",
          tr = if (year in 2008..2015)
            "EA888 Gen2 / EA111 TSI: Yüksek yağ yakma, zincir uzaması/atlaması, plastik devirdaim kaçağı ve PCV diyaframı."
          else
            "EA888 Gen3 / EA211 TSI: Termostat/devirdaim gövdesi su kaçağı, emme supap kurumu ve turbo aktüatör sıkışması.",
          ru = if (year in 2008..2015)
            "EA888 Gen2 / EA111: сильный масложор (поршневая), растяжение цепи ГРМ с перескоком, течь помпы и мембрана ВКГ."
          else
            "EA888 Gen3 / EA211 (1.4/2.0 TSI): течь пластикового модуля термостата/помпы к 70 тыс. км, нагар на впуске и закисание тяги актуатора турбины.",
          ar = "محركات TSI/TFSI (أودي/فولكس واجن/سكودا): تهريب طرمبة المياه والترموستات البلاستيكي، استهلاك الزيت (2008–2015)، وتراكم الكربون.",
          en = "TSI/TFSI: EA888 Gen3 thermostat/water-pump housing coolant leak (~70k km), intake valve carbon; Gen2 piston-ring oil burn & chain tensioner.",
        ),
        if (transmission == TransmissionType.DCT || "golf" in md || "passat" in md || "octavia" in md || "jetta" in md || "a3" in md || "leon" in md || "polo" in md) note(
          az = "DSG DQ200 (7-pilləli quru cüt mufta): Mexatronik akkumulyator gövdəsində mikroçat (P17BF/P189C xətası — maşın neytrala düşür) və tıxacda mufta titrəməsi.",
          tr = "DSG DQ200 (7 İleri Kuru): Mekatronik basınç tüpü çatlaması (vites boşa düşme arızası) ve trafikte kavrama titremesi.",
          ru = "DSG DQ200 (сухая 7-ступ.): трещина плиты гидроаккумулятора мехатроника (ошибка P17BF!) и износ сцепления в пробках; на Aisin 6AT — перегрев гидроблока без замены масла.",
          ar = "قير DSG DQ200 الجاف: تشقق قاعدة الميكاترونيك (P17BF) وتآكل الكلتش في الزحام الشديد.",
          en = "DQ200 7-speed dry DSG: mechatronic accumulator housing crack (P17BF loss of pressure) and dual-clutch pack shudder.",
        ) else note(
          az = "Haldex tam ötürücü nasosu torununun tutulması (Tiguan/Q3/Q5/Kodiaq arxa təkərləri itirir), elektrik baqaj dayaqları və arxa əyləc supportu.",
          tr = "Haldex 4x4 pompa süzgeci tıkanması (arka çekişin kesilmesi) ve elektrikli bagaj amortisörleri.",
          ru = "Забитая сетка насоса Haldex (пропадает полный привод), отказы актуатора лючка бензобака и стуки задней подвески.",
          ar = "انسداد فلتر مضخة الدفع الرباعي Haldex (فقدان الدفع الخلفي)، وعطل قفل غطاء البنزين.",
          en = "Haldex AWD pump screen clogging (drops AWD to FWD) and fuel-door actuator failures.",
        ),
      ),
      checks = listOf(
        note(
          az = "DSG DQ200-də gücləndirilmiş təmir akkumulyatoru (Kinergo) qoyulubsa uzun ömürlüdür; Haldex filtri/yağını 40 min km-də, yağı isə 7.500 km-də (VW 504/502) dəyişin.",
          tr = "DQ200 mekatronik basınç kontrolü yaptırın; Haldex yağ+filtresini 40.000 km'de, motor yağını 8.000 km'de yenileyin.",
          ru = "В DQ200 проверяйте давление гидроаккумулятора; меняйте масло в Haldex с промывкой сетки каждые 40 тыс. км.",
          ar = "افحص ضغط الميكاترونيك في DQ200، ونظف مصفاة وبدّل زيت Haldex كل 40 ألف كم.",
          en = "Monitor DQ200 accumulator pressure (reinforced repair kit available); clean Haldex pump screen every 40k km.",
        ),
      ),
    )
  }

  private fun opelInsight(md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "Opel Ecotec (Astra / Corsa / Insignia / Mokka / Zafira): Yağ soyuducunun (teploobmennik) araqatlarının partlaması (antifriz çəninə yağ qarışır!), plastik termostat və A14NET klapan qapağı membranı.",
        tr = "Opel Ecotec (Astra/Corsa/Insignia/Mokka): Yağ soğutucu conta patlaması (suya yağ karışması), plastik termostat gövdesi ve 1.4T/1.6T külbütör kapağı membranı.",
        ru = "Opel (Astra/Insignia/Mokka/Corsa): пробой прокладок теплообменника (масло в антифризе!), трещины пластикового термостата/тройника и мембрана ВКГ в клапанной крышке (свист!).",
        ar = "أوبل (أسترا/إنسينيا/موكا): تلف وجيه مبرد الزيت (اختلاط الزيت بالماء!)، تشقق كوع الحرارة البلاستيكي، وتلف غطاء البلوف (صوت صفير).",
        en = "Ecotec 1.4T/1.6/1.8: oil-cooler gasket failure mixing oil into coolant, brittle thermostat/coolant outlet, and valve cover PCV diaphragm whistle.",
      ),
      if (fuel == FuelType.DIESEL || "insignia" in md || "astra" in md) note(
        az = "Insignia/Astra 2.0 CDTI: Karter yağ nasosunun rezin halqasının (O-ring) sərtləşməsi -> soyuqda 'Yağ təzyiqi aşağıdır!' xəbərdarlığı (bəzən şatun sıradan çıxır!); M32 mexaniki qutuda podşipnik.",
        tr = "2.0 CDTI (Insignia/Astra): Karter emiş borusu O-ring sertleşmesi ('Yağ Basıncı Düşük' uyarısı -> yatak riski!) ve M32 6 ileri manuel şanzıman rulman uğultusu.",
        ru = "2.0 CDTI (Insignia/Astra): дубеет резиновое колечко маслоприёмника в поддоне (падение давления масла -> проворот вкладышей!), а на МКПП M32 гудят подшипники.",
        ar = "ديزل 2.0 CDTI (إنسينيا/أسترا): تصلب جلدة شخال الزيت بالكارتير (انخفاض ضغط الزيت!) وطنين رمان قير M32.",
        en = "2.0 CDTI (Insignia/Astra): oil pickup O-ring seal hardening (low oil pressure warning at cold start -> bearing risk!) & M32 manual bearing wear.",
      ) else note(
        az = "1.4 Turbo (A14NET) porşen arakəsmələrinin detonasiyadan qırılması (aşağı dövrdə qaz verəndə + zəif benzin), şüşəqaldıran və modul babin (alovlanma kasseti).",
        tr = "1.4 Turbo A14NET'te düşük devir vuruntusu kaynaklı piston sekman kanalı kırılması ve tek parça ateşleme bobini modülü arızası.",
        ru = "На 1.4 Turbo (A14NET) риск разрушения перегородок поршней от детонации на 92-м бензине и пробой модуля зажигания.",
        ar = "في 1.4 تيربو خطر كسر البساتم عند استخدام بنزين منخفض الأوكتان (92)، وأعطال موبينة الإشعال الموحدة.",
        en = "1.4T A14NET LSPI piston-land cracking on low-octane fuel, coil-pack cassette misfires, and cooling fan resistor faults.",
      ),
    ),
    checks = listOf(
      note(
        az = "Genişlənmə çənində yağ ləkəsi varsa yağ soyuducunu yığdırın; 1.4T-də yalnız 95 benzin + Dexos1 Gen2/Gen3 yağ tökün; 2.0 CDTI-da karter O-ringini dərhal dəyişin.",
        tr = "Su kabında yağ izi kontrolü yapın; 1.4T'de 95 oktan + Dexos1 yağ kullanın; 2.0 CDTI'da karter emiş O-ringini yenileyin.",
        ru = "В 1.4T заливайте только 95 бензин и масло Dexos1 Gen2/3; в 2.0 CDTI срочно замените уплотнительное кольцо маслонасоса в поддоне!",
        ar = "استخدم بنزين 95 وزيت Dexos1 Gen2 لـ 1.4T، واستبدل جلدة شخال الزيت فوراً في ديزل 2.0 CDTI.",
        en = "Use 95+ RON fuel & Dexos1 Gen2/3 on 1.4T to prevent LSPI; proactively replace 2.0 CDTI oil-pickup O-ring.",
      ),
    ),
  )

  private fun renaultDaciaInsight(md: String, fuel: FuelType, transmission: TransmissionType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if (fuel == FuelType.DIESEL) note(
        az = "1.5 dCi (K9K — Megane/Clio/Duster/Logan): Köhnə Delphi sistemlərdə yanacaq nasosunun metal yonqar atması (yeni Continental daha dözümlüdür), 150 min km-də şatun yastıqları (vkladış) və DPF.",
        tr = "1.5 dCi (K9K): Eski Delphi pompalarda talaş atma, 150.000 km'de krank/kol yatağı (burç) değişim ihtiyacı ve EGR/DPF kurumlanması.",
        ru = "1.5 dCi (K9K): износ шатунных вкладышей к 150 тыс. км (обязательная профилактическая замена!), стружка в старых ТНВД Delphi и забивка DPF.",
        ar = "ديزل 1.5 dCi: تآكل سبائك المحرك حول 150 ألف كم (يُنصح بتغييرها وقائياً)، وانسداد DPF/EGR.",
        en = "1.5 dCi K9K: preventive rod-bearing replacement around 150k km, early Delphi fuel pump metal shavings, and EGR/DPF soot.",
      ) else if ("koleos" in md || "kaptur" in md || "arkana" in md || "fluence" in md) note(
        az = "Koleos / Arkana / Fluence / Kaptur: JATCO CVT (JF011E/JF015E) qızması və 1.3 TCe (H5Ht) mühərrikdə qısa sürüşdə yağa benzin qarışması / plastik termostat korpusu.",
        tr = "Koleos / Arkana / Fluence: JATCO CVT şanzıman ısınması; 1.3 TCe'de plastik termostat gövdesi çatlaması.",
        ru = "Koleos / Arkana / Fluence: вариатор JATCO CVT (требует замены масла каждые 40 тыс. км); на 1.3 TCe — хрупкий пластиковый корпус термостата.",
        ar = "كوليوس / فلوانس / أركانا: حرارة قير JATCO CVT، وتشقق كوع الحرارة البلاستيكي في محرك 1.3 TCe.",
        en = "JATCO CVT overheating without 40k km NS-3 service; 1.3 TCe plastic thermostat housing crack; DP0/AL4 solenoid wear on older autos.",
      ) else note(
        az = "Logan / Sandero / Duster / Megane: DP0/AL4 4AT qutularda təzyiq klapanı xətası (zərbə + qəza rejimi), ön qapı kilit naqilləri, alt şar dayaqları və 1.2 TCe (H5Ft) yağ yemə.",
        tr = "Logan / Duster / Megane: DP0/AL4 şanzıman selenoid valfi arızası, 1.2 TCe'de yüksek yağ tüketimi ve ön salıncak burçları.",
        ru = "Logan / Sandero / Duster: на 1.6 K4M/K7M — обрыв ремня ГРМ (гнёт клапаны на 16V!) и течь сальников; на 1.2 TCe — масложор; АКПП DP0 — перегрев и соленоиды.",
        ar = "لوغان / داستر / ميغان: حساس ضغط قير DP0، استهلاك الزيت في 1.2 TCe، وتبديل سير التايمنج في 1.6 بانتظام لتفادي كسر البلوف.",
        en = "1.2 TCe H5Ft oil consumption; DP0/AL4 4AT pressure solenoid faults; K4M 16V timing belt snap risk.",
      ),
    ),
    checks = listOf(
      note(
        az = "1.5 dCi-da 150 min km-də şatun yastıqlarını profilaktik dəyişin; 1.6 benzinlərdə QRM kəmərini 60 min km-də (pompa ilə) dəyişdirin; CVT-də 40 min km qaydasını qoruyun.",
        tr = "1.5 dCi'da 150 bin km'de kol yataklarını önlem olarak değiştirin; triger setini 60.000 km'de yenileyin.",
        ru = "На 1.5 dCi замените шатунные вкладыши к 150 тыс. км; ремень ГРМ на K4M меняйте строго раз в 60 тыс. км.",
        ar = "في ديزل 1.5 dCi بدّل السبائك وقائياً عند 150 ألف كم؛ وبدّل سير التايمنج كل 60 ألف كم في 1.6.",
        en = "1.5 dCi: proactively replace rod bearings around 150k km; 1.6L petrol: strict 60k km timing belt + water pump interval.",
      ),
    ),
  )

  private fun psaInsight(md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if (fuel == FuelType.DIESEL) note(
        az = "Peugeot / Citroen BlueHDi (1.5 DV5 / 1.6 HDi): 1.5 BlueHDi-da (2018–2023) eksantrik vallarını birləşdirən 7mm zəncirin qırılması (#1 ağır risk — 8mm dəsti ilə yenilənməlidir!) və AdBlue urea çən nasosunun xarab olması.",
        tr = "1.5 / 1.6 BlueHDi: 1.5 HDi'da (2018–2023) 7 mm eksantrik zincirinin kopma riski (8 mm güncellemeli set şart!) ve AdBlue tank/pompa arızası.",
        ru = "1.5 / 1.6 BlueHDi: на 1.5 DV5 (2018–2023) рвётся тонкая 7-мм цепь распредвалов (менять на усиленную 8 мм!), а также отказывает насос в баке AdBlue.",
        ar = "ديزل 1.5/1.6 BlueHDi: انقطاع جنزير الكامات الرفيع (7 ملم) في 1.5 HDi (يجب الترقية لـ 8 ملم!) وأعطال خزان/طرمبة AdBlue.",
        en = "1.5 BlueHDi (2018–2023): 7mm camshaft timing chain snap (upgrade to 8mm kit!) and AdBlue urea tank/pump failure.",
      ) else note(
        az = "1.2 PureTech / 1.6 THP (EP6): 1.2 PureTech-də yağın içində işləyən QRM kəmərinin ovulub yağ süzgəcini tutması (mühərrik kilidlənməsi!); 1.6 THP-də zəncir, TNVD və yağ yemə.",
        tr = "1.2 PureTech / 1.6 THP: 1.2 PureTech'te yağ içi triger kayışının eriyip yağ süzgecini tıkaması (kritik!); 1.6 THP'de zincir, yakıt pompası ve sübap lastiği.",
        ru = "1.2 PureTech / 1.6 THP: на 1.2 PureTech «мокрый» ремень ГРМ крошится и забивает маслоприёмник (клин ДВС!); на 1.6 THP — цепь, ТНВД и закоксовка!",
        ar = "1.2 PureTech / 1.6 THP: تفتت سير التايمنج المغمور بالزيت في 1.2 وسد شخال الزيت! وفي 1.6 THP جنزير الصدر وطرمبة الضغط العالي.",
        en = "1.2 PureTech wet-belt shredding clogging the oil strainer! 1.6 THP (EP6) timing chain stretch, HPFP failure, and heavy intake carbon.",
      ),
    ),
    checks = listOf(
      note(
        az = "1.2 PureTech-də yağ qapağından kəmərin enini yoxlayın (çat varsa dərhal dəyişin + karter süzgəcini yuyun) və yalnız PSA B71 2297/2312 yağ istifadə edin.",
        tr = "1.2 PureTech'te yağ dolum kapağından kayış çatlağını her bakımda kontrol edin; sadece PSA onaylı (B71) yağ kullanın.",
        ru = "На 1.2 PureTech осматривайте ремень через заливную горловину на каждом ТО (замена раз в 60 тыс. км + чистка поддона!); на 1.5 HDi проверьте отзыв по 8-мм цепи.",
        ar = "افحص سير التايمنج من غطاء الزيت في 1.2 PureTech مع كل صيانة واستخدم زيت PSA المعتمد فقط؛ وتأكد من تحديث جنزير 8 ملم في ديزل 1.5.",
        en = "Check PureTech belt width through filler neck at every service, clean sump screen on replacement, and check 8mm chain recall on 1.5 HDi.",
      ),
    ),
  )

  private fun italianInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if ("fiat" in mk) note(
        az = "Fiat Egea / Tipo / Doblo / 500: 1.4 Fire benzin mühərriklərində 80 min km sonrası yağ sərfiyyatı (istifadəçi kitabı 5W-40 tələb edir!), 1.3/1.6 MultiJet DPF/zəncir (~120 min km) və Dualogic robot nasosu.",
        tr = "Fiat Egea / Doblo / 500: 1.4 Fire motorlarda yüksek yağ eksiltme riski; 1.3 MultiJet'te zincir sesi ve DPF; Dualogic yarı otomatik robot pompası.",
        ru = "Fiat (Tipo/Egea/Doblo/500): угар масла на 1.4 Fire, растяжение цепи на 1.3 MultiJet к 120 тыс. км, поломки робота Dualogic и задняя балка/стойки.",
        ar = "فيات (إيجيا/تيبو/دوبلو/500): نقص الزيت في 1.4 Fire، ارتخاء جنزير ديزل 1.3 MultiJet وDPF، ومشاكل طرمبة القير الروبوت Dualogic.",
        en = "1.4 Fire petrol engine oil consumption; 1.3/1.6 MultiJet timing chain & DPF soot; Dualogic automated manual pump/accumulator wear.",
      ) else note(
        az = "Alfa Romeo / Maserati / Lancia: Giulia/Stelvio-da elektrik rele/zəif akkumulyatordan yalançı xətalar, 2.0T plastik soyutma təmizləmə vintləri və MultiAir blokunun yağa ekstremal həssaslığı.",
        tr = "Alfa Romeo / Maserati: Düşük akü voltajında çoklu sensör hatası, MultiAir ünitesinin yağ kalitesine aşırı hassasiyeti ve soğutma vidası kaçağı.",
        ru = "Alfa Romeo / Maserati: крайняя чувствительность блока MultiAir к чистоте и допуску масла, слабые пластиковые винты прокачки антифриза и глюки от подсевшего АКБ.",
        ar = "ألفا روميو / مازيراتي: حساسية وحدة MultiAir الشديدة لنوعية ونظافة الزيت، مسامير تنسيم التبريد البلاستيكية، وأعطال حساسات الكهرباء مع ضعف البطارية.",
        en = "MultiAir actuator sensitivity to dirty/wrong oil; weak battery voltage triggering false dash alerts; plastic coolant bleed screws.",
      ),
    ),
    checks = listOf(
      note(
        az = if ("fiat" in mk)
          "1.4 Fire-da yağ səviyyəsini hər 2.000 km-də yoxlayın (Selenia/5W-40 ACEA C3); MultiJet-də soyuqda zəncir səsi varsa gecikdirmədən dəyişin."
        else
          "MultiAir modulunu qorumaq üçün yağı 7.000 km-də tam uyğun spec ilə dəyişin; akkumulyatoru güclü saxlayın.",
        tr = "1.4 Fire'da yağ çubuğunu sık kontrol edin; Alfa/Maserati MultiAir'de orijinal yağ speklerini asla değiştirmeyin.",
        ru = "На 1.4 Fire проверяйте уровень масла каждые 2000 км; на MultiAir меняйте масло строго с нужным допуском раз в 7 тыс. км.",
        ar = "راقب عيار الزيت في فيات 1.4 كل 2000 كم، وفي ألفا/مازيراتي التزم بزيت MultiAir الأصلي كل 7 آلاف كم.",
        en = "Check 1.4 Fire oil dipstick every 2,000 km; use exact OEM oil spec at 7k km intervals on MultiAir engines.",
      ),
    ),
  )

  private fun nordicBritishInsight(mk: String, md: String, fuel: FuelType): ModelAdvisoryInsight = when {
    "volvo" in mk || "saab" in mk -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Volvo (XC40 / XC60 / XC90 / S60 / S90): 2014–2016 Drive-E 2.0T porşen halqalarından yüksək yağ yemə, PCV membran fiti/sızması, T8 hibrid ERAD arxa elektrik mühərriki muftası və XC90 pnevma.",
          tr = "Volvo: 2014–2016 Drive-E 2.0T yüksek yağ tüketimi, PCV karter havalandırma ıslık sesi, T8 hibrit ERAD arka motor kavraması ve Haldex.",
          ru = "Volvo: на 2.0 Drive-E (2014–2016) — жор масла через кольца; на всех — свист мембраны ВКГ, отказ муфты ERAD на T8 и течь угловой передачи / Haldex.",
          ar = "فولفو: استهلاك الزيت في محركات 2.0 Drive-E (2014–2016)، صفير غشاء التبخير PCV، وأعطال المحرك الخلفي ERAD في فئات T8.",
          en = "2014–2016 Drive-E 2.0T oil-ring consumption; whistling PCV oil-trap diaphragm; T8 PHEV rear ERAD clutch & Haldex pump.",
        ),
      ),
      checks = listOf(
        note(
          az = "Aisin 8AT/6AT yağını 60 min km-də, Haldex və arxa reduktor yağını 40 min km-də yeniləyin; T8 hibridlərdə ERAD yağını yoxladın.",
          tr = "Aisin şanzıman yağını 60.000 km'de, Haldex yağını 40.000 km'de yenileyin; PCV diyaframını kontrol ettirin.",
          ru = "Меняйте масло в Aisin каждые 60 тыс. км, в муфте Haldex и редукторе — раз в 40 тыс. км; следите за ремнём ГРМ на Drive-E.",
          ar = "بدّل زيت القير Aisin كل 60 ألف كم وزيت Haldex والدفرنس كل 40 ألف كم.",
          en = "Refresh Aisin ATF every 60k km, clean Haldex pump every 40k km, and inspect timing belt on Drive-E engines.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        if (fuel == FuelType.DIESEL) note(
          az = "Land Rover / Jaguar Ingenium 2.0L Dizel (AJ200D): DPF regenerasiyası zamanı yağa çoxlu dizel qarışması və arxa tərəfdə yerləşən zəncirin 70–110 min km-də qırılması (#1 ağır risk!).",
          tr = "JLR Ingenium 2.0 Dizel: DPF rejenerasyonuyla yağa dizel karışması (yağ seyrelmesi) ve 80–110 bin km'de arka zincir kopması (#1 kritik risk!).",
          ru = "JLR Ingenium 2.0 Diesel (AJ200D): критическое разжижение масла соляркой при прожигах DPF и обрыв задней цепи ГРМ уже к 70–110 тыс. км, плюс отказы турбин!",
          ar = "ديزل لاندروفر / جاغوار 2.0 Ingenium: اختلاط الديزل بالزيت بكثرة أثناء تنظيف DPF وانقطاع الجنزير الخلفي مبكراً (70–110 ألف كم)!",
          en = "Ingenium 2.0L Diesel (CRITICAL): severe oil-fuel dilution from aborted DPF regens + rear timing chain failure at 70k–110k km!",
        ) else note(
          az = "JLR 3.0 V6 SC / 5.0 V8 (AJ126/AJ133): Mühərrikin ön və arxa plastik soyutma borularının (crossover pipes) çatlayıb qəfil antifriz boşaltması (mühərriki yandırır!) və zəncir dartıcısı.",
          tr = "JLR 3.0 V6 / 5.0 V8 Supercharged: Plastik soğutma Y-borularının çatlayıp aniden su boşaltması (hararet riski!) ve zincir gergisi sesi.",
          ru = "JLR 3.0 V6 / 5.0 V8: лопаются пластиковые трубки охлаждения Y-pipe под компрессором (моментальный перегрев ГБЦ!) и износ натяжителей цепи.",
          ar = "جاغوار / رنج روفر (3.0 V6 / 5.0 V8): انفجار أنابيب التبريد البلاستيكية Y-pipe أسفل السوبرتشارج مسببة حرارة مفاجئة للمكينة!",
          en = "AJ126 3.0 SC / AJ133 5.0 V8: brittle plastic coolant crossover Y-pipes bursting suddenly under the supercharger; timing tensioners.",
        ),
        note(
          az = "Range Rover / Discovery pnevma amortizatorları, alt qol oynaqları və qapı kilit/elektrik blokları rütubətə həssasdır.",
          tr = "Havalı süspansiyon körük/kompresör arızaları, alt salıncak burçları ve düşük akü voltajında elektronik uyarılar.",
          ru = "Пневмостойки/компрессор, сайлентблоки передних нижних рычагов (тяжёлая машина) и глюки электроники при просадке АКБ.",
          ar = "أعطال بالونات وكمبروسر الهيدروليك، جلد المقصات السفلية، وحساسية الإلكترونيات لضعف البطارية.",
          en = "Air-suspension struts/compressor leaks, heavy-curb lower control-arm bushings, and voltage-sensitive electronics.",
        ),
      ),
      checks = listOf(
        note(
          az = "3.0/5.0 kompressor modellərdə plastik Y-boruları alüminium boru dəsti ilə dəyişdirin! Ingenium dizeldə yağı hər 6.000 km-də yeniləyin.",
          tr = "V6/V8 modellerde plastik Y-boruları alüminyum tipe çevirin; Ingenium 2.0 dizelde yağı 6.000 km'yi geçirmeyin.",
          ru = "На 3.0/5.0 замените пластиковые трубки охлаждения на металлические (алюминиевые)! На Ingenium 2.0D меняйте масло каждые 6–7 тыс. км.",
          ar = "استبدل أنابيب التبريد البلاستيكية بالألمنيوم في V6/V8؛ وفي ديزل Ingenium 2.0 بدّل الزيت كل 6,000 كم كحد أقصى.",
          en = "Upgrade JLR plastic Y-pipes to cast aluminum! Change Ingenium 2.0D oil strictly every 6,000–7,000 km.",
        ),
      ),
    )
  }

  private fun fordInsight(md: String, year: Int, fuel: FuelType, transmission: TransmissionType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      if (("focus" in md || "fiesta" in md) && year in 2011..2018) note(
        az = "Focus / Fiesta PowerShift (DPS6 quru cüt mufta): TCM idarəetmə blokunun yanması, mufta çəngəllərinin tutulması və sürüşmə/titrəmə (#1 ən yayılmış risk).",
        tr = "Focus / Fiesta PowerShift (DPS6): TCM şanzıman beyni arızası, kavrama çatalı sıkışması ve kalkışta titreme.",
        ru = "Focus / Fiesta PowerShift (DPS6): отказ электронного модуля TCM, заклинивание вилок сцепления и течь сальников первичного вала.",
        ar = "فوكس / فييستا (قير PowerShift DPS6): عطل كمبيوتر القير TCM وتصلب شوكات الكلتش واهتزاز القومة.",
        en = "PowerShift DPS6 dry dual-clutch: TCM module failure, seized clutch forks, and input-shaft seal leaks.",
      ) else if ("explorer" in md || "edge" in md || "taurus" in md) note(
        az = "Explorer / Edge / Taurus (3.5L V6 & AWD): Zəncirlə işləyən DAXİLİ su nasosunun sızaraq antifrizi düz mühərrik yağına qarışdırması (mühərriki məhv edir!) və PTU razdatka yağının qızıb yanması.",
        tr = "Explorer / Edge / Taurus (3.5 V6): Zincir tahrikli iç su pompasının yağa su karıştırması (kritik!) ve PTU arazi kutusunun aşırı ısınması.",
        ru = "Explorer / Edge / Taurus (3.5 V6): внутренняя помпа с приводом от цепи ГРМ льёт антифриз прямо в масло! Плюс перегрев масла в раздатке PTU.",
        ar = "إكسبلورر / إيدج / توروس (3.5 V6): طرمبة المياه الداخلية تهرب ماء الرديتر لداخل زيت المكينة! مع ارتفاع حرارة زيت الدبل PTU.",
        en = "3.5L V6 internal chain-driven water pump leaking coolant into engine oil! Plus AWD PTU transfer unit overheating.",
      ) else note(
        az = "Ford EcoBoost (1.0 / 1.5 / 2.0) & Ranger / F-150: 1.0 EcoBoost 'yaş' kəmərinin yağda dağılması, 1.5/2.0 EcoBoost blokundan silindrə antifriz sızması; 10R80 10AT-da CDF barabanı zərbəsi.",
        tr = "Ford EcoBoost / Ranger / F-150: 1.0'da ıslak triger dağılması, 1.5/2.0'da silindire su kaçağı; 10R80 10 ileri şanzıman CDF burç sarsıntısı.",
        ru = "EcoBoost / Ranger / F-150: облезающий «мокрый» ремень на 1.0, течь антифриза в цилиндры на 1.5/2.0 EcoBoost; толчки 10АКПП 10R80 (втулка барабана CDF).",
        ar = "محركات EcoBoost / F-150: تفتت سير 1.0 المغمور، تسرب سائل التبريد لداخل السلندر في 1.5/2.0، ونتعة القير 10R80.",
        en = "EcoBoost 1.0 wet-belt shredding, 1.5/2.0 open-deck block coolant intrusion into cylinders; 10R80 10AT CDF drum bushing shift flare.",
      ),
    ),
    checks = listOf(
      note(
        az = "3.5 V6-da su nasosu drenaj deşiyindən sızma olub-olmadığını yoxlayın, PTU yağını 40 min km-də dəyişin; 1.0 EcoBoost kəmərini 80 min km-də karterlə birgə təmizlədin.",
        tr = "3.5 V6'da PTU yağını 40.000 km'de yenileyin; 1.0/1.5 EcoBoost'ta onaylı yağ ve erken triger değişimi uygulayın.",
        ru = "На 3.5 AWD меняйте масло в раздатке PTU каждые 35–40 тыс. км; на 1.0 EcoBoost — только спецмасло Ford WSS-M2C948-B и чистка маслоприёмника!",
        ar = "في 3.5 AWD بدّل زيت الدبل PTU كل 40 ألف كم؛ وفي EcoBoost راقب نقص ماء الرديتر واستخدم الزيت المعتمد فقط.",
        en = "Change AWD PTU fluid every 40k km; watch coolant level on EcoBoost 1.5/2.0 and drain/clean oil pickup on 1.0 wet-belt.",
      ),
    ),
  )

  private fun gmInsight(mk: String, md: String, year: Int): ModelAdvisoryInsight = when {
    "tahoe" in md || "suburban" in md || "yukon" in md || "escalade" in md || "silverado" in md || "sierra" in md -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Tahoe / Yukon / Escalade / Silverado (5.3 / 6.2 V8): AFM/DFM silindr söndürmə hidrokompensatorlarının (lifter) ilişib raspredvalı yeməsi, 6L80/8L90 qutu hidrotransformator titrəməsi və MagneRide amortizator sızması.",
          tr = "Tahoe / Yukon / Escalade (5.3/6.2 V8): AFM/DFM iticilerinin (lifter) kilitlenmesi, 6L80/8L90 tork konvertörü titremesi ve MagneRide amortisör masrafı.",
          ru = "Tahoe / Yukon / Escalade / Silverado (V8): заклинивание гидрокомпенсаторов AFM/DFM (съедает распредвал!), износ гидротрансформатора 6L80/8L90 и течь амортизаторов Magnetic Ride.",
          ar = "تاهو / يوكون / إسكاليد / سلفرادو (V8): تعليق تكايات AFM/DFM وإتلاف عمود الكامات، رعشة طنجرة القير 6L80/8L90، ومساعدات الماجنتيك.",
          en = "5.3/6.2 V8 AFM/DFM lifter collapse damaging camshafts; 6L80/8L90 torque-converter shudder; MagneRide strut leaks.",
        ),
      ),
      checks = listOf(
        note(
          az = "Yağı 6.000 km-dən gec dəyişməyin (kompensatorları qoruyur!), 8L90/10L80-də Mobil 1 LV ATF HP mayesi və 6L80 termostat bypass yoxlanışı etdirin.",
          tr = "Lifter sağlığı için yağı 6.000 km'de değiştirin; 6L80/8L90 şanzımanda güncel ATF sıvısını ve soğutma termostatını kontrol edin.",
          ru = "Меняйте масло строго раз в 6 тыс. км (защита гидрокомпенсаторов AFM/DFM!) и обновите масло/термостат АКПП 6L80/8L90.",
          ar = "بدّل الزيت كل 6,000 كم لحماية التكايات، واستخدم زيت القير المحدث مع فحص منظم حرارة القير.",
          en = "Keep strict 6k km oil intervals to protect AFM/DFM lifters and use Mobil 1 LV ATF HP / thermal bypass check on 6L80/8L90.",
        ),
      ),
    )

    "cobalt" in md || "lacetti" in md || "gentra" in md || "nexia" in md || "damas" in md || "spark" in md || "onix" in md || "ravon" in mk || "daewoo" in mk -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Cobalt / Gentra / Nexia / Lacetti / Ravon / Daewoo: Plastik termostat korpusu və genişlənmə çəninin çatlaması, B15D2/F16D3 klapan qapağı tərləməsi, generatorun diod körpüsü və Onix 1.2T 'yaş' kəmər.",
          tr = "Cobalt / Lacetti / Nexia / Ravon / Onix: Plastik genleşme kabı ve termostat çatlaması, kapak contası terlemesi, şarj dinamosu ve Onix 1.2T ıslak triger.",
          ru = "Cobalt / Gentra / Lacetti / Nexia / Ravon: трещины расширительного бачка/термостата, течь клапанной крышки, износ щёток/моста генератора; на Onix 1.2T — «мокрый» ремень ГРМ!",
          ar = "كوبالت / جينترا / نيكسيا / رافون / دايو: تشقق قربة التبريد والترموستات، تهريب غطاء البلوف، ودينمو الشحن؛ وفي أونيكس 1.2T السير المغمور بالزيت.",
          en = "Crack-prone plastic coolant tank & thermostat, valve cover seepage, alternator diode-bridge wear, and Onix 1.2T wet timing belt.",
        ),
      ),
      checks = listOf(
        note(
          az = "6T30 avtomat qutunun yağını hər 40 min km-də dəyişin (zərbələrin qarşısını alır); Onix 1.2T-də yağı 6 min km-də dəyişib kəməri izləyin; əlavə elektrik kütləsini təmizləyin.",
          tr = "6T30 otomatik şanzıman yağını 40.000 km'de yenileyin; soğutma kapağı ve genleşme kabını kontrol altında tutun.",
          ru = "В 6-ступ. АКПП 6T30 меняйте масло каждые 40 тыс. км с контролем уровня (перегрев губит гидроблок!); проверяйте крышку бачка.",
          ar = "بدّل زيت قير 6T30 كل 40 ألف كم وتأكد من سلامة غطاء قربة الرديتر.",
          en = "Service 6T30 6AT fluid every 40k km (heat-sensitive valve body), replace pressurized coolant cap proactively, and monitor Onix wet belt.",
        ),
      ),
    )

    else -> ModelAdvisoryInsight(
      issues = listOf(
        note(
          az = "Cruze / Malibu / Trax / Equinox / Buick (Ecotec 1.4T / 1.5T / 1.8): Plastik su paylayıcı/termostatın qızmadan çatlaması, yağ soyuducu araqatı (yağa su/suya yağ!), klapan qapağı membranı və 6T40 qutu.",
          tr = "Cruze / Malibu / Equinox (1.4T/1.5T): Plastik su çıkışı/termostat çatlaması, yağ soğutucu kaçağı, emme/külbütör PCV valfi ve 6T40 şanzıman.",
          ru = "Cruze / Malibu / Trax / Equinox: течь теплообменника, трещины пластикового тройника охлаждения, мембрана ВКГ (свист + подсос) и 1.5T трещины поршней без 95 бензина.",
          ar = "كروز / ماليبو / إكوينوكس (1.4T/1.5T): تشقق موزعات المياه البلاستيكية، مبرد الزيت، بلف التبخير PCV، وحساسية التيربو للبنزين.",
          en = "1.4T/1.5T Ecotec: brittle plastic water-outlet/thermostat leaks, oil cooler gaskets, integrated PCV intake/cover faults, and 6T40 solenoid wear.",
        ),
      ),
      checks = listOf(
        note(
          az = "Alüminium termostat/su çıxışı (water outlet) yeniləməsi etdirin, antifriz çəninin rəngini izləyin və 6T40 qutu yağını 40–45 min km-də yeniləyin.",
          tr = "Alüminyum su çıkışı/termostat yükseltmesi yapın ve 6T40 şanzıman yağını 45.000 km'de değiştirin.",
          ru = "Установите алюминиевый тройник/термостат вместо пластика, лейте 95-й бензин на турбо и меняйте масло в 6T40 каждые 45 тыс. км.",
          ar = "ركّب كوع تبريد ألمنيوم بدل البلاستيك، استخدم بنزين 95 للتيربو، وبدّل زيت قير 6T40 كل 45 ألف كم.",
          en = "Upgrade plastic water-outlet housing to aluminum, use 95+ RON fuel on turbo trims, and flush 6T40 ATF every 45k km.",
        ),
      ),
    )
  }

  private fun chryslerStellantisInsight(md: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "3.6L Pentastar V6 (Grand Cherokee / Wrangler / Charger / 300 / Pacifica): Mühərrikin V-boşluğundakı plastik yağ filtr-soyuducu gövdəsinin sızması (#1 problem!) və iynəli rokker podşipniklərinin şaqqıltısı.",
        tr = "3.6 Pentastar V6: V-yataktaki plastik yağ filtre/soğutucu gövdesi kaçağı ve külbütör itici rulman sesi ('Pentastar tick').",
        ru = "3.6 Pentastar V6: течь пластикового маслоохладителя в развале блока и выкрашивание роликов рокеров (цокот -> съедает кулачки распредвала!).",
        ar = "محرك 3.6 Pentastar V6: تسرب قاعدة ومبرد الزيت البلاستيكية وسط المكينة وصوت تكايات الصمامات المسبب لتآكل الكامات.",
        en = "3.6L Pentastar V6: leaking plastic oil filter/cooler housing in engine valley and worn rocker-arm needle bearings ('Pentastar tick').",
      ),
      note(
        az = if ("wrangler" in md)
          "Wrangler / Gladiator: Ön körpü 'Death Wobble' (panyar qolu/şar dayaq boşluğu), alüminium qapı menteşəsi oksidləşməsi və su nasosu."
        else
          "5.7L HEMI: Ekzos kollektor boltlarının qırılması (soyuqda taqqıltı), hidrokompensator aşınması və TIPM yanacaq relesi xətaları.",
        tr = if ("wrangler" in md)
          "Wrangler: Ön düzen boşluğundan 'Death Wobble' titremesi ve alüminyum kapı/menteşe korozyonu."
        else
          "5.7 HEMI & Stellantis: Egzoz manifold cıvata kopması, rölanti kaynaklı lifter aşınması ve TIPM sigorta kutusu rölesi.",
        ru = if ("wrangler" in md)
          "Wrangler: эффект «Шимми» (разбитые шаровые/панара) и вспучивание краски на алюминиевых петлях дверей."
        else
          "5.7 HEMI: обрыв шпилек выпускного коллектора, износ распредвала от долгого холостого хода и сбои блока TIPM.",
        ar = "5.7 HEMI / رانجلر: تكسر مسامير الإكزوز، وتآكل الكامات مع الوقوف الطويل؛ وفي رانجلر اهتزاز المقود (Death Wobble).",
        en = "5.7L HEMI broken exhaust manifold bolts & lifter wear from high idle hours; Wrangler track-bar 'Death Wobble' & hinge corrosion.",
      ),
    ),
    checks = listOf(
      note(
        az = "3.6 Pentastar-da plastik soyuducunu alüminium Dorman korpusu ilə əvəz edin; mühərrikdən 'tık-tık' səsi gələrsə klapan qollarını dərhal açdırın.",
        tr = "3.6 V6'da alüminyum yağ soğutucu gövdesine geçin; üstten tıkırtı gelirse eksantriği bozmadan iticileri değiştirin.",
        ru = "На 3.6 Pentastar поставьте алюминиевый корпус маслоохладителя (Dorman)! При малейшем цокоте сразу проверьте рокеры.",
        ar = "في 3.6 استبدل قاعدة مبرد الزيت البلاستيكية بالألمنيوم (Dorman) وافحص التكايات عند سماع أي صوت طقطقة.",
        en = "Upgrade 3.6L oil cooler housing to all-aluminum; catch rocker ticks early before camshaft lobes get scored.",
      ),
    ),
  )

  private fun westernEvInsight(mk: String, md: String): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = if ("tesla" in mk)
          "Tesla Model 3/Y/S/X: Ön üst şassi qollarının (upper control arm) cırıldaması/boşalması, Model S/X yarımoxların (half-shaft) sürətlənmədə titrəməsi, qapı tutacaqları və istilik nasosu (Octovalve) sensoru."
        else
          "$mk ($md): Yüksək çəki səbəbindən şinlərin iç kənarının və asqı qollarının erkən aşınması, 12V akkumulyatorun qəfil boşalması və hava kompressoru/proqram yeniləmələri.",
        tr = if ("tesla" in mk)
          "Tesla: Ön üst salıncak rotili gıcırtısı, ısı pompası sensörleri (kışın kabin ısıtmama), gizli kapı kolu ve Model S/X aks titremesi."
        else
          "$mk ($md): Yüksek batarya ağırlığıyla lastik iç aşınması, 12V akü boşalması ve süspansiyon/yazılım hassasiyeti.",
        ru = if ("tesla" in mk)
          "Tesla: скрип передних верхних рычагов, датчики теплового насоса зимой (пропадает печка!), вибрация приводов на Model S/X и выдвижные ручки."
        else
          "$mk ($md): быстрый износ сайлентблоков/шин от массы авто, разряд 12В батареи и калибровка пневмоподвески.",
        ar = if ("tesla" in mk)
          "تيسلا: صرير المقصات الأمامية العلوية، حساسات مضخة التدفئة شتاءً، ورعشة العكوس في Model S/X، ومقابض الأبواب."
        else
          "$mk ($md): تآكل سريع للإطارات والجلد بسبب الوزن العالي، تفريغ بطارية 12V ومعايرة التعليق الهوائي.",
        en = if ("tesla" in mk)
          "Front upper control-arm ball-joint creaking, winter heat-pump sensor faults, and Model S/X acceleration half-shaft shudder."
        else
          "Heavy-EV bushing & inner-tire wear, 12V wake-drain faults, and air-suspension compressor moisture checks.",
      ),
    ),
    checks = listOf(
      note(
        az = "Qışa hazırlıqda istilik nasosu/12V batareyanı test edin, əyləc supportlarını ildə bir yağladın və şinləri hər 10.000 km-də rotasiya edin.",
        tr = "Fren kaliper pimlerini yıllık yağlayın, lastikleri 10.000 km'de rotasyon yapın ve ısı pompası sensörlerini kış öncesi kontrol edin.",
        ru = "Ежегодно смазывайте суппорты (закисают от рекуперации!), делайте ротацию шин каждые 10 тыс. км и следите за состоянием 12В АКБ.",
        ar = "شحّم مسامير الكاليبرات سنوياً، وبدّل أماكن التواير كل 10 آلاف كم وافحص بطارية 12V.",
        en = "Rotate tires every 10k km, lubricate brake caliper pins yearly (regen corrosion), and monitor 12V battery health.",
      ),
    ),
  )

  private fun exoticInsight(mk: String, fuel: FuelType): ModelAdvisoryInsight = ModelAdvisoryInsight(
    issues = listOf(
      note(
        az = "$mk: Uzun müddət sürülmədikdə batareya və hidravlik əyləc/asqı sistemlərinin (nose lift) sızması, cüt muftalı Getrag 7DCT temperatur sensorları və karbon-keramik əyləc diski qulluğu.",
        tr = "$mk: Düşük kullanımda akü/hidrolik nose-lift kaçağı, Getrag DCT şanzıman sensörleri ve yüksek maliyetli karbon-seramik fren bakımı.",
        ru = "$mk: просадка АКБ без зарядки-подпитки (CTEK), утечки гидроподъёма передней оси (nose lift), датчики DCT Getrag и сохранность карбон-керамики.",
        ar = "$mk: ضعف البطارية عند الوقوف الطويل (استخدم شاحن الصيانة)، تسربات نظام رفع الواجهة، وحساسات قير Getrag DCT.",
        en = "Low-use battery drain, front nose-lift hydraulic leaks, Getrag DCT sensor thermal faults, and carbon-ceramic rotor care.",
      ),
    ),
    checks = listOf(
      note(
        az = "Avtomobil 1 həftədən çox dayanarsa mütləq 'battery tender' qoşun və soyuqda transmissiyanı qızdırmadan yüksək dövr verməyin.",
        tr = "Araç beklerken mutlaka akü koruma şarjı (tender) bağlayın; soğukta DCT'yi zorlamayın.",
        ru = "При стоянке более недели держите подключённой зарядку CTEK/tender и прогревайте масло КПП перед нагрузкой.",
        ar = "وصّل شاحن الحفاظ على البطارية عند الوقوف لأكثر من أسبوع ولا تضغط على القير قبل تسخين الزيت.",
        en = "Keep vehicle on a trickle charger when parked and warm engine & DCT oils fully before high-RPM driving.",
      ),
    ),
  )
}
