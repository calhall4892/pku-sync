# PKU Sync — Exchange & Gym Protein Companion for MyFitnessPal

**PKU Sync** is a free, open-source Android companion app and Home Screen Widget designed for people living with **Phenylketonuria (PKU)** who lift weights / track macros in **MyFitnessPal** and want automatic **NHS / NSPKU PKU Exchange** tracking alongside **Total Gym Protein**—with **zero double-logging**.

> **Medical Disclaimer:** PKU Sync is a personal tracking companion based on standard UK NHS/NSPKU guidelines (`1g natural protein ≈ 1 exchange = 50mg Phenylalanine`). It is **not** a medical device. Always follow your NHS metabolic dietitian's advice before changing your diet or exchange allowance.

---

## Why PKU Sync?

If you have PKU and go to the gym, tracking in MyFitnessPal has one huge pain point: MFP lumps your **natural food protein** (which contains Phenylalanine and counts toward PKU exchanges) together with your **PKU protein substitutes** (like Vitaflo *PKU air 20* or *PKU sphere 20*, which count toward gym protein).

**PKU Sync fixes this without making you log food in two apps:**
- Keep using **MyFitnessPal** and its massive food database (Free tier works!).
- Syncs automatically via **Android Health Connect** (100% local & private on-device).
- Splits your daily intake into:
  - **NHS PKU Exchanges Used / Remaining** (Natural food protein only + optional GMP residual Phe for *PKU sphere 20* + quick `+/- 0.5` manual tweak for NSPKU veg/fruit edge cases).
  - **Total Gym Protein** (Natural Protein + PKU Substitute Protein combined).
- **Per-Meal & Per-Food Toggle:** Switch between clean meal totals and granular **per-food item breakdowns** (with optional MyFitnessPal Public Diary sync, letting you tap any food item to mark it as *Natural*, *PKU Substitute*, or *NSPKU Free Food*).
- **Home Screen Widget & Fold Adaptive Layout:** Built with Jetpack Glance + Material 3 (side-by-side layout on foldables like the Pixel 10 Fold).

---

## Quick Setup (3 Minutes)

1. **Download & Install:** Grab the latest `.apk` from **Releases** (or our GitHub Pages download site) and install it on your Android device (Android 9+ / Health Connect built-in on Android 14+).
2. **Add a 5th Meal Slot in MyFitnessPal (Free Tier):**
   - Open MyFitnessPal → **More → Settings → Diary Settings → Customize Meal Names**.
   - Add a 5th meal slot named **`PKU Substitutes`**.
   - Log your PKU protein substitutes (*PKU air 20*, *PKU sphere 20*, *Lophlex*, *Glytactin*, etc.) in this slot.
3. **Connect Health Connect:**
   - In MyFitnessPal → **More → Apps & Devices → Health Connect** → enable **Write Nutrition**.
   - Open **PKU Sync** → tap **Connect Health Connect** → grant **Read Nutrition** (and **Background Read** so the Home Screen Widget auto-updates every 15 minutes).
4. **Optional — Enable Per-Food Breakdown:**
   - On `myfitnesspal.com` → **Settings → Diary Settings → Diary Sharing** → set to **Public**.
   - Enter your MFP username in **PKU Sync → Settings** and toggle **Per Food** on the Dashboard!

---

## Architecture & Future Roadmap

The project is split cleanly into two Gradle modules so the PKU rules engine can scale into a **Kotlin Multiplatform (KMP)** standalone app for Google Play & iOS without a rewrite:

- `:core-domain` — Pure Kotlin NHS/NSPKU exchange engine (`PkuCalculator`, `PkuModels`, NSPKU Ready Reckoner helper) with **zero Android dependencies**.
- `:app` — Android Jetpack Compose UI, Glance Home Screen Widget, Android Health Connect client, WorkManager background sync, DataStore, and optional MFP Public Diary parser.
- `docs/` — Public GitHub Pages landing site, hosted Play-Store-ready Privacy Policy, and [Future Play Store / iOS Roadmap](docs/ROADMAP.md).

---

## Building from Source

### Via GitHub Actions (No Android Studio Needed)
1. Push this repository to GitHub (`main` branch).
2. Enable **GitHub Pages** in Repo Settings → Pages → Source: `Deploy from a branch` → `main` / `/docs`.
3. Create and push a release tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`).
4. GitHub Actions automatically runs all unit tests, builds the APK, and publishes a downloadable **GitHub Release** linked directly from your GitHub Pages site!

### Locally in Android Studio
Open the folder in Android Studio Ladybug+ (JDK 17, Gradle 8.9, Android SDK 35) and run:
```bash
./gradlew :core-domain:test :app:testDebugUnitTest :app:assembleDebug
```

---

## License
Released under the [MIT License](LICENSE). Built for the PKU community.
