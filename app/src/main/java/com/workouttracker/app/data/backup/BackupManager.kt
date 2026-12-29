package com.workouttracker.app.data.backup

import androidx.room.withTransaction
import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.WorkoutDatabase
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.local.entity.SplitDayExerciseEntity
import com.workouttracker.app.data.local.entity.SplitEntity
import com.workouttracker.app.data.local.entity.WorkoutEntryEntity
import com.workouttracker.app.data.local.entity.WorkoutSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

data class BackupStats(
    val sessions: Int,
    val entries: Int,
    val customExercises: Int = 0
)

class BackupManager(
    private val database: WorkoutDatabase,
    private val preferences: AppPreferences
) {
    private val splitDao = database.splitDao()
    private val exerciseDao = database.exerciseDao()
    private val linkDao = database.splitDayExerciseDao()
    private val workoutDao = database.workoutDao()
    private val bodyMeasurementDao = database.bodyMeasurementDao()

    suspend fun exportJsonString(): Pair<String, BackupStats> = withContext(Dispatchers.IO) {
        val exercises = exerciseDao.getAllExercises()
        val splits = splitDao.getAllSplits()
        val splitDays = splitDao.getAllSplitDays()
        val links = linkDao.getAllLinks()
        val sessions = workoutDao.getAllSessions()
        val entries = workoutDao.getAllEntries()

        val exerciseById = exercises.associateBy { it.id }
        val splitById = splits.associateBy { it.id }
        val dayById = splitDays.associateBy { it.id }
        val daysBySplitId = splitDays.groupBy { it.splitId }
        val linksByDayId = links.groupBy { it.splitDayId }
        val entriesBySessionId = entries.groupBy { it.sessionId }

        val backupExercises = exercises.map { ex ->
            BackupExercise(
                name = ex.name,
                primaryTag = ex.primaryTag,
                tags = JsonListCodec.decodeStringList(ex.tagsJson),
                equipment = ex.equipment,
                isCustom = ex.isCustom
            )
        }

        val backupSplits = splits.map { split ->
            val days = daysBySplitId[split.id].orEmpty().sortedBy { it.dayOrder }.map { day ->
                val exNames = linksByDayId[day.id].orEmpty()
                    .sortedBy { it.sortOrder }
                    .mapNotNull { exerciseById[it.exerciseId]?.name }
                BackupSplitDay(
                    name = day.name,
                    dayOrder = day.dayOrder,
                    matchingTags = JsonListCodec.decodeStringList(day.matchingTagsJson),
                    exerciseNames = exNames
                )
            }
            BackupSplit(
                name = split.name,
                isActive = split.isActive,
                isCustom = split.isCustom,
                days = days
            )
        }

        val backupSessions = sessions.mapNotNull { session ->
            val day = dayById[session.splitDayId] ?: return@mapNotNull null
            val split = splitById[day.splitId] ?: return@mapNotNull null
            val sessionEntries = entriesBySessionId[session.id].orEmpty().mapNotNull { entry ->
                val exercise = exerciseById[entry.exerciseId] ?: return@mapNotNull null
                BackupWorkoutEntry(
                    exerciseName = exercise.name,
                    weight = entry.weight,
                    unit = entry.unit,
                    sets = JsonListCodec.decodeSets(entry.setsJson),
                    notes = entry.notes
                )
            }
            BackupWorkoutSession(
                splitName = split.name,
                dayName = day.name,
                date = session.date,
                notes = session.notes,
                entries = sessionEntries
            )
        }

        val currentProfile = preferences.profile.value
        val measurements = bodyMeasurementDao.getAllAscending().map { m ->
            BackupBodyMeasurement(
                date = m.date,
                weight = m.weight,
                weightUnit = m.weightUnit,
                neckCm = m.neckCm,
                chestCm = m.chestCm,
                waistCm = m.waistCm,
                hipsCm = m.hipsCm,
                leftArmCm = m.leftArmCm,
                rightArmCm = m.rightArmCm,
                forearmCm = m.forearmCm,
                thighCm = m.thighCm,
                calfCm = m.calfCm,
                notes = m.notes
            )
        }

        val payload = BackupPayload(
            exportedAt = LocalDateTime.now().toString(),
            weightUnit = preferences.weightUnit.value,
            exercises = backupExercises,
            splits = backupSplits,
            sessions = backupSessions,
            profile = BackupProfile(
                heightCm = currentProfile.heightCm,
                formulaSex = currentProfile.formulaSex,
                measureUnit = currentProfile.measureUnit
            ),
            bodyMeasurements = measurements
        )

        val stats = BackupStats(
            sessions = backupSessions.size,
            entries = backupSessions.sumOf { it.entries.size },
            customExercises = backupExercises.count { it.isCustom }
        )
        BackupCodec.encodeJson(payload) to stats
    }

    suspend fun importJsonString(json: String): BackupStats = withContext(Dispatchers.IO) {
        val payload = BackupCodec.decodeJson(json)
        var importedCustomExercises = 0
        var importedSessions = 0
        var importedEntries = 0

        database.withTransaction {
            // 1. Upsert/match exercises by case-insensitive name.
            val exerciseIdsByName = exerciseDao.getAllExercises()
                .associate { it.name.lowercase() to it.id }
                .toMutableMap()

            payload.exercises.forEach { ex ->
                val key = ex.name.lowercase()
                if (key !in exerciseIdsByName) {
                    val tags = (listOf(ex.primaryTag) + ex.tags).distinct()
                    val id = exerciseDao.insert(
                        ExerciseEntity(
                            name = ex.name,
                            primaryTag = ex.primaryTag,
                            tagsJson = JsonListCodec.encodeStringList(tags),
                            equipment = ex.equipment,
                            isCustom = ex.isCustom
                        )
                    )
                    exerciseIdsByName[key] = id
                    if (ex.isCustom) importedCustomExercises++
                }
            }

            // 2. Match/create splits, days, and day-exercise links.
            var activeSplitIdToSet: Long? = null
            val dayIdLookup = mutableMapOf<Pair<String, String>, Long>()

            payload.splits.forEach { splitDraft ->
                val existingSplit = splitDao.getSplitByNameIgnoreCase(splitDraft.name)
                val splitId = existingSplit?.id ?: splitDao.insertSplit(
                    SplitEntity(
                        name = splitDraft.name,
                        isActive = false,
                        isCustom = splitDraft.isCustom
                    )
                )
                if (splitDraft.isActive) {
                    activeSplitIdToSet = splitId
                }

                splitDraft.days.sortedBy { it.dayOrder }.forEach { dayDraft ->
                    val existingDay = splitDao.getSplitDayByNameIgnoreCase(splitId, dayDraft.name)
                    val tagsJson = JsonListCodec.encodeStringList(dayDraft.matchingTags)
                    val dayId = if (existingDay != null) {
                        splitDao.updateSplitDay(
                            existingDay.copy(
                                dayOrder = dayDraft.dayOrder,
                                matchingTagsJson = tagsJson
                            )
                        )
                        existingDay.id
                    } else {
                        splitDao.insertSplitDay(
                            SplitDayEntity(
                                splitId = splitId,
                                name = dayDraft.name,
                                dayOrder = dayDraft.dayOrder,
                                matchingTagsJson = tagsJson
                            )
                        )
                    }
                    dayIdLookup[splitDraft.name.lowercase() to dayDraft.name.lowercase()] = dayId

                    if (dayDraft.exerciseNames.isNotEmpty()) {
                        linkDao.deleteLinksForDay(dayId)
                        dayDraft.exerciseNames.forEachIndexed { order, exName ->
                            val exId = exerciseIdsByName[exName.lowercase()] ?: return@forEachIndexed
                            linkDao.insert(
                                SplitDayExerciseEntity(
                                    splitDayId = dayId,
                                    exerciseId = exId,
                                    sortOrder = order
                                )
                            )
                        }
                    }
                }
            }

            if (activeSplitIdToSet != null) {
                splitDao.setActiveSplit(activeSplitIdToSet)
            }

            // 3. Restore workout sessions & entries cleanly without duplicating identical (day, date, exercise).
            payload.sessions.forEach { sessionDraft ->
                val dayId = dayIdLookup[sessionDraft.splitName.lowercase() to sessionDraft.dayName.lowercase()]
                    ?: ensureSplitAndDay(sessionDraft.splitName, sessionDraft.dayName).also {
                        dayIdLookup[sessionDraft.splitName.lowercase() to sessionDraft.dayName.lowercase()] = it
                    }

                val existingSession = workoutDao.getSessionForDayAndDate(dayId, sessionDraft.date)
                val sessionId = existingSession?.id ?: workoutDao.insertSession(
                    WorkoutSessionEntity(
                        splitDayId = dayId,
                        date = sessionDraft.date,
                        notes = sessionDraft.notes
                    )
                )
                importedSessions++

                sessionDraft.entries.forEach { entryDraft ->
                    val exKey = entryDraft.exerciseName.lowercase()
                    val exId = exerciseIdsByName[exKey] ?: exerciseDao.insert(
                        ExerciseEntity(
                            name = entryDraft.exerciseName,
                            primaryTag = "core",
                            tagsJson = JsonListCodec.encodeStringList(listOf("core")),
                            isCustom = true
                        )
                    ).also {
                        exerciseIdsByName[exKey] = it
                        importedCustomExercises++
                    }

                    val existingEntry = workoutDao.getEntry(sessionId, exId)
                    workoutDao.upsertEntry(
                        WorkoutEntryEntity(
                            id = existingEntry?.id ?: 0L,
                            sessionId = sessionId,
                            exerciseId = exId,
                            weight = entryDraft.weight,
                            unit = entryDraft.unit,
                            setsJson = entryDraft.sets.takeIf { it.isNotEmpty() }?.let { JsonListCodec.encodeSets(it) },
                            notes = entryDraft.notes
                        )
                    )
                    importedEntries++
                }
            }

            // 4. Restore body measurements (v2 backups; empty list on v1 backups).
            payload.bodyMeasurements.forEach { m ->
                val existing = bodyMeasurementDao.getByDate(m.date)
                bodyMeasurementDao.upsert(
                    BodyMeasurementEntity(
                        id = existing?.id ?: 0L,
                        date = m.date,
                        weight = m.weight,
                        weightUnit = m.weightUnit,
                        neckCm = m.neckCm,
                        chestCm = m.chestCm,
                        waistCm = m.waistCm,
                        hipsCm = m.hipsCm,
                        leftArmCm = m.leftArmCm,
                        rightArmCm = m.rightArmCm,
                        forearmCm = m.forearmCm,
                        thighCm = m.thighCm,
                        calfCm = m.calfCm,
                        notes = m.notes
                    )
                )
            }
        }

        preferences.setWeightUnit(payload.weightUnit)
        payload.profile?.let { prof ->
            preferences.updateProfile(
                heightCm = prof.heightCm,
                formulaSex = prof.formulaSex,
                measureUnit = prof.measureUnit
            )
        }
        BackupStats(
            sessions = importedSessions,
            entries = importedEntries,
            customExercises = importedCustomExercises
        )
    }

    suspend fun exportCsvString(): Pair<String, BackupStats> = withContext(Dispatchers.IO) {
        val exercises = exerciseDao.getAllExercises().associateBy { it.id }
        val splits = splitDao.getAllSplits().associateBy { it.id }
        val days = splitDao.getAllSplitDays().associateBy { it.id }
        val sessions = workoutDao.getAllSessions()
        val entriesBySession = workoutDao.getAllEntries().groupBy { it.sessionId }

        val rows = mutableListOf<CsvWorkoutRow>()
        val exportedSessionIds = mutableSetOf<Long>()

        sessions.forEach { session ->
            val day = days[session.splitDayId] ?: return@forEach
            val split = splits[day.splitId] ?: return@forEach
            val sessionEntries = entriesBySession[session.id].orEmpty()
            sessionEntries.forEach { entry ->
                val exercise = exercises[entry.exerciseId] ?: return@forEach
                exportedSessionIds.add(session.id)
                rows.add(
                    CsvWorkoutRow(
                        date = session.date,
                        splitName = split.name,
                        dayName = day.name,
                        exerciseName = exercise.name,
                        primaryTag = exercise.primaryTag,
                        weight = entry.weight,
                        unit = entry.unit,
                        sets = JsonListCodec.decodeSets(entry.setsJson),
                        notes = entry.notes
                    )
                )
            }
        }

        BackupCodec.encodeCsv(rows) to BackupStats(
            sessions = exportedSessionIds.size,
            entries = rows.size
        )
    }

    suspend fun importCsvString(csv: String): BackupStats = withContext(Dispatchers.IO) {
        val rows = BackupCodec.decodeCsv(csv)
        val touchedSessionIds = mutableSetOf<Long>()
        var importedEntries = 0
        var importedCustomExercises = 0

        database.withTransaction {
            val exerciseIdsByName = exerciseDao.getAllExercises()
                .associate { it.name.lowercase() to it.id }
                .toMutableMap()
            val dayIdLookup = mutableMapOf<Pair<String, String>, Long>()

            rows.forEach { row ->
                val exKey = row.exerciseName.lowercase()
                val exId = exerciseIdsByName[exKey] ?: exerciseDao.insert(
                    ExerciseEntity(
                        name = row.exerciseName,
                        primaryTag = row.primaryTag,
                        tagsJson = JsonListCodec.encodeStringList(listOf(row.primaryTag)),
                        isCustom = true
                    )
                ).also {
                    exerciseIdsByName[exKey] = it
                    importedCustomExercises++
                }

                val dayKey = row.splitName.lowercase() to row.dayName.lowercase()
                val dayId = dayIdLookup[dayKey] ?: ensureSplitAndDay(row.splitName, row.dayName).also {
                    dayIdLookup[dayKey] = it
                }

                val existingSession = workoutDao.getSessionForDayAndDate(dayId, row.date)
                val sessionId = existingSession?.id ?: workoutDao.insertSession(
                    WorkoutSessionEntity(
                        splitDayId = dayId,
                        date = row.date
                    )
                )
                touchedSessionIds.add(sessionId)

                val existingEntry = workoutDao.getEntry(sessionId, exId)
                workoutDao.upsertEntry(
                    WorkoutEntryEntity(
                        id = existingEntry?.id ?: 0L,
                        sessionId = sessionId,
                        exerciseId = exId,
                        weight = row.weight,
                        unit = row.unit,
                        setsJson = row.sets.takeIf { it.isNotEmpty() }?.let { JsonListCodec.encodeSets(it) },
                        notes = row.notes
                    )
                )
                importedEntries++
            }
        }

        BackupStats(
            sessions = touchedSessionIds.size,
            entries = importedEntries,
            customExercises = importedCustomExercises
        )
    }

    private suspend fun ensureSplitAndDay(splitName: String, dayName: String): Long {
        val existingSplit = splitDao.getSplitByNameIgnoreCase(splitName)
        val splitId = existingSplit?.id ?: splitDao.insertSplit(
            SplitEntity(name = splitName, isActive = false, isCustom = true)
        )
        val existingDay = splitDao.getSplitDayByNameIgnoreCase(splitId, dayName)
        return existingDay?.id ?: splitDao.insertSplitDay(
            SplitDayEntity(
                splitId = splitId,
                name = dayName,
                dayOrder = splitDao.getNextDayOrder(splitId),
                matchingTagsJson = JsonListCodec.encodeStringList(emptyList())
            )
        )
    }
}
