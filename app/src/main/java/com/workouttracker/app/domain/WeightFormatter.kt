package com.workouttracker.app.domain

import com.workouttracker.app.data.local.entity.SplitDayEntity
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object WeightFormatter {
    private val displayDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun formatWeight(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return ""
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    fun parseWeightOrNull(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed >= 0.0 && parsed.isFinite()) parsed else null
    }

    fun parseRepsOrNull(raw: String): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toIntOrNull() ?: return null
        return if (parsed >= 0) parsed else null
    }

    /**
     * Suggests the next day in the split rotation after the most recently logged day.
     * Falls back to index 0 when there is no prior session.
     */
    fun nextRotationDayId(
        lastSplitDayId: Long?,
        lastSessionDate: String?,
        todayIso: String,
        days: List<SplitDayEntity>
    ): Long? {
        if (days.isEmpty()) return null
        if (lastSplitDayId == null) return days.first().id
        val lastIndex = days.indexOfFirst { it.id == lastSplitDayId }
        if (lastIndex == -1) return days.first().id
        // If user already started logging today, open today's day; otherwise rotate to next day.
        return if (lastSessionDate == todayIso) {
            days[lastIndex].id
        } else {
            days[(lastIndex + 1) % days.size].id
        }
    }

    fun formatDateLabel(isoDate: String, today: LocalDate = LocalDate.now()): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        val formatted = date.format(displayDateFormatter)
        return when (date) {
            today -> "Today · $formatted"
            today.minusDays(1) -> "Yesterday · $formatted"
            else -> formatted
        }
    }
}
