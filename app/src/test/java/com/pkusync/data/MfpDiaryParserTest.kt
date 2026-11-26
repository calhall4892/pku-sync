package com.pkusync.data

import com.pkusync.domain.FoodClassification
import com.pkusync.domain.MealSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class MfpDiaryParserTest {

    @Test
    fun `parses MFP public diary HTML across standard and custom PKU Substitutes slots`() {
        val sampleHtml = """
            <html>
              <body>
                <table class="table0">
                  <tr class="meal_header">
                    <td class="first alt">Breakfast</td>
                    <td class="alt">Calories kcal</td>
                    <td class="alt">Carbs g</td>
                    <td class="alt">Fat g</td>
                    <td class="alt">Protein g</td>
                  </tr>
                  <tr>
                    <td class="first alt">Kellogg's Cornflakes, 28g</td>
                    <td>106</td>
                    <td>24</td>
                    <td>0</td>
                    <td>2.0</td>
                  </tr>
                  <tr class="bottom">
                    <td class="first">Totals</td>
                    <td>106</td>
                    <td>24</td>
                    <td>0</td>
                    <td>2.0</td>
                  </tr>
                  <tr class="meal_header">
                    <td class="first alt">Lunch</td>
                  </tr>
                  <tr>
                    <td class="first alt">Jacket Potato with Butter, 200g</td>
                    <td>280</td>
                    <td>42</td>
                    <td>9</td>
                    <td>4.5</td>
                  </tr>
                  <tr class="meal_header">
                    <td class="first alt">PKU Substitutes</td>
                  </tr>
                  <tr>
                    <td class="first alt">Vitaflo PKU air 20 Gold, 1 pouch</td>
                    <td>100</td>
                    <td>2</td>
                    <td>0</td>
                    <td>20</td>
                  </tr>
                  <tr>
                    <td class="first alt">Vitaflo PKU sphere 20 Vanilla, 1 sachet</td>
                    <td>120</td>
                    <td>5</td>
                    <td>1</td>
                    <td>20</td>
                  </tr>
                </table>
              </body>
            </html>
        """.trimIndent()

        val items = MfpDiaryParser.parseDiaryHtml(sampleHtml)

        assertEquals(4, items.size)

        assertEquals("Kellogg's Cornflakes, 28g", items[0].name)
        assertEquals(MealSlot.BREAKFAST, items[0].mealSlot)
        assertEquals(2.0, items[0].proteinGrams, 0.001)
        assertEquals(FoodClassification.NATURAL, items[0].classification)

        assertEquals("Jacket Potato with Butter, 200g", items[1].name)
        assertEquals(MealSlot.LUNCH, items[1].mealSlot)
        assertEquals(4.5, items[1].proteinGrams, 0.001)
        assertEquals(FoodClassification.NATURAL, items[1].classification)

        assertEquals("Vitaflo PKU air 20 Gold, 1 pouch", items[2].name)
        assertEquals(MealSlot.PKU_SUBSTITUTES, items[2].mealSlot)
        assertEquals(20.0, items[2].proteinGrams, 0.001)
        assertEquals(FoodClassification.SUBSTITUTE, items[2].classification)

        assertEquals("Vitaflo PKU sphere 20 Vanilla, 1 sachet", items[3].name)
        assertEquals(MealSlot.PKU_SUBSTITUTES, items[3].mealSlot)
        assertEquals(20.0, items[3].proteinGrams, 0.001)
        assertEquals(FoodClassification.SUBSTITUTE, items[3].classification)
    }
}
