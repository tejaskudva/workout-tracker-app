package com.workouttracker.app.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.workouttracker.app.data.local.dao.ExerciseHistoryRow
import com.workouttracker.app.data.local.dao.SplitDayExerciseItem
import com.workouttracker.app.domain.ExerciseTaxonomy
import com.workouttracker.app.domain.WeightFormatter
import com.workouttracker.app.ui.ExerciseDraftUi

@Composable
fun ExerciseNotepadRow(
    item: SplitDayExerciseItem,
    draft: ExerciseDraftUi,
    lastEntry: ExerciseHistoryRow?,
    weightUnit: String,
    isExpanded: Boolean,
    isEditMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleExpand: () -> Unit,
    onOpenHistory: () -> Unit,
    onWeightChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onAddSet: () -> Unit,
    onSetWeightChange: (setIndex: Int, value: String) -> Unit,
    onSetRepsChange: (setIndex: Int, value: String) -> Unit,
    onRemoveSet: (setIndex: Int) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemoveExercise: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lastWeightFormatted = lastEntry?.weight?.takeIf { it > 0.0 }?.let {
        WeightFormatter.formatWeight(it)
    }
    val hasLoggedSets = draft.sets.isNotEmpty()
    val hasNote = draft.notes.isNotBlank()

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Exercise Name + subtle ghost reference (tap name to view history)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenHistory),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.exercise.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaParts = buildList {
                        add(ExerciseTaxonomy.formatTag(item.exercise.primaryTag))
                        item.exercise.equipment?.let { add(ExerciseTaxonomy.formatTag(it)) }
                    }
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isEditMode && (lastWeightFormatted != null || hasLoggedSets || hasNote)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (lastWeightFormatted != null) {
                                Text(
                                    text = "Last: $lastWeightFormatted ${lastEntry.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                )
                            }
                            if (!isExpanded && hasLoggedSets) {
                                Text(
                                    text = "${draft.sets.size} ${if (draft.sets.size == 1) "set" else "sets"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!isExpanded && hasNote) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Notes,
                                    contentDescription = "Has note",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (!isEditMode) {
                        Text(
                            text = "Last: —",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                }

                if (isEditMode) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                    }
                    IconButton(onClick = onRemoveExercise) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove exercise")
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = draft.weightText,
                        onValueChange = onWeightChange,
                        modifier = Modifier.width(96.dp),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = lastWeightFormatted ?: "0",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        },
                        suffix = {
                            Text(
                                text = weightUnit,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )
                    IconButton(onClick = onToggleExpand) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse details" else "Expand sets and notes"
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !isEditMode && isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider()

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = onNoteChange,
                        label = { Text("Quick note") },
                        placeholder = { Text("e.g., seat height 4, slow eccentric") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sets & Reps (optional)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onAddSet) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Set")
                        }
                    }

                    draft.sets.forEachIndexed { setIndex, setDraft ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Set ${setIndex + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(44.dp)
                            )
                            OutlinedTextField(
                                value = setDraft.weightText,
                                onValueChange = { onSetWeightChange(setIndex, it) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                placeholder = { Text("Wt") },
                                suffix = {
                                    Text(
                                        text = weightUnit,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                )
                            )
                            Text(
                                text = "×",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = setDraft.repsText,
                                onValueChange = { onSetRepsChange(setIndex, it) },
                                modifier = Modifier.weight(0.85f),
                                singleLine = true,
                                placeholder = { Text("Reps") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                )
                            )
                            IconButton(
                                onClick = { onRemoveSet(setIndex) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove set ${setIndex + 1}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
