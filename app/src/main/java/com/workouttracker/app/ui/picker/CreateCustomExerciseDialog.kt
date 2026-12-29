package com.workouttracker.app.ui.picker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.workouttracker.app.domain.ExerciseTaxonomy
import com.workouttracker.app.ui.splits.TagChipPicker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateCustomExerciseDialog(
    currentDayName: String,
    defaultPrimaryTag: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        primaryTag: String,
        tags: List<String>,
        equipment: String?,
        addToCurrentDay: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var primaryTag by remember {
        mutableStateOf(
            defaultPrimaryTag.takeIf { it in ExerciseTaxonomy.primaryMuscleTags } ?: "chest"
        )
    }
    var extraTags by remember { mutableStateOf(setOf<String>()) }
    var equipment by remember { mutableStateOf<String?>("dumbbell") }
    var addToCurrentDay by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: externalError

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Exercise") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        localError = null
                        onClearError()
                    },
                    label = { Text("Exercise Name") },
                    placeholder = { Text("e.g., Landmine Press") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Primary Muscle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ExerciseTaxonomy.primaryMuscleTags.forEach { tag ->
                        FilterChip(
                            selected = primaryTag == tag,
                            onClick = { primaryTag = tag },
                            label = { Text(ExerciseTaxonomy.formatTag(tag)) }
                        )
                    }
                }

                Text(
                    text = "Equipment (optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ExerciseTaxonomy.equipmentOptions.forEach { option ->
                        FilterChip(
                            selected = equipment == option,
                            onClick = { equipment = if (equipment == option) null else option },
                            label = { Text(ExerciseTaxonomy.formatTag(option)) }
                        )
                    }
                }

                Text(
                    text = "Extra Tags (optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagChipPicker(
                    options = ExerciseTaxonomy.allSelectableTags.filterNot { it == primaryTag },
                    selectedTags = extraTags,
                    onToggleTag = { tag ->
                        extraTags = if (tag in extraTags) extraTags - tag else extraTags + tag
                    }
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = addToCurrentDay,
                        onCheckedChange = { addToCurrentDay = it }
                    )
                    Text(
                        text = "Also add to $currentDayName",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        localError = "Please enter an exercise name."
                        return@Button
                    }
                    onCreate(trimmed, primaryTag, extraTags.toList(), equipment, addToCurrentDay)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
