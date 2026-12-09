package com.nibrascode.araba.ui.reminders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderType
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.notifications.ReminderWorkScheduler
import com.nibrascode.araba.data.repository.ReminderRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RemindersUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val reminders: List<ReminderItem> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RemindersViewModel @Inject constructor(
  @ApplicationContext private val appContext: Context,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val reminderRepository: ReminderRepository,
  private val workScheduler: ReminderWorkScheduler,
) : ViewModel() {

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val remindersFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else reminderRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<RemindersUiState> = combine(activeVehicleFlow, remindersFlow) { v, list ->
    RemindersUiState(isLoading = false, activeVehicle = v, reminders = list)
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = RemindersUiState(isLoading = true),
  )

  fun addCustomReminder(
    vehicleId: Long,
    title: String,
    description: String,
    dueDateMillis: Long?,
    dueOdometerKm: Int?,
    repeatDays: Int?,
    repeatKm: Int?,
  ) {
    viewModelScope.launch {
      reminderRepository.saveReminder(
        ReminderItem(
          vehicleId = vehicleId,
          type = ReminderType.CUSTOM,
          title = title,
          description = description,
          dueDateMillis = dueDateMillis,
          dueOdometerKm = dueOdometerKm,
          repeatIntervalDays = repeatDays,
          repeatIntervalKm = repeatKm,
        ),
      )
      workScheduler.schedulePeriodicChecks(appContext)
      workScheduler.triggerImmediateCheck(appContext)
    }
  }

  fun snooze(id: Long) {
    viewModelScope.launch { reminderRepository.snooze(id, snoozeDays = 3) }
  }

  fun markCompleted(id: Long, currentVehicleOdometerKm: Int?) {
    viewModelScope.launch { reminderRepository.markCompleted(id, currentVehicleOdometerKm) }
  }

  fun deleteReminder(id: Long) {
    viewModelScope.launch { reminderRepository.deleteReminder(id) }
  }

  fun scheduleBackgroundChecks() {
    workScheduler.schedulePeriodicChecks(appContext)
    workScheduler.triggerImmediateCheck(appContext)
  }
}
