package com.workouttracker.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.ui.WorkoutSetupViewModel
import com.workouttracker.app.ui.history.ExerciseHistorySheet
import com.workouttracker.app.ui.picker.CreateCustomExerciseDialog
import com.workouttracker.app.ui.picker.ExercisePickerSheet
import com.workouttracker.app.ui.progress.ProgressSummaryScreen
import com.workouttracker.app.ui.settings.SettingsScreen
import com.workouttracker.app.ui.splits.SplitHomeScreen
import com.workouttracker.app.ui.splits.SplitSelectorScreen
import com.workouttracker.app.ui.stats.BodyStatsScreen
import com.workouttracker.app.ui.theme.WorkoutTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WorkoutTrackerApp

        setContent {
            WorkoutTrackerTheme {
                val viewModel: WorkoutSetupViewModel = viewModel(
                    factory = WorkoutSetupViewModel.Factory(
                        repository = app.repository,
                        preferences = app.preferences,
                        backupManager = app.backupManager
                    )
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val ioScope = rememberCoroutineScope()

                val exportJsonLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    viewModel.buildJsonBackup(
                        onReady = { json ->
                            ioScope.launch(Dispatchers.IO) {
                                runCatching { writeTextToUri(uri, json) }
                                    .onFailure {
                                        withContext(Dispatchers.Main) {
                                            viewModel.showBackupError("Could not write file: ${it.message}")
                                        }
                                    }
                            }
                        },
                        onError = {}
                    )
                }

                val importJsonLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    ioScope.launch {
                        runCatching { withContext(Dispatchers.IO) { readTextFromUri(uri) } }
                            .onSuccess { viewModel.importJsonBackup(it) }
                            .onFailure { viewModel.showBackupError("Could not read file: ${it.message}") }
                    }
                }

                val exportCsvLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/csv")
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    viewModel.buildCsvBackup(
                        onReady = { csv ->
                            ioScope.launch(Dispatchers.IO) {
                                runCatching { writeTextToUri(uri, csv) }
                                    .onFailure {
                                        withContext(Dispatchers.Main) {
                                            viewModel.showBackupError("Could not write file: ${it.message}")
                                        }
                                    }
                            }
                        },
                        onError = {}
                    )
                }

                val importCsvLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    ioScope.launch {
                        runCatching { withContext(Dispatchers.IO) { readTextFromUri(uri) } }
                            .onSuccess { viewModel.importCsvBackup(it) }
                            .onFailure { viewModel.showBackupError("Could not read file: ${it.message}") }
                    }
                }

                // Flush any debounced auto-save drafts when backgrounding the app.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            viewModel.flushPendingSaves()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                    return@WorkoutTrackerTheme
                }

                val activeSplit = uiState.activeSplit
                when {
                    uiState.showProgressSummary -> {
                        BackHandler { viewModel.closeProgressSummary() }
                        ProgressSummaryScreen(
                            summaries = uiState.progressSummaries,
                            onBack = viewModel::closeProgressSummary
                        )
                    }

                    uiState.showBodyStats -> {
                        BackHandler { viewModel.closeBodyStats() }
                        BodyStatsScreen(
                            profile = uiState.profile,
                            weightUnit = uiState.weightUnit,
                            measurements = uiState.bodyMeasurements,
                            onUpdateProfile = viewModel::updateProfile,
                            onSaveMeasurement = viewModel::saveBodyMeasurement,
                            onDeleteMeasurement = viewModel::deleteBodyMeasurement,
                            onBack = viewModel::closeBodyStats
                        )
                    }

                    uiState.showSettings -> {
                        BackHandler { viewModel.closeSettings() }
                        SettingsScreen(
                            weightUnit = uiState.weightUnit,
                            exerciseCount = uiState.allExercises.size,
                            splitCount = uiState.allSplits.size,
                            sessionCount = uiState.sessionCount,
                            entryCount = uiState.entryCount,
                            backupMessage = uiState.backupMessage,
                            onClearBackupMessage = viewModel::clearBackupMessage,
                            onUnitChange = viewModel::setWeightUnit,
                            onExportJson = {
                                exportJsonLauncher.launch("workout-backup-${LocalDate.now()}.json")
                            },
                            onImportJson = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onExportCsv = {
                                exportCsvLauncher.launch("workout-history-${LocalDate.now()}.csv")
                            },
                            onImportCsv = {
                                importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                            },
                            onOpenBodyStats = viewModel::openBodyStats,
                            onBack = viewModel::closeSettings
                        )
                    }

                    uiState.showSplitSelector || activeSplit == null -> {
                        BackHandler(enabled = activeSplit != null) {
                            viewModel.closeSplitSelector()
                        }
                        SplitSelectorScreen(
                            splits = uiState.allSplits,
                            activeSplitId = activeSplit?.split?.id,
                            canNavigateBack = activeSplit != null,
                            onBack = viewModel::closeSplitSelector,
                            onSelectSplit = viewModel::selectSplit,
                            onCreateCustomSplit = viewModel::createCustomSplit,
                            onDeleteCustomSplit = viewModel::deleteCustomSplit
                        )
                    }

                    else -> {
                        val selectedDay = uiState.selectedDay
                        SplitHomeScreen(
                            split = activeSplit.split,
                            days = uiState.activeDaysSorted,
                            selectedDay = selectedDay,
                            selectedDate = uiState.selectedDate,
                            canGoNextDate = uiState.canGoNextDate,
                            weightUnit = uiState.weightUnit,
                            dayExercises = uiState.dayExercises,
                            drafts = uiState.drafts,
                            lastEntries = uiState.lastEntries,
                            expandedExerciseIds = uiState.expandedExerciseIds,
                            isEditMode = uiState.isEditMode,
                            saveStatus = uiState.saveStatus,
                            onSelectDay = viewModel::selectDay,
                            onPreviousDate = viewModel::goToPreviousDate,
                            onNextDate = viewModel::goToNextDate,
                            onToggleEditMode = viewModel::toggleEditMode,
                            onOpenSplitSelector = viewModel::openSplitSelector,
                            onOpenProgressSummary = viewModel::openProgressSummary,
                            onOpenSettings = viewModel::openSettings,
                            onOpenExercisePicker = viewModel::openExercisePicker,
                            onOpenExerciseHistory = viewModel::openExerciseHistory,
                            onUpdateDay = viewModel::updateDay,
                            onAddDay = viewModel::addDay,
                            onDeleteDay = viewModel::deleteDay,
                            onToggleExpandExercise = viewModel::toggleExerciseExpanded,
                            onWeightChange = viewModel::updateWeightText,
                            onNoteChange = viewModel::updateNoteText,
                            onAddSet = viewModel::addSet,
                            onSetWeightChange = viewModel::updateSetWeight,
                            onSetRepsChange = viewModel::updateSetReps,
                            onRemoveSet = viewModel::removeSet,
                            onMoveExerciseUp = viewModel::moveExerciseUp,
                            onMoveExerciseDown = viewModel::moveExerciseDown,
                            onRemoveExercise = { viewModel.removeExerciseFromSelectedDay(it.exercise.id) }
                        )

                        if (uiState.showExercisePicker && selectedDay != null) {
                            ExercisePickerSheet(
                                day = selectedDay,
                                allExercises = uiState.allExercises,
                                alreadyAddedIds = uiState.dayExercises.map { it.exercise.id }.toSet(),
                                onAddExercise = { viewModel.addExerciseToSelectedDay(it.id) },
                                onCreateCustomClick = viewModel::openCreateCustomExercise,
                                onDismiss = viewModel::closeExercisePicker
                            )
                        }

                        if (uiState.showCreateCustomExercise && selectedDay != null) {
                            val defaultPrimary = JsonListCodec
                                .decodeStringList(selectedDay.matchingTagsJson)
                                .firstOrNull()
                                .orEmpty()
                            CreateCustomExerciseDialog(
                                currentDayName = selectedDay.name,
                                defaultPrimaryTag = defaultPrimary,
                                externalError = uiState.customExerciseError,
                                onClearError = viewModel::clearCustomExerciseError,
                                onDismiss = viewModel::closeCreateCustomExercise,
                                onCreate = viewModel::createCustomExercise
                            )
                        }

                        uiState.historyExercise?.let { exercise ->
                            ExerciseHistorySheet(
                                exercise = exercise,
                                history = uiState.historyRows,
                                onDismiss = viewModel::closeExerciseHistory
                            )
                        }
                    }
                }
            }
        }
    }

    private fun writeTextToUri(uri: Uri, content: String) {
        contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Output stream unavailable")
    }

    private fun readTextFromUri(uri: Uri): String {
        return contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: error("Input stream unavailable")
    }
}
