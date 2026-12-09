package com.nibrascode.araba.ui.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences

@Composable
fun AiAssistantScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: AiAssistantViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  var input by remember { mutableStateOf("") }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    viewModel.attachPhoto(uri)
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.aiTitle,
        subtitle = uiState.activeVehicle?.displayTitle ?: strings.aiSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .weight(1f)
          .fillMaxWidth(),
      ) {
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            CarCareSurfaceCard {
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Column {
                  Text(
                    text = strings.aiSubtitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = strings.aiDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = strings.privacy.aiDataNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (!viewModel.isAiConfigured) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = strings.privacy.aiNotConfigured,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                      modifier = Modifier.testTag("ai_not_configured_notice"),
                    )
                  }
                }
              }
            }
          }

          if (uiState.modelRiskHighlights.isNotEmpty() && !uiState.isStreaming) {
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.modelRiskHighlights) { risk ->
                  val shortRisk = if (risk.length > 52) risk.take(52) + "…" else risk
                  AssistChip(
                    onClick = { viewModel.sendMessage(risk, preferences.language) },
                    label = { Text("${strings.aiModelRiskChipPrefix}: $shortRisk", maxLines = 1) },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    modifier = Modifier.testTag("ai_model_risk_chip"),
                  )
                }
              }
            }
          }

          if (uiState.messages.isEmpty() && !uiState.isStreaming) {
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickPrompts = listOf(
                  strings.aiQuickPromptCheckEngine,
                  strings.aiQuickPromptServicePlan,
                  strings.aiQuickPromptBrakeNoise,
                )
                items(quickPrompts) { prompt ->
                  AssistChip(
                    onClick = { viewModel.sendMessage(prompt, preferences.language) },
                    label = { Text(prompt) },
                    leadingIcon = {
                      Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                  )
                }
              }
            }
          }

          items(uiState.messages) { turn ->
            ChatBubble(isUser = turn.isUser, text = turn.text)
          }

          if (uiState.isStreaming) {
            item {
              if (uiState.streamingText.isNotBlank()) {
                ChatBubble(isUser = false, text = uiState.streamingText)
              } else {
                CarCareSurfaceCard {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(text = strings.aiThinkingLabel, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }
          }

          uiState.errorMessage?.let { err ->
            item {
              CarCareSurfaceCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(onClick = viewModel::clearError) {
                    Icon(Icons.Default.Close, contentDescription = strings.cancel)
                  }
                }
              }
            }
          }
        }

        if (uiState.hasAttachedPhoto) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StatusPill(
              text = strings.aiAttachPhoto,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            IconButton(
              onClick = { viewModel.attachPhoto(null) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Default.Close, contentDescription = strings.regRemovePhoto)
            }
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
              },
              enabled = !uiState.isStreaming,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("ai_attach_photo_btn"),
            ) {
              Icon(Icons.Default.AddPhotoAlternate, contentDescription = strings.aiAttachPhoto)
            }

            OutlinedTextField(
              value = input,
              onValueChange = { input = it },
              placeholder = { Text(strings.aiInputHint) },
              maxLines = 3,
              modifier = Modifier
                .weight(1f)
                .testTag("ai_input_field"),
            )

            Button(
              onClick = {
                val msg = input
                input = ""
                viewModel.sendMessage(msg, preferences.language)
              },
              enabled = input.isNotBlank() && !uiState.isStreaming,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("ai_send_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.aiSendBtn)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String) {
  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.widthIn(max = 560.dp),
    ) {
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(14.dp),
      )
    }
  }
}
