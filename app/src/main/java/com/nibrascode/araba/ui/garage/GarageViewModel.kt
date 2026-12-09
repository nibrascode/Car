package com.nibrascode.araba.ui.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class GarageTab { ACTIVE, ARCHIVED }

data class GarageUiState(
  val isLoading: Boolean = true,
  val selectedTab: GarageTab = GarageTab.ACTIVE,
  val searchQuery: String = "",
  val activeVehicles: List<Vehicle> = emptyList(),
  val archivedVehicles: List<Vehicle> = emptyList(),
) {
  val visibleVehicles: List<Vehicle>
    get() {
      val source = if (selectedTab == GarageTab.ACTIVE) activeVehicles else archivedVehicles
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return source
      return source.filter { v ->
        v.manufacturer.lowercase().contains(q) ||
          v.model.lowercase().contains(q) ||
          v.registrationPlate.lowercase().contains(q) ||
          v.vin.lowercase().contains(q) ||
          v.trim.lowercase().contains(q)
      }
    }
}

@HiltViewModel
class GarageViewModel @Inject constructor(
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

  private val selectedTab = MutableStateFlow(GarageTab.ACTIVE)
  private val searchQuery = MutableStateFlow("")

  val uiState: StateFlow<GarageUiState> = combine(
    selectedTab,
    searchQuery,
    vehicleRepository.observeActiveVehicles(),
    vehicleRepository.observeArchivedVehicles(),
  ) { tab, query, active, archived ->
    GarageUiState(
      isLoading = false,
      selectedTab = tab,
      searchQuery = query,
      activeVehicles = active,
      archivedVehicles = archived,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = GarageUiState(isLoading = true),
  )

  fun setTab(tab: GarageTab) {
    selectedTab.value = tab
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun setPrimaryVehicle(id: Long) {
    viewModelScope.launch {
      vehicleRepository.setPrimaryVehicle(id)
      preferencesRepository.setSelectedVehicleId(id)
    }
  }

  fun archiveVehicle(id: Long) {
    viewModelScope.launch {
      vehicleRepository.archiveVehicle(id)
    }
  }

  fun restoreVehicle(id: Long) {
    viewModelScope.launch {
      vehicleRepository.restoreVehicle(id)
    }
  }

  fun deleteVehicle(id: Long) {
    viewModelScope.launch {
      vehicleRepository.deleteVehicle(id)
    }
  }
}
