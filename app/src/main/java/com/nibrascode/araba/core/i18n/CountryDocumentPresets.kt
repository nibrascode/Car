package com.nibrascode.araba.core.i18n

import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.DocumentCategory

object CountryDocumentPresets {
  fun suggestedTitle(
    region: CountryRegion,
    category: DocumentCategory,
    strings: AppStrings,
  ): String {
    return when (category) {
      DocumentCategory.REGISTRATION -> when (region) {
        CountryRegion.AZERBAIJAN -> "Texniki Pasport"
        CountryRegion.TURKEY -> "Araç Ruhsatı"
        CountryRegion.SAUDI_ARABIA -> "Istimara (استمارة)"
        CountryRegion.UAE -> "Mulkiya (ملكية)"
        CountryRegion.UNITED_KINGDOM -> "V5C Logbook"
        CountryRegion.RUSSIA -> "СТС / ПТС"
        else -> strings.docCatRegistration
      }
      DocumentCategory.INSPECTION -> when (region) {
        CountryRegion.AZERBAIJAN -> "Texniki Baxış"
        CountryRegion.TURKEY -> "TÜVTÜRK Muayene"
        CountryRegion.SAUDI_ARABIA -> "Fahas (الفحص الدوري)"
        CountryRegion.UAE -> "RTA / Tasjeel"
        CountryRegion.UNITED_KINGDOM -> "MOT Certificate"
        CountryRegion.EUROPE -> "TÜV / Technical Inspection"
        CountryRegion.RUSSIA -> "Диагностическая карта"
        else -> strings.docCatInspection
      }
      DocumentCategory.INSURANCE -> when (region) {
        CountryRegion.AZERBAIJAN -> "İcbari / KASKO Sığorta"
        CountryRegion.TURKEY -> "Trafik / Kasko Sigortası"
        CountryRegion.RUSSIA -> "ОСАГО / КАСКО"
        else -> strings.docCatInsurance
      }
      else -> strings.documentCategoryLabel(category)
    }
  }
}
