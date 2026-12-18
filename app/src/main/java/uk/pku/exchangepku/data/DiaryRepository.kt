package uk.pku.exchangepku.data

import uk.pku.exchangepku.data.local.DiaryEntryEntity
import uk.pku.exchangepku.data.local.ExchangePkuDatabase
import uk.pku.exchangepku.data.local.FoodProductEntity
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.CatalogUnitType
import uk.pku.exchangepku.domain.ConfidenceLevel
import uk.pku.exchangepku.domain.DailyNutritionSummary
import uk.pku.exchangepku.domain.DataSourceType
import uk.pku.exchangepku.domain.FoodClassification
import uk.pku.exchangepku.domain.FoodItemEntry
import uk.pku.exchangepku.domain.FuzzyFoodMatcher
import uk.pku.exchangepku.domain.ItemExchangeResult
import uk.pku.exchangepku.domain.MealSlot
import uk.pku.exchangepku.domain.MeasurementUnit
import uk.pku.exchangepku.domain.PkuCalculator
import uk.pku.exchangepku.domain.PkuExchangeCalculator
import uk.pku.exchangepku.domain.RuleApplied
import uk.pku.exchangepku.domain.UserSettings
import java.time.LocalDate
import java.util.UUID

class DiaryRepository(
    private val database: ExchangePkuDatabase,
    private val engine: PkuExchangeCalculator = PkuExchangeCalculator.default
) {

    suspend fun searchFoods(query: String, categoryFilter: CatalogCategory? = null): List<FoodProductEntity> {
        val dao = database.foodProductDao()
        val allActive = if (categoryFilter != null) {
            dao.getByCategory(categoryFilter.name)
        } else {
            dao.getAllActive()
        }
        val searchables = allActive.map { entity ->
            FuzzyFoodMatcher.SearchableItem(
                item = entity,
                name = entity.name,
                brand = entity.brand,
                keywords = "${entity.searchKeywords} ${entity.barcode.orEmpty()}",
                isFavorite = entity.isFavorite,
                lastUsedEpochMs = entity.lastUsedEpochMs
            )
        }
        return FuzzyFoodMatcher.rankMatches(
            query = query,
            candidates = searchables,
            limit = 50
        )
    }

    suspend fun logCatalogProduct(
        dateIso: String,
        mealSlot: MealSlot,
        product: FoodProductEntity,
        servingQuantity: Double,
        settings: UserSettings
    ): DiaryEntryEntity {
        val catalogItem = product.toCatalogFoodItem()
        val eval = engine.evaluateCatalogItem(catalogItem, servingQuantity, settings)

        val scale = if (catalogItem.unitType == CatalogUnitType.SERVING) {
            servingQuantity
        } else {
            servingQuantity / 100.0
        }
        val kcal = if (catalogItem.unitType == CatalogUnitType.SERVING) {
            catalogItem.kcalPerServing * servingQuantity
        } else {
            catalogItem.kcalPer100g * scale
        }
        val carbs = if (catalogItem.unitType == CatalogUnitType.SERVING) {
            catalogItem.carbsPerServing * servingQuantity
        } else {
            catalogItem.carbsPer100g * scale
        }
        val fat = if (catalogItem.unitType == CatalogUnitType.SERVING) {
            catalogItem.fatPerServing * servingQuantity
        } else {
            catalogItem.fatPer100g * scale
        }

        val resolvedSlot = if (catalogItem.category == CatalogCategory.PROTEIN_SUBSTITUTE) {
            MealSlot.PKU_SUBSTITUTES
        } else {
            mealSlot
        }

        val unitSuffix = when (catalogItem.unitType) {
            CatalogUnitType.GRAMS -> "${formatQty(servingQuantity)}g"
            CatalogUnitType.MILLILITERS -> "${formatQty(servingQuantity)}ml"
            CatalogUnitType.SERVING -> "${formatQty(servingQuantity)} × ${catalogItem.servingLabel}"
        }
        val labelName = buildString {
            if (product.brand.isNotBlank() &&
                !product.brand.startsWith("NSPKU", ignoreCase = true) &&
                !product.name.contains(product.brand, ignoreCase = true)
            ) {
                append(product.brand).append(" ")
            }
            append(product.name)
            append(" (").append(unitSuffix).append(")")
        }

        val now = System.currentTimeMillis()
        val entry = DiaryEntryEntity(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            mealSlot = resolvedSlot.name,
            foodProductId = product.id,
            displayName = labelName,
            servingAmount = servingQuantity,
            servingUnit = catalogItem.unitType.name,
            exchanges = eval.exchanges,
            naturalProteinGrams = eval.naturalProteinGrams,
            substituteProteinGrams = eval.substituteProteinGrams,
            kcal = kcal.coerceAtLeast(0.0),
            carbsGrams = carbs.coerceAtLeast(0.0),
            fatGrams = fat.coerceAtLeast(0.0),
            classification = eval.classification.name,
            ruleApplied = eval.ruleApplied.name,
            ruleExplanation = eval.ruleExplanation,
            confidenceLevel = eval.confidenceLevel.name,
            warningsJoined = eval.warnings.joinToString("\n"),
            updatedAtEpochMs = now
        )

        database.diaryEntryDao().upsert(entry)
        database.foodProductDao().markUsed(product.id, now)
        return entry
    }

    suspend fun addCustomFoodAndLog(
        dateIso: String,
        mealSlot: MealSlot,
        name: String,
        brand: String,
        proteinPer100g: Double,
        kcalPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        servingGrams: Double,
        settings: UserSettings,
        barcode: String? = null,
        hasAspartame: Boolean = false,
        hasGelatine: Boolean = false
    ): DiaryEntryEntity {
        val now = System.currentTimeMillis()
        val cleanBarcode = barcode?.trim()?.filter { it.isDigit() }?.takeIf { it.length >= 6 }
        val product = FoodProductEntity(
            id = if (cleanBarcode != null) "custom_bc_$cleanBarcode" else "custom_${UUID.randomUUID()}",
            barcode = cleanBarcode,
            name = name.trim(),
            brand = brand.trim(),
            source = "USER_CUSTOM",
            category = CatalogCategory.PACKAGED_GENERAL.name,
            unitType = CatalogUnitType.GRAMS.name,
            defaultServingAmount = servingGrams.coerceAtLeast(1.0),
            servingLabel = "${formatQty(servingGrams)}g",
            proteinPer100g = proteinPer100g.coerceAtLeast(0.0),
            kcalPer100g = kcalPer100g.coerceAtLeast(0.0),
            carbsPer100g = carbsPer100g.coerceAtLeast(0.0),
            fatPer100g = fatPer100g.coerceAtLeast(0.0),
            hasAspartame = hasAspartame,
            hasGelatine = hasGelatine,
            searchKeywords = "$brand $name ${cleanBarcode.orEmpty()} custom".lowercase(),
            lastUsedEpochMs = now,
            updatedAtEpochMs = now
        )
        database.foodProductDao().upsert(product)
        return logCatalogProduct(dateIso, mealSlot, product, servingGrams, settings)
    }

    suspend fun deleteDiaryEntry(entryId: String) {
        database.diaryEntryDao().softDelete(entryId, System.currentTimeMillis())
    }

    suspend fun buildSummariesForLast7Days(
        todayDate: LocalDate,
        settings: UserSettings,
        manualAdjustments: Map<String, Double>,
        foodOverrides: Map<String, FoodClassification>
    ): List<DailyNutritionSummary> {
        val startDate = todayDate.minusDays(6)
        val entries = database.diaryEntryDao().getForDateRange(startDate.toString(), todayDate.toString())
        val byDate = entries.groupBy { it.dateIso }

        return (0L..6L).map { offset ->
            val date = startDate.plusDays(offset)
            val dateIso = date.toString()
            val dayItems = byDate[dateIso].orEmpty().map { it.toFoodItemEntry() }
            PkuCalculator.calculateDailySummary(
                dateIso = dateIso,
                rawItems = dayItems,
                settings = settings,
                manualAdjustmentExchanges = manualAdjustments[dateIso] ?: 0.0,
                foodOverrides = foodOverrides,
                primarySource = DataSourceType.LOCAL_DIARY,
                engine = engine
            )
        }.reversed()
    }

    private fun DiaryEntryEntity.toFoodItemEntry(): FoodItemEntry {
        val slot = MealSlot.entries.firstOrNull { it.name == mealSlot } ?: MealSlot.LUNCH
        val cls = FoodClassification.entries.firstOrNull { it.name == classification } ?: FoodClassification.NATURAL
        val rule = RuleApplied.entries.firstOrNull { it.name == ruleApplied } ?: RuleApplied.STANDARD_PROTEIN_FALLBACK
        val conf = ConfidenceLevel.entries.firstOrNull { it.name == confidenceLevel } ?: ConfidenceLevel.HIGH
        val unit = if (servingUnit == CatalogUnitType.MILLILITERS.name) MeasurementUnit.MILLILITERS else MeasurementUnit.GRAMS
        val warnings = warningsJoined.lines().filter { it.isNotBlank() }

        val eval = ItemExchangeResult(
            exchanges = exchanges,
            naturalProteinGrams = naturalProteinGrams,
            substituteProteinGrams = substituteProteinGrams,
            classification = cls,
            ruleApplied = rule,
            ruleExplanation = ruleExplanation,
            confidenceLevel = conf,
            parsedWeightGrams = if (servingUnit != CatalogUnitType.SERVING.name) servingAmount else null,
            parsedUnit = unit,
            warnings = warnings
        )

        return FoodItemEntry(
            id = id,
            name = displayName,
            mealSlot = slot,
            proteinGrams = naturalProteinGrams + substituteProteinGrams,
            calories = kcal,
            carbsGrams = carbsGrams,
            fatGrams = fatGrams,
            servingAmount = if (servingUnit != CatalogUnitType.SERVING.name) servingAmount else null,
            servingUnit = unit,
            classification = cls,
            source = DataSourceType.LOCAL_DIARY,
            isAggregatedMealSummary = false,
            calculatedExchanges = exchanges,
            evaluation = eval
        )
    }

    private fun formatQty(v: Double): String =
        if (kotlin.math.abs(v - v.toLong()) < 0.01) v.toLong().toString() else String.format(java.util.Locale.UK, "%.1f", v)
}
