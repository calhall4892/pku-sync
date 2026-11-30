# ExchangePKU — Milestone Regression & Testing Guide

To guarantee every new phase builds on a rock-solid foundation without breaking earlier functionality, **no milestone advances until its automated CI gate and on-device smoke test are 100% green**.

---

## Automated Regression Gate (Runs on Every Push & PR)

```bash
python3 scripts/validate_catalog.py
gradle :core-domain:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

1. **Catalog & Regulatory Gate (`scripts/validate_catalog.py`):** Validates `pku_rules.json` + `catalog_uk_pku.json` schemas, compiles all regexes, enforces unique IDs, confirms all UK NHSBSA Part XV ACBS brands are present, parses all Android XML files, and asserts `release` builds set `ENABLE_EXPERIMENTAL_PHE_ESTIMATOR = false`.
2. **Cumulative Unit Tests:** `:core-domain:test` + `:app:testDebugUnitTest` run every test from Milestone 1 onward—never disabling earlier tests.
3. **Dual Build Verification:** Compiles both `assembleDebug` and `assembleRelease` and exports Room DB schemas to `app/schemas/` to catch accidental schema/migration breaks.

---

## Milestone Exit Checklists (Pixel 10 Fold Smoke Tests)

### Milestone 1 — Foundation, Rebrand (`uk.pku.exchangepku`) & Offline UK PKU Library
- **Automated Gate:** `validate_catalog.py`, `PkuCalculatorTest`, `PkuExchangeCalculatorTest`, `CatalogIntegrityTest`, `assembleDebug`, `assembleRelease`.
- **On-Device Smoke Test (3 mins):**
  1. Install `exchangepku-latest.apk` on your Pixel 10 Fold (installs cleanly alongside or replacing old `PKU Sync`).
  2. Turn on **Airplane Mode** (proves 100% offline capability!).
  3. Tap **Add Food** → search & log:
     - `PKU air 20` (`1 pouch`) → **0.0 ex**, **+20g Substitute Protein**.
     - `Promin Low Protein Sausage Mix` (`30g`) → **0.5 ex** with NSPKU ACBS Exception badge & warning note.
     - `Loprofin Spaghetti` (`75g`) → **0.0 ex** (`ACBS Low-Protein`).
     - `Broccoli` (`120g`) → **2.0 ex** (`NSPKU Amber: 120g ÷ 60g/ex`).
     - `Banana` (`118g`) → **0.0 ex** (`NSPKU Green List`).
  4. Tap **Per Meal** / **Per Food** toggle → verify totals match; delete 1 test item via the trash icon and confirm totals recalculate immediately.
  5. Open **Settings** → toggle **Show Full Macros (Calories, Carbs, Fat)** On & Off → confirm the optional Macros card appears/disappears cleanly on Diary.
  6. Unfold your Pixel 10 Fold → verify side-by-side **NHS Exchanges** & **Total Protein** hero cards and left **Navigation Rail**; verify the **ExchangePKU** Home Screen Widget updates with today's numbers.

### Milestone 2 — Barcode Scanner, Open Food Facts UK & Label OCR *(Next)*
- **Regression:** Re-run Milestone 1 automated suite + quick offline ACBS/Amber log check.
- **New Checks:** UK barcode scan + label photo preview, Diet Coke/Pepsi Max red **Aspartame (E951)** banner, and OCR nutrition-label capture on an unlisted product.

### Milestone 3 — Metabolic Tools & Opt-In Research Phe Estimator *(Planned)*
- **Regression:** Re-run M1 + M2 automated suite & smoke checks.
- **New Checks:** 1-tap Protein Substitute schedule & reminders, Custom Recipe Builder, Blood Phe (`µmol/L`) log + Historical Pattern Summary + debug-only opt-in Bayesian Range Estimator with LOOCV accuracy export, Ready Reckoner, and Eating-Out Card.

### Milestone 4 — NHS Clinic Export, 2-Way Health Connect & Backup *(Planned)*
- **Regression:** Re-run M1–M3 automated suite & smoke checks.
- **New Checks:** 14-day NHS Clinic PDF & CSV export via Share Sheet, Health Connect Write verification, full JSON Backup → Wipe → Restore round-trip.

### Milestone 5 — Zero-Server OTA Catalog, Monthly Monitor & Public Site *(Planned)*
- **Regression:** Re-run full M1–M4 suite + end-to-end daily walkthrough.
- **New Checks:** Settings → Check for Catalog Updates (SHA-256 verified), Report Label Change issue flow, verify Release APK hides experimental Phe estimator, verify public GitHub Pages site.
