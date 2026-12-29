package com.workouttracker.app

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.entity.ExerciseEntity
import com.workouttracker.app.domain.ExerciseMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseMatcherTest {
    private fun exercise(
        id: Long,
        name: String,
        primaryTag: String,
        tags: List<String>,
        equipment: String? = null
    ) = ExerciseEntity(
        id = id,
        name = name,
        primaryTag = primaryTag,
        tagsJson = JsonListCodec.encodeStringList(tags),
        equipment = equipment
    )

    private val sampleLibrary = listOf(
        exercise(1, "Barbell Bench Press", "chest", listOf("push", "chest", "triceps", "compound"), "barbell"),
        exercise(2, "Cable Triceps Pushdown", "triceps", listOf("push", "triceps", "isolation"), "cable"),
        exercise(3, "Dumbbell Bicep Curl", "biceps", listOf("pull", "biceps", "isolation"), "dumbbell"),
        exercise(4, "Barbell Back Squat", "quads", listOf("legs", "quads", "glutes", "compound"), "barbell"),
        exercise(5, "Incline Dumbbell Press", "chest", listOf("push", "chest", "shoulders", "compound"), "dumbbell"),
        exercise(6, "Face Pull", "shoulders", listOf("pull", "shoulders", "rear_delts", "isolation"), "cable")
    )

    @Test
    fun splitsRecommendedAndOthersExcludingAlreadyAdded() {
        val result = ExerciseMatcher.splitTwoTier(
            allExercises = sampleLibrary,
            alreadyAddedIds = setOf(1L),
            dayMatchingTags = setOf("push", "chest", "triceps"),
            searchQuery = ""
        )

        // Both match primary tag + 2 day tags (equal score), so alphabetical tie-break applies.
        assertEquals(
            listOf("Cable Triceps Pushdown", "Incline Dumbbell Press"),
            result.recommended.map { it.name }
        )
        assertEquals(
            listOf("Barbell Back Squat", "Dumbbell Bicep Curl", "Face Pull"),
            result.allOthers.map { it.name }
        )
    }

    @Test
    fun prioritizesPrimaryTagMatchesAndFiltersBySearch() {
        val result = ExerciseMatcher.splitTwoTier(
            allExercises = sampleLibrary,
            alreadyAddedIds = emptySet(),
            dayMatchingTags = setOf("shoulders", "push"),
            searchQuery = "pull"
        )

        // Face Pull matches day tag "shoulders" AND search query "pull"
        assertEquals(listOf("Face Pull"), result.recommended.map { it.name })
        // Dumbbell Bicep Curl has tag "pull" in All Others
        assertEquals(listOf("Dumbbell Bicep Curl"), result.allOthers.map { it.name })
    }

    @Test
    fun emptyDayTagsPlacesEverythingInAllOthers() {
        val result = ExerciseMatcher.splitTwoTier(
            allExercises = sampleLibrary,
            alreadyAddedIds = setOf(1L, 2L),
            dayMatchingTags = emptySet(),
            searchQuery = ""
        )

        assertTrue(result.recommended.isEmpty())
        assertEquals(4, result.allOthers.size)
    }
}
