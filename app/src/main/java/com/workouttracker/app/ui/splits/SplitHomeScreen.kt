package com.workouttracker.app.ui.splits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.workouttracker.app.data.local.dao.ExerciseHistoryRow
import com.workouttracker.app.data.local.dao.SplitDayExerciseItem
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.local.entity.SplitEntity
import com.workouttracker.app.domain.ExerciseTaxonomy
import com.workouttracker.app.domain.WeightFormatter
import com.workouttracker.app.ui.ExerciseDraftUi
import com.workouttracker.app.ui.SaveStatus
import com.workouttracker.app.ui.workout.ExerciseNotepadRow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SplitHomeScreen(
    split: SplitEntity,
    days: List<SplitDayEntity>,
    selectedDay: SplitDayEntity?,
    selectedDate: String,
    canGoNextDate: Boolean,
    weightUnit: String,
    dayExercises: List<SplitDayExerciseItem>,
    drafts: Map<Long, ExerciseDraftUi>,
    lastEntries: Map<Long, ExerciseHistoryRow>,
    expandedExerciseIds: Set<Long>,
    isEditMode: Boolean,
    saveStatus: SaveStatus,
    onSelectDay: (Long) -> Unit,
    onPreviousDate: () -> Unit,
    onNextDate: () -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenSplitSelector: () -> Unit,
    onOpenProgressSummary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExercisePicker: () -> Unit,
    onOpenExerciseHistory: (com.workouttracker.app.data.local.entity.ExerciseEntity) -> Unit,
    onUpdateDay: (day: SplitDayEntity, name: String, tags: List<String>) -> Unit,
    onAddDay: (name: String, tags: List<String>) -> Unit,
    onDeleteDay: (SplitDayEntity) -> Unit,
    onToggleExpandExercise: (Long) -> Unit,
    onWeightChange: (exerciseId: Long, value: String) -> Unit,
    onNoteChange: (exerciseId: Long, note: String) -> Unit,
    onAddSet: (exerciseId: Long) -> Unit,
    onSetWeightChange: (exerciseId: Long, setIndex: Int, value: String) -> Unit,
    onSetRepsChange: (exerciseId: Long, setIndex: Int, value: String) -> Unit,
    onRemoveSet: (exerciseId: Long, setIndex: Int) -> Unit,
    onMoveExerciseUp: (index: Int) -> Unit,
    onMoveExerciseDown: (index: Int) -> Unit,
    onRemoveExercise: (SplitDayExerciseItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditDayDialog by remember { mutableStateOf(false) }
    var showAddDayDialog by remember { mutableStateOf(false) }
    var showDeleteDayConfirm by remember { mutableStateOf(false) }

    val dateLabel = remember(selectedDate) { WeightFormatter.formatDateLabel(selectedDate) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = selectedDay?.name ?: split.name,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = split.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            when (saveStatus) {
                                SaveStatus.SAVING -> Text(
                                    text = "· Saving…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SaveStatus.SAVED -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "·",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Saved",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                SaveStatus.IDLE -> Unit
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenProgressSummary) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = "Progressive overload summary",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onToggleEditMode) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Rounded.Done else Icons.Rounded.Tune,
                            contentDescription = if (isEditMode) "Done editing day" else "Edit day & order",
                            tint = if (isEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onOpenSplitSelector) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch split"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings and backup"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedDay != null) {
                ExtendedFloatingActionButton(
                    onClick = onOpenExercisePicker,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Exercise") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Day switcher chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(days, key = { it.id }) { day ->
                    FilterChip(
                        selected = day.id == selectedDay?.id,
                        onClick = { onSelectDay(day.id) },
                        label = {
                            Text(
                                text = day.name,
                                fontWeight = if (day.id == selectedDay?.id) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                }
                if (isEditMode && days.size < 7) {
                    item {
                        AssistChip(
                            onClick = { showAddDayDialog = true },
                            label = { Text("Add Day") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add workout day"
                                )
                            }
                        )
                    }
                }
            }

            if (selectedDay == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No workout days configured.")
                }
                return@Column
            }

            // Compact date stepper for workout logging
            if (!isEditMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onPreviousDate) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous day"
                        )
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = onNextDate,
                        enabled = canGoNextDate
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next day"
                        )
                    }
                }
            }

            val dayTags = remember(selectedDay.matchingTagsJson) {
                JsonListCodec.decodeStringList(selectedDay.matchingTagsJson)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditMode) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Editing ${selectedDay.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row {
                                        IconButton(onClick = { showEditDayDialog = true }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit day name and tags"
                                            )
                                        }
                                        if (days.size > 1) {
                                            IconButton(onClick = { showDeleteDayConfirm = true }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete day"
                                                )
                                            }
                                        }
                                    }
                                }
                                if (dayTags.isEmpty()) {
                                    Text(
                                        text = "No tags set. Tap edit to tag this day for smarter recommendations.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        dayTags.forEach { tag ->
                                            SuggestionChip(
                                                onClick = { showEditDayDialog = true },
                                                label = {
                                                    Text(
                                                        text = ExerciseTaxonomy.formatTag(tag),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (dayExercises.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EXERCISE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "WEIGHT (${weightUnit.uppercase()})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 52.dp)
                            )
                        }
                    }
                }

                if (dayExercises.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "No exercises added to ${selectedDay.name} yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Tap + Add Exercise to pick from Recommended or All Others.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(dayExercises, key = { _, item -> item.linkId }) { index, item ->
                        val exerciseId = item.exercise.id
                        ExerciseNotepadRow(
                            item = item,
                            draft = drafts[exerciseId] ?: ExerciseDraftUi(),
                            lastEntry = lastEntries[exerciseId],
                            weightUnit = weightUnit,
                            isExpanded = exerciseId in expandedExerciseIds,
                            isEditMode = isEditMode,
                            canMoveUp = index > 0,
                            canMoveDown = index < dayExercises.lastIndex,
                            onToggleExpand = { onToggleExpandExercise(exerciseId) },
                            onOpenHistory = { onOpenExerciseHistory(item.exercise) },
                            onWeightChange = { onWeightChange(exerciseId, it) },
                            onNoteChange = { onNoteChange(exerciseId, it) },
                            onAddSet = { onAddSet(exerciseId) },
                            onSetWeightChange = { setIdx, value -> onSetWeightChange(exerciseId, setIdx, value) },
                            onSetRepsChange = { setIdx, value -> onSetRepsChange(exerciseId, setIdx, value) },
                            onRemoveSet = { setIdx -> onRemoveSet(exerciseId, setIdx) },
                            onMoveUp = { onMoveExerciseUp(index) },
                            onMoveDown = { onMoveExerciseDown(index) },
                            onRemoveExercise = { onRemoveExercise(item) }
                        )
                    }
                }
            }
        }
    }

    if (showEditDayDialog && selectedDay != null) {
        val currentTags = remember(selectedDay.matchingTagsJson) {
            JsonListCodec.decodeStringList(selectedDay.matchingTagsJson).toSet()
        }
        DayEditorDialog(
            title = "Edit Day",
            initialName = selectedDay.name,
            initialTags = currentTags,
            confirmLabel = "Save",
            onDismiss = { showEditDayDialog = false },
            onSave = { name, tags ->
                onUpdateDay(selectedDay, name, tags)
                showEditDayDialog = false
            }
        )
    }

    if (showAddDayDialog) {
        DayEditorDialog(
            title = "Add Workout Day",
            initialName = "Day ${days.size + 1}",
            initialTags = emptySet(),
            confirmLabel = "Add",
            onDismiss = { showAddDayDialog = false },
            onSave = { name, tags ->
                onAddDay(name, tags)
                showAddDayDialog = false
            }
        )
    }

    if (showDeleteDayConfirm && selectedDay != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDayConfirm = false },
            title = { Text("Delete \"${selectedDay.name}\"?") },
            text = { Text("Exercises will be unlinked from this day (they stay in the master library).") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDay(selectedDay)
                        showDeleteDayConfirm = false
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDayConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
