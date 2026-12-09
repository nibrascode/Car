package com.nibrascode.araba.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.BuildConfig
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.designsystem.TelemetryMetricTile
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.data.repository.CloudSyncSummaryState
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
fun BackupScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: BackupViewModel = hiltViewModel(),
) {
  val status by viewModel.status.collectAsStateWithLifecycle()
  val authUser by viewModel.authUser.collectAsStateWithLifecycle()
  val cloudSummary by viewModel.cloudSummary.collectAsStateWithLifecycle()
  val cloudTransferStatus by viewModel.cloudTransferStatus.collectAsStateWithLifecycle()
  val localCounts by viewModel.localCounts.collectAsStateWithLifecycle()

  val strings = LocalAppStrings.current
  val context = LocalContext.current
  var passphrase by remember { mutableStateOf("") }
  var showRestoreConfirmDialog by remember { mutableStateOf(false) }

  val exportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportToUri(uri, passphrase)
    }
  }

  val importLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      viewModel.importFromUri(uri, passphrase)
    }
  }

  if (showRestoreConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showRestoreConfirmDialog = false },
      title = { Text(strings.cloudSyncConfirmRestoreTitle) },
      text = { Text(strings.cloudSyncConfirmRestoreDesc) },
      confirmButton = {
        TextButton(
          onClick = {
            showRestoreConfirmDialog = false
            viewModel.pullFromCloud()
          },
          modifier = Modifier.testTag("cloud_sync_confirm_restore_btn"),
        ) {
          Text(strings.confirm)
        }
      },
      dismissButton = {
        TextButton(onClick = { showRestoreConfirmDialog = false }) {
          Text(strings.cancel)
        }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.backupTitle,
        onNavigateBack = onNavigateBack,
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 680.dp)
          .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          SectionHeader(title = strings.cloudSyncTitle, icon = Icons.Default.CloudSync)
          Spacer(modifier = Modifier.height(8.dp))
          CarCareSurfaceCard(elevated = true) {
            Text(
              text = strings.cloudSyncSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            val currentUser = authUser
            val isBusy = cloudTransferStatus == CloudTransferUiStatus.SigningIn ||
              cloudTransferStatus == CloudTransferUiStatus.Syncing

            if (currentUser == null) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                  enabled = viewModel.isCloudConfigured && (!isBusy),
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("cloud_sync_google_signin_btn"),
                ) {
                  Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(8.dp))
                  Text(strings.cloudSyncSignInBtn)
                }
              }
            } else {
              key(currentUser.uid) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        text = currentUser.email?.takeIf { it.isNotBlank() }
                          ?: currentUser.displayName?.takeIf { it.isNotBlank() }
                          ?: currentUser.uid,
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

                  val summary = cloudSummary
                  val cloudVehiclesText = when (summary) {
                    is CloudSyncSummaryState.Ready -> FormattingUtils.formatInt(
                      summary.cloudVehicleCount,
                      preferences.numeralStyle,
                    )
                    CloudSyncSummaryState.Loading -> "…"
                    else -> FormattingUtils.formatInt(0, preferences.numeralStyle)
                  }
                  val cloudRecordsText = when (summary) {
                    is CloudSyncSummaryState.Ready -> FormattingUtils.formatInt(
                      summary.cloudRecordCount,
                      preferences.numeralStyle,
                    )
                    CloudSyncSummaryState.Loading -> "…"
                    else -> FormattingUtils.formatInt(0, preferences.numeralStyle)
                  }
                  val deviceSummaryText = "${
                    FormattingUtils.formatInt(localCounts.first, preferences.numeralStyle)
                  } / ${
                    FormattingUtils.formatInt(localCounts.second, preferences.numeralStyle)
                  }"

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    TelemetryMetricTile(
                      label = strings.cloudSyncCloudVehiclesLabel,
                      value = cloudVehiclesText,
                      icon = Icons.Default.DirectionsCar,
                      modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                      label = strings.cloudSyncCloudRecordsLabel,
                      value = cloudRecordsText,
                      icon = Icons.Default.FolderCopy,
                      modifier = Modifier.weight(1f),
                    )
                    TelemetryMetricTile(
                      label = strings.cloudSyncDeviceRecordsLabel,
                      value = deviceSummaryText,
                      icon = Icons.Default.Storage,
                      modifier = Modifier.weight(1f),
                    )
                  }

                  val lastSyncLabel = when (summary) {
                    is CloudSyncSummaryState.Ready -> {
                      val ts = summary.lastSyncedAtMillis
                      if (ts != null) {
                        FormattingUtils.formatDate(ts, preferences.language, preferences.numeralStyle)
                      } else {
                        strings.cloudSyncNeverSynced
                      }
                    }
                    else -> strings.cloudSyncNeverSynced
                  }
                  Text(
                    text = "${strings.cloudSyncLastSyncedLabel}: $lastSyncLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )

                  if (summary is CloudSyncSummaryState.Error) {
                    Text(
                      text = strings.cloudSyncErrFailed.replace("{msg}", summary.message),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Button(
                      onClick = { viewModel.pushToCloud() },
                      enabled = !isBusy,
                      modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("cloud_sync_push_btn"),
                    ) {
                      Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.size(6.dp))
                      Text(strings.cloudSyncPushBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                      onClick = { showRestoreConfirmDialog = true },
                      enabled = !isBusy,
                      modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("cloud_sync_pull_btn"),
                    ) {
                      Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.size(6.dp))
                      Text(strings.cloudSyncPullBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }

                  OutlinedButton(
                    onClick = { viewModel.signOut(context) },
                    enabled = !isBusy,
                    modifier = Modifier
                      .fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("cloud_sync_signout_btn"),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(strings.cloudSyncSignOutBtn)
                  }
                }
              }
            }

            when (val t = cloudTransferStatus) {
              CloudTransferUiStatus.Idle -> Unit
              CloudTransferUiStatus.SigningIn,
              CloudTransferUiStatus.Syncing -> {
                Spacer(modifier = Modifier.height(10.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
              }
              CloudTransferUiStatus.SignInCancelled -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = strings.cloudSyncErrCancelled,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              is CloudTransferUiStatus.PushSuccess -> {
                Spacer(modifier = Modifier.height(10.dp))
                val vStr = FormattingUtils.formatInt(t.vehicles, preferences.numeralStyle)
                val rStr = FormattingUtils.formatInt(t.records, preferences.numeralStyle)
                Text(
                  text = "${strings.cloudSyncPushSuccess} ($vStr / $rStr)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              is CloudTransferUiStatus.PullSuccess -> {
                Spacer(modifier = Modifier.height(10.dp))
                val vStr = FormattingUtils.formatInt(t.vehicles, preferences.numeralStyle)
                val rStr = FormattingUtils.formatInt(t.records, preferences.numeralStyle)
                Text(
                  text = strings.cloudSyncPullSuccess.replace("{v}", vStr).replace("{r}", rStr),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              is CloudTransferUiStatus.Error -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = strings.cloudSyncErrFailed.replace("{msg}", t.message),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }

        item {
          SectionHeader(title = strings.backupTitle, icon = Icons.Default.Backup)
          Spacer(modifier = Modifier.height(8.dp))
          CarCareSurfaceCard {
            OutlinedTextField(
              value = passphrase,
              onValueChange = { passphrase = it },
              label = { Text(strings.backupPassphraseLabel) },
              leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_passphrase_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { exportLauncher.launch("nibras_araba_backup.json") },
                enabled = status != BackupUiStatus.Busy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("backup_export_btn"),
              ) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.backupExportBtn, maxLines = 1)
              }
              OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                enabled = status != BackupUiStatus.Busy,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("backup_import_btn"),
              ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(strings.backupImportBtn, maxLines = 1)
              }
            }

            when (val s = status) {
              BackupUiStatus.Idle -> Unit
              BackupUiStatus.Busy -> {
                Spacer(modifier = Modifier.height(12.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
              }
              BackupUiStatus.ExportSuccess -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.backupSuccessExport, color = MaterialTheme.colorScheme.primary)
              }
              BackupUiStatus.ExportFailed -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.expenseExportFailed, color = MaterialTheme.colorScheme.error)
              }
              is BackupUiStatus.ImportSuccess -> {
                Spacer(modifier = Modifier.height(10.dp))
                val vStr = FormattingUtils.formatInt(s.vehicles, preferences.numeralStyle)
                val rStr = FormattingUtils.formatInt(s.records, preferences.numeralStyle)
                Text("${strings.backupSuccessImport} ($vStr / $rStr)", color = MaterialTheme.colorScheme.primary)
              }
              BackupUiStatus.ImportCorrupted -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.backupErrCorrupted, color = MaterialTheme.colorScheme.error)
              }
              BackupUiStatus.ImportWrongPassphrase -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.backupErrWrongPassphrase, color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }

        item {
          SectionHeader(title = strings.releaseChecklistTitle, icon = Icons.Default.Security)
          Spacer(modifier = Modifier.height(8.dp))
          CarCareSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              ChecklistRow(strings.aboutArchitectureTitle, strings.aboutArchitectureDesc)
              ChecklistRow(strings.aboutPrivacyTitle, strings.aboutPrivacyBody)
              ChecklistRow(strings.aboutPermissionsTitle, strings.aboutPermissionsBody)
              Text(
                text = "${strings.aboutVersionLabel}: ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChecklistRow(title: String, detail: String) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Default.CheckCircle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
    Column {
      Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
