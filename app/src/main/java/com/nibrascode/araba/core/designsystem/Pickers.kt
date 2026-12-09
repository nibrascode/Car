package com.nibrascode.araba.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.i18n.LocalAppStrings

data class PickerOption<T>(
  val value: T,
  val label: String,
  val subtitle: String? = null,
  val testTag: String? = null,
)

@Composable
fun <T> CompactPickerRow(
  label: String,
  selectedValueText: String,
  options: List<PickerOption<T>>,
  selectedValue: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  rowTestTag: String? = null,
  searchable: Boolean = false,
) {
  var expanded by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf("") }
  val strings = LocalAppStrings.current

  if (expanded) {
    val filteredOptions = remember(options, query, searchable) {
      val clean = query.trim().lowercase()
      if (!searchable || clean.isEmpty()) {
        options
      } else {
        options.filter {
          it.label.lowercase().contains(clean) ||
            (it.subtitle?.lowercase()?.contains(clean) == true)
        }
      }
    }
    AlertDialog(
      onDismissRequest = {
        expanded = false
        query = ""
      },
      title = {
        Text(
          text = label,
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (searchable) {
            androidx.compose.material3.OutlinedTextField(
              value = query,
              onValueChange = { query = it },
              placeholder = { Text(strings.searchTitle) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Column(
            modifier = Modifier
              .heightIn(max = 320.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            filteredOptions.forEach { option ->
              val isSelected = option.value == selectedValue
              Surface(
                onClick = {
                  onSelect(option.value)
                  expanded = false
                  query = ""
                },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (isSelected) {
                  BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                  BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .let { mod ->
                    if (option.testTag != null) mod.testTag(option.testTag) else mod
                  },
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = option.label,
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                      color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                    )
                    if (!option.subtitle.isNullOrBlank()) {
                      Text(
                        text = option.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            expanded = false
            query = ""
          },
        ) {
          Text(strings.cancel)
        }
      },
    )
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .minimumInteractiveComponentSize()
      .clickable { expanded = true }
      .padding(horizontal = 4.dp, vertical = 10.dp)
      .let { mod -> if (rowTestTag != null) mod.testTag(rowTestTag) else mod },
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = selectedValueText,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Icon(
          imageVector = Icons.Default.KeyboardArrowDown,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun <T> CompactOutlinedPickerField(
  label: String,
  selectedValueText: String,
  options: List<PickerOption<T>>,
  selectedValue: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  fieldTestTag: String? = null,
  searchable: Boolean = false,
  error: String? = null,
  enabled: Boolean = true,
) {
  var expanded by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf("") }
  val strings = LocalAppStrings.current

  if (expanded) {
    val filteredOptions = remember(options, query, searchable) {
      val clean = query.trim().lowercase()
      if (!searchable || clean.isEmpty()) {
        options
      } else {
        options.filter {
          it.label.lowercase().contains(clean) ||
            (it.subtitle?.lowercase()?.contains(clean) == true)
        }
      }
    }
    AlertDialog(
      onDismissRequest = {
        expanded = false
        query = ""
      },
      title = { Text(label, style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (searchable) {
            androidx.compose.material3.OutlinedTextField(
              value = query,
              onValueChange = { query = it },
              placeholder = { Text(strings.searchTitle) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(filteredOptions) { option ->
              val isSelected = option.value == selectedValue
              Surface(
                onClick = {
                  onSelect(option.value)
                  expanded = false
                  query = ""
                },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (isSelected) {
                  BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                  BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .let { mod -> if (option.testTag != null) mod.testTag(option.testTag) else mod },
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = option.label,
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                      color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                    )
                    if (!option.subtitle.isNullOrBlank()) {
                      Text(
                        text = option.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            expanded = false
            query = ""
          },
        ) {
          Text(strings.cancel)
        }
      },
    )
  }

  Column(modifier = modifier) {
    Surface(
      onClick = { if (enabled) expanded = true },
      enabled = enabled,
      shape = RoundedCornerShape(12.dp),
      color = if (enabled) {
        MaterialTheme.colorScheme.surfaceContainerLow
      } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
      },
      border = BorderStroke(
        width = 1.dp,
        color = when {
          error != null -> MaterialTheme.colorScheme.error
          enabled -> MaterialTheme.colorScheme.outline
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      ),
      modifier = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .let { mod -> if (fieldTestTag != null) mod.testTag(fieldTestTag) else mod },
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = selectedValueText,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = Icons.Default.KeyboardArrowDown,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (error != null) {
      Text(
        text = error,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = 12.dp, top = 4.dp),
      )
    }
  }
}
