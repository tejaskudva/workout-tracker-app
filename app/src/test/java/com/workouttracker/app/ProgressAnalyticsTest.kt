package com.workouttracker.app

import com.workouttracker.app.data.local.dao.RecordedExercisePointRow
import com.workouttracker.app.domain.ChartPoint
import com.workouttracker.app.domain.ChartRange
import com.workouttracker.app.domain.ProgressAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressAnalyticsTest {
    @Test
    fun epleyEstimateMatchesFormula() {
        assertEquals(100.0, ProgressAnalytics.estimateEpley1Rm(100.0, 1), 0.001)
        assertEquals(133.333, ProgressAnalytics.estimateEpley1Rm(100.0, 10), 0.01)
    }

    @Test
    fun unlocksZoomRangesBasedOnHistorySpan() {
        val today = LocalDate.of(2026, 12, 30)

        val shortHistory = listOf(
            ChartPoint("2026-12-25", 60.0),
            ChartPoint("2026-12-30", 62.5)
        )
        val shortRanges = ProgressAnalytics.availableRanges(shortHistory, today)
        assertTrue(ChartRange.ALL in shortRanges)
        assertTrue(ChartRange.ONE_MONTH in shortRanges)
        assertFalse(ChartRange.THREE_MONTHS in shortRanges)
        assertFalse(ChartRange.ONE_YEAR in shortRanges)

        val longHistory = listOf(
            ChartPoint("2026-04-01", 50.0),
            ChartPoint("2026-12-30", 70.0)
        )
        val longRanges = ProgressAnalytics.availableRanges(longHistory, today)
        assertTrue(longRanges.containsAll(ChartRange.entries))
    }

    @Test
    fun buildsSummariesWithDeltaAndSetVolume() {
        val rows = listOf(
            RecordedExercisePointRow(
                entryId = 1,
                exerciseId = 10,
                exerciseName = "Barbell Bench Press",
                primaryTag = "chest",
                equipment = "barbell",
                date = "2026-12-01",
                weight = 60.0,
                unit = "kg",
                setsJson = """[{"weight":60,"reps":10},{"weight":60,"reps":8}]""",
                notes = null
            ),
            RecordedExercisePointRow(
                entryId = 2,
                exerciseId = 10,
                exerciseName = "Barbell Bench Press",
                primaryTag = "chest",
                equipment = "barbell",
                date = "2026-12-29",
                weight = 65.0,
                unit = "kg",
                setsJson = """[{"weight":65,"reps":10},{"weight":65,"reps":8}]""",
                notes = null
            )
        )

        val summaries = ProgressAnalytics.buildExerciseSummaries(rows)
        assertEquals(1, summaries.size)
        val bench = summaries.first()
        assertEquals(2, bench.sessionCount)
        assertTrue(bench.hasSetBasedMetrics)
        assertEquals(1080.0, bench.volumeSeries.first().value, 0.001)
        assertEquals(1170.0, bench.volumeSeries.last().value, 0.001)

        val delta = bench.overallDelta
        assertNotNull(delta)
        assertEquals(5.0, delta!!.absoluteChange, 0.001)
    }
}
