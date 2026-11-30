package uk.pku.exchangepku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PkuExchangeCalculatorTest {

    private val engine = PkuExchangeCalculator(PkuRulesLoader.loadDefault())
    private val catalog = UkPkuCatalogLoader.loadDefault()

    private fun eval(
        name: String,
        protein: Double,
        slot: MealSlot = MealSlot.LUNCH,
        settings: UserSettings = UserSettings(),
        override: FoodClassification? = null
    ): ItemExchangeResult {
        val entry = FoodItemEntry(
            id = "test_${name.hashCode()}",
            name = name,
            mealSlot = slot,
            proteinGrams = protein
        )
        return engine.evaluateItem(entry, settings = settings, userOverride = override)
    }

    @Test
    fun `evaluates structured offline catalog items accurately across all UK PKU categories`() {
        val byId = catalog.items.associateBy { it.id }

        val air20 = engine.evaluateCatalogItem(byId.getValue("sub_vitaflo_pku_air_20"), 1.0)
        assertEquals(0.0, air20.exchanges, 0.001)
        assertEquals(20.0, air20.substituteProteinGrams, 0.001)
        assertEquals(0.0, air20.matchedGmpPheMg, 0.001)

        val sphere20 = engine.evaluateCatalogItem(byId.getValue("sub_vitaflo_pku_sphere_20_powder"), 1.0)
        assertEquals(0.0, sphere20.exchanges, 0.001)
        assertEquals(20.0, sphere20.substituteProteinGrams, 0.001)
        assertEquals(36.0, sphere20.matchedGmpPheMg, 0.001)

        val prominSausage = engine.evaluateCatalogItem(byId.getValue("acbs_exc_promin_sausage_mix"), 30.0)
        assertEquals(0.5, prominSausage.exchanges, 0.001)
        assertEquals(RuleApplied.ACBS_EXCHANGE_EXCEPTION, prominSausage.ruleApplied)

        val prominBurger = engine.evaluateCatalogItem(byId.getValue("acbs_exc_promin_burger_mix"), 62.0)
        assertEquals(1.0, prominBurger.exchanges, 0.001)
        assertEquals(RuleApplied.ACBS_EXCHANGE_EXCEPTION, prominBurger.ruleApplied)

        val loprofinPasta = engine.evaluateCatalogItem(byId.getValue("acbs_loprofin_spaghetti"), 75.0)
        assertEquals(0.0, loprofinPasta.exchanges, 0.001)
        assertEquals(RuleApplied.ACBS_LOW_PROTEIN_BRAND, loprofinPasta.ruleApplied)

        val broccoli = engine.evaluateCatalogItem(byId.getValue("amber_broccoli"), 120.0)
        assertEquals(2.0, broccoli.exchanges, 0.001)
        assertEquals(RuleApplied.AMBER_WEIGHT_LOOKUP, broccoli.ruleApplied)

        val boiledPotato = engine.evaluateCatalogItem(byId.getValue("amber_potato_boiled"), 160.0)
        assertEquals(2.0, boiledPotato.exchanges, 0.001)

        val banana = engine.evaluateCatalogItem(byId.getValue("green_banana"), 118.0)
        assertEquals(0.0, banana.exchanges, 0.001)
        assertEquals(RuleApplied.GREEN_LIST_FREE, banana.ruleApplied)
    }

    @Test
    fun `serving normalizer parses multiplied, explicit, imperial, volume, and inferred strings`() {
        assertEquals(150.0, ServingNormalizer.normalize("Boiled Potatoes 100g * 1.5")!!.amount, 0.01)
        assertEquals(80.0, ServingNormalizer.normalize("Tesco Broccoli 2 x 40g")!!.amount, 0.01)
        assertEquals(120.0, ServingNormalizer.normalize("Peas 1.5 servings (80g)")!!.amount, 0.01)
        assertEquals(113.398, ServingNormalizer.normalize("Roast Potato 4 oz")!!.amount, 0.05)
        assertEquals(250.0, ServingNormalizer.normalize("Alpro Coconut Milk 250ml")!!.amount, 0.01)
        val inferred = ServingNormalizer.normalize("1 medium jacket potato", inferredPortions = engine.ruleset.inferredPortionGrams)!!
        assertEquals(220.0, inferred.amount, 0.01)
        assertTrue(inferred.isInferred)
    }

    @Test
    fun `handles UK protein substitutes, ACBS exceptions, Amber weights, Green produce, compound guards and BIMDG rules`() {
        // User Override
        assertEquals(0.0, eval("Walkers Ready Salted 25g", 1.5, override = FoodClassification.NSPKU_FREE).exchanges, 0.001)

        // Substitutes
        val sphere = eval("PKU Sphere 20 Red Berry", 20.0)
        assertEquals(0.0, sphere.exchanges, 0.001)
        assertEquals(20.0, sphere.substituteProteinGrams, 0.001)
        assertEquals(36.0, sphere.matchedGmpPheMg, 0.001)

        assertEquals(20.0, eval("Vitaflo PKU Air 20 Gold", 20.0).substituteProteinGrams, 0.001)
        assertEquals(20.0, eval("Nutricia PKU Lophlex LQ 20", 20.0).substituteProteinGrams, 0.001)
        assertEquals(15.0, eval("Cambrooke Camino Pro", 15.0).substituteProteinGrams, 0.001)
        assertEquals(10.0, eval("Galen PKU Easy Microtabs", 10.0).substituteProteinGrams, 0.001)

        // ACBS Exceptions vs Free
        assertEquals(1.0, eval("Promin Low Protein Burger Mix 62g", 1.1).exchanges, 0.001)
        assertEquals(0.5, eval("Promin Low Protein Sausage Mix 30g", 0.5).exchanges, 0.001)
        assertEquals(1.0, eval("Promin Potato Cake Mix 50g", 1.0).exchanges, 0.001)
        assertEquals(0.5, eval("Taranis Fish Substitute 30g", 0.5).exchanges, 0.001)
        assertEquals(0.0, eval("Loprofin Spaghetti 75g", 0.3).exchanges, 0.001)
        assertEquals(0.0, eval("Promin Low Protein Penne Pasta 75g", 0.2).exchanges, 0.001)
        assertEquals(0.0, eval("Vitaflo Vitabite Bar 25g", 0.0).exchanges, 0.001)
        assertEquals(0.0, eval("MetaX YoguMaxx 50g", 0.1).exchanges, 0.001)
        assertEquals(0.0, eval("Juvela Low Protein Sliced Loaf 60g", 0.2).exchanges, 0.001)
        assertEquals(2.1, eval("Juvela Gluten Free White Bread 60g", 2.1).exchanges, 0.001)

        // Amber weights
        assertEquals(2.0, eval("Tesco Broccoli Florets 120g", 4.2).exchanges, 0.001)
        assertEquals(2.0, eval("Boiled Potatoes 160g", 3.2).exchanges, 0.001)
        assertEquals(2.0, eval("Roast Potatoes 110g", 2.9).exchanges, 0.001)
        assertEquals(2.0, eval("Homemade Oven Chips 90g", 2.7).exchanges, 0.001)
        assertEquals(2.0, eval("Birds Eye Garden Peas 50g", 2.7).exchanges, 0.001)
        assertEquals(1.0, eval("M&S Sugar Snap Peas 60g", 1.8).exchanges, 0.001)
        assertEquals(5.0, eval("Heinz Baked Beans 100g", 4.7).exchanges, 0.001)

        // Green & Compound Dish Guards
        assertEquals(0.0, eval("Carrots Boiled 100g", 0.7).exchanges, 0.001)
        assertEquals(0.0, eval("Medium Banana 118g", 1.3).exchanges, 0.001)
        assertEquals(0.0, eval("Sweet Potato Boiled 150g", 2.4).exchanges, 0.001)
        assertEquals(2.6, eval("Sweet Potato Fries 100g", 2.6).exchanges, 0.001)
        assertEquals(7.5, eval("Broccoli & Stilton Soup 300g", 7.5).exchanges, 0.001)
        assertEquals(7.8, eval("Jacket Potato with Baked Beans 250g", 7.8).exchanges, 0.001)
        assertEquals(1.5, eval("Walkers Ready Salted 25g", 1.5).exchanges, 0.001)

        // BIMDG Category Thresholds & Safety Warnings
        assertEquals(0.6, eval("Tesco Unsweetened Oat Milk 200ml", 0.6).exchanges, 0.001)
        assertEquals(0.0, eval("Alpro Coconut Drink 200ml", 0.2).exchanges, 0.001)
        assertEquals(0.0, eval("Dolmio Original Bolognese Sauce 125g", 1.2).exchanges, 0.001)
        assertEquals(0.0, eval("Blue Dragon Dark Soy Sauce 15ml", 0.2).exchanges, 0.001)
        assertEquals(0.1, eval("Haribo Starmix 25g", 0.1).exchanges, 0.001)
        assertTrue(eval("Pepsi Max 330ml", 0.0).warnings.any { it.contains("Aspartame", ignoreCase = true) })

        // BIMDG 0.5-Exchange Rounding Scale
        val rounded = UserSettings(useBimdgRounding = true)
        assertEquals(0.0, eval("Generic Snack 50g", 0.3, settings = rounded).exchanges, 0.001)
        assertEquals(0.5, eval("Generic Snack 50g", 0.4, settings = rounded).exchanges, 0.001)
        assertEquals(1.0, eval("Generic Snack 50g", 0.8, settings = rounded).exchanges, 0.001)
        assertEquals(1.5, eval("Generic Snack 50g", 1.3, settings = rounded).exchanges, 0.001)
        assertEquals(2.0, eval("Generic Snack 50g", 1.8, settings = rounded).exchanges, 0.001)
    }
}
