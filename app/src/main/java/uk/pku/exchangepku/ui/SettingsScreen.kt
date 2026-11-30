package uk.pku.exchangepku.ui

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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import uk.pku.exchangepku.BuildConfig
import uk.pku.exchangepku.domain.GmpPreset
import uk.pku.exchangepku.domain.PkuCalculator
import uk.pku.exchangepku.domain.UserSettings
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: ExchangePkuUiState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onRequestHealthConnectPermissions: () -> Unit
) {
    val settings = uiState.settings

    var exchangeLimitText by remember(settings.dailyExchangeLimit) {
        mutableStateOf(String.format(Locale.UK, "%.1f", settings.dailyExchangeLimit))
    }
    var proteinTargetText by remember(settings.dailyProteinTargetGrams) {
        mutableStateOf(String.format(Locale.UK, "%.0f", settings.dailyProteinTargetGrams))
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
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Daily PKU & Protein Targets
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Daily Targets & Rounding",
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
                            label = { Text("Total Protein (g)") },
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
                            Text("Show Full Macros (Calories, Carbs, Fat)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Optional nutrition strip for users also tracking energy or fitness goals",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.showFullMacros,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(showFullMacros = checked) }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BIMDG 0.5-Exchange Rounding", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Official UK scale: ≤0.3g = 0, 0.4–0.7g = 0.5, 0.8–1.2g = 1.0",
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

                    Button(
                        onClick = {
                            val newEx = exchangeLimitText.toDoubleOrNull() ?: settings.dailyExchangeLimit
                            val newPro = proteinTargetText.toDoubleOrNull() ?: settings.dailyProteinTargetGrams
                            onUpdateSettings {
                                it.copy(
                                    dailyExchangeLimit = newEx,
                                    dailyProteinTargetGrams = newPro
                                )
                            }
                        }
                    ) {
                        Text("Save Targets")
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
                        text = "GMP Substitute Residual Phe",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Amino-acid substitutes contain 0mg Phe. GMP substitutes (such as PKU sphere 20 or PKU GMPro) contain small measured amounts of Phe. Leave Off if your NHS dietitian already factored this into your daily allowance.",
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
                                onClick = { onUpdateSettings { it.copy(gmpPreset = preset) } }
                            )
                            Text(text = preset.label, style = MaterialTheme.typography.bodyMedium)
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
                            text = String.format(Locale.UK, "Adding +%.2f residual exchanges/day (50mg Phe = 1 exchange)", residualEx),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Optional 2-Way Health Connect
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Android Health Connect (Optional)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Write Nutrition: ${if (uiState.hasHealthConnectWritePermission) "Granted" else "Not granted"}\n" +
                            "Read Nutrition: ${if (uiState.hasHealthConnectReadPermission) "Granted" else "Not granted"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = onRequestHealthConnectPermissions) {
                        Text("Manage Health Connect Permissions")
                    }
                }
            }
        }

        // Regulatory Build-Gated Experimental Research Module (STRICTLY hidden in Release builds)
        if (BuildConfig.ENABLE_EXPERIMENTAL_PHE_ESTIMATOR) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Research & Experimental (Debug Build Only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Opt-in Blood Phe Range Estimator", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Unvalidated personal research prototype (disabled in public release builds until MHRA SaMD clearance).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.experimentalPheEstimatorOptIn,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(experimentalPheEstimatorOptIn = checked) }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Catalog & Clinical Disclaimer
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "UK PKU Master Catalog & Clinical Note",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Loaded Catalog: ${uiState.catalogCount} offline UK ACBS & NSPKU items · Ruleset v${uiState.today.rulesetVersion.ifBlank { "2.1.0" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Clinical Disclaimer: ExchangePKU is a personal dietary diary and reference companion based on UK NHS / NSPKU / BIMDG guidelines. It is not a medical device. Always follow your NHS metabolic dietitian's guidance.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
