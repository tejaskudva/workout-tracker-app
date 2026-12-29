package com.workouttracker.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SplitDayExerciseEntity
import kotlinx.coroutines.flow.Flow

data class SplitDayExerciseItem(
    @ColumnInfo(name = "link_id")
    val linkId: Long,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @Embedded
    val exercise: ExerciseEntity
)

@Dao
interface SplitDayExerciseDao {
    @Query(
        """
        SELECT sde.id AS link_id, sde.sort_order, e.*
        FROM split_day_exercises sde
        INNER JOIN exercises e ON e.id = sde.exercise_id
        WHERE sde.split_day_id = :splitDayId
        ORDER BY sde.sort_order ASC, e.name ASC
        """
    )
    fun observeExercisesForDay(splitDayId: Long): Flow<List<SplitDayExerciseItem>>

    @Query("SELECT exercise_id FROM split_day_exercises WHERE split_day_id = :splitDayId")
    fun observeExerciseIdsForDay(splitDayId: Long): Flow<List<Long>>

    @Query("SELECT * FROM split_day_exercises ORDER BY split_day_id ASC, sort_order ASC")
    suspend fun getAllLinks(): List<SplitDayExerciseEntity>

    @Query("DELETE FROM split_day_exercises WHERE split_day_id = :splitDayId")
    suspend fun deleteLinksForDay(splitDayId: Long)

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM split_day_exercises WHERE split_day_id = :splitDayId")
    suspend fun getNextSortOrder(splitDayId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(crossRef: SplitDayExerciseEntity): Long

    @Query("DELETE FROM split_day_exercises WHERE split_day_id = :splitDayId AND exercise_id = :exerciseId")
    suspend fun removeExerciseFromDay(splitDayId: Long, exerciseId: Long)

    @Query("UPDATE split_day_exercises SET sort_order = :sortOrder WHERE id = :linkId")
    suspend fun updateSortOrder(linkId: Long, sortOrder: Int)

    @Transaction
    suspend fun swapSortOrders(
        firstLinkId: Long,
        firstOrder: Int,
        secondLinkId: Long,
        secondOrder: Int
    ) {
        updateSortOrder(firstLinkId, secondOrder)
        updateSortOrder(secondLinkId, firstOrder)
    }
}
