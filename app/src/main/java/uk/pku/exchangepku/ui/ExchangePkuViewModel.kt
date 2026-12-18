package uk.pku.exchangepku.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.pku.exchangepku.data.BarcodeLookupResult
import uk.pku.exchangepku.data.DiaryRepository
import uk.pku.exchangepku.data.FoodLookupRepository
import uk.pku.exchangepku.data.HealthConnectAvailability
import uk.pku.exchangepku.data.HealthConnectRepository
import uk.pku.exchangepku.data.SettingsRepository
import uk.pku.exchangepku.data.local.CatalogSeeder
import uk.pku.exchangepku.data.local.ExchangePkuDatabase
import uk.pku.exchangepku.data.local.FoodProductEntity
import uk.pku.exchangepku.data.remote.OpenFoodFactsProvider
import uk.pku.exchangepku.domain.BreakdownMode
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.DailyNutritionSummary
import uk.pku.exchangepku.domain.FoodClassification
import uk.pku.exchangepku.domain.FoodItemEntry
import uk.pku.exchangepku.domain.MealSlot
import uk.pku.exchangepku.domain.ParsedNutritionLabel
import uk.pku.exchangepku.domain.PkuCalculator
import uk.pku.exchangepku.domain.PkuExchangeCalculator
import uk.pku.exchangepku.domain.UserSettings
import uk.pku.exchangepku.ui.scanner.ScannerMode
import uk.pku.exchangepku.widget.PkuGlanceWidget
import java.time.LocalDate

enum class AppTab(val label: String) {
    DIARY("Diary"),
    HISTORY("7-Day"),
    SETTINGS("Settings")
}

data class CustomFoodPrefill(
    val barcode: String? = null,
    val proteinPer100g: Double? = null,
    val kcalPer100g: Double? = null,
    val carbsPer100g: Double? = null,
    val fatPer100g: Double? = null,
    val hasAspartame: Boolean = false,
    val hasGelatine: Boolean = false,
    val rawOcrText: String? = null
)

data class ExchangePkuUiState(
    val selectedTab: AppTab = AppTab.DIARY,
    val isLoading: Boolean = true,
    val settings: UserSettings = UserSettings(),
    val today: DailyNutritionSummary = PkuCalculator.calculateDailySummary(
        dateIso = LocalDate.now().toString(),
        rawItems = emptyList(),
        settings = UserSettings()
    ),
    val last7Days: List<DailyNutritionSummary> = emptyList(),
    val catalogCount: Int = 0,
    val isFoodSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchCategoryFilter: CatalogCategory? = null,
    val searchResults: List<FoodProductEntity> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val onlineSearchResults: List<FoodProductEntity> = emptyList(),
    val onlineSearchNotice: String? = null,
    val preselectedProduct: FoodProductEntity? = null,
    val customFoodPrefill: CustomFoodPrefill? = null,
    val isScannerOpen: Boolean = false,
    val scannerInitialMode: ScannerMode = ScannerMode.BARCODE,
    val isLookingUpBarcode: Boolean = false,
    val scannerStatusMessage: String? = null,
    val pendingUnfoundBarcode: String? = null,
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    val hasHealthConnectWritePermission: Boolean = false,
    val hasHealthConnectReadPermission: Boolean = false
)

class ExchangePkuViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ExchangePkuDatabase.getInstance(application)
    val engine: PkuExchangeCalculator = PkuExchangeCalculator.default
    private val diaryRepository = DiaryRepository(database, engine)
    private val foodLookupRepository = FoodLookupRepository(
        database = database,
        remoteProviders = listOf(OpenFoodFactsProvider(engine))
    )
    private val settingsRepository = SettingsRepository(application)
    val healthConnectRepository = HealthConnectRepository(application)

    private val _uiState = MutableStateFlow(ExchangePkuUiState())
    val uiState: StateFlow<ExchangePkuUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            CatalogSeeder.ensureSeeded(database)
            val count = database.foodProductDao().countActive()
            _uiState.update { it.copy(catalogCount = count) }
            refreshAll()
            runSearch("", null)
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { latest ->
                _uiState.update { it.copy(settings = latest) }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun openFoodSearch(initialCategory: CatalogCategory? = null) {
        _uiState.update {
            it.copy(
                isFoodSearchOpen = true,
                searchQuery = "",
                searchCategoryFilter = initialCategory,
                onlineSearchResults = emptyList(),
                onlineSearchNotice = null,
                preselectedProduct = null,
                customFoodPrefill = null
            )
        }
        runSearch("", initialCategory)
    }

    fun closeFoodSearch() {
        _uiState.update {
            it.copy(
                isFoodSearchOpen = false,
                preselectedProduct = null,
                customFoodPrefill = null
            )
        }
    }

    fun openScanner(mode: ScannerMode = ScannerMode.BARCODE) {
        _uiState.update {
            it.copy(
                isScannerOpen = true,
                isFoodSearchOpen = false,
                scannerInitialMode = mode,
                isLookingUpBarcode = false,
                scannerStatusMessage = null,
                pendingUnfoundBarcode = null
            )
        }
    }

    fun closeScanner() {
        _uiState.update {
            it.copy(
                isScannerOpen = false,
                isLookingUpBarcode = false,
                scannerStatusMessage = null,
                pendingUnfoundBarcode = null
            )
        }
    }

    fun onBarcodeDetected(barcode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLookingUpBarcode = true,
                    scannerStatusMessage = null,
                    pendingUnfoundBarcode = null
                )
            }
            when (val result = foodLookupRepository.lookupBarcode(barcode)) {
                is BarcodeLookupResult.Found -> {
                    val count = database.foodProductDao().countActive()
                    _uiState.update {
                        it.copy(
                            isLookingUpBarcode = false,
                            isScannerOpen = false,
                            isFoodSearchOpen = true,
                            preselectedProduct = result.product,
                            customFoodPrefill = null,
                            catalogCount = count
                        )
                    }
                }

                is BarcodeLookupResult.NotFound -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpBarcode = false,
                            pendingUnfoundBarcode = result.barcode,
                            scannerStatusMessage = "Barcode ${result.barcode} wasn't found on Open Food Facts UK. Tap 'Scan Nutrition Label (OCR)' or enter manually to save it offline."
                        )
                    }
                }
            }
        }
    }

    fun onOcrLabelParsed(parsed: ParsedNutritionLabel, barcode: String?) {
        _uiState.update {
            it.copy(
                isScannerOpen = false,
                isFoodSearchOpen = true,
                preselectedProduct = null,
                customFoodPrefill = CustomFoodPrefill(
                    barcode = barcode,
                    proteinPer100g = parsed.proteinPer100g,
                    kcalPer100g = parsed.kcalPer100g,
                    carbsPer100g = parsed.carbsPer100g,
                    fatPer100g = parsed.fatPer100g,
                    hasAspartame = parsed.containsAspartame,
                    hasGelatine = parsed.containsGelatine,
                    rawOcrText = parsed.rawText.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    fun openManualEntryForBarcode(barcode: String?) {
        _uiState.update {
            it.copy(
                isScannerOpen = false,
                isFoodSearchOpen = true,
                preselectedProduct = null,
                customFoodPrefill = CustomFoodPrefill(barcode = barcode)
            )
        }
    }

    fun updateSearch(query: String, category: CatalogCategory?) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchCategoryFilter = category,
                onlineSearchResults = emptyList(),
                onlineSearchNotice = null
            )
        }
        runSearch(query, category)
    }

    private fun runSearch(query: String, category: CatalogCategory?) {
        viewModelScope.launch {
            val results = diaryRepository.searchFoods(query, category)
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    fun searchOpenFoodFactsOnline() {
        val query = _uiState.value.searchQuery.trim()
        if (query.length < 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingOnline = true, onlineSearchNotice = null) }
            val results = foodLookupRepository.searchOnline(query, limit = 20)
            _uiState.update {
                it.copy(
                    isSearchingOnline = false,
                    onlineSearchResults = results,
                    onlineSearchNotice = if (results.isEmpty()) {
                        "No UK Open Food Facts matches found for \"$query\"."
                    } else {
                        "Showing ${results.size} Open Food Facts UK matches (tap any item to verify label & log)"
                    }
                )
            }
        }
    }

    fun logCatalogFood(product: FoodProductEntity, servingQuantity: Double, mealSlot: MealSlot) {
        viewModelScope.launch {
            // Ensure online Open Food Facts hits are cached permanently in Room Tier 1
            foodLookupRepository.cacheProduct(product)
            val settings = settingsRepository.getSettings()
            diaryRepository.logCatalogProduct(
                dateIso = LocalDate.now().toString(),
                mealSlot = mealSlot,
                product = product,
                servingQuantity = servingQuantity,
                settings = settings
            )
            val count = database.foodProductDao().countActive()
            _uiState.update {
                it.copy(
                    isFoodSearchOpen = false,
                    preselectedProduct = null,
                    customFoodPrefill = null,
                    catalogCount = count
                )
            }
            refreshAll()
        }
    }

    fun addCustomFoodAndLog(
        name: String,
        brand: String,
        proteinPer100g: Double,
        kcalPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        servingGrams: Double,
        mealSlot: MealSlot,
        barcode: String? = null,
        hasAspartame: Boolean = false,
        hasGelatine: Boolean = false
    ) {
        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            diaryRepository.addCustomFoodAndLog(
                dateIso = LocalDate.now().toString(),
                mealSlot = mealSlot,
                name = name,
                brand = brand,
                proteinPer100g = proteinPer100g,
                kcalPer100g = kcalPer100g,
                carbsPer100g = carbsPer100g,
                fatPer100g = fatPer100g,
                servingGrams = servingGrams,
                settings = settings,
                barcode = barcode,
                hasAspartame = hasAspartame,
                hasGelatine = hasGelatine
            )
            val count = database.foodProductDao().countActive()
            _uiState.update {
                it.copy(
                    isFoodSearchOpen = false,
                    preselectedProduct = null,
                    customFoodPrefill = null,
                    catalogCount = count
                )
            }
            refreshAll()
        }
    }

    fun deleteEntry(entryId: String) {
        viewModelScope.launch {
            diaryRepository.deleteDiaryEntry(entryId)
            refreshAll()
        }
    }

    fun adjustTodayManualExchanges(delta: Double) {
        viewModelScope.launch {
            settingsRepository.adjustManualExchanges(LocalDate.now().toString(), delta)
            refreshAll()
        }
    }

    fun setBreakdownMode(mode: BreakdownMode) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(breakdownMode = mode) }
        }
    }

    fun cycleFoodClassification(item: FoodItemEntry) {
        val next = when (item.classification) {
            FoodClassification.NATURAL -> FoodClassification.NSPKU_FREE
            FoodClassification.NSPKU_FREE -> FoodClassification.SUBSTITUTE
            FoodClassification.SUBSTITUTE -> FoodClassification.NATURAL
        }
        viewModelScope.launch {
            settingsRepository.setFoodOverride(item.name, next)
            refreshAll()
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
            refreshAll()
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            val settings = settingsRepository.getSettings()
            val manualAdjustments = settingsRepository.getManualAdjustments()
            val foodOverrides = settingsRepository.getFoodOverrides()
            val history = diaryRepository.buildSummariesForLast7Days(
                todayDate = LocalDate.now(),
                settings = settings,
                manualAdjustments = manualAdjustments,
                foodOverrides = foodOverrides
            )
            val today = history.firstOrNull() ?: PkuCalculator.calculateDailySummary(
                dateIso = LocalDate.now().toString(),
                rawItems = emptyList(),
                settings = settings,
                engine = engine
            )

            val hcAvail = healthConnectRepository.getAvailability()
            val hcWrite = healthConnectRepository.hasWritePermission()
            val hcRead = healthConnectRepository.hasReadPermission()

            settingsRepository.saveWidgetSnapshot(today, System.currentTimeMillis())
            runCatching { PkuGlanceWidget().updateAll(getApplication<Application>()) }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    settings = settings,
                    today = today,
                    last7Days = history,
                    healthConnectAvailability = hcAvail,
                    hasHealthConnectWritePermission = hcWrite,
                    hasHealthConnectReadPermission = hcRead
                )
            }
        }
    }
}
