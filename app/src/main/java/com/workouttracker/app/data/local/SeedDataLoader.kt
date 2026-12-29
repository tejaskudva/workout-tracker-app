package com.workouttracker.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

object SeedDataLoader {
    private const val EXERCISES_ASSET = "seed_exercises.json"
    private const val SPLITS_ASSET = "seed_splits.json"

    fun seed(db: SupportSQLiteDatabase, context: Context) {
        val exercisesJson = context.assets.open(EXERCISES_ASSET).bufferedReader().use { it.readText() }
        val splitsJson = context.assets.open(SPLITS_ASSET).bufferedReader().use { it.readText() }

        val exercises = SeedJsonParser.parseExercises(exercisesJson)
        val splits = SeedJsonParser.parseSplits(splitsJson)

        db.beginTransaction()
        try {
            seedExercises(db, exercises)
            seedSplits(db, splits)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun seedExercises(db: SupportSQLiteDatabase, exercises: List<SeedExercise>) {
        exercises.forEach { exercise ->
            val values = ContentValues().apply {
                put("name", exercise.name)
                put("primary_tag", exercise.primaryTag)
                put("tags_json", JsonListCodec.encodeStringList(exercise.tags))
                if (exercise.equipment != null) {
                    put("equipment", exercise.equipment)
                } else {
                    putNull("equipment")
                }
                put("is_custom", 0)
            }
            db.insert("exercises", SQLiteDatabase.CONFLICT_IGNORE, values)
        }
    }

    private fun seedSplits(db: SupportSQLiteDatabase, splits: List<SeedSplit>) {
        splits.forEach { split ->
            val splitValues = ContentValues().apply {
                put("name", split.name)
                put("is_active", 0)
                put("is_custom", if (split.isCustom) 1 else 0)
            }
            val splitId = db.insert("splits", SQLiteDatabase.CONFLICT_ABORT, splitValues)
            split.days.forEach { day ->
                val dayValues = ContentValues().apply {
                    put("split_id", splitId)
                    put("name", day.name)
                    put("day_order", day.dayOrder)
                    put("matching_tags_json", JsonListCodec.encodeStringList(day.matchingTags))
                }
                db.insert("split_days", SQLiteDatabase.CONFLICT_ABORT, dayValues)
            }
        }
    }
}
