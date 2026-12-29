package com.workouttracker.app.domain

import com.workouttracker.app.data.local.JsonListCodec
import com.workouttracker.app.data.local.dao.RecordedExercisePointRow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ChartRange(val label: String, val daysBack: Long?) {
    ONE_MONTH("1M", 30L),
    THREE_MONTHS("3M", 90L),
    SIX_MONTHS("6M", 180L),
    ONE_YEAR("1Y", 365L),
    ALL("ALL", null)
}

enum class ProgressMetric(val label: String) {
    WEIGHT("Top Weight"),
    EST_1RM("Est. 1RM"),
    VOLUME("Volume")
}

data class ChartPoint(
    val date: String,
    val value: Double,
    val subtitle: String = ""
)

data class PeriodDelta(
    val startValue: Double,
    val endValue: Double,
    val absoluteChange: Double,
    val percentChange: Double?
)

data class ExerciseProgressSummary(
    val exerciseId: Long,
    val exerciseName: String,
    val primaryTag: String,
    val equipment: String?,
    val unit: String,
    val points: List<RecordedExercisePointRow>,
    val weightSeries: List<ChartPoint>,
    val e1rmSeries: List<ChartPoint>,
    val volumeSeries: List<ChartPoint>
) {
    val latestWeight: Double get() = weightSeries.lastOrNull()?.value ?: 0.0
    val latestDate: String get() = weightSeries.lastOrNull()?.date.orEmpty()
    val sessionCount: Int get() = points.size
    val overallDelta: PeriodDelta? get() = ProgressAnalytics.computeDelta(weightSeries)
    val hasSetBasedMetrics: Boolean get() = volumeSeries.isNotEmpty()
}

object ProgressAnalytics {
    /**
     * Epley estimated 1RM formula: w * (1 + r / 30).
     */
    fun estimateEpley1Rm(weight: Double, reps: Int): Double {
        if (weight <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weight
        return weight * (1.0 + reps / 30.0)
    }

    fun buildExerciseSummaries(rows: List<RecordedExercisePointRow>): List<ExerciseProgressSummary> {
        return rows
            .groupBy { it.exerciseId }
            .mapNotNull { (exerciseId, exerciseRows) ->
                val sorted = exerciseRows.sortedBy { it.date }
                val latest = sorted.lastOrNull() ?: return@mapNotNull null

                val weightPoints = mutableListOf<ChartPoint>()
                val e1rmPoints = mutableListOf<ChartPoint>()
                val volumePoints = mutableListOf<ChartPoint>()

                sorted.forEach { row ->
                    val sets = JsonListCodec.decodeSets(row.setsJson)
                    val topWeight = if (row.weight > 0.0) {
                        row.weight
                    } else {
                        sets.maxOfOrNull { it.weight } ?: 0.0
                    }

                    if (topWeight > 0.0) {
                        val setsNote = if (sets.isNotEmpty()) {
                            sets.joinToString(" · ") { "${WeightFormatter.formatWeight(it.weight)}×${it.reps}" }
                        } else ""
                        weightPoints.add(ChartPoint(date = row.date, value = topWeight, subtitle = setsNote))
                    }

                    val best1RmFromSets = sets.maxOfOrNull { estimateEpley1Rm(it.weight, it.reps) } ?: 0.0
                    val e1rmValue = if (best1RmFromSets > 0.0) best1RmFromSets else topWeight
                    if (e1rmValue > 0.0) {
                        val sub = if (best1RmFromSets > 0.0) "Epley formula" else "From top weight"
                        e1rmPoints.add(ChartPoint(date = row.date, value = e1rmValue, subtitle = sub))
                    }

                    val volume = sets.sumOf { it.weight * it.reps }
                    if (volume > 0.0) {
                        volumePoints.add(
                            ChartPoint(
                                date = row.date,
                                value = volume,
                                subtitle = "${sets.size} ${if (sets.size == 1) "set" else "sets"}"
                            )
                        )
                    }
                }

                if (weightPoints.isEmpty()) return@mapNotNull null

                ExerciseProgressSummary(
                    exerciseId = exerciseId,
                    exerciseName = latest.exerciseName,
                    primaryTag = latest.primaryTag,
                    equipment = latest.equipment,
                    unit = latest.unit,
                    points = sorted,
                    weightSeries = weightPoints,
                    e1rmSeries = e1rmPoints,
                    volumeSeries = volumePoints
                )
            }
            .sortedByDescending { it.latestDate }
    }

    /**
     * Unlocks chart zoom periods dynamically based on how long history spans.
     * ALL is always enabled; wider ranges unlock once the user has enough history.
     */
    fun availableRanges(points: List<ChartPoint>, today: LocalDate = LocalDate.now()): Set<ChartRange> {
        if (points.isEmpty()) return setOf(ChartRange.ALL)
        val earliest = runCatching { LocalDate.parse(points.first().date) }.getOrNull()
            ?: return setOf(ChartRange.ALL)
        val spanDays = ChronoUnit.DAYS.between(earliest, today).coerceAtLeast(0L)

        return buildSet {
            add(ChartRange.ALL)
            if (spanDays >= 1L || points.size >= 2) add(ChartRange.ONE_MONTH)
            if (spanDays >= 30L) add(ChartRange.THREE_MONTHS)
            if (spanDays >= 90L) add(ChartRange.SIX_MONTHS)
            if (spanDays >= 180L) add(ChartRange.ONE_YEAR)
        }
    }

    fun filterByRange(
        points: List<ChartPoint>,
        range: ChartRange,
        today: LocalDate = LocalDate.now()
    ): List<ChartPoint> {
        val daysBack = range.daysBack ?: return points
        val cutoff = today.minusDays(daysBack)
        val filtered = points.filter { point ->
            val date = runCatching { LocalDate.parse(point.date) }.getOrNull()
            date == null || !date.isBefore(cutoff)
        }
        return if (filtered.isNotEmpty()) filtered else points.takeLast(1)
    }

    fun computeDelta(points: List<ChartPoint>): PeriodDelta? {
        if (points.size < 2) return null
        val start = points.first().value
        val end = points.last().value
        val diff = end - start
        val pct = if (start != 0.0) (diff / start) * 100.0 else null
        return PeriodDelta(
            startValue = start,
            endValue = end,
            absoluteChange = diff,
            percentChange = pct
        )
    }
}
