package com.nibrascode.araba.ui.fines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType
import com.nibrascode.araba.data.repository.TrafficFineRepository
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
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class FinesSummary(
  val unpaidTotalAmount: Double = 0.0,
  val totalPenaltyPoints: Int = 0,
  val openClaimsCount: Int = 0,
)

data class FinesAndClaimsUiState(
  val isLoading: Boolean = true,
  val activeVehicle: Vehicle? = null,
  val records: List<TrafficFineAndClaim> = emptyList(),
  val selectedTypeFilter: ViolationRecordType? = null,
  val summary: FinesSummary = FinesSummary(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FinesAndClaimsViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val trafficFineRepository: TrafficFineRepository,
) : ViewModel() {

  private val typeFilterFlow = MutableStateFlow<ViolationRecordType?>(null)

  private val activeVehicleFlow = combine(
    vehicleRepository.observeActiveVehicles(),
    preferencesRepository.preferences,
  ) { active, prefs ->
    active.firstOrNull { it.id == prefs.selectedVehicleId }
      ?: active.firstOrNull { it.isPrimary }
      ?: active.firstOrNull()
  }

  private val recordsFlow = activeVehicleFlow.flatMapLatest { v ->
    if (v == null) flowOf(emptyList()) else trafficFineRepository.observeForVehicle(v.id)
  }

  val uiState: StateFlow<FinesAndClaimsUiState> = combine(
    activeVehicleFlow,
    recordsFlow,
    typeFilterFlow,
  ) { vehicle, records, filter ->
    val unpaidTotal = records
      .filter { it.status == ViolationRecordStatus.UNPAID && it.recordType != ViolationRecordType.INSURANCE_CLAIM }
      .sumOf { it.amount }
    val points = records.sumOf { it.penaltyPoints.coerceAtLeast(0) }
    val openClaims = records.count {
      it.recordType == ViolationRecordType.INSURANCE_CLAIM &&
        it.status != ViolationRecordStatus.SETTLED &&
        it.status != ViolationRecordStatus.PAID
    }
    val filtered = if (filter == null) records else records.filter { it.recordType == filter }
    FinesAndClaimsUiState(
      isLoading = false,
      activeVehicle = vehicle,
      records = filtered,
      selectedTypeFilter = filter,
      summary = FinesSummary(
        unpaidTotalAmount = unpaidTotal,
        totalPenaltyPoints = points,
        openClaimsCount = openClaims,
      ),
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = FinesAndClaimsUiState(),
  )

  fun setTypeFilter(type: ViolationRecordType?) {
    typeFilterFlow.value = type
  }

  fun saveRecord(
    id: Long = 0L,
    vehicleId: Long,
    recordType: ViolationRecordType,
    title: String,
    referenceNumber: String,
    authorityOrInsurer: String,
    amount: Double,
    penaltyPoints: Int,
    dueInDays: Int?,
    status: ViolationRecordStatus,
    notes: String,
  ) {
    if (title.isBlank()) return
    viewModelScope.launch {
      val currency = preferencesRepository.preferences.first().defaultCurrency
      val now = System.currentTimeMillis()
      val dueDate = dueInDays?.takeIf { it >= 0 }?.let { days ->
        now + TimeUnit.DAYS.toMillis(days.toLong())
      }
      trafficFineRepository.saveRecord(
        TrafficFineAndClaim(
          id = id,
          vehicleId = vehicleId,
          recordType = recordType,
          title = title.trim(),
          referenceNumber = referenceNumber.trim(),
          issueDateMillis = now,
          dueDateMillis = dueDate,
          amount = amount.coerceAtLeast(0.0),
          currency = currency,
          penaltyPoints = penaltyPoints.coerceAtLeast(0),
          status = status,
          authorityOrInsurer = authorityOrInsurer.trim(),
          notes = notes.trim(),
        ),
      )
    }
  }

  fun updateStatus(id: Long, status: ViolationRecordStatus) {
    viewModelScope.launch { trafficFineRepository.updateStatus(id, status) }
  }

  fun deleteRecord(id: Long) {
    viewModelScope.launch { trafficFineRepository.deleteRecord(id) }
  }
}
