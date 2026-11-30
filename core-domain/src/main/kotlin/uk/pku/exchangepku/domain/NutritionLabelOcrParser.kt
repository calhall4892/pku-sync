package uk.pku.exchangepku.domain

/**
 * Pure Kotlin parser for UK back-of-pack nutrition tables and ingredients captured via ML Kit OCR
 * (or iOS Vision OCR in future KMP). Handles UK conventions:
 * - "Energy 1250kJ / 298kcal"
 * - "Protein <0.5g", "Protein Trace", "Protein Nil"
 * - "Carbohydrate" vs "of which sugars", "Fat" vs "of which saturates"
 * - Aspartame (E951 / "contains a source of phenylalanine") & Gelatine safety scanning
 */
data class ParsedNutritionLabel(
    val proteinPer100g: Double? = null,
    val kcalPer100g: Double? = null,
    val carbsPer100g: Double? = null,
    val fatPer100g: Double? = null,
    val isTraceOrUnderHalfProtein: Boolean = false,
    val containsAspartame: Boolean = false,
    val containsGelatine: Boolean = false,
    val rawText: String = ""
) {
    val hasAnyNutrient: Boolean
        get() = proteinPer100g != null || kcalPer100g != null || carbsPer100g != null || fatPer100g != null
}

object NutritionLabelOcrParser {

    private val aspartameRegex = Regex(
        """\b(aspartame|e\s*951|source\s+of\s+phenylalanine)\b""",
        RegexOption.IGNORE_CASE
    )
    private val gelatineRegex = Regex(
        """\b(gelatine?|e\s*428)\b""",
        RegexOption.IGNORE_CASE
    )

    // Matches "Protein <0.5g", "Protein < 0.5 g", "Protein Trace", "Protein Nil", "Protein 6.8g", "Protein\n6.8 g"
    private val proteinLineRegex = Regex(
        """\bprotein\b[^0-9<a-zA-Z]{0,6}(?:(trace|nil)|(<\s*0\.5|\d+(?:[.,]\d+)?)\s*g?)""",
        RegexOption.IGNORE_CASE
    )

    // Matches "298 kcal", "298kcal", "Energy 1250kJ / 298kcal"
    private val kcalRegex = Regex(
        """(\d{1,4}(?:[.,]\d+)?)\s*kcal\b""",
        RegexOption.IGNORE_CASE
    )
    private val kjFallbackRegex = Regex(
        """\benergy\b[^\n]{0,24}?(\d{2,5})\s*kj\b""",
        RegexOption.IGNORE_CASE
    )

    // Matches "Carbohydrate 45.2g" or "Carbohydrates: 45g" (not "of which sugars")
    private val carbsRegex = Regex(
        """\bcarbohydrates?\b[^0-9<a-zA-Z]{0,8}(?:(trace|nil)|(<\s*0\.5|\d+(?:[.,]\d+)?)\s*g?)""",
        RegexOption.IGNORE_CASE
    )

    // Matches "Fat 12.4g" (negative lookbehind avoids "saturated fat" or "trans fat")
    private val fatRegex = Regex(
        """(?<!saturated\s)(?<!trans\s)(?<!low\s)\bfat\b[^0-9<a-zA-Z]{0,8}(?:(trace|nil)|(<\s*0\.5|\d+(?:[.,]\d+)?)\s*g?)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawOcrText: String): ParsedNutritionLabel {
        if (rawOcrText.isBlank()) {
            return ParsedNutritionLabel(rawText = rawOcrText)
        }

        // Normalize common OCR noise: O->0 inside numbers isn't guessed aggressively,
        // just collapse weird whitespace/tabs while preserving newlines for table rows.
        val cleaned = rawOcrText
            .replace("\r\n", "\n")
            .replace('\t', ' ')
            .replace(Regex(" {2,}"), " ")

        val hasAspartame = aspartameRegex.containsMatchIn(cleaned)
        val hasGelatine = gelatineRegex.containsMatchIn(cleaned)

        val (protein, isUnderHalf) = extractMacroWithTrace(proteinLineRegex, cleaned)
        val (carbs, _) = extractMacroWithTrace(carbsRegex, cleaned)
        val (fat, _) = extractMacroWithTrace(fatRegex, cleaned)

        val kcal = kcalRegex.find(cleaned)?.groupValues?.get(1)?.toDecimalOrNull()
            ?: kjFallbackRegex.find(cleaned)?.groupValues?.get(1)?.toDecimalOrNull()?.let { kj ->
                kotlin.math.round(kj / 4.184)
            }

        return ParsedNutritionLabel(
            proteinPer100g = protein,
            kcalPer100g = kcal,
            carbsPer100g = carbs,
            fatPer100g = fat,
            isTraceOrUnderHalfProtein = isUnderHalf,
            containsAspartame = hasAspartame,
            containsGelatine = hasGelatine,
            rawText = rawOcrText
        )
    }

    private fun extractMacroWithTrace(regex: Regex, text: String): Pair<Double?, Boolean> {
        val m = regex.find(text) ?: return null to false
        val traceWord = m.groupValues[1]
        val numToken = m.groupValues[2]

        if (traceWord.isNotBlank()) {
            return 0.0 to true
        }
        val trimmed = numToken.replace(" ", "")
        if (trimmed.startsWith("<")) {
            val bound = trimmed.removePrefix("<").toDecimalOrNull() ?: 0.5
            // UK "<0.5g" declaration -> conservatively store 0.4g (stays <= 0.5g/100g free threshold)
            val safeValue = if (bound <= 0.5) 0.4 else bound
            return safeValue to (bound <= 0.5)
        }
        val parsed = trimmed.toDecimalOrNull() ?: return null to false
        return parsed.coerceIn(0.0, 100.0) to (parsed <= 0.5)
    }

    private fun String.toDecimalOrNull(): Double? = this.replace(',', '.').toDoubleOrNull()
}
