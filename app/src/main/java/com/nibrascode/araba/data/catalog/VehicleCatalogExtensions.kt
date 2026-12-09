package com.nibrascode.araba.data.catalog

import com.nibrascode.araba.core.model.FuelType
import com.nibrascode.araba.core.model.TransmissionType

data class ResolvedModelSpecs(
  val manufacturer: String,
  val model: String,
  val yearRangeLabel: String,
  val bodyStyle: String,
  val engineSummary: String,
  val engineCapacityCc: Int?,
  val horsePowerRange: String,
  val drivetrain: String,
  val fuelType: FuelType,
  val transmission: TransmissionType,
  val oilViscosity: String,
  val oilCapacityLiters: String,
  val tireSizes: String,
  val coolantSpec: String,
  val brakeFluidSpec: String,
  val assemblyCountries: List<String>,
)

object VehicleCatalogExtensions {

  private fun m(
    name: String,
    minYear: Int = 1995,
    maxYear: Int = 2026,
    countries: List<String>,
    fuel: FuelType? = null,
    trans: TransmissionType? = null,
    engine: String? = null,
    cc: Int? = null,
    hp: String? = null,
    drive: String? = null,
    body: String? = null,
    tires: String? = null,
  ) = CatalogModelSpec(
    name = name,
    minYear = minYear,
    maxYear = maxYear,
    assemblyCountries = countries,
    typicalFuelType = fuel,
    typicalTransmission = trans,
    engineSummary = engine,
    typicalCapacityCc = cc,
    horsePowerRange = hp,
    drivetrain = drive,
    bodyStyle = body,
    tireSizes = tires,
  )

