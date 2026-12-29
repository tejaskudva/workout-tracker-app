package com.workouttracker.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.workouttracker.app.data.local.dao.BodyMeasurementDao
import com.workouttracker.app.data.local.dao.ExerciseDao
import com.workouttracker.app.data.local.dao.SplitDao
import com.workouttracker.app.data.local.dao.SplitDayExerciseDao
import com.workouttracker.app.data.local.dao.WorkoutDao
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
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
        WorkoutEntryEntity::class,
        BodyMeasurementEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class WorkoutDatabase : RoomDatabase() {
    abstract fun splitDao(): SplitDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun splitDayExerciseDao(): SplitDayExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao

    companion object {
        private const val DATABASE_NAME = "workout_tracker.db"

        /**
         * Non-destructive migration from v1 to v2: preserves all existing splits,
         * exercises, sessions, and workout entries while adding body_measurements.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `body_measurements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `weight` REAL,
                        `weight_unit` TEXT NOT NULL,
                        `neck_cm` REAL,
                        `chest_cm` REAL,
                        `waist_cm` REAL,
                        `hips_cm` REAL,
                        `left_arm_cm` REAL,
                        `right_arm_cm` REAL,
                        `forearm_cm` REAL,
                        `thigh_cm` REAL,
                        `calf_cm` REAL,
                        `notes` TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_body_measurements_date` ON `body_measurements` (`date`)"
                )
            }
        }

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
                .addMigrations(MIGRATION_1_2)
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
