package uk.pku.exchangepku.domain

enum class MealSlot(val displayName: String, val isSubstituteSlot: Boolean = false) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACKS("Snacks"),
    PKU_SUBSTITUTES("Protein Substitutes", isSubstituteSlot = true);

    companion object {
        val orderedSlots: List<MealSlot> = listOf(
            BREAKFAST,
            LUNCH,
            DINNER,
            SNACKS,
            PKU_SUBSTITUTES
        )
    }
}

enum class DataSourceType(val label: String) {
    LOCAL_DIARY("ExchangePKU Diary"),
    HEALTH_CONNECT("Health Connect"),
    MERGED("Diary + Health Connect")
}

enum class BreakdownMode(val label: String) {
    PER_MEAL("Per Meal"),
    PER_FOOD("Per Food")
}

enum class GmpPreset(val label: String, val pheMgPerServing: Double) {
    OFF("Off (dietitian-adjusted / 0 ex)", 0.0),
    SPHERE_20_POWDER_36MG("PKU sphere 20 Powder (36mg Phe)", 36.0),
    SPHERE_20_LIQUID_30MG("PKU sphere 20 Liquid (30mg Phe)", 30.0),
    CUSTOM("Custom mg Phe per serving", 0.0)
}

enum class FoodClassification(val label: String) {
    NATURAL("Natural (Exchanges)"),
    SUBSTITUTE("Protein Substitute"),
    NSPKU_FREE("Exchange-Free")
}

data class FoodItemEntry(
    val id: String,
    val name: String,
    val mealSlot: MealSlot,
    val proteinGrams: Double,
    val calories: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val servingAmount: Double? = null,
    val servingUnit: MeasurementUnit? = null,
    val classification: FoodClassification = if (mealSlot.isSubstituteSlot) {
        FoodClassification.SUBSTITUTE
    } else {
        FoodClassification.NATURAL
    },
    val source: DataSourceType = DataSourceType.LOCAL_DIARY,
    val isAggregatedMealSummary: Boolean = false,
    val calculatedExchanges: Double? = null,
    val evaluation: ItemExchangeResult? = null
) {
    val exchanges: Double
        get() = calculatedExchanges ?: evaluation?.exchanges ?: if (classification == FoodClassification.NATURAL) {
            proteinGrams.coerceAtLeast(0.0)
        } else {
            0.0
        }
}

data class MealBreakdown(
    val mealSlot: MealSlot,
    val totalProteinGrams: Double,
    val naturalProteinGrams: Double,
    val substituteProteinGrams: Double,
    val freeFoodProteinGrams: Double,
    val exchanges: Double,
    val calories: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val items: List<FoodItemEntry>
)

data class UserSettings(
    val dailyExchangeLimit: Double = 12.0,
    val dailyProteinTargetGrams: Double = 80.0,
    val showFullMacros: Boolean = false,
    val dailyCaloriesTarget: Double = 2200.0,
    val dailyCarbsTargetGrams: Double = 280.0,
    val dailyFatTargetGrams: Double = 70.0,
    val gramsPerExchange: Double = 1.0,
    val gmpPreset: GmpPreset = GmpPreset.OFF,
    val gmpDailyServings: Int = 0,
    val customGmpPheMgPerServing: Double = 36.0,
    val breakdownMode: BreakdownMode = BreakdownMode.PER_FOOD,
    val useBimdgRounding: Boolean = false,
    val healthConnectWriteEnabled: Boolean = false,
    val healthConnectReadEnabled: Boolean = false,
    val bloodPheTargetMinUmol: Int = 120,
    val bloodPheTargetMaxUmol: Int = 600,
    val experimentalPheEstimatorOptIn: Boolean = false
) {
    fun effectivePheMgPerGmpServing(): Double = when (gmpPreset) {
        GmpPreset.OFF -> 0.0
        GmpPreset.SPHERE_20_POWDER_36MG -> gmpPreset.pheMgPerServing
        GmpPreset.SPHERE_20_LIQUID_30MG -> gmpPreset.pheMgPerServing
        GmpPreset.CUSTOM -> customGmpPheMgPerServing.coerceAtLeast(0.0)
    }
}

data class DailyNutritionSummary(
    val dateIso: String,
    val naturalProteinGrams: Double,
    val substituteProteinGrams: Double,
    val freeFoodProteinGrams: Double,
    val totalProteinGrams: Double,
    val totalCalories: Double,
    val totalCarbsGrams: Double,
    val totalFatGrams: Double,
    val naturalExchanges: Double,
    val gmpResidualExchanges: Double,
    val manualAdjustmentExchanges: Double,
    val totalExchangesUsed: Double,
    val exchangesRemaining: Double,
    val dailyExchangeLimit: Double,
    val dailyProteinTargetGrams: Double,
    val meals: List<MealBreakdown>,
    val allFoodItems: List<FoodItemEntry>,
    val hasPerFoodDetail: Boolean,
    val primarySource: DataSourceType,
    val rulesetVersion: String = ""
) {
    val exchangeProgressFraction: Float
        get() = if (dailyExchangeLimit <= 0.0) 0f else (totalExchangesUsed / dailyExchangeLimit).toFloat()

    val proteinProgressFraction: Float
        get() = if (dailyProteinTargetGrams <= 0.0) 0f else (totalProteinGrams / dailyProteinTargetGrams).toFloat()

    val isOverExchangeLimit: Boolean
        get() = totalExchangesUsed > dailyExchangeLimit

    val isNearExchangeLimit: Boolean
        get() = !isOverExchangeLimit && exchangeProgressFraction >= 0.8f
}
