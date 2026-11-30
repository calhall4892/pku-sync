package uk.pku.exchangepku.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import uk.pku.exchangepku.ui.scanner.BarcodeScannerScreen
import uk.pku.exchangepku.ui.scanner.ScannerMode
import uk.pku.exchangepku.ui.theme.ExchangePkuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ExchangePkuTheme {
                ExchangePkuApp()
            }
        }
    }
}

@Composable
private fun ExchangePkuApp(viewModel: ExchangePkuViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        viewModel.refreshAll()
    }

    val requestHealthConnectPermissions: () -> Unit = {
        val perms = viewModel.healthConnectRepository.getRequestedPermissions()
        hcPermissionLauncher.launch(perms)
    }

    val tabIcon = { tab: AppTab ->
        when (tab) {
            AppTab.DIARY -> Icons.Rounded.Book
            AppTab.HISTORY -> Icons.Rounded.CalendarMonth
            AppTab.SETTINGS -> Icons.Rounded.Settings
        }
    }

    val fab: @Composable () -> Unit = {
        if (uiState.selectedTab == AppTab.DIARY) {
            FloatingActionButton(onClick = { viewModel.openFoodSearch() }) {
                Icon(Icons.Rounded.Add, contentDescription = "Log food")
            }
        }
    }

    if (isExpandedScreen) {
        Scaffold(floatingActionButton = fab) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavigationRail {
                    AppTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = uiState.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    TabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onRequestHealthConnectPermissions = requestHealthConnectPermissions
                    )
                }
            }
        }
    } else {
        Scaffold(
            floatingActionButton = fab,
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = uiState.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TabContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestHealthConnectPermissions = requestHealthConnectPermissions
                )
            }
        }
    }

    if (uiState.isFoodSearchOpen) {
        FoodSearchSheet(
            uiState = uiState,
            engine = viewModel.engine,
            onDismiss = { viewModel.closeFoodSearch() },
            onOpenScanner = { mode -> viewModel.openScanner(mode) },
            onSearchChange = { q, cat -> viewModel.updateSearch(q, cat) },
            onSearchOnline = { viewModel.searchOpenFoodFactsOnline() },
            onLogCatalogFood = { product, qty, slot -> viewModel.logCatalogFood(product, qty, slot) },
            onAddCustomFood = { name, brand, pro, kcal, carbs, fat, grams, slot, bc, asp, gel ->
                viewModel.addCustomFoodAndLog(name, brand, pro, kcal, carbs, fat, grams, slot, bc, asp, gel)
            }
        )
    }

    if (uiState.isScannerOpen) {
        BarcodeScannerScreen(
            initialMode = uiState.scannerInitialMode,
            isLookingUpBarcode = uiState.isLookingUpBarcode,
            statusMessage = uiState.scannerStatusMessage,
            pendingUnfoundBarcode = uiState.pendingUnfoundBarcode,
            onBarcodeDetected = { code -> viewModel.onBarcodeDetected(code) },
            onOcrLabelParsed = { parsed, bc -> viewModel.onOcrLabelParsed(parsed, bc) },
            onManualEntryForBarcode = { bc -> viewModel.openManualEntryForBarcode(bc) },
            onDismiss = { viewModel.closeScanner() }
        )
    }
}

@Composable
private fun TabContent(
    uiState: ExchangePkuUiState,
    viewModel: ExchangePkuViewModel,
    onRequestHealthConnectPermissions: () -> Unit
) {
    when (uiState.selectedTab) {
        AppTab.DIARY -> DiaryScreen(
            uiState = uiState,
            onOpenSearch = { category -> viewModel.openFoodSearch(category) },
            onOpenScanner = { viewModel.openScanner(ScannerMode.BARCODE) },
            onAdjustManualExchanges = { delta -> viewModel.adjustTodayManualExchanges(delta) },
            onSelectBreakdownMode = { mode -> viewModel.setBreakdownMode(mode) },
            onCycleFoodClassification = { item -> viewModel.cycleFoodClassification(item) },
            onDeleteEntry = { id -> viewModel.deleteEntry(id) }
        )

        AppTab.HISTORY -> HistoryScreen(uiState = uiState)

        AppTab.SETTINGS -> SettingsScreen(
            uiState = uiState,
            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
            onRequestHealthConnectPermissions = onRequestHealthConnectPermissions
        )
    }
}
