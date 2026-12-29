package com.workouttracker.app.domain

import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
import kotlin.math.log10
import kotlin.math.roundToInt

data class BmiResult(
    val value: Double,
    val category: String
)

data class BodyFatResult(
    val percent: Double,
    val leanMassKg: Double?,
    val fatMassKg: Double?
)

data class MeasurementGuide(
    val key: String,
    val label: String,
    val stateHint: String,
    val instruction: String
)

object BodyMetricsCalculator {
    private const val KG_PER_LB = 0.45359237
    private const val CM_PER_INCH = 2.54

    val guides: List<MeasurementGuide> = listOf(
        MeasurementGuide(
            key = "neck",
            label = "Neck",
            stateHint = "Relaxed",
            instruction = "Stand tall, look forward, and wrap the tape just below the Adam's apple (larynx) sloping slightly downward at the front. Keep shoulders relaxed and don't pull tight."
        ),
        MeasurementGuide(
            key = "chest",
            label = "Chest",
            stateHint = "Relaxed",
            instruction = "Wrap horizontally around the fullest part of the chest (roughly nipple line), arms relaxed at your sides. Measure at the end of a normal exhale without puffing out."
        ),
        MeasurementGuide(
            key = "waist",
            label = "Waist",
            stateHint = "Relaxed",
            instruction = "Measure horizontally at navel level (or narrowest point — pick one and stick to it). Stand naturally, relax your abs, and read after a normal exhale without sucking in."
        ),
        MeasurementGuide(
            key = "hips",
            label = "Hips",
            stateHint = "Relaxed",
            instruction = "Feet together, stand straight, and measure horizontally around the widest part of the glutes/hips. Required for the female US Navy body fat formula."
        ),
        MeasurementGuide(
            key = "left_arm",
            label = "Left Arm",
            stateHint = "Flexed (peak)",
            instruction = "Raise your upper arm parallel to the floor, bend the elbow to 90°, flex your bicep hard, and measure around the highest peak. (If you prefer unflexed, always measure unflexed.)"
        ),
        MeasurementGuide(
            key = "right_arm",
            label = "Right Arm",
            stateHint = "Flexed (peak)",
            instruction = "Same as left arm: upper arm parallel to the floor, elbow at 90°, flexed at the peak. Measuring both arms helps spot imbalances over time."
        ),
        MeasurementGuide(
            key = "forearm",
            label = "Forearm",
            stateHint = "Flexed",
            instruction = "Make a firm fist with arm straight or slightly bent, and measure around the thickest part of the forearm just below the elbow."
        ),
        MeasurementGuide(
            key = "thigh",
            label = "Thigh",
            stateHint = "Relaxed standing",
            instruction = "Stand with weight evenly distributed on both feet (quads relaxed, not flexed) and measure horizontally around the widest part of the upper thigh — typically midway between hip and knee."
        ),
        MeasurementGuide(
            key = "calf",
            label = "Calf",
            stateHint = "Relaxed standing",
            instruction = "Stand flat-footed with weight even on both legs, and measure horizontally around the widest belly of the calf muscle."
        )
    )

    fun guideFor(key: String): MeasurementGuide? = guides.firstOrNull { it.key == key }

    fun toKg(value: Double, unit: String): Double =
        if (unit == AppPreferences.UNIT_LB) value * KG_PER_LB else value

    fun kgToUnit(kg: Double, unit: String): Double =
        if (unit == AppPreferences.UNIT_LB) kg / KG_PER_LB else kg

    fun cmToUnit(cm: Double, measureUnit: String): Double =
        if (measureUnit == AppPreferences.MEASURE_IN) cm / CM_PER_INCH else cm

    fun unitToCm(value: Double, measureUnit: String): Double =
        if (measureUnit == AppPreferences.MEASURE_IN) value * CM_PER_INCH else value

    fun formatOneDecimal(value: Double): String =
        ((value * 10.0).roundToInt() / 10.0).let { rounded ->
            if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(java.util.Locale.US, "%.1f", rounded)
        }

    fun calculateBmi(weightKg: Double?, heightCm: Double?): BmiResult? {
        if (weightKg == null || heightCm == null || weightKg <= 0.0 || heightCm <= 0.0) return null
        val heightM = heightCm / 100.0
        val bmi = weightKg / (heightM * heightM)
        if (!bmi.isFinite() || bmi <= 0.0) return null
        val category = when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Normal"
            bmi < 30.0 -> "Overweight"
            else -> "Obese"
        }
        return BmiResult(value = bmi, category = category)
    }

    /**
     * Estimates body fat % using the US Navy Circumference Method (all lengths in cm).
     * Note: Best used for consistent trend tracking (typical error ~3–4% vs DEXA).
     */
    fun calculateUsNavyBodyFat(
        sex: String,
        heightCm: Double?,
        neckCm: Double?,
        waistCm: Double?,
        hipsCm: Double?,
        weightKg: Double? = null
    ): BodyFatResult? {
        if (heightCm == null || neckCm == null || waistCm == null) return null
        if (heightCm <= 0.0 || neckCm <= 0.0 || waistCm <= 0.0) return null

        val rawPercent = when (sex) {
            AppPreferences.SEX_MALE -> {
                val diff = waistCm - neckCm
                if (diff <= 0.0) return null
                495.0 / (1.0324 - 0.19077 * log10(diff) + 0.15456 * log10(heightCm)) - 450.0
            }
            AppPreferences.SEX_FEMALE -> {
                if (hipsCm == null || hipsCm <= 0.0) return null
                val diff = waistCm + hipsCm - neckCm
                if (diff <= 0.0) return null
                495.0 / (1.29579 - 0.35004 * log10(diff) + 0.22100 * log10(heightCm)) - 450.0
            }
            else -> return null
        }

        if (!rawPercent.isFinite() || rawPercent < 2.0 || rawPercent > 65.0) return null
        val fatMass = weightKg?.takeIf { it > 0.0 }?.let { it * (rawPercent / 100.0) }
        val leanMass = weightKg?.takeIf { it > 0.0 }?.let { it - (fatMass ?: 0.0) }
        return BodyFatResult(
            percent = rawPercent,
            leanMassKg = leanMass,
            fatMassKg = fatMass
        )
    }

    fun calculateBodyFatForEntry(
        entry: BodyMeasurementEntity,
        heightCm: Double?,
        sex: String
    ): BodyFatResult? {
        val weightKg = entry.weight?.let { toKg(it, entry.weightUnit) }
        return calculateUsNavyBodyFat(
            sex = sex,
            heightCm = heightCm,
            neckCm = entry.neckCm,
            waistCm = entry.waistCm,
            hipsCm = entry.hipsCm,
            weightKg = weightKg
        )
    }
}
