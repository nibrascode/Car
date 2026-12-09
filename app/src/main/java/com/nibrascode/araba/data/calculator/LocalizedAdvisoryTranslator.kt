package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.AdvisoryRiskLevel
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.DistanceUnit
import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.VehicleModelAdvisory
import kotlin.math.roundToInt

/**
 * Provides native advisory output for all world languages beyond the core 5
 * (AZ, TR, RU, AR, EN) handled inline by ModelAdvisoryEngine.
 */
object LocalizedAdvisoryTranslator {

  private data class AdvisoryPhrases(
    val overviewLow: (String) -> String,
    val overviewMod: (String) -> String,
    val overviewHigh: (String) -> String,
    val assemblySet: (String) -> String,
    val assemblyMissing: String,
    val mileageSummary: (String, Int) -> String,
    val cvtIssue: String,
    val cvtCheck: String,
    val dctIssue: String,
    val dctCheck: String,
    val autoCheck: String,
    val manualCheck: String,
    val dieselIssue: String,
    val dieselCheck: String,
    val hybridIssue: String,
    val evCheck: String,
    val petrolCheck: String,
    val earlyMileage: (String) -> String,
    val midMileage: (String) -> String,
    val highMileage: (String) -> String,
    val overdueWarn: (Int) -> String,
    val repeatRepairs: (Int) -> String,
    val unloggedHistory: String,
  )

