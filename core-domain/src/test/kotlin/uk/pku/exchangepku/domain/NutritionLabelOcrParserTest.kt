package uk.pku.exchangepku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionLabelOcrParserTest {

    @Test
    fun `parses standard UK supermarket back-of-pack nutrition table`() {
        val ocr = """
            NUTRITION INFORMATION
            Typical values    Per 100g    Per serving (30g)
            Energy            1890kJ / 452kcal   567kJ / 136kcal
            Fat               18.5g       5.6g
            of which saturates 2.1g       0.6g
            Carbohydrate      64.2g       19.3g
            of which sugars   3.4g        1.0g
            Fibre             4.1g        1.2g
            Protein           6.3g        1.9g
            Salt              1.1g        0.33g
        """.trimIndent()

        val parsed = NutritionLabelOcrParser.parse(ocr)
        assertEquals(452.0, parsed.kcalPer100g!!, 0.01)
        assertEquals(18.5, parsed.fatPer100g!!, 0.01)
        assertEquals(64.2, parsed.carbsPer100g!!, 0.01)
        assertEquals(6.3, parsed.proteinPer100g!!, 0.01)
        assertFalse(parsed.isTraceOrUnderHalfProtein)
        assertFalse(parsed.containsAspartame)
        assertFalse(parsed.containsGelatine)
    }

    @Test
    fun `handles UK under 0_5g and Trace protein labels cleanly`() {
        val underHalf = NutritionLabelOcrParser.parse(
            "Energy 210kJ / 50kcal\nFat <0.5g\nCarbohydrate 11.2g\nProtein <0.5g"
        )
        assertEquals(0.4, underHalf.proteinPer100g!!, 0.01)
        assertTrue(underHalf.isTraceOrUnderHalfProtein)

        val trace = NutritionLabelOcrParser.parse(
            "Energy 120kcal\nFat Trace\nCarbohydrates 30g\nProtein Trace"
        )
        assertEquals(0.0, trace.proteinPer100g!!, 0.01)
        assertTrue(trace.isTraceOrUnderHalfProtein)
    }

    @Test
    fun `converts kJ to kcal when kcal is missing from OCR`() {
        val parsed = NutritionLabelOcrParser.parse("Energy 837 kJ\nProtein 2.5g")
        assertEquals(200.0, parsed.kcalPer100g!!, 1.0)
        assertEquals(2.5, parsed.proteinPer100g!!, 0.01)
    }

    @Test
    fun `detects Aspartame E951, Phenylalanine source warning, and Gelatine`() {
        val dietDrink = NutritionLabelOcrParser.parse(
            "Carbonated Water, Colour (Caramel), Sweeteners (Aspartame, Acesulfame K). Contains a source of Phenylalanine. Energy 1kcal Protein 0g"
        )
        assertTrue(dietDrink.containsAspartame)
        assertFalse(dietDrink.containsGelatine)

        val e951 = NutritionLabelOcrParser.parse("Ingredients: Water, Citric Acid, Sweetener (E951)")
        assertTrue(e951.containsAspartame)

        val sweets = NutritionLabelOcrParser.parse(
            "Ingredients: Glucose Syrup, Sugar, Beef Gelatine, Dextrose. Protein 6.9g"
        )
        assertTrue(sweets.containsGelatine)
        assertEquals(6.9, sweets.proteinPer100g!!, 0.01)
    }

    @Test
    fun `handles European comma decimals and blank text safely`() {
        val comma = NutritionLabelOcrParser.parse("Energy 355 kcal\nCarbohydrate 72,5g\nFat 1,2g\nProtein 0,4g")
        assertEquals(72.5, comma.carbsPer100g!!, 0.01)
        assertEquals(1.2, comma.fatPer100g!!, 0.01)
        assertEquals(0.4, comma.proteinPer100g!!, 0.01)

        val blank = NutritionLabelOcrParser.parse("   ")
        assertNull(blank.proteinPer100g)
        assertFalse(blank.hasAnyNutrient)
    }
}
