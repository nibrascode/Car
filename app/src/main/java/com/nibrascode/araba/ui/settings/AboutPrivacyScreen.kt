package com.nibrascode.araba.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.BuildConfig
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.SectionHeader
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.i18n.PRIVACY_POLICY_URL
import com.nibrascode.araba.core.model.UserPreferences

@Composable
fun AboutPrivacyScreen(
  preferences: UserPreferences,
  onToggleAnalyticsConsent: (Boolean) -> Unit,
  onNavigateBack: () -> Unit,
  viewModel: AboutPrivacyViewModel = hiltViewModel(),
) {
  val strings = LocalAppStrings.current
  val privacy = strings.privacy
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val signedInAccount by viewModel.signedInAccount.collectAsStateWithLifecycle()
  val deletionStatus by viewModel.status.collectAsStateWithLifecycle()
  var confirmLocalDelete by remember { mutableStateOf(false) }
  var confirmAccountDelete by remember { mutableStateOf(false) }

  if (confirmLocalDelete) {
    AlertDialog(
      onDismissRequest = { confirmLocalDelete = false },
      icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
      title = { Text(privacy.deleteLocalConfirmTitle) },
      text = { Text(privacy.deleteLocalConfirmBody) },
      confirmButton = {
        TextButton(
          onClick = {
            confirmLocalDelete = false
            viewModel.deleteLocalData()
          },
          modifier = Modifier.testTag("confirm_delete_local_btn"),
        ) { Text(privacy.confirmDelete, color = MaterialTheme.colorScheme.error) }
      },
      dismissButton = { TextButton(onClick = { confirmLocalDelete = false }) { Text(privacy.cancel) } },
    )
  }
  if (confirmAccountDelete) {
    AlertDialog(
      onDismissRequest = { confirmAccountDelete = false },
      icon = { Icon(Icons.Default.CloudOff, contentDescription = null) },
      title = { Text(privacy.deleteAccountConfirmTitle) },
      text = { Text(privacy.deleteAccountConfirmBody) },
      confirmButton = {
        TextButton(
          onClick = {
            confirmAccountDelete = false
            viewModel.deleteAccount(context)
          },
          modifier = Modifier.testTag("confirm_delete_account_btn"),
        ) { Text(privacy.confirmDelete, color = MaterialTheme.colorScheme.error) }
      },
      dismissButton = { TextButton(onClick = { confirmAccountDelete = false }) { Text(privacy.cancel) } },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.aboutTitle,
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
      Column(
        modifier = Modifier
          .widthIn(max = 680.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        CarCareSurfaceCard(elevated = true) {
          Text(
            text = strings.appName,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "${strings.aboutVersionLabel}: ${FormattingUtils.applyNumeralStyle(BuildConfig.VERSION_NAME, preferences.numeralStyle)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        SectionHeader(
          title = strings.aboutArchitectureTitle,
          icon = Icons.Default.Shield,
        )
        CarCareSurfaceCard {
          Text(
            text = strings.aboutArchitectureDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        SectionHeader(
          title = strings.aboutPrivacyTitle,
          icon = Icons.Default.Lock,
        )
        CarCareSurfaceCard {
          Text(
            text = strings.aboutPrivacyBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        SectionHeader(
          title = strings.aboutPermissionsTitle,
          icon = Icons.Default.Security,
        )
        CarCareSurfaceCard {
          Text(
            text = strings.aboutPermissionsBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        CarCareSurfaceCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = strings.aboutAnalyticsTitle,
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = strings.aboutAnalyticsDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.analyticsConsent,
              onCheckedChange = onToggleAnalyticsConsent,
              modifier = Modifier.testTag("analytics_consent_switch"),
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = strings.aboutAnalyticsConsentLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = { runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) } },
          modifier = Modifier.testTag("privacy_policy_link"),
        ) {
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(privacy.policyLinkLabel)
        }

        SectionHeader(
          title = privacy.dataSectionTitle,
          icon = Icons.Default.DeleteForever,
        )
        val working = deletionStatus == DataDeletionStatus.Working
        CarCareSurfaceCard {
          Text(privacy.deleteLocalTitle, style = MaterialTheme.typography.titleSmall)
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = privacy.deleteLocalDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = { confirmLocalDelete = true },
            enabled = !working,
            modifier = Modifier.fillMaxWidth().testTag("delete_local_data_btn"),
          ) { Text(privacy.deleteLocalBtn, color = MaterialTheme.colorScheme.error) }
        }
        CarCareSurfaceCard {
          Text(privacy.deleteAccountTitle, style = MaterialTheme.typography.titleSmall)
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = privacy.deleteAccountDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))
          when {
            !viewModel.cloudConfigured -> Text(
              text = privacy.cloudNotConfigured,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            signedInAccount == null -> Text(
              text = privacy.deleteAccountSignInRequired,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
              Text(
                text = signedInAccount.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Button(
                onClick = { confirmAccountDelete = true },
                enabled = !working,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error,
                  contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth().testTag("delete_account_btn"),
              ) { Text(privacy.deleteAccountBtn) }
            }
          }
          val statusText = when (val st = deletionStatus) {
            DataDeletionStatus.Working -> privacy.deleteAccountInProgress
            DataDeletionStatus.AccountDeleted -> privacy.deleteAccountSuccess
            is DataDeletionStatus.Failed -> privacy.deleteAccountFailed.replace("{msg}", st.message)
            else -> null
          }
          if (statusText != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (working) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (deletionStatus is DataDeletionStatus.Failed) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}
