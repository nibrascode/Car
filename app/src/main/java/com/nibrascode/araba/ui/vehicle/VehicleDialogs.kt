package com.nibrascode.araba.ui.vehicle

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.DistanceUnit

@Composable
fun OdometerUpdateDialog(
  currentOdometerKm: Int,
  distanceUnit: DistanceUnit = DistanceUnit.KM,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  val initialDisplay = remember(currentOdometerKm, distanceUnit) {
    FormattingUtils.kmToDisplayValue(currentOdometerKm, distanceUnit)
  }
  var text by remember(initialDisplay) { mutableStateOf(initialDisplay.toString()) }
  val parsedDisplay = text.trim().toIntOrNull()
  val isValid = parsedDisplay != null && parsedDisplay >= 0
  val isLower = parsedDisplay != null && parsedDisplay < initialDisplay

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.profileOdometerDialogTitle) },
    text = {
      Column {
        OutlinedTextField(
          value = text,
          onValueChange = { input ->
            if (input.all { it.isDigit() } && input.length <= 8) {
              text = input
            }
          },
          label = {
            Text(
              if (distanceUnit == DistanceUnit.MILES) {
                strings.profileNewOdometerMiLabel
              } else {
                strings.profileNewOdometerKmLabel
              },
            )
          },
          singleLine = true,
          isError = !isValid && text.isNotEmpty(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("odometer_dialog_input"),
        )
        if (!isValid && text.isNotEmpty()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = strings.msgInvalidOdometerInput,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        } else if (isLower) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = strings.profileOdometerWarningLower,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (parsedDisplay != null && parsedDisplay >= 0) {
            onConfirm(FormattingUtils.displayValueToKm(parsedDisplay, distanceUnit))
          }
        },
        enabled = isValid,
        modifier = Modifier.testTag("odometer_dialog_confirm"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.cancel)
      }
    },
  )
}
