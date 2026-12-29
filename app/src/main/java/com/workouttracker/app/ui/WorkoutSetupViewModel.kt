package com.workouttracker.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.workouttracker.app.data.backup.BackupManager
import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.UserProfilePrefs
import com.workouttracker.app.data.local.dao.ExerciseHistoryRow
import com.workouttracker.app.data.local.dao.SplitDayExerciseItem
import com.workouttracker.app.data.local.dao.SplitWithDays
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SetEntry
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.repository.SplitDayDraft
import com.workouttracker.app.data.repository.WorkoutRepository
import com.workouttracker.app.domain.ExerciseProgressSummary
import com.workouttracker.app.domain.ProgressAnalytics
import com.workouttracker.app.domain.WeightFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SetDraftUi(
    val weightText: String = "",
    val repsText: String = ""
)

data class ExerciseDraftUi(
    val weightText: String = "",
    val notes: String = "",
    val sets: List<SetDraftUi> = emptyList()
)

enum class SaveStatus {
    IDLE,
    SAVING,
    SAVED
}

data class MainUiState(
    val isLoading: Boolean = true,
    val allSplits: List<SplitWithDays> = emptyList(),
    val activeSplit: SplitWithDays? = null,
    val selectedDayId: Long? = null,
    val selectedDate: String = LocalDate.now().toString(),
    val weightUnit: String = AppPreferences.UNIT_KG,
    val dayExercises: List<SplitDayExerciseItem> = emptyList(),
    val allExercises: List<ExerciseEntity> = emptyList(),
    val drafts: Map<Long, ExerciseDraftUi> = emptyMap(),
    val lastEntries: Map<Long, ExerciseHistoryRow> = emptyMap(),
    val expandedExerciseIds: Set<Long> = emptySet(),
    val isEditMode: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val showSplitSelector: Boolean = false,
    val showSettings: Boolean = false,
    val showProgressSummary: Boolean = false,
    val showBodyStats: Boolean = false,
    val showExercisePicker: Boolean = false,
    val showCreateCustomExercise: Boolean = false,
    val customExerciseError: String? = null,
    val historyExercise: ExerciseEntity? = null,
    val historyRows: List<ExerciseHistoryRow> = emptyList(),
    val progressSummaries: List<ExerciseProgressSummary> = emptyList(),
    val profile: UserProfilePrefs = UserProfilePrefs(),
    val bodyMeasurements: List<BodyMeasurementEntity> = emptyList(),
    val sessionCount: Int = 0,
    val entryCount: Int = 0,
    val backupMessage: String? = null
) {
    val activeDaysSorted: List<SplitDayEntity>
        get() = activeSplit?.days?.sortedBy { it.dayOrder } ?: emptyList()

    val selectedDay: SplitDayEntity?
        get() = activeDaysSorted.firstOrNull { it.id == selectedDayId } ?: activeDaysSorted.firstOrNull()

    val canGoNextDate: Boolean
        get() = runCatching { LocalDate.parse(selectedDate).isBefore(LocalDate.now()) }.getOrDefault(false)
}

private data class ModalUiFlags(
    val showSplitSelector: Boolean = false,
    val showSettings: Boolean = false,
    val showProgressSummary: Boolean = false,
    val showBodyStats: Boolean = false,
    val showExercisePicker: Boolean = false,
    val showCreateCustomExercise: Boolean = false,
    val customExerciseError: String? = null,
    val isEditMode: Boolean = false,
    val historyExercise: ExerciseEntity? = null,
    val backupMessage: String? = null
)

