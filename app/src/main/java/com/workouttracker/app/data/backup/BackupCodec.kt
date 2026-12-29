package com.workouttracker.app.data.backup

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.entity.SetEntry
import com.workouttracker.app.domain.WeightFormatter
import org.json.JSONArray
import org.json.JSONObject

data class BackupExercise(
    val name: String,
    val primaryTag: String,
    val tags: List<String>,
    val equipment: String?,
    val isCustom: Boolean
)

data class BackupSplitDay(
    val name: String,
    val dayOrder: Int,
    val matchingTags: List<String>,
    val exerciseNames: List<String>
)

data class BackupSplit(
    val name: String,
    val isActive: Boolean,
    val isCustom: Boolean,
    val days: List<BackupSplitDay>
)

data class BackupWorkoutEntry(
    val exerciseName: String,
    val weight: Double,
    val unit: String,
    val sets: List<SetEntry>,
    val notes: String?
)

data class BackupWorkoutSession(
    val splitName: String,
    val dayName: String,
    val date: String,
    val notes: String?,
    val entries: List<BackupWorkoutEntry>
)

data class BackupProfile(
    val heightCm: Double? = null,
    val formulaSex: String = "unset",
    val measureUnit: String = "cm"
)

data class BackupBodyMeasurement(
    val date: String,
    val weight: Double? = null,
    val weightUnit: String = "kg",
    val neckCm: Double? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val hipsCm: Double? = null,
    val leftArmCm: Double? = null,
    val rightArmCm: Double? = null,
    val forearmCm: Double? = null,
    val thighCm: Double? = null,
    val calfCm: Double? = null,
    val notes: String? = null
)

data class BackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAt: String,
    val weightUnit: String,
    val exercises: List<BackupExercise>,
    val splits: List<BackupSplit>,
    val sessions: List<BackupWorkoutSession>,
    val profile: BackupProfile? = null,
    val bodyMeasurements: List<BackupBodyMeasurement> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

data class CsvWorkoutRow(
    val date: String,
    val splitName: String,
    val dayName: String,
    val exerciseName: String,
    val primaryTag: String,
    val weight: Double,
    val unit: String,
    val sets: List<SetEntry>,
    val notes: String?
)

object BackupCodec {
    private const val CSV_HEADER = "date,split,day,exercise,primary_tag,weight,unit,sets,notes"

    fun encodeJson(payload: BackupPayload): String {
        val root = JSONObject()
            .put("version", payload.version)
            .put("exported_at", payload.exportedAt)
            .put("weight_unit", payload.weightUnit)

        val exercisesArr = JSONArray()
        payload.exercises.forEach { ex ->
            val tagsArr = JSONArray().apply { ex.tags.forEach { put(it) } }
            exercisesArr.put(
                JSONObject()
                    .put("name", ex.name)
                    .put("primary_tag", ex.primaryTag)
                    .put("tags", tagsArr)
                    .put("equipment", ex.equipment ?: JSONObject.NULL)
                    .put("is_custom", ex.isCustom)
            )
        }
        root.put("exercises", exercisesArr)

        val splitsArr = JSONArray()
        payload.splits.forEach { split ->
            val daysArr = JSONArray()
            split.days.sortedBy { it.dayOrder }.forEach { day ->
                val matchingArr = JSONArray().apply { day.matchingTags.forEach { put(it) } }
                val exNamesArr = JSONArray().apply { day.exerciseNames.forEach { put(it) } }
                daysArr.put(
                    JSONObject()
                        .put("name", day.name)
                        .put("day_order", day.dayOrder)
                        .put("matching_tags", matchingArr)
                        .put("exercises", exNamesArr)
                )
            }
            splitsArr.put(
                JSONObject()
                    .put("name", split.name)
                    .put("is_active", split.isActive)
                    .put("is_custom", split.isCustom)
                    .put("days", daysArr)
            )
        }
        root.put("splits", splitsArr)

        val sessionsArr = JSONArray()
        payload.sessions.forEach { session ->
            val entriesArr = JSONArray()
            session.entries.forEach { entry ->
                entriesArr.put(
                    JSONObject()
                        .put("exercise_name", entry.exerciseName)
                        .put("weight", entry.weight)
                        .put("unit", entry.unit)
                        .put(
                            "sets_json",
                            if (entry.sets.isEmpty()) JSONObject.NULL else JsonListCodec.encodeSets(entry.sets)
                        )
                        .put("notes", entry.notes ?: JSONObject.NULL)
                )
            }
            sessionsArr.put(
                JSONObject()
                    .put("split_name", session.splitName)
                    .put("day_name", session.dayName)
                    .put("date", session.date)
                    .put("notes", session.notes ?: JSONObject.NULL)
                    .put("entries", entriesArr)
            )
        }
        root.put("workout_sessions", sessionsArr)

        payload.profile?.let { prof ->
            root.put(
                "profile",
                JSONObject()
                    .put("height_cm", prof.heightCm ?: JSONObject.NULL)
                    .put("formula_sex", prof.formulaSex)
                    .put("measure_unit", prof.measureUnit)
            )
        }

        val measurementsArr = JSONArray()
        payload.bodyMeasurements.forEach { m ->
            measurementsArr.put(
                JSONObject()
                    .put("date", m.date)
                    .put("weight", m.weight ?: JSONObject.NULL)
                    .put("weight_unit", m.weightUnit)
                    .put("neck_cm", m.neckCm ?: JSONObject.NULL)
                    .put("chest_cm", m.chestCm ?: JSONObject.NULL)
                    .put("waist_cm", m.waistCm ?: JSONObject.NULL)
                    .put("hips_cm", m.hipsCm ?: JSONObject.NULL)
                    .put("left_arm_cm", m.leftArmCm ?: JSONObject.NULL)
                    .put("right_arm_cm", m.rightArmCm ?: JSONObject.NULL)
                    .put("forearm_cm", m.forearmCm ?: JSONObject.NULL)
                    .put("thigh_cm", m.thighCm ?: JSONObject.NULL)
                    .put("calf_cm", m.calfCm ?: JSONObject.NULL)
                    .put("notes", m.notes ?: JSONObject.NULL)
            )
        }
        root.put("body_measurements", measurementsArr)

        return root.toString(2)
    }

