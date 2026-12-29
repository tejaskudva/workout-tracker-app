package com.workouttracker.app.ui.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.domain.ExerciseMatcher
import com.workouttracker.app.domain.ExerciseTaxonomy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    day: SplitDayEntity,
    allExercises: List<ExerciseEntity>,
    alreadyAddedIds: Set<Long>,
    onAddExercise: (ExerciseEntity) -> Unit,
    onCreateCustomClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var othersExpanded by remember { mutableStateOf(false) }

    val dayTags = remember(day.matchingTagsJson) {
        JsonListCodec.decodeStringList(day.matchingTagsJson).toSet()
    }
    val twoTier = remember(allExercises, alreadyAddedIds, dayTags, searchQuery) {
        ExerciseMatcher.splitTwoTier(
            allExercises = allExercises,
            alreadyAddedIds = alreadyAddedIds,
            dayMatchingTags = dayTags,
            searchQuery = searchQuery
        )
    }
    val showAllOthers = othersExpanded || searchQuery.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add to ${day.name}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${alreadyAddedIds.size} already added",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onCreateCustomClick) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Custom")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, muscle, or equipment") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "header_recommended") {
                    SectionHeader(
                        title = "Recommended (${twoTier.recommended.size})",
                        subtitle = if (dayTags.isEmpty()) {
                            "Add tags to this day for tailored suggestions"
                        } else {
                            "Matches ${dayTags.take(4).joinToString(", ") { ExerciseTaxonomy.formatTag(it) }}"
                        }
                    )
                }

                if (twoTier.recommended.isEmpty()) {
                    item(key = "empty_recommended") {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No recommended exercises match \"$searchQuery\"."
                            } else {
                                "All matching exercises are already in this day."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                } else {
                    items(twoTier.recommended, key = { "rec_${it.id}" }) { exercise ->
                        PickerExerciseRow(
                            exercise = exercise,
                            onAdd = { onAddExercise(exercise) }
                        )
                    }
                }

                item(key = "divider_others") {
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { othersExpanded = !othersExpanded }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SectionHeader(
                                title = "All Others (${twoTier.allOthers.size})",
                                subtitle = if (showAllOthers) "Tap to collapse" else "Tap to browse every other exercise"
                            )
                            Icon(
                                imageVector = if (showAllOthers) {
                                    Icons.Rounded.ExpandLess
                                } else {
                                    Icons.Rounded.ExpandMore
                                },
                                contentDescription = if (showAllOthers) "Collapse" else "Expand"
                            )
                        }
                    }
                }

                if (showAllOthers) {
                    if (twoTier.allOthers.isEmpty()) {
                        item(key = "empty_others") {
                            Text(
                                text = "No other exercises found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    } else {
                        items(twoTier.allOthers, key = { "oth_${it.id}" }) { exercise ->
                            PickerExerciseRow(
                                exercise = exercise,
                                onAdd = { onAddExercise(exercise) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PickerExerciseRow(
    exercise: ExerciseEntity,
    onAdd: () -> Unit
) {
    Card(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                val meta = buildList {
                    add(ExerciseTaxonomy.formatTag(exercise.primaryTag))
                    exercise.equipment?.let { add(ExerciseTaxonomy.formatTag(it)) }
                    if (exercise.isCustom) add("Custom")
                }
                Text(
                    text = meta.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add ${exercise.name}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
