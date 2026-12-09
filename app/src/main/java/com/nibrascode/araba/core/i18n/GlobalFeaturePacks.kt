package com.nibrascode.araba.core.i18n

import com.nibrascode.araba.core.model.AppLanguage

internal data class SecondaryFeatureLanguagePack(
  val fuelTitle: String,
  val maintTitle: String,
  val repairTitle: String,
  val tireTitle: String,
  val workshopTitle: String,
  val finesTitle: String,
  val searchTitle: String,
  val guideTitle: String,
  val sosTitle: String,
  val healthTitle: String,
  val aiTitle: String,
  val obdTitle: String,
  val carModeTitle: String,
  val quoteAuditTabTitle: String,
  val tireRotationPlannerTitle: String,
  val tireQuickLogRotationBtn: String,
)

internal object GlobalFeaturePacks {
  private val packs: Map<AppLanguage, SecondaryFeatureLanguagePack> = mapOf(
    AppLanguage.GERMAN to SecondaryFeatureLanguagePack(
      "Kraftstoff", "Wartung", "Reparaturen", "Reifen", "Werkstätten", "Bußgelder & Maut",
      "Suche", "Auto-Ratgeber", "Pannenhilfe SOS", "Fahrzeugzustand", "KI-Assistent", "OBD-II Diagnose",
      "Fahrmodus HUD", "KI-Kostenvoranschlag", "Reifenwechsel-Planer", "Rotation jetzt erfassen",
    ),
    AppLanguage.FRENCH to SecondaryFeatureLanguagePack(
      "Carburant", "Entretien", "Réparations", "Pneus", "Garages", "Amendes & Péages",
      "Recherche", "Guide Auto & Huile", "SOS Dépannage", "Santé du véhicule", "Assistant IA", "Diagnostic OBD-II",
      "Mode Conduite HUD", "Audit Devis IA", "Plan Rotation Pneus", "Noter la rotation",
    ),
    AppLanguage.SPANISH to SecondaryFeatureLanguagePack(
      "Combustible", "Mantenimiento", "Reparaciones", "Neumáticos", "Talleres", "Multas y Peajes",
      "Buscar", "Guía Auto y Aceite", "SOS Asistencia", "Estado del coche", "Asistente IA", "Escáner OBD-II",
      "Modo Conducción HUD", "Auditoría Presupuesto IA", "Plan Rotación Llantas", "Registrar rotación",
    ),
    AppLanguage.ITALIAN to SecondaryFeatureLanguagePack(
      "Carburante", "Manutenzione", "Riparazioni", "Pneumatici", "Officine", "Multe e Pedaggi",
      "Cerca", "Guida Auto & Olio", "SOS Stradale", "Salute Veicolo", "Assistente IA", "Diagnosi OBD-II",
      "Modalità Guida HUD", "Verifica Preventivo IA", "Piano Rotazione Gomme", "Registra rotazione",
    ),
    AppLanguage.PORTUGUESE to SecondaryFeatureLanguagePack(
      "Combustível", "Manutenção", "Reparos", "Pneus", "Oficinas", "Multas e Pedágios",
      "Buscar", "Guia Auto & Óleo", "SOS Estrada", "Saúde do Carro", "Assistente IA", "Scanner OBD-II",
      "Modo Direção HUD", "Auditoria Orçamento IA", "Plano Rodízio Pneus", "Registrar rodízio",
    ),
    AppLanguage.CHINESE to SecondaryFeatureLanguagePack(
      "燃油记录", "保养计划", "维修记录", "轮胎管理", "维修厂", "违章与路费",
      "全站搜索", "养车与机油指南", "道路救援", "车辆健康", "AI 诊断助手", "OBD-II 诊断",
      "驾驶模式 HUD", "AI 报价审核", "轮胎换位计划", "立即记录换位",
    ),
    AppLanguage.JAPANESE to SecondaryFeatureLanguagePack(
      "給油記録", "メンテナンス", "修理履歴", "タイヤ管理", "整備工場", "反則金・ETC",
      "検索", "オイル・症状ガイド", "緊急SOS", "車両コンディション", "AI アシスタント", "OBD-II 診断",
      "ドライブモード HUD", "AI 見積査定", "ローテーション計画", "今すぐローテ記録",
    ),
    AppLanguage.KOREAN to SecondaryFeatureLanguagePack(
      "주유 기록", "정비 일정", "수리 내역", "타이어 관리", "정비소", "과태료 & 톨게이트",
      "검색", "차량·오일 가이드", "긴급출동 SOS", "차량 건강도", "AI 정비 비서", "OBD-II 진단",
      "드라이브 모드 HUD", "AI 견적 점검", "타이어 위치교환", "위치교환 기록",
    ),
    AppLanguage.PERSIAN to SecondaryFeatureLanguagePack(
      "سوخت", "سرویس دوره‌ای", "تعمیرات", "لاستیک‌ها", "تعمیرگاه‌ها", "جرایم و عوارض",
      "جستجو", "راهنمای روغن و علائم", "امداد جاده‌ای", "سلامت خودرو", "دستیار هوش مصنوعی", "عیب‌یابی OBD-II",
      "حالت رانندگی HUD", "بررسی پیش‌فاکتور AI", "برنامه چرخش لاستیک", "ثبت چرخش لاستیک",
    ),
    AppLanguage.HINDI to SecondaryFeatureLanguagePack(
      "ईंधन", "सर्विस", "मरम्मत", "टायर", "वर्कशॉप", "चालान और टोल",
      "खोजें", "ऑयल और लक्षण गाइड", "रोडसाइड SOS", "वाहन स्वास्थ्य", "AI सहायक", "OBD-II स्कैन",
      "कार मोड HUD", "AI कोट ऑडिट", "टायर रोटेशन प्लान", "रोटेशन दर्ज करें",
    ),
    AppLanguage.UKRAINIAN to SecondaryFeatureLanguagePack(
      "Пальне", "ТО і сервіс", "Ремонти", "Шини", "Автосервіси", "Штрафи та оплати",
      "Пошук", "Довідник олив і симптомів", "Екстрена допомога", "Стан авто", "ШІ-асистент", "OBD-II діагностика",
      "Режим водія HUD", "ШІ-перевірка кошторису", "План ротації шин", "Записати ротацію",
    ),
    AppLanguage.POLISH to SecondaryFeatureLanguagePack(
      "Paliwo", "Serwis", "Naprawy", "Opony", "Warsztaty", "Mandaty i Opłaty",
      "Szukaj", "Poradnik Olej i Objawy", "Pomoc Drogowa", "Stan Pojazdu", "Asystent AI", "Diagnostyka OBD-II",
      "Tryb Jazdy HUD", "Audyt Wyceny AI", "Plan Rotacji Opon", "Zapisz rotację teraz",
    ),
    AppLanguage.DUTCH to SecondaryFeatureLanguagePack(
      "Brandstof", "Onderhoud", "Reparaties", "Banden", "Garages", "Boetes & Tol",
      "Zoeken", "Auto- & Oliegids", "Pechhulp SOS", "Voertuigstatus", "AI-Assistent", "OBD-II Diagnose",
      "Rijmodus HUD", "AI Offertecontrole", "Bandenwissel Planner", "Rotatie nu opslaan",
    ),
    AppLanguage.SWEDISH to SecondaryFeatureLanguagePack(
      "Bränsle", "Service", "Reparationer", "Däck", "Verkstäder", "Böter & Avgifter",
      "Sök", "Bil- & Oljeguide", "Vägassistans", "Fordonsstatus", "AI-Assistent", "OBD-II Diagnos",
      "Körläge HUD", "AI Offertgranskning", "Däckskiftesplan", "Logga rotation nu",
    ),
    AppLanguage.NORWEGIAN to SecondaryFeatureLanguagePack(
      "Drivstoff", "Service", "Reparasjoner", "Dekk", "Verksteder", "Bøter & Bom",
      "Søk", "Bil- & Oljeguide", "Veihjelp SOS", "Biltilstand", "AI-Assistent", "OBD-II Diagnose",
      "Kjøremodus HUD", "AI Tilbudssjekk", "Dekkrotasjonsplan", "Logg rotasjon nå",
    ),
    AppLanguage.DANISH to SecondaryFeatureLanguagePack(
      "Brændstof", "Service", "Reparationer", "Dæk", "Værksteder", "Bøder & Vejafgift",
      "Søg", "Bil- & Olieguide", "Vejhjælp SOS", "Biltilstand", "AI-Assistent", "OBD-II Diagnose",
      "Køretilstand HUD", "AI Tilbudstjek", "Dækrotationsplan", "Registrer rotation nu",
    ),
    AppLanguage.FINNISH to SecondaryFeatureLanguagePack(
      "Polttoaine", "Huolto", "Korjaukset", "Renkaat", "Korjaamot", "Sakot & Maksut",
      "Haku", "Öljy- & Oireopas", "Tiepalvelu SOS", "Auton Kunto", "AI-Avustaja", "OBD-II Diagnoosi",
      "Ajotila HUD", "AI Tarjoustarkistus", "Renkaiden kierto-opas", "Kirjaa kierto nyt",
    ),
    AppLanguage.CZECH to SecondaryFeatureLanguagePack(
      "Palivo", "Údržba", "Opravy", "Pneumatiky", "Servisy", "Pokuty a Mýto",
      "Hledat", "Průvodce oleji", "Asistence SOS", "Stav vozidla", "AI Asistent", "OBD-II Diagnostika",
      "Jízdní režim HUD", "AI Kontrola rozpočtu", "Plán rotace pneu", "Zapsat rotaci pneu",
    ),
    AppLanguage.SLOVAK to SecondaryFeatureLanguagePack(
      "Palivo", "Údržba", "Opravy", "Pneumatiky", "Servisy", "Pokuty a Mýto",
      "Hľadať", "Sprievodca olejmi", "Asistencia SOS", "Stav vozidla", "AI Asistent", "OBD-II Diagnostika",
      "Jazdný režim HUD", "AI Kontrola cenovej ponuky", "Plán rotácie pneu", "Zapísať rotáciu teraz",
    ),
    AppLanguage.ROMANIAN to SecondaryFeatureLanguagePack(
      "Combustibil", "Întreținere", "Reparații", "Anvelope", "Service-uri", "Amenzi și Taxe",
      "Căutare", "Ghid Ulei și Simptome", "Asistență SOS", "Starea Mașinii", "Asistent AI", "Diagnoză OBD-II",
      "Mod Condus HUD", "Audit Deviz AI", "Plan Rotație Anvelope", "Înregistrează rotația",
    ),
    AppLanguage.HUNGARIAN to SecondaryFeatureLanguagePack(
      "Üzemanyag", "Karbantartás", "Javítások", "Gumiabroncsok", "Szervizek", "Bírságok és Díjak",
      "Keresés", "Olaj- és Hibakalauz", "Segélyszolgálat", "Járműállapot", "AI Asszisztens", "OBD-II Diagnosztika",
      "Vezetési mód HUD", "AI Árajánlat Ellenőrző", "Gumicsere Tervező", "Forgatás rögzítése",
    ),
    AppLanguage.GREEK to SecondaryFeatureLanguagePack(
      "Καύσιμα", "Συντήρηση", "Επισκευές", "Ελαστικά", "Συνεργεία", "Κλήσεις & Διόδια",
      "Αναζήτηση", "Οδηγός Λαδιών", "Οδική Βοήθεια", "Υγεία Οχήματος", "Βοηθός AI", "Διάγνωση OBD-II",
      "Λειτουργία Οδήγησης HUD", "Έλεγχος Προσφοράς AI", "Πλάνο Εναλλαγής Ελαστικών", "Καταγραφή εναλλαγής",
    ),
    AppLanguage.BULGARIAN to SecondaryFeatureLanguagePack(
      "Гориво", "Поддръжка", "Ремонти", "Гуми", "Сервизи", "Глоби и Такси",
      "Търсене", "Наръчник Масла", "Пътна Помощ", "Състояние на колата", "AI Асистент", "OBD-II Диагностика",
      "Режим Шофиране HUD", "AI Одит на Оферта", "План Ротация на Гуми", "Запиши ротация сега",
    ),
    AppLanguage.CROATIAN to SecondaryFeatureLanguagePack(
      "Gorivo", "Održavanje", "Popravci", "Gume", "Servisi", "Kazne i Cestarine",
      "Pretraga", "Vodič ulja i kvarova", "Pomoć na cesti", "Stanje vozila", "AI Asistent", "OBD-II Dijagnostika",
      "Način vožnje HUD", "AI Provjera Ponude", "Plan Rotacije Guma", "Zabilježi rotaciju",
    ),
    AppLanguage.SERBIAN to SecondaryFeatureLanguagePack(
      "Гориво", "Одржавање", "Поправке", "Гуме", "Сервиси", "Казне и Путарине",
      "Претрага", "Водич уља и кварова", "Помоћ на путу", "Стање возила", "AI Асистент", "OBD-II Дијагностика",
      "Режим вожње HUD", "AI Провера Понуде", "План Ротације Гума", "Сачувај ротацију",
    ),
    AppLanguage.UZBEK to SecondaryFeatureLanguagePack(
      "Yoqilgʻi", "Texnik xizmat", "Taʼmirlash", "Shinalar", "Servislar", "Jarima va Toʻlovlar",
      "Qidiruv", "Moy va Alomatlar Qoʻllanmasi", "Yoʻl yordami SOS", "Avtomobil holati", "AI Yordamchi", "OBD-II Diagnostika",
      "Haydash Rejimi HUD", "AI Smeta Tekshiruvi", "Shina Rotatsiyasi Rejasi", "Rotatsiyani saqlash",
    ),
    AppLanguage.KAZAKH to SecondaryFeatureLanguagePack(
      "Отын", "Техникалық қызмет", "Жөндеу", "Дөңгелектер", "Автосервистер", "Айыппұлдар мен Төлемдер",
      "Іздеу", "Май және Белгілер анықтамалығы", "Жол көмегі SOS", "Көлік жағдайы", "AI Көмекші", "OBD-II Диагностика",
      "Жүргізу режимі HUD", "AI Смета Аудиті", "Дөңгелек ротация жоспары", "Ротацияны белгілеу",
    ),
    AppLanguage.GEORGIAN to SecondaryFeatureLanguagePack(
      "საწვავი", "მოვლა და სერვისი", "შეკეთება", "საბურავები", "სახელოსნოები", "ჯარიმები",
      "ძებნა", "ზეთისა და სიმპტომების გზამკვლევი", "საგზაო დახმარება", "ავტომობილის მდგომარეობა", "AI ასისტენტი", "OBD-II დიაგნოსტიკა",
      "მართვის რეჟიმი HUD", "AI შეფასების აუდიტი", "საბურავების როტაციის გეგმა", "როტაციის ჩაწერა",
    ),
    AppLanguage.KYRGYZ to SecondaryFeatureLanguagePack(
      "Күйүүчү май", "Техтейлөө", "Оңдоо", "Дөңгөлөктөр", "Унаа устаканалары", "Айып пулдар",
      "Издөө", "Май жана Белгилер", "Жол жардамы SOS", "Унаа абалы", "AI Жардамчы", "OBD-II Диагностика",
      "Айдоо режими HUD", "AI Смета текшерүү", "Дөңгөлөк алмаштыруу планы", "Ротацияны каттоо",
    ),
    AppLanguage.TURKMEN to SecondaryFeatureLanguagePack(
      "Ýangyç", "Tehniki hyzmat", "Bejergi", "Tekerler", "Ussahanalar", "Jerimeler",
      "Gözleg", "Ýag we Alamatar Gid", "Ýol kömegi SOS", "Awtoulag ýagdaýy", "AI Kömekçi", "OBD-II Anyklaýyş",
      "Sürüji Rejimi HUD", "AI Bahany Barlamak", "Teker Çalyşyk Meýilnamasy", "Rotasiýany ýazga al",
    ),
    AppLanguage.INDONESIAN to SecondaryFeatureLanguagePack(
      "Bahan Bakar", "Perawatan", "Perbaikan", "Ban", "Bengkel", "Tilang & Tol",
      "Cari", "Panduan Oli & Gejala", "Darurat Jalan", "Kesehatan Mobil", "Asisten AI", "Diagnostik OBD-II",
      "Mode Berkendara HUD", "Audit Estimasi AI", "Rencana Rotasi Ban", "Catat Rotasi Sekarang",
    ),
    AppLanguage.MALAY to SecondaryFeatureLanguagePack(
      "Bahan Api", "Servis", "Pembaikan", "Tayar", "Bengkel", "Saman & Tol",
      "Carian", "Panduan Minyak & Gejala", "Bantuan Jalanan", "Kesihatan Kereta", "Pembantu AI", "Diagnostik OBD-II",
      "Mod Pemanduan HUD", "Audit Sebut Harga AI", "Pelan Putaran Tayar", "Rekod Putaran Kini",
    ),
    AppLanguage.VIETNAMESE to SecondaryFeatureLanguagePack(
      "Nhiên liệu", "Bảo dưỡng", "Sửa chữa", "Lốp xe", "Gara đối tác", "Phạt nguội & Phí",
      "Tìm kiếm", "Cẩm nang Dầu & Triệu chứng", "Cứu hộ SOS", "Tình trạng xe", "Trợ lý AI", "Chẩn đoán OBD-II",
      "Chế độ lái HUD", "Kiểm toán báo giá AI", "Lịch đảo lốp xe", "Ghi nhận đảo lốp",
    ),
    AppLanguage.THAI to SecondaryFeatureLanguagePack(
      "น้ำมันเชื้อเพลิง", "บำรุงรักษา", "ซ่อมแซม", "ยางรถยนต์", "อู่ซ่อมรถ", "ค่าปรับและทางด่วน",
      "ค้นหา", "คู่มือน้ำมันและอาการ", "ช่วยเหลือฉุกเฉิน", "สุขภาพรถ", "ผู้ช่วย AI", "สแกน OBD-II",
      "โหมดขับขี่ HUD", "ตรวจใบเสนอราคา AI", "แผนสลับยาง", "บันทึกการสลับยาง",
    ),
    AppLanguage.HEBREW to SecondaryFeatureLanguagePack(
      "דלק", "תחזוקה", "תיקונים", "צמיגים", "מוסכים", "קנסות ואגרות",
      "חיפוש", "מדריך שמנים ותקלות", "חילוץ דרך SOS", "בריאות הרכב", "עוזר AI", "אבחון OBD-II",
      "מצב נהיגה HUD", "בדיקת הצעת מחיר AI", "תוכנית רוטציית צמיגים", "תיעוד רוטציה עכשיו",
    ),
    AppLanguage.URDU to SecondaryFeatureLanguagePack(
      "ایندھن", "دیکھ بھال", "مرمت", "ٹائر", "ورکشاپس", "جرمانے اور ٹول",
      "تلاش کریں", "تیل اور علامات گائیڈ", "سڑک ہنگامی مدد", "گاڑی کی صحت", "AI اسسٹنٹ", "OBD-II تشخیص",
      "کار موڈ HUD", "AI لاگت آڈٹ", "ٹائر روٹیشن پلان", "روٹیشن محفوظ کریں",
    ),
    AppLanguage.BENGALI to SecondaryFeatureLanguagePack(
      "জ্বালানি", "রক্ষণাবেক্ষণ", "মেরামত", "টায়ার", "ওয়ার্কশপ", "জরিমানা ও টোল",
      "খুঁজুন", "অয়েল ও লক্ষণ গাইড", "জরুরি সাহায্য", "গাড়ির স্বাস্থ্য", "AI সহকারী", "OBD-II ডায়াগনস্টিক",
      "কার মোড HUD", "AI খরচ যাচাই", "টায়ার রোটেশন প্ল্যান", "রোটেশন লগ করুন",
    ),
    AppLanguage.SWAHILI to SecondaryFeatureLanguagePack(
      "Mafuta", "Matengenezo", "Ukarabati", "Matairi", "Karakana", "Faini na Ada",
      "Tafuta", "Mwongozo wa Vilainishi", "Msaada wa Barabarani", "Afya ya Gari", "Msaidizi wa AI", "Uchunguzi OBD-II",
      "Hali ya Kuendesha HUD", "Ukaguzi wa Bei AI", "Mpango wa Mzunguko wa Matairi", "Rekodi Mzunguko",
    ),
    AppLanguage.CHINESE_TRADITIONAL to SecondaryFeatureLanguagePack(
      "加油記錄", "保養計畫", "維修紀錄", "輪胎管理", "維修廠", "罰單與通行費",
      "搜尋", "機油與症狀指南", "道路救援", "車輛健康度", "AI 診斷助理", "OBD-II 診斷",
      "駕駛模式 HUD", "AI 報價審核", "輪胎對調計畫", "立即記錄對調",
    ),
    AppLanguage.BELARUSIAN to SecondaryFeatureLanguagePack(
      "Паліва", "ТА і сэрвіс", "Рамонт", "Шыны", "СТА і майстэрні", "Штрафы і дарогі",
      "Пошук", "Даведнік алеяў і сімптомаў", "Дапамога SOS", "Стан аўто", "AI-памочнік", "OBD-II дыягностыка",
      "Рэжым кіроўцы HUD", "AI-праверка каштарысу", "План ратацыі шын", "Запісаць ратацыю",
    ),
    AppLanguage.TAJIK to SecondaryFeatureLanguagePack(
      "Сӯзишворӣ", "Нигоҳдорӣ", "Таъмир", "Шинаҳо", "Устохонаҳо", "Ҷарима ва роҳпулӣ",
      "Ҷустуҷӯ", "Роҳнамои равған ва аломатҳо", "Кӯмаки SOS", "Ҳолати мошин", "Ёвари AI", "Ташхиси OBD-II",
      "Ҳолати ронанда HUD", "Санҷиши нархнома AI", "Нақшаи ивази шина", "Сабти ивази шина",
    ),
    AppLanguage.TATAR to SecondaryFeatureLanguagePack(
      "Ягулык", "Хезмәт күрсәтү", "Төзекләндерү", "Шиналар", "Автосервислар", "Штрафлар һәм түләүләр",
      "Эзләү", "Май һәм билгеләр белешмәсе", "Юл ярдәме SOS", "Машина хәле", "AI ярдәмче", "OBD-II диагностика",
      "Йөртү режимы HUD", "AI бәя тикшерү", "Шина алыштыру планы", "Алыштыруны теркәү",
    ),
    AppLanguage.ESTONIAN to SecondaryFeatureLanguagePack(
      "Kütus", "Hooldus", "Remont", "Rehvid", "Töökojad", "Trahvid ja teemaks",
      "Otsi", "Õli ja sümptomite teejuht", "Maanteeabi SOS", "Sõiduki tervis", "AI-assistent", "OBD-II diagnostika",
      "Sõidurežiim HUD", "AI hinnapakkumise audit", "Rehvivahetuse plaan", "Salvesta rotatsioon",
    ),
    AppLanguage.LATVIAN to SecondaryFeatureLanguagePack(
      "Degviela", "Apkope", "Remonts", "Riepas", "Autoservisi", "Sodi un nodevas",
      "Meklēt", "Eļļas un simptomu ceļvedis", "Palīdzība uz ceļa", "Auto veselība", "AI asistents", "OBD-II diagnostika",
      "Braukšanas režīms HUD", "AI tāmes pārbaude", "Riepu rotācijas plāns", "Piefiksēt rotāciju",
    ),
    AppLanguage.LITHUANIAN to SecondaryFeatureLanguagePack(
      "Kuras", "Techninė priežiūra", "Remontas", "Padangos", "Servisai", "Baudos ir rinkliavos",
      "Ieškoti", "Alyvos ir požymių gidas", "Pagalba kelyje SOS", "Automobilio būklė", "AI asistentas", "OBD-II diagnostika",
      "Vairavimo režimas HUD", "AI sąmatos auditas", "Padangų keitimo planas", "Įrašyti rotaciją",
    ),
    AppLanguage.SLOVENIAN to SecondaryFeatureLanguagePack(
      "Gorivo", "Vzdrževanje", "Popravila", "Pnevmatike", "Delavnice", "Kazni in cestnine",
      "Iskanje", "Vodnik za olja in znake", "Pomoč na cesti SOS", "Stanje vozila", "AI pomočnik", "OBD-II diagnostika",
      "Način vožnje HUD", "AI pregled predračuna", "Načrt menjave pnevmatik", "Zabeleži rotacijo",
    ),
    AppLanguage.BOSNIAN to SecondaryFeatureLanguagePack(
      "Gorivo", "Održavanje", "Popravke", "Gume", "Servisi", "Kazne i putarine",
      "Pretraga", "Vodič za ulja i simptome", "Pomoć na cesti SOS", "Stanje vozila", "AI asistent", "OBD-II dijagnostika",
      "Način vožnje HUD", "AI provjera predračuna", "Plan rotacije guma", "Zabilježi rotaciju",
    ),
    AppLanguage.ALBANIAN to SecondaryFeatureLanguagePack(
      "Karburant", "Mirëmbajtje", "Riparime", "Goma", "Servise", "Gjoba & Taksa",
      "Kërko", "Udhëzues Vaji & Simptomash", "Ndihmë rrugore SOS", "Gjendja e mjetit", "Asistent AI", "Diagnostika OBD-II",
      "Modaliteti i Ngasjes HUD", "Audit Preventivi AI", "Plani i Rotacionit të Gomave", "Regjistro rotacionin",
    ),
    AppLanguage.MACEDONIAN to SecondaryFeatureLanguagePack(
      "Гориво", "Одржување", "Поправки", "Гуми", "Сервиси", "Казни и патарини",
      "Пребарај", "Водич за масла и симптоми", "Помош на пат SOS", "Состојба на возило", "AI асистент", "OBD-II дијагностика",
      "Режим на возење HUD", "AI проверка на понуда", "План за ротација на гуми", "Запиши ротација",
    ),
    AppLanguage.MONGOLIAN to SecondaryFeatureLanguagePack(
      "Түлш", "Засвар үйлчилгээ", "Засвар", "Дугуй", "Засварын газар", "Торгууль ба хураамж",
      "Хайх", "Тос ба шинж тэмдгийн хөтөч", "Замын тусламж SOS", "Машины эрүүл мэнд", "AI туслах", "OBD-II оношилгоо",
      "Жолоодлогын горим HUD", "AI үнийн санал шалгах", "Дугуй солих төлөвлөгөө", "Солилтоо бүртгэх",
    ),
    AppLanguage.CATALAN to SecondaryFeatureLanguagePack(
      "Combustible", "Manteniment", "Reparacions", "Pneumàtics", "Tallers", "Multes i peatges",
      "Cerca", "Guia d'olis i símptomes", "Assistència SOS", "Salut del vehicle", "Assistent IA", "Diagnòstic OBD-II",
      "Mode Conducció HUD", "Auditoria Pressupost IA", "Pla Rotació Pneumàtics", "Registra rotació",
    ),
    AppLanguage.GALICIAN to SecondaryFeatureLanguagePack(
      "Combustible", "Mantemento", "Reparacións", "Pneumáticos", "Talleres", "Multas e peaxes",
      "Buscar", "Guía de aceites e síntomas", "Asistencia SOS", "Saúde do coche", "Asistente IA", "Diagnose OBD-II",
      "Modo Condución HUD", "Auditoría Orzamento IA", "Plan Rotación Pneumáticos", "Rexistrar rotación",
    ),
    AppLanguage.BASQUE to SecondaryFeatureLanguagePack(
      "Erregaia", "Mantentzea", "Konponketak", "Pneumatikoak", "Tailerrak", "Isunak eta bidesariak",
      "Bilatu", "Olio eta sintomen gida", "Errepideko laguntza SOS", "Autoaren osasuna", "AI laguntzailea", "OBD-II diagnosia",
      "Gidatze modua HUD", "AI aurrekontu ikuskapena", "Pneumatiko biraketa plana", "Erregistratu biraketa",
    ),
    AppLanguage.IRISH to SecondaryFeatureLanguagePack(
      "Breosla", "Cothabháil", "Deisiúcháin", "Boinn", "Garáistí", "Fíneálacha & Dolaí",
      "Cuardaigh", "Treoir Ola & Comharthaí", "Cabhair Bóthair SOS", "Sláinte na Feithicle", "Cúntóir AI", "Diagnóisic OBD-II",
      "Mód Tiomána HUD", "Iniúchadh Meastacháin AI", "Plean Rothlaithe Bonn", "Taifead rothlú anois",
    ),
    AppLanguage.ICELANDIC to SecondaryFeatureLanguagePack(
      "Eldsneyti", "Viðhald", "Viðgerðir", "Dekk", "Verkstæði", "Sektir og veggjöld",
      "Leita", "Olíu- og einkennavísir", "Vegaaðstoð SOS", "Heilsa bíls", "AI aðstoðarmaður", "OBD-II greining",
      "Akstursstilling HUD", "AI tilboðsskoðun", "Dekkjaskiptiáætlun", "Skrá snúning núna",
    ),
    AppLanguage.KURDISH to SecondaryFeatureLanguagePack(
      "Şewat", "Lênêrîn", "Çakkirin", "Lastîk", "Atolye", "Ceza û Xerc",
      "Lêgerîn", "Rêbera Rûn û Nîşanan", "Alîkariya Rê SOS", "Tenduristiya Wesayîtê", "Alîkarê AI", "Teşhîsa OBD-II",
      "Moda Ajotinê HUD", "Kontrola Bihayê AI", "Plana Guhertina Lastîkan", "Zivirandinê tomar bike",
    ),
    AppLanguage.PASHTO to SecondaryFeatureLanguagePack(
      "تیل", "پالنه", "ترمیم", "ټایرونه", "ورکشاپونه", "جریمې او محصول",
      "لټون", "د تیلو او نښو لارښود", "بیړنۍ مرسته SOS", "د موټر روغتیا", "د AI مرستیال", "OBD-II تشخیص",
      "د موټر چلولو حالت HUD", "د AI بیې پلټنه", "د ټایر بدلولو پلان", "اوسنی بدلون ثبت کړئ",
    ),
    AppLanguage.TAMIL to SecondaryFeatureLanguagePack(
      "எரிபொருள்", "பராமரிப்பு", "பழுதுபார்ப்பு", "டயர்கள்", "பணிமனைகள்", "அபராதம் & சுங்கம்",
      "தேடு", "எண்ணெய் & அறிகுறி வழிகாட்டி", "சாலை உதவி SOS", "வாகன நலம்", "AI உதவியாளர்", "OBD-II சோதனை",
      "டிரைவ் மோட் HUD", "AI மதிப்பீடு தணிக்கை", "டயர் சுழற்சி திட்டம்", "சுழற்சியைப் பதிவு செய்",
    ),
    AppLanguage.TELUGU to SecondaryFeatureLanguagePack(
      "ఇంధనం", "నిర్వహణ", "మరమ్మతులు", "టైర్లు", "వర్క్‌షాప్‌లు", "జరిమానాలు & టోల్",
      "వెతకండి", "ఆయిల్ & లక్షణాల గైడ్", "రోడ్‌సైడ్ SOS", "వాహన ఆరోగ్యం", "AI సహాయకుడు", "OBD-II డయాగ్నోస్టిక్స్",
      "కార్ మోడ్ HUD", "AI కోట్ ఆడిట్", "టైర్ రొటేషన్ ప్లాన్", "రొటేషన్ నమోదు చేయండి",
    ),
    AppLanguage.MARATHI to SecondaryFeatureLanguagePack(
      "इंधन", "देखभाल", "दुरुस्ती", "टायर्स", "वर्कशॉप्स", "दंड आणि टोल",
      "शोधा", "ऑइल आणि लक्षणे मार्गदर्शक", "रस्ता मदत SOS", "वाहन आरोग्य", "AI सहाय्यक", "OBD-II निदान",
      "ड्रायव्हिंग मोड HUD", "AI अंदाज तपासणी", "टायर रोटेशन योजना", "रोटेशन नोंदवा",
    ),
    AppLanguage.GUJARATI to SecondaryFeatureLanguagePack(
      "બળતણ", "જાળવણી", "સમારકામ", "ટાયર", "વર્કશોપ", "દંડ અને ટોલ",
      "શોધો", "ઓઇલ અને લક્ષણ માર્ગદર્શિકા", "રોડસાઇડ SOS", "વાહન આરોગ્ય", "AI સહાયક", "OBD-II નિદાન",
      "ડ્રાઇવ મોડ HUD", "AI ક્વોટ ઓડિટ", "ટાયર રોટેશન પ્લાન", "રોટેશન નોંધો",
    ),
    AppLanguage.PUNJABI to SecondaryFeatureLanguagePack(
      "ਬਾਲਣ", "ਸੰਭਾਲ", "ਮੁਰੰਮਤ", "ਟਾਇਰ", "ਵਰਕਸ਼ਾਪਾਂ", "ਜੁਰਮਾਨੇ ਅਤੇ ਟੋਲ",
      "ਖੋਜੋ", "ਤੇਲ ਅਤੇ ਲੱਛਣ ਗਾਈਡ", "ਸੜਕ ਮਦਦ SOS", "ਵਾਹਨ ਸਿਹਤ", "AI ਸਹਾਇਕ", "OBD-II ਜਾਂਚ",
      "ਡਰਾਈਵ ਮੋਡ HUD", "AI ਕੀਮਤ ਜਾਂਚ", "ਟਾਇਰ ਰੋਟੇਸ਼ਨ ਪਲਾਨ", "ਰੋਟੇਸ਼ਨ ਦਰਜ ਕਰੋ",
    ),
    AppLanguage.NEPALI to SecondaryFeatureLanguagePack(
      "इन्धन", "मर्मतसम्भार", "मर्मत", "टायर", "वर्कसप", "जरिवाना र टोल",
      "खोज्नुहोस्", "तेल र लक्षण गाइड", "सडक सहायता SOS", "सवारी स्वास्थ्य", "AI सहायक", "OBD-II परीक्षण",
      "ड्राइभ मोड HUD", "AI लागत जाँच", "टायर रोटेसन योजना", "रोटेसन दर्ता गर्नुहोस्",
    ),
    AppLanguage.SINHALA to SecondaryFeatureLanguagePack(
      "ඉන්ධන", "නඩත්තුව", "අලුත්වැඩියා", "ටයර්", "වැඩපොළ", "දඩ සහ ගාස්තු",
      "සොයන්න", "තෙල් සහ රෝග ලක්ෂණ මගපෙන්වීම", "මාර්ග ආධාර SOS", "වාහන සෞඛ්‍යය", "AI සහායක", "OBD-II පරීක්ෂාව",
      "රිය පැදවීමේ මාදිලිය HUD", "AI ඇස්තමේන්තු විගණනය", "ටයර් මාරු සැලැස්ම", "මාරුව සටහන් කරන්න",
    ),
    AppLanguage.FILIPINO to SecondaryFeatureLanguagePack(
      "Gasolina", "Maintenance", "Pagkukumpuni", "Mga Gulong", "Mga Talyer", "Multa at Toll",
      "Maghanap", "Gabay sa Langis at Sintomas", "Tulong sa Daan SOS", "Kalusugan ng Sasakyan", "AI Assistant", "OBD-II Diagnostics",
      "Drive Mode HUD", "AI Quote Audit", "Plano ng Pag-ikot ng Gulong", "I-log ang Rotasyon",
    ),
    AppLanguage.KHMER to SecondaryFeatureLanguagePack(
      "ប្រេងឥន្ធនៈ", "ការថែទាំ", "ការជួសជុល", "សំបកកង់", "យានដ្ឋាន", "ផាកពិន័យ និងថ្លៃផ្លូវ",
      "ស្វែងរក", "មគ្គុទ្ទេសក៍ប្រេង និងអាការៈ", "ជំនួយសង្គ្រោះផ្លូវ SOS", "សុខភាពរថយន្ត", "ជំនួយការ AI", "ការត្រួតពិនិត្យ OBD-II",
      "ម៉ូដបើកបរ HUD", "សវនកម្មតម្លៃ AI", "ផែនការប្តូរទីតាំងកង់", "កត់ត្រាការប្តូរកង់",
    ),
    AppLanguage.BURMESE to SecondaryFeatureLanguagePack(
      "လောင်စာဆီ", "ပြုပြင်ထိန်းသိမ်းမှု", "ပြင်ဆင်မှု", "တာယာများ", "ဝပ်ရှော့များ", "ဒဏ်ကြေးနှင့် လမ်းကြေး",
      "ရှာဖွေပါ", "ဆီနှင့် ရောဂါလက္ခဏာ လမ်းညွှန်", "လမ်းဘေးအကူအညီ SOS", "ကားကျန်းမာရေး", "AI လက်ထောက်", "OBD-II စစ်ဆေးမှု",
      "မောင်းနှင်မှုပုံစံ HUD", "AI ခန့်မှန်းကုန်ကျစရိတ် စစ်ဆေးမှု", "တာယာလှည့်လည်မှု အစီအစဉ်", "တာယာလှည့်မှု မှတ်တမ်းတင်မည်",
    ),
    AppLanguage.AMHARIC to SecondaryFeatureLanguagePack(
      "ነዳጅ", "ጥገና", "ማስተካከያ", "ጎማዎች", "ጋራዦች", "ቅጣት እና ክፍያ",
      "ፈልግ", "የዘይት እና ምልክቶች መመሪያ", "የመንገድ እርዳታ SOS", "የመኪና ጤና", "AI ረዳት", "OBD-II ምርመራ",
      "የመንዳት ሁኔታ HUD", "የAI ዋጋ ግምገማ", "የጎማ ማዞሪያ እቅድ", "ማዞሩን መዝግብ",
    ),
    AppLanguage.HAUSA to SecondaryFeatureLanguagePack(
      "Man Fetur", "Kulawa", "Gyare-gyare", "Tayoyi", "Wuraren Gyara", "Tara da Haraji",
      "Nema", "Jagorar Mai da Alamomi", "Taimakon Hanya SOS", "Lafiyar Mota", "Mataimakin AI", "Binciken OBD-II",
      "Yanayin Tuƙi HUD", "Binciken Farashi AI", "Shirin Juya Taya", "Ajiye Juyawar Taya",
    ),
    AppLanguage.YORUBA to SecondaryFeatureLanguagePack(
      "Epo", "Ìtọ́jú", "Àtúnṣe", "Táyà", "Ilé Ìtúnṣe", "Ìtanràn & Owó-ọ̀nà",
      "Ṣàwárí", "Ìtọ́sọ́nà Epo & Àmì", "Ìrànlọ́wọ́ Ojú-ọ̀nà SOS", "Ìlera Ọkọ̀", "Olùrànlọ́wọ́ AI", "Àyẹ̀wò OBD-II",
      "Ìpo Ìwakọ̀ HUD", "Àyẹ̀wò Iye Owó AI", "Ètò Yíyí Táyà", "Kọ Yíyí Táyà Sílẹ̀",
    ),
    AppLanguage.AFRIKAANS to SecondaryFeatureLanguagePack(
      "Brandstof", "Onderhoud", "Herstelwerk", "Bande", "Werkswinkels", "Boetes & Tol",
      "Soek", "Olie- & Simptoomgids", "Padbystand SOS", "Voertuiggesondheid", "AI-Assistent", "OBD-II Diagnostiek",
      "Rymodus HUD", "AI Kwotasie-oudit", "Bandrotasieplan", "Teken Rotasie Aan",
    ),
  )

  fun forLanguage(lang: AppLanguage): SecondaryFeatureLanguagePack? = packs[lang]
}
