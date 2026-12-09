package com.nibrascode.araba.ui.workshops

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.PartWarrantyEvaluation
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WarrantyStatus
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun WorkshopsAndWarrantyScreen(
  preferences: UserPreferences,
  onNavigateBack: (() -> Unit)? = null,
  viewModel: WorkshopsAndWarrantyViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTab by remember { mutableIntStateOf(0) }
  var editingWorkshop by remember { mutableStateOf<WorkshopContact?>(null) }
  var showWorkshopDialog by remember { mutableStateOf(false) }
  var showWarrantyDialog by remember { mutableStateOf(false) }
  var quoteInput by remember { mutableStateOf("") }

  val quotePhotoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.setQuotePhoto(uri)
    }
  }

  val vehicle = uiState.activeVehicle

  if (showWorkshopDialog) {
    WorkshopEditorDialog(
      initial = editingWorkshop,
      onDismiss = {
        showWorkshopDialog = false
        editingWorkshop = null
      },
      onSave = { name, specialty, phone, address, rating, isFav, notes ->
        viewModel.saveWorkshop(
          id = editingWorkshop?.id ?: 0L,
          name = name,
          specialty = specialty,
          phone = phone,
          address = address,
          rating = rating,
          isFavorite = isFav,
          notes = notes,
        )
        showWorkshopDialog = false
        editingWorkshop = null
        scope.launch { snackbarHostState.showSnackbar(strings.workshopSavedMsg) }
      },
    )
  }

  if (showWarrantyDialog && vehicle != null) {
    AddPartWarrantyDialog(
      currentOdometerKm = vehicle.currentOdometerKm,
      workshopSuggestions = uiState.workshops.map { it.workshop.name },
      preferences = preferences,
      onDismiss = { showWarrantyDialog = false },
      onSave = { partName, brand, workshopName, odoKm, months, km, cost, notes ->
        viewModel.savePartWarranty(
          vehicleId = vehicle.id,
          partName = partName,
          brand = brand,
          workshopName = workshopName,
          installedOdometerKm = odoKm,
          warrantyMonths = months,
          warrantyKm = km,
          cost = cost,
          notes = notes,
        )
        showWarrantyDialog = false
        scope.launch { snackbarHostState.showSnackbar(strings.warrantySavedMsg) }
      },
    )
  }

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.workshopTitle,
        subtitle = vehicle?.displayTitle ?: strings.workshopSubtitle,
        onNavigateBack = onNavigateBack,
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (selectedTab == 0) {
        FloatingActionButton(
          onClick = {
            editingWorkshop = null
            showWorkshopDialog = true
          },
          modifier = Modifier.testTag("workshop_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.workshopAddBtn)
        }
      } else if (selectedTab == 1 && vehicle != null) {
        FloatingActionButton(
          onClick = { showWarrantyDialog = true },
          modifier = Modifier.testTag("warranty_add_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings.warrantyAddBtn)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(strings.workshopTabWorkshops) },
          modifier = Modifier.testTag("workshops_tab_directory"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text(strings.workshopTabWarranties) },
          modifier = Modifier.testTag("workshops_tab_warranties"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text(strings.quoteAuditTabTitle, maxLines = 1) },
          modifier = Modifier.testTag("workshops_tab_quote_audit"),
        )
      }

      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else if (selectedTab == 0) {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (uiState.workshops.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Default.Build,
                title = strings.workshopTabWorkshops,
                description = strings.workshopEmpty,
                actionLabel = strings.workshopAddBtn,
                actionTag = "workshop_empty_add_btn",
                onAction = {
                  editingWorkshop = null
                  showWorkshopDialog = true
                },
              )
            }
          } else {
            items(uiState.workshops, key = { it.workshop.id }) { item ->
              val w = item.workshop
              CarCareSurfaceCard(
                modifier = Modifier.testTag("workshop_card_${w.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = w.name,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      StatusPill(
                        text = strings.workshopSpecialtyLabel(w.specialty),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                          imageVector = Icons.Default.Star,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = " ${FormattingUtils.formatInt(w.rating, preferences.numeralStyle)}/5",
                          style = MaterialTheme.typography.labelMedium,
                        )
                      }
                    }
                  }
                  Row {
                    IconButton(
                      onClick = { viewModel.toggleFavorite(w) },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("workshop_fav_${w.id}"),
                    ) {
                      Icon(
                        imageVector = if (w.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = strings.workshopFavoriteToggle,
                        tint = if (w.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(
                      onClick = {
                        editingWorkshop = w
                        showWorkshopDialog = true
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("workshop_edit_${w.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = strings.garageEditAction,
                      )
                    }
                    IconButton(
                      onClick = { viewModel.deleteWorkshop(w.id) },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("workshop_delete_${w.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = strings.commonDelete,
                      )
                    }
                  }
                }

                if (w.address.isNotBlank()) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.LocationOn,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = w.address,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "${strings.workshopVisitCountLabel}: ${FormattingUtils.formatInt(item.stats.visitCount, preferences.numeralStyle)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${strings.workshopTotalSpentLabel}: ${
                      FormattingUtils.formatCurrency(
                        amount = item.stats.totalSpend,
                        currency = preferences.defaultCurrency,
                        language = preferences.language,
                        numeralStyle = preferences.numeralStyle,
                      )
                    }",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }

                if (w.notes.isNotBlank()) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = w.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (w.phone.isNotBlank() || w.address.isNotBlank()) {
                  Spacer(modifier = Modifier.height(10.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (w.phone.isNotBlank()) {
                      OutlinedButton(
                        onClick = {
                          runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${w.phone}")))
                          }
                        },
                        modifier = Modifier
                          .minimumInteractiveComponentSize()
                          .testTag("workshop_call_${w.id}"),
                      ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.workshopCallBtn)
                      }
                    }
                    if (w.address.isNotBlank()) {
                      OutlinedButton(
                        onClick = {
                          runCatching {
                            val encoded = Uri.encode("${w.name}, ${w.address}")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")))
                          }
                        },
                        modifier = Modifier
                          .minimumInteractiveComponentSize()
                          .testTag("workshop_map_${w.id}"),
                      ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.workshopMapBtn)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      } else if (selectedTab == 1) {
        if (vehicle == null) {
          Box(modifier = Modifier.padding(16.dp)) {
            EmptyStatePanel(
              icon = Icons.Default.DirectionsCar,
              title = strings.dashboardEmptyTitle,
              description = strings.dashboardEmptyDesc,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .widthIn(max = 720.dp)
              .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (uiState.warrantyEvaluations.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.Default.VerifiedUser,
                  title = strings.workshopTabWarranties,
                  description = strings.warrantyEmpty,
                  actionLabel = strings.warrantyAddBtn,
                  actionTag = "warranty_empty_add_btn",
                  onAction = { showWarrantyDialog = true },
                )
              }
            } else {
              items(uiState.warrantyEvaluations, key = { it.warranty.id }) { eval ->
                PartWarrantyCard(
                  evaluation = eval,
                  preferences = preferences,
                  onDelete = { viewModel.deleteWarranty(eval.warranty.id) },
                )
              }
            }
          }
        }
      } else {
        QuoteAuditTabContent(
          quoteText = quoteInput,
          onQuoteTextChange = { quoteInput = it },
          hasPhoto = uiState.selectedQuoteImageUri != null,
          isAuditing = uiState.isAuditingQuote,
          auditResult = uiState.quoteAuditText,
          auditError = uiState.quoteAuditError,
          onPickPhoto = {
            quotePhotoLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
          },
          onClearPhoto = viewModel::clearQuotePhoto,
          onRunAudit = { viewModel.auditWorkshopQuote(quoteInput, preferences.language) },
        )
      }
    }
  }
}

@Composable
private fun PartWarrantyCard(
  evaluation: PartWarrantyEvaluation,
  preferences: UserPreferences,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val w = evaluation.warranty
  val (containerColor, contentColor) = when (evaluation.status) {
    WarrantyStatus.ACTIVE -> MaterialTheme.semanticColors.healthyContainer to MaterialTheme.semanticColors.onHealthyContainer
    WarrantyStatus.EXPIRING_SOON -> MaterialTheme.semanticColors.attentionContainer to MaterialTheme.semanticColors.onAttentionContainer
    WarrantyStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
  }

  CarCareSurfaceCard(modifier = Modifier.testTag("warranty_card_${w.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = w.partName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        val meta = listOf(w.brand, w.workshopName).filter { it.isNotBlank() }.joinToString(" • ")
        if (meta.isNotBlank()) {
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        StatusPill(
          text = strings.warrantyStatusLabel(evaluation.status),
          containerColor = containerColor,
          contentColor = contentColor,
        )
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("warranty_delete_${w.id}"),
        ) {
          Icon(Icons.Default.Delete, contentDescription = strings.commonDelete)
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = FormattingUtils.formatDate(w.installedAtMillis, preferences.language, preferences.numeralStyle),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (w.cost > 0.0) {
        Text(
          text = FormattingUtils.formatCurrency(w.cost, w.currency, preferences.language, preferences.numeralStyle),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      evaluation.daysRemaining?.let { days ->
        val txt = strings.warrantyDaysLeftLabel.replace(
          "{d}",
          FormattingUtils.formatInt(days.coerceAtLeast(0), preferences.numeralStyle),
        )
        Text(text = txt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
      }
      evaluation.kmRemaining?.let { km ->
        val displayKm = FormattingUtils.kmToDisplayValue(km.coerceAtLeast(0), preferences.distanceUnit)
        val txt = strings.warrantyKmLeftLabel.replace(
          "{k}",
          FormattingUtils.formatInt(displayKm, preferences.numeralStyle),
        )
        Text(text = txt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
      }
    }

    if (w.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = w.notes,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
