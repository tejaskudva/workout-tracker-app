package com.workouttracker.app.data.repository

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.dao.BodyMeasurementDao
import com.workouttracker.app.data.local.dao.ExerciseDao
import com.workouttracker.app.data.local.dao.ExerciseHistoryRow
import com.workouttracker.app.data.local.dao.RecordedExercisePointRow
import com.workouttracker.app.data.local.dao.SplitDao
import com.workouttracker.app.data.local.dao.SplitDayExerciseDao
import com.workouttracker.app.data.local.dao.SplitDayExerciseItem
import com.workouttracker.app.data.local.dao.SplitWithDays
import com.workouttracker.app.data.local.dao.WorkoutDao
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SetEntry
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.local.entity.SplitDayExerciseEntity
import com.workouttracker.app.data.local.entity.SplitEntity
import com.workouttracker.app.data.local.entity.WorkoutEntryEntity
import com.workouttracker.app.data.local.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

data class SplitDayDraft(
    val name: String,
    val matchingTags: List<String>
)

class WorkoutRepository(
    private val splitDao: SplitDao,
    private val exerciseDao: ExerciseDao,
    private val splitDayExerciseDao: SplitDayExerciseDao,
    private val workoutDao: WorkoutDao,
    private val bodyMeasurementDao: BodyMeasurementDao
) {
    fun observeSplitsWithDays(): Flow<List<SplitWithDays>> = splitDao.observeSplitsWithDays()

    fun observeActiveSplitWithDays(): Flow<SplitWithDays?> = splitDao.observeActiveSplitWithDays()

    fun observeSplitCount(): Flow<Int> = splitDao.observeSplitCount()

    fun observeSplitDayCount(): Flow<Int> = splitDao.observeSplitDayCount()

    fun observeAllExercises(): Flow<List<ExerciseEntity>> = exerciseDao.observeAllExercises()

    fun observeExerciseCount(): Flow<Int> = exerciseDao.observeExerciseCount()

    fun observeSessionCount(): Flow<Int> = workoutDao.observeSessionCount()

    fun observeEntryCount(): Flow<Int> = workoutDao.observeEntryCount()

    fun observeExercisesForDay(splitDayId: Long): Flow<List<SplitDayExerciseItem>> =
        splitDayExerciseDao.observeExercisesForDay(splitDayId)

    fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> =
        workoutDao.observeExerciseHistory(exerciseId)

    fun observeAllRecordedExercisePoints(): Flow<List<RecordedExercisePointRow>> =
        workoutDao.observeAllRecordedExercisePoints()

    fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>> =
        bodyMeasurementDao.observeAll()

    suspend fun saveBodyMeasurement(measurement: BodyMeasurementEntity): Long {
        val existing = bodyMeasurementDao.getByDate(measurement.date)
        return bodyMeasurementDao.upsert(measurement.copy(id = existing?.id ?: 0L))
    }

    suspend fun deleteBodyMeasurement(id: Long) {
        bodyMeasurementDao.deleteById(id)
    }

    suspend fun setActiveSplit(splitId: Long) {
        splitDao.setActiveSplit(splitId)
    }

    suspend fun createCustomSplit(name: String, days: List<SplitDayDraft>): Long {
        val normalizedDays = days.map { draft ->
            draft.name.trim() to JsonListCodec.encodeStringList(
                draft.matchingTags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
            )
        }
        return splitDao.createCustomSplitAndActivate(
            name = name.trim(),
            days = normalizedDays
        )
    }

    suspend fun renameSplit(split: SplitEntity, newName: String) {
        splitDao.updateSplit(split.copy(name = newName.trim()))
    }

    suspend fun deleteSplit(split: SplitEntity) {
        splitDao.deleteSplit(split)
    }

    suspend fun updateSplitDay(day: SplitDayEntity, name: String, matchingTags: List<String>) {
        val tagsJson = JsonListCodec.encodeStringList(
            matchingTags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        )
        splitDao.updateSplitDay(
            day.copy(
                name = name.trim(),
                matchingTagsJson = tagsJson
            )
        )
    }

    suspend fun addDayToSplit(splitId: Long, name: String, matchingTags: List<String>): Long {
        val nextOrder = splitDao.getNextDayOrder(splitId)
        val tagsJson = JsonListCodec.encodeStringList(
            matchingTags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        )
        return splitDao.insertSplitDay(
            SplitDayEntity(
                splitId = splitId,
                name = name.trim(),
                dayOrder = nextOrder,
                matchingTagsJson = tagsJson
            )
        )
    }

    suspend fun deleteDayFromSplit(splitId: Long, dayId: Long) {
        splitDao.deleteDayAndReindex(splitId, dayId)
    }

    suspend fun addExerciseToDay(splitDayId: Long, exerciseId: Long) {
        val nextOrder = splitDayExerciseDao.getNextSortOrder(splitDayId)
        splitDayExerciseDao.insert(
            SplitDayExerciseEntity(
                splitDayId = splitDayId,
                exerciseId = exerciseId,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun removeExerciseFromDay(splitDayId: Long, exerciseId: Long) {
        splitDayExerciseDao.removeExerciseFromDay(splitDayId, exerciseId)
    }

    suspend fun swapDayExercises(
        first: SplitDayExerciseItem,
        second: SplitDayExerciseItem
    ) {
        val firstOrder = first.sortOrder
        val secondOrder = if (second.sortOrder == firstOrder) firstOrder + 1 else second.sortOrder
        splitDayExerciseDao.swapSortOrders(
            firstLinkId = first.linkId,
            firstOrder = firstOrder,
            secondLinkId = second.linkId,
            secondOrder = secondOrder
        )
    }

    suspend fun isExerciseNameTaken(name: String): Boolean =
        exerciseDao.getByNameIgnoreCase(name.trim()) != null

    suspend fun createCustomExercise(
        name: String,
        primaryTag: String,
        tags: List<String>,
        equipment: String?
    ): Long {
        val normalizedPrimary = primaryTag.trim().lowercase()
        val combinedTags = (listOf(normalizedPrimary) + tags.map { it.trim().lowercase() })
            .filter { it.isNotEmpty() }
            .distinct()
        return exerciseDao.insert(
            ExerciseEntity(
                name = name.trim(),
                primaryTag = normalizedPrimary,
                tagsJson = JsonListCodec.encodeStringList(combinedTags),
                equipment = equipment?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
                isCustom = true
            )
        )
    }

    suspend fun getSessionForDayAndDate(splitDayId: Long, isoDate: String): WorkoutSessionEntity? =
        workoutDao.getSessionForDayAndDate(splitDayId, isoDate)

    suspend fun getEntriesForSession(sessionId: Long): List<WorkoutEntryEntity> =
        workoutDao.getEntriesForSession(sessionId)

    suspend fun getMostRecentSessionForSplit(splitId: Long): WorkoutSessionEntity? =
        workoutDao.getMostRecentSessionForSplit(splitId)

    suspend fun getOrCreateSession(splitDayId: Long, isoDate: String): WorkoutSessionEntity {
        val existing = workoutDao.getSessionForDayAndDate(splitDayId, isoDate)
        if (existing != null) return existing
        val id = workoutDao.insertSession(
            WorkoutSessionEntity(
                splitDayId = splitDayId,
                date = isoDate
            )
        )
        return WorkoutSessionEntity(id = id, splitDayId = splitDayId, date = isoDate)
    }

    suspend fun getLastEntryBeforeDate(exerciseId: Long, beforeIsoDate: String): ExerciseHistoryRow? =
        workoutDao.getLastEntryBeforeDate(exerciseId, beforeIsoDate)

    suspend fun deleteWorkoutEntry(splitDayId: Long, isoDate: String, exerciseId: Long) {
        val session = workoutDao.getSessionForDayAndDate(splitDayId, isoDate) ?: return
        workoutDao.deleteEntry(session.id, exerciseId)
    }

    suspend fun saveWorkoutEntry(
        sessionId: Long,
        exerciseId: Long,
        weight: Double,
        unit: String,
        sets: List<SetEntry>? = null,
        notes: String? = null
    ): Long {
        val existing = workoutDao.getEntry(sessionId, exerciseId)
        val entry = WorkoutEntryEntity(
            id = existing?.id ?: 0L,
            sessionId = sessionId,
            exerciseId = exerciseId,
            weight = weight,
            unit = unit,
            setsJson = sets?.takeIf { it.isNotEmpty() }?.let { JsonListCodec.encodeSets(it) },
            notes = notes?.takeIf { it.isNotBlank() }
        )
        return workoutDao.upsertEntry(entry)
    }

    suspend fun saveEntryForDayAndDate(
        splitDayId: Long,
        isoDate: String,
        exerciseId: Long,
        weight: Double,
        unit: String,
        sets: List<SetEntry>,
        notes: String?
    ) {
        val trimmedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val hasMeaningfulData = weight > 0.0 || sets.isNotEmpty() || trimmedNotes != null
        if (!hasMeaningfulData) {
            deleteWorkoutEntry(splitDayId, isoDate, exerciseId)
            return
        }
        val session = getOrCreateSession(splitDayId, isoDate)
        saveWorkoutEntry(
            sessionId = session.id,
            exerciseId = exerciseId,
            weight = weight,
            unit = unit,
            sets = sets,
            notes = trimmedNotes
        )
    }
}
