# NHS & NSPKU Dietary Rules Research Specification

**Purpose:** Authoritative UK Phenylketonuria (PKU) dietary calculation reference extracted from **National Society for Phenylketonuria (`nspku.org`)** dietary booklets, **British Inherited Metabolic Disease Group (BIMDG)** Dietitians Group national consensus statements, and UK **ACBS** manufacturer technical sheets (Vitaflo, Nutricia, Cambrooke, Galen, Promin, Mevalia, Taranis, Juvela, Fate).

This document serves as the Phase 1 specification to replace the naive `1g protein = 1 exchange` heuristic in **PKU Sync** (`:core-domain`) with clinically faithful NHS/NSPKU exchange rules.

> **Clinical Disclaimer:** This specification summarises published UK NHS/NSPKU and BIMDG dietary rules for software modelling. Individual tolerance, maternal PKU protocols, and regional metabolic centre guidance always supersede general tables. Users must confirm exchange rules with their NHS metabolic dietitian.

---

## 1. Why a Blanket `1g Protein = 1 Exchange` Rule Fails in Practice

MyFitnessPal's food database records **total crude protein (g)**, not Phenylalanine (mg). Applying `1g protein = 1 exchange` blindly produces systematic errors for UK PKU patients:

| Example Food Logged in MFP | Crude Protein in MFP | Naive `1g = 1 ex` | Official NHS / NSPKU Rule | Error Avoided |
|---|---:|---:|---:|---|
| Medium Banana (118g) | ~1.3g | 1.3 ex | **0.0 ex** (Green List) | Prevents +1.3 ex overcount |
| Boiled Potato (80g) | ~1.6g | 1.6 ex | **1.0 ex** (Amber: 80g = 1 ex) | Prevents +0.6 ex overcount |
| Broccoli (60g) | ~1.7g | 1.7 ex | **1.0 ex** (Amber: 60g = 1 ex) | Prevents +0.7 ex overcount |
| Roast Potato (110g) | ~2.6g | 2.6 ex | **2.0 ex** (Amber: 55g = 1 ex) | Prevents +0.6 ex overcount |
| Chips / Fries (90g) | ~2.5g | 2.5 ex | **2.0 ex** (Amber: 45g = 1 ex) | Prevents +0.5 ex overcount |
| Vitaflo PKU air 20 (1 pouch) | 20.0g | 20.0 ex | **0.0 ex** (20g Substitute Protein) | Critical separation |
| Vitaflo PKU sphere 20 Powder | 20.0g | 20.0 ex | **0.72 ex** (36mg Phe GMP) or **0 ex** if dietitian-adjusted | Accurate GMP tracking |
| Loprofin Low-Protein Pasta (100g) | ~0.4g | 0.4 ex | **0.0 ex** (ACBS SLPF ≤ 0.5g/100g) | Prevents false exchanges |

---

## 2. Standard Calculation Formula & BIMDG / NSPKU Rounding Conventions

### 2.1 Core UK Exchange Definition
- **1 Protein Exchange = 50 mg Phenylalanine ≈ 1.0 g natural protein** (used for manufactured/packaged foods, cereals, grains, bread, ordinary pasta, rice, dairy, and compound meals) *(NSPKU Food Exchanges in PKU; BIMDG Consensus)*.
- **Ready Reckoner Formula (from UK nutrition labels):**
  $$\text{Weight of food for 1 exchange (g)} = \frac{100}{\text{Protein per 100g on label}}$$
- **Exchanges from a weighed portion (packaged/general food):**
  $$\text{Raw Protein in Portion (g)} = \frac{\text{Portion Weight (g)} \times \text{Protein per 100g}}{100}$$
- **Fixed Dairy Benchmark:**
  - **Ordinary Cow's Milk:** `30 mL = 1 exchange` *(NSPKU Food Exchanges; ~3.3–3.4g protein/100mL)*.

### 2.2 Official BIMDG / NSPKU Consensus Rounding Scale (Per Portion)
To eliminate inconsistencies across UK clinics when reading food labels, the BIMDG Dietitians Group & NSPKU published a standardised half-exchange rounding scale for individual portions *(MacDonald et al., BIMDG Consensus Statements)*:

