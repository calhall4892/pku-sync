package uk.pku.exchangepku.domain

import java.util.Locale
import kotlin.math.floor

enum class RuleApplied(val label: String) {
    USER_OVERRIDE("Manual Override"),
    SUBSTITUTE_MEAL_SLOT("Protein Substitutes Slot"),
    PKU_SUBSTITUTE_BRAND("UK ACBS Protein Substitute"),
    AMBER_WEIGHT_LOOKUP("NSPKU Amber Weight"),
    ACBS_EXCHANGE_EXCEPTION("ACBS Exchange Exception"),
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

class PkuExchangeCalculator(val ruleset: PkuRuleset) {

    private data class CompiledSubstitute(val rule: SubstituteBrandRule, val regex: Regex)
    private data class CompiledAcbsException(val rule: AcbsExceptionRule, val regex: Regex)
    private data class CompiledLowProtein(val rule: LowProteinBrandRule, val regex: Regex)
    private data class CompiledAmber(val rule: AmberWeightRule, val includeRegex: Regex, val excludeRegex: Regex?)
    private data class CompiledGreen(val rule: GreenFoodRule, val includeRegex: Regex, val excludeRegex: Regex?)

    private val compoundBypassRegexes = ruleset.compoundDishBypassPatterns.map { Regex(it, RegexOption.IGNORE_CASE) }
    private val highRiskExclusionRegexes = ruleset.highRiskThresholdExclusions.map { Regex(it, RegexOption.IGNORE_CASE) }
    private val aspartameWarningRegexes = ruleset.aspartameWarningPatterns.map { Regex(it, RegexOption.IGNORE_CASE) }
    private val plantMilkRegexes = ruleset.categoryThresholdPatterns.plantMilk.map { Regex(it, RegexOption.IGNORE_CASE) }
    private val soySauceRegexes = ruleset.categoryThresholdPatterns.soySauce.map { Regex(it, RegexOption.IGNORE_CASE) }
    private val sauceRegexes = ruleset.categoryThresholdPatterns.sauceOrDressing.map { Regex(it, RegexOption.IGNORE_CASE) }