  private val phraseMap: Map<AppLanguage, AdvisoryPhrases> = mapOf(
    AppLanguage.GERMAN to AdvisoryPhrases(
      overviewLow = { "$it weist bei regelmäßiger Öl- und Filterwartung eine solide Zuverlässigkeit auf." },
      overviewMod = { "Für $it sind je nach Baujahr, Laufleistung und Getriebe vorbeugende Kontrollen wichtig." },
      overviewHigh = { "$it befindet sich in einer wartungsintensiven Phase — Kühlung, Getriebe und Fahrwerk gezielt prüfen." },
      assemblySet = { "Produktionsland $it: Teile nach Fahrgestellnummer (FIN) abgleichen und vorgeschriebene Öl- sowie Kühlmittelspezifikation einhalten." },
      assemblyMissing = "Produktionsland nicht angegeben — wählen Sie es in den Fahrzeugdetails für marktspezifische Hinweise.",
      mileageSummary = { d, y -> "Aktueller Stand: $d (Baujahr $y)" },
      cvtIssue = "CVT-Getriebe reagieren empfindlich auf Überhitzung und verspäteten Flüssigkeitswechsel.",
      cvtCheck = "CVT-Öl samt Kühlerfilter alle 40.000 km erneuern.",
      dctIssue = "Doppelkupplungsgetriebe (DCT/DSG) verschleißen bei häufigem Stop-and-Go stärker.",
      dctCheck = "Im Stau unnötiges Kriechen vermeiden und Getriebeöl alle 45.000–60.000 km wechseln.",
      autoCheck = "Wandlerautomatik-Öl alle 50.000–60.000 km per Teilwechsel auffrischen.",
      manualCheck = "Kupplungshydraulik und Zweimassenschwungrad jährlich prüfen.",
      dieselIssue = "Kurzstreckenbetrieb bei Dieselmotoren verstopft DPF-Filter und AGR-Ventil.",
      dieselCheck = "Alle 2–3 Wochen 25 Min. Autobahnfahrt für DPF-Regeneration einplanen; nur ACEA C3 Öl nutzen.",
      hybridIssue = "Hybrid-Batterielüftungskanal regelmäßig von Staub reinigen und Inverter-Kühlmittel prüfen.",
      evCheck = "Tägliche Ladung zwischen 20–80 % halten (außer LFP) und Bremssattelführungen jährlich schmieren.",
      petrolCheck = "Motoröl alle 7.500–10.000 km wechseln und Zündkerzen sowie Drosselklappe sauber halten.",
      earlyMileage = { "Frühe Laufleistung ($it): kurze Ölwechselintervalle (max. 10.000 km) und Achsvermessung einhalten." },
      midMileage = { "Mittlere Laufleistung ($it): Zündkerzen, Getriebeöl, Bremsflüssigkeit, Kühlmittel und Querlenkerbuchsen prüfen." },
      highMileage = { "Hohe Laufleistung ($it): Steuerkette/Zahnriemen, Wasserpumpe, Thermostat, Motorlager und Dichtungen prüfen." },
      overdueWarn = { "$it Wartungsintervall(e) überfällig — zuerst abarbeiten." },
      repeatRepairs = { "$it Reparaturen dokumentiert — wiederkehrende Baugruppen auf Ursachen prüfen lassen." },
      unloggedHistory = "Für diese Laufleistung liegt noch keine Wartungshistorie vor — Öl- und Bremsdaten ergänzen.",
    ),
    AppLanguage.FRENCH to AdvisoryPhrases(
      overviewLow = { "$it présente une bonne fiabilité globale si les vidanges et filtres sont faits à temps." },
      overviewMod = { "Pour $it, des contrôles préventifs liés à l'âge, au kilométrage et à la boîte sont recommandés." },
      overviewHigh = { "$it entre dans une zone nécessitant une vigilance accrue sur le refroidissement, la boîte et le train roulant." },
      assemblySet = { "Assemblage ($it) : utilisez le numéro VIN pour les pièces exactes et respectez l'indice d'huile constructeur." },
      assemblyMissing = "Pays d'assemblage non renseigné — sélectionnez-le pour afficher les conseils spécifiques au marché.",
      mileageSummary = { d, y -> "Kilométrage actuel : $d (modèle $y)" },
      cvtIssue = "Les boîtes CVT craignent la surchauffe et les vidanges tardives.",
      cvtCheck = "Vidangez l'huile CVT et remplacez le filtre tous les 40 000 km.",
      dctIssue = "Les boîtes double embrayage (DCT/DSG) chauffent davantage en embouteillages répétés.",
      dctCheck = "Évitez de ramper à mi-pédale dans les bouchons et vidangez tous les 45 000–60 000 km.",
      autoCheck = "Effectuez une vidange partielle de boîte automatique tous les 50 000–60 000 km.",
      manualCheck = "Contrôlez le liquide d'embrayage et le volant moteur bi-masse chaque année.",
      dieselIssue = "Les trajets courts en diesel encrassent rapidement le FAP (DPF) et la vanne EGR.",
      dieselCheck = "Roulez 25 min sur voie rapide toutes les 2–3 semaines pour régénérer le FAP ; huile Low-SAPS obligatoire.",
      hybridIssue = "Nettoyez la grille de ventilation de la batterie hybride et vérifiez le liquide de l'onduleur.",
      evCheck = "Maintenez la charge quotidienne entre 20 % et 80 % et lubrifiez les coulisseaux d'étriers chaque année.",
      petrolCheck = "Vidangez tous les 7 500–10 000 km et vérifiez bougies, bobines et boîtier papillon.",
      earlyMileage = { "Début de vie ($it) : vidanges rapprochées à 8 000–10 000 km et contrôle géométrie." },
      midMileage = { "Kilométrage intermédiaire ($it) : remplacez bougies, liquide de frein, antigel et silentblocs usés." },
      highMileage = { "Kilométrage élevé ($it) : inspectez distribution (chaîne/courroie), pompe à eau, thermostat et joints." },
      overdueWarn = { "$it échéance(s) d'entretien dépassée(s) — à traiter en priorité." },
      repeatRepairs = { "$it réparations enregistrées — faites diagnostiquer la cause profonde des pannes répétées." },
      unloggedHistory = "Aucun entretien enregistré pour ce kilométrage — ajoutez vos dernières vidanges et freins.",
    ),
    AppLanguage.SPANISH to AdvisoryPhrases(
      overviewLow = { "$it ofrece una fiabilidad estable manteniendo al día el aceite y los filtros." },
      overviewMod = { "Para $it conviene realizar inspecciones preventivas según kilometraje, año y transmisión." },
      overviewHigh = { "$it está en una etapa de alta atención: prioriza refrigeración, caja de cambios y suspensión." },
      assemblySet = { "Fabricación en $it: verifica siempre referencias por VIN y usa la viscosidad de aceite adecuada al clima." },
      assemblyMissing = "País de fabricación sin especificar; indícalo en los detalles para ver notas específicas.",
      mileageSummary = { d, y -> "Kilometraje actual: $d (año $y)" },
      cvtIssue = "Las cajas CVT sufren con el calor y los cambios de fluido retrasados.",
      cvtCheck = "Cambia el aceite CVT y su filtro cada 40.000 km.",
      dctIssue = "Las transmisiones de doble embrague (DCT/DSG) se desgastan más en tráfico lento constante.",
      dctCheck = "Evita avanzar a medio embrague en atascos y revisa el aceite cada 45.000–60.000 km.",
      autoCheck = "Renueva el líquido ATF por drenaje parcial cada 50.000–60.000 km.",
      manualCheck = "Revisa el líquido hidráulico del embrague y el volante bimasa anualmente.",
      dieselIssue = "Los trayectos cortos en diésel obstruyen el filtro DPF y la válvula EGR.",
      dieselCheck = "Conduce 25 min por autopista periódicamente para regenerar el DPF y usa aceite Low-SAPS.",
      hybridIssue = "Limpia el filtro de ventilación de la batería híbrida y vigila el refrigerante del inversor.",
      evCheck = "Mantén la carga diaria entre 20 % y 80 % y lubrica las guías de freno cada año.",
      petrolCheck = "Cambia el aceite cada 7.500–10.000 km y controla bujías, mangueras y cuerpo de aceleración.",
      earlyMileage = { "Etapa inicial ($it): mantén cambios de aceite frecuentes (máx. 10.000 km) y alineación." },
      midMileage = { "Etapa media ($it): cambia bujías, líquido de frenos, refrigerante y revisa rótulas y bujes." },
      highMileage = { "Alto kilometraje ($it): inspecciona distribución, bomba de agua, termostato y fugas de retenes." },
      overdueWarn = { "Hay $it mantenimiento(s) vencido(s) — resuélvelos primero." },
      repeatRepairs = { "Constan $it reparaciones previas — revisa las causas raíz con un taller." },
      unloggedHistory = "No hay historial registrado para este kilometraje; añade la fecha del último cambio de aceite y frenos.",
    ),
    AppLanguage.ITALIAN to AdvisoryPhrases(
      overviewLow = { "$it mostra una buona affidabilità di base se i tagliandi regolari vengono rispettati." },
      overviewMod = { "Per $it sono importanti controlli preventivi legati a età, chilometraggio e cambio." },
      overviewHigh = { "$it richiede attenzione elevata: controlla con priorità raffreddamento, cambio e sospensioni." },
      assemblySet = { "Produzione in $it: verifica i ricambi tramite VIN e utilizza olio e antigelo conformi al clima." },
      assemblyMissing = "Paese di produzione non impostato: selezionalo per ricevere note specifiche sul mercato.",
      mileageSummary = { d, y -> "Chilometraggio attuale: $d (modello $y)" },
      cvtIssue = "I cambi CVT temono il surriscaldamento e i ritardi nel cambio olio.",
      cvtCheck = "Sostituisci olio CVT e filtro scambiatore ogni 40.000 km.",
      dctIssue = "I cambi doppia frizione (DCT/DSG) si usurano più rapidamente nel traffico intenso.",
      dctCheck = "Non procedere a scatti nel traffico e sostituisci l'olio ogni 45.000–60.000 km.",
      autoCheck = "Esegui il cambio parziale dell'olio cambio automatico ogni 50.000–60.000 km.",
      manualCheck = "Controlla annualmente l'olio frizione e il volano bimassa.",
      dieselIssue = "I percorsi brevi nei motori diesel intasano rapidamente filtro DPF e valvola EGR.",
      dieselCheck = "Percorri 25 min in autostrada ogni 2–3 settimane per rigenerare il DPF e usa olio ACEA C3.",
      hybridIssue = "Mantieni pulito il filtro ventola della batteria ibrida e verifica il liquido inverter.",
      evCheck = "Mantieni la ricarica quotidiana al 20–80 % e lubrifica i perni pinze freno ogni anno.",
      petrolCheck = "Cambia l'olio motore ogni 8.000–10.000 km e verifica candele e bobine.",
      earlyMileage = { "Basso chilometraggio ($it): tagliandi ogni 8.000–10.000 km e controllo convergenza." },
      midMileage = { "Chilometraggio medio ($it): rinnova candele, liquido freni, antigelo e boccole sospensioni." },
      highMileage = { "Chilometraggio elevato ($it): controlla cinghia/catena, pompa acqua, termostato e tenute olio." },
      overdueWarn = { "$it scadenza/e di manutenzione superate — intervieni subito." },
      repeatRepairs = { "$it riparazioni registrate — fai verificare le cause ricorrenti in officina." },
      unloggedHistory = "Nessun tagliando registrato per questo chilometraggio: inserisci l'ultima sostituzione olio.",
    ),
    AppLanguage.CHINESE to AdvisoryPhrases(
      overviewLow = { "$it 只要按时更换机油和滤芯，整体可靠性表现稳定。" },
      overviewMod = { "结合车龄、里程和变速箱特点，$it 建议定期开展预防性检查。" },
      overviewHigh = { "$it 当前处于高关注里程或高负荷区间，请重点排查冷却系统、变速箱和底盘部件。" },
      assemblySet = { "生产地（$it）：请按车架号（VIN）核对配件编码，并匹配当地气候对应的机油与防冻液规格。" },
      assemblyMissing = "尚未选择生产国，补充后可显示针对该产地的专属检查提示。",
      mileageSummary = { d, y -> "当前里程：$d（$y 款）" },
      cvtIssue = "CVT 无级变速箱对高温和超期换油较敏感，易加剧钢带与锥轮磨损。",
      cvtCheck = "建议每 40,000 公里更换原厂 CVT 油及散热滤芯。",
      dctIssue = "双离合（DCT/DSG）变速箱在长期拥堵缓行路段容易过热并加速离合片磨损。",
      dctCheck = "拥堵时减少半联动蠕行，每 45,000–60,000 公里检查油液与离合自适应。",
      autoCheck = "传统 AT 自动变速箱建议每 50,000–60,000 公里进行重力换油。",
      manualCheck = "每年检查一次离合器液压油及双质量飞轮异响。",
      dieselIssue = "柴油车长期短途城市行驶极易造成 DPF 颗粒捕捉器和 EGR 阀积碳堵塞。",
      dieselCheck = "每 2–3 周保持高速行驶 25 分钟完成 DPF 再生，并严格使用低灰分机油（ACEA C3）。",
      hybridIssue = "定期清理混动电池散热进风口滤网，并同时检查发动机与逆变器冷却液位。",
      evCheck = "日常充电保持 20%–80%（磷酸铁锂按需每周满充校准），并每年保养刹车导销。",
      petrolCheck = "建议每 7,500–10,000 公里更换机油，定期清洁节气门、喷油嘴并检查冷却管路。",
      earlyMileage = { "低里程阶段（$it）：坚持每 7,500–10,000 公里换油并做四轮定位。" },
      midMileage = { "中里程阶段（$it）：重点关注火花塞、变速箱油、刹车油、防冻液及底盘胶套。" },
      highMileage = { "高里程阶段（$it）：重点排查正时皮带/链条、水泵、节温器、机脚胶与油封渗漏。" },
      overdueWarn = { "当前有 $it 项保养计划已逾期，请优先处理。" },
      repeatRepairs = { "历史共有 $it 条维修记录，建议由技师全面排查反复故障的根本原因。" },
      unloggedHistory = "当前里程尚未补全保养记录，建议录入最近一次机油、刹车与变速箱保养时间。",
    ),
    AppLanguage.JAPANESE to AdvisoryPhrases(
      overviewLow = { "$it は定期的なオイル・フィルター交換を行っていれば安定した信頼性を維持できます。" },
      overviewMod = { "$it は年式や走行距離、駆動系に応じた予防点検が大切な時期です。" },
      overviewHigh = { "$it は重点点検が必要な走行距離・モデル域です。冷却系・ミッション・足回りを優先確認してください。" },
      assemblySet = { "生産国（$it）：車台番号（VIN）基準で適合部品を確認し、気候に合ったオイル粘度・LLCを保ってください。" },
      assemblyMissing = "生産国が未選択です。設定すると生産拠点ごとの注意ポイントが表示されます。",
      mileageSummary = { d, y -> "現在の走行距離：$d（$y 年式）" },
      cvtIssue = "CVTは高負荷とフルード交換遅れに弱く、ベルトやプーリー摩耗の原因になります。",
      cvtCheck = "40,000 kmごとに純正CVTフルードとクーラーフィルターを交換してください。",
      dctIssue = "DCT/DSGは渋滞のノロノロ運転でクラッチ発熱・摩耗が進みやすくなります。",
      dctCheck = "渋滞時の半クラッチ走行を避け、45,000〜60,000 kmごとにオイル交換と学習を実施してください。",
      autoCheck = "ステップATは50,000〜60,000 kmごとに循環式ではなくドレン＆フィルで交換するのが安全です。",
      manualCheck = "クラッチフルードとデュアルマスフライホイールの振動を年1回点検してください。",
      dieselIssue = "ディーゼル車の短距離走行中心はDPF・EGRの煤詰まりを起こしやすくなります。",
      dieselCheck = "定期的に25分程度の中高速走行でDPF再生を促し、必ずDL-1/ACEA C3規格オイルを使用してください。",
      hybridIssue = "ハイブリッド駆動バッテリー冷却吸気口の清掃とインバーター冷却水の点検が重要です。",
      evCheck = "日常充電は20〜80%を目安にし、ブレーキキャリパーピンを年1回グリスアップしてください。",
      petrolCheck = "エンジンオイルは7,500〜10,000 kmごとに交換し、冷却ホースと点火系も点検してください。",
      earlyMileage = { "初期走行（$it）：7,500〜10,000 kmごとのオイル交換とアライメント確認を徹底しましょう。" },
      midMileage = { "中期走行（$it）：スパークプラグ、ミッションオイル、ブレーキ液、LLC、ブッシュ類の交換目安です。" },
      highMileage = { "多走行（$it）：タイミングチェーン/ベルト、ウォーターポンプ、サーモスタット、オイル滲みを点検してください。" },
      overdueWarn = { "$it 件の整備予定が期限超過しています。最優先で実施してください。" },
      repeatRepairs = { "過去に $it 件の修理記録があります。再発防止のため根本原因を点検してください。" },
      unloggedHistory = "この走行距離に対する整備履歴が未入力です。直近のオイル・ブレーキ履歴を登録してください。",
    ),
    AppLanguage.KOREAN to AdvisoryPhrases(
      overviewLow = { "$it 모델은 정기적인 오일·필터 교체만 지키면 전반적인 내구성이 안정적입니다." },
      overviewMod = { "$it 차량은 주행거리와 연식, 변속기 특성에 맞춘 예방 정비가 중요합니다." },
      overviewHigh = { "$it 차량은 집중 관리가 필요한 구간입니다. 냉각계통, 변속기, 하체 점검을 우선 진행하세요." },
      assemblySet = { "생산국($it): 차대번호(VIN)에 맞는 부품을 확인하고 주행 환경에 맞는 엔진오일·냉각수 규격을 유지하세요." },
      assemblyMissing = "생산 국가가 선택되지 않았습니다. 차량 정보에서 선택하면 시장별 유의사항을 확인할 수 있습니다.",
      mileageSummary = { d, y -> "현재 주행거리: $d (${y}년식)" },
      cvtIssue = "CVT 무단변속기는 과열과 오일 교체 지연 시 벨트·풀리 마모가 빨라집니다.",
      cvtCheck = "매 40,000km마다 정품 CVT 오일 및 쿨러 필터를 교체하세요.",
      dctIssue = "듀얼클러치(DCT/DSG)는 잦은 정체 구간에서 클러치 마모와 메카트로닉스 열화가 발생하기 쉽습니다.",
      dctCheck = "정체 시 반클러치 주행을 피하고 45,000~60,000km마다 오일과 클러치 보정을 점검하세요.",
      autoCheck = "일반 자동변속기는 50,000~60,000km마다 순환식 대신 드레인 방식으로 부분 교체하세요.",
      manualCheck = "클러치 유압액과 듀얼매스 플라이휠 진동을 연 1회 점검하세요.",
      dieselIssue = "디젤 단거리 시내 주행 위주 운행은 DPF와 EGR 밸브 카본 막힘의 주원인입니다.",
      dieselCheck = "주기적으로 25분 이상 고속 정속 주행으로 DPF 재생을 완료하고 저회분(ACEA C3) 오일만 사용하세요.",
      hybridIssue = "하이브리드 배터리 냉각 팬 필터 먼지를 청소하고 인버터 냉각수를 함께 점검하세요.",
      evCheck = "일상 충전은 20~80% 구간을 유지하고(LFP 제외) 브레이크 캘리퍼 핀을 연 1회 윤활하세요.",
      petrolCheck = "엔진오일은 7,500~10,000km마다 교체하고 점화플러그, 스로틀바디, 냉각 호스를 점검하세요.",
      earlyMileage = { "초기 주행($it): 7,500~10,000km 오일 교환 주기와 얼라인먼트를 꾸준히 관리하세요." },
      midMileage = { "중기 주행($it): 점화플러그, 미션오일, 브레이크액, 부동액 및 하체 부싱류 점검 시기입니다." },
      highMileage = { "고주행($it): 타이밍 벨트/체인, 워터펌프, 서모스탯, 엔진 마운트 및 누유를 집중 확인하세요." },
      overdueWarn = { "기한이 지난 정비 일정이 ${it}건 있습니다 — 우선 처리하세요." },
      repeatRepairs = { "수리 이력이 ${it}건 누적되어 있습니다 — 반복 고장 부위의 근본 원인을 점검받으세요." },
      unloggedHistory = "현재 주행거리 기준 정비 이력이 아직 없습니다. 최근 오일 및 브레이크 기록을 추가해 주세요.",
    ),
  )

