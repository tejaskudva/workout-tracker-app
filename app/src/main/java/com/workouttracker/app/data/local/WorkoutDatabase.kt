package com.workouttracker.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.workouttracker.app.data.local.dao.ExerciseDao
import com.workouttracker.app.data.local.dao.SplitDao
import com.workouttracker.app.data.local.dao.SplitDayExerciseDao
import com.workouttracker.app.data.local.dao.WorkoutDao
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.data.local.entity.SplitDayExerciseEntity
import com.workouttracker.app.data.local.entity.SplitEntity
import com.workouttracker.app.data.local.entity.WorkoutEntryEntity
import com.workouttracker.app.data.local.entity.WorkoutSessionEntity

@Database(
    entities = [
        SplitEntity::class,
        SplitDayEntity::class,
        ExerciseEntity::class,
        SplitDayExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutEntryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class WorkoutDatabase : RoomDatabase() {
    abstract fun splitDao(): SplitDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun splitDayExerciseDao(): SplitDayExerciseDao
    abstract fun workoutDao(): WorkoutDao

    companion object {
        private const val DATABASE_NAME = "workout_tracker.db"

        @Volatile
        private var INSTANCE: WorkoutDatabase? = null

        fun getInstance(context: Context): WorkoutDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): WorkoutDatabase {
            return Room.databaseBuilder(
                appContext,
                WorkoutDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            SeedDataLoader.seed(db, appContext)
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys = ON;")
                        }
                    }
                )
                .build()
        }
    }
}
