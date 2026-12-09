package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.Vehicle

data class OemPartsReference(
  val id: String,
  val platformTitle: String,
  val coveredModels: String,
  val oilFilterCode: String,
  val airFilterCode: String,
  val cabinFilterCode: String,
  val sparkPlugSpec: String,
  val batterySpec: String,
  val wiperSizes: String,
  val coolantAndBrakeFluidNote: String,
)

object OemPartsCatalog {

  fun allEntries(): List<OemPartsReference> = listOf(
    OemPartsReference(
      id = "oem_toyota_camry_rav4",
      platformTitle = "Toyota / Lexus 2.0–2.5L (A25A-FKS / 2AR-FE)",
      coveredModels = "Camry XV50/XV70, RAV4 XA40/XA50, Corolla E210, ES250",
      oilFilterCode = "Toyota 90915-YZZN1 / 90915-YZZF1 (Mann W 68/3 or W 610/9)",
      airFilterCode = "17801-25020 / 17801-31131 (Denso / Mann C 26 003)",
      cabinFilterCode = "87139-0E040 / 87139-28020 Charcoal (Mann CUK 22 032)",
      sparkPlugSpec = "Denso FC16HR-Q8 / FK20HR11 Iridium (Gap 1.0–1.1 mm)",
      batterySpec = "12V 60–75Ah EFB/AGM (Group 24F / LN2, 600+ CCA)",
      wiperSizes = "650 mm (26\") Driver + 450 mm (18\") Passenger — U-Hook / Push-Button",
      coolantAndBrakeFluidNote = "Toyota Super Long Life Coolant (Pink SLLC) • Brake Fluid DOT 3 / DOT 4",
    ),
    OemPartsReference(
      id = "oem_hyundai_kia_g4",
      platformTitle = "Hyundai / Kia 1.6–2.4L (Gamma / Nu / Smartstream)",
      coveredModels = "Elantra, Sonata, Tucson, Accent, Kia Cerato, Optima/K5, Sportage, Rio",
      oilFilterCode = "Hyundai/Kia 26300-35505 (Spin-on) or 26350-2S000 (Smartstream Cartridge)",
      airFilterCode = "28113-F2000 / 28113-D3300 (Mann C 28 035)",
      cabinFilterCode = "97133-F2000 / 97133-D1000 (Mann CUK 24 013)",
      sparkPlugSpec = "NGK SILZKR7B11 / LKR6D-10E Iridium (Gap 0.9–1.0 mm)",
      batterySpec = "12V 60–72Ah JIS/DIN LN2–LN3 (600–680 CCA, AGM for ISG Start-Stop)",
      wiperSizes = "650 mm (26\") + 400 mm (16\") — Standard J-Hook",
      coolantAndBrakeFluidNote = "Hyundai/Kia Crown LLC A-110 (Green/Pink Phosphate) • DOT 4 LV",
    ),
    OemPartsReference(
      id = "oem_mercedes_m274_m264",
      platformTitle = "Mercedes-Benz C / E / GLC (M274 / M264 / OM651)",
      coveredModels = "C-Class W204/W205, E-Class W212/W213, GLC X253",
      oilFilterCode = "A270 180 01 09 / A274 180 00 09 (Mann HU 711/6 z)",
      airFilterCode = "A274 094 01 04 / A651 094 00 04 (Mann C 27 009)",
      cabinFilterCode = "A205 835 01 47 Activated Carbon (Mann CUK 26 023)",
      sparkPlugSpec = "NGK SILZKFR8D7S / Bosch ZR6SII3320 Platinum-Iridium (Torque 23 Nm)",
      batterySpec = "12V 80–95Ah AGM (DIN H7/H8, 800–850 CCA, BMS coding required)",
      wiperSizes = "550 mm (22\") + 550 mm (22\") — MB Push-Button / Side-Pin",
      coolantAndBrakeFluidNote = "MB 325.0 Blue or MB 325.6 Violet (G40 Si-OAT) • DOT 4 Plus (MB 331.0)",
    ),
    OemPartsReference(
      id = "oem_bmw_b48_b58_n20",
      platformTitle = "BMW 3 / 5 / X3 / X5 (N20 / B48 / B58 / B47)",
      coveredModels = "3 Series F30/G20, 5 Series F10/G30, X3 F25/G01, X5 F15/G05",
      oilFilterCode = "11428575211 / 11427953129 (Mann HU 6014/1 z or HU 816 x)",
      airFilterCode = "13718577170 / 13718605164 (Mahle LX 4062)",
      cabinFilterCode = "64119321875 Dual-Pack Carbon (Mann CUK 23 014-2)",
      sparkPlugSpec = "NGK SILZKGR8B8S / Champion RERX4ZWYPB (Gap 0.75 mm for Turbo)",
      batterySpec = "12V 90–105Ah AGM (H8/H9, 850–950 CCA — must register via ISTA/OBD)",
      wiperSizes = "600 mm (24\") + 475 mm (19\") — Pinch-Tab",
      coolantAndBrakeFluidNote = "BMW LC-87 (Blue G48) or HT-12 (Green, 2019+) • DOT 4 Low Viscosity",
    ),
    OemPartsReference(
      id = "oem_vag_ea888_ea211",
      platformTitle = "VW / Skoda / Audi 1.4–2.0 TSI (EA211 / EA888)",
      coveredModels = "Golf, Passat, Tiguan, Octavia, Superb, Audi A4/Q5",
      oilFilterCode = "06L 115 562 B (EA888, Mann HU 6013 z) or 04E 115 561 H (EA211, W 712/95)",
      airFilterCode = "5Q0 129 620 B (Mann C 30 005)",
      cabinFilterCode = "5Q0 819 653 / 5Q0 819 669 FreciousPlus Anti-Allergen (FP 26 009)",
      sparkPlugSpec = "NGK PLFER7A8EG / PFR7S8EG Laser Platinum (Gap 0.7–0.8 mm)",
      batterySpec = "12V 68–70Ah EFB+ or AGM (DIN H6/LN3, 680+ CCA, VAG adaptation required)",
      wiperSizes = "650 mm (26\") + 450 mm (18\") — Top-Lock Slim",
      coolantAndBrakeFluidNote = "VW TL 774-J / TL 774-L (G13 or G12evo Violet) • DOT 4 Class 6",
    ),
    OemPartsReference(
      id = "oem_chevrolet_opel_ecotec",
      platformTitle = "Chevrolet / Opel 1.4–1.8L (Cobalt / Cruze / Lacetti / Astra)",
      coveredModels = "Chevrolet Cobalt, Cruze, Malibu, Lacetti, Opel Astra H/J",
      oilFilterCode = "GM 93185674 / 55594651 (Mann HU 612/2 x or Mahle OX 401D)",
      airFilterCode = "GM 13272717 / 96950990 (Mann C 24 028)",
      cabinFilterCode = "GM 13271191 (Mann CUK 2442)",
      sparkPlugSpec = "NGK ZFR6U-9 / IFR7X7G (0.9 mm N/A, 0.7 mm 1.4T Turbo)",
      batterySpec = "12V 60–65Ah DIN (European Reverse Polarity, 540–600 CCA)",
      wiperSizes = "600 mm (24\") + 450 mm (18\") — J-Hook or Pinch-Tab",
      coolantAndBrakeFluidNote = "GM Dex-Cool Orange OAT (G12+) — do NOT mix with green/blue IAT • DOT 4",
    ),
    OemPartsReference(
      id = "oem_nissan_lada_budget",
      platformTitle = "Nissan / Renault / Lada Mass-Market (HR16 / MR20 / VAZ 1.6)",
      coveredModels = "Nissan Qashqai, X-Trail, Sunny, Renault Logan/Duster, Lada Vesta/Niva",
      oilFilterCode = "Nissan 15208-65F0E (Mann W 67/1) / Renault-Lada 152089599R (W 75/3)",
      airFilterCode = "Nissan 16546-4BA1A / Renault 165467674R (Mann C 25 040 / C 27 030)",
      cabinFilterCode = "Nissan 27277-4BA0A / Renault 272773016R (CU 22 011)",
      sparkPlugSpec = "NGK LZKAR6AP-11 (Nissan HR16/MR20) or NGK BKR6E / Denso K20PR-U (VAZ)",
      batterySpec = "12V 60–65Ah D23L or L2 (550–640 CCA)",
      wiperSizes = "650 mm (26\") + 400 mm (16\") (J-Hook / Bayonet)",
      coolantAndBrakeFluidNote = "Nissan L248/L250 Green P-OAT or Renault Glaceol RX Type D • DOT 4",
    ),
  )

