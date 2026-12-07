package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.UserPreferencesRepository
import com.example.core.model.AppLanguage
import com.example.core.model.CountryRegion
import com.example.core.model.CurrencyCode
import com.example.core.model.DistanceUnit
import com.example.core.model.NumeralStyle
import com.example.core.model.ThemeMode
import com.example.core.model.UserPreferences
import com.example.core.notifications.ReminderWorkScheduler
import com.example.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MainUiState {
  data object Loading : MainUiState
  data class Ready(
    val preferences: UserPreferences,
    val hasAnyVehicle: Boolean = false,
  ) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val preferencesRepository: UserPreferencesRepository,
  private val reminderWorkScheduler: ReminderWorkScheduler,
  vehicleRepository: VehicleRepository,
) : ViewModel() {

  val uiState: StateFlow<MainUiState> = combine(
    preferencesRepository.preferences,
    vehicleRepository.observeAllVehicles(),
  ) { prefs, vehicles ->
    MainUiState.Ready(
      preferences = prefs,
      hasAnyVehicle = vehicles.isNotEmpty(),
    ) as MainUiState
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = MainUiState.Loading,
  )

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch {
      preferencesRepository.setLanguage(language)
      com.example.ui.widget.WidgetUpdater.refreshAll(context)
    }
  }

  fun setCountryRegion(country: CountryRegion) {
    viewModelScope.launch {
      preferencesRepository.setCountryRegion(country, syncDefaults = true)
      com.example.ui.widget.WidgetUpdater.refreshAll(context)
    }
  }

  fun setDistanceUnit(unit: DistanceUnit) {
    viewModelScope.launch {
      preferencesRepository.setDistanceUnit(unit)
      com.example.ui.widget.WidgetUpdater.refreshAll(context)
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun setNumeralStyle(style: NumeralStyle) {
    viewModelScope.launch {
      preferencesRepository.setNumeralStyle(style)
      com.example.ui.widget.WidgetUpdater.refreshAll(context)
    }
  }

  fun setDefaultCurrency(currency: CurrencyCode) {
    viewModelScope.launch { preferencesRepository.setDefaultCurrency(currency) }
  }

  fun setAnalyticsConsent(consent: Boolean) {
    viewModelScope.launch { preferencesRepository.setAnalyticsConsent(consent) }
  }

  fun setVaultLockEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setVaultLockEnabled(enabled) }
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setNotificationsEnabled(enabled)
      if (enabled) {
        reminderWorkScheduler.schedulePeriodicChecks(context)
        reminderWorkScheduler.triggerImmediateCheck(context)
      }
    }
  }

  fun setBluetoothTriggerEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setBluetoothTriggerEnabled(enabled) }
  }

  fun setBluetoothCarDevice(name: String, address: String) {
    viewModelScope.launch { preferencesRepository.setBluetoothCarDevice(name, address) }
  }

  fun setDashboardQuickActions(keys: List<String>) {
    viewModelScope.launch { preferencesRepository.setDashboardQuickActions(keys) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { preferencesRepository.setOnboardingCompleted(true) }
  }
}
