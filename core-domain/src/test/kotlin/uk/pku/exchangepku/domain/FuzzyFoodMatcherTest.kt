package uk.pku.exchangepku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyFoodMatcherTest {

    private val catalog = UkPkuCatalogLoader.loadDefault()
    private val searchables = catalog.items.map {
        FuzzyFoodMatcher.SearchableItem(
            item = it,
            name = it.name,
            brand = it.brand,
            keywords = it.searchKeywords
        )
    }

    @Test
    fun `search is completely case insensitive`() {
        val upper = FuzzyFoodMatcher.rankMatches("BROCCOLI", searchables)
        val mixed = FuzzyFoodMatcher.rankMatches("bRoCcOlI", searchables)
        val lower = FuzzyFoodMatcher.rankMatches("broccoli", searchables)
        assertTrue(upper.isNotEmpty())
        assertEquals(upper.first().id, lower.first().id)
        assertEquals(mixed.first().id, lower.first().id)
    }

    @Test
    fun `handles common spelling mistakes and transposed letters`() {
        // Missing letter: "brocoli" -> Broccoli
        val brocoli = FuzzyFoodMatcher.rankMatches("brocoli", searchables)
        assertTrue(brocoli.any { it.id == "amber_broccoli" })

        // Wrong vowel: "loprofen" -> Loprofin
        val loprofen = FuzzyFoodMatcher.rankMatches("loprofen", searchables)
        assertTrue(loprofen.any { it.brand.equals("Loprofin", ignoreCase = true) })

        // Transposition + typo: "pormin sausge" -> Promin Sausage Mix
        val sausage = FuzzyFoodMatcher.rankMatches("pormin sausge", searchables)
        assertEquals("acbs_exc_promin_sausage_mix", sausage.first().id)

        // Phonetic typo: "cauliflour" -> Cauliflower
        val cauli = FuzzyFoodMatcher.rankMatches("cauliflour", searchables)
        assertTrue(cauli.any { it.id == "amber_cauliflower" })

        // Missing space: "pkuair20" -> PKU air 20
        val air = FuzzyFoodMatcher.rankMatches("pkuair20", searchables)
        assertEquals("sub_vitaflo_pku_air_20", air.first().id)

        // Extra letter: "bananna" -> Banana
        val banana = FuzzyFoodMatcher.rankMatches("bananna", searchables)
        assertTrue(banana.any { it.id == "green_banana" })
    }
}
