package com.nibrascode.araba.ui.ev

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.ChargerType
import com.nibrascode.araba.core.model.EvChargingAnalyticsSummary
import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.calculator.EvChargingAnalyticsCalculator
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EvChargingUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val sessions: List<EvChargingSession> = emptyList(),
  val summary: EvChargingAnalyticsSummary = EvChargingAnalyticsSummary(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EvChargingViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  preferencesRepository: UserPreferencesRepository,
  private val evChargingRepository: EvChargingRepository,
  private val fuelRepository: FuelRepository,
) : ViewModel() {

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { vehicles, prefs ->
    vehicles.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: vehicles.firstOrNull { it.isPrimary }
      ?: vehicles.firstOrNull()
  }

  val uiState: StateFlow<EvChargingUiState> = activeVehicleFlow.flatMapLatest { vehicle ->
    if (vehicle == null) {
      flowOf(EvChargingUiState(isLoading = false))
    } else {
      combine(
        evChargingRepository.observeForVehicle(vehicle.id),
        fuelRepository.observeForVehicle(vehicle.id),
      ) { sessions, fuelLogs ->
        EvChargingUiState(
          isLoading = false,
          activeVehicle = vehicle,
          sessions = sessions,
          summary = EvChargingAnalyticsCalculator.compute(sessions, fuelLogs),
        )
      }
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EvChargingUiState())

  fun addSession(
    odometerKm: Int,
    chargerType: ChargerType,
    energyKwh: Double,
    pricePerKwh: Double,
    totalCost: Double,
    startSoc: Int?,
    endSoc: Int?,
    stationName: String,
    notes: String,
    onSaved: () -> Unit,
  ) {
    val vehicle = uiState.value.activeVehicle ?: return
    viewModelScope.launch {
      evChargingRepository.saveSession(
        EvChargingSession(
          vehicleId = vehicle.id,
          dateMillis = System.currentTimeMillis(),
          odometerKm = odometerKm,
          chargerType = chargerType,
          energyKwh = energyKwh,
          pricePerKwh = pricePerKwh,
          totalCost = totalCost,
          currency = vehicle.currency,
          startSocPercent = startSoc,
          endSocPercent = endSoc,
          stationName = stationName.trim(),
          notes = notes.trim(),
        ),
      )
      if (odometerKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicle.id, odometerKm)
      }
      onSaved()
    }
  }

  fun deleteSession(id: Long) {
    viewModelScope.launch {
      evChargingRepository.deleteSession(id)
    }
  }
}