  fun buildLocalizedAdvisory(
    vehicle: Vehicle,
    language: AppLanguage,
    distanceUnit: DistanceUnit,
    riskLevel: AdvisoryRiskLevel,
    overdueCount: Int,
    repairCount: Int,
    hasMaintHistory: Boolean,
    modelSpecificIssues: List<String> = emptyList(),
    modelSpecificChecks: List<String> = emptyList(),
  ): VehicleModelAdvisory {
    val phrases = phraseMap[language] ?: genericLocalizedPhrases(language)
    val carLabel = "${vehicle.modelYear} ${vehicle.displayTitle}"
    val odoKm = vehicle.currentOdometerKm
    val distLabel = if (distanceUnit == DistanceUnit.MILES) {
      "${(odoKm / 1.609344).roundToInt()} mi"
    } else {
      "$odoKm km"
    }

    val overview = when (riskLevel) {
      AdvisoryRiskLevel.LOW -> phrases.overviewLow(carLabel)
      AdvisoryRiskLevel.MODERATE -> phrases.overviewMod(carLabel)
      AdvisoryRiskLevel.HIGH -> phrases.overviewHigh(carLabel)
    }

    val assemblyNote = if (vehicle.assemblyCountry.isBlank()) {
      phrases.assemblyMissing
    } else {
      phrases.assemblySet(vehicle.assemblyCountry)
    }

    val issues = mutableListOf<String>()
    val checks = mutableListOf<String>()
    issues += modelSpecificIssues
    checks += modelSpecificChecks

    when (vehicle.transmission) {
      TransmissionType.CVT -> {
        issues += phrases.cvtIssue
        checks += phrases.cvtCheck
      }
      TransmissionType.DCT -> {
        issues += phrases.dctIssue
        checks += phrases.dctCheck
      }
      TransmissionType.AUTOMATIC -> checks += phrases.autoCheck
      TransmissionType.MANUAL -> checks += phrases.manualCheck
      TransmissionType.SINGLE_SPEED -> Unit
    }

    when (vehicle.fuelType) {
      FuelType.DIESEL -> {
        issues += phrases.dieselIssue
        checks += phrases.dieselCheck
      }
      FuelType.HYBRID, FuelType.PLUG_IN_HYBRID -> checks += phrases.hybridIssue
      FuelType.ELECTRIC -> checks += phrases.evCheck
      FuelType.PETROL -> checks += phrases.petrolCheck
    }

    checks += when {
      odoKm < 60_000 -> phrases.earlyMileage(distLabel)
      odoKm in 60_000..119_999 -> phrases.midMileage(distLabel)
      else -> phrases.highMileage(distLabel)
    }

    if (overdueCount > 0) checks.add(0, phrases.overdueWarn(overdueCount))
    if (repairCount >= 3) checks += phrases.repeatRepairs(repairCount)
    if (!hasMaintHistory && odoKm > 15_000) checks += phrases.unloggedHistory

    return VehicleModelAdvisory(
      riskLevel = riskLevel,
      overviewNote = overview,
      assemblyCountryNote = assemblyNote,
      mileageStageNote = phrases.mileageSummary(distLabel, vehicle.modelYear),
      commonIssues = issues.ifEmpty { listOf(phrases.petrolCheck) }.distinct().take(7),
      attentionPoints = checks.distinct().take(7),
      oilSchedule = AutoCareOilAndAttentionCatalog.recommendForVehicle(vehicle, language),
    )
  }

