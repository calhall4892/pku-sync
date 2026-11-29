package com.pkusync.domain

enum class MeasurementUnit {
    GRAMS,
    MILLILITERS
}

data class NormalizedServing(
    val amount: Double,
    val unit: MeasurementUnit,
    val isInferred: Boolean = false,
    val rawMatch: String = ""
)

/**
 * Step 0 of the PKU exchange pipeline: normalizes messy MyFitnessPal food & serving strings
 * (e.g. "100g * 1.5", "2 x 40g", "Tesco Broccoli Florets, 120 g", "1 medium banana") into grams or mL.
 */
object ServingNormalizer {

    private const val GRAMS_PER_OZ = 28.3495
    private const val GRAMS_PER_TBSP = 15.0
    private const val GRAMS_PER_TSP = 5.0

    // Pattern 1: "100g * 1.5", "100 g x 1.5", "100g × 2", "150ml * 2"
    private val weightTimesMultiplier = Regex(
        """(\d+(?:\.\d+)?)\s*(kg|grams?|gm|g|ml|l|oz)\s*[x×*]\s*(\d+(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE
    )

    // Pattern 2: "2 x 40g", "1.5 * 100 g", "2x40g"
    private val multiplierTimesWeight = Regex(
        """(\d+(?:\.\d+)?)\s*[x×*]\s*(\d+(?:\.\d+)?)\s*(kg|grams?|gm|g|ml|l|oz)\b""",
        RegexOption.IGNORE_CASE
    )

    // Pattern 3: "1.5 servings (80g)", "2 portions (100 ml)", "2 packs (40g)"
    private val servingsWithParenthesizedWeight = Regex(
        """(\d+(?:\.\d+)?)\s*(?:servings?|portions?|packs?|pouches?|sachets?|bags?|tins?|cans?|cups?)\s*\(\s*(\d+(?:\.\d+)?)\s*(kg|grams?|gm|g|ml|l|oz)\s*\)""",
        RegexOption.IGNORE_CASE
    )

    // Pattern 4: Plain explicit weight or volume ("120g", "120 g", "4 oz", "250ml", "0.5kg")
    private val explicitUnit = Regex(
        """(?<![a-zA-Z0-9.])(\d+(?:\.\d+)?)\s*(kg|grams?|gm|g|ml|oz|tbsp|tablespoons?|tsp|teaspoons?)\b""",
        RegexOption.IGNORE_CASE
    )

    // Pattern 5: Explicit litres (kept separate so "1l" doesn't collide with words)
    private val explicitLitre = Regex(
        """(?<![a-zA-Z0-9.])(\d+(?:\.\d+)?)\s*(litres?|liters?|l)\b""",
        RegexOption.IGNORE_CASE
    )

    // Pattern 6: Qualitative count/size ("1 medium", "2 small", "0.5 large", "1.5 medium")
    private val sizeQuantityPattern = Regex(
        """\b(\d+(?:\.\d+)?)\s*(small|medium|med|large|lrg)\b""",
        RegexOption.IGNORE_CASE
    )

    fun normalize(
        foodName: String,
        servingHint: String? = null,
        inferredPortions: Map<String, PortionSizes> = emptyMap()
    ): NormalizedServing? {
        val combined = listOfNotNull(foodName.trim().takeIf { it.isNotEmpty() }, servingHint?.trim()?.takeIf { it.isNotEmpty() })
            .joinToString(" ")
        if (combined.isBlank()) return null

        // 1. "100g * 1.5" / "100g × 2"
        weightTimesMultiplier.find(combined)?.let { m ->
            val base = m.groupValues[1].toDoubleOrNull()
            val unitToken = m.groupValues[2]
            val mult = m.groupValues[3].toDoubleOrNull()
            if (base != null && mult != null) {
                return toNormalized(base * mult, unitToken, isInferred = false, rawMatch = m.value)
            }
        }

        // 2. "2 x 40g" / "1.5 * 100g"
        multiplierTimesWeight.find(combined)?.let { m ->
            val mult = m.groupValues[1].toDoubleOrNull()
            val base = m.groupValues[2].toDoubleOrNull()
            val unitToken = m.groupValues[3]
            if (base != null && mult != null) {
                return toNormalized(base * mult, unitToken, isInferred = false, rawMatch = m.value)
            }
        }

        // 3. "1.5 servings (80g)"
        servingsWithParenthesizedWeight.find(combined)?.let { m ->
            val servings = m.groupValues[1].toDoubleOrNull()
            val perServing = m.groupValues[2].toDoubleOrNull()
            val unitToken = m.groupValues[3]
            if (servings != null && perServing != null) {
                return toNormalized(servings * perServing, unitToken, isInferred = false, rawMatch = m.value)
            }
        }

        // 4. Plain explicit unit ("120g", "4 oz", "250ml", "2 tbsp")
        // Take the LAST explicit unit in the string, since MFP puts serving size at the end
        // (e.g., "Tesco 100g Pack Broccoli, 160g" -> 160g)
        val allExplicit = explicitUnit.findAll(combined).toList()
        if (allExplicit.isNotEmpty()) {
            val m = allExplicit.last()
            val value = m.groupValues[1].toDoubleOrNull()
            val unitToken = m.groupValues[2]
            if (value != null && value > 0.0) {
                return toNormalized(value, unitToken, isInferred = false, rawMatch = m.value)
            }
        }

        // 5. Explicit litre ("1L", "0.5 litre")
        explicitLitre.findAll(combined).lastOrNull()?.let { m ->
            val value = m.groupValues[1].toDoubleOrNull()
            if (value != null && value > 0.0) {
                return NormalizedServing(
                    amount = value * 1000.0,
                    unit = MeasurementUnit.MILLILITERS,
                    isInferred = false,
                    rawMatch = m.value
                )
            }
        }

        // 6. Qualitative inferred portion ("1 medium jacket potato", "2 small bananas")
        if (inferredPortions.isNotEmpty()) {
            val lower = combined.lowercase()
            // Match longest key first (e.g. "jacket potato" before "potato")
            val matchedKey = inferredPortions.keys
                .sortedByDescending { it.length }
                .firstOrNull { key -> Regex("\\b${Regex.escape(key)}s?\\b").containsMatchIn(lower) }

            if (matchedKey != null) {
                val sizes = inferredPortions.getValue(matchedKey)
                val sizeMatch = sizeQuantityPattern.find(lower)
                if (sizeMatch != null) {
                    val count = sizeMatch.groupValues[1].toDoubleOrNull() ?: 1.0
                    val sizeWord = sizeMatch.groupValues[2].lowercase()
                    val unitGrams = when {
                        sizeWord.startsWith("s") -> sizes.small
                        sizeWord.startsWith("l") -> sizes.large
                        else -> sizes.medium
                    }
                    return NormalizedServing(
                        amount = count * unitGrams,
                        unit = MeasurementUnit.GRAMS,
                        isInferred = true,
                        rawMatch = "${sizeMatch.value} $matchedKey"
                    )
                }
            }
        }

        return null
    }

    private fun toNormalized(
        amount: Double,
        unitToken: String,
        isInferred: Boolean,
        rawMatch: String
    ): NormalizedServing? {
        if (amount <= 0.0) return null
        return when (unitToken.lowercase()) {
            "g", "gm", "gram", "grams" -> NormalizedServing(amount, MeasurementUnit.GRAMS, isInferred, rawMatch)
            "kg" -> NormalizedServing(amount * 1000.0, MeasurementUnit.GRAMS, isInferred, rawMatch)
            "oz" -> NormalizedServing(amount * GRAMS_PER_OZ, MeasurementUnit.GRAMS, isInferred, rawMatch)
            "tbsp", "tablespoon", "tablespoons" -> NormalizedServing(amount * GRAMS_PER_TBSP, MeasurementUnit.GRAMS, isInferred, rawMatch)
            "tsp", "teaspoon", "teaspoons" -> NormalizedServing(amount * GRAMS_PER_TSP, MeasurementUnit.GRAMS, isInferred, rawMatch)
            "ml" -> NormalizedServing(amount, MeasurementUnit.MILLILITERS, isInferred, rawMatch)
            "l", "litre", "litres", "liter", "liters" -> NormalizedServing(amount * 1000.0, MeasurementUnit.MILLILITERS, isInferred, rawMatch)
            else -> null
        }
    }
}
