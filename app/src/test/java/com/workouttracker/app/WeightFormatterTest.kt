package com.workouttracker.app

import com.workouttracker.app.data.local.entity.SplitDayEntity
import com.workouttracker.app.domain.WeightFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeightFormatterTest {
    private val days = listOf(
        SplitDayEntity(id = 10L, splitId = 1L, name = "Push", dayOrder = 0, matchingTagsJson = "[]"),
        SplitDayEntity(id = 11L, splitId = 1L, name = "Pull", dayOrder = 1, matchingTagsJson = "[]"),
        SplitDayEntity(id = 12L, splitId = 1L, name = "Legs", dayOrder = 2, matchingTagsJson = "[]")
    )

    @Test
    fun formatsWeightsWithoutTrailingZeros() {
        assertEquals("60", WeightFormatter.formatWeight(60.0))
        assertEquals("62.5", WeightFormatter.formatWeight(62.5))
        assertEquals("22.75", WeightFormatter.formatWeight(22.75))
    }

    @Test
    fun parsesDecimalWithDotOrCommaAndRejectsInvalid() {
        assertEquals(20.5, WeightFormatter.parseWeightOrNull("20.5")!!, 0.0001)
        assertEquals(20.5, WeightFormatter.parseWeightOrNull("20,5")!!, 0.0001)
        assertNull(WeightFormatter.parseWeightOrNull(""))
        assertNull(WeightFormatter.parseWeightOrNull("-5"))
        assertNull(WeightFormatter.parseWeightOrNull("abc"))
    }

    @Test
    fun rotatesToNextDayAfterPreviousSession() {
        assertEquals(10L, WeightFormatter.nextRotationDayId(null, null, "2026-12-30", days))
        // Logged Pull yesterday -> suggests Legs today
        assertEquals(12L, WeightFormatter.nextRotationDayId(11L, "2026-12-29", "2026-12-30", days))
        // Logged Legs yesterday -> wraps around to Push today
        assertEquals(10L, WeightFormatter.nextRotationDayId(12L, "2026-12-29", "2026-12-30", days))
        // Already logging Pull today -> keeps Pull open
        assertEquals(11L, WeightFormatter.nextRotationDayId(11L, "2026-12-30", "2026-12-30", days))
    }

    @Test
    fun formatsRelativeDateLabels() {
        val today = LocalDate.of(2026, 12, 30)
        assertEquals("Today · Wed, Dec 30", WeightFormatter.formatDateLabel("2026-12-30", today))
        assertEquals("Yesterday · Tue, Dec 29", WeightFormatter.formatDateLabel("2026-12-29", today))
        assertEquals("Mon, Dec 28", WeightFormatter.formatDateLabel("2026-12-28", today))
    }
}