private data class LoggingUiState(
    val selectedDate: String = LocalDate.now().toString(),
    val drafts: Map<Long, ExerciseDraftUi> = emptyMap(),
    val lastEntries: Map<Long, ExerciseHistoryRow> = emptyMap(),
    val expandedExerciseIds: Set<Long> = emptySet(),
    val saveStatus: SaveStatus = SaveStatus.IDLE
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutSetupViewModel(
    private val repository: WorkoutRepository,
    private val preferences: AppPreferences,
    private val backupManager: BackupManager
) : ViewModel() {

    private val selectedDayIdFlow = MutableStateFlow<Long?>(null)
    private val selectedDateFlow = MutableStateFlow(LocalDate.now().toString())
    private val reloadTriggerFlow = MutableStateFlow(0)
    private val modalFlags = MutableStateFlow(ModalUiFlags())
    private val loggingState = MutableStateFlow(LoggingUiState())
    private val historyExerciseIdFlow = MutableStateFlow<Long?>(null)

    private var lastSplitIdForAutoDay: Long? = null
    private var loadedContextKey: Pair<Long, String>? = null
    private val pendingSaveJobs = mutableMapOf<Long, Job>()
    private val pendingDirtyDrafts = mutableMapOf<Long, PendingSave>()

    private data class PendingSave(
        val splitDayId: Long,
        val isoDate: String,
        val exerciseId: Long,
        val draft: ExerciseDraftUi,
        val unit: String
    )

    private val activeSplitFlow = repository.observeActiveSplitWithDays()

    private val effectiveSelectedDayId = combine(
        activeSplitFlow,
        selectedDayIdFlow
    ) { activeSplit, requestedDayId ->
        val sortedDays = activeSplit?.days?.sortedBy { it.dayOrder }.orEmpty()
        sortedDays.firstOrNull { it.id == requestedDayId }?.id ?: sortedDays.firstOrNull()?.id
    }

    private val dayExercisesFlow = effectiveSelectedDayId.flatMapLatest { dayId ->
        if (dayId == null) flowOf(emptyList()) else repository.observeExercisesForDay(dayId)
    }

    private val coreDataFlow = combine(
        repository.observeSplitsWithDays(),
        activeSplitFlow,
        effectiveSelectedDayId,
        dayExercisesFlow,
        repository.observeAllExercises()
    ) { allSplits, activeSplit, selectedDayId, dayExercises, allExercises ->
        CoreDataSnapshot(allSplits, activeSplit, selectedDayId, dayExercises, allExercises)
    }

    private val historyRowsFlow = historyExerciseIdFlow.flatMapLatest { exerciseId ->
        if (exerciseId == null) flowOf(emptyList()) else repository.observeExerciseHistory(exerciseId)
    }

    private val statsAndHistoryFlow = combine(
        historyRowsFlow,
        repository.observeSessionCount(),
        repository.observeEntryCount(),
        repository.observeAllRecordedExercisePoints(),
        repository.observeBodyMeasurements()
    ) { historyRows, sessionCount, entryCount, recordedPoints, measurements ->
        AnalyticsSnapshot(
            historyRows = historyRows,
            sessionCount = sessionCount,
            entryCount = entryCount,
            progressSummaries = ProgressAnalytics.buildExerciseSummaries(recordedPoints),
            bodyMeasurements = measurements
        )
    }

    private data class AnalyticsSnapshot(
        val historyRows: List<ExerciseHistoryRow>,
        val sessionCount: Int,
        val entryCount: Int,
        val progressSummaries: List<ExerciseProgressSummary>,
        val bodyMeasurements: List<BodyMeasurementEntity>
    )

    init {
        // Smart rotation: on first load of an active split, pre-select today's or next rotation day.
        viewModelScope.launch {
            activeSplitFlow.collect { activeSplit ->
                val splitId = activeSplit?.split?.id ?: return@collect
                if (splitId != lastSplitIdForAutoDay && selectedDayIdFlow.value == null) {
                    lastSplitIdForAutoDay = splitId
                    val sortedDays = activeSplit.days.sortedBy { it.dayOrder }
                    val lastSession = repository.getMostRecentSessionForSplit(splitId)
                    val recommendedDayId = WeightFormatter.nextRotationDayId(
                        lastSplitDayId = lastSession?.splitDayId,
                        lastSessionDate = lastSession?.date,
                        todayIso = LocalDate.now().toString(),
                        days = sortedDays
                    )
                    if (recommendedDayId != null) {
                        selectedDayIdFlow.value = recommendedDayId
                    }
                }
            }
        }

        // Load saved drafts (for selected day/date) and previous session weights whenever context changes.
        viewModelScope.launch {
            combine(
                effectiveSelectedDayId,
                selectedDateFlow,
                dayExercisesFlow,
                reloadTriggerFlow
            ) { dayId, date, exercises, reloadTick ->
                Quad(dayId, date, exercises, reloadTick)
            }.collect { (dayId, date, exercises, reloadTick) ->
                if (dayId == null) {
                    loadedContextKey = null
                    loggingState.value = LoggingUiState(selectedDate = date)
                    return@collect
                }

                val contextKey = dayId to date
                val isContextSwitch = contextKey != loadedContextKey
                val shouldReloadDrafts = isContextSwitch || reloadTick != lastReloadTick
                lastReloadTick = reloadTick
                if (isContextSwitch) {
                    flushPendingSaves()
                    loadedContextKey = contextKey
                }

                val existingSession = repository.getSessionForDayAndDate(dayId, date)
                val savedDrafts = if (existingSession != null && shouldReloadDrafts) {
                    repository.getEntriesForSession(existingSession.id).associate { entry ->
                        val sets = JsonListCodec.decodeSets(entry.setsJson).map { set ->
                            SetDraftUi(
                                weightText = if (set.weight > 0.0) WeightFormatter.formatWeight(set.weight) else "",
                                repsText = if (set.reps > 0) set.reps.toString() else ""
                            )
                        }
                        entry.exerciseId to ExerciseDraftUi(
                            weightText = if (entry.weight > 0.0) WeightFormatter.formatWeight(entry.weight) else "",
                            notes = entry.notes.orEmpty(),
                            sets = sets
                        )
                    }
                } else null

                val lastEntriesMap = buildMap {
                    exercises.forEach { item ->
                        val last = repository.getLastEntryBeforeDate(item.exercise.id, date)
                        if (last != null) {
                            put(item.exercise.id, last)
                        }
                    }
                }

                loggingState.update { current ->
                    current.copy(
                        selectedDate = date,
                        drafts = if (shouldReloadDrafts) savedDrafts.orEmpty() else current.drafts,
                        lastEntries = lastEntriesMap,
                        expandedExerciseIds = if (isContextSwitch) emptySet() else current.expandedExerciseIds,
                        saveStatus = if (shouldReloadDrafts) SaveStatus.IDLE else current.saveStatus
                    )
                }
            }
        }
    }

    private var lastReloadTick = 0

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        modalFlags,
        loggingState,
        combine(preferences.weightUnit, preferences.profile) { u, p -> u to p },
        statsAndHistoryFlow
    ) { data, flags, logging, (unit, profile), analytics ->
        MainUiState(
            isLoading = false,
            allSplits = data.allSplits,
            activeSplit = data.activeSplit,
            selectedDayId = data.selectedDayId,
            selectedDate = logging.selectedDate,
            weightUnit = unit,
            dayExercises = data.dayExercises,
            allExercises = data.allExercises,
            drafts = logging.drafts,
            lastEntries = logging.lastEntries,
            expandedExerciseIds = logging.expandedExerciseIds,
            isEditMode = flags.isEditMode,
            saveStatus = logging.saveStatus,
            showSplitSelector = flags.showSplitSelector || data.activeSplit == null,
            showSettings = flags.showSettings,
            showProgressSummary = flags.showProgressSummary,
            showBodyStats = flags.showBodyStats,
            showExercisePicker = flags.showExercisePicker,
            showCreateCustomExercise = flags.showCreateCustomExercise,
            customExerciseError = flags.customExerciseError,
            historyExercise = flags.historyExercise,
            historyRows = analytics.historyRows,
            progressSummaries = analytics.progressSummaries,
            profile = profile,
            bodyMeasurements = analytics.bodyMeasurements,
            sessionCount = analytics.sessionCount,
            entryCount = analytics.entryCount,
            backupMessage = flags.backupMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState()
    )

    // --- Notepad Logging & Auto-Save ---

    fun toggleExerciseExpanded(exerciseId: Long) {
        loggingState.update { current ->
            val updated = if (exerciseId in current.expandedExerciseIds) {
                current.expandedExerciseIds - exerciseId
            } else {
                current.expandedExerciseIds + exerciseId
            }
            current.copy(expandedExerciseIds = updated)
        }
    }

    fun updateWeightText(exerciseId: Long, rawValue: String) {
        if (!isValidDecimalInput(rawValue)) return
        updateDraftAndScheduleSave(exerciseId, immediate = false) { it.copy(weightText = rawValue) }
    }

    fun updateNoteText(exerciseId: Long, note: String) {
        updateDraftAndScheduleSave(exerciseId, immediate = false) { it.copy(notes = note) }
    }

    fun addSet(exerciseId: Long) {
        updateDraftAndScheduleSave(exerciseId, immediate = true) { current ->
            val prefillWeight = current.sets.lastOrNull()?.weightText?.takeIf { it.isNotBlank() }
                ?: current.weightText.takeIf { it.isNotBlank() }
                ?: uiState.value.lastEntries[exerciseId]?.weight?.takeIf { it > 0.0 }
                    ?.let { WeightFormatter.formatWeight(it) }
                .orEmpty()
            val prefillReps = current.sets.lastOrNull()?.repsText.orEmpty()
            current.copy(sets = current.sets + SetDraftUi(weightText = prefillWeight, repsText = prefillReps))
        }
        // Auto-expand if user tapped add set
        loggingState.update { it.copy(expandedExerciseIds = it.expandedExerciseIds + exerciseId) }
    }

    fun updateSetWeight(exerciseId: Long, setIndex: Int, rawValue: String) {
        if (!isValidDecimalInput(rawValue)) return
        updateDraftAndScheduleSave(exerciseId, immediate = false) { current ->
            if (setIndex !in current.sets.indices) return@updateDraftAndScheduleSave current
            val updatedSets = current.sets.toMutableList().apply {
                this[setIndex] = this[setIndex].copy(weightText = rawValue)
            }
            current.copy(sets = updatedSets)
        }
    }

    fun updateSetReps(exerciseId: Long, setIndex: Int, rawValue: String) {
        if (rawValue.isNotEmpty() && rawValue.any { !it.isDigit() }) return
        updateDraftAndScheduleSave(exerciseId, immediate = false) { current ->
            if (setIndex !in current.sets.indices) return@updateDraftAndScheduleSave current
            val updatedSets = current.sets.toMutableList().apply {
                this[setIndex] = this[setIndex].copy(repsText = rawValue)
            }
            current.copy(sets = updatedSets)
        }
    }

    fun removeSet(exerciseId: Long, setIndex: Int) {
        updateDraftAndScheduleSave(exerciseId, immediate = true) { current ->
            if (setIndex !in current.sets.indices) return@updateDraftAndScheduleSave current
            val updatedSets = current.sets.toMutableList().apply { removeAt(setIndex) }
            current.copy(sets = updatedSets)
        }
    }

    fun goToPreviousDate() {
        flushPendingSaves()
        val prev = runCatching { LocalDate.parse(selectedDateFlow.value).minusDays(1) }.getOrNull() ?: return
        selectedDateFlow.value = prev.toString()
    }

    fun goToNextDate() {
        val current = runCatching { LocalDate.parse(selectedDateFlow.value) }.getOrNull() ?: return
        val today = LocalDate.now()
        if (!current.isBefore(today)) return
        flushPendingSaves()
        selectedDateFlow.value = current.plusDays(1).toString()
    }

    fun toggleEditMode() {
        modalFlags.update { it.copy(isEditMode = !it.isEditMode) }
    }

    fun flushPendingSaves() {
        if (pendingDirtyDrafts.isEmpty()) return
        val snapshot = pendingDirtyDrafts.values.toList()
        pendingDirtyDrafts.clear()
        pendingSaveJobs.values.forEach { it.cancel() }
        pendingSaveJobs.clear()
        viewModelScope.launch {
            snapshot.forEach { persistDraft(it) }
            loggingState.update { it.copy(saveStatus = SaveStatus.SAVED) }
        }
    }

    private fun updateDraftAndScheduleSave(
        exerciseId: Long,
        immediate: Boolean,
        transform: (ExerciseDraftUi) -> ExerciseDraftUi
    ) {
        val dayId = uiState.value.selectedDay?.id ?: return
        val isoDate = selectedDateFlow.value
        val unit = preferences.weightUnit.value

        var updatedDraft = ExerciseDraftUi()
        loggingState.update { current ->
            val oldDraft = current.drafts[exerciseId] ?: ExerciseDraftUi()
            updatedDraft = transform(oldDraft)
            current.copy(
                drafts = current.drafts + (exerciseId to updatedDraft),
                saveStatus = SaveStatus.SAVING
            )
        }

        val pending = PendingSave(
            splitDayId = dayId,
            isoDate = isoDate,
            exerciseId = exerciseId,
            draft = updatedDraft,
            unit = unit
        )
        pendingSaveJobs[exerciseId]?.cancel()
        pendingDirtyDrafts[exerciseId] = pending

        pendingSaveJobs[exerciseId] = viewModelScope.launch {
            if (!immediate) {
                delay(250L)
            }
            pendingDirtyDrafts.remove(exerciseId)
            persistDraft(pending)
            pendingSaveJobs.remove(exerciseId)
            if (pendingDirtyDrafts.isEmpty()) {
                loggingState.update { it.copy(saveStatus = SaveStatus.SAVED) }
            }
        }
    }

    private suspend fun persistDraft(pending: PendingSave) {
        val parsedSets = pending.draft.sets.mapNotNull { set ->
            val w = WeightFormatter.parseWeightOrNull(set.weightText) ?: 0.0
            val r = WeightFormatter.parseRepsOrNull(set.repsText) ?: 0
            if (w > 0.0 || r > 0) SetEntry(weight = w, reps = r) else null
        }
        val explicitWeight = WeightFormatter.parseWeightOrNull(pending.draft.weightText) ?: 0.0
        val effectiveWeight = if (explicitWeight > 0.0) {
            explicitWeight
        } else {
            parsedSets.maxOfOrNull { it.weight } ?: 0.0
        }
        repository.saveEntryForDayAndDate(
            splitDayId = pending.splitDayId,
            isoDate = pending.isoDate,
            exerciseId = pending.exerciseId,
            weight = effectiveWeight,
            unit = pending.unit,
            sets = parsedSets,
            notes = pending.draft.notes
        )
    }

    private fun isValidDecimalInput(raw: String): Boolean {
        if (raw.isEmpty()) return true
        val normalized = raw.replace(',', '.')
        if (normalized.count { it == '.' } > 1) return false
        return normalized.all { it.isDigit() || it == '.' }
    }

    // --- Split & Day Management ---

    fun selectSplit(splitId: Long) {
        flushPendingSaves()
        viewModelScope.launch {
            repository.setActiveSplit(splitId)
            lastSplitIdForAutoDay = splitId
            selectedDayIdFlow.value = null
            modalFlags.update { it.copy(showSplitSelector = false, isEditMode = false) }
        }
    }

    fun createCustomSplit(name: String, days: List<SplitDayDraft>) {
        flushPendingSaves()
        viewModelScope.launch {
            val newId = repository.createCustomSplit(name, days)
            lastSplitIdForAutoDay = newId
            selectedDayIdFlow.value = null
            modalFlags.update { it.copy(showSplitSelector = false, isEditMode = false) }
        }
    }

    fun deleteCustomSplit(splitWithDays: SplitWithDays) {
        viewModelScope.launch {
            repository.deleteSplit(splitWithDays.split)
            if (uiState.value.activeSplit?.split?.id == splitWithDays.split.id) {
                selectedDayIdFlow.value = null
                lastSplitIdForAutoDay = null
            }
        }
    }

    fun openSplitSelector() {
        flushPendingSaves()
        modalFlags.update { it.copy(showSplitSelector = true) }
    }

    fun closeSplitSelector() {
        if (uiState.value.activeSplit != null) {
            modalFlags.update { it.copy(showSplitSelector = false) }
        }
    }

    fun selectDay(dayId: Long) {
        flushPendingSaves()
        selectedDayIdFlow.value = dayId
    }

    fun updateDay(day: SplitDayEntity, name: String, matchingTags: List<String>) {
        viewModelScope.launch {
            repository.updateSplitDay(day, name, matchingTags)
        }
    }

    fun addDay(name: String, matchingTags: List<String>) {
        val activeSplitId = uiState.value.activeSplit?.split?.id ?: return
        flushPendingSaves()
        viewModelScope.launch {
            val newDayId = repository.addDayToSplit(activeSplitId, name, matchingTags)
            selectedDayIdFlow.value = newDayId
        }
    }

    fun deleteDay(day: SplitDayEntity) {
        val activeSplit = uiState.value.activeSplit ?: return
        if (activeSplit.days.size <= 1) return
        flushPendingSaves()
        viewModelScope.launch {
            repository.deleteDayFromSplit(activeSplit.split.id, day.id)
            if (selectedDayIdFlow.value == day.id) {
                selectedDayIdFlow.value = null
            }
        }
    }

    fun openProgressSummary() {
        flushPendingSaves()
        modalFlags.update { it.copy(showProgressSummary = true) }
    }

    fun closeProgressSummary() {
        modalFlags.update { it.copy(showProgressSummary = false) }
    }

    fun openBodyStats() {
        modalFlags.update { it.copy(showBodyStats = true) }
    }

    fun closeBodyStats() {
        modalFlags.update { it.copy(showBodyStats = false) }
    }

    fun updateProfile(heightCm: Double?, formulaSex: String, measureUnit: String) {
        preferences.updateProfile(heightCm, formulaSex, measureUnit)
    }

    fun saveBodyMeasurement(measurement: BodyMeasurementEntity) {
        viewModelScope.launch {
            repository.saveBodyMeasurement(measurement)
        }
    }

    fun deleteBodyMeasurement(id: Long) {
        viewModelScope.launch {
            repository.deleteBodyMeasurement(id)
        }
    }

    fun openSettings() {
        flushPendingSaves()
        modalFlags.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        modalFlags.update { it.copy(showSettings = false) }
    }

    fun setWeightUnit(unit: String) {
        preferences.setWeightUnit(unit)
    }

    fun openExerciseHistory(exercise: ExerciseEntity) {
        historyExerciseIdFlow.value = exercise.id
        modalFlags.update { it.copy(historyExercise = exercise) }
    }

    fun closeExerciseHistory() {
        historyExerciseIdFlow.value = null
        modalFlags.update { it.copy(historyExercise = null) }
    }

    fun clearBackupMessage() {
        modalFlags.update { it.copy(backupMessage = null) }
    }

    fun buildJsonBackup(onReady: (json: String) -> Unit, onError: (String) -> Unit) {
        flushPendingSaves()
        viewModelScope.launch {
            runCatching { backupManager.exportJsonString() }
                .onSuccess { (json, stats) ->
                    onReady(json)
                    modalFlags.update {
                        it.copy(backupMessage = "Exported ${stats.sessions} sessions (${stats.entries} entries) to JSON.")
                    }
                }
                .onFailure { err ->
                    val msg = "JSON export failed: ${err.message ?: "unknown error"}"
                    onError(msg)
                    modalFlags.update { it.copy(backupMessage = msg) }
                }
        }
    }

    fun importJsonBackup(json: String) {
        viewModelScope.launch {
            runCatching { backupManager.importJsonString(json) }
                .onSuccess { stats ->
                    reloadTriggerFlow.update { it + 1 }
                    modalFlags.update {
                        it.copy(
                            backupMessage = "Imported ${stats.sessions} sessions (${stats.entries} entries)."
                        )
                    }
                }
                .onFailure { err ->
                    modalFlags.update {
                        it.copy(backupMessage = "Invalid JSON backup: ${err.message ?: "could not parse"}")
                    }
                }
        }
    }

    fun buildCsvBackup(onReady: (csv: String) -> Unit, onError: (String) -> Unit) {
        flushPendingSaves()
        viewModelScope.launch {
            runCatching { backupManager.exportCsvString() }
                .onSuccess { (csv, stats) ->
                    onReady(csv)
                    modalFlags.update {
                        it.copy(backupMessage = "Exported ${stats.sessions} sessions (${stats.entries} entries) to CSV.")
                    }
                }
                .onFailure { err ->
                    val msg = "CSV export failed: ${err.message ?: "unknown error"}"
                    onError(msg)
                    modalFlags.update { it.copy(backupMessage = msg) }
                }
        }
    }

    fun importCsvBackup(csv: String) {
        viewModelScope.launch {
            runCatching { backupManager.importCsvString(csv) }
                .onSuccess { stats ->
                    reloadTriggerFlow.update { it + 1 }
                    modalFlags.update {
                        it.copy(
                            backupMessage = "Imported ${stats.sessions} sessions (${stats.entries} entries) from CSV."
                        )
                    }
                }
                .onFailure { err ->
                    modalFlags.update {
                        it.copy(backupMessage = "Invalid CSV file: ${err.message ?: "could not parse"}")
                    }
                }
        }
    }

    fun showBackupError(message: String) {
        modalFlags.update { it.copy(backupMessage = message) }
    }

    fun openExercisePicker() {
        modalFlags.update { it.copy(showExercisePicker = true) }
    }

    fun closeExercisePicker() {
        modalFlags.update { it.copy(showExercisePicker = false) }
    }

    fun addExerciseToSelectedDay(exerciseId: Long) {
        val dayId = uiState.value.selectedDay?.id ?: return
        viewModelScope.launch {
            repository.addExerciseToDay(dayId, exerciseId)
        }
    }

    fun removeExerciseFromSelectedDay(exerciseId: Long) {
        val dayId = uiState.value.selectedDay?.id ?: return
        viewModelScope.launch {
            repository.removeExerciseFromDay(dayId, exerciseId)
        }
    }

    fun moveExerciseUp(index: Int) {
        val items = uiState.value.dayExercises
        if (index <= 0 || index > items.lastIndex) return
        viewModelScope.launch {
            repository.swapDayExercises(items[index], items[index - 1])
        }
    }

    fun moveExerciseDown(index: Int) {
        val items = uiState.value.dayExercises
        if (index < 0 || index >= items.lastIndex) return
        viewModelScope.launch {
            repository.swapDayExercises(items[index], items[index + 1])
        }
    }

    fun openCreateCustomExercise() {
        modalFlags.update { it.copy(showCreateCustomExercise = true, customExerciseError = null) }
    }

    fun closeCreateCustomExercise() {
        modalFlags.update { it.copy(showCreateCustomExercise = false, customExerciseError = null) }
    }

    fun clearCustomExerciseError() {
        modalFlags.update { it.copy(customExerciseError = null) }
    }

    fun createCustomExercise(
        name: String,
        primaryTag: String,
        tags: List<String>,
        equipment: String?,
        addToCurrentDay: Boolean
    ) {
        viewModelScope.launch {
            if (repository.isExerciseNameTaken(name)) {
                modalFlags.update {
                    it.copy(customExerciseError = "\"${name.trim()}\" already exists in your exercise list.")
                }
                return@launch
            }
            val newId = repository.createCustomExercise(
                name = name,
                primaryTag = primaryTag,
                tags = tags,
                equipment = equipment
            )
            if (addToCurrentDay) {
                uiState.value.selectedDay?.id?.let { dayId ->
                    repository.addExerciseToDay(dayId, newId)
                }
            }
            modalFlags.update { it.copy(showCreateCustomExercise = false, customExerciseError = null) }
        }
    }

    override fun onCleared() {
        flushPendingSaves()
        super.onCleared()
    }

    private data class CoreDataSnapshot(
        val allSplits: List<SplitWithDays>,
        val activeSplit: SplitWithDays?,
        val selectedDayId: Long?,
        val dayExercises: List<SplitDayExerciseItem>,
        val allExercises: List<ExerciseEntity>
    )

    class Factory(
        private val repository: WorkoutRepository,
        private val preferences: AppPreferences,
        private val backupManager: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkoutSetupViewModel(repository, preferences, backupManager) as T
        }
    }
}
