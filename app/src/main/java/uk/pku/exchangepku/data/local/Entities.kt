package uk.pku.exchangepku.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.CatalogFoodItem
import uk.pku.exchangepku.domain.CatalogUnitType

/**
 * Sync-ready Room entities. Every entity carries a UUID primary key,
 * updatedAtEpochMs, and deletedAtEpochMs tombstone so a funded Cloud Sync
 * backend (Supabase UK eu-west-2) can plug in later with zero schema migration.
 */

@Entity(
    tableName = "food_products",
    indices = [Index(value = ["barcode"]), Index(value = ["name"])]
)
data class FoodProductEntity(
    @PrimaryKey val id: String,
    val barcode: String? = null,
    val name: String,
    val brand: String = "",
    val source: String, // UK_ACBS | NSPKU | OPEN_FOOD_FACTS | COMMERCIAL | USER_CUSTOM
    val category: String, // CatalogCategory.name
    val unitType: String, // CatalogUnitType.name
    val defaultServingAmount: Double = 100.0,
    val servingLabel: String = "100g",
    val proteinPer100g: Double = 0.0,
    val proteinPerServing: Double = 0.0,
    val kcalPer100g: Double = 0.0,
    val carbsPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val kcalPerServing: Double = 0.0,
    val carbsPerServing: Double = 0.0,
    val fatPerServing: Double = 0.0,
    val amberGramsPerExchange: Double? = null,
    val defaultExchangesPerServing: Double? = null,
    val isGmp: Boolean = false,
    val gmpPheMgPerServing: Double = 0.0,
    val hasAspartame: Boolean = false,
    val hasGelatine: Boolean = false,
    val clinicalNote: String = "",
    val searchKeywords: String = "",
    val nutritionImageUrl: String? = null,
    val ingredientsText: String? = null,
    val isFavorite: Boolean = false,
    val lastUsedEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
) {
    fun toCatalogFoodItem(): CatalogFoodItem = CatalogFoodItem(
        id = id,
        name = name,
        brand = brand,
        barcode = barcode,
        category = CatalogCategory.entries.firstOrNull { it.name == category } ?: CatalogCategory.PACKAGED_GENERAL,
        unitType = CatalogUnitType.entries.firstOrNull { it.name == unitType } ?: CatalogUnitType.GRAMS,
        defaultServingAmount = defaultServingAmount,
        servingLabel = servingLabel,
        proteinPer100g = proteinPer100g,
        proteinPerServing = proteinPerServing,
        kcalPer100g = kcalPer100g,
        carbsPer100g = carbsPer100g,
        fatPer100g = fatPer100g,
        kcalPerServing = kcalPerServing,
        carbsPerServing = carbsPerServing,
        fatPerServing = fatPerServing,
        amberGramsPerExchange = amberGramsPerExchange,
        defaultExchangesPerServing = defaultExchangesPerServing,
        isGmp = isGmp,
        gmpPheMgPerServing = gmpPheMgPerServing,
        hasAspartame = hasAspartame,
        hasGelatine = hasGelatine,
        clinicalNote = clinicalNote,
        searchKeywords = searchKeywords
    )

    companion object {
        fun fromCatalogItem(item: CatalogFoodItem, source: String, nowMs: Long = System.currentTimeMillis()): FoodProductEntity =
            FoodProductEntity(
                id = item.id,
                barcode = item.barcode,
                name = item.name,
                brand = item.brand,
                source = source,
                category = item.category.name,
                unitType = item.unitType.name,
                defaultServingAmount = item.defaultServingAmount,
                servingLabel = item.servingLabel,
                proteinPer100g = item.proteinPer100g,
                proteinPerServing = item.proteinPerServing,
                kcalPer100g = item.kcalPer100g,
                carbsPer100g = item.carbsPer100g,
                fatPer100g = item.fatPer100g,
                kcalPerServing = item.kcalPerServing,
                carbsPerServing = item.carbsPerServing,
                fatPerServing = item.fatPerServing,
                amberGramsPerExchange = item.amberGramsPerExchange,
                defaultExchangesPerServing = item.defaultExchangesPerServing,
                isGmp = item.isGmp,
                gmpPheMgPerServing = item.gmpPheMgPerServing,
                hasAspartame = item.hasAspartame,
                hasGelatine = item.hasGelatine,
                clinicalNote = item.clinicalNote,
                searchKeywords = item.searchKeywords,
                updatedAtEpochMs = nowMs
            )
    }
}

@Entity(
    tableName = "diary_entries",
    indices = [Index(value = ["dateIso"]), Index(value = ["foodProductId"])]
)
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val mealSlot: String, // MealSlot.name
    val foodProductId: String? = null,
    val recipeId: String? = null,
    val displayName: String,
    val servingAmount: Double,
    val servingUnit: String, // GRAMS | MILLILITERS | SERVING
    val exchanges: Double,
    val naturalProteinGrams: Double,
    val substituteProteinGrams: Double,
    val kcal: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val classification: String, // FoodClassification.name
    val ruleApplied: String, // RuleApplied.name
    val ruleExplanation: String = "",
    val confidenceLevel: String = "HIGH",
    val warningsJoined: String = "",
    val syncedToHealthConnect: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "blood_phe_records",
    indices = [Index(value = ["sampleDateIso"])]
)
data class BloodPheRecordEntity(
    @PrimaryKey val id: String,
    val sampleDateIso: String,
    val pheUmolPerL: Int,
    val isFasting: Boolean = true,
    val illnessFlag: Boolean = false,
    val activityLevel: String = "NORMAL", // LOW | NORMAL | HIGH_ENDURANCE | RESISTANCE
    val note: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val totalServings: Double = 1.0,
    val totalCookedGrams: Double? = null,
    val notes: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "recipe_ingredients",
    indices = [Index(value = ["recipeId"])]
)
data class RecipeIngredientEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val foodProductId: String? = null,
    val ingredientName: String,
    val amount: Double,
    val unit: String,
    val exchanges: Double,
    val naturalProteinGrams: Double,
    val kcal: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)

@Entity(tableName = "substitute_schedules")
data class SubstituteScheduleEntity(
    @PrimaryKey val id: String,
    val label: String,
    val foodProductId: String,
    val hourOfDay: Int,
    val minuteOfHour: Int,
    val enabled: Boolean = true,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)

@Entity(
    tableName = "substitute_dose_logs",
    indices = [Index(value = ["dateIso"]), Index(value = ["scheduleId"])]
)
data class SubstituteDoseLogEntity(
    @PrimaryKey val id: String,
    val scheduleId: String,
    val dateIso: String,
    val diaryEntryId: String? = null,
    val takenAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deletedAtEpochMs: Long? = null
)