  private fun genericLocalizedPhrases(language: AppLanguage): AdvisoryPhrases {
    // Provide native phrasing for Persian, Ukrainian, Polish, Dutch, Uzbek, Kazakh, Georgian, Portuguese, Hindi, etc.
    return when (language) {
      AppLanguage.PORTUGUESE -> AdvisoryPhrases(
        overviewLow = { "$it apresenta confiabilidade sólida mantendo trocas de óleo e filtros em dia." },
        overviewMod = { "Para $it recomenda-se inspeção preventiva conforme quilometragem, ano e transmissão." },
        overviewHigh = { "$it exige atenção reforçada: priorize sistema de arrefecimento, câmbio e suspensão." },
        assemblySet = { "País de produção ($it): confira códigos de peças via VIN e especificação correta de óleo/aditivo." },
        assemblyMissing = "País de produção não informado; selecione-o para notas específicas de mercado.",
        mileageSummary = { d, y -> "Quilometragem atual: $d (modelo $y)" },
        cvtIssue = "Transmissões CVT são sensíveis ao calor e a atrasos na troca do fluido.",
        cvtCheck = "Troque o óleo CVT e o filtro do trocador a cada 40.000 km.",
        dctIssue = "Câmbios de dupla embreagem (DCT/DSG) desgastam mais rápido em congestionamentos.",
        dctCheck = "Evite arrasto contínuo no trânsito e troque o óleo a cada 45.000–60.000 km.",
        autoCheck = "Faça troca parcial do fluido da transmissão automática a cada 50.000–60.000 km.",
        manualCheck = "Inspecione anualmente o fluido da embreagem e o volante bimassa.",
        dieselIssue = "Trajetos urbanos curtos entopem o filtro DPF e a válvula EGR em motores diesel.",
        dieselCheck = "Faça percursos de 25 min em rodovia periodicamente para regenerar o DPF; use óleo ACEA C3.",
        hybridIssue = "Limpe a entrada de ar da bateria híbrida e verifique o líquido do inversor.",
        evCheck = "Mantenha a carga diária entre 20% e 80% e lubrifique pinos das pinças anualmente.",
        petrolCheck = "Troque o óleo do motor a cada 7.500–10.000 km e verifique velas e mangueiras.",
        earlyMileage = { "Baixa quilometragem ($it): trocas de óleo a cada 8.000–10.000 km e alinhamento periódico." },
        midMileage = { "Média quilometragem ($it): verifique velas, fluido de freio, arrefecimento, câmbio e buchas." },
        highMileage = { "Alta quilometragem ($it): avalie correia/corrente, bomba d'água, termostato e retentores." },
        overdueWarn = { "$it manutenção(ões) vencida(s) — priorize imediatamente." },
        repeatRepairs = { "$it reparos registrados — investigue causas recorrentes em oficina especializada." },
        unloggedHistory = "Nenhum serviço registrado nesta quilometragem — adicione datas de óleo e freios.",
      )
      AppLanguage.PERSIAN -> AdvisoryPhrases(
        overviewLow = { "$it با سرویس به‌موقع روغن و فیلترها، وضعیت پایداری دارد." },
        overviewMod = { "برای $it با توجه به کارکرد، سال ساخت و گیربکس، بازبینی‌های دوره‌ای بسیار مهم است." },
        overviewHigh = { "$it در بازه توجه بالا قرار دارد — سیستم خنک‌کننده، گیربکس و جلوبندی را در اولویت بررسی کنید." },
        assemblySet = { "کشور سازنده ($it): قطعات را با شماره شاسی (VIN) تطبیق دهید و گرانروی روغن مناسب اقلیم را رعایت کنید." },
        assemblyMissing = "کشور سازنده انتخاب نشده است؛ با انتخاب آن نکات فنی بازار مربوطه نمایش داده می‌شود.",
        mileageSummary = { d, y -> "کارکرد فعلی: $d (مدل $y)" },
        cvtIssue = "گیربکس CVT نسبت به داغ شدن و تاخیر در تعویض روغن بسیار حساس است.",
        cvtCheck = "روغن و فیلتر گیربکس CVT را هر ۴۰,۰۰۰ کیلومتر با نمونه اصلی تعویض کنید.",
        dctIssue = "گیربکس‌های دوکلاچه (DCT/DSG) در ترافیک سنگین دچار داغی و سایش زودهنگام کلاچ می‌شوند.",
        dctCheck = "در ترافیک نیم‌کلاچ حرکت نکنید و روغن گیربکس را هر ۴۵ تا ۶۰ هزار کیلومتر تعویض کنید.",
        autoCheck = "روغن گیربکس اتوماتیک معمولی را هر ۵۰ تا ۶۰ هزار کیلومتر به‌صورت جزئی تعویض کنید.",
        manualCheck = "روغن هیدرولیک کلاچ و وضعیت فلایویل دوتکه را سالانه بررسی کنید.",
        dieselIssue = "مسیرهای کوتاه شهری در موتور دیزل باعث گرفتگی فیلتر DPF و دریچه EGR می‌شود.",
        dieselCheck = "هر چند هفته ۲۵ دقیقه در بزرگراه رانندگی کنید تا DPF پاکسازی شود و از روغن Low-SAPS استفاده کنید.",
        hybridIssue = "فیلتر هواکش باتری هیبرید را تمیز نگه دارید و مایع خنک‌کننده اینورتر را چک کنید.",
        evCheck = "شارژ روزانه را بین ۲۰٪ تا ۸۰٪ نگه دارید و پین‌های کالیپر ترمز را سالانه سرویس کنید.",
        petrolCheck = "روغن موتور را هر ۷,۵۰۰ تا ۱۰,۰۰۰ کیلومتر تعویض و شمع و انژکتور را بررسی کنید.",
        earlyMileage = { "کارکرد اولیه ($it): تعویض منظم روغن تا ۱۰,۰۰۰ کیلومتر و میزان‌فرمان را فراموش نکنید." },
        midMileage = { "کارکرد میانی ($it): زمان مناسب برای بررسی شمع، روغن گیربکس، روغن ترمز، ضدیخ و بوش‌های جلوبندی است." },
        highMileage = { "کارکرد بالا ($it): تسمه/زنجیر تایم، واترپمپ، ترموستات، دسته‌موتور و نشتی روغن را دقیق چک کنید." },
        overdueWarn = { "$it مورد سرویس عقب‌افتاده وجود دارد — ابتدا آن‌ها را انجام دهید." },
        repeatRepairs = { "$it تعمیر ثبت شده است — ریشه‌ی خرابی‌های تکراری را با متخصص بررسی کنید." },
        unloggedHistory = "هنوز سابقه سرویسی برای این کارکرد ثبت نشده است؛ تاریخ آخرین تعویض روغن را وارد کنید.",
      )
      AppLanguage.UKRAINIAN -> AdvisoryPhrases(
        overviewLow = { "$it демонструє стабільну надійність за умови вчасної заміни оливи та фільтрів." },
        overviewMod = { "Для $it з урахуванням пробігу, року та трансмісії важливі профілактичні огляди." },
        overviewHigh = { "$it у зоні підвищеної уваги — перевірте охолодження, КПП та ходову частину." },
        assemblySet = { "Збірка ($it): підбирайте запчастини за VIN та контролюйте відповідність оливи й антифризу." },
        assemblyMissing = "Країна збірки не вказана — оберіть її у профілі авто для врахування специфіки ринку.",
        mileageSummary = { d, y -> "Поточний пробіг: $d ($y р.в.)" },
        cvtIssue = "Варіатор (CVT) чутливий до перегрівів і несвоєчасної заміни рідини.",
        cvtCheck = "Міняйте оливу CVT і фільтри кожні 40 000 км.",
        dctIssue = "Робот (DCT/DSG) схильний до перегріву та зносу зчеплення у заторах.",
        dctCheck = "Уникайте тривалого руху «напівзчепленням» і міняйте оливу кожні 45–60 тис. км.",
        autoCheck = "Оновлюйте оливу в класичній АКПП частковою заміною кожні 50–60 тис. км.",
        manualCheck = "Щорічно перевіряйте рідину зчеплення та стан двомасового маховика.",
        dieselIssue = "Короткі міські поїздки на дизелі швидко забивають сажовий фільтр DPF і клапан EGR.",
        dieselCheck = "Регулярно виїжджайте на трасу на 25 хв для регенерації DPF; використовуйте оливу ACEA C3.",
        hybridIssue = "Очищуйте повітрозабірник гібридної батареї та перевіряйте антифриз інвертора.",
        evCheck = "Тримайте щоденний заряд 20–80% і раз на рік змащуйте напрямні супортів.",
        petrolCheck = "Міняйте оливу кожні 7 500–10 000 км і перевіряйте свічки, дросель та термостат.",
        earlyMileage = { "Малий пробіг ($it): дотримуйтесь інтервалу заміни оливи до 10 тис. км і розвалу-сходження." },
        midMileage = { "Середній пробіг ($it): перевірте свічки, оливу КПП, гальмівну рідину, антифриз та сайлентблоки." },
        highMileage = { "Великий пробіг ($it): перевірте привід ГРМ, помпу, термостат, подушки двигуна та сальники." },
        overdueWarn = { "Виявлено $it прострочених пунктів ТО — виконайте їх першочергово." },
        repeatRepairs = { "В історії зафіксовано $it ремонтів — перевірте першопричину повторюваних несправностей." },
        unloggedHistory = "Для цього пробігу ще не внесена історія ТО — додайте дані останньої заміни оливи.",
      )
      AppLanguage.POLISH -> AdvisoryPhrases(
        overviewLow = { "$it utrzymuje stabilną niezawodność przy regularnej wymianie oleju i filtrów." },
        overviewMod = { "Dla $it ważne są okresowe przeglądy wynikające z wieku, przebiegu i rodzaju napędu." },
        overviewHigh = { "$it wymaga wzmożonej uwagi — sprawdź układ chłodzenia, skrzynię biegów i zawieszenie." },
        assemblySet = { "Produkcja ($it): dobieraj części po numerze VIN i stosuj olej dopasowany do specyfikacji silnika." },
        assemblyMissing = "Nie wybrano kraju produkcji — ustaw go w profilu, aby zobaczyć uwagi rynkowe.",
        mileageSummary = { d, y -> "Aktualny przebieg: $d (rocznik $y)" },
        cvtIssue = "Przekładnia CVT jest wrażliwa na przegrzanie i opóźnienia wymiany oleju.",
        cvtCheck = "Wymieniaj olej CVT i filtr chłodnicy co 40 000 km.",
        dctIssue = "Skrzynie dwusprzęgłowe (DCT/DSG) szybciej zużywają sprzęgła w korkach.",
        dctCheck = "Unikaj pełzania w korkach i wymieniaj olej co 45–60 tys. km.",
        autoCheck = "Odświeżaj olej w automacie statycznie co 50–60 tys. km.",
        manualCheck = "Co roku sprawdzaj płyn sprzęgła i stan koła dwumasowego.",
        dieselIssue = "Krótkie trasy miejskie w dieslu zatykają filtr DPF i zawór EGR.",
        dieselCheck = "Raz na 2–3 tygodnie wykonaj 25-minutową jazdę trasą dla wypalenia DPF; używaj oleju ACEA C3.",
        hybridIssue = "Czyść kratkę chłodzenia baterii hybrydowej i sprawdzaj płyn falownika.",
        evCheck = "Ładuj na co dzień w zakresie 20–80% i raz w roku serwisuj prowadnice zacisków.",
        petrolCheck = "Wymieniaj olej co 8–10 tys. km oraz kontroluj świece, cewki i układ chłodzenia.",
        earlyMileage = { "Niski przebieg ($it): wymieniaj olej co max 10 000 km i kontroluj geometrię kół." },
        midMileage = { "Średni przebieg ($it): wymień świece, olej w skrzyni, płyn hamulcowy, chłodniczy i tuleje." },
        highMileage = { "Wysoki przebieg ($it): skontroluj rozrząd, pompę wody, termostat i wycieki z uszczelnień." },
        overdueWarn = { "$it zaległe przeglądy serwisowe — wykonaj je w pierwszej kolejności." },
        repeatRepairs = { "Zapisano $it napraw — zleć diagnostykę przyczyn powtarzających się usterek." },
        unloggedHistory = "Brak historii serwisowej dla tego przebiegu — uzupełnij ostatnie wymiany.",
      )
      AppLanguage.UZBEK -> AdvisoryPhrases(
        overviewLow = { "$it muntazam moy va filtr almashtirilganda ishonchliligi barqaror bo'ladi." },
        overviewMod = { "$it uchun yurish masofasi, yili va uzatmalar qutisiga ko'ra profilaktik tekshiruv muhim." },
        overviewHigh = { "$it yuqori e'tibor talab qiluvchi bosqichda — sovutish, karobka va yurish qismini tekshiring." },
        assemblySet = { "Ishlab chiqarilgan davlat ($it): ehtiyot qismlarni VIN bo'yicha tanlang va iqlimga mos moy/antifriz quying." },
        assemblyMissing = "Ishlab chiqarilgan davlat tanlanmagan — model bozor xususiyatlarini ko'rish uchun uni belgilang.",
        mileageSummary = { d, y -> "Joriy yurish: $d ($y-yil)" },
        cvtIssue = "CVT variator qutisi qizib ketish va moyni kech almashtirishga juda ta'sirchan.",
        cvtCheck = "Har 40 000 km da asl CVT moyi va sovutish filtrini almashtiring.",
        dctIssue = "DCT/DSG robot karobka tirbandlikda ko'proq qiziydi va mufta disklari tez yeyiladi.",
        dctCheck = "Tirbandlikda yarim gazda sudralib yurmang, 45–60 ming km da moy va moslashtirish qildiring.",
        autoCheck = "Klassik avtomat quti moyini har 50–60 ming km da qisman yangilab turing.",
        manualCheck = "Mexanik karobkada mufta moyi va ikki massali maxovikni yilda bir tekshiring.",
        dieselIssue = "Dizelda qisqa shahar masofalari DPF filtri va EGR klapanini tez to'ldirib qo'yadi.",
        dieselCheck = "Muntazam ravishda trassada 25 daqiqa yuring va faqat ACEA C3 moyidan foydalaning.",
        hybridIssue = "Gibrid batareya sovutish panjarasini tozalang va inverter antifrizini nazorat qiling.",
        evCheck = "Kundalik quvvatni 20–80% oralig'ida saqlang va tormoz yo'naltiruvchilarini yilda bir moylang.",
        petrolCheck = "Dvigatel moyini har 7 500–10 000 km da almashtiring, shlang va svechalarni tekshiring.",
        earlyMileage = { "Boshlang'ich bosqich ($it): moyni 7 500–10 000 km dan kechiktirmay almashtiring." },
        midMileage = { "O'rta bosqich ($it): svechalar, transmissiya moyi, tormoz suyuqligi va rezinachalarni yangilang." },
        highMileage = { "Yuqori bosqich ($it): GRM zanjiri/kamari, suv nasosi, termostat va moy sizishini tekshiring." },
        overdueWarn = { "$it ta muddati o'tgan texnik xizmat mavjud — avval ularni bajaring." },
        repeatRepairs = { "Tarixda $it ta ta'mir qayd etilgan — takrorlanuvchi nuqsonlar sababini ustada tekshirtiring." },
        unloggedHistory = "Bu yurish uchun servis tarixi hali kiritilmagan — oxirgi moy va tormoz xizmatini kiriting.",
      )
      AppLanguage.KAZAKH -> AdvisoryPhrases(
        overviewLow = { "$it уақтылы май мен сүзгі ауыстырылса сенімділігін жақсы сақтайды." },
        overviewMod = { "$it үшін жүрісіне, жылына және беріліс қорабына қарай алдын алу тексерісі маңызды." },
        overviewHigh = { "$it ерекше назар аударуды қажет ететін кезеңде — салқындату, беріліс қорабы мен жүріс бөлігін тексеріңіз." },
        assemblySet = { "Құрастыру елі ($it): бөлшектерді VIN бойынша сәйкестендіріп, климатқа сай май мен антифриз қолданыңыз." },
        assemblyMissing = "Құрастырылған елі таңдалмаған — нарық ерекшеліктерін көру үшін таңдаңыз.",
        mileageSummary = { d, y -> "Қазіргі жүріс: $d ($y ж.)" },
        cvtIssue = "CVT вариатор қызуға және сұйықтықты кеш ауыстыруға өте сезімтал.",
        cvtCheck = "Әр 40 000 км сайын түпнұсқа CVT майы мен сүзгісін ауыстырыңыз.",
        dctIssue = "DCT/DSG робот қорабы кептелісте қызып, ілінісі тезірек тозады.",
        dctCheck = "Кептелісте жартылай газбен жылжымаңыз, 45–60 мың км сайын майын жаңартыңыз.",
        autoCheck = "Классикалық АКПП майын әр 50–60 мың км сайын ішінара ауыстырып тұрыңыз.",
        manualCheck = "Жылына бір рет ілініс сұйықтығы мен маховик дыбысын тексеріңіз.",
        dieselIssue = "Дизельде қысқа қалалық жүрістер DPF сүзгісі мен EGR клапанын бітейді.",
        dieselCheck = "Айына 2 рет трассада 25 минут жүріп DPF тазалаңыз, тек ACEA C3 майын құйыңыз.",
        hybridIssue = "Гибрид батареясының ауа сүзгісін тазалап, инвертор антифризін тексеріңіз.",
        evCheck = "Күнделікті зарядты 20–80% аралығында ұстап, тежегіш суппорттарын жылына бір майлаңыз.",
        petrolCheck = "Қозғалтқыш майын 7 500–10 000 км сайын ауыстырып, шамдар мен түтіктерді бақылаңыз.",
        earlyMileage = { "Ерте жүріс ($it): май ауыстыруды 10 000 км-ден асырмай, развал-схождение тексеріңіз." },
        midMileage = { "Орта жүріс ($it): оталдыру шамдары, КПП майы, тежегіш сұйықтығы және сайлентблоктарды тексеріңіз." },
        highMileage = { "Үлкен жүріс ($it): ГРМ шынжыры/белдігі, су сорғысы, термостат және май ағуын тексеріңіз." },
        overdueWarn = { "$it мерзімі өткен техникалық қызмет бар — алдымен соларды орындаңыз." },
        repeatRepairs = { "Тарихта $it жөндеу тіркелген — қайталанатын ақаулардың негізгі себебін тексертіңіз." },
        unloggedHistory = "Бұл жүріс бойынша сервис жазбасы әлі енгізілмеген — соңғы май ауыстыру күнін қосыңыз.",
      )
      else -> {
        val label = language.nativeName
        AdvisoryPhrases(
          overviewLow = { "$it ($label) maintains reliable operation with scheduled fluid and filter service." },
          overviewMod = { "$it requires preventive inspection across mileage-sensitive powertrain components." },
          overviewHigh = { "$it is in an elevated attention window — check cooling, gearbox, and suspension thoroughly." },
          assemblySet = { "Production origin ($it): verify OEM parts via VIN and maintain proper oil/coolant grades." },
          assemblyMissing = "Production country not yet specified; select it in vehicle settings for origin guidance.",
          mileageSummary = { d, y -> "$d ($y)" },
          cvtIssue = "CVT gearboxes are heat-sensitive and require punctual fluid replacement.",
          cvtCheck = "Replace CVT fluid and cooler filter every 40,000 km.",
          dctIssue = "Dual-clutch (DCT/DSG) transmissions wear faster in prolonged stop-and-go traffic.",
          dctCheck = "Avoid creeping in heavy traffic and refresh gearbox fluid every 45,000–60,000 km.",
          autoCheck = "Perform drain-and-fill automatic transmission fluid service every 50,000–60,000 km.",
          manualCheck = "Inspect clutch hydraulics and dual-mass flywheel vibration annually.",
          dieselIssue = "Frequent short city trips clog DPF particulate filters and EGR valves.",
          dieselCheck = "Take a 25-minute highway drive regularly for DPF regeneration and use ACEA C3 oil.",
          hybridIssue = "Clean the HV battery cooling intake filter and inspect inverter coolant levels.",
          evCheck = "Keep daily charging between 20% and 80% and lubricate brake caliper pins yearly.",
          petrolCheck = "Change engine oil every 7,500–10,000 km and inspect spark plugs and cooling hoses.",
          earlyMileage = { "Early mileage ($it): keep 7,500–10,000 km oil intervals and wheel alignment." },
          midMileage = { "Mid-life milestone ($it): check spark plugs, transmission oil, brake fluid, coolant, and bushings." },
          highMileage = { "High mileage ($it): inspect timing belt/chain, water pump, thermostat, and seals." },
          overdueWarn = { "$it overdue service item(s) require immediate attention." },
          repeatRepairs = { "$it repairs recorded — inspect recurring systems for root cause." },
          unloggedHistory = "No service history logged yet for this mileage — add oil and brake service dates.",
        )
      }
    }
  }
}
