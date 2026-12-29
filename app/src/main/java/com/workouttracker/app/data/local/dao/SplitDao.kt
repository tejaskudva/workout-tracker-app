package com.workouttracker.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.local.entity.SplitEntity
import kotlinx.coroutines.flow.Flow

data class SplitWithDays(
    @Embedded val split: SplitEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "split_id"
    )
    val days: List<SplitDayEntity>
)

@Dao
interface SplitDao {
    @Transaction
    @Query("SELECT * FROM splits ORDER BY is_custom ASC, id ASC")
    fun observeSplitsWithDays(): Flow<List<SplitWithDays>>

    @Transaction
    @Query("SELECT * FROM splits WHERE is_active = 1 LIMIT 1")
    fun observeActiveSplitWithDays(): Flow<SplitWithDays?>

    @Query("SELECT * FROM splits ORDER BY is_custom ASC, id ASC")
    fun observeAllSplits(): Flow<List<SplitEntity>>

    @Query("SELECT * FROM splits ORDER BY id ASC")
    suspend fun getAllSplits(): List<SplitEntity>

    @Query("SELECT * FROM splits WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getSplitByNameIgnoreCase(name: String): SplitEntity?

    @Query("SELECT * FROM split_days ORDER BY split_id ASC, day_order ASC")
    suspend fun getAllSplitDays(): List<SplitDayEntity>

    @Query("SELECT * FROM split_days WHERE split_id = :splitId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getSplitDayByNameIgnoreCase(splitId: Long, name: String): SplitDayEntity?

    @Query("SELECT COUNT(*) FROM splits")
    fun observeSplitCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM split_days")
    fun observeSplitDayCount(): Flow<Int>

    @Query("SELECT * FROM split_days WHERE split_id = :splitId ORDER BY day_order ASC")
    fun observeDaysForSplit(splitId: Long): Flow<List<SplitDayEntity>>

    @Query("SELECT * FROM split_days WHERE id = :dayId LIMIT 1")
    suspend fun getSplitDayById(dayId: Long): SplitDayEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSplit(split: SplitEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSplitDay(day: SplitDayEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSplitDays(days: List<SplitDayEntity>): List<Long>

    @Query("SELECT COALESCE(MAX(day_order), -1) + 1 FROM split_days WHERE split_id = :splitId")
    suspend fun getNextDayOrder(splitId: Long): Int

    @Query("DELETE FROM split_days WHERE id = :dayId")
    suspend fun deleteSplitDayById(dayId: Long)

    @Query("SELECT * FROM split_days WHERE split_id = :splitId ORDER BY day_order ASC, id ASC")
    suspend fun getDaysForSplit(splitId: Long): List<SplitDayEntity>

    @Update
    suspend fun updateSplit(split: SplitEntity)

    @Update
    suspend fun updateSplitDay(day: SplitDayEntity)

    @Delete
    suspend fun deleteSplit(split: SplitEntity)

    @Query("UPDATE splits SET is_active = 0 WHERE is_active = 1")
    suspend fun clearActiveSplit()

    @Query("UPDATE splits SET is_active = 1 WHERE id = :splitId")
    suspend fun markSplitActive(splitId: Long)

    @Transaction
    suspend fun setActiveSplit(splitId: Long) {
        clearActiveSplit()
        markSplitActive(splitId)
    }

    @Transaction
    suspend fun createCustomSplitAndActivate(
        name: String,
        days: List<Pair<String, String>>
    ): Long {
        clearActiveSplit()
        val splitId = insertSplit(
            SplitEntity(
                name = name,
                isActive = true,
                isCustom = true
            )
        )
        val dayEntities = days.mapIndexed { index, (dayName, matchingTagsJson) ->
            SplitDayEntity(
                splitId = splitId,
                name = dayName,
                dayOrder = index,
                matchingTagsJson = matchingTagsJson
            )
        }
        insertSplitDays(dayEntities)
        return splitId
    }

    @Transaction
    suspend fun deleteDayAndReindex(splitId: Long, dayId: Long) {
        deleteSplitDayById(dayId)
        val remaining = getDaysForSplit(splitId)
        remaining.forEachIndexed { index, day ->
            if (day.dayOrder != index) {
                updateSplitDay(day.copy(dayOrder = index))
            }
        }
    }
}
