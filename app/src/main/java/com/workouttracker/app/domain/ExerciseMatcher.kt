package com.workouttracker.app.domain

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.entity.ExerciseEntity

data class TwoTierExercises(
    val recommended: List<ExerciseEntity>,
    val allOthers: List<ExerciseEntity>
)

object ExerciseTaxonomy {
    val primaryMuscleTags: List<String> = listOf(
        "chest",
        "back",
        "shoulders",
        "biceps",
        "triceps",
        "quads",
        "hamstrings",
        "glutes",
        "calves",
        "core",
        "forearms"
    )

    val allSelectableTags: List<String> = listOf(
        "push",
        "pull",
        "legs",
        "upper",
        "lower",
        "full_body",
        "chest",
        "back",
        "shoulders",
        "rear_delts",
        "traps",
        "biceps",
        "triceps",
        "arms",
        "forearms",
        "quads",
        "hamstrings",
        "glutes",
        "calves",
        "core",
        "compound",
        "isolation"
    )

    val equipmentOptions: List<String> = listOf(
        "barbell",
        "dumbbell",
        "machine",
        "cable",
        "bodyweight"
    )

    fun formatTag(tag: String): String =
        tag.replace('_', ' ').replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

object ExerciseMatcher {
    fun splitTwoTier(
        allExercises: List<ExerciseEntity>,
        alreadyAddedIds: Set<Long>,
        dayMatchingTags: Set<String>,
        searchQuery: String
    ): TwoTierExercises {
        val normalizedQuery = searchQuery.trim().lowercase()
        val normalizedDayTags = dayMatchingTags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        val scoredRecommended = mutableListOf<Pair<ExerciseEntity, Int>>()
        val others = mutableListOf<ExerciseEntity>()

        for (exercise in allExercises) {
            if (exercise.id in alreadyAddedIds) continue

            val exerciseTags = (JsonListCodec.decodeStringList(exercise.tagsJson) + exercise.primaryTag)
                .map { it.trim().lowercase() }
                .toSet()

            if (normalizedQuery.isNotEmpty()) {
                val matchesName = exercise.name.lowercase().contains(normalizedQuery)
                val matchesTag = exerciseTags.any { it.contains(normalizedQuery) }
                val matchesEquipment = exercise.equipment?.lowercase()?.contains(normalizedQuery) == true
                if (!matchesName && !matchesTag && !matchesEquipment) continue
            }

            val overlapCount = exerciseTags.count { it in normalizedDayTags }
            if (overlapCount > 0) {
                val primaryBonus = if (exercise.primaryTag.lowercase() in normalizedDayTags) 100 else 0
                scoredRecommended.add(exercise to (primaryBonus + overlapCount))
            } else {
                others.add(exercise)
            }
        }

        val sortedRecommended = scoredRecommended
            .sortedWith(compareByDescending<Pair<ExerciseEntity, Int>> { it.second }.thenBy { it.first.name.lowercase() })
            .map { it.first }

        val sortedOthers = others.sortedBy { it.name.lowercase() }

        return TwoTierExercises(
            recommended = sortedRecommended,
            allOthers = sortedOthers
        )
    }
}
