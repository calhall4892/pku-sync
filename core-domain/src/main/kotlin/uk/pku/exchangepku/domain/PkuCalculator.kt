package uk.pku.exchangepku.domain

import kotlin.math.max

object PkuCalculator {

    const val MG_PHE_PER_EXCHANGE = 50.0

    fun isLikelyPkuSubstitute(
        foodName: String,
        engine: PkuExchangeCalculator = PkuExchangeCalculator.default
    ): Boolean = engine.isLikelySubstitute(foodName)

    fun normalizeOverrideKey(foodName: String): String {
        return foodName.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    fun calculateGmpResidualExchanges(settings: UserSettings): Double {
        if (settings.gmpPreset == GmpPreset.OFF || settings.gmpDailyServings <= 0) {
            return 0.0
        }
        val totalPheMg = settings.effectivePheMgPerGmpServing() * settings.gmpDailyServings
        return (totalPheMg / MG_PHE_PER_EXCHANGE).coerceAtLeast(0.0)
    }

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
        primarySource: DataSourceType = DataSourceType.LOCAL_DIARY,
        engine: PkuExchangeCalculator = PkuExchangeCalculator.default
    ): DailyNutritionSummary {
        val evaluatedItems = rawItems.map { item ->
            val overrideKey = normalizeOverrideKey(item.name)
            val override = foodOverrides[overrideKey]
            val result = if (item.evaluation != null && override == null) {
                item.evaluation
            } else {
                engine.evaluateItem(
                    item = item,
                    settings = settings,
                    userOverride = override
                )
            }
            item.copy(
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                calories = item.calories.coerceAtLeast(0.0),
                carbsGrams = item.carbsGrams.coerceAtLeast(0.0),
                fatGrams = item.fatGrams.coerceAtLeast(0.0),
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
            val totalCarbs = slotItems.sumOf { it.carbsGrams }
            val totalFat = slotItems.sumOf { it.fatGrams }
            val slotExchanges = slotItems.sumOf { it.exchanges }

            MealBreakdown(
                mealSlot = slot,
                totalProteinGrams = totalProtein,
                naturalProteinGrams = naturalProtein,
                substituteProteinGrams = substituteProtein,
                freeFoodProteinGrams = freeFoodProtein,
                exchanges = slotExchanges,
                calories = totalCalories,
                carbsGrams = totalCarbs,
                fatGrams = totalFat,
                items = slotItems
            )
        }

        val naturalProteinTotal = meals.sumOf { it.naturalProteinGrams }
        val substituteProteinTotal = meals.sumOf { it.substituteProteinGrams }
        val freeFoodProteinTotal = meals.sumOf { it.freeFoodProteinGrams }
        val totalProtein = naturalProteinTotal + substituteProteinTotal
        val totalCalories = meals.sumOf { it.calories }
        val totalCarbs = meals.sumOf { it.carbsGrams }
        val totalFat = meals.sumOf { it.fatGrams }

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
            totalProteinGrams = totalProtein,
            totalCalories = totalCalories,
            totalCarbsGrams = totalCarbs,
            totalFatGrams = totalFat,
            naturalExchanges = naturalExchanges,
            gmpResidualExchanges = gmpResidualExchanges,
            manualAdjustmentExchanges = manualAdjustmentExchanges,
            totalExchangesUsed = totalExchangesUsed,
            exchangesRemaining = exchangesRemaining,
            dailyExchangeLimit = settings.dailyExchangeLimit,
            dailyProteinTargetGrams = settings.dailyProteinTargetGrams,
            meals = meals,
            allFoodItems = evaluatedItems,
            hasPerFoodDetail = hasPerFoodDetail,
            primarySource = primarySource,
            rulesetVersion = engine.ruleset.schemaVersion
        )
    }
}
