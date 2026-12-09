package com.nibrascode.araba.ui.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.firebase.SharedGarageDoc
import com.nibrascode.araba.core.firebase.SharedLogDoc
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.CurrencyCode
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.data.repository.SharedGaragesStreamState
import com.nibrascode.araba.data.repository.SharedLogsStreamState
import com.nibrascode.araba.ui.theme.MonoFontFamily
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedGarageScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: SharedGarageViewModel = hiltViewModel(),
) {
  val authUser by viewModel.authUser.collectAsStateWithLifecycle()
  val garagesState by viewModel.garagesState.collectAsStateWithLifecycle()
  val selectedGarage by viewModel.selectedGarage.collectAsStateWithLifecycle()
  val logsState by viewModel.logsState.collectAsStateWithLifecycle()
  val localVehicles by viewModel.localVehicles.collectAsStateWithLifecycle()
  val actionStatus by viewModel.actionStatus.collectAsStateWithLifecycle()

  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var showCreateDialog by remember { mutableStateOf(false) }
  var showJoinDialog by remember { mutableStateOf(false) }
  var showAddLogDialog by remember { mutableStateOf(false) }
  var confirmLeaveGarage by remember { mutableStateOf<SharedGarageDoc?>(null) }
  var confirmDeleteGarage by remember { mutableStateOf<SharedGarageDoc?>(null) }

  LaunchedEffect(actionStatus) {
    when (val s = actionStatus) {
      SharedGarageActionStatus.GarageCreated -> {
        snackbarHostState.showSnackbar(strings.sharedGarageCreatedMsg)
        viewModel.clearActionStatus()
      }
      SharedGarageActionStatus.JoinedGarage -> {
        snackbarHostState.showSnackbar(strings.sharedGarageJoinedMsg)
        viewModel.clearActionStatus()
      }
      SharedGarageActionStatus.JoinFailed -> {
        snackbarHostState.showSnackbar(strings.sharedGarageInvalidCodeErr)
        viewModel.clearActionStatus()
      }
      SharedGarageActionStatus.SignInCancelled -> {
        snackbarHostState.showSnackbar(strings.cloudSyncErrCancelled)
        viewModel.clearActionStatus()
      }
      is SharedGarageActionStatus.Error -> {
        snackbarHostState.showSnackbar(s.message)
        viewModel.clearActionStatus()
      }
      else -> Unit
    }
  }

  LaunchedEffect(selectedGarage?.id, selectedGarage?.memberUids, (logsState as? SharedLogsStreamState.Ready)?.logs) {
    val g = selectedGarage
    val logs = (logsState as? SharedLogsStreamState.Ready)?.logs
    if (g != null && logs != null && logs.isNotEmpty()) {
      viewModel.syncMembersIfNeeded(g, logs)
    }
  }

  if (showCreateDialog) {
    CreateGarageDialog(
      defaultVehicleLabel = localVehicles.firstOrNull()?.displayTitle.orEmpty(),
      onDismiss = { showCreateDialog = false },
      onCreate = { name, vehSummary ->
        showCreateDialog = false
        viewModel.createGarage(name, vehSummary)
      },
    )
  }

  if (showJoinDialog) {
    JoinGarageDialog(
      onDismiss = { showJoinDialog = false },
      onJoin = { code ->
        showJoinDialog = false
        viewModel.joinByInviteCode(code)
      },
    )
  }

  val currentGarage = selectedGarage
  if (showAddLogDialog && currentGarage != null) {
    AddSharedLogDialog(
      localVehicles = localVehicles,
      defaultVehicleLabel = currentGarage.primaryVehicleSummary,
      preferences = preferences,
      onDismiss = { showAddLogDialog = false },
      onPost = { cat, vehLabel, title, odo, amt, notes ->
        showAddLogDialog = false
        viewModel.addSharedLog(currentGarage, cat, vehLabel, title, odo, amt, notes)
      },
    )
  }

  confirmLeaveGarage?.let { garage ->
    AlertDialog(
      onDismissRequest = { confirmLeaveGarage = null },
      title = { Text(strings.sharedGarageConfirmLeaveTitle) },
      text = { Text(garage.name) },
      confirmButton = {
        Button(
          onClick = {
            confirmLeaveGarage = null
            viewModel.leaveGarage(garage)
          },
          modifier = Modifier.testTag("shared_confirm_leave_btn"),
        ) { Text(strings.confirm) }
      },
      dismissButton = {
        TextButton(onClick = { confirmLeaveGarage = null }) { Text(strings.cancel) }
      },
    )
  }

  confirmDeleteGarage?.let { garage ->
    AlertDialog(
      onDismissRequest = { confirmDeleteGarage = null },
      title = { Text(strings.sharedGarageConfirmDeleteTitle) },
      text = { Text(garage.name) },
      confirmButton = {
        Button(
          onClick = {
            confirmDeleteGarage = null
            viewModel.deleteGarage(garage)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("shared_confirm_delete_btn"),
        ) { Text(strings.commonDelete) }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteGarage = null }) { Text(strings.cancel) }
      },
    )
  }

  val user = authUser

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.sharedGarageTitle,
        subtitle = strings.sharedGarageSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (user != null && currentGarage != null) {
        FloatingActionButton(
          onClick = { showAddLogDialog = true },
          modifier = Modifier.testTag("shared_add_log_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.sharedGarageAddLogBtn)
        }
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
      if (user == null) {
        Box(modifier = Modifier.widthIn(max = 680.dp).padding(16.dp)) {
          CarCareSurfaceCard(elevated = true) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = strings.cloudSyncSignInTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = strings.cloudSyncSignInDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (!viewModel.isCloudConfigured) {
                Text(
                  text = strings.privacy.cloudNotConfigured,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.testTag("cloud_not_configured_notice"),
                )
              }
              Button(
                onClick = { viewModel.signInWithGoogle(context) },
                enabled = viewModel.isCloudConfigured && (actionStatus != SharedGarageActionStatus.Busy),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("shared_google_signin_btn"),
              ) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(strings.cloudSyncSignInBtn)
              }
            }
          }
        }
      } else {
        key(user.uid) {
          when (val gState = garagesState) {
            SharedGaragesStreamState.Loading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
              }
            }
            is SharedGaragesStreamState.Error -> {
              Box(modifier = Modifier.widthIn(max = 680.dp).padding(16.dp)) {
                EmptyStatePanel(
                  icon = Icons.Default.Group,
                  title = strings.sharedGarageTitle,
                  description = gState.message,
                )
              }
            }
            is SharedGaragesStreamState.Ready -> {
              val garages = gState.garages
              LazyColumn(
                modifier = Modifier
                  .widthIn(max = 720.dp)
                  .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                item {
                  CarCareSurfaceCard(elevated = true) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = strings.cloudSyncSignedInAs,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = user.displayName?.takeIf { it.isNotBlank() } ?: user.email ?: user.uid,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      StatusPill(
                        text = strings.cloudSyncConnectedBadge,
                        containerColor = MaterialTheme.semanticColors.healthyContainer,
                        contentColor = MaterialTheme.semanticColors.onHealthyContainer,
                        icon = Icons.Default.CloudDone,
                      )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                          .weight(1f)
                          .minimumInteractiveComponentSize()
                          .testTag("shared_create_btn"),
                      ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.sharedGarageCreateBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                      OutlinedButton(
                        onClick = { showJoinDialog = true },
                        modifier = Modifier
                          .weight(1f)
                          .minimumInteractiveComponentSize()
                          .testTag("shared_join_btn"),
                      ) {
                        Text(strings.sharedGarageJoinBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                    }
                  }
                }

                if (garages.isEmpty()) {
                  item {
                    EmptyStatePanel(
                      icon = Icons.Default.Group,
                      title = strings.sharedGarageTitle,
                      description = strings.sharedGarageEmpty,
                      actionLabel = strings.sharedGarageCreateBtn,
                      actionTag = "shared_empty_create_btn",
                      onAction = { showCreateDialog = true },
                    )
                  }
                } else {
                  if (garages.size > 1) {
                    item {
                      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        garages.forEach { g ->
                          FilterChip(
                            selected = g.id == currentGarage?.id,
                            onClick = { viewModel.selectGarage(g.id) },
                            label = { Text(g.name) },
                            modifier = Modifier.testTag("shared_garage_chip_${g.id}"),
                          )
                        }
                      }
                    }
                  }

                  if (currentGarage != null) {
                    val isOwner = currentGarage.ownerId == user.uid
                    item {
                      CarCareSurfaceCard(modifier = Modifier.testTag("shared_garage_header_card")) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = currentGarage.name,
                              style = MaterialTheme.typography.titleLarge,
                              fontWeight = FontWeight.Bold,
                            )
                            if (currentGarage.primaryVehicleSummary.isNotBlank()) {
                              Text(
                                text = currentGarage.primaryVehicleSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                              )
                            }
                          }
                          if (isOwner) {
                            StatusPill(
                              text = strings.sharedGarageOwnerBadge,
                              containerColor = MaterialTheme.colorScheme.primaryContainer,
                              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                          }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column {
                            Text(
                              text = strings.sharedGarageInviteCodeLabel,
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                              text = currentGarage.inviteCode,
                              style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                              ),
                              color = MaterialTheme.colorScheme.primary,
                            )
                          }
                          OutlinedButton(
                            onClick = {
                              val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                              clipboard.setPrimaryClip(
                                ClipData.newPlainText(strings.sharedGarageInviteCodeLabel, currentGarage.inviteCode),
                              )
                              scope.launch { snackbarHostState.showSnackbar(strings.sharedGarageInviteCopiedMsg) }
                            },
                            modifier = Modifier
                              .minimumInteractiveComponentSize()
                              .testTag("shared_copy_invite_btn"),
                          ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(strings.sharedGarageCopyInviteBtn)
                          }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                          text = "${
                            strings.sharedGarageMembersLabel.replace(
                              "{n}",
                              FormattingUtils.formatInt(currentGarage.memberUids.size, preferences.numeralStyle),
                            )
                          }: ${currentGarage.memberNames.values.joinToString(", ")}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          if (isOwner) {
                            OutlinedButton(
                              onClick = { confirmDeleteGarage = currentGarage },
                              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                              modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shared_delete_garage_btn"),
                            ) {
                              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                              Spacer(modifier = Modifier.size(6.dp))
                              Text(strings.sharedGarageDeleteBtn)
                            }
                          } else {
                            OutlinedButton(
                              onClick = { confirmLeaveGarage = currentGarage },
                              modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shared_leave_garage_btn"),
                            ) {
                              Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                              Spacer(modifier = Modifier.size(6.dp))
                              Text(strings.sharedGarageLeaveBtn)
                            }
                          }
                        }
                      }
                    }

                    when (val lState = logsState) {
                      SharedLogsStreamState.Loading -> {
                        item {
                          Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                          }
                        }
                      }
                      is SharedLogsStreamState.Error -> {
                        item {
                          CarCareSurfaceCard {
                            Text(lState.message, color = MaterialTheme.colorScheme.error)
                          }
                        }
                      }
                      is SharedLogsStreamState.Ready -> {
                        val logs = lState.logs
                        if (logs.isEmpty()) {
                          item {
                            EmptyStatePanel(
                              icon = Icons.Default.Group,
                              title = currentGarage.name,
                              description = strings.sharedGarageLogsEmpty,
                              actionLabel = strings.sharedGarageAddLogBtn,
                              actionTag = "shared_logs_empty_add_btn",
                              onAction = { showAddLogDialog = true },
                            )
                          }
                        } else {
                          items(logs, key = { it.id }) { logDoc ->
                            SharedLogCard(
                              log = logDoc,
                              canDelete = logDoc.authorId == user.uid || isOwner,
                              preferences = preferences,
                              onDelete = { viewModel.deleteSharedLog(currentGarage.id, logDoc.id) },
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SharedLogCard(
  log: SharedLogDoc,
  canDelete: Boolean,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val categoryLabel = when (log.category) {
    "fuel" -> strings.expenseCatFuel
    "maintenance" -> strings.expenseCatMaintenance
    "repair" -> strings.expenseCatRepairs
    "trip" -> strings.tripTitle
    "expense" -> strings.expenseCatOther
    else -> strings.commonNotes
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("shared_log_card_${log.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = log.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          StatusPill(
            text = categoryLabel,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Text(
            text = log.authorName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterVertically),
          )
        }
      }
      if (canDelete) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("shared_log_delete_${log.id}"),
        ) {
          Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
        }
      }
    }

    if (log.vehicleLabel.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = log.vehicleLabel,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val dateMs = log.createdAt?.toDate()?.time
      val leftParts = buildList {
        if (dateMs != null) {
          add(FormattingUtils.formatDate(dateMs, preferences.language, preferences.numeralStyle))
        }
        log.odometerKm?.let {
          add(
            FormattingUtils.formatDistance(
              km = it,
              distanceUnit = preferences.distanceUnit,
              kmLabel = strings.unitKm,
              milesLabel = strings.unitMi,
              numeralStyle = preferences.numeralStyle,
            ),
          )
        }
      }
      Text(
        text = leftParts.joinToString(" • "),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      log.amount?.let { amt ->
        Text(
          text = FormattingUtils.formatCurrency(
            amount = amt,
            currency = CurrencyCode.fromCode(log.currency),
            language = preferences.language,
            numeralStyle = preferences.numeralStyle,
          ),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    if (log.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = log.notes,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun CreateGarageDialog(
  defaultVehicleLabel: String,
  onDismiss: () -> Unit,
  onCreate: (String, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var name by remember { mutableStateOf("") }
  var vehicleSummary by remember { mutableStateOf(defaultVehicleLabel) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.sharedGarageCreateBtn) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings.sharedGarageNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("shared_create_name_input"),
        )
        OutlinedTextField(
          value = vehicleSummary,
          onValueChange = { vehicleSummary = it },
          label = { Text("${strings.sharedGarageVehicleSummaryLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("shared_create_vehicle_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name, vehicleSummary) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("shared_create_confirm_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun JoinGarageDialog(
  onDismiss: () -> Unit,
  onJoin: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var code by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.sharedGarageJoinBtn) },
    text = {
      OutlinedTextField(
        value = code,
        onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(16) },
        label = { Text(strings.sharedGarageInviteCodeLabel) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("shared_join_code_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onJoin(code) },
        enabled = code.length >= 6,
        modifier = Modifier.testTag("shared_join_confirm_btn"),
      ) { Text(strings.confirm) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun AddSharedLogDialog(
  localVehicles: List<Vehicle>,
  defaultVehicleLabel: String,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onPost: (String, String, String, Int?, Double?, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val categories = listOf(
    "fuel" to strings.expenseCatFuel,
    "maintenance" to strings.expenseCatMaintenance,
    "repair" to strings.expenseCatRepairs,
    "trip" to strings.tripTitle,
    "expense" to strings.expenseCatOther,
    "note" to strings.commonNotes,
  )
  var selectedCategory by remember { mutableStateOf("fuel") }
  var vehicleLabel by remember {
    mutableStateOf(defaultVehicleLabel.ifBlank { localVehicles.firstOrNull()?.displayTitle.orEmpty() })
  }
  var title by remember { mutableStateOf("") }
  var odoText by remember {
    mutableStateOf(
      localVehicles.firstOrNull()?.currentOdometerKm?.let {
        FormattingUtils.kmToDisplayValue(it, preferences.distanceUnit).toString()
      }.orEmpty(),
    )
  }
  var amountText by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  val catOptions = categories.map { (k, label) -> PickerOption(k, label, testTag = "shared_cat_$k") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.sharedGarageAddLogBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CompactOutlinedPickerField(
          label = strings.sharedGarageLogTypeLabel,
          selectedValueText = categories.firstOrNull { it.first == selectedCategory }?.second ?: selectedCategory,
          options = catOptions,
          selectedValue = selectedCategory,
          onSelect = { selectedCategory = it },
          fieldTestTag = "shared_log_category_picker",
        )
        OutlinedTextField(
          value = vehicleLabel,
          onValueChange = { vehicleLabel = it },
          label = { Text("${strings.sharedGarageLogVehicleLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("shared_log_vehicle_input"),
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(strings.sharedGarageLogTitleLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("shared_log_title_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = odoText,
            onValueChange = { odoText = it.filter { c -> c.isDigit() } },
            label = { Text(strings.sharedGarageLogOdoLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("shared_log_odo_input"),
          )
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(strings.sharedGarageLogCostLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("shared_log_cost_input"),
          )
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("${strings.commonNotes} (${strings.commonOptional})") },
          modifier = Modifier.fillMaxWidth().testTag("shared_log_notes_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val odo = odoText.toIntOrNull()?.let {
            FormattingUtils.displayValueToKm(it, preferences.distanceUnit)
          }
          val amt = amountText.replace(',', '.').toDoubleOrNull()
          onPost(selectedCategory, vehicleLabel, title, odo, amt, notes)
        },
        enabled = title.isNotBlank(),
        modifier = Modifier.testTag("shared_log_post_btn"),
      ) { Text(strings.save) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
