package com.pkusync.domain

import kotlin.math.max

/**
 * Pure Kotlin NHS / NSPKU exchange and gym protein calculation engine.
 * Designed with zero Android dependencies so it can become a shared
 * Kotlin Multiplatform (KMP) module for future iOS & Standalone apps.
 */
object PkuCalculator {

    /** Standard UK NHS / NSPKU definition: 1 exchange = 50mg Phenylalanine ≈ 1g natural protein. */
    const val MG_PHE_PER_EXCHANGE = 50.0

    private val substituteKeywords = listOf(
        "pku air",
        "pkuair",
        "pku sphere",
        "pkusphere",
        "pku cooler",
        "pkucooler",
        "pku express",
        "pku gel",
        "pku explore",
        "pku squeeze",
        "pku easy",
        "lophlex",
        "glytactin",
        "phenex",
        "phenyl-free",
        "xp maxamum",
        "protein substitute"
    )

    fun isLikelyPkuSubstitute(foodName: String): Boolean {
        val normalized = foodName.trim().lowercase()
        if (normalized.isEmpty()) return false
        return substituteKeywords.any { keyword -> normalized.contains(keyword) }
    }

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
     * NSPKU Ready Reckoner helper for future standalone / quick-check features:
     * Weight of food (g) for 1 exchange = 100 / proteinPer100g.
     * Returns null if protein is < 0.5g per 100g (typically very low protein / check dietitian guidance).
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
        primarySource: DataSourceType = DataSourceType.HEALTH_CONNECT
    ): DailyNutritionSummary {
        val gramsPerEx = settings.gramsPerExchange.takeIf { it > 0.0 } ?: 1.0

        val classifiedItems = rawItems.map { item ->
            val overrideKey = normalizeOverrideKey(item.name)
            val resolvedClassification = foodOverrides[overrideKey]
                ?: when {
                    item.classification == FoodClassification.NSPKU_FREE -> FoodClassification.NSPKU_FREE
                    item.classification == FoodClassification.SUBSTITUTE -> FoodClassification.SUBSTITUTE
                    item.mealSlot.isSubstituteSlot -> FoodClassification.SUBSTITUTE
                    !item.isAggregatedMealSummary && isLikelyPkuSubstitute(item.name) -> FoodClassification.SUBSTITUTE
                    else -> FoodClassification.NATURAL
                }
            item.copy(
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                calories = item.calories.coerceAtLeast(0.0),
                classification = resolvedClassification
            )
        }

        val meals = MealSlot.orderedSlots.map { slot ->
            val slotItems = classifiedItems.filter { it.mealSlot == slot }
            val naturalProtein = slotItems
                .filter { it.classification == FoodClassification.NATURAL }
                .sumOf { it.proteinGrams }
            val substituteProtein = slotItems
                .filter { it.classification == FoodClassification.SUBSTITUTE }
                .sumOf { it.proteinGrams }
            val freeFoodProtein = slotItems
                .filter { it.classification == FoodClassification.NSPKU_FREE }
                .sumOf { it.proteinGrams }
            val totalProtein = naturalProtein + substituteProtein + freeFoodProtein
            val totalCalories = slotItems.sumOf { it.calories }
            val slotExchanges = naturalProtein / gramsPerEx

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
        val totalGymProtein = naturalProteinTotal + substituteProteinTotal + freeFoodProteinTotal
        val totalCalories = meals.sumOf { it.calories }

        val naturalExchanges = naturalProteinTotal / gramsPerEx
        val gmpResidualExchanges = calculateGmpResidualExchanges(settings)
        val totalExchangesUsed = max(
            0.0,
            naturalExchanges + gmpResidualExchanges + manualAdjustmentExchanges
        )
        val exchangesRemaining = settings.dailyExchangeLimit - totalExchangesUsed
        val hasPerFoodDetail = classifiedItems.any { !it.isAggregatedMealSummary }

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
            allFoodItems = classifiedItems,
            hasPerFoodDetail = hasPerFoodDetail,
            primarySource = primarySource
        )
    }
}
