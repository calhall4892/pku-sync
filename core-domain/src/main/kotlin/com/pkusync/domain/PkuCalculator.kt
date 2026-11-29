package com.pkusync.domain

import kotlin.math.max

/**
 * Pure Kotlin NHS / NSPKU exchange and gym protein calculation façade.
 * Delegates per-item classification and weight-based Amber/Green/ACBS rules to [PkuExchangeCalculator].
 * Zero Android dependencies — ready for Kotlin Multiplatform (KMP) iOS & Standalone expansion.
 */
object PkuCalculator {

    /** Standard UK NHS / NSPKU definition: 1 exchange = 50mg Phenylalanine ≈ 1g natural protein. */
    const val MG_PHE_PER_EXCHANGE = 50.0

    fun isLikelyPkuSubstitute(
        foodName: String,
        engine: PkuExchangeCalculator = PkuExchangeCalculator.default
    ): Boolean = engine.isLikelySubstitute(foodName)

    fun normalizeOverrideKey(foodName: String): String {
        return foodName.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    /**
     * Computes residual Phe exchanges from GMP-based protein substitutes
     * (e.g. Vitaflo PKU sphere 20: 36mg Phe powder / 30mg Phe liquid).
     */
    fun calculateGmpResidualExchanges(settings: UserSettings): Double {
        if (settings.gmpPreset == GmpPreset.OFF || settings.gmpDailyServings <= 0) {
            return 0.0
        }
        val totalPheMg = settings.effectivePheMgPerGmpServing() * settings.gmpDailyServings
        return (totalPheMg / MG_PHE_PER_EXCHANGE).coerceAtLeast(0.0)
    }

    /**
     * NSPKU Ready Reckoner helper:
     * Weight of food (g) for 1 exchange = 100 / proteinPer100g.
     * Returns null if protein is < 0.5g per 100g (exchange-free threshold).
     */
    fun gramsForOneExchange(proteinPer100g: Double): Double? {
        if (proteinPer100g < 0.5) return null
        return 100.0 / proteinPer100g
    }

    fun calculateDailySummary(
        dateIso: String,
        rawItems: List<FoodItemEntry>,
        settings: UserSettings,
        manualAdjustmentExchanges: Double = 0.0,
        foodOverrides: Map<String, FoodClassification> = emptyMap(),
        primarySource: DataSourceType = DataSourceType.HEALTH_CONNECT,
        engine: PkuExchangeCalculator = PkuExchangeCalculator.default
    ): DailyNutritionSummary {
        val evaluatedItems = rawItems.map { item ->
            val overrideKey = normalizeOverrideKey(item.name)
            val override = foodOverrides[overrideKey]
            val result = engine.evaluateItem(
                item = item,
                settings = settings,
                userOverride = override
            )
            item.copy(
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                calories = item.calories.coerceAtLeast(0.0),
                classification = result.classification,
                calculatedExchanges = result.exchanges,
                evaluation = result
            )
        }

        val meals = MealSlot.orderedSlots.map { slot ->
            val slotItems = evaluatedItems.filter { it.mealSlot == slot }
            val naturalProtein = slotItems.sumOf { it.evaluation?.naturalProteinGrams ?: 0.0 }
            val substituteProtein = slotItems.sumOf { it.evaluation?.substituteProteinGrams ?: 0.0 }
            val freeFoodProtein = slotItems
                .filter { it.classification == FoodClassification.NSPKU_FREE }
                .sumOf { it.proteinGrams }
            val totalProtein = naturalProtein + substituteProtein
            val totalCalories = slotItems.sumOf { it.calories }
            val slotExchanges = slotItems.sumOf { it.exchanges }

            MealBreakdown(
                mealSlot = slot,
                totalProteinGrams = totalProtein,
                naturalProteinGrams = naturalProtein,
                substituteProteinGrams = substituteProtein,
                freeFoodProteinGrams = freeFoodProtein,
                exchanges = slotExchanges,
                calories = totalCalories,
                items = slotItems
            )
        }

        val naturalProteinTotal = meals.sumOf { it.naturalProteinGrams }
        val substituteProteinTotal = meals.sumOf { it.substituteProteinGrams }
        val freeFoodProteinTotal = meals.sumOf { it.freeFoodProteinGrams }
        val totalGymProtein = naturalProteinTotal + substituteProteinTotal
        val totalCalories = meals.sumOf { it.calories }

        val naturalExchanges = meals.sumOf { it.exchanges }
        val gmpResidualExchanges = calculateGmpResidualExchanges(settings)
        val totalExchangesUsed = max(
            0.0,
            naturalExchanges + gmpResidualExchanges + manualAdjustmentExchanges
        )
        val exchangesRemaining = settings.dailyExchangeLimit - totalExchangesUsed
        val hasPerFoodDetail = evaluatedItems.any { !it.isAggregatedMealSummary }

        return DailyNutritionSummary(
            dateIso = dateIso,
            naturalProteinGrams = naturalProteinTotal,
            substituteProteinGrams = substituteProteinTotal,
            freeFoodProteinGrams = freeFoodProteinTotal,
            totalGymProteinGrams = totalGymProtein,
            totalCalories = totalCalories,
            naturalExchanges = naturalExchanges,
            gmpResidualExchanges = gmpResidualExchanges,
            manualAdjustmentExchanges = manualAdjustmentExchanges,
            totalExchangesUsed = totalExchangesUsed,
            exchangesRemaining = exchangesRemaining,
            dailyExchangeLimit = settings.dailyExchangeLimit,
            dailyGymProteinTarget = settings.dailyGymProteinTarget,
            meals = meals,
            allFoodItems = evaluatedItems,
            hasPerFoodDetail = hasPerFoodDetail,
            primarySource = primarySource,
            rulesetVersion = engine.ruleset.schemaVersion
        )
    }
}
