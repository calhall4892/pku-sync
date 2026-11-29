package com.pkusync.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pkusync.domain.BreakdownMode
import com.pkusync.domain.GmpPreset
import com.pkusync.domain.PkuCalculator
import com.pkusync.domain.UserSettings
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: PkuUiState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onRequestPermissions: () -> Unit
) {
    val settings = uiState.settings

    var exchangeLimitText by remember(settings.dailyExchangeLimit) {
        mutableStateOf(String.format(Locale.UK, "%.1f", settings.dailyExchangeLimit))
    }
    var proteinTargetText by remember(settings.dailyGymProteinTarget) {
        mutableStateOf(String.format(Locale.UK, "%.0f", settings.dailyGymProteinTarget))
    }
    var mfpUsernameText by remember(settings.mfpPublicUsername) {
        mutableStateOf(settings.mfpPublicUsername)
    }
    var customPheText by remember(settings.customGmpPheMgPerServing) {
        mutableStateOf(String.format(Locale.UK, "%.0f", settings.customGmpPheMgPerServing))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings & MFP Setup",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Daily Targets
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Daily Targets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = exchangeLimitText,
                            onValueChange = { exchangeLimitText = it },
                            label = { Text("Daily Exchanges") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = proteinTargetText,
                            onValueChange = { proteinTargetText = it },
                            label = { Text("Gym Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BIMDG 0.5-Exchange Rounding",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Official UK scale: ≤0.3g = 0, 0.4–0.7g = 0.5, 0.8–1.2g = 1.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.useBimdgRounding,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(useBimdgRounding = checked) }
                            }
                        )
                    }

                    Text(
                        text = "NSPKU Ruleset: v${uiState.today.rulesetVersion.ifBlank { "2.0.0" }} (Amber weight tables, Green list, ACBS & GMP brands)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            val newEx = exchangeLimitText.toDoubleOrNull() ?: settings.dailyExchangeLimit
                            val newPro = proteinTargetText.toDoubleOrNull() ?: settings.dailyGymProteinTarget
                            onUpdateSettings {
                                it.copy(
                                    dailyExchangeLimit = newEx,
                                    dailyGymProteinTarget = newPro
                                )
                            }
                        }
                    ) {
                        Text("Save Targets")
                    }
                }
            }
        }

        // Breakdown View & Optional MFP Public Diary Sync
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Breakdown View & Per-Food Sync",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        BreakdownMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = BreakdownMode.entries.size
                                ),
                                selected = settings.breakdownMode == mode,
                                onClick = {
                                    onUpdateSettings { it.copy(breakdownMode = mode) }
                                }
                            ) {
                                Text(mode.label)
                            }
                        }
                    }

                    Text(
                        text = "Health Connect receives meal-level totals from MyFitnessPal. To unlock individual per-food items (and tap any food to mark it as PKU Substitute or NSPKU Free Food), optionally enter your MFP username with Food Diary Sharing set to Public.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = mfpUsernameText,
                        onValueChange = { mfpUsernameText = it },
                        label = { Text("Optional MFP Public Username") },
                        placeholder = { Text("e.g. your_mfp_username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onUpdateSettings { it.copy(mfpPublicUsername = mfpUsernameText.trim()) }
                            }
                        ) {
                            Text("Save & Sync")
                        }
                        if (settings.mfpPublicUsername.isNotBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    mfpUsernameText = ""
                                    onUpdateSettings { it.copy(mfpPublicUsername = "") }
                                }
                            ) {
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }
        }

        // GMP Substitute Residual Phe Settings
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "GMP Substitute Residual Phe (PKU sphere 20)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Vitaflo PKU air 20 contains 0mg Phe. Vitaflo PKU sphere 20 (GMP) contains 36mg Phe (powder) or 30mg Phe (liquid) per serving. Keep Off if your NHS dietitian already factored this into your daily exchange limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    GmpPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.gmpPreset == preset,
                                onClick = {
                                    onUpdateSettings { it.copy(gmpPreset = preset) }
                                }
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    if (settings.gmpPreset != GmpPreset.OFF) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Daily GMP Servings: ${settings.gmpDailyServings}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(gmpDailyServings = (it.gmpDailyServings - 1).coerceAtLeast(0))
                                        }
                                    }
                                ) { Text("-") }
                                FilledTonalButton(
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(gmpDailyServings = (it.gmpDailyServings + 1).coerceAtMost(10))
                                        }
                                    }
                                ) { Text("+") }
                            }
                        }

                        if (settings.gmpPreset == GmpPreset.CUSTOM) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customPheText,
                                    onValueChange = { customPheText = it },
                                    label = { Text("mg Phe / serving") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val mg = customPheText.toDoubleOrNull() ?: settings.customGmpPheMgPerServing
                                        onUpdateSettings { it.copy(customGmpPheMgPerServing = mg) }
                                    }
                                ) { Text("Apply") }
                            }
                        }

                        val residualEx = PkuCalculator.calculateGmpResidualExchanges(settings)
                        Text(
                            text = String.format(
                                Locale.UK,
                                "Adding +%.2f residual exchanges/day (50mg Phe = 1 exchange)",
                                residualEx
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Health Connect Status
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Android Health Connect",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Nutrition Read: ${if (uiState.hasHealthConnectPermission) "Granted" else "Not granted"}\n" +
                            "Background Widget Sync: ${if (uiState.hasBackgroundPermission) "Granted" else "Foreground only"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MyFitnessPal Records Only",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Ignore nutrition entries from other apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.filterMfpPackageOnly,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(filterMfpPackageOnly = checked) }
                            }
                        )
                    }

                    FilledTonalButton(onClick = onRequestPermissions) {
                        Text("Grant / Update Health Connect Permissions")
                    }
                }
            }
        }

        // Built-In MyFitnessPal Setup Guide & Medical Disclaimer
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "One-Time MyFitnessPal Setup (Free Tier)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "1. Open MyFitnessPal → More → Settings → Diary Settings → Customize Meal Names.\n" +
                            "2. Add a 5th meal slot named \"PKU Substitutes\" and log your PKU air 20 / PKU sphere 20 there.\n" +
                            "3. Open MyFitnessPal → More → Apps & Devices → Health Connect → Enable Write Nutrition.\n" +
                            "4. Optional (for Per-Food mode): On myfitnesspal.com → Settings → Diary Settings → Diary Sharing → set to Public, then enter your username above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Clinical Disclaimer: PKU Sync is an open-source personal tracking companion based on standard UK NHS/NSPKU guidelines (1g natural protein ≈ 1 exchange = 50mg Phe). It is not a medical device. Always follow the guidance of your NHS metabolic dietitian.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
