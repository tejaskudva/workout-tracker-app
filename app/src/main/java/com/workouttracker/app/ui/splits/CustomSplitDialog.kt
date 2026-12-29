package com.workouttracker.app.ui.splits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workouttracker.app.data.repository.SplitDayDraft
import com.workouttracker.app.domain.ExerciseTaxonomy

private class EditableDayState(
    initialName: String,
    initialTags: Set<String>
) {
    var name by mutableStateOf(initialName)
    var tags by mutableStateOf(initialTags)
}

@Composable
fun CustomSplitDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, days: List<SplitDayDraft>) -> Unit
) {
    var splitName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val days = remember {
        mutableStateListOf(
            EditableDayState("Day 1", setOf("push", "chest", "shoulders", "triceps")),
            EditableDayState("Day 2", setOf("pull", "back", "biceps")),
            EditableDayState("Day 3", setOf("legs", "quads", "hamstrings", "glutes", "calves"))
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Split (1–7 Days)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = splitName,
                    onValueChange = {
                        splitName = it
                        errorMessage = null
                    },
                    label = { Text("Split Name") },
                    placeholder = { Text("e.g., My 4-Day Split") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                days.forEachIndexed { index, day ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = day.name,
                                onValueChange = {
                                    day.name = it
                                    errorMessage = null
                                },
                                label = { Text("Day ${index + 1}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (days.size > 1) {
                                IconButton(onClick = { days.removeAt(index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove day ${index + 1}"
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Matching tags (for Recommended exercises)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TagChipPicker(
                            options = ExerciseTaxonomy.allSelectableTags,
                            selectedTags = day.tags,
                            onToggleTag = { tag ->
                                day.tags = if (tag in day.tags) day.tags - tag else day.tags + tag
                            }
                        )
                    }
                }

                if (days.size < 7) {
                    OutlinedButton(
                        onClick = {
                            days.add(EditableDayState("Day ${days.size + 1}", emptySet()))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                        Text("Add Day (${days.size}/7)")
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = splitName.trim()
                    if (trimmedName.isEmpty()) {
                        errorMessage = "Please enter a split name."
                        return@Button
                    }
                    val drafts = days.mapIndexed { idx, state ->
                        SplitDayDraft(
                            name = state.name.trim().ifEmpty { "Day ${idx + 1}" },
                            matchingTags = state.tags.toList()
                        )
                    }
                    onSave(trimmedName, drafts)
                }
            ) {
                Text("Create & Use")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
