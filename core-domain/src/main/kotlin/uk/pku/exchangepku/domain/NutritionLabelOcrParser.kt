package uk.pku.exchangepku.domain

import kotlin.math.abs

/**
 * Pure Kotlin geometric line descriptor so ML Kit (Android) and Vision (future iOS)
 * can pass bounding-box text lines into [NutritionLabelOcrParser.reconstructTableRows]
 * to stitch multi-column back-of-pack nutrition tables back into true horizontal rows.
 */
data class OcrTextLine(
    val text: String,
    val left: Float,
    val top: Float,
    val bottom: Float
) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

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

/**
 * Pure Kotlin parser for UK back-of-pack nutrition tables & ingredients.
 * Upgrades over naive regex scanning:
 * 1. Geometric row reconstruction: stitches multi-column ML Kit blocks into horizontal table rows
 *    using bounding-box Y coordinates (fixes the #1 cause of missed values on UK supermarket packets!).
 * 2. Tolerates common smartphone OCR noise (e.g., "Proteln", "Pr0tein", "kca1", "0.5q", "(g)").
 * 3. Supports column-stacked fallback when ML Kit still outputs labels in one vertical column
 *    and values in another vertical column.
 */
object NutritionLabelOcrParser {

    private val aspartameRegex = Regex(
        """\b(aspartame|e\s*951|source\s+of\s+phenylalanine|phenylalanine)\b""",
        RegexOption.IGNORE_CASE
    )
    private val gelatineRegex = Regex(
        """\b(gelatine?|e\s*428)\b""",
        RegexOption.IGNORE_CASE
    )

    // Tolerant OCR label matchers (handles Pr0tein/Proteln, Carbohydrat(e/es), Fat)
    private val proteinKeyword = Regex("""\bpr[o0]te[il1]ns?\b""", RegexOption.IGNORE_CASE)
    private val carbsKeyword = Regex("""\bcarb[o0]hydr[a-z]*\b""", RegexOption.IGNORE_CASE)
    private val fatKeyword = Regex("""(?<!saturated\s)(?<!trans\s)(?<!low\s)\bfat\b""", RegexOption.IGNORE_CASE)
    private val energyKeyword = Regex("""\benergy\b""", RegexOption.IGNORE_CASE)

    // Value extractor after a keyword on the same row: handles "(g)", ":", "|", "<0.5g", "Trace", "Nil", "6.3g", "6.3"
    private val valueAfterLabelRegex = Regex(
        """(?:\(\s*g\s*\))?[^0-9<a-zA-Z]{0,12}(?:(trace|nil)|(<\s*0[.,]5|\d+(?:[.,]\d+)?)\s*(?:g|q|gr)?)""",
        RegexOption.IGNORE_CASE
    )

    private val kcalRegex = Regex("""(\d{1,4}(?:[.,]\d+)?)\s*k?ca[l1]\b""", RegexOption.IGNORE_CASE)
    private val kjRegex = Regex("""(\d{2,5})\s*k[jJ]\b""")

    /**
     * Groups bounding-boxed OCR lines into horizontal table rows (sorted top-to-bottom, then left-to-right).
     */
    fun reconstructTableRows(lines: List<OcrTextLine>): String {
        if (lines.isEmpty()) return ""
        val sortedByY = lines.filter { it.text.isNotBlank() }.sortedBy { it.centerY }
        if (sortedByY.isEmpty()) return ""

        val rows = mutableListOf<MutableList<OcrTextLine>>()
        for (line in sortedByY) {
            val matchingRow = rows.lastOrNull { row ->
                val rowAvgY = row.map { it.centerY }.average().toFloat()
                val rowAvgHeight = row.map { it.height }.average().toFloat()
                val tolerance = maxOf(rowAvgHeight, line.height) * 0.65f
                abs(line.centerY - rowAvgY) <= tolerance
            }
            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString(" ") { it.text.trim() }
        }
    }

    fun parseFromLines(lines: List<OcrTextLine>, fallbackRawText: String = ""): ParsedNutritionLabel {
        val reconstructed = reconstructTableRows(lines)
        val primary = parse(reconstructed)
        if (primary.proteinPer100g != null || fallbackRawText.isBlank()) {
            return primary
        }
        // Fallback merge with raw ML Kit text in case any field only matched there
        val secondary = parse(fallbackRawText)
        return ParsedNutritionLabel(
            proteinPer100g = primary.proteinPer100g ?: secondary.proteinPer100g,
            kcalPer100g = primary.kcalPer100g ?: secondary.kcalPer100g,
            carbsPer100g = primary.carbsPer100g ?: secondary.carbsPer100g,
            fatPer100g = primary.fatPer100g ?: secondary.fatPer100g,
            isTraceOrUnderHalfProtein = primary.isTraceOrUnderHalfProtein || secondary.isTraceOrUnderHalfProtein,
            containsAspartame = primary.containsAspartame || secondary.containsAspartame,
            containsGelatine = primary.containsGelatine || secondary.containsGelatine,
            rawText = reconstructed.ifBlank { fallbackRawText }
        )
    }

