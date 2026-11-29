package com.pkusync.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive verification suite covering 40+ real-world MyFitnessPal entries
 * against the official NHS / NSPKU ruleset loaded from pku_rules.json.
 */
class PkuExchangeCalculatorTest {

    private val engine = PkuExchangeCalculator(PkuRulesLoader.loadDefault())

    private fun eval(
        name: String,
        protein: Double,
        slot: MealSlot = MealSlot.LUNCH,
        settings: UserSettings = UserSettings(),
        override: FoodClassification? = null,
        servingHint: String? = null
    ): ItemExchangeResult {
        val entry = FoodItemEntry(
            id = "test_${name.hashCode()}",
            name = name,
            mealSlot = slot,
            proteinGrams = protein,
            source = DataSourceType.MFP_PUBLIC_DIARY
        )
        return engine.evaluateItem(entry, settings = settings, userOverride = override, servingHint = servingHint)
    }

    // --- Step 0: ServingNormalizer Tests ---

    @Test
    fun `normalizes multiplied, explicit, imperial, volume, and inferred MFP serving strings`() {
        assertEquals(150.0, ServingNormalizer.normalize("Boiled Potatoes 100g * 1.5")!!.amount, 0.01)
        assertEquals(80.0, ServingNormalizer.normalize("Tesco Broccoli 2 x 40g")!!.amount, 0.01)
        assertEquals(120.0, ServingNormalizer.normalize("Peas 1.5 servings (80g)")!!.amount, 0.01)
        assertEquals(113.398, ServingNormalizer.normalize("Roast Potato 4 oz")!!.amount, 0.05)
        assertEquals(250.0, ServingNormalizer.normalize("Alpro Coconut Milk 250ml")!!.amount, 0.01)
        assertEquals(MeasurementUnit.MILLILITERS, ServingNormalizer.normalize("Alpro Coconut Milk 250ml")!!.unit)
        val inferred = ServingNormalizer.normalize(
            "1 medium jacket potato",
            inferredPortions = engine.ruleset.inferredPortionGrams
        )!!
        assertEquals(220.0, inferred.amount, 0.01)
        assertTrue(inferred.isInferred)
    }

    // --- Step 1: User Overrides ---

    @Test
    fun `case 01 - user override supersedes automatic classification`() {
        val res = eval("Walkers Ready Salted 25g", protein = 1.5, override = FoodClassification.NSPKU_FREE)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(1.5, res.naturalProteinGrams, 0.001)
        assertEquals(RuleApplied.USER_OVERRIDE, res.ruleApplied)
    }

    // --- Step 2: PKU Protein Substitutes (Amino Acid & GMP) ---

