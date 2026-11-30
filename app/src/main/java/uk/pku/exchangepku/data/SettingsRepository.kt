package uk.pku.exchangepku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import uk.pku.exchangepku.domain.BreakdownMode
import uk.pku.exchangepku.domain.DailyNutritionSummary
import uk.pku.exchangepku.domain.FoodClassification
import uk.pku.exchangepku.domain.GmpPreset
import uk.pku.exchangepku.domain.PkuCalculator
import uk.pku.exchangepku.domain.UserSettings

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "exchangepku_prefs")

data class WidgetSnapshot(
    val dateIso: String = "",
    val exchangesUsed: Double = 0.0,
    val exchangesLimit: Double = 12.0,
    val exchangesRemaining: Double = 12.0,
    val naturalProteinGrams: Double = 0.0,
    val substituteProteinGrams: Double = 0.0,
    val totalProteinGrams: Double = 0.0,
    val proteinTargetGrams: Double = 80.0,
    val lastUpdatedEpochMs: Long = 0L
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DAILY_EXCHANGE_LIMIT = doublePreferencesKey("daily_exchange_limit")
        val DAILY_PROTEIN_TARGET = doublePreferencesKey("daily_protein_target")
        val SHOW_FULL_MACROS = booleanPreferencesKey("show_full_macros")
        val DAILY_CALORIES_TARGET = doublePreferencesKey("daily_calories_target")
        val DAILY_CARBS_TARGET = doublePreferencesKey("daily_carbs_target")
        val DAILY_FAT_TARGET = doublePreferencesKey("daily_fat_target")
        val GRAMS_PER_EXCHANGE = doublePreferencesKey("grams_per_exchange")
        val GMP_PRESET = stringPreferencesKey("gmp_preset")
        val GMP_DAILY_SERVINGS = intPreferencesKey("gmp_daily_servings")
        val CUSTOM_GMP_PHE_MG = doublePreferencesKey("custom_gmp_phe_mg")
        val BREAKDOWN_MODE = stringPreferencesKey("breakdown_mode")
        val USE_BIMDG_ROUNDING = booleanPreferencesKey("use_bimdg_rounding")
        val HC_WRITE_ENABLED = booleanPreferencesKey("hc_write_enabled")
        val HC_READ_ENABLED = booleanPreferencesKey("hc_read_enabled")
        val PHE_TARGET_MIN = intPreferencesKey("phe_target_min")
        val PHE_TARGET_MAX = intPreferencesKey("phe_target_max")
        val EXPERIMENTAL_PHE_OPT_IN = booleanPreferencesKey("experimental_phe_opt_in")
        val MANUAL_ADJUSTMENTS = stringPreferencesKey("manual_adjustments_map")
        val FOOD_OVERRIDES = stringPreferencesKey("food_overrides_map")

        // Cached Widget Snapshot
        val SNAP_DATE = stringPreferencesKey("snap_date")
        val SNAP_EX_USED = doublePreferencesKey("snap_ex_used")
        val SNAP_EX_LIMIT = doublePreferencesKey("snap_ex_limit")
        val SNAP_EX_REM = doublePreferencesKey("snap_ex_rem")
        val SNAP_NAT_PRO = doublePreferencesKey("snap_nat_pro")
        val SNAP_SUB_PRO = doublePreferencesKey("snap_sub_pro")
        val SNAP_TOT_PRO = doublePreferencesKey("snap_tot_pro")
        val SNAP_PRO_TARGET = doublePreferencesKey("snap_pro_target")
        val SNAP_UPDATED_MS = longPreferencesKey("snap_updated_ms")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            dailyExchangeLimit = prefs[Keys.DAILY_EXCHANGE_LIMIT] ?: 12.0,
            dailyProteinTargetGrams = prefs[Keys.DAILY_PROTEIN_TARGET] ?: 80.0,
            showFullMacros = prefs[Keys.SHOW_FULL_MACROS] ?: false,
            dailyCaloriesTarget = prefs[Keys.DAILY_CALORIES_TARGET] ?: 2200.0,
            dailyCarbsTargetGrams = prefs[Keys.DAILY_CARBS_TARGET] ?: 280.0,
            dailyFatTargetGrams = prefs[Keys.DAILY_FAT_TARGET] ?: 70.0,
            gramsPerExchange = prefs[Keys.GRAMS_PER_EXCHANGE] ?: 1.0,
            gmpPreset = prefs[Keys.GMP_PRESET]?.let { name ->
                GmpPreset.entries.firstOrNull { it.name == name }
            } ?: GmpPreset.OFF,
            gmpDailyServings = prefs[Keys.GMP_DAILY_SERVINGS] ?: 0,
            customGmpPheMgPerServing = prefs[Keys.CUSTOM_GMP_PHE_MG] ?: 36.0,
            breakdownMode = prefs[Keys.BREAKDOWN_MODE]?.let { name ->
                BreakdownMode.entries.firstOrNull { it.name == name }
            } ?: BreakdownMode.PER_FOOD,
            useBimdgRounding = prefs[Keys.USE_BIMDG_ROUNDING] ?: false,
            healthConnectWriteEnabled = prefs[Keys.HC_WRITE_ENABLED] ?: false,
            healthConnectReadEnabled = prefs[Keys.HC_READ_ENABLED] ?: false,
            bloodPheTargetMinUmol = prefs[Keys.PHE_TARGET_MIN] ?: 120,
            bloodPheTargetMaxUmol = prefs[Keys.PHE_TARGET_MAX] ?: 600,
            experimentalPheEstimatorOptIn = prefs[Keys.EXPERIMENTAL_PHE_OPT_IN] ?: false
        )
    }

    val manualAdjustmentsFlow: Flow<Map<String, Double>> = context.dataStore.data.map { prefs ->
        decodeDoubleMap(prefs[Keys.MANUAL_ADJUSTMENTS].orEmpty())
    }

    val foodOverridesFlow: Flow<Map<String, FoodClassification>> = context.dataStore.data.map { prefs ->
        decodeClassificationMap(prefs[Keys.FOOD_OVERRIDES].orEmpty())
    }

    val widgetSnapshotFlow: Flow<WidgetSnapshot> = context.dataStore.data.map { prefs ->
        WidgetSnapshot(
            dateIso = prefs[Keys.SNAP_DATE].orEmpty(),
            exchangesUsed = prefs[Keys.SNAP_EX_USED] ?: 0.0,
            exchangesLimit = prefs[Keys.SNAP_EX_LIMIT] ?: (prefs[Keys.DAILY_EXCHANGE_LIMIT] ?: 12.0),
            exchangesRemaining = prefs[Keys.SNAP_EX_REM] ?: (prefs[Keys.DAILY_EXCHANGE_LIMIT] ?: 12.0),
            naturalProteinGrams = prefs[Keys.SNAP_NAT_PRO] ?: 0.0,
            substituteProteinGrams = prefs[Keys.SNAP_SUB_PRO] ?: 0.0,
            totalProteinGrams = prefs[Keys.SNAP_TOT_PRO] ?: 0.0,
            proteinTargetGrams = prefs[Keys.SNAP_PRO_TARGET] ?: (prefs[Keys.DAILY_PROTEIN_TARGET] ?: 80.0),
            lastUpdatedEpochMs = prefs[Keys.SNAP_UPDATED_MS] ?: 0L
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun getManualAdjustments(): Map<String, Double> = manualAdjustmentsFlow.first()

    suspend fun getFoodOverrides(): Map<String, FoodClassification> = foodOverridesFlow.first()

    suspend fun getWidgetSnapshot(): WidgetSnapshot = widgetSnapshotFlow.first()

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val updated = transform(getSettings())
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_EXCHANGE_LIMIT] = updated.dailyExchangeLimit.coerceIn(0.5, 100.0)
            prefs[Keys.DAILY_PROTEIN_TARGET] = updated.dailyProteinTargetGrams.coerceIn(10.0, 400.0)
            prefs[Keys.SHOW_FULL_MACROS] = updated.showFullMacros
            prefs[Keys.DAILY_CALORIES_TARGET] = updated.dailyCaloriesTarget.coerceIn(500.0, 8000.0)
            prefs[Keys.DAILY_CARBS_TARGET] = updated.dailyCarbsTargetGrams.coerceIn(20.0, 1000.0)
            prefs[Keys.DAILY_FAT_TARGET] = updated.dailyFatTargetGrams.coerceIn(10.0, 300.0)
            prefs[Keys.GRAMS_PER_EXCHANGE] = updated.gramsPerExchange.coerceIn(0.1, 10.0)
            prefs[Keys.GMP_PRESET] = updated.gmpPreset.name
            prefs[Keys.GMP_DAILY_SERVINGS] = updated.gmpDailyServings.coerceIn(0, 10)
            prefs[Keys.CUSTOM_GMP_PHE_MG] = updated.customGmpPheMgPerServing.coerceIn(0.0, 500.0)
            prefs[Keys.BREAKDOWN_MODE] = updated.breakdownMode.name
            prefs[Keys.USE_BIMDG_ROUNDING] = updated.useBimdgRounding
            prefs[Keys.HC_WRITE_ENABLED] = updated.healthConnectWriteEnabled
            prefs[Keys.HC_READ_ENABLED] = updated.healthConnectReadEnabled
            prefs[Keys.PHE_TARGET_MIN] = updated.bloodPheTargetMinUmol.coerceIn(60, 400)
            prefs[Keys.PHE_TARGET_MAX] = updated.bloodPheTargetMaxUmol.coerceIn(200, 1200)
            prefs[Keys.EXPERIMENTAL_PHE_OPT_IN] = updated.experimentalPheEstimatorOptIn
        }
    }

    suspend fun adjustManualExchanges(dateIso: String, delta: Double) {
        context.dataStore.edit { prefs ->
            val map = decodeDoubleMap(prefs[Keys.MANUAL_ADJUSTMENTS].orEmpty()).toMutableMap()
            val next = ((map[dateIso] ?: 0.0) + delta).coerceIn(-20.0, 20.0)
            if (kotlin.math.abs(next) < 0.001) {
                map.remove(dateIso)
            } else {
                map[dateIso] = next
            }
            val trimmed = map.entries.sortedByDescending { it.key }.take(60).associate { it.key to it.value }
            prefs[Keys.MANUAL_ADJUSTMENTS] = encodeDoubleMap(trimmed)
        }
    }

    suspend fun setFoodOverride(foodName: String, classification: FoodClassification?) {
        val key = PkuCalculator.normalizeOverrideKey(foodName)
        if (key.isEmpty()) return
        context.dataStore.edit { prefs ->
            val map = decodeClassificationMap(prefs[Keys.FOOD_OVERRIDES].orEmpty()).toMutableMap()
            if (classification == null) {
                map.remove(key)
            } else {
                map[key] = classification
            }
            prefs[Keys.FOOD_OVERRIDES] = encodeClassificationMap(map)
        }
    }

    suspend fun saveWidgetSnapshot(summary: DailyNutritionSummary, updatedMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SNAP_DATE] = summary.dateIso
            prefs[Keys.SNAP_EX_USED] = summary.totalExchangesUsed
            prefs[Keys.SNAP_EX_LIMIT] = summary.dailyExchangeLimit
            prefs[Keys.SNAP_EX_REM] = summary.exchangesRemaining
            prefs[Keys.SNAP_NAT_PRO] = summary.naturalProteinGrams
            prefs[Keys.SNAP_SUB_PRO] = summary.substituteProteinGrams
            prefs[Keys.SNAP_TOT_PRO] = summary.totalProteinGrams
            prefs[Keys.SNAP_PRO_TARGET] = summary.dailyProteinTargetGrams
            prefs[Keys.SNAP_UPDATED_MS] = updatedMs
        }
    }

    private fun encodeDoubleMap(map: Map<String, Double>): String =
        map.entries.joinToString(";") { "${it.key}=${it.value}" }

    private fun decodeDoubleMap(raw: String): Map<String, Double> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) {
                val value = parts[1].toDoubleOrNull()
                if (value != null) parts[0] to value else null
            } else null
        }.toMap()
    }

    private fun encodeClassificationMap(map: Map<String, FoodClassification>): String =
        map.entries.joinToString("\n") { "${it.key}\t${it.value.name}" }

    private fun decodeClassificationMap(raw: String): Map<String, FoodClassification> {
        if (raw.isBlank()) return emptyMap()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size == 2) {
                val cls = FoodClassification.entries.firstOrNull { it.name == parts[1] }
                if (cls != null) parts[0] to cls else null
            } else null
        }.toMap()
    }
}
