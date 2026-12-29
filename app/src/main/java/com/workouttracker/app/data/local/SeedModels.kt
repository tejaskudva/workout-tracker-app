package com.workouttracker.app.data.local

import org.json.JSONArray

data class SeedExercise(
    val name: String,
    val primaryTag: String,
    val tags: List<String>,
    val equipment: String?
)

data class SeedSplitDay(
    val name: String,
    val dayOrder: Int,
    val matchingTags: List<String>
)

data class SeedSplit(
    val name: String,
    val isCustom: Boolean,
    val days: List<SeedSplitDay>
)

object SeedJsonParser {
    fun parseExercises(json: String): List<SeedExercise> {
        val array = JSONArray(json)
        return List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            val tagsArray = obj.getJSONArray("tags")
            val tags = List(tagsArray.length()) { tagIdx -> tagsArray.getString(tagIdx) }
            val equipment = if (obj.isNull("equipment")) null else obj.optString("equipment").takeIf { it.isNotBlank() }
            SeedExercise(
                name = obj.getString("name").trim(),
                primaryTag = obj.getString("primary_tag").trim(),
                tags = tags.map { it.trim() },
                equipment = equipment
            )
        }
    }

    fun parseSplits(json: String): List<SeedSplit> {
        val array = JSONArray(json)
        return List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            val daysArray = obj.getJSONArray("days")
            val days = List(daysArray.length()) { dayIdx ->
                val dayObj = daysArray.getJSONObject(dayIdx)
                val matchingTagsArray = dayObj.getJSONArray("matching_tags")
                val matchingTags = List(matchingTagsArray.length()) { tagIdx ->
                    matchingTagsArray.getString(tagIdx).trim()
                }
                SeedSplitDay(
                    name = dayObj.getString("name").trim(),
                    dayOrder = dayObj.getInt("day_order"),
                    matchingTags = matchingTags
                )
            }
            SeedSplit(
                name = obj.getString("name").trim(),
                isCustom = obj.optBoolean("is_custom", false),
                days = days
            )
        }
    }
}
