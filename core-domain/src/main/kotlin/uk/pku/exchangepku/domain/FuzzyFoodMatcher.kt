package uk.pku.exchangepku.domain

import kotlin.math.min

/**
 * Pure Kotlin case-insensitive, typo-tolerant food search engine.
 * Handles:
 * - Any casing ("BROCCOLI", "pKu AiR", "dolmio")
 * - Missing spaces / hyphens ("pkuair20" -> "PKU air 20", "snopro" -> "Sno-Pro")
 * - Common spelling mistakes via Damerau-Levenshtein edit distance
 *   (e.g. "brocoli" -> "Broccoli", "loprofen" -> "Loprofin", "sausge" -> "Sausage",
 *    "cauliflour" -> "Cauliflower", "potatos" -> "Potatoes")
 */
object FuzzyFoodMatcher {

    data class SearchableItem<T>(
        val item: T,
        val name: String,
        val brand: String,
        val keywords: String = "",
        val isFavorite: Boolean = false,
        val lastUsedEpochMs: Long = 0L
    )

    fun <T> rankMatches(
        query: String,
        candidates: List<SearchableItem<T>>,
        limit: Int = 50
    ): List<T> {
        val normalizedQuery = normalizeText(query)
        if (normalizedQuery.isEmpty()) {
            return candidates
                .sortedWith(
                    compareByDescending<SearchableItem<T>> { it.isFavorite }
                        .thenByDescending { it.lastUsedEpochMs }
                        .thenBy { it.name.lowercase() }
                )
                .take(limit)
                .map { it.item }
        }

        val queryTokens = normalizedQuery.split(" ").filter { it.isNotEmpty() }
        val compactQuery = normalizedQuery.replace(" ", "")

        return candidates.mapNotNull { candidate ->
            val score = scoreCandidate(normalizedQuery, compactQuery, queryTokens, candidate)
            if (score > 0.0) candidate to score else null
        }
            .sortedWith(
                compareByDescending<Pair<SearchableItem<T>, Double>> { it.second }
                    .thenByDescending { it.first.isFavorite }
                    .thenByDescending { it.first.lastUsedEpochMs }
                    .thenBy { it.first.name.lowercase() }
            )
            .take(limit)
            .map { it.first.item }
    }

    internal fun scoreCandidate(
        normalizedQuery: String,
        compactQuery: String,
        queryTokens: List<String>,
        candidate: SearchableItem<*>
    ): Double {
        val normName = normalizeText(candidate.name)
        val normBrand = normalizeText(candidate.brand)
        val normFull = normalizeText("${candidate.brand} ${candidate.name} ${candidate.keywords}")
        val compactFull = normFull.replace(" ", "")
        val targetWords = normFull.split(" ").filter { it.isNotEmpty() }.distinct()

        var score = 0.0

        // Exact / prefix / direct substring bonuses
        when {
            normName == normalizedQuery || normFull == normalizedQuery -> score += 200.0
            normName.startsWith(normalizedQuery) -> score += 140.0
            normBrand.startsWith(normalizedQuery) -> score += 110.0
            normFull.contains(normalizedQuery) -> score += 90.0
            compactQuery.length >= 3 && compactFull.contains(compactQuery) -> score += 85.0
        }

        // Token-by-token fuzzy matching (every query token must match either directly or within edit distance)
        var tokenScoreSum = 0.0
        var matchedTokenCount = 0

        for (qTok in queryTokens) {
            var bestTokScore = 0.0

            // Direct word match or prefix
            for (tWord in targetWords) {
                when {
                    tWord == qTok -> bestTokScore = maxOf(bestTokScore, 45.0)
                    tWord.startsWith(qTok) -> bestTokScore = maxOf(bestTokScore, 36.0)
                    qTok.length >= 3 && tWord.contains(qTok) -> bestTokScore = maxOf(bestTokScore, 26.0)
                    else -> {
                        val maxEdits = maxAllowedEdits(qTok.length)
                        if (maxEdits > 0 && kotlin.math.abs(tWord.length - qTok.length) <= maxEdits) {
                            val dist = damerauLevenshtein(qTok, tWord)
                            if (dist <= maxEdits) {
                                val fuzzyPts = when (dist) {
                                    1 -> 24.0
                                    2 -> 14.0
                                    else -> 8.0
                                }
                                bestTokScore = maxOf(bestTokScore, fuzzyPts)
                            }
                        } else if (maxEdits > 0 && tWord.length > qTok.length + maxEdits && qTok.length >= 4) {
                            // Compare against prefix of longer word (e.g. "caulifl" vs "cauliflower")
                            val prefix = tWord.take(qTok.length)
                            val dist = damerauLevenshtein(qTok, prefix)
                            if (dist <= 1) {
                                bestTokScore = maxOf(bestTokScore, 18.0)
                            }
                        }
                    }
                }
            }

            // Compact fallback (e.g., "air20" inside "pkuair20")
            if (bestTokScore == 0.0 && qTok.length >= 3 && compactFull.contains(qTok)) {
                bestTokScore = 22.0
            }

            if (bestTokScore > 0.0) {
                matchedTokenCount++
                tokenScoreSum += bestTokScore
            }
        }

        if (matchedTokenCount == 0 && score == 0.0) return 0.0

        // Require all query tokens to match for multi-word queries unless almost all matched cleanly
        val coverage = matchedTokenCount.toDouble() / queryTokens.size.toDouble()
        if (queryTokens.size >= 2 && coverage < 0.65 && score == 0.0) {
            return 0.0
        }

        val total = score + (tokenScoreSum * coverage) + if (candidate.isFavorite) 5.0 else 0.0
        return total
    }

    private fun maxAllowedEdits(length: Int): Int = when {
        length <= 2 -> 0
        length <= 5 -> 1
        else -> 2
    }

    fun normalizeText(raw: String): String {
        return raw.lowercase()
            .replace('é', 'e')
            .replace('è', 'e')
            .replace('ä', 'a')
            .replace('ö', 'o')
            .replace('ü', 'u')
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    /**
     * Optimal String Alignment (Damerau-Levenshtein) distance:
     * treats adjacent character transpositions (e.g. "pormin" -> "promin", "brococli") as 1 edit.
     */
    fun damerauLevenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j

        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[m][n]
    }
}
