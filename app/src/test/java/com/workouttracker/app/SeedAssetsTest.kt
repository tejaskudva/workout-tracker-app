package com.workouttracker.app

import com.workouttracker.app.data.local.SeedJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedAssetsTest {
    private fun readAsset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate asset $name from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun seedExercisesAreValidAndUnique() {
        val exercises = SeedJsonParser.parseExercises(readAsset("seed_exercises.json"))
        assertTrue("Expected 100..150 exercises, got ${exercises.size}", exercises.size in 100..150)

        val names = exercises.map { it.name.lowercase() }
        assertEquals("Exercise names must be unique", names.size, names.toSet().size)

        val validEquipment = setOf("barbell", "dumbbell", "machine", "cable", "bodyweight")
        exercises.forEach { ex ->
            assertTrue("Blank primary tag on ${ex.name}", ex.primaryTag.isNotBlank())
            assertTrue("Empty tags on ${ex.name}", ex.tags.isNotEmpty())
            assertTrue("Primary tag should be in tags for ${ex.name}", ex.primaryTag in ex.tags)
            if (ex.equipment != null) {
                assertTrue("Unexpected equipment '${ex.equipment}' on ${ex.name}", ex.equipment in validEquipment)
            }
        }
    }

    @Test
    fun seedSplitsMatchAllBuiltInTemplates() {
        val splits = SeedJsonParser.parseSplits(readAsset("seed_splits.json"))
        val expectedSplits = mapOf(
            "PPL (3-Day)" to 3,
            "PPL (6-Day)" to 6,
            "Upper / Lower (4-Day)" to 4,
            "UL + PPL (5-Day)" to 5,
            "Bro Split (5-Day)" to 5,
            "Full Body (3-Day)" to 3
        )
        assertEquals(expectedSplits.size, splits.size)
        splits.forEach { split ->
            assertEquals("Day count mismatch for ${split.name}", expectedSplits[split.name], split.days.size)
            split.days.forEachIndexed { index, day ->
                assertEquals(index, day.dayOrder)
                assertTrue("Empty matching_tags for ${split.name} / ${day.name}", day.matchingTags.isNotEmpty())
            }
        }
    }
}