    fun parse(rawOcrText: String): ParsedNutritionLabel {
        if (rawOcrText.isBlank()) {
            return ParsedNutritionLabel(rawText = rawOcrText)
        }

        val cleaned = rawOcrText
            .replace("\r\n", "\n")
            .replace('\t', ' ')
            .replace(Regex(" {2,}"), " ")

        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val hasAspartame = aspartameRegex.containsMatchIn(cleaned)
        val hasGelatine = gelatineRegex.containsMatchIn(cleaned)

        val (protein, isUnderHalf) = extractMacroFromLines(lines, proteinKeyword)
        val (carbs, _) = extractMacroFromLines(lines, carbsKeyword)
        val (fat, _) = extractMacroFromLines(lines, fatKeyword, excludeSubRows = true)

        val kcal = extractKcal(lines, cleaned)

        return ParsedNutritionLabel(
            proteinPer100g = protein,
            kcalPer100g = kcal,
            carbsPer100g = carbs,
            fatPer100g = fat,
            isTraceOrUnderHalfProtein = isUnderHalf,
            containsAspartame = hasAspartame,
            containsGelatine = hasGelatine,
            rawText = cleaned
        )
    }

    private fun extractMacroFromLines(
        lines: List<String>,
        keyword: Regex,
        excludeSubRows: Boolean = false
    ): Pair<Double?, Boolean> {
        for (i in lines.indices) {
            val line = lines[i]
            if (excludeSubRows && line.contains("saturat", ignoreCase = true)) continue
            val kwMatch = keyword.find(line) ?: continue

            // Search rest of this line first
            val afterKeyword = line.substring(kwMatch.range.last + 1)
            parseValueToken(afterKeyword)?.let { return it }

            // If label is alone on this line (e.g. stacked layout), inspect the immediately following line
            if (afterKeyword.trim().length <= 3 && i + 1 < lines.size) {
                val nextLine = lines[i + 1]
                // Only accept next line if it starts with a numeric/trace value (not another macro label)
                if (Regex("""^(?:trace|nil|<\s*0[.,]5|\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE).containsMatchIn(nextLine)) {
                    parseValueToken(nextLine)?.let { return it }
                }
            }
        }
        return null to false
    }

    private fun parseValueToken(snippet: String): Pair<Double?, Boolean>? {
        val m = valueAfterLabelRegex.find(snippet) ?: return null
        val traceWord = m.groupValues[1]
        val numToken = m.groupValues[2]

        if (traceWord.isNotBlank()) {
            return 0.0 to true
        }
        if (numToken.isBlank()) return null

        val trimmed = numToken.replace(" ", "")
        if (trimmed.startsWith("<")) {
            val bound = trimmed.removePrefix("<").toDecimalOrNull() ?: 0.5
            val safeValue = if (bound <= 0.5) 0.4 else bound
            return safeValue to (bound <= 0.5)
        }
        val parsed = trimmed.toDecimalOrNull() ?: return null
        if (parsed < 0.0 || parsed > 100.0) return null
        return parsed to (parsed <= 0.5)
    }

    private fun extractKcal(lines: List<String>, fullText: String): Double? {
        // Prefer kcal found on an Energy line first
        for (i in lines.indices) {
            if (energyKeyword.containsMatchIn(lines[i])) {
                val window = lines[i] + " " + lines.getOrNull(i + 1).orEmpty()
                kcalRegex.find(window)?.groupValues?.get(1)?.toDecimalOrNull()?.let { return it }
                kjRegex.find(window)?.groupValues?.get(1)?.toDecimalOrNull()?.let { kj ->
                    return kotlin.math.round(kj / 4.184)
                }
            }
        }
        // Fallback: any kcal token anywhere in the label
        return kcalRegex.find(fullText)?.groupValues?.get(1)?.toDecimalOrNull()
            ?: kjRegex.find(fullText)?.groupValues?.get(1)?.toDecimalOrNull()?.let { kj ->
                kotlin.math.round(kj / 4.184)
            }
    }

    private fun String.toDecimalOrNull(): Double? = this.replace(',', '.').toDoubleOrNull()
}
