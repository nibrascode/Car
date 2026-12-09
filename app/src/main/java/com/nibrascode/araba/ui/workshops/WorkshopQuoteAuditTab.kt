package com.nibrascode.araba.ui.workshops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.ui.theme.semanticColors

@Composable
internal fun QuoteAuditTabContent(
  quoteText: String,
  onQuoteTextChange: (String) -> Unit,
  hasPhoto: Boolean,
  isAuditing: Boolean,
  auditResult: String,
  auditError: String?,
  onPickPhoto: () -> Unit,
  onClearPhoto: () -> Unit,
  onRunAudit: () -> Unit,
) {
  val strings = LocalAppStrings.current
  LazyColumn(
    modifier = Modifier
      .widthIn(max = 720.dp)
      .fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      CarCareSurfaceCard(
        modifier = Modifier.testTag("quote_audit_input_card"),
      ) {
        Text(
          text = strings.quoteAuditTabTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = quoteText,
          onValueChange = onQuoteTextChange,
          label = { Text(strings.quoteAuditInputLabel) },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quote_audit_text_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (hasPhoto) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StatusPill(
              text = strings.quoteAuditPhotoAttached,
              containerColor = MaterialTheme.semanticColors.healthyContainer,
              contentColor = MaterialTheme.semanticColors.onHealthyContainer,
              icon = Icons.Default.PhotoLibrary,
            )
            IconButton(
              onClick = onClearPhoto,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("quote_audit_clear_photo_btn"),
            ) {
              Icon(Icons.Default.Close, contentDescription = strings.commonDelete)
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onPickPhoto,
            enabled = !isAuditing,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("quote_audit_pick_photo_btn"),
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(strings.quoteAuditPickPhotoBtn, maxLines = 1)
          }
          Button(
            onClick = onRunAudit,
            enabled = !isAuditing && (quoteText.isNotBlank() || hasPhoto),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("quote_audit_analyze_btn"),
          ) {
            if (isAuditing) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.size(6.dp))
            Text(strings.quoteAuditAnalyzeBtn, maxLines = 1)
          }
        }
      }
    }

    if (!auditError.isNullOrBlank()) {
      item {
        CarCareSurfaceCard {
          Text(
            text = auditError,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    if (auditResult.isNotBlank()) {
      item {
        CarCareSurfaceCard(
          modifier = Modifier.testTag("quote_audit_result_card"),
        ) {
          Text(
            text = auditResult,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }
  }
}