| Protein in Portion (g) | Official Exchange Allocation | Notes |
|---|---:|---|
| **≤ 0.3 g** | **0.0 exchanges** (Exchange-Free) | Provided cumulative daily intake of `≤ 0.3g` items stays `≤ 0.5g` total protein |
| **0.4 g – 0.7 g** | **0.5 exchanges** | Half exchange |
| **0.8 g – 1.2 g** | **1.0 exchange** | 1 full exchange |
| **1.3 g – 1.7 g** | **1.5 exchanges** | 1.5 exchanges |
| **1.8 g – 2.2 g** | **2.0 exchanges** | 2 full exchanges |
| *Continues in 0.5g bands* | `floor((g + 0.25) / 0.5) * 0.5` (for `g > 0.3`) | Breakpoints at `.35`, `.75`, `1.25`, `1.75`, `2.25`, ... |

> **Implementation Note for `:core-domain`:** Support both **Exact decimal** mode (e.g., `1.6 ex`) and **BIMDG 0.5-Exchange Rounding** mode (defaulting to configurable setting so power users and strict clinics can choose either).

---

## 3. Amber List — Weight-Based Fruit, Vegetable & Potato Exchanges (`50 mg Phe = 1 Exchange`)

Fruits, vegetables, and potatoes have lower Phenylalanine-to-protein ratios than animal/grain proteins (~3–4% Phe vs ~5% Phe). Therefore, **NSPKU mandates using pre-analysed gram weights (`50 mg Phe = 1 exchange`) rather than raw nutrition-label protein** *(NSPKU "Fruit and Vegetables in PKU" & Birmingham Children's Hospital Metabolic Dietitians)*.

### 3.1 Potatoes & Starchy Tubers (Preparation-Dependent)
Water loss during roasting, frying, or dehydration concentrates Phenylalanine per 100g, so preparation method strictly determines exchange weight:

| Food & Preparation | Weight for 1 Exchange (50 mg Phe) | Exchanges per 100g | Notes / Variants |
|---|---:|---:|---|
| **Boiled Potato** (new or old) | **80 g** | `1.25 ex / 100g` | Plain boiled / steamed |
| **Mashed Potato** (no ordinary milk) | **80 g** | `1.25 ex / 100g` | Made with butter/margarine or LP milk; add milk exchanges if cow's milk used |
| **Jacket / Baked Potato** | **80 g** | `1.25 ex / 100g` | Flesh + skin cooked weight |
| **Roast Potato** | **55 g** | `1.82 ex / 100g` | Higher Phe density due to water loss |
| **Chips / French Fries** | **45 g** | `2.22 ex / 100g` | Oven, air-fried, or deep-fried plain potato chips |
| **Canned New Potatoes** (drained) | **100 g** | `1.00 ex / 100g` | Higher water content |
| **Instant Mashed Potato (dry powder)** | **10 g** | `10.00 ex / 100g` | Dehydrated dry weight |
| **Yam** | **60 g** | `1.67 ex / 100g` | Distinct from sweet potato (Green list) |
| **Hash Browns / Potato Waffles** | **~38–40 g** (or 1 item) | Label check | Processed/coated potato products (croquettes, gnocchi, crisps, coated wedges) often contain wheat/rice flour — **fall back to package protein label** |

### 3.2 Amber List Vegetables (Weighed — `50 mg Phe = 1 Exchange`)

| Vegetable & Variant | Weight for 1 Exchange (50 mg Phe) | Exchanges per 100g | Raw / Cooked / Tinned Distinctions |
|---|---:|---:|---|
| **Asparagus** | **60 g** | `1.67 ex / 100g` | Standard cooked/trimmed spears |
| **Bamboo Shoots (raw)** | **60 g** | `1.67 ex / 100g` | Raw weight |
| **Beansprouts** | **60 g** | `1.67 ex / 100g` | Fresh/stir-fried |
| **Broccoli** (standard, Tenderstem, Purple Sprouting) | **60 g** | `1.67 ex / 100g` | Applies across all 3 broccoli varieties |
| **Brussels Sprouts** | **60 g** | `1.67 ex / 100g` | Boiled/steamed |
| **Cauliflower** | **60 g** | `1.67 ex / 100g` | Boiled/steamed/raw florets |
| **Mange Tout** | **60 g** | `1.67 ex / 100g` | Whole pods |
| **Sugar Snap Peas** | **60 g** | `1.67 ex / 100g` | Whole pods |
| **Sun-Dried Tomatoes** | **50 g** | `2.00 ex / 100g` | Concentrated/dried (fresh/tinned tomatoes are Green) |
| **Sweetcorn Kernels** | **35 g** | `2.86 ex / 100g` | Fresh, frozen, or tinned kernels |
| **Corn on the Cob** | **4 cm** (~55 g on cob) | `1.82 ex / 100g` | Cob weight includes inedible core |
| **Kale** (including Cavolo Nero) | **35 g** | `2.86 ex / 100g` | Curly kale / black kale |
| **Spring Greens** | **35 g** | `2.86 ex / 100g` | Dark leafy brassica |
| **Frozen Mixed Vegetables** | **30 g** | `3.33 ex / 100g` | Due to peas & sweetcorn content |
| **Vine Leaves** | **30 g** | `3.33 ex / 100g` | Stuffed vine leaves require full label check (rice) |
| **Peas** (fresh, frozen, petit pois, tinned, mushy) | **25 g** | `4.00 ex / 100g` | All standard garden/mushy pea formats |
| **Spinach** (boiled or baby spinach) | **25 g** | `4.00 ex / 100g` | Applies to both boiled and baby spinach |
| **Broad Beans** | **20 g** | `5.00 ex / 100g` | Legume — high Phe density |
| **Baked Beans** (in tomato sauce) | **20 g** | `5.00 ex / 100g` | Haricot beans — high Phe density |

> **High-Protein Legumes Excluded from Amber Fruit/Veg:** Edamame (soya beans), chickpeas, lentils, kidney beans, black beans, butter beans, tofu, and Quorn are **Red / High-Protein foods** — never treated as free veg; must be strictly counted via protein label (or avoided per dietitian plan).

### 3.3 Amber List Fruits (Weighed — `50 mg Phe = 1 Exchange`)

| Fruit & Variant | Weight for 1 Exchange (50 mg Phe) | Exchanges per 100g | Notes |
|---|---:|---:|---|
| **Figs** | **60 g** | `1.67 ex / 100g` | Explicitly weighed on NSPKU Amber list (check dried figs via label if concentrated) |
| **Passion Fruit** | **40 g** | `2.50 ex / 100g` | Pulp & seeds |
| **Goji Berries** (dried) | *Label calculation* | Label check | Explicitly excluded from NSPKU dried-fruit Green List (`"Dried fruit – not Goji berries"`) |

---

## 4. Green List — Exchange-Free Foods (`0 Exchanges`) & Exceptions

### 4.1 Exchange-Free Fruits & Vegetables (`≤ 75 mg Phe / 100 g` UK Threshold)
Under NSPKU guidance, fruits and vegetables containing **≤ 75 mg Phe per 100g** are classified as **Green List (Exchange-Free)** and eaten freely without weighing *(note: UK clinical studies have also investigated a `76–100 mg Phe / 100g` tier for certain greens, but official NSPKU guidance retains the Amber list weights above unless individually liberalised by a metabolic dietitian)*.

- **Green List Fruits (0 Exchanges):**
  Apples, apricots, **avocado**, **banana** (fresh and dried banana chips), blackberries, blueberries, cherries, clementines, **dates**, grapefruit, grapes, **jackfruit**, kiwi, lemons, limes, mandarins, mango, melons (cantaloupe, honeydew, watermelon), nectarines, oranges, peaches, pears, pineapple, **plantain** (plain), plums, raspberries, strawberries, tangerines, and standard dried fruits (*raisins, sultanas, currants, dried apricots, dried apple/mango — excluding Goji berries and Figs*).
- **Green List Vegetables (0 Exchanges):**
  Artichokes, aubergines (eggplant), **baby corn** (no developed kernels), green beans (French, runner, dwarf), beetroot, cabbage (white, red, savoy), carrots, **cassava** (yucca), celery, plain chestnuts, courgettes (zucchini), cucumbers, fennel, garlic, leeks, lettuce (all varieties), **mushrooms**, **okra**, onions (white, red, spring), **pak choi**, **parsnips**, peppers (bell/chilli), pumpkin, radishes, swede, **sweet potatoes** (plain/uncoated — *note: coated/battered commercial sweet potato fries must be calculated from the nutrition label!*), tomatoes (fresh, tinned, passata, tomato purée), **water chestnuts** (fresh & tinned), watercress.

### 4.2 Packaged & Manufactured Exchange-Free Thresholds (BIMDG / NSPKU Consensus)
Rather than a single flat cut-off, UK clinical consensus sets **category-specific protein-per-100g/100mL thresholds** based on typical daily consumption volume:

| Food Category | Exchange-Free Threshold | Exceeding Threshold Rule |
|---|---:|---|
| **General packaged/manufactured foods** | **≤ 0.5 g protein / 100 g** | Count using `1g protein = 1 ex` (or BIMDG 0.5 rounding) |
| **Plant milks & milk alternatives** | **≤ 0.1 g protein / 100 mL** | Stricter due to high daily fluid volumes; `> 0.1g/100mL` must be counted |
| **Cook-in, pasta, stir-fry & pour-over sauces** | **≤ 1.0 g protein / 100 g (or 100 mL)** | Count if `> 1.0g/100g` (especially sauces containing wheat flour/cream/cheese) |
| **Mayonnaise, salad cream & oil dressings** | **≤ 1.0 g protein / 100 g** | Count if `> 1.0g/100g` |
| **Soya sauce (light/dark)** | **≤ 1.5 g protein / 100 g (or 100 mL)** | Higher cut-off due to small seasoning portions |
| **Fats, oils, sugars, herbs & spices** | Always exchange-free | Butter, margarine, vegetable/olive oil, sugar, honey, golden syrup, jam, fresh/dried herbs, spices, salt, pepper, vinegar, mint sauce/jelly, black tea/coffee, water, aspartame-free squash |

**Examples of Branded Exchange-Free Sauces Cited in NSPKU Branded Lists** *(always verify current label as recipes change)*:
- *Amoy* (Thai Sweet Chilli, Dark Soy Sauce ≤ 1.5g/100mL)
- *Blue Dragon* (Chow Mein, Sweet Chilli & Garlic, Dark Soy Sauce)
- *Dolmio* (Original Bolognese, Tomato Sauce for Lasagne, Tomato & Basil Stir-In)
- *Lloyd Grossman* (Bolognaise, Tomato & Basil)
- *Sharwood's* (Balti, Sweet & Sour, Chinese Curry)
- *Uncle Ben's / Ben's Original* (Sweet & Sour, Curry sauces)
- Supermarket soy sauces meeting `≤ 1.5g/100mL` (*Sainsbury's, Tesco, Waitrose Cooks' Ingredients*)

### 4.3 Mandatory Safety & Exclusion Exceptions (Never Auto-Treat as Free)
1. **Aspartame (E951) / "Contains a source of phenylalanine":** Strictly avoided. Aspartame adds free Phenylalanine that does **not** appear in standard protein gram totals on nutrition panels (common in diet fizzy drinks, sugar-free squash, chewing gum, sugar-free jelly, flavoured waters). *Future Phase 2/3 UI should surface an explicit Aspartame warning badge for diet/zero-sugar drinks.*
2. **Gelatine:** Animal collagen protein containing Phe. Sweets, marshmallows, jelly, and desserts containing gelatine are **never** exchange-free even if small.
3. **Concentrated Savoury Enhancers:** Yeast extract (*Marmite*, *Bovril*), meat/vegetable stock cubes, and gravy granules contain concentrated amino acids/Phe and must be counted unless heavily diluted or explicitly verified exchange-free.
4. **Cocoa Solids / Regular Chocolate:** Contains natural protein and must be calculated from nutrition labels unless using specialist low-protein chocolate.

---

## 5. UK PKU Protein Substitutes & ACBS Low-Protein Food Brands

### 5.1 Amino Acid Protein Substitutes (`0 mg Phe` = `0 Exchanges`, Counts 100% Toward Gym / Substitute Protein)

| Manufacturer | Product Lines & MFP Matching Keywords | Format | Phe per Serving |
|---|---|---|---:|
| **Vitaflo** | `PKU air` (15 / 20), `PKU cooler` (10 / 15 / 20), `PKU express` (15 / 20), `PKU gel`, `PKU explore` (5 / 10), `PKU squeezie` / `PKU squeeze`, `PKU start` | RTD liquid pouches, powders, gels | **0 mg** |
| **Nutricia** | `PKU Lophlex` (Powder, LQ 10/20, Select 20, Sensation), `PKU Anamix` (Infant, Junior, First Spoon), `Easiphen`, `XP Maxamum`, `Phlexy-10` (tablets/capsules/sachets) | RTD liquids, powders, gels, tablets | **0 mg** |
| **Galen** | `PKU Easy` (Microtabs, Liquids, Powders) | Slow-release coated microtabs, liquids | **0 mg** |
| **Other / Legacy** | `Phenex`, `Phenyl-Free`, `Periflex`, `PKU Trio` | Powders / formulas | **0 mg** |

### 5.2 GMP-Based Protein Substitutes (Counts Toward Gym / Substitute Protein + Residual Phe per Serving)
Glycomacropeptide (GMP) substitutes are whey-derived and contain a small, fixed residual amount of Phenylalanine. Many NHS clinics bake this into a patient's daily allowance (treating servings as `0 ex` in food tracking), while others count the exact residual Phe (`mg Phe / 50 = exchanges`):

| Manufacturer | Product | Protein Equivalent (PE) | Residual Phe / Serving | Equivalent Exchanges (`÷ 50 mg`) |
|---|---|---:|---:|---:|
| **Vitaflo** | `PKU sphere 20` Powder (sachet) | 20 g | **36 mg** | **0.72 ex** |
| **Vitaflo** | `PKU sphere 20` Liquid (bottle) | 20 g | **30 mg** | **0.60 ex** |
| **Vitaflo** | `PKU sphere 15` Powder (sachet) | 15 g | **28 mg** | **0.56 ex** |
| **Vitaflo** | `PKU sphere NEXT15` Liquid (180 mL) | 15 g | **23 mg** | **0.46 ex** |
| **Nutricia** | `PKU GMPro` Powder (33.3 g sachet) | 10 g | **18 mg** | **0.36 ex** |
| **Nutricia** | `PKU GMPro Mix-In` (12.5 g sachet) | 10 g | **18 mg** | **0.36 ex** |
| **Nutricia** | `PKU GMPro LQ` (250 mL bottle) | 10 g | **18 mg** | **0.36 ex** |
| **Nutricia** | `PKU GMPro Ultra` (33.4 g sachet) | 20 g | **36 mg** | **0.72 ex** |
| **Cambrooke** | `Glytactin BUILD 10` (16 g packet) | 10 g | **10 mg** | **0.20 ex** |
| **Cambrooke** | `Glytactin RTD 15` (250 mL carton) | 15 g | **27 mg** | **0.54 ex** |
| **Cambrooke** | `Glytactin COMPLETE 15` (bar) | 15 g | Low-Phe GMP *(verify label)* | Configurable |

### 5.3 ACBS Prescribable Special Low-Protein Foods (`0 Exchanges` when `≤ 25–50 mg Phe/100g` / `≤ 0.5g protein/100g`)
Approved by the UK Advisory Committee on Borderline Substances (ACBS) on NHS prescription (FP10/GP10):

| Brand | Manufacturer / Distributor | Key Products & MFP Matching Keywords |
|---|---|---|
| **Loprofin** | Nutricia | `loprofin` (sliced bread, pasta, spaghetti, penne, fusilli, flour mix, crackers, cookies, cereal, `sno-pro`, loprofin drink) |
| **Promin** | Firstplay Dietary Foods | `promin` (low-protein pasta, rice, burger mix, sausage mix, cereal flakes, hot breakfast, dessert mix, soup) |
| **Fate** | Vitaflo | `fate` (`fate low protein`, all-purpose mix, cake mix, chocolate cake mix, biscuits) |
| **Juvela** | Juvela | `juvela low protein` (low-protein white/fibre loaves, rolls, baking mixes — *note: match `"juvela"` + `"low protein"` / `"lp"` so standard gluten-free Juvela products are NOT misclassified!*) |
| **Mevalia** | Dr. Schär / Vitaflo | `mevalia` (low-protein pasta, bread, pane casereccio, flour, pizza base, biscuits, frollini, burger/swirl) |
| **Taranis** | Taranis | `taranis` (low-protein fish substitute, dalia/baking mixes, milk substitute, sweet snacks) |
| **Cambrooke** | Cambrooke Therapeutics | `cambrooke` (low-protein baking mixes, cereals, cheese/snacks — distinct from `glytactin` protein substitutes) |

> **Important Matching Edge Case:** *Juvela* also sells regular gluten-free (non-low-protein) products. Keyword auto-classification must require `"low protein"` / `"lp"` alongside `"juvela"`, and any ACBS product whose logged protein density exceeds `> 0.5g/100g` (or `> 25–50 mg Phe/100g`, e.g., certain seasoned mixes) should flag the user to verify the label.

---

## 6. Recommended Rule Engine Evaluation Order (For Phase 2 Implementation in `:core-domain`)

When evaluating any `FoodItemEntry` (from MFP Public Diary, Health Connect item-level records, or future Standalone Open Food Facts entries), apply rules in strict priority order:

1. **Explicit User Override (`foodOverrides`):** Always wins (`NATURAL`, `SUBSTITUTE`, `NSPKU_FREE`, or custom exchange count).
2. **Meal Slot Rule (`PKU_SUBSTITUTES`):** Anything logged in the dedicated 5th MFP slot counts toward **Substitute Protein** (`0` natural exchanges; optional GMP residual Phe handled via user settings).
3. **Protein Substitute Brand Matcher:** Matches Vitaflo / Nutricia / Cambrooke / Galen keywords (Section 5.1 & 5.2) → **Substitute Protein** (`0` natural exchanges; auto-identifies GMP brand/mg Phe if per-food GMP calculation is enabled).
4. **ACBS Special Low-Protein Food Matcher:** Matches `Loprofin`, `Promin`, `Fate`, `Mevalia`, `Taranis`, `Sno-Pro`, `Juvela Low Protein`, `Cambrooke Low Protein` → **NSPKU Free Food (`0` exchanges)** (does not inflate Substitute Protein).
5. **NSPKU Amber List Matcher (Weight-Based `50 mg Phe = 1 ex`):** If food name matches an Amber potato/veg/fruit AND portion weight in grams can be parsed from the MFP serving string (e.g., `"Broccoli, 120g"` → `120 / 60 = 2.0 ex`; `"Boiled Potato, 160g"` → `160 / 80 = 2.0 ex`), compute `weightGrams / gramsPerExchange` instead of crude MFP protein! *(If no gram weight is parseable, fall back to crude protein with an informational UI badge).*
6. **NSPKU Green List Matcher (`0` Exchanges):** If food name matches a plain Green List fruit/veg/herb/spice/fat (excluding compound/coated/dairy-added items like `"sweet potato fries coated"`, `"apple pie"`, `"banana bread"`, `"mushroom soup"`) → **NSPKU Free Food (`0` exchanges)**.
7. **Category Threshold Rule (when per-100g density is known, e.g. future Standalone / Open Food Facts):**
   - Plant milk `≤ 0.1g/100mL` → `0 ex`
   - General food `≤ 0.5g/100g` → `0 ex`
   - Sauce/dressing `≤ 1.0g/100g` → `0 ex`
   - Soy sauce `≤ 1.5g/100g` → `0 ex`
8. **Standard Packaged / Compound Food Fallback:** `naturalProteinGrams / 1.0` (with optional **BIMDG 0.5-Exchange Rounding Scale**: `≤ 0.3g -> 0.0`, `0.4–0.7g -> 0.5`, `0.8–1.2g -> 1.0`, etc.).

---

## 7. Primary Sources & Citations

1. **NSPKU (National Society for Phenylketonuria)** — *Food Exchanges in PKU* & *Dietary Information Guides*: `https://nspku.org`
2. **NSPKU & Birmingham Children's Hospital Metabolic Dietitians** — *Fruit and Vegetables in PKU* (Amber List weight-based 50 mg Phe exchange tables & Green List exchange-free fruit/vegetable tables): `https://nspku.org`
3. **NSPKU** — *Branded Exchange Free Foods List* (Cooking sauces, soy sauces, dressings, condiments, and aspartame label warnings): `https://nspku.org`
4. **BIMDG Dietitians Group / MacDonald et al.** — *British Inherited Metabolic Disease Group National Consensus Statements on Interpreting Food Labels and Protein Allocation in PKU* (Published via MDPI *Nutrients* / PubMed Central, covering the `≤ 0.3g / 0.4–0.7g / 0.8–1.2g` rounding scale, `≤ 0.1g/100mL` plant milk rule, `≤ 0.5g/100g` general rule, `≤ 1.0g/100g` sauces, `≤ 1.5g/100g` soya sauce, and gelatine/aspartame exclusions).
5. **UK ACBS Prescribing Guidelines & Manufacturer Technical Sheets:**
   - **Vitaflo (Nestlé Health Science):** `PKU air`, `PKU sphere 15/20/NEXT15`, `PKU cooler`, `PKU express`, `PKU explore`, `PKU squeezie`, `PKU gel`, `PKU start`, `Fate`
   - **Nutricia Metabolics UK:** `PKU Lophlex`, `PKU Anamix`, `PKU GMPro` (Powder, Mix-In, LQ, Ultra), `Easiphen`, `XP Maxamum`, `Phlexy-10`, `Loprofin`
   - **Cambrooke UK:** `Glytactin` (`BUILD 10`, `RTD 15`, `COMPLETE 15`), Cambrooke low-protein foods
   - **Galen:** `PKU Easy Microtabs`
   - **Firstplay Dietary Foods / Dr. Schär / Taranis / Juvela:** `Promin`, `Mevalia`, `Taranis`, `Juvela` ACBS low-protein ranges
