package com.workouttracker.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.workouttracker.app.data.local.entity.WorkoutEntryEntity
import com.workouttracker.app.data.local.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

data class ExerciseHistoryRow(
    @ColumnInfo(name = "entry_id")
    val entryId: Long,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    val date: String,
    val weight: Double,
    val unit: String,
    @ColumnInfo(name = "sets_json")
    val setsJson: String?,
    val notes: String?
)

data class RecordedExercisePointRow(
    @ColumnInfo(name = "entry_id")
    val entryId: Long,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "exercise_name")
    val exerciseName: String,
    @ColumnInfo(name = "primary_tag")
    val primaryTag: String,
    val equipment: String?,
    val date: String,
    val weight: Double,
    val unit: String,
    @ColumnInfo(name = "sets_json")
    val setsJson: String?,
    val notes: String?
)

@Dao
interface WorkoutDao {
    @Query("SELECT COUNT(*) FROM workout_sessions")
    fun observeSessionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM workout_entries")
    fun observeEntryCount(): Flow<Int>

    @Query("SELECT * FROM workout_sessions ORDER BY date ASC, id ASC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_entries ORDER BY session_id ASC, id ASC")
    suspend fun getAllEntries(): List<WorkoutEntryEntity>

    @Query("SELECT * FROM workout_sessions WHERE split_day_id = :splitDayId AND date = :date LIMIT 1")
    suspend fun getSessionForDayAndDate(splitDayId: Long, date: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_entries WHERE session_id = :sessionId")
    suspend fun getEntriesForSession(sessionId: Long): List<WorkoutEntryEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sessions ws
        INNER JOIN split_days sd ON sd.id = ws.split_day_id
        WHERE sd.split_id = :splitId
        ORDER BY ws.date DESC, ws.id DESC
        LIMIT 1
        """
    )
    suspend fun getMostRecentSessionForSplit(splitId: Long): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE split_day_id = :splitDayId ORDER BY date DESC, id DESC")
    fun observeSessionsForDay(splitDayId: Long): Flow<List<WorkoutSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("SELECT * FROM workout_entries WHERE session_id = :sessionId")
    fun observeEntriesForSession(sessionId: Long): Flow<List<WorkoutEntryEntity>>

    @Query("SELECT * FROM workout_entries WHERE session_id = :sessionId AND exercise_id = :exerciseId LIMIT 1")
    suspend fun getEntry(sessionId: Long, exerciseId: Long): WorkoutEntryEntity?

    @Query(
        """
        SELECT we.id AS entry_id, e.id AS exercise_id, e.name AS exercise_name,
               e.primary_tag, e.equipment, ws.date, we.weight, we.unit, we.sets_json, we.notes
        FROM workout_entries we
        INNER JOIN workout_sessions ws ON ws.id = we.session_id
        INNER JOIN exercises e ON e.id = we.exercise_id
        ORDER BY ws.date ASC, we.id ASC
        """
    )
    fun observeAllRecordedExercisePoints(): Flow<List<RecordedExercisePointRow>>

    @Query(
        """
        SELECT we.id AS entry_id, ws.id AS session_id, ws.date, we.weight, we.unit, we.sets_json, we.notes
        FROM workout_entries we
        INNER JOIN workout_sessions ws ON ws.id = we.session_id
        WHERE we.exercise_id = :exerciseId
        ORDER BY ws.date DESC, we.id DESC
        """
    )
    fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>>

    @Query(
        """
        SELECT we.id AS entry_id, ws.id AS session_id, ws.date, we.weight, we.unit, we.sets_json, we.notes
        FROM workout_entries we
        INNER JOIN workout_sessions ws ON ws.id = we.session_id
        WHERE we.exercise_id = :exerciseId AND ws.date < :beforeDate
        ORDER BY ws.date DESC, we.id DESC
        LIMIT 1
        """
    )
    suspend fun getLastEntryBeforeDate(exerciseId: Long, beforeDate: String): ExerciseHistoryRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: WorkoutEntryEntity): Long

    @Query("DELETE FROM workout_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM workout_entries WHERE session_id = :sessionId AND exercise_id = :exerciseId")
    suspend fun deleteEntry(sessionId: Long, exerciseId: Long)
}
