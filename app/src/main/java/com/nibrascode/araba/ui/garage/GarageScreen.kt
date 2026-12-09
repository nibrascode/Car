package com.nibrascode.araba.ui.garage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PlateBadge
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.VehicleHeroPhoto
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun GarageScreen(
  preferences: UserPreferences,
  onAddVehicle: () -> Unit,
  onEditVehicle: (Long) -> Unit,
  onOpenVehicleProfile: (Long) -> Unit,
  onOpenComparison: () -> Unit = {},
  viewModel: GarageViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var vehiclePendingArchive by remember { mutableStateOf<Vehicle?>(null) }
  var vehiclePendingDelete by remember { mutableStateOf<Vehicle?>(null) }

  vehiclePendingArchive?.let { vehicle ->
    AlertDialog(
      onDismissRequest = { vehiclePendingArchive = null },
      title = { Text(strings.garageConfirmArchiveTitle) },
      text = { Text(strings.garageConfirmArchiveMessage) },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.archiveVehicle(vehicle.id)
            vehiclePendingArchive = null
          },
          modifier = Modifier.testTag("confirm_archive_button"),
        ) {
          Text(strings.confirm)
        }
      },
      dismissButton = {
        TextButton(onClick = { vehiclePendingArchive = null }) {
          Text(strings.cancel)
        }
      },
    )
  }

  vehiclePendingDelete?.let { vehicle ->
    AlertDialog(
      onDismissRequest = { vehiclePendingDelete = null },
      title = { Text(strings.garageConfirmDeleteTitle) },
      text = { Text(strings.garageConfirmDeleteMessage) },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.deleteVehicle(vehicle.id)
            vehiclePendingDelete = null
            scope.launch { snackbarHostState.showSnackbar(strings.msgVehicleDeleted) }
          },
          modifier = Modifier.testTag("confirm_delete_button"),
        ) {
          Text(strings.confirm, color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { vehiclePendingDelete = null }) {
          Text(strings.cancel)
        }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.garageTitle,
        actions = {
          if ((uiState.activeVehicles.size + uiState.archivedVehicles.size) > 0) {
            IconButton(
              onClick = onOpenComparison,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("garage_compare_button"),
            ) {
              Icon(
                imageVector = Icons.Default.CompareArrows,
                contentDescription = strings.compareTitle,
              )
            }
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = onAddVehicle,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("fab_add_vehicle"),
      ) {
        Icon(imageVector = Icons.Default.Add, contentDescription = strings.dashboardAddVehicle)
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .fillMaxSize()
          .padding(horizontal = 16.dp),
      ) {
        SingleChoiceSegmentedButtonRow(
          modifier = Modifier.fillMaxWidth(),
        ) {
          val activeCount = FormattingUtils.formatInt(uiState.activeVehicles.size, preferences.numeralStyle)
          val archivedCount = FormattingUtils.formatInt(uiState.archivedVehicles.size, preferences.numeralStyle)
          SegmentedButton(
            selected = uiState.selectedTab == GarageTab.ACTIVE,
            onClick = { viewModel.setTab(GarageTab.ACTIVE) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.testTag("tab_active"),
          ) {
            Text("${strings.garageTabActive} ($activeCount)")
          }
          SegmentedButton(
            selected = uiState.selectedTab == GarageTab.ARCHIVED,
            onClick = { viewModel.setTab(GarageTab.ARCHIVED) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.testTag("tab_archived"),
          ) {
            Text("${strings.garageTabArchived} ($archivedCount)")
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = viewModel::setSearchQuery,
          placeholder = { Text(strings.garageSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { viewModel.setSearchQuery("") }) {
                Icon(imageVector = Icons.Default.Close, contentDescription = strings.regClearDate)
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("garage_search_input"),
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (uiState.isLoading) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        } else {
          val visible = uiState.visibleVehicles
          if (visible.isEmpty()) {
            val isSearching = uiState.searchQuery.isNotBlank()
            val title = when {
              isSearching -> strings.garageNoSearchMatch
              uiState.selectedTab == GarageTab.ACTIVE -> strings.garageEmptyActiveTitle
              else -> strings.garageEmptyArchivedTitle
            }
            val desc = when {
              isSearching -> ""
              uiState.selectedTab == GarageTab.ACTIVE -> strings.garageEmptyActiveDesc
              else -> strings.garageEmptyArchivedDesc
            }
            EmptyStatePanel(
              icon = Icons.Default.DirectionsCar,
              title = title,
              description = desc,
              actionLabel = if (!isSearching && uiState.selectedTab == GarageTab.ACTIVE) {
                strings.dashboardAddVehicle
              } else {
                null
              },
              actionTag = "garage_empty_add_button",
              onAction = onAddVehicle,
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(bottom = 88.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(visible, key = { it.id }) { vehicle ->
                GarageVehicleCard(
                  vehicle = vehicle,
                  preferences = preferences,
                  onClick = { onOpenVehicleProfile(vehicle.id) },
                  onEdit = { onEditVehicle(vehicle.id) },
                  onSetPrimary = { viewModel.setPrimaryVehicle(vehicle.id) },
                  onArchive = { vehiclePendingArchive = vehicle },
                  onRestore = { viewModel.restoreVehicle(vehicle.id) },
                  onDelete = { vehiclePendingDelete = vehicle },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GarageVehicleCard(
  vehicle: Vehicle,
  preferences: UserPreferences,
  onClick: () -> Unit,
  onEdit: () -> Unit,
  onSetPrimary: () -> Unit,
  onArchive: () -> Unit,
  onRestore: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val formattedYear = FormattingUtils.formatInt(
    value = vehicle.modelYear,
    numeralStyle = preferences.numeralStyle,
    withGrouping = false,
  )
  val formattedOdometer = FormattingUtils.formatDistance(
    km = vehicle.currentOdometerKm,
    distanceUnit = preferences.distanceUnit,
    kmLabel = strings.unitKm,
    milesLabel = strings.unitMi,
    numeralStyle = preferences.numeralStyle,
  )

  CarCareSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("garage_vehicle_card_${vehicle.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VehicleHeroPhoto(
        imagePath = vehicle.imagePath,
        contentDescription = vehicle.displayTitle,
        modifier = Modifier.size(width = 96.dp, height = 74.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = vehicle.displayTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (vehicle.isPrimary && !vehicle.isArchived) {
            StatusPill(
              text = strings.dashboardPrimaryBadge,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              icon = Icons.Default.Star,
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = buildString {
            append(formattedYear)
            if (vehicle.trim.isNotBlank()) {
              append(" • ")
              append(vehicle.trim)
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          PlateBadge(plateText = vehicle.registrationPlate)
          Text(
            text = formattedOdometer,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StatusPill(
        text = "${strings.fuelLabel(vehicle.fuelType)} • ${strings.transmissionLabel(vehicle.transmission)}",
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (!vehicle.isArchived && !vehicle.isPrimary) {
          IconButton(
            onClick = onSetPrimary,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Default.Star,
              contentDescription = strings.garageSetPrimary,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onEdit,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = strings.garageEditAction,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        if (vehicle.isArchived) {
          IconButton(
            onClick = onRestore,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Default.Unarchive,
              contentDescription = strings.garageRestoreAction,
              tint = MaterialTheme.colorScheme.tertiary,
            )
          }
        } else {
          IconButton(
            onClick = onArchive,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Default.Archive,
              contentDescription = strings.garageArchiveAction,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = strings.garageDeleteAction,
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}
