# PKU Sync Roadmap — From Companion App to Standalone Play Store & iOS

PKU Sync is architected from day one so the core PKU calculation engine (`:core-domain`) is **100% pure Kotlin with zero Android dependencies**. This allows a clean, incremental path from today's MyFitnessPal + Health Connect companion into a full standalone cross-platform app.

---

## Phase 1 — Open-Source Android Companion (Completed)
- **MyFitnessPal + Health Connect Bridge:** Zero double-logging using MFP's free 5th custom meal slot (`PKU Substitutes`).
- **NHS / NSPKU Exchange Engine (`:core-domain`):** 1g natural protein ≈ 1 exchange (50mg Phe), configurable Vitaflo GMP presets (*PKU sphere 20* 36mg powder / 30mg liquid), and quick `+/- 0.5` daily manual adjustment.
- **Per-Meal & Per-Food Breakdown:** Switchable view on Dashboard & Settings, with optional MFP Public Diary parser + tappable per-food classification (*Natural* / *Substitute* / *NSPKU Free Food*).
- **Pixel 10 Fold & Widget Support:** Jetpack Glance Home Screen Widget + WorkManager 15-minute background sync + adaptive split-pane Fold layout.
- **Community Distribution:** Public GitHub Pages site (`docs/`) + automated GitHub Releases APK builds.

---

## Phase 2 — Google Play Store Release
To bring PKU Sync to the Google Play Store so any Android PKU user can install it without sideloading:
1. **Release Signing in CI:** Add an upload keystore to GitHub Actions Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and build a signed `.aab` (`./gradlew :app:bundleRelease`).
2. **Health Connect Play Console Declaration:**
   - Submit the Google Play **Health Apps** & **Health Connect API** access declaration form (Nutrition Read + Background Read).
   - Link the hosted Privacy Policy (`docs/privacy-policy.html`).
3. **Closed & Open Testing:** Recruit 12+ testers from the UK PKU community (NSPKU groups / Reddit r/PKU) for Google Play's personal developer 14-day closed test requirement, then promote to Production.

---

## Phase 3 — Standalone Mode + iOS App (Kotlin Multiplatform)
For users who want an all-in-one PKU + Gym app on **Android OR iOS** (without needing MyFitnessPal at all, while still optionally supporting Apple Health / Health Connect):

```mermaid
flowchart TB
    KMP["Shared Kotlin Multiplatform Module (:core-domain -> :shared)\n• NHS/NSPKU Exchange Rules & GMP Database\n• Open Food Facts API Client (Ktor)\n• Curated NSPKU Green/Amber Reference Tables\n• Local Food Diary Storage (SQLDelight)"]

    ANDROID["Android App (Play Store)\n• Jetpack Compose + Glance Widget\n• Health Connect Sync (Optional MFP)\n• ML Kit Barcode Scanner"]

    IOS["iOS App (App Store)\n• SwiftUI + WidgetKit\n• Apple HealthKit Nutrition Sync (Optional MFP)\n• AVFoundation Barcode Scanner"]

    KMP --> ANDROID
    KMP --> IOS
```

### Standalone Capabilities Planned for Phase 3
- **Kotlin Multiplatform Migration:** Convert `:core-domain` into a KMP `shared` module exporting both an Android AAR and an iOS `XCFramework`.
- **iOS Companion & Standalone App:** SwiftUI interface + WidgetKit Home Screen Widget + Apple **HealthKit** (`HKQuantityTypeIdentifier.dietaryProtein`) integration (MyFitnessPal already syncs nutrition to Apple Health on iOS!).
- **Built-in Barcode Scanner & Food Database:** Integrate the free, open **Open Food Facts API** (1M+ UK supermarket barcodes with protein per 100g) + the built-in NSPKU Ready Reckoner (`100 / protein per 100g = weight for 1 exchange`).
- **Curated NSPKU Green/Amber Food Tables:** Pre-loaded NHS/NSPKU fruit & vegetable exchange weights (e.g., 80g boiled potato = 1 exchange, 60g broccoli = 1 exchange, Green-list free foods = 0 exchanges) with clear metabolic dietitian guidance.
- **PKU Substitute Preset Logger:** 1-tap logging for prescribed UK/US substitutes (*PKU air 20*, *PKU sphere 20*, *Lophlex*, *Glytactin*, *PKU cooler*, etc.) tracking both gym protein and residual Phe automatically.
