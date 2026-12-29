package com.workouttracker.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "body_measurements",
    indices = [Index(value = ["date"], unique = true)]
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO date formatted as YYYY-MM-DD. */
    val date: String,
    val weight: Double? = null,
    @ColumnInfo(name = "weight_unit")
    val weightUnit: String = "kg",
    @ColumnInfo(name = "neck_cm")
    val neckCm: Double? = null,
    @ColumnInfo(name = "chest_cm")
    val chestCm: Double? = null,
    @ColumnInfo(name = "waist_cm")
    val waistCm: Double? = null,
    @ColumnInfo(name = "hips_cm")
    val hipsCm: Double? = null,
    @ColumnInfo(name = "left_arm_cm")
    val leftArmCm: Double? = null,
    @ColumnInfo(name = "right_arm_cm")
    val rightArmCm: Double? = null,
    @ColumnInfo(name = "forearm_cm")
    val forearmCm: Double? = null,
    @ColumnInfo(name = "thigh_cm")
    val thighCm: Double? = null,
    @ColumnInfo(name = "calf_cm")
    val calfCm: Double? = null,
    val notes: String? = null
)
