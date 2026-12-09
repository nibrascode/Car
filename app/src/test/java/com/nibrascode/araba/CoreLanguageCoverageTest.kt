package com.nibrascode.araba

import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.StringsAr
import com.nibrascode.araba.core.i18n.StringsAz
import com.nibrascode.araba.core.i18n.StringsEn
import com.nibrascode.araba.core.i18n.StringsRu
import com.nibrascode.araba.core.i18n.StringsTr
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the five core languages against untranslated (English) leftovers and blanks. */
class CoreLanguageCoverageTest {

  /** Brand names / technical terms that are legitimately identical to English. */
  private val allowedSame = setOf("getAppName", "getRegModel", "getSosLightCheckEngineTitle")

  private fun AppStrings.stringValues(): Map<String, String> =
    AppStrings::class.java.methods
      .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.returnType == String::class.java }
      .associate { it.name to (it.invoke(this) as String) }

  private val english = StringsEn.stringValues()

  @Test
  fun noBlankStringsInCoreLanguages() {
    listOf(StringsEn, StringsAz, StringsTr, StringsRu, StringsAr).forEach { lang ->
      val blanks = lang.stringValues().filterValues { it.isBlank() }.keys
      assertTrue("${lang.javaClass.simpleName} blank: $blanks", blanks.isEmpty())
    }
  }

  @Test
  fun coreLanguagesHaveNoEnglishLeftovers() {
    listOf(StringsAz, StringsTr, StringsRu, StringsAr).forEach { lang ->
      val leftovers = lang.stringValues().filter { (k, v) ->
        k !in allowedSame && v == english[k] && Regex("[A-Za-z]{4,}").containsMatchIn(v)
      }.keys
      assertTrue("${lang.javaClass.simpleName} untranslated: $leftovers", leftovers.isEmpty())
    }
  }

  @Test
  fun arabicStringsAreWrittenInArabicScript() {
    val arabic = Regex("[\\u0600-\\u06FF]")
    val latinOnly = StringsAr.stringValues().filter { (k, v) ->
      k !in allowedSame && Regex("[A-Za-z]{4,}").containsMatchIn(v) && !arabic.containsMatchIn(v)
    }.keys
    assertTrue("Arabic strings without Arabic script: $latinOnly", latinOnly.size <= 5)
  }
}
