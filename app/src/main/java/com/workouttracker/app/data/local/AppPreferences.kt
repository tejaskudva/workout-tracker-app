package com.workouttracker.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight offline preference store (Phase 3 uses global weight unit;
 * Phase 4 Settings screen reuses the same store to toggle kg/lb).
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _weightUnit = MutableStateFlow(readUnit())
    val weightUnit: StateFlow<String> = _weightUnit.asStateFlow()

    fun setWeightUnit(unit: String) {
        val normalized = if (unit == UNIT_LB) UNIT_LB else UNIT_KG
        prefs.edit().putString(KEY_WEIGHT_UNIT, normalized).apply()
        _weightUnit.value = normalized
    }

    private fun readUnit(): String {
        val stored = prefs.getString(KEY_WEIGHT_UNIT, UNIT_KG)
        return if (stored == UNIT_LB) UNIT_LB else UNIT_KG
    }

    companion object {
        private const val PREFS_NAME = "workout_tracker_prefs"
        private const val KEY_WEIGHT_UNIT = "weight_unit"
        const val UNIT_KG = "kg"
        const val UNIT_LB = "lb"
    }
}
