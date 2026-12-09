package com.nibrascode.araba.ui.workshops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.designsystem.CompactOutlinedPickerField
import com.nibrascode.araba.core.designsystem.PickerOption
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.LocalAppStrings
import com.nibrascode.araba.core.model.UserPreferences
import com.nibrascode.araba.core.model.WorkshopContact
import com.nibrascode.araba.core.model.WorkshopSpecialty

@Composable
internal fun WorkshopEditorDialog(
  initial: WorkshopContact?,
  onDismiss: () -> Unit,
  onSave: (String, WorkshopSpecialty, String, String, Int, Boolean, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var specialty by remember { mutableStateOf(initial?.specialty ?: WorkshopSpecialty.GENERAL) }
  var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
  var address by remember { mutableStateOf(initial?.address.orEmpty()) }
  var rating by remember { mutableIntStateOf(initial?.rating ?: 5) }
  var isFavorite by remember { mutableStateOf(initial?.isFavorite ?: true) }
  var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

  val specialtyOptions = WorkshopSpecialty.entries.map {
    PickerOption(it, strings.workshopSpecialtyLabel(it), testTag = "workshop_spec_${it.key}")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) strings.workshopAddBtn else strings.workshopEditTitle) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings.workshopNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("workshop_name_input"),
        )
        CompactOutlinedPickerField(
          label = strings.workshopSpecialtyLabel,
          selectedValueText = strings.workshopSpecialtyLabel(specialty),
          options = specialtyOptions,
          selectedValue = specialty,
          onSelect = { specialty = it },
          fieldTestTag = "workshop_specialty_picker",
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("${strings.workshopPhoneLabel} (${strings.commonOptional})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("workshop_phone_input"),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("${strings.workshopAddressLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("workshop_address_input"),
        )
        Text(text = strings.workshopRatingLabel, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          (1..5).forEach { r ->
            FilterChip(
              selected = rating == r,
              onClick = { rating = r },
              label = { Text("$r") },
              modifier = Modifier.testTag("workshop_rating_$r"),
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(
            checked = isFavorite,
            onCheckedChange = { isFavorite = it },
            modifier = Modifier.testTag("workshop_fav_checkbox"),
          )
          Text(strings.workshopFavoriteToggle, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("${strings.commonNotes} (${strings.commonOptional})") },
          modifier = Modifier.fillMaxWidth().testTag("workshop_notes_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, specialty, phone, address, rating, isFavorite, notes) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("workshop_save_btn"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
internal fun AddPartWarrantyDialog(
  currentOdometerKm: Int,
  workshopSuggestions: List<String>,
  preferences: UserPreferences,
  onDismiss: () -> Unit,
  onSave: (String, String, String, Int, Int?, Int?, Double, String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var partName by remember { mutableStateOf("") }
  var brand by remember { mutableStateOf("") }
  var workshopName by remember { mutableStateOf(workshopSuggestions.firstOrNull().orEmpty()) }
  var installedOdoText by remember {
    mutableStateOf(FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit).toString())
  }
  var monthsText by remember { mutableStateOf("12") }
  var kmText by remember { mutableStateOf("20000") }
  var costText by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.warrantyAddBtn) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = partName,
          onValueChange = { partName = it },
          label = { Text(strings.warrantyPartNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("warranty_part_input"),
        )
        OutlinedTextField(
          value = brand,
          onValueChange = { brand = it },
          label = { Text("${strings.warrantyBrandLabel} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("warranty_brand_input"),
        )
        OutlinedTextField(
          value = workshopName,
          onValueChange = { workshopName = it },
          label = { Text("${strings.commonWorkshop} (${strings.commonOptional})") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("warranty_workshop_input"),
        )
        OutlinedTextField(
          value = installedOdoText,
          onValueChange = { installedOdoText = it.filter { c -> c.isDigit() } },
          label = { Text(strings.warrantyInstalledOdoLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("warranty_odo_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = monthsText,
            onValueChange = { monthsText = it.filter { c -> c.isDigit() } },
            label = { Text(strings.warrantyMonthsLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("warranty_months_input"),
          )
          OutlinedTextField(
            value = kmText,
            onValueChange = { kmText = it.filter { c -> c.isDigit() } },
            label = { Text(strings.warrantyKmLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("warranty_km_input"),
          )
        }
        OutlinedTextField(
          value = costText,
          onValueChange = { costText = it },
          label = { Text("${strings.commonCost} (${strings.commonOptional})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("warranty_cost_input"),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("${strings.commonNotes} (${strings.commonOptional})") },
          modifier = Modifier.fillMaxWidth().testTag("warranty_notes_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val displayOdo = installedOdoText.toIntOrNull()
            ?: FormattingUtils.kmToDisplayValue(currentOdometerKm, preferences.distanceUnit)
          val odoKm = FormattingUtils.displayValueToKm(displayOdo, preferences.distanceUnit)
          val months = monthsText.toIntOrNull()
          val displayWarrantyKm = kmText.toIntOrNull()
          val warrantyKmValue = displayWarrantyKm?.let {
            FormattingUtils.displayValueToKm(it, preferences.distanceUnit)
          }
          val cost = costText.replace(',', '.').toDoubleOrNull() ?: 0.0
          onSave(partName, brand, workshopName, odoKm, months, warrantyKmValue, cost, notes)
        },
        enabled = partName.isNotBlank(),
        modifier = Modifier.testTag("warranty_save_btn"),
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