    @Test
    fun `case 02 - PKU Sphere 20 Red Berry counts as substitute protein with 36mg GMP Phe metadata`() {
        val res = eval("PKU Sphere 20 Red Berry", protein = 20.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(0.0, res.naturalProteinGrams, 0.001)
        assertEquals(20.0, res.substituteProteinGrams, 0.001)
        assertEquals(36.0, res.matchedGmpPheMg, 0.001)
        assertEquals(RuleApplied.PKU_SUBSTITUTE_BRAND, res.ruleApplied)
    }

    @Test
    fun `case 03 - Vitaflo PKU Air 20 Gold counts as Phe-free substitute protein`() {
        val res = eval("Vitaflo PKU Air 20 Gold", protein = 20.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(20.0, res.substituteProteinGrams, 0.001)
        assertEquals(0.0, res.matchedGmpPheMg, 0.001)
        assertEquals(RuleApplied.PKU_SUBSTITUTE_BRAND, res.ruleApplied)
    }

    @Test
    fun `case 04 - PKU Sphere 20 Liquid Bottle tracks 30mg GMP Phe`() {
        val res = eval("PKU Sphere 20 Liquid Bottle", protein = 20.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(20.0, res.substituteProteinGrams, 0.001)
        assertEquals(30.0, res.matchedGmpPheMg, 0.001)
    }

    @Test
    fun `case 05 - Nutricia PKU Lophlex LQ 20 Juicy Berry`() {
        val res = eval("Nutricia PKU Lophlex LQ 20 Juicy Berry", protein = 20.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(20.0, res.substituteProteinGrams, 0.001)
        assertEquals(RuleApplied.PKU_SUBSTITUTE_BRAND, res.ruleApplied)
    }

    @Test
    fun `case 06 - Nutricia PKU GMPro Ultra Vanilla tracks 36mg GMP Phe`() {
        val res = eval("Nutricia PKU GMPro Ultra Vanilla", protein = 20.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(20.0, res.substituteProteinGrams, 0.001)
        assertEquals(36.0, res.matchedGmpPheMg, 0.001)
    }

    @Test
    fun `case 07 - Cambrooke Glytactin RTD 15 tracks 27mg GMP Phe`() {
        val res = eval("Cambrooke Glytactin RTD 15 Chocolate", protein = 15.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(15.0, res.substituteProteinGrams, 0.001)
        assertEquals(27.0, res.matchedGmpPheMg, 0.001)
    }

    @Test
    fun `case 08 - Galen PKU Easy Microtabs`() {
        val res = eval("Galen PKU Easy Microtabs", protein = 10.0)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(10.0, res.substituteProteinGrams, 0.001)
    }

    // --- Step 3: NSPKU Amber List Weight Lookups (50mg Phe = 1 Exchange) ---

    @Test
    fun `case 09 - Tesco Broccoli Florets 120g uses 60g per exchange instead of MFP crude protein`() {
        val res = eval("Tesco Broccoli Florets 120g", protein = 4.2)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(4.2, res.naturalProteinGrams, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
        assertEquals(ConfidenceLevel.HIGH, res.confidenceLevel)
    }

    @Test
    fun `case 10 - Tenderstem Broccoli 90g`() {
        val res = eval("Tenderstem Broccoli, 90 g", protein = 3.1)
        assertEquals(1.5, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 11 - Boiled Potatoes 160g uses 80g per exchange`() {
        val res = eval("Boiled Potatoes 160g", protein = 3.2)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(3.2, res.naturalProteinGrams, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 12 - Roast Potatoes 110g uses 55g per exchange`() {
        val res = eval("Roast Potatoes 110g", protein = 2.9)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 13 - Homemade Oven Chips 90g uses 45g per exchange`() {
        val res = eval("Homemade Oven Chips 90g", protein = 2.7)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 14 - Canned New Potatoes 100g uses 100g per exchange`() {
        val res = eval("Tesco Tinned New Potatoes 100g", protein = 1.6)
        assertEquals(1.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 15 - Instant Mashed Potato dry powder 20g uses 10g per exchange`() {
        val res = eval("Smash Instant Mash 20g", protein = 1.7)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 16 - Birds Eye Garden Peas 50g uses 25g per exchange`() {
        val res = eval("Birds Eye Garden Peas 50g", protein = 2.7)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 17 - Mushy Peas 75g uses 25g per exchange`() {
        val res = eval("Mushy Peas 75g", protein = 4.1)
        assertEquals(3.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 18 - Sugar Snap Peas 60g uses 60g per exchange not 25g peas`() {
        val res = eval("M&S Sugar Snap Peas 60g", protein = 1.8)
        assertEquals(1.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 19 - Baby Spinach 50g uses 25g per exchange`() {
        val res = eval("Baby Spinach 50g", protein = 1.4)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 20 - Green Giant Sweetcorn 70g uses 35g per exchange`() {
        val res = eval("Green Giant Sweetcorn 70g", protein = 2.1)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 21 - Curly Kale 70g uses 35g per exchange`() {
        val res = eval("Curly Kale 70g", protein = 2.4)
        assertEquals(2.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 22 - Heinz Baked Beans 100g uses 20g per exchange`() {
        val res = eval("Heinz Baked Beans 100g", protein = 4.7)
        assertEquals(5.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, res.ruleApplied)
    }

    @Test
    fun `case 23 - Fresh Figs 120g and Passion Fruit 40g are Amber fruits`() {
        val figs = eval("Fresh Figs 120g", protein = 1.0)
        assertEquals(2.0, figs.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, figs.ruleApplied)

        val passion = eval("Passion Fruit 40g", protein = 0.9)
        assertEquals(1.0, passion.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, passion.ruleApplied)
    }

    @Test
    fun `case 24 - Multiplied MFP serving strings feed cleanly into Amber lookup`() {
        val potatoes = eval("Boiled Potatoes, 100g * 1.5", protein = 3.0)
        assertEquals(1.875, potatoes.exchanges, 0.001) // 150 / 80
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, potatoes.ruleApplied)

        val broccoli = eval("Tesco Broccoli 2 x 60g", protein = 4.0)
        assertEquals(2.0, broccoli.exchanges, 0.001) // 120 / 60
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, broccoli.ruleApplied)
    }

    @Test
    fun `case 25 - Amber food without parseable weight falls back to MFP protein with LOW confidence`() {
        val res = eval("Boiled Broccoli (1 portion)", protein = 2.5)
        assertEquals(2.5, res.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_FALLBACK_NO_WEIGHT, res.ruleApplied)
        assertEquals(ConfidenceLevel.LOW, res.confidenceLevel)
        assertTrue(res.warnings.isNotEmpty())
    }

    // --- Step 4: ACBS Low-Protein Brands, Green List Produce & BIMDG Thresholds ---

    @Test
    fun `case 26 - Loprofin Spaghetti 75g is ACBS Low Protein (0 ex)`() {
        val res = eval("Loprofin Spaghetti 75g", protein = 0.3)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(0.3, res.naturalProteinGrams, 0.001)
        assertEquals(RuleApplied.ACBS_LOW_PROTEIN_BRAND, res.ruleApplied)
    }

    @Test
    fun `case 27 - Promin Low Protein Burger Mix 50g is ACBS Low Protein despite burger keyword`() {
        val res = eval("Promin Low Protein Burger Mix 50g", protein = 0.4)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(RuleApplied.ACBS_LOW_PROTEIN_BRAND, res.ruleApplied)
    }

    @Test
    fun `case 28 - Juvela Low Protein Loaf is ACBS Free while regular Juvela Gluten Free Bread falls back`() {
        val lp = eval("Juvela Low Protein Sliced Loaf 60g", protein = 0.2)
        assertEquals(0.0, lp.exchanges, 0.001)
        assertEquals(RuleApplied.ACBS_LOW_PROTEIN_BRAND, lp.ruleApplied)

        val gf = eval("Juvela Gluten Free White Bread 60g", protein = 2.1)
        assertEquals(2.1, gf.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, gf.ruleApplied)
    }

    @Test
    fun `case 29 - Carrots Boiled 100g is Green List (0 ex)`() {
        val res = eval("Carrots Boiled 100g", protein = 0.7)
        assertEquals(0.0, res.exchanges, 0.001)
        assertEquals(0.7, res.naturalProteinGrams, 0.001)
        assertEquals(RuleApplied.GREEN_LIST_FREE, res.ruleApplied)
    }

    @Test
    fun `case 30 - Medium Banana 118g and Sweet Potato Boiled 150g are Green List (0 ex)`() {
        val banana = eval("Medium Banana 118g", protein = 1.3)
        assertEquals(0.0, banana.exchanges, 0.001)
        assertEquals(RuleApplied.GREEN_LIST_FREE, banana.ruleApplied)

        val sweetPot = eval("Sweet Potato Boiled 150g", protein = 2.4)
        assertEquals(0.0, sweetPot.exchanges, 0.001)
        assertEquals(RuleApplied.GREEN_LIST_FREE, sweetPot.ruleApplied)
    }

    @Test
    fun `case 31 - Sweet Potato Fries 100g bypasses both Amber potato and Green sweet potato`() {
        val res = eval("Sweet Potato Fries 100g", protein = 2.6)
        assertEquals(2.6, res.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, res.ruleApplied)
    }

    @Test
    fun `case 32 - Compound dishes bypass Amber and Green lookups`() {
        val soup = eval("Broccoli & Stilton Soup 300g", protein = 7.5)
        assertEquals(7.5, soup.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, soup.ruleApplied)

        val pie = eval("Apple Pie 120g", protein = 3.4)
        assertEquals(3.4, pie.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, pie.ruleApplied)
    }

    @Test
    fun `case 33 - Walkers Ready Salted 25g crisps use standard protein fallback`() {
        val res = eval("Walkers Ready Salted 25g", protein = 1.5)
        assertEquals(1.5, res.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, res.ruleApplied)
    }

    @Test
    fun `case 34 - BIMDG plant milk uses stricter 0_1g per 100ml threshold`() {
        val oatMilk = eval("Tesco Unsweetened Oat Milk 200ml", protein = 0.6) // 0.3g/100ml > 0.1
        assertEquals(0.6, oatMilk.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, oatMilk.ruleApplied)

        val coconutMilk = eval("Alpro Coconut Drink 200ml", protein = 0.2) // 0.1g/100ml <= 0.1
        assertEquals(0.0, coconutMilk.exchanges, 0.001)
        assertEquals(RuleApplied.LOW_PROTEIN_THRESHOLD_FREE, coconutMilk.ruleApplied)
    }

    @Test
    fun `case 35 - BIMDG sauce (1_0g per 100g) and soy sauce (1_5g per 100ml) thresholds`() {
        val dolmio = eval("Dolmio Original Bolognese Sauce 125g", protein = 1.2) // 0.96g/100g <= 1.0
        assertEquals(0.0, dolmio.exchanges, 0.001)
        assertEquals(RuleApplied.LOW_PROTEIN_THRESHOLD_FREE, dolmio.ruleApplied)

        val soy = eval("Blue Dragon Dark Soy Sauce 15ml", protein = 0.2) // 1.33g/100ml <= 1.5
        assertEquals(0.0, soy.exchanges, 0.001)
        assertEquals(RuleApplied.LOW_PROTEIN_THRESHOLD_FREE, soy.ruleApplied)
    }

    @Test
    fun `case 36 - High risk gelatine exclusion and Aspartame warning`() {
        val haribo = eval("Haribo Starmix 25g", protein = 0.1)
        assertEquals(0.1, haribo.exchanges, 0.001)
        assertEquals(RuleApplied.STANDARD_PROTEIN_FALLBACK, haribo.ruleApplied)

        val pepsiMax = eval("Pepsi Max 330ml", protein = 0.0)
        assertEquals(0.0, pepsiMax.exchanges, 0.001)
        assertTrue(pepsiMax.warnings.any { it.contains("Aspartame", ignoreCase = true) })
    }

    @Test
    fun `case 37 - BIMDG 0_5-exchange rounding scale matches official NHS breakpoints`() {
        val rounded = UserSettings(useBimdgRounding = true)
        assertEquals(0.0, eval("Generic Snack 50g", protein = 0.3, settings = rounded).exchanges, 0.001)
        assertEquals(0.5, eval("Generic Snack 50g", protein = 0.4, settings = rounded).exchanges, 0.001)
        assertEquals(0.5, eval("Generic Snack 50g", protein = 0.7, settings = rounded).exchanges, 0.001)
        assertEquals(1.0, eval("Generic Snack 50g", protein = 0.8, settings = rounded).exchanges, 0.001)
        assertEquals(1.0, eval("Generic Snack 50g", protein = 1.2, settings = rounded).exchanges, 0.001)
        assertEquals(1.5, eval("Generic Snack 50g", protein = 1.3, settings = rounded).exchanges, 0.001)
        assertEquals(1.5, eval("Generic Snack 50g", protein = 1.7, settings = rounded).exchanges, 0.001)
        assertEquals(2.0, eval("Generic Snack 50g", protein = 1.8, settings = rounded).exchanges, 0.001)
        assertEquals(2.0, eval("Generic Snack 50g", protein = 2.2, settings = rounded).exchanges, 0.001)
    }

    @Test
    fun `case 38 - additional nasty UK MFP edge cases`() {
        // Baked beans in tomato sauce still hits Amber 20g/ex
        assertEquals(5.0, eval("Tesco Baked Beans in Tomato Sauce 100g", 4.7).exchanges, 0.001)
        // Mixed dish jacket potato + baked beans safely falls back to label
        assertEquals(7.8, eval("Jacket Potato with Baked Beans 250g", 7.8).exchanges, 0.001)
        // Tortilla chips & cauliflower cheese & peanut butter & potato waffles & goji berries & edamame fall back
        assertEquals(2.1, eval("Doritos Tortilla Chips 30g", 2.1).exchanges, 0.001)
        assertEquals(9.0, eval("Cauliflower Cheese 200g", 9.0).exchanges, 0.001)
        assertEquals(3.8, eval("Tesco Peanut Butter 15g", 3.8).exchanges, 0.001)
        assertEquals(3.2, eval("Birds Eye Potato Waffles 100g", 3.2).exchanges, 0.001)
        assertEquals(4.2, eval("Dried Goji Berries 30g", 4.2).exchanges, 0.001)
        assertEquals(8.8, eval("Tesco Edamame Beans 80g", 8.8).exchanges, 0.001)
        // ACBS brands containing compound words (fish, cake) still match ACBS Free
        assertEquals(0.0, eval("Taranis Fish Substitute 80g", 0.3).exchanges, 0.001)
        assertEquals(0.0, eval("Fate Low Protein Cake Mix 50g", 0.1).exchanges, 0.001)
        assertEquals(0.0, eval("Mevalia Pane Casereccio 60g", 0.2).exchanges, 0.001)
        // Frozen mixed vegetables 90g = 90/30 = 3.0 ex
        assertEquals(3.0, eval("Waitrose Frozen Mixed Vegetables 90g", 2.8).exchanges, 0.001)
    }
}