  val extraCatalogMakes: List<CatalogMakeSpec> = listOf(
    CatalogMakeSpec(
      manufacturer = "Dacia",
      defaultAssemblyCountries = listOf("Romania", "Morocco"),
      models = listOf(
        m("Logan", 2004, 2026, listOf("Romania", "Morocco", "Russia"), FuelType.PETROL, TransmissionType.MANUAL, "1.0 TCe / 1.5 dCi / 1.6 MPI", 999, "75–110 hp", "FWD", "Sedan", "185/65 R15 • 195/55 R16"),
        m("Sandero", 2008, 2026, listOf("Romania", "Morocco"), FuelType.PETROL, TransmissionType.MANUAL, "1.0 TCe / 1.5 dCi", 999, "75–110 hp", "FWD", "Hatchback", "185/65 R15 • 195/55 R16"),
        m("Duster", 2010, 2026, listOf("Romania"), FuelType.DIESEL, TransmissionType.MANUAL, "1.3 TCe / 1.5 dCi / 1.6 Hybrid", 1461, "115–150 hp", "FWD / 4WD", "SUV", "215/65 R16 • 215/60 R17"),
        m("Jogger", 2022, 2026, listOf("Romania", "Morocco"), FuelType.HYBRID, TransmissionType.AUTOMATIC, "1.0 TCe / 1.6 Hybrid 140", 1598, "110–140 hp", "FWD", "MPV / Wagon", "205/60 R16"),
        m("Spring", 2021, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Electric 26.8 kWh", null, "45–65 hp", "FWD", "City EV", "165/70 R14"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "MINI",
      defaultAssemblyCountries = listOf("UK", "Germany", "Netherlands", "China"),
      models = listOf(
        m("Cooper / Hatch", 2001, 2026, listOf("UK", "Netherlands"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L / 2.0L TwinPower Turbo", 1499, "136–204 hp", "FWD", "Hatchback", "195/55 R16 • 205/45 R17"),
        m("Countryman", 2010, 2026, listOf("Germany", "Netherlands"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L / 2.0L Turbo ALL4", 1998, "136–306 hp", "FWD / AWD", "Compact SUV", "225/55 R17 • 225/50 R18"),
        m("Clubman", 2007, 2024, listOf("UK"), FuelType.PETROL, TransmissionType.DCT, "1.5L / 2.0L Turbo", 1998, "136–306 hp", "FWD / AWD", "Estate / Wagon", "225/45 R17"),
        m("Aceman", 2024, 2026, listOf("China", "UK"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Single Motor EV 42.5–54.2 kWh", null, "184–218 hp", "FWD", "Electric Crossover", "225/50 R18"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Acura",
      defaultAssemblyCountries = listOf("USA", "Canada", "Japan"),
      models = listOf(
        m("Integra", 2023, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.CVT, "1.5L VTEC Turbo / 2.0L Type S", 1498, "200–320 hp", "FWD", "Liftback Sedan", "215/50 R17 • 235/40 R18"),
        m("TLX", 2015, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0L Turbo / 3.0L V6 Turbo", 1996, "272–355 hp", "FWD / SH-AWD", "Sport Sedan", "235/50 R18 • 255/40 R19"),
        m("RDX", 2007, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0L VTEC Turbo", 1996, "272 hp", "SH-AWD", "Crossover SUV", "235/55 R19 • 255/45 R20"),
        m("MDX", 2001, 2026, listOf("USA", "Canada"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.5L V6 i-VTEC / 3.0L Turbo", 3471, "290–355 hp", "SH-AWD", "3-Row SUV", "255/50 R20 • 275/40 R21"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Isuzu",
      defaultAssemblyCountries = listOf("Thailand", "Japan", "India"),
      typicalFuelType = FuelType.DIESEL,
      models = listOf(
        m("D-Max", 2002, 2026, listOf("Thailand", "India"), FuelType.DIESEL, TransmissionType.AUTOMATIC, "1.9L / 3.0L Turbo Diesel", 2999, "150–190 hp", "RWD / 4WD", "Pickup", "255/65 R17 • 265/60 R18"),
        m("MU-X", 2014, 2026, listOf("Thailand"), FuelType.DIESEL, TransmissionType.AUTOMATIC, "1.9L / 3.0L Turbo Diesel", 2999, "150–190 hp", "RWD / 4WD", "Body-on-Frame SUV", "255/60 R18 • 265/50 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "KGM / SsangYong",
      defaultAssemblyCountries = listOf("South Korea"),
      models = listOf(
        m("Torres", 2022, 2026, listOf("South Korea"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L e-XGDi Turbo", 1497, "170 hp", "FWD / AWD", "Midsize SUV", "235/55 R18 • 245/45 R20"),
        m("Korando", 2010, 2026, listOf("South Korea"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L Turbo / 1.6L Diesel", 1497, "136–163 hp", "FWD / AWD", "Compact SUV", "225/60 R17 • 235/55 R18"),
        m("Rexton", 2001, 2026, listOf("South Korea"), FuelType.DIESEL, TransmissionType.AUTOMATIC, "2.2L e-XDi Turbo Diesel", 2157, "181–202 hp", "RWD / 4WD", "7-Seat SUV", "255/60 R18 • 255/50 R20"),
        m("Tivoli", 2015, 2026, listOf("South Korea"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L Turbo / 1.6L MPI", 1497, "128–163 hp", "FWD / AWD", "Subcompact SUV", "215/45 R18"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "MG",
      defaultAssemblyCountries = listOf("China", "Thailand", "UK"),
      models = listOf(
        m("ZS / ZS EV", 2017, 2026, listOf("China", "Thailand"), FuelType.PETROL, TransmissionType.CVT, "1.5L / 1.0T / EV 51–72 kWh", 1498, "106–177 hp", "FWD", "Crossover SUV", "215/55 R17"),
        m("HS", 2019, 2026, listOf("China", "Thailand"), FuelType.PLUG_IN_HYBRID, TransmissionType.DCT, "1.5L Turbo / PHEV", 1490, "162–258 hp", "FWD", "Midsize SUV", "235/50 R18"),
        m("MG4 EV", 2022, 2026, listOf("China", "Thailand"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Rear/Dual Motor EV 51–77 kWh", null, "170–435 hp", "RWD / AWD", "Electric Hatchback", "215/50 R17 • 235/45 R18"),
        m("MG5 / GT", 2020, 2026, listOf("China"), FuelType.PETROL, TransmissionType.CVT, "1.5L / 1.5L Turbo", 1498, "114–173 hp", "FWD", "Sedan", "205/55 R16 • 215/50 R17"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Jetour",
      defaultAssemblyCountries = listOf("China"),
      models = listOf(
        m("Dashing", 2022, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "1.5T / 1.6T GDI", 1598, "156–197 hp", "FWD", "Crossover SUV", "235/55 R19 • 255/45 R20"),
        m("X70 Plus", 2020, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "1.5T / 1.6T GDI", 1598, "156–197 hp", "FWD", "7-Seat SUV", "235/60 R18 • 255/45 R20"),
        m("X90 Plus", 2021, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "1.6T / 2.0T GDI", 1998, "197–254 hp", "FWD", "Full-Size SUV", "255/45 R20"),
        m("T2 / Traveller", 2023, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "2.0T GDI 4WD", 1998, "254 hp", "AWD", "Off-Road SUV", "255/60 R19 • 255/55 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Zeekr",
      defaultAssemblyCountries = listOf("China"),
      typicalFuelType = FuelType.ELECTRIC,
      models = listOf(
        m("001", 2021, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Dual Motor 100 kWh", null, "272–789 hp", "RWD / AWD", "Shooting Brake EV", "255/45 R21"),
        m("X", 2023, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Single/Dual Motor 66 kWh", null, "272–428 hp", "RWD / AWD", "Compact SUV EV", "235/50 R19"),
        m("007", 2024, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "800V EV 75–100 kWh", null, "421–646 hp", "RWD / AWD", "Electric Sedan", "245/45 R19"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Li Auto",
      defaultAssemblyCountries = listOf("China"),
      typicalFuelType = FuelType.PLUG_IN_HYBRID,
      models = listOf(
        m("L7", 2023, 2026, listOf("China"), FuelType.PLUG_IN_HYBRID, TransmissionType.SINGLE_SPEED, "1.5T Range Extender EREV", 1496, "449 hp", "AWD", "5-Seat EREV SUV", "255/50 R20 • 265/45 R21"),
        m("L8", 2022, 2026, listOf("China"), FuelType.PLUG_IN_HYBRID, TransmissionType.SINGLE_SPEED, "1.5T Range Extender EREV", 1496, "449 hp", "AWD", "6-Seat EREV SUV", "255/50 R20 • 265/45 R21"),
        m("L9", 2022, 2026, listOf("China"), FuelType.PLUG_IN_HYBRID, TransmissionType.SINGLE_SPEED, "1.5T Range Extender EREV", 1496, "449 hp", "AWD", "Flagship EREV SUV", "265/45 R21"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Hongqi",
      defaultAssemblyCountries = listOf("China"),
      models = listOf(
        m("H5", 2018, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5T / 2.0T / Hybrid", 1989, "169–224 hp", "FWD", "Executive Sedan", "225/50 R18"),
        m("H9", 2020, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "2.0T MHEV / 3.0L V6 SC", 1989, "252–283 hp", "RWD", "Luxury Sedan", "245/40 R20"),
        m("E-HS9", 2020, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Dual Motor 99–120 kWh", null, "436–551 hp", "AWD", "Flagship Electric SUV", "265/45 R21"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Tank",
      defaultAssemblyCountries = listOf("China"),
      models = listOf(
        m("300", 2021, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T / 2.0T Hi4-T Hybrid", 1967, "220–408 hp", "4WD", "Body-on-Frame Off-Road", "265/65 R17 • 265/60 R18"),
        m("500", 2022, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.0T V6 TwinTurbo / 2.0T Hi4-T", 2993, "354–408 hp", "4WD", "Full-Size Off-Road SUV", "265/55 R19 • 265/50 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Exeed",
      defaultAssemblyCountries = listOf("China"),
      models = listOf(
        m("LX", 2019, 2026, listOf("China"), FuelType.PETROL, TransmissionType.DCT, "1.5T / 1.6T GDI", 1598, "147–197 hp", "FWD / AWD", "Compact SUV", "225/60 R18"),
        m("TXL", 2020, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.6T / 2.0T GDI", 1998, "197–249 hp", "AWD", "Midsize SUV", "225/55 R19 • 245/45 R20"),
        m("VX", 2021, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T GDI", 1998, "249–261 hp", "AWD", "7-Seat Flagship SUV", "245/45 R20"),
        m("RX / Yaoguang", 2023, 2026, listOf("China"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T GDI / C-DM Hybrid", 1998, "249–367 hp", "AWD", "Coupe SUV", "245/50 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "RAM",
      defaultAssemblyCountries = listOf("USA", "Mexico"),
      models = listOf(
        m("1500", 2009, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.6L V6 / 5.7L HEMI / 3.0T Hurricane", 2993, "305–540 hp", "RWD / 4WD", "Full-Size Pickup", "275/55 R20 • 285/45 R22"),
        m("2500 / Heavy Duty", 2010, 2026, listOf("Mexico", "USA"), FuelType.DIESEL, TransmissionType.AUTOMATIC, "6.7L Cummins Diesel / 6.4L HEMI", 6690, "370–420 hp", "RWD / 4WD", "Heavy Duty Pickup", "275/70 R18"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Lincoln",
      defaultAssemblyCountries = listOf("USA", "Canada", "China"),
      models = listOf(
        m("Corsair", 2020, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T EcoBoost / 2.5L PHEV", 1999, "250–266 hp", "FWD / AWD", "Luxury Compact SUV", "225/55 R19"),
        m("Nautilus", 2019, 2026, listOf("China", "Canada"), FuelType.HYBRID, TransmissionType.AUTOMATIC, "2.0L Turbo / Hybrid", 1995, "250–310 hp", "AWD", "Luxury Midsize SUV", "255/50 R20 • 255/45 R21"),
        m("Aviator", 2020, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.0L V6 TwinTurbo", 2956, "400 hp", "RWD / AWD", "3-Row Luxury SUV", "275/45 R21 • 275/40 R22"),
        m("Navigator", 1998, 2026, listOf("USA"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.5L V6 EcoBoost TwinTurbo", 3496, "440 hp", "4WD", "Flagship SUV", "285/45 R22"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Chrysler",
      defaultAssemblyCountries = listOf("Canada", "USA", "Mexico"),
      models = listOf(
        m("300", 2005, 2023, listOf("Canada"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.6L V6 / 5.7L HEMI", 3604, "292–363 hp", "RWD / AWD", "Full-Size Sedan", "225/60 R18 • 245/45 R20"),
        m("Pacifica", 2017, 2026, listOf("Canada"), FuelType.HYBRID, TransmissionType.AUTOMATIC, "3.6L Pentastar V6 / PHEV", 3604, "260–287 hp", "FWD / AWD", "Minivan", "235/65 R17 • 245/50 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Cupra",
      defaultAssemblyCountries = listOf("Spain", "Germany", "Hungary"),
      models = listOf(
        m("Formentor", 2020, 2026, listOf("Spain"), FuelType.PETROL, TransmissionType.DCT, "1.5 eTSI / 2.0 TSI VZ / PHEV", 1984, "150–333 hp", "FWD / 4Drive", "Sport Crossover", "245/45 R18 • 245/40 R19"),
        m("Leon", 2020, 2026, listOf("Spain"), FuelType.PETROL, TransmissionType.DCT, "1.5 eTSI / 2.0 TSI / e-Hybrid", 1984, "150–300 hp", "FWD", "Hot Hatch / Wagon", "225/40 R18 • 235/35 R19"),
        m("Born", 2021, 2026, listOf("Germany"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "MEB EV 58–79 kWh", null, "204–326 hp", "RWD", "Electric Hatchback", "215/50 R19 • 215/45 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Polestar",
      defaultAssemblyCountries = listOf("China", "USA"),
      typicalFuelType = FuelType.ELECTRIC,
      models = listOf(
        m("Polestar 2", 2020, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Single/Dual Motor 69–82 kWh", null, "272–476 hp", "RWD / AWD", "Electric Fastback", "245/45 R19 • 245/40 R20"),
        m("Polestar 3", 2024, 2026, listOf("USA", "China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Dual Motor 111 kWh", null, "489–517 hp", "AWD", "Performance Electric SUV", "265/45 R21"),
        m("Polestar 4", 2024, 2026, listOf("China"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Single/Dual Motor 100 kWh", null, "272–544 hp", "RWD / AWD", "SUV Coupe EV", "255/45 R20"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Maserati",
      defaultAssemblyCountries = listOf("Italy"),
      models = listOf(
        m("Ghibli", 2014, 2024, listOf("Italy"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T Hybrid / 3.0L V6 TwinTurbo", 2979, "330–580 hp", "RWD / AWD", "Luxury Sport Sedan", "245/45 R19 • 285/35 R20"),
        m("Levante", 2016, 2025, listOf("Italy"), FuelType.PETROL, TransmissionType.AUTOMATIC, "3.0L V6 / 3.8L V8 TwinTurbo", 2979, "350–580 hp", "AWD", "Luxury SUV", "265/45 R20 • 295/35 R21"),
        m("Grecale", 2022, 2026, listOf("Italy"), FuelType.PETROL, TransmissionType.AUTOMATIC, "2.0T MHEV / 3.0T Nettuno", 1995, "300–530 hp", "AWD", "Midsize Luxury SUV", "255/45 R20 • 295/35 R21"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Rivian",
      defaultAssemblyCountries = listOf("USA"),
      typicalFuelType = FuelType.ELECTRIC,
      models = listOf(
        m("R1S", 2022, 2026, listOf("USA"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Dual/Tri/Quad Motor EV 105–149 kWh", null, "533–1025 hp", "AWD", "3-Row Electric SUV", "275/60 R20 • 275/50 R22"),
        m("R1T", 2021, 2026, listOf("USA"), FuelType.ELECTRIC, TransmissionType.SINGLE_SPEED, "Dual/Tri/Quad Motor EV 105–149 kWh", null, "533–1025 hp", "AWD", "Electric Pickup", "275/65 R20 • 275/55 R21"),
      ),
    ),
    CatalogMakeSpec(
      manufacturer = "Daihatsu",
      defaultAssemblyCountries = listOf("Japan", "Indonesia", "Malaysia"),
      models = listOf(
        m("Terios", 1997, 2026, listOf("Indonesia", "Japan"), FuelType.PETROL, TransmissionType.AUTOMATIC, "1.5L Dual VVT-i", 1496, "104 hp", "RWD / 4WD", "Compact SUV", "215/65 R16"),
        m("Mira / Cuore", 1995, 2025, listOf("Japan"), FuelType.PETROL, TransmissionType.CVT, "0.66L Kei / 1.0L", 658, "49–64 hp", "FWD / 4WD", "Kei Hatchback", "155/65 R14"),
        m("Rocky", 2019, 2026, listOf("Japan", "Indonesia"), FuelType.PETROL, TransmissionType.CVT, "1.0L Turbo / 1.2L e-Smart", 996, "98–106 hp", "FWD / AWD", "Subcompact SUV", "195/60 R17"),
      ),
    ),
  )

  fun resolveModelSpecs(
    manufacturer: String,
    model: String,
    modelYear: Int? = null,
    fuelOverride: FuelType? = null,
    transmissionOverride: TransmissionType? = null,
  ): ResolvedModelSpecs? {
    if (manufacturer.isBlank() || model.isBlank()) return null
    val makeSpec = VehicleCatalog.findMakeSpec(manufacturer)
    val modelSpec = VehicleCatalog.findModelSpec(manufacturer, model)
    val fuel = fuelOverride ?: modelSpec?.typicalFuelType ?: makeSpec?.typicalFuelType ?: FuelType.PETROL
    val trans = transmissionOverride
      ?: modelSpec?.typicalTransmission
      ?: inferTransmission(manufacturer, model, fuel)
    val cc = modelSpec?.typicalCapacityCc ?: inferCapacityCc(model, fuel)
    val engine = modelSpec?.engineSummary ?: inferEngineSummary(manufacturer, model, fuel, cc)
    val hp = modelSpec?.horsePowerRange ?: inferHorsepower(fuel, cc, model)
    val drive = modelSpec?.drivetrain ?: inferDrivetrain(model)
    val body = modelSpec?.bodyStyle ?: inferBodyStyle(model)
    val tires = modelSpec?.tireSizes ?: inferTireSizes(body)
    val (oilVisc, oilCap) = inferOilSpec(manufacturer, fuel, cc)
    val coolant = inferCoolantSpec(manufacturer, fuel)
    val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val minY = modelSpec?.minYear ?: 1985
    val maxY = modelSpec?.maxYear ?: (currentYear + 1)
    val yearSpan = if (modelYear != null && modelYear in 1950..(currentYear + 2)) {
      "$modelYear ($minY–$maxY)"
    } else {
      "$minY–$maxY"
    }

    return ResolvedModelSpecs(
      manufacturer = makeSpec?.manufacturer ?: manufacturer.trim(),
      model = modelSpec?.name ?: model.trim(),
      yearRangeLabel = yearSpan,
      bodyStyle = body,
      engineSummary = engine,
      engineCapacityCc = cc,
      horsePowerRange = hp,
      drivetrain = drive,
      fuelType = fuel,
      transmission = trans,
      oilViscosity = oilVisc,
      oilCapacityLiters = oilCap,
      tireSizes = tires,
      coolantSpec = coolant,
      brakeFluidSpec = "DOT 4 / DOT 4 LV",
      assemblyCountries = modelSpec?.assemblyCountries
        ?: makeSpec?.defaultAssemblyCountries
        ?: VehicleCatalog.ALL_ASSEMBLY_COUNTRIES,
    )
  }

  private fun inferTransmission(make: String, model: String, fuel: FuelType): TransmissionType {
    val mk = make.lowercase()
    val md = model.lowercase()
    return when {
      fuel == FuelType.ELECTRIC -> TransmissionType.SINGLE_SPEED
      "prius" in md || "e-tech" in md || ("hybrid" in md && "toyota" in mk) -> TransmissionType.CVT
      "nissan" in mk && ("qashqai" in md || "x-trail" in md || "juke" in md || "altima" in md || "sentra" in md || "murano" in md || "sunny" in md) -> TransmissionType.CVT
      "subaru" in mk -> TransmissionType.CVT
      ("honda" in mk && ("civic" in md || "hr-v" in md || "cr-v" in md || "accord" in md || "fit" in md || "city" in md)) -> TransmissionType.CVT
      "volkswagen" in mk || "audi" in mk || "skoda" in mk || "seat" in mk || "chery" in mk || "geely" in mk || "changan" in mk || "haval" in mk -> TransmissionType.DCT
      "lada" in mk || "dacia" in mk -> TransmissionType.MANUAL
      else -> TransmissionType.AUTOMATIC
    }
  }

  private fun inferCapacityCc(model: String, fuel: FuelType): Int? {
    if (fuel == FuelType.ELECTRIC) return null
    val md = model.lowercase()
    return when {
      "land cruiser" in md || "patrol" in md || "lx" in md || "qx80" in md || "escalade" in md || "tahoe" in md || "suburban" in md || "yukon" in md || "tundra" in md || "expedition" in md -> 3445
      "prado" in md || "4runner" in md || "gx" in md || "pajero" in md || "fortuner" in md || "hilux" in md || "tacoma" in md -> 2694
      "camry" in md || "rav4" in md || "highlander" in md || "sonata" in md || "k5" in md || "optima" in md || "sorento" in md || "santa fe" in md || "accord" in md || "es" in md || "rx" in md -> 2487
      "x5" in md || "x6" in md || "x7" in md || "gle" in md || "gls" in md || "q7" in md || "q8" in md || "cayenne" in md || "range rover" in md || "defender" in md || "palisade" in md || "telluride" in md -> 2998
      "yaris" in md || "polo" in md || "i10" in md || "i20" in md || "picanto" in md || "rio" in md || "clio" in md || "swift" in md || "fabia" in md || "208" in md || "c3" in md || "corsa" in md -> 1498
      else -> 1998
    }
  }

  private fun inferEngineSummary(make: String, model: String, fuel: FuelType, cc: Int?): String {
    if (fuel == FuelType.ELECTRIC) return "Permanent Magnet Synchronous EV"
    val liters = cc?.let { "%.1fL".format(java.util.Locale.US, it / 1000.0) } ?: "2.0L"
    val suffix = when (fuel) {
      FuelType.DIESEL -> "Turbo Diesel"
      FuelType.HYBRID -> "Hybrid DOHC"
      FuelType.PLUG_IN_HYBRID -> "Plug-in Hybrid"
      FuelType.PETROL -> when {
        "bmw" in make.lowercase() || "audi" in make.lowercase() || "mercedes" in make.lowercase() || "volkswagen" in make.lowercase() || "volvo" in make.lowercase() || "porsche" in make.lowercase() -> "TwinPower / Direct-Injection Turbo"
        "chery" in make.lowercase() || "geely" in make.lowercase() || "changan" in make.lowercase() || "haval" in make.lowercase() -> "Turbo GDI"
        else -> "DOHC i4 / V6"
      }
      FuelType.ELECTRIC -> "EV"
    }
    return "$liters $suffix"
  }

  private fun inferHorsepower(fuel: FuelType, cc: Int?, model: String): String = when {
    fuel == FuelType.ELECTRIC -> "204–450 hp"
    cc == null -> "150–250 hp"
    cc >= 3400 || "911" in model.lowercase() || "mustang" in model.lowercase() || "g-class" in model.lowercase() -> "300–450 hp"
    cc >= 2800 -> "240–340 hp"
    cc >= 2200 -> "180–230 hp"
    cc >= 1800 -> "145–204 hp"
    else -> "95–150 hp"
  }

  private fun inferDrivetrain(model: String): String {
    val md = model.lowercase()
    return when {
      "land cruiser" in md || "prado" in md || "patrol" in md || "wrangler" in md || "g-class" in md || "defender" in md || "hilux" in md || "ranger" in md || "f-150" in md || "pajero" in md || "l200" in md || "jimny" in md || "bronco" in md || "niva" in md -> "4WD / 4x4"
      "x" in md || "q" in md || "gl" in md || "xc" in md || "rav4" in md || "tucson" in md || "sportage" in md || "sorento" in md || "santa fe" in md || "forester" in md || "outback" in md || "cx-" in md || "cayenne" in md || "macan" in md || "tiguan" in md || "touareg" in md || "cr-v" in md -> "FWD / AWD"
      "bmw" in md || "3 series" in md || "5 series" in md || "7 series" in md || "c-class" in md || "e-class" in md || "s-class" in md -> "RWD / AWD"
      else -> "FWD"
    }
  }

  private fun inferBodyStyle(model: String): String {
    val md = model.lowercase()
    return when {
      "f-150" in md || "hilux" in md || "ranger" in md || "tacoma" in md || "tundra" in md || "silverado" in md || "sierra" in md || "l200" in md || "cybertruck" in md -> "Pickup Truck"
      "vito" in md || "sprinter" in md || "transporter" in md || "sienna" in md || "odyssey" in md || "carnival" in md || "caddy" in md || "berlingo" in md || "doblo" in md -> "MPV / Van"
      "golf" in md || "polo" in md || "yaris" in md || "i10" in md || "i20" in md || "i30" in md || "ceed" in md || "clio" in md || "208" in md || "308" in md || "c3" in md || "corsa" in md || "astra" in md || "swift" in md || "fabia" in md || "1 series" in md || "a-class" in md -> "Hatchback"
      "land cruiser" in md || "prado" in md || "rav4" in md || "highlander" in md || "tucson" in md || "santa fe" in md || "sportage" in md || "sorento" in md || "tiguan" in md || "touareg" in md || "qashqai" in md || "x-trail" in md || "cr-v" in md || "hr-v" in md || "cx-" in md || "forester" in md || "outlander" in md || "vitara" in md || "escape" in md || "explorer" in md || "tahoe" in md || "yukon" in md || "escalade" in md || "gle" in md || "glc" in md || "gls" in md || "glb" in md || "gla" in md || "g-class" in md || "x1" in md || "x3" in md || "x4" in md || "x5" in md || "x6" in md || "x7" in md || "q3" in md || "q5" in md || "q7" in md || "q8" in md || "xc" in md || "cayenne" in md || "macan" in md || "tiggo" in md || "coolray" in md || "monjaro" in md || "jolion" in md || "h6" in md || "uni-k" in md || "cs" in md || "model y" in md || "niva" in md -> "SUV / Crossover"
      else -> "Sedan / Fastback"
    }
  }

  private fun inferTireSizes(bodyStyle: String): String = when (bodyStyle) {
    "Pickup Truck" -> "265/65 R17 • 265/60 R18"
    "SUV / Crossover" -> "225/60 R18 • 235/55 R19 • 255/45 R20"
    "Hatchback" -> "195/65 R15 • 205/55 R16 • 225/45 R17"
    "MPV / Van" -> "215/65 R16C • 225/55 R17"
    else -> "205/55 R16 • 215/55 R17 • 235/45 R18"
  }

  private fun inferOilSpec(make: String, fuel: FuelType, cc: Int?): Pair<String, String> {
    if (fuel == FuelType.ELECTRIC) return "EV Gear Oil (75W)" to "1.0 L (Gearbox)"
    val mk = make.lowercase()
    val visc = when {
      fuel == FuelType.DIESEL -> "5W-30 / 5W-40 ACEA C3"
      "toyota" in mk || "lexus" in mk || "honda" in mk || "subaru" in mk || "mazda" in mk -> "0W-20 / 5W-30 API SP"
      "bmw" in mk || "mercedes" in mk || "audi" in mk || "volkswagen" in mk || "porsche" in mk || "skoda" in mk -> "5W-30 / 0W-20 VW504/MB229.5"
      else -> "5W-30 API SP / ILSAC GF-6"
    }
    val cap = when {
      cc == null -> "4.5 L"
      cc >= 3400 -> "6.5–7.5 L"
      cc >= 2800 -> "6.0–6.8 L"
      cc >= 2200 -> "4.8–5.5 L"
      cc >= 1800 -> "4.2–4.8 L"
      else -> "3.6–4.2 L"
    }
    return visc to cap
  }

  private fun inferCoolantSpec(make: String, fuel: FuelType): String {
    val mk = make.lowercase()
    return when {
      fuel == FuelType.ELECTRIC -> "Low-Conductivity EV Coolant"
      "toyota" in mk || "lexus" in mk -> "Toyota Super Long Life (Pink)"
      "volkswagen" in mk || "audi" in mk || "skoda" in mk || "seat" in mk || "porsche" in mk -> "G12++ / G12evo (Violet)"
      "bmw" in mk || "mini" in mk -> "BMW HT-12 / LC-87 (Blue-Green)"
      "mercedes" in mk -> "MB 325.0 / 325.6 (Pink/Blue)"
      "honda" in mk || "acura" in mk || "nissan" in mk -> "Phosphate HOAT (Blue)"
      else -> "OAT Long-Life Ethylene Glycol"
    }
  }
}
