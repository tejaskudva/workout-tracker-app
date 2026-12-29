package com.workouttracker.app.ui.splits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.workouttracker.app.domain.ExerciseTaxonomy

@Composable
fun DayEditorDialog(
    title: String,
    initialName: String,
    initialTags: Set<String>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (name: String, matchingTags: List<String>) -> Unit
) {
    var dayName by remember { mutableStateOf(initialName) }
    var selectedTags by remember { mutableStateOf(initialTags) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = dayName,
                    onValueChange = {
                        dayName = it
                        errorMessage = null
                    },
                    label = { Text("Day Name") },
                    placeholder = { Text("e.g., Push A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Matching tags (controls Recommended exercises)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagChipPicker(
                    options = ExerciseTaxonomy.allSelectableTags,
                    selectedTags = selectedTags,
                    onToggleTag = { tag ->
                        selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                    }
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = dayName.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = "Please enter a day name."
                        return@Button
                    }
                    onSave(trimmed, selectedTags.toList())
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
