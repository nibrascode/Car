package com.nibrascode.araba

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.CountryRegion
import com.nibrascode.araba.core.model.ThemeMode
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.onboarding.OnboardingScreen
import com.nibrascode.araba.ui.settings.SettingsScreen
import com.nibrascode.araba.ui.theme.CarCareTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingAndSettingsPickersRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `onboarding compact pickers switch language and country region`() {
    var selectedLang by mutableStateOf(AppLanguage.ARABIC)
    var selectedCountry by mutableStateOf(CountryRegion.GLOBAL)
    var observedDirection: LayoutDirection? = null
    var completed = false

    composeTestRule.setContent {
      val strings = stringsForLanguage(selectedLang)
      val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides dir,
      ) {
        observedDirection = LocalLayoutDirection.current
        CarCareTheme(themeMode = ThemeMode.DARK, language = selectedLang) {
          OnboardingScreen(
            preferences = UserPreferences(
              language = selectedLang,
              countryRegion = selectedCountry,
            ),
            onSelectLanguage = { selectedLang = it },
            onSelectCountry = { selectedCountry = it },
            onSelectDistanceUnit = {},
            onSelectNumeralStyle = {},
            onSelectCurrency = {},
            onCompleteOnboarding = { completed = true },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(LayoutDirection.Rtl, observedDirection)
    val arStrings = stringsForLanguage(AppLanguage.ARABIC)
    composeTestRule.onNodeWithText(arStrings.onboardingTitle).assertIsDisplayed()

    // Language options are collapsed until tapped
    composeTestRule.onNodeWithTag("lang_option_az").assertDoesNotExist()
    composeTestRule.onNodeWithTag("onboarding_language_selector").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lang_option_az").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppLanguage.AZERBAIJANI, selectedLang)
    assertEquals(LayoutDirection.Ltr, observedDirection)

    // Country picker opens on tap and selects Azerbaijan
    composeTestRule.onNodeWithTag("onboarding_country_selector").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("country_option_AZ").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(CountryRegion.AZERBAIJAN, selectedCountry)

    composeTestRule.onNodeWithTag("onboarding_get_started").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(completed)
  }

  @Test
  fun `settings compact pickers open on tap and update language and country`() {
    var selectedLang by mutableStateOf(AppLanguage.ENGLISH)
    var selectedCountry by mutableStateOf(CountryRegion.GLOBAL)

    composeTestRule.setContent {
      val strings = stringsForLanguage(selectedLang)
      val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides dir,
      ) {
        CarCareTheme(themeMode = ThemeMode.DARK, language = selectedLang) {
          SettingsScreen(
            preferences = UserPreferences(
              language = selectedLang,
              countryRegion = selectedCountry,
            ),
            onSelectTheme = {},
            onSelectCountry = { selectedCountry = it },
            onSelectLanguage = { selectedLang = it },
            onSelectDistanceUnit = {},
            onSelectNumeralStyle = {},
            onSelectCurrency = {},
            onOpenAboutPrivacy = {},
            onOpenOnboarding = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lang_option_tr").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_language_selector").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lang_option_tr").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppLanguage.TURKISH, selectedLang)

    composeTestRule.onNodeWithTag("settings_country_selector").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("country_option_TR").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(CountryRegion.TURKEY, selectedCountry)
  }
}
