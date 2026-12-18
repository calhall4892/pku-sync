package uk.pku.exchangepku.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.CatalogFoodItem
import uk.pku.exchangepku.domain.CatalogUnitType
import uk.pku.exchangepku.domain.FoodSearchCandidate
import uk.pku.exchangepku.domain.FoodLookupProvider
import uk.pku.exchangepku.domain.PkuExchangeCalculator
import uk.pku.exchangepku.domain.ServingNormalizer
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Tier 2 FoodLookupProvider backed by the free, open UK Open Food Facts v2 API.
 * Supplies barcode lookups, UK supermarket text search, ingredient-level Aspartame (E951)
 * and Gelatine detection, plus actual back-of-pack nutrition label photos for verification.
 */
class OpenFoodFactsProvider(
    private val engine: PkuExchangeCalculator = PkuExchangeCalculator.default,
    private val client: OkHttpClient = defaultHttpClient()
) : FoodLookupProvider {

    override val providerId: String = "OPEN_FOOD_FACTS"
    override val priority: Int = 50

    companion object {
        private const val USER_AGENT = "ExchangePKU-Android/2.0 (UK PKU Open Source; https://github.com/exchangepku)"
        private const val FIELDS = "code,product_name,brands,nutriments,ingredients_text_en,ingredients_text,additives_tags,image_nutrition_url,serving_size,serving_quantity"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val aspartameRegex = Regex("""\b(aspartame|e\s*951|phenylalanine)\b""", RegexOption.IGNORE_CASE)
        private val gelatineRegex = Regex("""\b(gelatine?|e\s*428)\b""", RegexOption.IGNORE_CASE)
        private val liquidHintRegex = Regex("""\b(ml|litre|liter|drink|milk|juice|cola|soda|water|squash|cordial|sauce)\b""", RegexOption.IGNORE_CASE)

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        fun parseProductResponse(
            rawJson: String,
            engine: PkuExchangeCalculator = PkuExchangeCalculator.default
        ): FoodSearchCandidate? {
            return runCatching {
                val root = json.parseToJsonElement(rawJson).jsonObject
                val status = root["status"]?.jsonPrimitive?.intOrNull ?: 0
                if (status != 1) return null
                val productObj = root["product"]?.jsonObject ?: return null
                parseProductObject(productObj, engine)
            }.getOrNull()
        }

        fun parseSearchResponse(
            rawJson: String,
            engine: PkuExchangeCalculator = PkuExchangeCalculator.default
        ): List<FoodSearchCandidate> {
            return runCatching {
                val root = json.parseToJsonElement(rawJson).jsonObject
                val products = root["products"]?.jsonArray ?: return emptyList()
                products.mapNotNull { elem ->
                    (elem as? JsonObject)?.let { parseProductObject(it, engine) }
                }
            }.getOrDefault(emptyList())
        }

        private fun parseProductObject(
            obj: JsonObject,
            engine: PkuExchangeCalculator
        ): FoodSearchCandidate? {
            val code = obj.stringField("code").trim()
            val name = obj.stringField("product_name").trim()
            if (name.isEmpty()) return null
            val brand = obj.stringField("brands").split(",").firstOrNull()?.trim().orEmpty()
            val fullName = "$brand $name".trim()

            val nutriments = obj["nutriments"] as? JsonObject
            val protein100 = nutriments?.doubleField("proteins_100g")
                ?: nutriments?.doubleField("proteins")
                ?: 0.0
            val kcal100 = nutriments?.doubleField("energy-kcal_100g")
                ?: nutriments?.doubleField("energy-kcal")
                ?: nutriments?.doubleField("energy-kj_100g")?.let { it / 4.184 }
                ?: 0.0
            val carbs100 = nutriments?.doubleField("carbohydrates_100g")
                ?: nutriments?.doubleField("carbohydrates")
                ?: 0.0
            val fat100 = nutriments?.doubleField("fat_100g")
                ?: nutriments?.doubleField("fat")
                ?: 0.0

            val ingredients = obj.stringField("ingredients_text_en").ifBlank {
                obj.stringField("ingredients_text")
            }.trim()

            val additives = (obj["additives_tags"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.content?.lowercase() }
                .orEmpty()

            val hasAspartame = additives.any { it.contains("e951") || it.contains("aspartame") } ||
                aspartameRegex.containsMatchIn(ingredients) ||
                aspartameRegex.containsMatchIn(fullName)

            val hasGelatine = additives.any { it.contains("e428") || it.contains("gelatin") } ||
                gelatineRegex.containsMatchIn(ingredients)

            val servingSizeStr = obj.stringField("serving_size").trim()
            val servingQtyRaw = obj.doubleField("serving_quantity")
            val parsedServing = ServingNormalizer.normalize(servingSizeStr)
            val defaultAmount = when {
                servingQtyRaw != null && servingQtyRaw > 0.0 -> servingQtyRaw
                parsedServing != null && parsedServing.amount > 0.0 -> parsedServing.amount
                else -> 100.0
            }
            val isLiquid = (parsedServing?.unit == uk.pku.exchangepku.domain.MeasurementUnit.MILLILITERS) ||
                liquidHintRegex.containsMatchIn("$name $servingSizeStr")
            val unitType = if (isLiquid) CatalogUnitType.MILLILITERS else CatalogUnitType.GRAMS
            val servingLabel = servingSizeStr.ifBlank {
                if (isLiquid) "${defaultAmount.toInt()}ml" else "${defaultAmount.toInt()}g"
            }

            // Detect if scanned barcode belongs to a known PKU substitute
            val category = if (engine.isLikelySubstitute(fullName)) {
                CatalogCategory.PROTEIN_SUBSTITUTE
            } else {
                CatalogCategory.PACKAGED_GENERAL
            }

            val nutritionImageUrl = obj.stringField("image_nutrition_url").takeIf { it.startsWith("http") }
            val id = if (code.isNotEmpty()) "off_$code" else "off_${fullName.hashCode()}"

            val item = CatalogFoodItem(
                id = id,
                name = name,
                brand = brand,
                barcode = code.ifEmpty { null },
                category = category,
                unitType = unitType,
                defaultServingAmount = defaultAmount,
                servingLabel = servingLabel,
                proteinPer100g = protein100.coerceAtLeast(0.0),
                proteinPerServing = (protein100 * (defaultAmount / 100.0)).coerceAtLeast(0.0),
                kcalPer100g = kcal100.coerceAtLeast(0.0),
                carbsPer100g = carbs100.coerceAtLeast(0.0),
                fatPer100g = fat100.coerceAtLeast(0.0),
                hasAspartame = hasAspartame,
                hasGelatine = hasGelatine,
                searchKeywords = "$brand $name $code".lowercase()
            )

            return FoodSearchCandidate(
                id = id,
                barcode = code.ifEmpty { null },
                name = name,
                brand = brand,
                providerId = "OPEN_FOOD_FACTS",
                catalogItem = item,
                nutritionImageUrl = nutritionImageUrl,
                ingredientsText = ingredients.ifBlank { null }
            )
        }

        private fun JsonObject.stringField(key: String): String =
            (this[key] as? JsonPrimitive)?.content.orEmpty()

        private fun JsonObject.doubleField(key: String): Double? =
            (this[key] as? JsonPrimitive)?.doubleOrNull
                ?: (this[key] as? JsonPrimitive)?.content?.replace(',', '.')?.toDoubleOrNull()
    }

    override suspend fun lookupBarcode(barcode: String): FoodSearchCandidate? = withContext(Dispatchers.IO) {
        val clean = barcode.trim().filter { it.isDigit() }
        if (clean.length < 6) return@withContext null

        val url = "https://uk.openfoodfacts.org/api/v2/product/$clean.json?fields=$FIELDS"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                parseProductResponse(body, engine)
            }
        }.getOrNull()
    }

    override suspend fun searchByQuery(query: String, limit: Int): List<FoodSearchCandidate> =
        withContext(Dispatchers.IO) {
            val clean = query.trim().lowercase()
            if (clean.length < 2) return@withContext emptyList()
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "https://uk.openfoodfacts.org/cgi/search.pl?search_terms=$encoded&search_simple=1&action=process&json=1&page_size=$limit&fields=$FIELDS"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    parseSearchResponse(body, engine)
                }
            }.getOrDefault(emptyList())
        }
}
