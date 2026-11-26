package com.pkusync.data

import com.pkusync.domain.DataSourceType
import com.pkusync.domain.FoodClassification
import com.pkusync.domain.FoodItemEntry
import com.pkusync.domain.MealSlot
import com.pkusync.domain.PkuCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.time.LocalDate

sealed class MfpFetchResult {
    data class Success(val items: List<FoodItemEntry>) : MfpFetchResult()
    data class Unavailable(val reason: String) : MfpFetchResult()
}

/**
 * Optional Per-Food data provider that reads a user's public MyFitnessPal web diary.
 * Because MFP writes meal-level totals to Health Connect, this optional parser unlocks
 * item-by-item protein and exchange breakdown while keeping Health Connect as the primary fallback.
 */
object MfpDiaryParser {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 10 Fold) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    suspend fun fetchDiaryForDate(username: String, date: LocalDate): MfpFetchResult =
        withContext(Dispatchers.IO) {
            val cleanUser = username.trim()
            if (cleanUser.isEmpty()) {
                return@withContext MfpFetchResult.Unavailable("No MFP username configured")
            }
            val url = "https://www.myfitnesspal.com/food/diary/$cleanUser?date=$date"
            try {
                val response = Jsoup.connect(url)
                    .userAgent(USER_AGENT)
                    .timeout(10_000)
                    .ignoreHttpErrors(true)
                    .execute()

                if (response.statusCode() != 200) {
                    return@withContext MfpFetchResult.Unavailable(
                        "MFP diary returned HTTP ${response.statusCode()} (check public sharing setting)"
                    )
                }

                val html = response.body()
                if (html.contains("This Diary is Private", ignoreCase = true) ||
                    html.contains("This Food Diary is Private", ignoreCase = true)
                ) {
                    return@withContext MfpFetchResult.Unavailable(
                        "MFP diary is private — set Diary Sharing to Public in MFP Web Settings"
                    )
                }

                val items = parseDiaryHtml(html)
                MfpFetchResult.Success(items)
            } catch (e: Exception) {
                MfpFetchResult.Unavailable("Could not reach MFP diary: ${e.message ?: "network error"}")
            }
        }

    /**
     * Pure HTML parser (unit-tested offline).
     * Dynamically locates the Protein and Calories column indices from the MFP header row,
     * since MFP lets users customize their displayed nutrient columns.
     */
    fun parseDiaryHtml(html: String): List<FoodItemEntry> {
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.table0")
            ?: doc.selectFirst("table#diary-table")
            ?: return emptyList()

        val rows = table.select("tr")
        if (rows.isEmpty()) return emptyList()

        var proteinColIndex = -1
        var caloriesColIndex = -1
        var currentMealSlot: MealSlot? = null
        val results = mutableListOf<FoodItemEntry>()

        for ((rowIndex, row) in rows.withIndex()) {
            val cells = row.select("td, th")
            if (cells.isEmpty()) continue

            // Detect meal header row (e.g., <tr class="meal_header"> with column headers in first meal)
            if (row.hasClass("meal_header")) {
                val mealTitle = cells.firstOrNull()?.text()?.trim().orEmpty()
                if (mealTitle.isNotEmpty()) {
                    currentMealSlot = mapMfpHeaderToSlot(mealTitle)
                }
                // First meal header row in MFP also carries the column names (Calories, Carbs, Fat, Protein, ...)
                if (proteinColIndex < 0 && cells.size > 1) {
                    cells.forEachIndexed { colIdx, cell ->
                        val headerText = cell.text().trim().lowercase()
                        if (headerText.contains("protein")) {
                            proteinColIndex = colIdx
                        } else if (headerText.contains("calories") || headerText.contains("kcal")) {
                            caloriesColIndex = colIdx
                        }
                    }
                }
                continue
            }

            // Skip summary/footer rows
            if (row.hasClass("bottom") || row.hasClass("total") || row.hasClass("spacer")) {
                continue
            }

            val slot = currentMealSlot ?: continue
            val firstCell = row.selectFirst("td.first") ?: cells.firstOrNull() ?: continue
            val foodName = firstCell.text().trim()
            if (foodName.isEmpty() ||
                foodName.equals("Add Food", ignoreCase = true) ||
                foodName.equals("Totals", ignoreCase = true) ||
                foodName.equals("Your Daily Goal", ignoreCase = true) ||
                foodName.equals("Remaining", ignoreCase = true)
            ) {
                continue
            }

            // Ensure we have valid numeric columns (default MFP order: 0=Food, 1=Calories, 2=Carbs, 3=Fat, 4=Protein)
            val resolvedCaloriesIdx = if (caloriesColIndex >= 0) caloriesColIndex else 1
            val resolvedProteinIdx = if (proteinColIndex >= 0) proteinColIndex else 4

            if (cells.size <= resolvedProteinIdx) continue

            val protein = parseNumericCell(cells[resolvedProteinIdx].text()) ?: continue
            val calories = cells.getOrNull(resolvedCaloriesIdx)?.text()?.let { parseNumericCell(it) } ?: 0.0

            val isSub = slot.isSubstituteSlot || PkuCalculator.isLikelyPkuSubstitute(foodName)

            results.add(
                FoodItemEntry(
                    id = "mfp_${rowIndex}_${foodName.hashCode()}",
                    name = foodName,
                    mealSlot = slot,
                    proteinGrams = protein,
                    calories = calories,
                    classification = if (isSub) FoodClassification.SUBSTITUTE else FoodClassification.NATURAL,
                    source = DataSourceType.MFP_PUBLIC_DIARY,
                    isAggregatedMealSummary = false
                )
            )
        }

        return results
    }

    private fun mapMfpHeaderToSlot(header: String): MealSlot {
        val lower = header.trim().lowercase()
        return when {
            lower.contains("breakfast") -> MealSlot.BREAKFAST
            lower.contains("lunch") -> MealSlot.LUNCH
            lower.contains("dinner") -> MealSlot.DINNER
            lower.contains("snack") -> MealSlot.SNACKS
            else -> MealSlot.PKU_SUBSTITUTES
        }
    }

    private fun parseNumericCell(raw: String): Double? {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace("g", "", ignoreCase = true)
            .replace("kcal", "", ignoreCase = true)
            .trim()
        // MFP sometimes renders "12 g" or "12\n12" inside mobile/desktop spans — take first numeric token
        val match = Regex("^[+-]?\\d+(\\.\\d+)?").find(cleaned)
        return match?.value?.toDoubleOrNull()
    }
}
