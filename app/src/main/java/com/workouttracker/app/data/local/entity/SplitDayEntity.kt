package com.workouttracker.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "split_days",
    foreignKeys = [
        ForeignKey(
            entity = SplitEntity::class,
            parentColumns = ["id"],
            childColumns = ["split_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["split_id"])]
)
data class SplitDayEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "split_id")
    val splitId: Long,
    val name: String,
    @ColumnInfo(name = "day_order")
    val dayOrder: Int,
    @ColumnInfo(name = "matching_tags_json")
    val matchingTagsJson: String
)
