package uk.pku.exchangepku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PkuCalculatorTest {

    @Test
    fun `separates natural meals from Protein Substitutes slot for exchanges and total protein`() {
        val items = listOf(
            FoodItemEntry(
                id = "1",
                name = "Breakfast",
                mealSlot = MealSlot.BREAKFAST,
                proteinGrams = 4.5,
                calories = 320.0,
                isAggregatedMealSummary = true
            ),
            FoodItemEntry(
                id = "2",
                name = "Lunch",
                mealSlot = MealSlot.LUNCH,
                proteinGrams = 5.0,
                calories = 450.0,
                isAggregatedMealSummary = true
            ),
            FoodItemEntry(
                id = "3",
                name = "Protein Substitutes",
                mealSlot = MealSlot.PKU_SUBSTITUTES,
                proteinGrams = 100.0,
                calories = 600.0,
                isAggregatedMealSummary = true
            )
        )

        val settings = UserSettings(
            dailyExchangeLimit = 12.0,
            dailyProteinTargetGrams = 120.0,
            gmpPreset = GmpPreset.OFF
        )

        val summary = PkuCalculator.calculateDailySummary(
            dateIso = "2026-11-29",
            rawItems = items,
            settings = settings
        )

        assertEquals(9.5, summary.naturalProteinGrams, 0.001)
        assertEquals(100.0, summary.substituteProteinGrams, 0.001)
        assertEquals(109.5, summary.totalProteinGrams, 0.001)
        assertEquals(9.5, summary.totalExchangesUsed, 0.001)
        assertEquals(2.5, summary.exchangesRemaining, 0.001)
        assertFalse(summary.isOverExchangeLimit)
    }

    @Test
    fun `calculates GMP residual Phe for 2x PKU sphere 20 powder and liquid`() {
        val powderSettings = UserSettings(
            dailyExchangeLimit = 12.0,
            gmpPreset = GmpPreset.SPHERE_20_POWDER_36MG,
            gmpDailyServings = 2
        )
        assertEquals(1.44, PkuCalculator.calculateGmpResidualExchanges(powderSettings), 0.001)

        val liquidSettings = UserSettings(
            dailyExchangeLimit = 12.0,
            gmpPreset = GmpPreset.SPHERE_20_LIQUID_30MG,
            gmpDailyServings = 2
        )
        assertEquals(1.20, PkuCalculator.calculateGmpResidualExchanges(liquidSettings), 0.001)
    }

    @Test
    fun `applies NSPKU Amber potato and Green apple without double counting total protein`() {
        val items = listOf(
            FoodItemEntry(
                id = "f1",
                name = "Red Apple (Medium)",
                mealSlot = MealSlot.SNACKS,
                proteinGrams = 0.5
            ),
            FoodItemEntry(
                id = "f2",
                name = "Boiled Potatoes (160g)",
                mealSlot = MealSlot.DINNER,
                proteinGrams = 3.2
            )
        )

        val summary = PkuCalculator.calculateDailySummary(
            dateIso = "2026-11-29",
            rawItems = items,
            settings = UserSettings(dailyExchangeLimit = 10.0),
            manualAdjustmentExchanges = -0.5
        )

        assertEquals(3.7, summary.naturalProteinGrams, 0.001)
        assertEquals(0.5, summary.freeFoodProteinGrams, 0.001)
        assertEquals(3.7, summary.totalProteinGrams, 0.001)
        assertEquals(1.5, summary.totalExchangesUsed, 0.001)
        assertEquals(8.5, summary.exchangesRemaining, 0.001)
        assertTrue(summary.hasPerFoodDetail)
    }

    @Test
    fun `ready reckoner computes grams per exchange and flags under 0_5g as null`() {
        assertEquals(14.084, PkuCalculator.gramsForOneExchange(7.1)!!, 0.01)
        assertNull(PkuCalculator.gramsForOneExchange(0.4))
    }
}
