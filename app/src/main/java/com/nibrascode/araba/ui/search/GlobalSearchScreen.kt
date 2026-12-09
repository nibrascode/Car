package com.nibrascode.araba.ui.search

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nibrascode.araba.core.designsystem.CarCareSurfaceCard
import com.nibrascode.araba.core.designsystem.CarCareTopBar
import com.nibrascode.araba.core.designsystem.EmptyStatePanel
import com.nibrascode.araba.core.designsystem.StatusPill
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.GlobalSearchResultItem
import com.nibrascode.araba.core.model.SearchResultCategory
import com.nibrascode.araba.core.model.UserPreferences

@Composable
fun GlobalSearchScreen(
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  onNavigateToRoute: (String) -> Unit,
  viewModel: GlobalSearchViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  Scaffold(
    topBar = {
      CarCareTopBar(
        title = strings.searchTitle,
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
          .widthIn(max = 720.dp)
          .fillMaxSize()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        OutlinedTextField(
          value = uiState.query,
          onValueChange = viewModel::updateQuery,
          placeholder = { Text(strings.searchPlaceholder) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.query.isNotEmpty()) {
              IconButton(
                onClick = { viewModel.updateQuery("") },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("global_search_clear"),
              ) {
                Icon(Icons.Default.Close, contentDescription = strings.cancel)
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("global_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(SearchResultCategory.entries) { cat ->
            FilterChip(
              selected = uiState.selectedCategory == cat,
              onClick = { viewModel.selectCategory(cat) },
              label = { Text(strings.searchCategoryLabel(cat)) },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("search_cat_${cat.key}"),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isLoading) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        } else if (uiState.totalUnfilteredCount == 0) {
          EmptyStatePanel(
            icon = Icons.Default.Search,
            title = strings.searchTitle,
            description = strings.searchEmpty,
          )
        } else if (uiState.results.isEmpty()) {
          EmptyStatePanel(
            icon = Icons.Default.Search,
            title = strings.searchTitle,
            description = strings.searchNoResults,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.results, key = { it.uniqueId }) { item ->
              GlobalSearchResultRow(
                item = item,
                preferences = preferences,
                onClick = { onNavigateToRoute(item.routeKey) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GlobalSearchResultRow(
  item: GlobalSearchResultItem,
  preferences: UserPreferences,
  onClick: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val dateStr = item.dateMillis?.let {
    FormattingUtils.formatDate(it, preferences.language, preferences.numeralStyle)
  }

  CarCareSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("search_result_${item.uniqueId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        StatusPill(
          text = strings.searchCategoryLabel(item.category),
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val metaParts = buildList {
          if (item.vehicleName.isNotBlank()) add(item.vehicleName)
          if (!dateStr.isNullOrBlank()) add(dateStr)
        }
        if (metaParts.isNotEmpty()) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = metaParts.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (!item.amountLabel.isNullOrBlank()) {
        Spacer(modifier = Modifier.size(10.dp))
        Text(
          text = item.amountLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
