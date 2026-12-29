package com.workouttracker.app

import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.domain.BodyMetricsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyMetricsCalculatorTest {
    @Test
    fun calculatesBmiAndCategories() {
        val normal = BodyMetricsCalculator.calculateBmi(weightKg = 70.0, heightCm = 175.0)
        assertNotNull(normal)
        assertEquals(22.86, normal!!.value, 0.05)
        assertEquals("Normal", normal.category)

        val under = BodyMetricsCalculator.calculateBmi(weightKg = 50.0, heightCm = 175.0)
        assertEquals("Underweight", under?.category)

        assertNull(BodyMetricsCalculator.calculateBmi(null, 175.0))
        assertNull(BodyMetricsCalculator.calculateBmi(70.0, 0.0))
    }

    @Test
    fun calculatesUsNavyBodyFatMaleAndFemale() {
        val male = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = AppPreferences.SEX_MALE,
            heightCm = 178.0,
            neckCm = 39.0,
            waistCm = 86.0,
            hipsCm = null,
            weightKg = 78.0
        )
        assertNotNull(male)
        assertTrue("Expected realistic male BF%, got ${male!!.percent}", male.percent in 12.0..24.0)
        assertNotNull(male.leanMassKg)
        assertEquals(78.0, male.leanMassKg!! + male.fatMassKg!!, 0.001)

        val femaleMissingHips = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = AppPreferences.SEX_FEMALE,
            heightCm = 165.0,
            neckCm = 33.0,
            waistCm = 74.0,
            hipsCm = null,
            weightKg = 62.0
        )
        assertNull(femaleMissingHips)

        val female = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = AppPreferences.SEX_FEMALE,
            heightCm = 165.0,
            neckCm = 33.0,
            waistCm = 74.0,
            hipsCm = 98.0,
            weightKg = 62.0
        )
        assertNotNull(female)
        assertTrue("Expected realistic female BF%, got ${female!!.percent}", female.percent in 18.0..38.0)
    }

    @Test
    fun guidesCoverAllTapeMeasurements() {
        val keys = BodyMetricsCalculator.guides.map { it.key }.toSet()
        assertTrue(keys.containsAll(listOf("neck", "chest", "waist", "hips", "left_arm", "right_arm", "forearm", "thigh", "calf")))
    }
}
