package com.pkusync.ui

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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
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
import com.pkusync.ui.theme.PkuSyncTheme
import com.pkusync.worker.HealthSyncWorker

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        HealthSyncWorker.schedulePeriodicSync(this)

        setContent {
            PkuSyncTheme {
                PkuSyncApp()
            }
        }
    }
}

@Composable
private fun PkuSyncApp(viewModel: PkuViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        viewModel.syncNow()
    }

    val requestPermissions: () -> Unit = {
        val perms = viewModel.healthConnectRepository.getRequestedPermissions()
        permissionLauncher.launch(perms)
    }

    val tabIcon = { tab: AppTab ->
        when (tab) {
            AppTab.TODAY -> Icons.Rounded.Dashboard
            AppTab.HISTORY -> Icons.Rounded.CalendarMonth
            AppTab.SETTINGS -> Icons.Rounded.Settings
        }
    }

    if (isExpandedScreen) {
        // Pixel 10 Fold unfolded layout: Navigation Rail on left + roomy content pane
        Scaffold { innerPadding ->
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
                        onRequestPermissions = requestPermissions
                    )
                }
            }
        }
    } else {
        // Cover screen / standard phone layout: Bottom Navigation Bar
        Scaffold(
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
                    onRequestPermissions = requestPermissions
                )
            }
        }
    }
}

@Composable
private fun TabContent(
    uiState: PkuUiState,
    viewModel: PkuViewModel,
    onRequestPermissions: () -> Unit
) {
    when (uiState.selectedTab) {
        AppTab.TODAY -> DashboardScreen(
            uiState = uiState,
            onRequestPermissions = onRequestPermissions,
            onSyncNow = { viewModel.syncNow() },
            onAdjustManualExchanges = { delta -> viewModel.adjustTodayManualExchanges(delta) },
            onSelectBreakdownMode = { mode -> viewModel.setBreakdownMode(mode) },
            onCycleFoodClassification = { item -> viewModel.cycleFoodClassification(item) },
            onNavigateToSettings = { viewModel.selectTab(AppTab.SETTINGS) }
        )

        AppTab.HISTORY -> HistoryScreen(uiState = uiState)

        AppTab.SETTINGS -> SettingsScreen(
            uiState = uiState,
            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
            onRequestPermissions = onRequestPermissions
        )
    }
}
