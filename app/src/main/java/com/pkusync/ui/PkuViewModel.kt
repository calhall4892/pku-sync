package com.pkusync.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pkusync.data.HealthConnectAvailability
import com.pkusync.data.HealthConnectRepository
import com.pkusync.data.NutritionSyncRepository
import com.pkusync.data.SettingsRepository
import com.pkusync.domain.BreakdownMode
import com.pkusync.domain.DailyNutritionSummary
import com.pkusync.domain.FoodClassification
import com.pkusync.domain.FoodItemEntry
import com.pkusync.domain.PkuCalculator
import com.pkusync.domain.UserSettings
import com.pkusync.widget.PkuGlanceWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AppTab(val label: String) {
    TODAY("Today"),
    HISTORY("7-Day"),
    SETTINGS("Settings")
}

data class PkuUiState(
    val selectedTab: AppTab = AppTab.TODAY,
    val isSyncing: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val today: DailyNutritionSummary = PkuCalculator.calculateDailySummary(
        dateIso = LocalDate.now().toString(),
        rawItems = emptyList(),
        settings = UserSettings()
    ),
    val last7Days: List<DailyNutritionSummary> = emptyList(),
    val hasHealthConnectPermission: Boolean = false,
    val hasBackgroundPermission: Boolean = false,
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    val mfpStatusMessage: String? = null,
    val lastSyncedEpochMs: Long = 0L
)

class PkuViewModel(application: Application) : AndroidViewModel(application) {

    val healthConnectRepository = HealthConnectRepository(application)
    private val settingsRepository = SettingsRepository(application)
    private val syncRepository = NutritionSyncRepository(healthConnectRepository, settingsRepository)

    private val _uiState = MutableStateFlow(PkuUiState())
    val uiState: StateFlow<PkuUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { latestSettings ->
                _uiState.update { it.copy(settings = latestSettings) }
            }
        }
        syncNow()
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                val bundle = syncRepository.syncAll()
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        today = bundle.today,
                        last7Days = bundle.last7Days,
                        hasHealthConnectPermission = bundle.hasHealthConnectPermission,
                        hasBackgroundPermission = bundle.hasBackgroundPermission,
                        healthConnectAvailability = bundle.healthConnectAvailability,
                        mfpStatusMessage = bundle.mfpStatusMessage,
                        lastSyncedEpochMs = bundle.syncedEpochMs
                    )
                }
                PkuGlanceWidget().updateAll(getApplication<Application>())
            } catch (_: Exception) {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun adjustTodayManualExchanges(delta: Double) {
        viewModelScope.launch {
            val todayIso = LocalDate.now().toString()
            settingsRepository.adjustManualExchanges(todayIso, delta)
            syncNow()
        }
    }

    fun setBreakdownMode(mode: BreakdownMode) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(breakdownMode = mode) }
        }
    }

    /**
     * Cycles a per-food item between Natural -> NSPKU Free Food -> PKU Substitute -> Natural,
     * persisting the rule so future syncs remember your classification for that food.
     */
    fun cycleFoodClassification(item: FoodItemEntry) {
        if (item.isAggregatedMealSummary) return
        val next = when (item.classification) {
            FoodClassification.NATURAL -> FoodClassification.NSPKU_FREE
            FoodClassification.NSPKU_FREE -> FoodClassification.SUBSTITUTE
            FoodClassification.SUBSTITUTE -> FoodClassification.NATURAL
        }
        viewModelScope.launch {
            settingsRepository.setFoodOverride(item.name, next)
            syncNow()
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
            syncNow()
        }
    }
}
