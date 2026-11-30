package com.splishsplash.toonshelf.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.TimeZone

/**
 * Small dialogs for editing one thing in place (a card's condition, an entry's score or review),
 * so a page's sections can be changed without opening the whole edit form.
 */

/** Edit one piece of text. Empty saves as null; [multiline] for reviews and notes. */
@Composable
fun TextEditDialog(
    title: String,
    initial: String?,
    onDismiss: () -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    multiline: Boolean = false,
    hint: String? = null,
    onSave: (String?) -> Unit,
) {
    var text by remember { mutableStateOf(initial.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), singleLine = !multiline, minLines = if (multiline) 4 else 1,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                )
                hint?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { ToonButton(onClick = { onSave(text.trim().ifEmpty { null }) }, small = true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Pick one of a few choices (or none, when [noneLabel] is given). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceDialog(
    title: String,
    choices: List<T>,
    current: T?,
    label: (T) -> String,
    onDismiss: () -> Unit,
    noneLabel: String? = null,
    onPick: (T?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { c -> ToonChip(selected = c == current, onClick = { onPick(c) }, label = label(c)) }
                noneLabel?.let { ToonChip(selected = current == null, onClick = { onPick(null) }, label = it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Pick a date (or clear it). Dates are kept as the start of that day, local time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateEditDialog(initial: Long?, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    // The picker works in UTC days; convert so the day you tap is the day that's saved.
    val state = rememberDatePickerState(initialSelectedDateMillis = (initial ?: System.currentTimeMillis()).let(::localToUtcDay))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onSave(state.selectedDateMillis?.let(::utcDayToLocal)) }) { Text("Save") } },
        dismissButton = {
            Column {
                TextButton(onClick = { onSave(null) }) { Text("Clear") }
            }
        },
    ) { DatePicker(state) }
}

private fun localToUtcDay(millis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = millis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun utcDayToLocal(millis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
    return Calendar.getInstance().apply {
        clear(); set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0)
    }.timeInMillis
}
