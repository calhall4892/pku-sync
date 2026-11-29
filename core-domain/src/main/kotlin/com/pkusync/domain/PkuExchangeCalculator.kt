package com.pkusync.domain

import java.util.Locale
import kotlin.math.floor

enum class RuleApplied(val label: String) {
    USER_OVERRIDE("Manual Override"),
    SUBSTITUTE_MEAL_SLOT("PKU Substitutes Slot"),
    PKU_SUBSTITUTE_BRAND("PKU Substitute Brand"),
    AMBER_WEIGHT_LOOKUP("NSPKU Amber Weight"),
    ACBS_LOW_PROTEIN_BRAND("ACBS Low-Protein Food"),
    GREEN_LIST_FREE("NSPKU Green List (Free)"),
    LOW_PROTEIN_THRESHOLD_FREE("BIMDG Low-Protein Rule"),
    AMBER_FALLBACK_NO_WEIGHT("Amber Food (No Weight → Label)"),
    STANDARD_PROTEIN_FALLBACK("Standard 1g = 1 Ex")
}

enum class ConfidenceLevel(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low")
}

data class ItemExchangeResult(
    val exchanges: Double,
    val naturalProteinGrams: Double,
    val substituteProteinGrams: Double,
    val classification: FoodClassification,
    val ruleApplied: RuleApplied,
    val ruleExplanation: String,
    val confidenceLevel: ConfidenceLevel,
    val parsedWeightGrams: Double? = null,
    val parsedUnit: MeasurementUnit? = null,
    val matchedGmpPheMg: Double = 0.0,
    val warnings: List<String> = emptyList()
)

/**
 * Modular, data-driven NHS / NSPKU PKU Exchange Parser & Classifier.
 *
 * Pipeline:
 *  - Step 0: ServingNormalizer extracts grams/mL from messy MFP food strings
 *  - Step 1: User Overrides (highest precedence)
 *  - Step 2: PKU Protein Substitutes (slot or Vitaflo/Nutricia/Cambrooke/Galen brand match)
 *  - Step 3: NSPKU Amber List Weight Lookup (50mg Phe = 1 ex, guarded against compound dishes)
 *  - Step 4: ACBS Prescribable Low-Protein Brands, NSPKU Green List, & BIMDG category <=0.5g/100g rules
 *  - Step 5: Standard Fallback (1g natural protein = 1 exchange, with optional BIMDG 0.5-ex rounding)
 */
class PkuExchangeCalculator(val ruleset: PkuRuleset) {

    private data class CompiledSubstitute(
        val rule: SubstituteBrandRule,
        val regex: Regex
    )

    private data class CompiledLowProtein(
        val rule: LowProteinBrandRule,
        val regex: Regex
    )

    private data class CompiledAmber(
        val rule: AmberWeightRule,
        val includeRegex: Regex,
        val excludeRegex: Regex?
    )

    private data class CompiledGreen(
        val rule: GreenFoodRule,
        val includeRegex: Regex,
        val excludeRegex: Regex?
    )