    private val compiledSubstitutes = ruleset.proteinSubstitutes.map {
        CompiledSubstitute(it, Regex(it.pattern, RegexOption.IGNORE_CASE))
    }
    private val compiledAcbsExceptions = ruleset.prescribableAcbsExceptions.map {
        CompiledAcbsException(it, Regex(it.pattern, RegexOption.IGNORE_CASE))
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

    fun applyBimdgRounding(rawExchanges: Double): Double {
        if (rawExchanges <= ruleset.config.bimdgFreePortionMaxGrams + 1e-9) return 0.0
        return floor((rawExchanges + 0.25) / 0.5) * 0.5
    }

    /**
     * Evaluates a structured catalog food product at a chosen gram / mL / serving quantity.
     * Used directly by the standalone Diary & Barcode logging flow for 100% deterministic NHS/NSPKU scoring.
     */
    fun evaluateCatalogItem(
        product: CatalogFoodItem,
        servingQuantity: Double,
        settings: UserSettings = UserSettings()
    ): ItemExchangeResult {
        val qty = servingQuantity.coerceAtLeast(0.0)
        val warnings = mutableListOf<String>()
        if (product.hasAspartame) {
            warnings.add("Contains Aspartame (E951 / source of Phenylalanine) — avoid on PKU diet")
        }
        if (product.hasGelatine) {
            warnings.add("Contains Gelatine — not exchange-free")
        }
        if (product.clinicalNote.isNotBlank()) {
            warnings.add(product.clinicalNote)
        }

        val scale = if (product.unitType == CatalogUnitType.SERVING) qty else (qty / 100.0)
        val rawProtein = if (product.unitType == CatalogUnitType.SERVING) {
            product.proteinPerServing * qty
        } else {
            product.proteinPer100g * scale
        }

        return when (product.category) {
            CatalogCategory.PROTEIN_SUBSTITUTE -> {
                val servings = if (product.unitType == CatalogUnitType.SERVING) {
                    qty
                } else if (product.defaultServingAmount > 0.0) {
                    qty / product.defaultServingAmount
                } else {
                    1.0
                }
                val totalPheMg = product.gmpPheMgPerServing * servings
                val gmpNote = if (product.isGmp && product.gmpPheMgPerServing > 0.0) {
                    String.format(Locale.UK, " · GMP %.0fmg Phe/serving", product.gmpPheMgPerServing)
                } else {
                    " · Phe-free"
                }
                ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = 0.0,
                    substituteProteinGrams = rawProtein,
                    classification = FoodClassification.SUBSTITUTE,
                    ruleApplied = RuleApplied.PKU_SUBSTITUTE_BRAND,
                    ruleExplanation = "${product.brand} ${product.name}$gmpNote (0 natural ex)",
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = if (product.unitType == CatalogUnitType.GRAMS) qty else null,
                    parsedUnit = if (product.unitType == CatalogUnitType.MILLILITERS) MeasurementUnit.MILLILITERS else MeasurementUnit.GRAMS,
                    matchedGmpPheMg = totalPheMg,
                    warnings = warnings
                )
            }

            CatalogCategory.ACBS_LOW_PROTEIN_FREE -> ItemExchangeResult(
                exchanges = 0.0,
                naturalProteinGrams = rawProtein,
                substituteProteinGrams = 0.0,
                classification = FoodClassification.NSPKU_FREE,
                ruleApplied = RuleApplied.ACBS_LOW_PROTEIN_BRAND,
                ruleExplanation = "ACBS Low-Protein: ${product.brand} (0 ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = qty,
                parsedUnit = MeasurementUnit.GRAMS,
                warnings = warnings
            )

            CatalogCategory.ACBS_EXCHANGE_EXCEPTION -> {
                val gramsPerEx = product.amberGramsPerExchange ?: 60.0
                val rawEx = if (product.unitType == CatalogUnitType.SERVING) {
                    (product.defaultExchangesPerServing ?: 0.5) * qty
                } else {
                    qty / gramsPerEx
                }
                val finalEx = maybeRound(rawEx, settings.useBimdgRounding)
                ItemExchangeResult(
                    exchanges = finalEx,
                    naturalProteinGrams = rawProtein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NATURAL,
                    ruleApplied = RuleApplied.ACBS_EXCHANGE_EXCEPTION,
                    ruleExplanation = String.format(
                        Locale.UK,
                        "NSPKU ACBS Exception: %.0fg %s → %.2f ex",
                        qty,
                        product.name,
                        finalEx
                    ),
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = qty,
                    parsedUnit = MeasurementUnit.GRAMS,
                    warnings = warnings
                )
            }

            CatalogCategory.NSPKU_AMBER -> {
                val gramsPerEx = product.amberGramsPerExchange ?: 60.0
                val rawEx = qty / gramsPerEx
                val finalEx = maybeRound(rawEx, settings.useBimdgRounding)
                ItemExchangeResult(
                    exchanges = finalEx,
                    naturalProteinGrams = rawProtein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NATURAL,
                    ruleApplied = RuleApplied.AMBER_WEIGHT_LOOKUP,
                    ruleExplanation = String.format(
                        Locale.UK,
                        "NSPKU Amber: %.0fg %s ÷ %.0fg/ex = %.2f ex",
                        qty,
                        product.name,
                        gramsPerEx,
                        finalEx
                    ),
                    confidenceLevel = ConfidenceLevel.HIGH,
                    parsedWeightGrams = qty,
                    parsedUnit = MeasurementUnit.GRAMS,
                    warnings = warnings
                )
            }

            CatalogCategory.NSPKU_GREEN -> ItemExchangeResult(
                exchanges = 0.0,
                naturalProteinGrams = rawProtein,
                substituteProteinGrams = 0.0,
                classification = FoodClassification.NSPKU_FREE,
                ruleApplied = RuleApplied.GREEN_LIST_FREE,
                ruleExplanation = "NSPKU Green List: ${product.name} (0 ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = qty,
                parsedUnit = MeasurementUnit.GRAMS,
                warnings = warnings
            )

            CatalogCategory.PACKAGED_GENERAL -> {
                // Delegate to the full 5-step rule engine with exact serving weight so BIMDG category thresholds apply
                val entry = FoodItemEntry(
                    id = product.id,
                    name = "${product.brand} ${product.name}".trim(),
                    mealSlot = MealSlot.LUNCH,
                    proteinGrams = rawProtein,
                    servingAmount = qty,
                    servingUnit = if (product.unitType == CatalogUnitType.MILLILITERS) {
                        MeasurementUnit.MILLILITERS
                    } else {
                        MeasurementUnit.GRAMS
                    }
                )
                val base = evaluateItem(entry, settings = settings)
                base.copy(warnings = (warnings + base.warnings).distinct())
            }
        }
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

        // Step 0: Prefer structured serving amount if provided, otherwise parse food name string
        val normalizedServing = when {
            item.servingAmount != null && item.servingAmount > 0.0 -> NormalizedServing(
                amount = item.servingAmount,
                unit = item.servingUnit ?: MeasurementUnit.GRAMS,
                isInferred = false
            )
            !item.isAggregatedMealSummary -> ServingNormalizer.normalize(
                foodName = name,
                servingHint = servingHint,
                inferredPortions = ruleset.inferredPortionGrams
            )
            else -> null
        }
        val parsedAmount = normalizedServing?.amount
        val parsedUnit = normalizedServing?.unit

        // Step 1: User Overrides
        if (userOverride != null) {
            return when (userOverride) {
                FoodClassification.SUBSTITUTE -> ItemExchangeResult(
                    exchanges = 0.0,
                    naturalProteinGrams = 0.0,
                    substituteProteinGrams = protein,
                    classification = FoodClassification.SUBSTITUTE,
                    ruleApplied = RuleApplied.USER_OVERRIDE,
                    ruleExplanation = "User override: Protein Substitute (0 ex)",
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
                    ruleExplanation = "User override: Exchange-Free (0 ex)",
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

        // Step 2: PKU Protein Substitutes
        val matchedSub = if (!item.isAggregatedMealSummary) {
            compiledSubstitutes.firstOrNull { it.regex.containsMatchIn(name) }
        } else {
            null
        }
        if (matchedSub != null) {
            val gmpNote = if (matchedSub.rule.isGmp && matchedSub.rule.pheMgPerServing > 0.0) {
                String.format(Locale.UK, " · GMP %.0fmg Phe/serving", matchedSub.rule.pheMgPerServing)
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
                ruleExplanation = "Protein Substitutes slot (0 natural ex)",
                confidenceLevel = ConfidenceLevel.HIGH,
                parsedWeightGrams = parsedAmount,
                parsedUnit = parsedUnit,
                warnings = warnings
            )
        }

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

        // Step 4a (Pre-check): NSPKU ACBS Exchange Exceptions
        val matchedAcbsException = compiledAcbsExceptions.firstOrNull { it.regex.containsMatchIn(name) }
        if (matchedAcbsException != null) {
            val grams = if (normalizedServing?.unit == MeasurementUnit.GRAMS) normalizedServing.amount else null
            val rawEx = if (grams != null && grams > 0.0) {
                grams / matchedAcbsException.rule.gramsPerExchange
            } else {
                matchedAcbsException.rule.defaultExchangesPerSachet
            }
            val finalEx = maybeRound(rawEx, settings.useBimdgRounding)
            val explanation = if (grams != null && grams > 0.0) {
                String.format(Locale.UK, "ACBS Exception: %.0fg %s → %.2f ex", grams, matchedAcbsException.rule.displayName, finalEx)
            } else {
                String.format(Locale.UK, "ACBS Exception: %s → %.1f ex/sachet", matchedAcbsException.rule.displayName, finalEx)
            }
            if (matchedAcbsException.rule.note.isNotBlank()) {
                warnings.add(matchedAcbsException.rule.note)
            }
            return ItemExchangeResult(
                exchanges = finalEx,
                naturalProteinGrams = protein,
                substituteProteinGrams = 0.0,
                classification = FoodClassification.NATURAL,
                ruleApplied = RuleApplied.ACBS_EXCHANGE_EXCEPTION,
                ruleExplanation = explanation,
                confidenceLevel = if (grams != null) ConfidenceLevel.HIGH else ConfidenceLevel.MEDIUM,
                parsedWeightGrams = grams,
                parsedUnit = if (grams != null) MeasurementUnit.GRAMS else parsedUnit,
                warnings = warnings
            )
        }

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

        // Step 3: NSPKU Amber List Weight Lookup
        val matchedAmber = compiledAmber.firstOrNull { compiled ->
            val allowedByCompound = !isCompoundDish || compiled.rule.allowCompoundMatch
            allowedByCompound &&
                compiled.includeRegex.containsMatchIn(name) &&
                (compiled.excludeRegex == null || !compiled.excludeRegex.containsMatchIn(name))
        }
        if (matchedAmber != null) {
            val grams = if (normalizedServing?.unit == MeasurementUnit.GRAMS) normalizedServing.amount else null
            if (grams != null && grams > 0.0) {
                val rawAmberEx = grams / matchedAmber.rule.gramsPerExchange
                val finalEx = maybeRound(rawAmberEx, settings.useBimdgRounding)
                val confidence = if (normalizedServing?.isInferred == true) ConfidenceLevel.MEDIUM else ConfidenceLevel.HIGH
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
                val rawFallbackEx = protein / gramsPerDefaultEx
                val finalEx = maybeRound(rawFallbackEx, settings.useBimdgRounding)
                warnings.add("Amber food without gram weight — fell back to label protein (${String.format(Locale.UK, "%.1fg", protein)})")
                return ItemExchangeResult(
                    exchanges = finalEx,
                    naturalProteinGrams = protein,
                    substituteProteinGrams = 0.0,
                    classification = FoodClassification.NATURAL,
                    ruleApplied = RuleApplied.AMBER_FALLBACK_NO_WEIGHT,
                    ruleExplanation = String.format(Locale.UK, "Amber (%s) missing weight → %.1fg protein", matchedAmber.rule.displayName, protein),
                    confidenceLevel = ConfidenceLevel.LOW,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )
            }
        }

        // Step 4b: NSPKU Green List Produce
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

        // Step 4c: BIMDG Category-Specific Low-Protein Threshold Rule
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
                    ruleExplanation = String.format(Locale.UK, "%s (%.2fg/%s → 0 ex)", categoryLabel, proteinPer100, unitLabel),
                    confidenceLevel = if (normalizedServing?.isInferred == true) ConfidenceLevel.MEDIUM else ConfidenceLevel.HIGH,
                    parsedWeightGrams = parsedAmount,
                    parsedUnit = parsedUnit,
                    warnings = warnings
                )
            }
        }

        // Step 5: Standard Fallback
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

    private fun maybeRound(rawExchanges: Double, useBimdgRounding: Boolean): Double =
        if (useBimdgRounding) applyBimdgRounding(rawExchanges) else rawExchanges

    companion object {
        val default: PkuExchangeCalculator by lazy {
            PkuExchangeCalculator(PkuRulesLoader.loadDefault())
        }
    }
}
