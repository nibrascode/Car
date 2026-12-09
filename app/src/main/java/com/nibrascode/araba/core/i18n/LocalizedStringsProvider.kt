package com.nibrascode.araba.core.i18n

import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Gives non-UI layers access to strings in the user's selected app language. */
@Singleton
class LocalizedStringsProvider @Inject constructor(
  private val preferencesRepository: UserPreferencesRepository,
) {
  suspend fun current(): AppStrings = runCatching {
    stringsForLanguage(preferencesRepository.preferences.first().language)
  }.getOrDefault(StringsEn)
}
