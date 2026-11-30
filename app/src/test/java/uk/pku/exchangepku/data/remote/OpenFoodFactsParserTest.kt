package uk.pku.exchangepku.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.pku.exchangepku.domain.CatalogUnitType

class OpenFoodFactsParserTest {

    @Test
    fun `parses UK supermarket barcode JSON with nutrition photo and serving size`() {
        val sampleJson = """
            {
              "status": 1,
              "product": {
                "code": "5000328561085",
                "product_name": "Ready Salted Crisps",
                "brands": "Walkers, PepsiCo",
                "serving_size": "25g",
                "serving_quantity": 25,
                "ingredients_text_en": "Potatoes, Vegetable Oils, Salt",
                "additives_tags": [],
                "image_nutrition_url": "https://images.openfoodfacts.org/images/products/500/032/856/1085/nutrition_en.jpg",
                "nutriments": {
                  "proteins_100g": 6.1,
                  "energy-kcal_100g": 526,
                  "carbohydrates_100g": 51.5,
                  "fat_100g": 31.9
                }
              }
            }
        """.trimIndent()

        val candidate = OpenFoodFactsProvider.parseProductResponse(sampleJson)
        assertNotNull(candidate)
        assertEquals("5000328561085", candidate!!.barcode)
        assertEquals("Ready Salted Crisps", candidate.name)
        assertEquals("Walkers", candidate.brand)
        assertEquals(6.1, candidate.catalogItem.proteinPer100g, 0.01)
        assertEquals(526.0, candidate.catalogItem.kcalPer100g, 0.01)
        assertEquals(25.0, candidate.catalogItem.defaultServingAmount, 0.01)
        assertEquals(CatalogUnitType.GRAMS, candidate.catalogItem.unitType)
        assertFalse(candidate.catalogItem.hasAspartame)
        assertFalse(candidate.catalogItem.hasGelatine)
        assertTrue(candidate.nutritionImageUrl!!.startsWith("https://"))
    }

    @Test
    fun `flags Aspartame E951 on UK diet drinks and Gelatine on sweets`() {
        val dietDrinkJson = """
            {
              "status": 1,
              "product": {
                "code": "5000112637922",
                "product_name": "Diet Coke",
                "brands": "Coca-Cola",
                "serving_size": "330ml",
                "serving_quantity": 330,
                "ingredients_text_en": "Carbonated Water, Colour (Caramel E150d), Sweeteners (Aspartame, Acesulfame K). Contains a source of Phenylalanine.",
                "additives_tags": ["en:e150d", "en:e951", "en:e950"],
                "nutriments": {
                  "proteins_100g": 0.0,
                  "energy-kcal_100g": 0.4
                }
              }
            }
        """.trimIndent()

        val drink = OpenFoodFactsProvider.parseProductResponse(dietDrinkJson)!!
        assertTrue(drink.catalogItem.hasAspartame)
        assertFalse(drink.catalogItem.hasGelatine)
        assertEquals(CatalogUnitType.MILLILITERS, drink.catalogItem.unitType)

        val hariboJson = """
            {
              "status": 1,
              "product": {
                "code": "5012035948276",
                "product_name": "Starmix",
                "brands": "Haribo",
                "ingredients_text_en": "Glucose Syrup, Sugar, Gelatine, Dextrose",
                "additives_tags": ["en:e428"],
                "nutriments": { "proteins_100g": 6.9, "energy-kcal_100g": 343 }
              }
            }
        """.trimIndent()

        val sweets = OpenFoodFactsProvider.parseProductResponse(hariboJson)!!
        assertTrue(sweets.catalogItem.hasGelatine)
        assertFalse(sweets.catalogItem.hasAspartame)
    }

    @Test
    fun `returns null when product status is 0 not found`() {
        assertNull(OpenFoodFactsProvider.parseProductResponse("""{"status": 0, "status_verbose": "product not found"}"""))
    }

    @Test
    fun `parses UK search results list cleanly`() {
        val searchJson = """
            {
              "products": [
                {
                  "code": "5051413123456",
                  "product_name": "Original Bolognese Pasta Sauce",
                  "brands": "Dolmio",
                  "serving_size": "125g",
                  "nutriments": { "proteins_100g": 0.9, "energy-kcal_100g": 45 }
                }
              ]
            }
        """.trimIndent()
        val list = OpenFoodFactsProvider.parseSearchResponse(searchJson)
        assertEquals(1, list.size)
        assertEquals("Dolmio", list[0].brand)
        assertEquals(0.9, list[0].catalogItem.proteinPer100g, 0.01)
    }
}
