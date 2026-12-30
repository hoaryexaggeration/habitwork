package com.habitwork.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.habitwork.app.R

/** Small 24-hour time picker shared by the habit, planner and ally dialogs. */
@Composable
fun TimePickerDialog(
    initialHour: Int = 8,
    initialMinute: Int = 0,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    var hourText by remember { mutableStateOf("%02d".format(initialHour)) }
    var minuteText by remember { mutableStateOf("%02d".format(initialMinute)) }
    val hour = hourText.toIntOrNull()
    val minute = minuteText.toIntOrNull()
    val isValid = hour != null && hour in 0..23 && minute != null && minute in 0..59

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.time_picker_title)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = hourText,
                    onValueChange = { value -> hourText = value.filter { it.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.time_picker_hour)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minuteText,
                    onValueChange = { value -> minuteText = value.filter { it.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.time_picker_minute)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val h = hour
                    val m = minute
                    if (h != null && h in 0..23 && m != null && m in 0..59) {
                        onConfirm(h, m)
                    }
                },
                enabled = isValid
            ) {
                Text(stringResource(R.string.time_picker_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.time_picker_cancel)) }
        }
    )
}