    fun decodeJson(json: String): BackupPayload {
        val root = JSONObject(json)
        val version = root.optInt("version", 1)
        val exportedAt = root.optString("exported_at", "")
        val weightUnit = root.optString("weight_unit", "kg").let { if (it == "lb") "lb" else "kg" }

        val exercisesArr = root.optJSONArray("exercises") ?: JSONArray()
        val exercises = List(exercisesArr.length()) { i ->
            val obj = exercisesArr.getJSONObject(i)
            val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
            BackupExercise(
                name = obj.getString("name").trim(),
                primaryTag = obj.getString("primary_tag").trim().lowercase(),
                tags = List(tagsArr.length()) { t -> tagsArr.getString(t).trim().lowercase() },
                equipment = if (obj.isNull("equipment")) null else obj.optString("equipment").takeIf { it.isNotBlank() },
                isCustom = obj.optBoolean("is_custom", false)
            )
        }

        val splitsArr = root.optJSONArray("splits") ?: JSONArray()
        val splits = List(splitsArr.length()) { i ->
            val sObj = splitsArr.getJSONObject(i)
            val daysArr = sObj.optJSONArray("days") ?: JSONArray()
            val days = List(daysArr.length()) { d ->
                val dObj = daysArr.getJSONObject(d)
                val matchingArr = dObj.optJSONArray("matching_tags") ?: JSONArray()
                val exArr = dObj.optJSONArray("exercises") ?: JSONArray()
                BackupSplitDay(
                    name = dObj.getString("name").trim(),
                    dayOrder = dObj.optInt("day_order", d),
                    matchingTags = List(matchingArr.length()) { t -> matchingArr.getString(t).trim().lowercase() },
                    exerciseNames = List(exArr.length()) { e -> exArr.getString(e).trim() }
                )
            }
            BackupSplit(
                name = sObj.getString("name").trim(),
                isActive = sObj.optBoolean("is_active", false),
                isCustom = sObj.optBoolean("is_custom", false),
                days = days
            )
        }

        val sessionsArr = root.optJSONArray("workout_sessions") ?: JSONArray()
        val sessions = List(sessionsArr.length()) { i ->
            val sessObj = sessionsArr.getJSONObject(i)
            val entriesArr = sessObj.optJSONArray("entries") ?: JSONArray()
            val entries = List(entriesArr.length()) { e ->
                val eObj = entriesArr.getJSONObject(e)
                val setsJson = if (eObj.isNull("sets_json")) null else eObj.optString("sets_json")
                BackupWorkoutEntry(
                    exerciseName = eObj.getString("exercise_name").trim(),
                    weight = eObj.optDouble("weight", 0.0),
                    unit = eObj.optString("unit", "kg").let { if (it == "lb") "lb" else "kg" },
                    sets = JsonListCodec.decodeSets(setsJson),
                    notes = if (eObj.isNull("notes")) null else eObj.optString("notes").takeIf { it.isNotBlank() }
                )
            }
            BackupWorkoutSession(
                splitName = sessObj.getString("split_name").trim(),
                dayName = sessObj.getString("day_name").trim(),
                date = sessObj.getString("date").trim(),
                notes = if (sessObj.isNull("notes")) null else sessObj.optString("notes").takeIf { it.isNotBlank() },
                entries = entries
            )
        }

        val profileObj = root.optJSONObject("profile")
        val profile = profileObj?.let { pObj ->
            BackupProfile(
                heightCm = if (pObj.isNull("height_cm")) null else pObj.optDouble("height_cm").takeIf { it > 0.0 },
                formulaSex = pObj.optString("formula_sex", "unset"),
                measureUnit = pObj.optString("measure_unit", "cm").let { if (it == "in") "in" else "cm" }
            )
        }

        val measurementsArr = root.optJSONArray("body_measurements") ?: JSONArray()
        val bodyMeasurements = List(measurementsArr.length()) { i ->
            val mObj = measurementsArr.getJSONObject(i)
            fun optDoubleOrNull(key: String): Double? =
                if (mObj.isNull(key)) null else mObj.optDouble(key).takeIf { it.isFinite() && it > 0.0 }

            BackupBodyMeasurement(
                date = mObj.getString("date").trim(),
                weight = optDoubleOrNull("weight"),
                weightUnit = mObj.optString("weight_unit", "kg").let { if (it == "lb") "lb" else "kg" },
                neckCm = optDoubleOrNull("neck_cm"),
                chestCm = optDoubleOrNull("chest_cm"),
                waistCm = optDoubleOrNull("waist_cm"),
                hipsCm = optDoubleOrNull("hips_cm"),
                leftArmCm = optDoubleOrNull("left_arm_cm"),
                rightArmCm = optDoubleOrNull("right_arm_cm"),
                forearmCm = optDoubleOrNull("forearm_cm"),
                thighCm = optDoubleOrNull("thigh_cm"),
                calfCm = optDoubleOrNull("calf_cm"),
                notes = if (mObj.isNull("notes")) null else mObj.optString("notes").takeIf { it.isNotBlank() }
            )
        }

        return BackupPayload(
            version = version,
            exportedAt = exportedAt,
            weightUnit = weightUnit,
            exercises = exercises,
            splits = splits,
            sessions = sessions,
            profile = profile,
            bodyMeasurements = bodyMeasurements
        )
    }