  fun recommendForVehicle(vehicle: Vehicle?): OemPartsReference {
    if (vehicle == null) return allEntries().first()
    val make = vehicle.manufacturer.lowercase()
    val model = vehicle.model.lowercase()
    val combined = "$make $model"

    return when {
      "toyota" in combined || "lexus" in combined || "camry" in combined || "corolla" in combined || "rav4" in combined || "prius" in combined ->
        allEntries().first { it.id == "oem_toyota_camry_rav4" }
      "hyundai" in combined || "kia" in combined || "elantra" in combined || "sonata" in combined || "tucson" in combined || "rio" in combined || "optima" in combined || "sportage" in combined ->
        allEntries().first { it.id == "oem_hyundai_kia_g4" }
      "mercedes" in combined || "benz" in combined || "amg" in combined || "w204" in combined || "w212" in combined ->
        allEntries().first { it.id == "oem_mercedes_m274_m264" }
      "bmw" in combined || "mini" in combined ->
        allEntries().first { it.id == "oem_bmw_b48_b58_n20" }
      "volkswagen" in combined || "vw" in combined || "skoda" in combined || "audi" in combined || "seat" in combined || "passat" in combined || "golf" in combined || "octavia" in combined ->
        allEntries().first { it.id == "oem_vag_ea888_ea211" }
      "chevrolet" in combined || "opel" in combined || "cruze" in combined || "cobalt" in combined || "malibu" in combined || "astra" in combined ->
        allEntries().first { it.id == "oem_chevrolet_opel_ecotec" }
      "nissan" in combined || "renault" in combined || "lada" in combined || "vaz" in combined || "dacia" in combined || "niva" in combined ->
        allEntries().first { it.id == "oem_nissan_lada_budget" }
      vehicle.fuelType == FuelType.ELECTRIC ->
        allEntries().first { it.id == "oem_hyundai_kia_g4" }
      else -> allEntries().first()
    }
  }
}
