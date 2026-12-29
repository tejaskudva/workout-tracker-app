package com.workouttracker.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exercises",
    indices = [Index(value = ["name"], unique = true)]
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "primary_tag")
    val primaryTag: String,
    @ColumnInfo(name = "tags_json")
    val tagsJson: String,
    val equipment: String? = null,
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean = false
)