    fun encodeCsv(rows: List<CsvWorkoutRow>): String {
        val sb = StringBuilder()
        sb.appendLine(CSV_HEADER)
        rows.forEach { row ->
            val setsStr = row.sets.joinToString(";") { set ->
                "${WeightFormatter.formatWeight(set.weight)}x${set.reps}"
            }
            val fields = listOf(
                row.date,
                row.splitName,
                row.dayName,
                row.exerciseName,
                row.primaryTag,
                WeightFormatter.formatWeight(row.weight),
                row.unit,
                setsStr,
                row.notes.orEmpty()
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun decodeCsv(csv: String): List<CsvWorkoutRow> {
        val lines = splitCsvRecords(csv.removePrefix("\uFEFF"))
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val startIndex = if (lines.first().trim().lowercase().startsWith("date,")) 1 else 0
        val rows = mutableListOf<CsvWorkoutRow>()
        for (i in startIndex until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.size < 7) continue
            val date = cols[0].trim()
            val splitName = cols[1].trim()
            val dayName = cols[2].trim()
            val exerciseName = cols[3].trim()
            val primaryTag = cols[4].trim().lowercase().ifEmpty { "core" }
            val weight = WeightFormatter.parseWeightOrNull(cols[5]) ?: 0.0
            val unit = cols[6].trim().lowercase().let { if (it == "lb") "lb" else "kg" }
            val sets = if (cols.size > 7) parseCompactSets(cols[7]) else emptyList()
            val notes = if (cols.size > 8) cols[8].trim().takeIf { it.isNotEmpty() } else null

            if (date.isEmpty() || exerciseName.isEmpty()) continue
            rows.add(
                CsvWorkoutRow(
                    date = date,
                    splitName = splitName.ifEmpty { "Imported Split" },
                    dayName = dayName.ifEmpty { "Workout" },
                    exerciseName = exerciseName,
                    primaryTag = primaryTag,
                    weight = weight,
                    unit = unit,
                    sets = sets,
                    notes = notes
                )
            )
        }
        return rows
    }

    private fun parseCompactSets(raw: String): List<SetEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { token ->
            val parts = token.trim().lowercase().split('x', '×')
            if (parts.size != 2) return@mapNotNull null
            val weight = WeightFormatter.parseWeightOrNull(parts[0]) ?: return@mapNotNull null
            val reps = WeightFormatter.parseRepsOrNull(parts[1]) ?: return@mapNotNull null
            SetEntry(weight = weight, reps = reps)
        }
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun splitCsvRecords(content: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            when {
                ch == '"' -> {
                    current.append(ch)
                    if (inQuotes && i + 1 < content.length && content[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < content.length && content[i + 1] == '\n') {
                        i++
                    }
                    records.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        if (current.isNotEmpty()) {
            records.add(current.toString())
        }
        return records
    }

    private fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    fields.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        fields.add(current.toString())
        return fields
    }
}
