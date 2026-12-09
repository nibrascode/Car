package com.nibrascode.araba.ui.tires

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.TireActionType
import com.nibrascode.araba.core.model.TireConditionStatus
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.TireRotationPlan
import com.nibrascode.araba.data.calculator.TireSafetyCalculator
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TireUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val records: List<TireRecord> = emptyList(),
  val rotationPlan: TireRotationPlan? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TireViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val tireRepository: TireRepository,
) : ViewModel() {

  private val activeVehicleAndLangFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    val vehicle = active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
    vehicle to prefs.language
  }

  private val recordsFlow = activeVehicleAndLangFlow.flatMapLatest { (v, _) ->
    if (v == null) flowOf(emptyList()) else tireRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<TireUiState> = combine(activeVehicleAndLangFlow, recordsFlow) { (v, lang), list ->
    val plan = v?.let {
      TireSafetyCalculator.evaluateRotationAndSeason(
        records = list,
        currentOdometerKm = it.currentOdometerKm,
        lang = lang,
      )
    }
    TireUiState(
      isLoading = false,
      activeVehicle = v,
      records = list,
      rotationPlan = plan,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = TireUiState(isLoading = true),
  )

  fun logQuickRotation(
    vehicleId: Long,
    odometerKm: Int,
    positionLabel: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val latestSize = uiState.value.records.firstOrNull { it.size.isNotBlank() }?.size.orEmpty()
      tireRepository.saveTireRecord(
        TireRecord(
          vehicleId = vehicleId,
          actionType = TireActionType.ROTATION,
          positionLabel = positionLabel,
          brand = uiState.value.records.firstOrNull { it.brand.isNotBlank() }?.brand.orEmpty(),
          model = "",
          size = latestSize,
          dotCode = "",
          dateMillis = System.currentTimeMillis(),
          odometerKm = odometerKm,
          treadDepthMm = null,
          pressurePsi = null,
          conditionStatus = TireConditionStatus.GOOD,
          cost = 0.0,
          currency = currency,
          workshop = "",
          notes = "",
        ),
      )
    }
  }

  fun saveTireRecord(
    vehicleId: Long,
    actionType: TireActionType,
    positionLabel: String,
    brand: String,
    model: String,
    size: String,
    dotCode: String,
    odometerKm: Int,
    treadDepthMm: Double?,
    pressurePsi: Double?,
    conditionStatus: TireConditionStatus,
    cost: Double,
    workshop: String,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      tireRepository.saveTireRecord(
        TireRecord(
          vehicleId = vehicleId,
          actionType = actionType,
          positionLabel = positionLabel,
          brand = brand,
          model = model,
          size = size,
          dotCode = dotCode,
          dateMillis = System.currentTimeMillis(),
          odometerKm = odometerKm,
          treadDepthMm = treadDepthMm,
          pressurePsi = pressurePsi,
          conditionStatus = conditionStatus,
          cost = cost,
          currency = currency,
          workshop = workshop,
          notes = notes,
        ),
      )
    }
  }

  fun deleteRecord(id: Long) {
    viewModelScope.launch { tireRepository.deleteTireRecord(id) }
  }
}
