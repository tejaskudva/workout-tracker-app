package com.workouttracker.app

import android.app.Application
import com.workouttracker.app.data.backup.BackupManager
import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.data.local.WorkoutDatabase
import com.workouttracker.app.data.repository.WorkoutRepository

class WorkoutTrackerApp : Application() {
    val database: WorkoutDatabase by lazy { WorkoutDatabase.getInstance(this) }

    val preferences: AppPreferences by lazy { AppPreferences(this) }

    val repository: WorkoutRepository by lazy {
        WorkoutRepository(
            splitDao = database.splitDao(),
            exerciseDao = database.exerciseDao(),
            splitDayExerciseDao = database.splitDayExerciseDao(),
            workoutDao = database.workoutDao(),
            bodyMeasurementDao = database.bodyMeasurementDao()
        )
    }

    val backupManager: BackupManager by lazy {
        BackupManager(
            database = database,
            preferences = preferences
        )
    }
}
