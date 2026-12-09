package com.nibrascode.araba.ui.parking

import com.nibrascode.araba.core.designsystem.LOCATION_PERMISSIONS
import com.nibrascode.araba.core.designsystem.PermissionPurpose
import com.nibrascode.araba.core.designsystem.rememberPermissionDisclosure
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParkingScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: ParkingViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val permissionDisclosure = rememberPermissionDisclosure()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var zoneInput by remember { mutableStateOf("") }
  var notesInput by remember { mutableStateOf("") }
  var selectedMeterMinutes by remember { mutableStateOf<Int?>(60) }
  var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
  var draftLat by remember { mutableStateOf<Double?>(null) }
  var draftLon by remember { mutableStateOf<Double?>(null) }

  LaunchedEffect(uiState.activeVehicle?.id, uiState.savedSpot?.id) {
    val spot = uiState.savedSpot
    zoneInput = spot?.zoneOrFloor.orEmpty()
    notesInput = spot?.notes.orEmpty()
    draftLat = spot?.latitude
    draftLon = spot?.longitude
    pendingPhotoUri = null
  }

  var autoFetchedSpotId by remember { mutableStateOf<Long?>(null) }
  LaunchedEffect(uiState.savedSpot?.id, uiState.hasLocationPermission) {
    val spot = uiState.savedSpot
    if (spot != null && spot.latitude != null && spot.longitude != null &&
      uiState.hasLocationPermission && autoFetchedSpotId != spot.id
    ) {
      autoFetchedSpotId = spot.id
      viewModel.captureCurrentGps()
    }
  }

  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(uiState.savedSpot?.meterExpiresAtMillis) {
    while (uiState.savedSpot?.meterExpiresAtMillis != null) {
      nowMillis = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  val notifPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ -> }

  fun requestMeterNotificationIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        permissionDisclosure.request(PermissionPurpose.NOTIFICATIONS, Manifest.permission.POST_NOTIFICATIONS) { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
      }
    }
  }

  val locationPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { result ->
    viewModel.refreshPermissionState()
    if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    ) {
      viewModel.captureCurrentGps { geo ->
        if (geo != null) {
          draftLat = geo.latitude
          draftLon = geo.longitude
        }
      }
    } else {
      scope.launch { snackbarHostState.showSnackbar(strings.parkingPermissionHint) }
    }
  }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) pendingPhotoUri = uri
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { ok ->
    if (ok && cameraTempUri != null) {
      pendingPhotoUri = cameraTempUri
    }
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.parkingTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.parkingSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else if (uiState.activeVehicle == null) {
        Box(modifier = Modifier.padding(16.dp)) {
          EmptyStatePanel(
            icon = Icons.Default.DirectionsCar,
            title = strings.dashboardEmptyTitle,
            description = strings.dashboardEmptyDesc,
          )
        }
      } else {
        val spot = uiState.savedSpot
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Active Parked Spot Card
          if (spot != null) {
            item {
              CarCareSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Icon(Icons.Default.LocalParking, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                      Column {
                        Text(
                          text = spot.zoneOrFloor.ifBlank { strings.parkingTitle },
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                        )
                        Text(
                          text = FormattingUtils.formatDate(spot.parkedAtMillis, preferences.language, preferences.numeralStyle),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    spot.meterExpiresAtMillis?.let { expires ->
                      val remainingMs = expires - nowMillis
                      val expired = remainingMs <= 0L
                      StatusPill(
                        text = if (expired) strings.parkingExpiredLabel else formatDuration(remainingMs),
                        containerColor = if (expired) {
                          MaterialTheme.semanticColors.overdueContainer
                        } else {
                          MaterialTheme.semanticColors.attentionContainer
                        },
                        contentColor = if (expired) {
                          MaterialTheme.semanticColors.overdue
                        } else {
                          MaterialTheme.semanticColors.attention
                        },
                      )
                    }
                  }

                  if (spot.latitude != null && spot.longitude != null) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      val distText = when {
                        uiState.distanceMeters != null -> {
                          val m = uiState.distanceMeters!!
                          if (m >= 1000) String.format(Locale.US, "%.2f %s", m / 1000.0, strings.unitKm)
                          else "${m.roundToInt()} m"
                        }
                        uiState.isFetchingGps -> "..."
                        else -> "—"
                      }

                      TelemetryMetricTile(
                        label = strings.parkingDistanceMetersLabel,
                        value = distText,
                        icon = Icons.Default.MyLocation,
                        modifier = Modifier.weight(1f),
                      )

                      if (uiState.arrowRotationDeg != null) {
                        Box(
                          modifier = Modifier.size(64.dp),
                          contentAlignment = Alignment.Center,
                        ) {
                          val angle = uiState.arrowRotationDeg ?: 0f
                          Canvas(modifier = Modifier.size(56.dp)) {
                            drawCircle(color = primaryColor.copy(alpha = 0.14f))
                            rotate(degrees = angle) {
                              val cx = size.width / 2f
                              val cy = size.height / 2f
                              val arrowPath = Path().apply {
                                moveTo(cx, cy - size.height * 0.34f)
                                lineTo(cx + size.width * 0.22f, cy + size.height * 0.24f)
                                lineTo(cx, cy + size.height * 0.08f)
                                lineTo(cx - size.width * 0.22f, cy + size.height * 0.24f)
                                close()
                              }
                              drawPath(arrowPath, color = primaryColor)
                              drawCircle(color = primaryColor, radius = 3f, center = Offset(cx, cy))
                            }
                          }
                        }
                      }
                    }

                    Text(
                      text = "${String.format(Locale.US, "%.5f, %.5f", spot.latitude, spot.longitude)} • ${strings.parkingCompassHeadingLabel}: ${uiState.compassAzimuthDeg.roundToInt()}°",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Button(
                        onClick = {
                          val geoUri = Uri.parse(
                            "geo:${spot.latitude},${spot.longitude}?q=${spot.latitude},${spot.longitude}(${Uri.encode(uiState.activeVehicle?.displayTitle ?: "Car")})",
                          )
                          runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                          }.onFailure {
                            scope.launch { snackbarHostState.showSnackbar(strings.parkingOpenMapBtn) }
                          }
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("parking_open_map_btn"),
                      ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.parkingOpenMapBtn)
                      }
                      OutlinedButton(
                        onClick = {
                          if (uiState.hasLocationPermission) {
                            viewModel.captureCurrentGps()
                          } else {
                            permissionDisclosure.request(PermissionPurpose.LOCATION, LOCATION_PERMISSIONS) { locationPermLauncher.launch(
                              arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                              ),
                            ) }
                          }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("parking_refresh_gps_btn"),
                      ) {
                        if (uiState.isFetchingGps) {
                          CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        } else {
                          Icon(Icons.Default.MyLocation, contentDescription = strings.parkingCaptureGpsBtn, modifier = Modifier.size(18.dp))
                        }
                      }
                    }
                  }

                  if (spot.meterExpiresAtMillis != null) {
                    OutlinedButton(
                      onClick = {
                        requestMeterNotificationIfNeeded()
                        viewModel.extendMeter(30) {
                          scope.launch { snackbarHostState.showSnackbar(strings.parkingSavedMsg) }
                        }
                      },
                      modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("parking_extend_meter_btn"),
                    ) {
                      Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.size(6.dp))
                      Text("+30m")
                    }
                  }

                  if (!spot.photoPath.isNullOrBlank()) {
                    AsyncImage(
                      model = File(spot.photoPath),
                      contentDescription = strings.parkingTitle,
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    )
                  }

                  if (spot.notes.isNotBlank()) {
                    Text(
                      text = spot.notes,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  TextButton(
                    onClick = {
                      viewModel.clearSpot {
                        zoneInput = ""
                        notesInput = ""
                        pendingPhotoUri = null
                        draftLat = null
                        draftLon = null
                        scope.launch { snackbarHostState.showSnackbar(strings.parkingClearedMsg) }
                      }
                    },
                    modifier = Modifier.align(Alignment.End).minimumInteractiveComponentSize().testTag("parking_clear_btn"),
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(strings.parkingClearSpotBtn, color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          } else {
            item {
              EmptyStatePanel(
                icon = Icons.Default.LocalParking,
                title = strings.parkingTitle,
                description = strings.parkingEmpty,
              )
            }
          }

          // New / Update Parking Spot Card
          item {
            SectionHeader(title = strings.parkingSaveSpotBtn)
            CarCareSurfaceCard {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                  onClick = {
                    if (uiState.hasLocationPermission) {
                      viewModel.captureCurrentGps { geo ->
                        if (geo != null) {
                          draftLat = geo.latitude
                          draftLon = geo.longitude
                        }
                      }
                    } else {
                      permissionDisclosure.request(PermissionPurpose.LOCATION, LOCATION_PERMISSIONS) { locationPermLauncher.launch(
                        arrayOf(
                          Manifest.permission.ACCESS_COARSE_LOCATION,
                          Manifest.permission.ACCESS_FINE_LOCATION,
                        ),
                      ) }
                    }
                  },
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("parking_capture_gps_btn"),
                ) {
                  Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(8.dp))
                  val coordsHint = if (draftLat != null && draftLon != null) {
                    " (${String.format(Locale.US, "%.4f, %.4f", draftLat, draftLon)})"
                  } else ""
                  Text("${strings.parkingCaptureGpsBtn}$coordsHint")
                }

                OutlinedTextField(
                  value = zoneInput,
                  onValueChange = { zoneInput = it },
                  label = { Text(strings.parkingZoneFloorLabel) },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("parking_zone_input"),
                )

                Text(
                  text = strings.parkingMeterMinutesLabel,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Medium,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(null to strings.parkingNoMeterOption, 30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h").forEach { (mins, label) ->
                    FilterChip(
                      selected = selectedMeterMinutes == mins,
                      onClick = { selectedMeterMinutes = mins },
                      leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                      label = { Text(label) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("parking_pick_photo_btn"),
                  ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(strings.scannerPickPhotoBtn, maxLines = 1)
                  }
                  OutlinedButton(
                    onClick = {
                      val uri = viewModel.createTempPhotoUri()
                      cameraTempUri = uri
                      cameraLauncher.launch(uri)
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("parking_camera_photo_btn"),
                  ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(strings.scannerCameraBtn, maxLines = 1)
                  }
                }

                if (pendingPhotoUri != null) {
                  AsyncImage(
                    model = pendingPhotoUri,
                    contentDescription = strings.parkingTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(130.dp)
                      .clip(RoundedCornerShape(10.dp)),
                  )
                }

                OutlinedTextField(
                  value = notesInput,
                  onValueChange = { notesInput = it },
                  label = { Text(strings.commonNotes) },
                  modifier = Modifier.fillMaxWidth(),
                )

                Button(
                  onClick = {
                    if (selectedMeterMinutes != null) {
                      requestMeterNotificationIfNeeded()
                    }
                    viewModel.saveParkingSpot(
                      zoneOrFloor = zoneInput,
                      meterMinutes = selectedMeterMinutes,
                      notes = notesInput,
                      photoUri = pendingPhotoUri,
                      existingPhotoPath = spot?.photoPath,
                      latitude = draftLat ?: uiState.currentUserLocation?.latitude,
                      longitude = draftLon ?: uiState.currentUserLocation?.longitude,
                    ) {
                      pendingPhotoUri = null
                      scope.launch { snackbarHostState.showSnackbar(strings.parkingSavedMsg) }
                    }
                  },
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("parking_save_btn"),
                ) {
                  Text(strings.parkingSaveSpotBtn)
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun formatDuration(millis: Long): String {
  val totalSec = (millis / 1000L).coerceAtLeast(0L)
  val hours = totalSec / 3600L
  val mins = (totalSec % 3600L) / 60L
  val secs = totalSec % 60L
  return if (hours > 0) {
    String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
  } else {
    String.format(Locale.US, "%02d:%02d", mins, secs)
  }
}
