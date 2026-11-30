package uk.pku.exchangepku.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PkuRuleset(
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("ruleset_source") val rulesetSource: String,
    @SerialName("last_updated") val lastUpdated: String,
    val config: PkuRulesConfig,
    @SerialName("compound_dish_bypass_patterns") val compoundDishBypassPatterns: List<String> = emptyList(),
    @SerialName("high_risk_threshold_exclusions") val highRiskThresholdExclusions: List<String> = emptyList(),
    @SerialName("aspartame_warning_patterns") val aspartameWarningPatterns: List<String> = emptyList(),
    @SerialName("category_threshold_patterns") val categoryThresholdPatterns: CategoryThresholdPatterns = CategoryThresholdPatterns(),
    @SerialName("protein_substitutes") val proteinSubstitutes: List<SubstituteBrandRule> = emptyList(),
    @SerialName("prescribable_acbs_exceptions") val prescribableAcbsExceptions: List<AcbsExceptionRule> = emptyList(),
    @SerialName("prescribable_low_protein") val prescribableLowProtein: List<LowProteinBrandRule> = emptyList(),
    @SerialName("amber_list_weights") val amberListWeights: List<AmberWeightRule> = emptyList(),
    @SerialName("green_list_free_foods") val greenListFreeFoods: List<GreenFoodRule> = emptyList(),
    @SerialName("inferred_portion_grams") val inferredPortionGrams: Map<String, PortionSizes> = emptyMap()
)

@Serializable
data class PkuRulesConfig(
    @SerialName("mg_phe_per_exchange") val mgPhePerExchange: Double = 50.0,
    @SerialName("default_protein_per_exchange") val defaultProteinPerExchange: Double = 1.0,
    @SerialName("free_protein_per_100g_max") val freeProteinPer100gMax: Double = 0.5,
    @SerialName("plant_milk_free_protein_per_100ml_max") val plantMilkFreeProteinPer100mlMax: Double = 0.1,
    @SerialName("sauce_free_protein_per_100g_max") val sauceFreeProteinPer100gMax: Double = 1.0,
    @SerialName("soy_sauce_free_protein_per_100ml_max") val soySauceFreeProteinPer100mlMax: Double = 1.5,
    @SerialName("bimdg_free_portion_max_grams") val bimdgFreePortionMaxGrams: Double = 0.3
)

@Serializable
data class CategoryThresholdPatterns(
    @SerialName("plant_milk") val plantMilk: List<String> = emptyList(),
    @SerialName("soy_sauce") val soySauce: List<String> = emptyList(),
    @SerialName("sauce_or_dressing") val sauceOrDressing: List<String> = emptyList()
)

@Serializable
data class SubstituteBrandRule(
    val id: String,
    val brand: String,
    @SerialName("display_name") val displayName: String,
    val pattern: String,
    @SerialName("is_gmp") val isGmp: Boolean = false,
    @SerialName("phe_mg_per_serving") val pheMgPerServing: Double = 0.0
)

@Serializable
data class AcbsExceptionRule(
    val id: String,
    val brand: String,
    @SerialName("display_name") val displayName: String,
    val pattern: String,
    @SerialName("grams_per_exchange") val gramsPerExchange: Double,
    @SerialName("default_exchanges_per_sachet") val defaultExchangesPerSachet: Double,
    val note: String = ""
)

@Serializable
data class LowProteinBrandRule(
    val id: String,
    val brand: String,
    val pattern: String
)

@Serializable
data class AmberWeightRule(
    val id: String,
    @SerialName("display_name") val displayName: String,
    val pattern: String,
    @SerialName("exclude_pattern") val excludePattern: String? = null,
    @SerialName("grams_per_exchange") val gramsPerExchange: Double,
    val category: String = "vegetable",
    @SerialName("allow_compound_match") val allowCompoundMatch: Boolean = false
)

@Serializable
data class GreenFoodRule(
    val id: String,
    @SerialName("display_name") val displayName: String,
    val pattern: String,
    @SerialName("exclude_pattern") val excludePattern: String? = null,
    val category: String = "produce"
)

@Serializable
data class PortionSizes(
    val small: Double,
    val medium: Double,
    val large: Double,
    val default: Double
)

object PkuRulesLoader {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(rawJson: String): PkuRuleset = json.decodeFromString(PkuRuleset.serializer(), rawJson)

    fun loadDefault(): PkuRuleset {
        val stream = PkuRulesLoader::class.java.getResourceAsStream("/pku_rules.json")
            ?: error("Missing classpath resource /pku_rules.json in :core-domain")
        val content = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parse(content)
    }
}
