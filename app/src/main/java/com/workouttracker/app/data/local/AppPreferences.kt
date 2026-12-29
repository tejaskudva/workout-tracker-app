package com.workouttracker.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserProfilePrefs(
    val heightCm: Double? = null,
    val formulaSex: String = AppPreferences.SEX_UNSET,
    val measureUnit: String = AppPreferences.MEASURE_CM
)

/**
 * Lightweight offline preference store for global units and personal stats profile.
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _weightUnit = MutableStateFlow(readUnit())
    val weightUnit: StateFlow<String> = _weightUnit.asStateFlow()

    private val _profile = MutableStateFlow(readProfile())
    val profile: StateFlow<UserProfilePrefs> = _profile.asStateFlow()

    fun setWeightUnit(unit: String) {
        val normalized = if (unit == UNIT_LB) UNIT_LB else UNIT_KG
        prefs.edit().putString(KEY_WEIGHT_UNIT, normalized).apply()
        _weightUnit.value = normalized
    }

    fun setHeightCm(heightCm: Double?) {
        val editor = prefs.edit()
        if (heightCm == null || heightCm <= 0.0) {
            editor.remove(KEY_HEIGHT_CM)
        } else {
            editor.putFloat(KEY_HEIGHT_CM, heightCm.toFloat())
        }
        editor.apply()
        _profile.value = readProfile()
    }

    fun setFormulaSex(sex: String) {
        val normalized = when (sex) {
            SEX_MALE -> SEX_MALE
            SEX_FEMALE -> SEX_FEMALE
            else -> SEX_UNSET
        }
        prefs.edit().putString(KEY_FORMULA_SEX, normalized).apply()
        _profile.value = readProfile()
    }

    fun setMeasureUnit(unit: String) {
        val normalized = if (unit == MEASURE_IN) MEASURE_IN else MEASURE_CM
        prefs.edit().putString(KEY_MEASURE_UNIT, normalized).apply()
        _profile.value = readProfile()
    }

    fun updateProfile(heightCm: Double?, formulaSex: String, measureUnit: String) {
        val normalizedSex = when (formulaSex) {
            SEX_MALE -> SEX_MALE
            SEX_FEMALE -> SEX_FEMALE
            else -> SEX_UNSET
        }
        val normalizedMeasure = if (measureUnit == MEASURE_IN) MEASURE_IN else MEASURE_CM
        val editor = prefs.edit()
            .putString(KEY_FORMULA_SEX, normalizedSex)
            .putString(KEY_MEASURE_UNIT, normalizedMeasure)
        if (heightCm == null || heightCm <= 0.0) {
            editor.remove(KEY_HEIGHT_CM)
        } else {
            editor.putFloat(KEY_HEIGHT_CM, heightCm.toFloat())
        }
        editor.apply()
        _profile.value = readProfile()
    }

    private fun readUnit(): String {
        val stored = prefs.getString(KEY_WEIGHT_UNIT, UNIT_KG)
        return if (stored == UNIT_LB) UNIT_LB else UNIT_KG
    }

    private fun readProfile(): UserProfilePrefs {
        val height = if (prefs.contains(KEY_HEIGHT_CM)) {
            prefs.getFloat(KEY_HEIGHT_CM, 0f).toDouble().takeIf { it > 0.0 }
        } else null
        val sex = prefs.getString(KEY_FORMULA_SEX, SEX_UNSET) ?: SEX_UNSET
        val measure = prefs.getString(KEY_MEASURE_UNIT, MEASURE_CM) ?: MEASURE_CM
        return UserProfilePrefs(
            heightCm = height,
            formulaSex = sex,
            measureUnit = if (measure == MEASURE_IN) MEASURE_IN else MEASURE_CM
        )
    }

    companion object {
        private const val PREFS_NAME = "workout_tracker_prefs"
        private const val KEY_WEIGHT_UNIT = "weight_unit"
        private const val KEY_HEIGHT_CM = "profile_height_cm"
        private const val KEY_FORMULA_SEX = "profile_formula_sex"
        private const val KEY_MEASURE_UNIT = "profile_measure_unit"

        const val UNIT_KG = "kg"
        const val UNIT_LB = "lb"
        const val MEASURE_CM = "cm"
        const val MEASURE_IN = "in"
        const val SEX_UNSET = "unset"
        const val SEX_MALE = "male"
        const val SEX_FEMALE = "female"
    }
}