    private val compoundBypassRegexes = ruleset.compoundDishBypassPatterns.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }
    private val highRiskExclusionRegexes = ruleset.highRiskThresholdExclusions.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }
    private val aspartameWarningRegexes = ruleset.aspartameWarningPatterns.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }
    private val plantMilkRegexes = ruleset.categoryThresholdPatterns.plantMilk.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }
    private val soySauceRegexes = ruleset.categoryThresholdPatterns.soySauce.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }
    private val sauceRegexes = ruleset.categoryThresholdPatterns.sauceOrDressing.map {
        Regex(it, RegexOption.IGNORE_CASE)
    }

    private val compiledSubstitutes = ruleset.proteinSubstitutes.map {
        CompiledSubstitute(it, Regex(it.pattern, RegexOption.IGNORE_CASE))
    }
    private val compiledLowProtein = ruleset.prescribableLowProtein.map {
        CompiledLowProtein(it, Regex(it.pattern, RegexOption.IGNORE_CASE))
    }
    private val compiledAmber = ruleset.amberListWeights.map {
        CompiledAmber(
            rule = it,
            includeRegex = Regex(it.pattern, RegexOption.IGNORE_CASE),
            excludeRegex = it.excludePattern?.let { ex -> Regex(ex, RegexOption.IGNORE_CASE) }
        )
    }
    private val compiledGreen = ruleset.greenListFreeFoods.map {
        CompiledGreen(
            rule = it,
            includeRegex = Regex(it.pattern, RegexOption.IGNORE_CASE),
            excludeRegex = it.excludePattern?.let { ex -> Regex(ex, RegexOption.IGNORE_CASE) }
        )
    }

    fun isLikelySubstitute(foodName: String): Boolean {
        val text = foodName.trim()
        if (text.isEmpty()) return false
        return compiledSubstitutes.any { it.regex.containsMatchIn(text) }
    }

    /**
     * Official BIMDG / NSPKU Consensus Rounding Scale (per portion):
     *   <= 0.3g -> 0.0 ex
     *   0.4g - 0.7g -> 0.5 ex
     *   0.8g - 1.2g -> 1.0 ex
     *   1.3g - 1.7g -> 1.5 ex
     *   1.8g - 2.2g -> 2.0 ex
     */
    fun applyBimdgRounding(rawExchanges: Double): Double {
        if (rawExchanges <= ruleset.config.bimdgFreePortionMaxGrams + 1e-9) return 0.0
        return floor((rawExchanges + 0.25) / 0.5) * 0.5
    }

    fun evaluateItem(
        item: FoodItemEntry,
        settings: UserSettings = UserSettings(),
        userOverride: FoodClassification? = null,
        servingHint: String? = null
    ): ItemExchangeResult {
        val protein = item.proteinGrams.coerceAtLeast(0.0)
        val gramsPerDefaultEx = settings.gramsPerExchange.takeIf { it > 0.0 }
            ?: ruleset.config.defaultProteinPerExchange
        val name = item.name.trim()
        val warnings = mutableListOf<String>()

        if (aspartameWarningRegexes.any { it.containsMatchIn(name) }) {
            warnings.add("Check label for Aspartame (E951 / source of Phenylalanine)")
        }

        // Step 0: Normalize serving string into grams or mL
        val normalizedServing = if (!item.isAggregatedMealSummary) {
            ServingNormalizer.normalize(
                foodName = name,
                servingHint = servingHint,
                inferredPortions = ruleset.inferredPortionGrams
            )
        } else {
            null
        }
        val parsedAmount = normalizedServing?.amount
        val parsedUnit = normalizedServing?.unit

        // Step 1: Explicit User Overrides always win
        if (userOverride != null) {
            return when (userOverride) {
                FoodClassification.SUBSTITUTE -> ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = 0.0,
                    substituteProteinGrams = protein,
                    classification = FoodClassification.SUBSTITUTE,
                    ruleApplied = RuleApplied.USER_OVERRIDE,
                    ruleExplanation = "User override: PKU Substitute (0 ex)",
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )

                FoodClassification.NSPKU_FREE -> ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NSPKU_FREE,
                    ruleApplied = RuleApplied.USER_OVERRIDE,
                    ruleExplanation = "User override: NSPKU Free Food (0 ex)",
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )

                FoodClassification.NATURAL -> {
                    val rawEx = protein / gramsPerDefaultEx
                    val finalEx = maybeRound(rawEx, settings.useBimdgRounding)
                    ItemExchangeResult(
                        exchanges = finalEx,
                        naturalProteinGrams = protein,
                        substituteProteinGrams = 0.0,
                        classification = FoodClassification.NATURAL,
                        ruleApplied = RuleApplied.USER_OVERRIDE,
                        ruleExplanation = String.format(Locale.UK, "User override: Natural (%.1f ex)", finalEx),
                        confidenceLevel = ConfidenceLevel.HIGH,
                        parsedWeightGrams = parsedAmount,
                        parsedUnit = parsedUnit,
                        warnings = warnings
                    )
                }
            }
        }

        // Step 2: PKU Protein Substitutes (dedicated meal slot OR brand keyword match)
        val matchedSub = if (!item.isAggregatedMealSummary) {
            compiledSubstitutes.firstOrNull { it.regex.containsMatchIn(name) }
        } else {
            null
        }
        if (matchedSub != null) {
            val gmpNote = if (matchedSub.rule.isGmp && matchedSub.rule.pheMgPerServing > 0.0) {
                String.format(
                    Locale.UK,
                    " · GMP %.0fmg Phe/serving",
                    matchedSub.rule.pheMgPerServing
                )
            } else {
                " · Phe-free"
            }
            return ItemExchangeResult(
                exchanges = 0.0,
                naturalProteinGrams = 0.0,
                substituteProteinGrams = protein,
                classification = FoodClassification.SUBSTITUTE,
                ruleApplied = RuleApplied.PKU_SUBSTITUTE_BRAND,
                ruleExplanation = "${matchedSub.rule.displayName}$gmpNote (0 ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = parsedAmount,
                parsedUnit = parsedUnit,
                matchedGmpPheMg = matchedSub.rule.pheMgPerServing,
                warnings = warnings
            )
        }

        if (item.mealSlot.isSubstituteSlot || item.classification == FoodClassification.SUBSTITUTE) {
            return ItemExchangeResult(
                exchanges = 0.0,
                naturalProteinGrams = 0.0,
                substituteProteinGrams = protein,
                classification = FoodClassification.SUBSTITUTE,
                ruleApplied = RuleApplied.SUBSTITUTE_MEAL_SLOT,
                ruleExplanation = "PKU Substitutes meal slot (0 natural ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = parsedAmount,
                parsedUnit = parsedUnit,
                warnings = warnings
            )
        }

        // Aggregated meal totals from Health Connect cannot be parsed by food name -> Step 5
        if (item.isAggregatedMealSummary) {
            val rawEx = protein / gramsPerDefaultEx
            val finalEx = maybeRound(rawEx, settings.useBimdgRounding)
            return ItemExchangeResult(
                exchanges = finalEx,
                naturalProteinGrams = protein,
                substituteProteinGrams = 0.0,
                classification = FoodClassification.NATURAL,
                ruleApplied = RuleApplied.STANDARD_PROTEIN_FALLBACK,
                ruleExplanation = String.format(Locale.UK, "Meal total: %.1fg natural protein", protein),
                confidenceLevel = ConfidenceLevel.MEDIUM,
                warnings = warnings
            )
        }

        // Step 4a (Pre-check before compound-dish guard): ACBS Prescribable Low-Protein Brands
        // Brands like Loprofin Spaghetti, Promin Burger Mix, Fate Cake Mix contain words like "pasta"/"burger"/"cake"
        // so they MUST be recognised before the compound-dish guard.
        val matchedAcbs = compiledLowProtein.firstOrNull { it.regex.containsMatchIn(name) }
        if (matchedAcbs != null) {
            return ItemExchangeResult(
                exchanges = 0.0,
                naturalProteinGrams = protein,
                substituteProteinGrams = 0.0,
                classification = FoodClassification.NSPKU_FREE,
                ruleApplied = RuleApplied.ACBS_LOW_PROTEIN_BRAND,
                ruleExplanation = "ACBS Low-Protein: ${matchedAcbs.rule.brand} (0 ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = parsedAmount,
                parsedUnit = parsedUnit,
                warnings = warnings
            )
        }

        val isCompoundDish = compoundBypassRegexes.any { it.containsMatchIn(name) }
        val isHighRiskExcluded = highRiskExclusionRegexes.any { it.containsMatchIn(name) }

        // Step 3: NSPKU Amber List Weight Lookup (50mg Phe = 1 Exchange)
        val matchedAmber = compiledAmber.firstOrNull { compiled ->
            val allowedByCompound = !isCompoundDish || compiled.rule.allowCompoundMatch
            allowedByCompound &&
                compiled.includeRegex.containsMatchIn(name) &&
                (compiled.excludeRegex == null || !compiled.excludeRegex.containsMatchIn(name))
        }

        if (matchedAmber != null) {
            val grams = if (normalizedServing?.unit == MeasurementUnit.GRAMS) {
                normalizedServing.amount
            } else {
                null
            }
            if (grams != null && grams > 0.0) {
                val rawAmberEx = grams / matchedAmber.rule.gramsPerExchange
                val finalEx = maybeRound(rawAmberEx, settings.useBimdgRounding)
                val confidence = if (normalizedServing?.isInferred == true) {
                    ConfidenceLevel.MEDIUM
                } else {
                    ConfidenceLevel.HIGH
                }
                val inferredTag = if (normalizedServing?.isInferred == true) " (est.)" else ""
                return ItemExchangeResult(
                    exchanges = finalEx,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NATURAL,
                    ruleApplied = RuleApplied.AMBER_WEIGHT_LOOKUP,
                    ruleExplanation = String.format(
                        Locale.UK,
                        "Amber: %.0fg%s %s ÷ %.0fg/ex = %.1f ex",
                        grams,
                        inferredTag,
                        matchedAmber.rule.displayName,
                        matchedAmber.rule.gramsPerExchange,
                        finalEx
                    ),
                    confidenceLevel = confidence,
                    parsedWeightGrams = grams,
                    parsedUnit = MeasurementUnit.GRAMS,
                    warnings = warnings
                )
            } else {
                // Amber food detected, but no weight in grams found -> fall back to Step 5 with LOW confidence
                val rawFallbackEx = protein / gramsPerDefaultEx
                val finalEx = maybeRound(rawFallbackEx, settings.useBimdgRounding)
                warnings.add("Amber food without gram weight — fell back to MFP protein (${String.format(Locale.UK, "%.1fg", protein)})")
                return ItemExchangeResult(
                    exchanges = finalEx,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NATURAL,
                    ruleApplied = RuleApplied.AMBER_FALLBACK_NO_WEIGHT,
                    ruleExplanation = String.format(
                        Locale.UK,
                        "Amber (%s) missing weight → %.1fg protein",
                        matchedAmber.rule.displayName,
                        protein
                    ),
                    confidenceLevel = ConfidenceLevel.LOW,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )
            }
        }

        // Step 4b: NSPKU Green List Produce / Free Condiments (only if not compound dish or high-risk excluded)
        if (!isCompoundDish && !isHighRiskExcluded) {
            val matchedGreen = compiledGreen.firstOrNull { compiled ->
                compiled.includeRegex.containsMatchIn(name) &&
                    (compiled.excludeRegex == null || !compiled.excludeRegex.containsMatchIn(name))
            }
            if (matchedGreen != null) {
                return ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NSPKU_FREE,
                    ruleApplied = RuleApplied.GREEN_LIST_FREE,
                    ruleExplanation = "${matchedGreen.rule.displayName} (0 ex)",
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )
            }
        }

        // Step 4c: BIMDG Category-Specific Low-Protein-per-100g/100mL Threshold Rule
        // (<= 0.1g/100mL plant milk, <= 1.5g/100mL soy sauce, <= 1.0g/100g sauces/dressings, <= 0.5g/100g general)
        if (!isHighRiskExcluded && parsedAmount != null && parsedAmount > 0.0) {
            val proteinPer100 = (protein / parsedAmount) * 100.0
            val (threshold, categoryLabel) = when {
                plantMilkRegexes.any { it.containsMatchIn(name) } ->
                    ruleset.config.plantMilkFreeProteinPer100mlMax to "Plant milk ≤ 0.1g/100mL"
                soySauceRegexes.any { it.containsMatchIn(name) } ->
                    ruleset.config.soySauceFreeProteinPer100mlMax to "Soy sauce ≤ 1.5g/100mL"
                sauceRegexes.any { it.containsMatchIn(name) } ->
                    ruleset.config.sauceFreeProteinPer100gMax to "Sauce/dressing ≤ 1.0g/100g"
                else ->
                    ruleset.config.freeProteinPer100gMax to "≤ 0.5g/100g rule"
            }

            if (proteinPer100 <= threshold + 1e-9) {
                val unitLabel = if (parsedUnit == MeasurementUnit.MILLILITERS) "100mL" else "100g"
                return ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NSPKU_FREE,
                    ruleApplied = RuleApplied.LOW_PROTEIN_THRESHOLD_FREE,
                    ruleExplanation = String.format(
                        Locale.UK,
                        "%s (%.2fg/%s → 0 ex)",
                        categoryLabel,
                        proteinPer100,
                        unitLabel
                    ),
                    confidenceLevel = if (normalizedServing?.isInferred == true) {
                        ConfidenceLevel.MEDIUM
                    } else {
                        ConfidenceLevel.HIGH
                    },
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )
            }
        }

        // Step 5: Standard Fallback (1g natural protein = 1 exchange)
        val rawFallback = protein / gramsPerDefaultEx
        val finalEx = maybeRound(rawFallback, settings.useBimdgRounding)
        val reason = if (isCompoundDish) {
            String.format(Locale.UK, "Compound dish → %.1fg protein (%.1f ex)", protein, finalEx)
        } else {
            String.format(Locale.UK, "Standard label → %.1fg protein (%.1f ex)", protein, finalEx)
        }
        return ItemExchangeResult(
            exchanges = finalEx,
            naturalProteinGrams = protein,
            substituteProteinGrams = 0.0,
            classification = FoodClassification.NATURAL,
            ruleApplied = RuleApplied.STANDARD_PROTEIN_FALLBACK,
            ruleExplanation = reason,
            confidenceLevel = if (isCompoundDish) ConfidenceLevel.HIGH else ConfidenceLevel.MEDIUM,
            parsedWeightGrams = parsedAmount,
            parsedUnit = parsedUnit,
            warnings = warnings
        )
    }

    private fun maybeRound(rawExchanges: Double, useBimdgRounding: Boolean): Double {
        return if (useBimdgRounding) applyBimdgRounding(rawExchanges) else rawExchanges
    }

    companion object {
        val default: PkuExchangeCalculator by lazy {
            PkuExchangeCalculator(PkuRulesLoader.loadDefault())
        }
    }
}
