package com.nibrascode.araba.ui.fuel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.FuelAnalyticsSummary
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.scanner.ParsedReceiptResult
import com.nibrascode.araba.core.scanner.PendingScanHandoff
import com.nibrascode.araba.core.scanner.SmartScannerManager
import com.nibrascode.araba.data.calculator.FuelAnalyticsCalculator
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FuelUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val logs: List<FuelLog> = emptyList(),
  val analytics: FuelAnalyticsSummary = FuelAnalyticsSummary(),
  val isScanningReceipt: Boolean = false,
  val scannedReceipt: ParsedReceiptResult? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FuelViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val fuelRepository: FuelRepository,
  private val scannerManager: SmartScannerManager,
  pendingScanHandoff: PendingScanHandoff,
) : ViewModel() {

  private val scanningState = MutableStateFlow(false)
  private val scannedReceiptState = MutableStateFlow(pendingScanHandoff.consumeReceipt())

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val fuelLogsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else fuelRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<FuelUiState> = combine(
    activeVehicleFlow,
    fuelLogsFlow,
    scanningState,
    scannedReceiptState,
  ) { vehicle, logs, scanning, scanned ->
    val analytics = FuelAnalyticsCalculator.compute(
      logs = logs,
      currentVehicleOdometerKm = vehicle?.currentOdometerKm,
    )
    FuelUiState(
      isLoading = false,
      activeVehicle = vehicle,
      logs = logs,
      analytics = analytics,
      isScanningReceipt = scanning,
      scannedReceipt = scanned,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = FuelUiState(isLoading = true),
  )

  fun createTempReceiptUri(): Uri = scannerManager.createTempCameraUri("fuel_receipt")

  fun scanReceiptUri(uri: Uri) {
    scanningState.value = true
    viewModelScope.launch {
      val result = scannerManager.scanImageUri(uri)
      scanningState.value = false
      result.onSuccess { output ->
        scannedReceiptState.value = output.receiptResult
      }
    }
  }

  fun clearScannedReceipt() {
    scannedReceiptState.value = null
  }

  fun addFuelLog(
    vehicleId: Long,
    dateMillis: Long,
    odometerKm: Int,
    liters: Double,
    pricePerLiter: Double,
    totalAmount: Double,
    station: String,
    isFullTank: Boolean,
    notes: String,
  ) {
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      fuelRepository.saveFuelLog(
        FuelLog(
          vehicleId = vehicleId,
          dateMillis = dateMillis,
          odometerKm = odometerKm,
          liters = liters,
          pricePerLiter = pricePerLiter,
          totalAmount = totalAmount,
          currency = currency,
          station = station,
          isFullTank = isFullTank,
          notes = notes,
        ),
      )
      val vehicle = vehicleRepository.getVehicle(vehicleId)
      if (vehicle != null && odometerKm > vehicle.currentOdometerKm) {
        vehicleRepository.updateOdometer(vehicleId, odometerKm)
      }
    }
  }

  fun deleteFuelLog(id: Long) {
    viewModelScope.launch {
      fuelRepository.deleteFuelLog(id)
    }
  }
}
