package com.pkusync.data

import com.pkusync.domain.DailyNutritionSummary
import com.pkusync.domain.DataSourceType
import com.pkusync.domain.PkuCalculator
import java.time.LocalDate

data class SyncBundle(
    val today: DailyNutritionSummary,
    val last7Days: List<DailyNutritionSummary>,
    val hasHealthConnectPermission: Boolean,
    val hasBackgroundPermission: Boolean,
    val healthConnectAvailability: HealthConnectAvailability,
    val mfpStatusMessage: String?,
    val syncedEpochMs: Long
)

class NutritionSyncRepository(
    private val healthConnectRepository: HealthConnectRepository,
    private val settingsRepository: SettingsRepository
) {

    suspend fun syncAll(todayDate: LocalDate = LocalDate.now()): SyncBundle {
        val settings = settingsRepository.getSettings()
        val manualAdjustments = settingsRepository.getManualAdjustments()
        val foodOverrides = settingsRepository.getFoodOverrides()

        val availability = healthConnectRepository.getAvailability()
        val hasPerm = healthConnectRepository.hasNutritionPermission()
        val hasBgPerm = healthConnectRepository.hasBackgroundReadPermission()

        val startDate = todayDate.minusDays(6)
        val hcByDate = if (hasPerm) {
            try {
                healthConnectRepository.readFoodItemsForRange(
                    startDate = startDate,
                    endDate = todayDate,
                    filterMfpPackageOnly = settings.filterMfpPackageOnly
                )
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        // Optional Per-Food enhancement from MFP Public Diary for today
        var mfpTodayItems = emptyList<com.pkusync.domain.FoodItemEntry>()
        var mfpStatus: String? = null
        if (settings.mfpPublicUsername.isNotBlank()) {
            when (val res = MfpDiaryParser.fetchDiaryForDate(settings.mfpPublicUsername, todayDate)) {
                is MfpFetchResult.Success -> {
                    mfpTodayItems = res.items
                    mfpStatus = if (res.items.isEmpty()) {
                        "MFP diary connected (no items logged yet today)"
                    } else {
                        "Synced ${res.items.size} food items from MFP diary"
                    }
                }
                is MfpFetchResult.Unavailable -> {
                    mfpStatus = res.reason
                }
            }
        }

        val summaries = (0L..6L).map { offset ->
            val date = startDate.plusDays(offset)
            val dateIso = date.toString()
            val hcItems = hcByDate[date].orEmpty()
            val useMfpForDay = (date == todayDate && mfpTodayItems.isNotEmpty())
            val itemsForCalc = if (useMfpForDay) mfpTodayItems else hcItems
            val source = when {
                useMfpForDay && hcItems.isNotEmpty() -> DataSourceType.MERGED
                useMfpForDay -> DataSourceType.MFP_PUBLIC_DIARY
                else -> DataSourceType.HEALTH_CONNECT
            }

            PkuCalculator.calculateDailySummary(
                dateIso = dateIso,
                rawItems = itemsForCalc,
                settings = settings,
                manualAdjustmentExchanges = manualAdjustments[dateIso] ?: 0.0,
                foodOverrides = foodOverrides,
                primarySource = source
            )
        }

        val todaySummary = summaries.last()
        val nowMs = System.currentTimeMillis()
        settingsRepository.saveWidgetSnapshot(
            summary = todaySummary,
            syncedEpochMs = nowMs,
            hasPermission = hasPerm || mfpTodayItems.isNotEmpty()
        )

        return SyncBundle(
            today = todaySummary,
            last7Days = summaries.reversed(), // Most recent day first
            hasHealthConnectPermission = hasPerm,
            hasBackgroundPermission = hasBgPerm,
            healthConnectAvailability = availability,
            mfpStatusMessage = mfpStatus,
            syncedEpochMs = nowMs
        )
    }
}
