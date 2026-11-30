package uk.pku.exchangepku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogIntegrityTest {

    @Test
    fun `catalog_uk_pku json loads with unique IDs, all UK ACBS suppliers, and valid Amber weights`() {
        val catalog = UkPkuCatalogLoader.loadDefault()
        assertTrue("Catalog should contain at least 80 curated items", catalog.items.size >= 80)

        val ids = catalog.items.map { it.id }
        assertEquals("Catalog IDs must be strictly unique", ids.size, ids.toSet().size)

        val brands = catalog.items.map { it.brand.lowercase() }.toSet()
        listOf("vitaflo", "nutricia", "promin", "loprofin", "mevalia", "taranis", "juvela", "metax", "cambrooke", "galen", "aproten").forEach { required ->
            assertTrue("Missing UK ACBS supplier: $required", brands.any { it.contains(required) })
        }

        catalog.items.filter {
            it.category == CatalogCategory.NSPKU_AMBER || it.category == CatalogCategory.ACBS_EXCHANGE_EXCEPTION
        }.forEach { item ->
            assertNotNull("Missing amberGramsPerExchange on ${item.id}", item.amberGramsPerExchange)
            assertTrue("amberGramsPerExchange must be positive on ${item.id}", item.amberGramsPerExchange!! > 0.0)
        }
    }

    @Test
    fun `pku_rules json loads cleanly and compiles all regex rules`() {
        val ruleset = PkuRulesLoader.loadDefault()
        val calc = PkuExchangeCalculator(ruleset)
        assertTrue(ruleset.amberListWeights.size >= 25)
        assertTrue(ruleset.proteinSubstitutes.size >= 20)
        assertTrue(ruleset.prescribableAcbsExceptions.size >= 4)
        assertTrue(calc.isLikelySubstitute("PKU sphere 20 Red Berry"))
    }
}
