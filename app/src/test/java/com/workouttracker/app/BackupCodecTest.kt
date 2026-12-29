package com.workouttracker.app

import com.workouttracker.app.data.backup.BackupBodyMeasurement
import com.workouttracker.app.data.backup.BackupCodec
import com.workouttracker.app.data.backup.BackupExercise
import com.workouttracker.app.data.backup.BackupPayload
import com.workouttracker.app.data.backup.BackupProfile
import com.workouttracker.app.data.backup.BackupSplit
import com.workouttracker.app.data.backup.BackupSplitDay
import com.workouttracker.app.data.backup.BackupWorkoutEntry
import com.workouttracker.app.data.backup.BackupWorkoutSession
import com.workouttracker.app.data.backup.CsvWorkoutRow
import com.workouttracker.app.data.local.entity.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupCodecTest {
    @Test
    fun jsonBackupRoundTripsLosslessly() {
        val payload = BackupPayload(
            exportedAt = "2026-12-30T10:00:00",
            weightUnit = "lb",
            exercises = listOf(
                BackupExercise(
                    name = "Landmine Press",
                    primaryTag = "shoulders",
                    tags = listOf("push", "shoulders"),
                    equipment = "barbell",
                    isCustom = true
                )
            ),
            splits = listOf(
                BackupSplit(
                    name = "My Split",
                    isActive = true,
                    isCustom = true,
                    days = listOf(
                        BackupSplitDay(
                            name = "Push",
                            dayOrder = 0,
                            matchingTags = listOf("push", "chest"),
                            exerciseNames = listOf("Landmine Press")
                        )
                    )
                )
            ),
            sessions = listOf(
                BackupWorkoutSession(
                    splitName = "My Split",
                    dayName = "Push",
                    date = "2026-12-30",
                    notes = null,
                    entries = listOf(
                        BackupWorkoutEntry(
                            exerciseName = "Landmine Press",
                            weight = 45.0,
                            unit = "lb",
                            sets = listOf(SetEntry(45.0, 10), SetEntry(45.0, 8)),
                            notes = "tight core, slow negative"
                        )
                    )
                )
            ),
            profile = BackupProfile(heightCm = 178.0, formulaSex = "male", measureUnit = "cm"),
            bodyMeasurements = listOf(
                BackupBodyMeasurement(
                    date = "2026-12-30",
                    weight = 78.0,
                    weightUnit = "kg",
                    neckCm = 39.0,
                    waistCm = 86.0,
                    rightArmCm = 37.5,
                    notes = "morning fasted"
                )
            )
        )

        val encoded = BackupCodec.encodeJson(payload)
        val decoded = BackupCodec.decodeJson(encoded)

        assertEquals(payload, decoded)
    }

    @Test
    fun decodesLegacyV1BackupWithoutBodyStats() {
        val v1Json = """
            {
              "version": 1,
              "exported_at": "2026-12-29T10:00:00",
              "weight_unit": "kg",
              "exercises": [],
              "splits": [],
              "workout_sessions": []
            }
        """.trimIndent()
        val decoded = BackupCodec.decodeJson(v1Json)
        assertEquals(1, decoded.version)
        assertEquals("kg", decoded.weightUnit)
        assertEquals(emptyList<BackupBodyMeasurement>(), decoded.bodyMeasurements)
    }

    @Test
    fun csvRoundTripsWithQuotedCommasAndQuotes() {
        val rows = listOf(
            CsvWorkoutRow(
                date = "2026-12-30",
                splitName = "PPL (3-Day)",
                dayName = "Push",
                exerciseName = "Incline Dumbbell Press",
                primaryTag = "chest",
                weight = 22.5,
                unit = "kg",
                sets = listOf(SetEntry(22.5, 10), SetEntry(22.5, 8)),
                notes = "seat 4, \"slow\" eccentric"
            )
        )

        val csv = BackupCodec.encodeCsv(rows)
        val decoded = BackupCodec.decodeCsv(csv)

        assertEquals(rows, decoded)
    }
}
