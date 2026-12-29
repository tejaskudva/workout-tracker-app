package com.workouttracker.app.data.local

import com.workouttracker.app.data.local.entity.SetEntry
import org.json.JSONArray
import org.json.JSONObject

object JsonListCodec {
    fun encodeStringList(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    fun decodeStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { index -> array.getString(index) }
    }

    fun encodeSets(sets: List<SetEntry>): String {
        val array = JSONArray()
        sets.forEach { set ->
            array.put(
                JSONObject()
                    .put("weight", set.weight)
                    .put("reps", set.reps)
            )
        }
        return array.toString()
    }

    fun decodeSets(json: String?): List<SetEntry> {
        if (json.isNullOrBlank()) return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            SetEntry(
                weight = obj.getDouble("weight"),
                reps = obj.getInt("reps")
            )
        }
    }
}
