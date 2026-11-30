package uk.pku.exchangepku.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class CatalogCategory {
    PROTEIN_SUBSTITUTE,
    ACBS_LOW_PROTEIN_FREE,
    ACBS_EXCHANGE_EXCEPTION,
    NSPKU_AMBER,
    NSPKU_GREEN,
    PACKAGED_GENERAL
}

@Serializable
enum class CatalogUnitType {
    GRAMS,
    MILLILITERS,
    SERVING
}

@Serializable
data class UkPkuCatalog(
    @SerialName("catalog_version") val catalogVersion: String,
    @SerialName("last_updated") val lastUpdated: String,
    val source: String,
    val items: List<CatalogFoodItem>
)

@Serializable
data class CatalogFoodItem(
    val id: String,
    val name: String,
    val brand: String = "",
    val barcode: String? = null,
    val category: CatalogCategory,
    @SerialName("unit_type") val unitType: CatalogUnitType = CatalogUnitType.GRAMS,
    @SerialName("default_serving_amount") val defaultServingAmount: Double = 100.0,
    @SerialName("serving_label") val servingLabel: String = "100g",
    @SerialName("protein_per_100g") val proteinPer100g: Double = 0.0,
    @SerialName("protein_per_serving") val proteinPerServing: Double = 0.0,
    @SerialName("kcal_per_100g") val kcalPer100g: Double = 0.0,
    @SerialName("carbs_per_100g") val carbsPer100g: Double = 0.0,
    @SerialName("fat_per_100g") val fatPer100g: Double = 0.0,
    @SerialName("kcal_per_serving") val kcalPerServing: Double = 0.0,
    @SerialName("carbs_per_serving") val carbsPerServing: Double = 0.0,
    @SerialName("fat_per_serving") val fatPerServing: Double = 0.0,
    @SerialName("amber_grams_per_exchange") val amberGramsPerExchange: Double? = null,
    @SerialName("default_exchanges_per_serving") val defaultExchangesPerServing: Double? = null,
    @SerialName("is_gmp") val isGmp: Boolean = false,
    @SerialName("gmp_phe_mg_per_serving") val gmpPheMgPerServing: Double = 0.0,
    @SerialName("has_aspartame") val hasAspartame: Boolean = false,
    @SerialName("has_gelatine") val hasGelatine: Boolean = false,
    @SerialName("clinical_note") val clinicalNote: String = "",
    @SerialName("search_keywords") val searchKeywords: String = ""
)

object UkPkuCatalogLoader {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(rawJson: String): UkPkuCatalog = json.decodeFromString(UkPkuCatalog.serializer(), rawJson)

    fun loadDefault(): UkPkuCatalog {
        val stream = UkPkuCatalogLoader::class.java.getResourceAsStream("/catalog_uk_pku.json")
            ?: error("Missing classpath resource /catalog_uk_pku.json in :core-domain")
        val content = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parse(content)
    }
}
