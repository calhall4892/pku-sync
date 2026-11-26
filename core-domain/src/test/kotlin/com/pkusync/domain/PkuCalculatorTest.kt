package com.pkusync.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PkuCalculatorTest {

    @Test
    fun `separates natural meals from PKU substitutes slot for exchanges and gym protein`() {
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
                name = "PKU Substitutes",
                mealSlot = MealSlot.PKU_SUBSTITUTES,
                proteinGrams = 100.0, // 3x PKU air 20 + 2x PKU sphere 20
                calories = 600.0,
                isAggregatedMealSummary = true
            )
        )

        val settings = UserSettings(
            dailyExchangeLimit = 12.0,
            dailyGymProteinTarget = 120.0,
            gmpPreset = GmpPreset.OFF
        )

        val summary = PkuCalculator.calculateDailySummary(
            dateIso = "2026-11-26",
            rawItems = items,
            settings = settings
        )

        assertEquals(9.5, summary.naturalProteinGrams, 0.001)
        assertEquals(100.0, summary.substituteProteinGrams, 0.001)
        assertEquals(109.5, summary.totalGymProteinGrams, 0.001)
        assertEquals(9.5, summary.totalExchangesUsed, 0.001)
        assertEquals(2.5, summary.exchangesRemaining, 0.001)
        assertFalse(summary.isOverExchangeLimit)
        assertFalse(summary.hasPerFoodDetail)
    }

    @Test
    fun `auto detects Vitaflo PKU air and PKU sphere in per-food mode regardless of meal slot`() {
        val items = listOf(
            FoodItemEntry(
                id = "f1",
                name = "Kellogg's Cornflakes (28g)",
                mealSlot = MealSlot.BREAKFAST,
                proteinGrams = 2.0,
                source = DataSourceType.MFP_PUBLIC_DIARY
            ),
            FoodItemEntry(
                id = "f2",
                name = "Vitaflo PKU air 20 Gold",
                mealSlot = MealSlot.BREAKFAST,
                proteinGrams = 20.0,
                source = DataSourceType.MFP_PUBLIC_DIARY
            ),
            FoodItemEntry(
                id = "f3",
                name = "Vitaflo PKU sphere 20 Vanilla",
                mealSlot = MealSlot.SNACKS,
                proteinGrams = 20.0,
                source = DataSourceType.MFP_PUBLIC_DIARY
            )
        )

        val summary = PkuCalculator.calculateDailySummary(
            dateIso = "2026-11-26",
            rawItems = items,
            settings = UserSettings(dailyExchangeLimit = 10.0),
            primarySource = DataSourceType.MFP_PUBLIC_DIARY
        )

        assertEquals(2.0, summary.naturalProteinGrams, 0.001)
        assertEquals(40.0, summary.substituteProteinGrams, 0.001)
        assertEquals(42.0, summary.totalGymProteinGrams, 0.001)
        assertEquals(2.0, summary.totalExchangesUsed, 0.001)
        assertTrue(summary.hasPerFoodDetail)
    }

    @Test
    fun `calculates GMP residual Phe for 2x PKU sphere 20 powder and liquid`() {
        val powderSettings = UserSettings(
            dailyExchangeLimit = 12.0,
            gmpPreset = GmpPreset.SPHERE_20_POWDER_36MG,
            gmpDailyServings = 2
        )
        // 2 * 36mg = 72mg Phe / 50mg = 1.44 exchanges
        assertEquals(1.44, PkuCalculator.calculateGmpResidualExchanges(powderSettings), 0.001)

        val liquidSettings = UserSettings(
            dailyExchangeLimit = 12.0,
            gmpPreset = GmpPreset.SPHERE_20_LIQUID_30MG,
            gmpDailyServings = 2
        )
        // 2 * 30mg = 60mg Phe / 50mg = 1.20 exchanges
        assertEquals(1.20, PkuCalculator.calculateGmpResidualExchanges(liquidSettings), 0.001)
    }

    @Test
    fun `supports NSPKU Free Food overrides and manual adjustment stepper`() {
        val items = listOf(
            FoodItemEntry(
                id = "f1",
                name = "Red Apple (Medium)",
                mealSlot = MealSlot.SNACKS,
                proteinGrams = 0.5,
                source = DataSourceType.MFP_PUBLIC_DIARY
            ),
            FoodItemEntry(
                id = "f2",
                name = "Boiled Potatoes (160g)",
                mealSlot = MealSlot.DINNER,
                proteinGrams = 3.2,
                source = DataSourceType.MFP_PUBLIC_DIARY
            )
        )

        val overrides = mapOf(
            PkuCalculator.normalizeOverrideKey("Red Apple (Medium)") to FoodClassification.NSPKU_FREE
        )

        val summary = PkuCalculator.calculateDailySummary(
            dateIso = "2026-11-26",
            rawItems = items,
            settings = UserSettings(dailyExchangeLimit = 10.0),
            manualAdjustmentExchanges = -1.0, // e.g. Amber potato adjustment
            foodOverrides = overrides,
            primarySource = DataSourceType.MFP_PUBLIC_DIARY
        )

        assertEquals(3.2, summary.naturalProteinGrams, 0.001)
        assertEquals(0.5, summary.freeFoodProteinGrams, 0.001)
        assertEquals(3.7, summary.totalGymProteinGrams, 0.001)
        assertEquals(2.2, summary.totalExchangesUsed, 0.001)
        assertEquals(7.8, summary.exchangesRemaining, 0.001)
    }

    @Test
    fun `ready reckoner computes grams per exchange and flags under 0_5g as null`() {
        assertEquals(14.084, PkuCalculator.gramsForOneExchange(7.1)!!, 0.01)
        assertNull(PkuCalculator.gramsForOneExchange(0.4))
    }
}
