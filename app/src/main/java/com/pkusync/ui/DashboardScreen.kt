package com.pkusync.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pkusync.data.HealthConnectAvailability
import com.pkusync.domain.BreakdownMode
import com.pkusync.domain.DailyNutritionSummary
import com.pkusync.domain.FoodClassification
import com.pkusync.domain.FoodItemEntry
import com.pkusync.domain.MealBreakdown
import com.pkusync.ui.theme.ExchangeAmber
import com.pkusync.ui.theme.ExchangeGreen
import com.pkusync.ui.theme.ExchangeRed
import com.pkusync.ui.theme.FreeFoodColor
import com.pkusync.ui.theme.NaturalProteinColor
import com.pkusync.ui.theme.SubstituteProteinColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: PkuUiState,
    onRequestPermissions: () -> Unit,
    onSyncNow: () -> Unit,
    onAdjustManualExchanges: (Double) -> Unit,
    onSelectBreakdownMode: (BreakdownMode) -> Unit,
    onCycleFoodClassification: (FoodItemEntry) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600
    val summary = uiState.today

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Sync Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's PKU & Gym Summary",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val syncLabel = if (uiState.lastSyncedEpochMs > 0L) {
                        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                        "Source: ${summary.primarySource.label} · Synced ${fmt.format(Date(uiState.lastSyncedEpochMs))}"
                    } else {
                        "Ready to sync with Health Connect"
                    }
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onSyncNow,
                    enabled = !uiState.isSyncing
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync now",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync")
                }
            }
        }

        // Health Connect Connection Banner (if not connected)
        if (!uiState.hasHealthConnectPermission) {
            item {
                HealthConnectBanner(
                    availability = uiState.healthConnectAvailability,
                    onConnect = onRequestPermissions
                )
            }
        }

        // Hero Cards: Side-by-side when unfolded on Pixel 10 Fold, stacked on cover screen
        item {
            if (isExpandedScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ExchangesHeroCard(
                            summary = summary,
                            onAdjustManualExchanges = onAdjustManualExchanges
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        GymProteinHeroCard(summary = summary)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExchangesHeroCard(
                        summary = summary,
                        onAdjustManualExchanges = onAdjustManualExchanges
                    )
                    GymProteinHeroCard(summary = summary)
                }
            }
        }

        // Breakdown Header + Per Meal / Per Food Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                SingleChoiceSegmentedButtonRow {
                    BreakdownMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = BreakdownMode.entries.size
                            ),
                            onClick = { onSelectBreakdownMode(mode) },
                            selected = uiState.settings.breakdownMode == mode
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }
        }

        // Optional MFP Status Message (when username is set)
        if (!uiState.mfpStatusMessage.isNullOrBlank()) {
            item {
                Text(
                    text = uiState.mfpStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Breakdown Body: Per Meal OR Per Food
        when (uiState.settings.breakdownMode) {
            BreakdownMode.PER_MEAL -> {
                item {
                    PerMealBreakdownCard(meals = summary.meals)
                }
            }

            BreakdownMode.PER_FOOD -> {
                if (!summary.hasPerFoodDetail) {
                    item {
                        PerFoodSetupHintCard(
                            hasMfpUsername = uiState.settings.mfpPublicUsername.isNotBlank(),
                            onOpenSettings = onNavigateToSettings
                        )
                    }
                }
                item {
                    PerFoodBreakdownCard(
                        meals = summary.meals,
                        onCycleClassification = onCycleFoodClassification
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthConnectBanner(
    availability: HealthConnectAvailability,
    onConnect: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (availability) {
                        HealthConnectAvailability.AVAILABLE -> "Connect Android Health Connect"
                        HealthConnectAvailability.UPDATE_REQUIRED -> "Health Connect Update Required"
                        HealthConnectAvailability.UNAVAILABLE -> "Health Connect Unavailable"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "Grant read access to Nutrition data so PKU Sync can automatically pull your MyFitnessPal meals with zero double-logging.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (availability == HealthConnectAvailability.AVAILABLE) {
                Button(onClick = onConnect) {
                    Text("Connect Health Connect")
                }
            }
        }
    }
}

@Composable
private fun ExchangesHeroCard(
    summary: DailyNutritionSummary,
    onAdjustManualExchanges: (Double) -> Unit
) {
    val statusColor = when {
        summary.isOverExchangeLimit -> ExchangeRed
        summary.isNearExchangeLimit -> ExchangeAmber
        else -> ExchangeGreen
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NHS PKU EXCHANGES",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    val badgeText = if (summary.isOverExchangeLimit) {
                        String.format(Locale.UK, "Over by %.1f", abs(summary.exchangesRemaining))
                    } else {
                        String.format(Locale.UK, "%.1f left", summary.exchangesRemaining)
                    }
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = String.format(Locale.UK, "%.1f", summary.totalExchangesUsed),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = String.format(Locale.UK, "/ %.1f exchanges", summary.dailyExchangeLimit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            LinearProgressIndicator(
                progress = { summary.exchangeProgressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surface
            )

            // Detail formula line
            val detailParts = buildList {
                add(String.format(Locale.UK, "Natural: %.1f", summary.naturalExchanges))
                if (summary.gmpResidualExchanges > 0.0) {
                    add(String.format(Locale.UK, "GMP: +%.2f", summary.gmpResidualExchanges))
                }
                if (abs(summary.manualAdjustmentExchanges) > 0.001) {
                    val sign = if (summary.manualAdjustmentExchanges > 0) "+" else ""
                    add(String.format(Locale.UK, "Manual: %s%.1f", sign, summary.manualAdjustmentExchanges))
                }
            }
            Text(
                text = detailParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Quick NSPKU fruit/veg manual adjustment stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "NSPKU Veg / Manual Tweak",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { onAdjustManualExchanges(-0.5) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Subtract 0.5 exchange",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "0.5",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilledTonalIconButton(
                        onClick = { onAdjustManualExchanges(0.5) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add 0.5 exchange",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GymProteinHeroCard(summary: DailyNutritionSummary) {
    val total = summary.totalGymProteinGrams
    val target = summary.dailyGymProteinTarget
    val naturalFraction = if (target > 0.0) (summary.naturalProteinGrams / target).toFloat().coerceIn(0f, 1f) else 0f
    val subFraction = if (target > 0.0) (summary.substituteProteinGrams / target).toFloat().coerceIn(0f, 1f - naturalFraction) else 0f

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL GYM PROTEIN",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.UK, "%.0f kcal", summary.totalCalories),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = String.format(Locale.UK, "%.1fg", total),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = String.format(Locale.UK, "/ %.0fg target", target),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            // Stacked split bar: Natural Protein + PKU Substitutes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                if (naturalFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(naturalFraction)
                            .fillMaxSize()
                            .background(NaturalProteinColor)
                    )
                }
                if (subFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(subFraction)
                            .fillMaxSize()
                            .background(SubstituteProteinColor)
                    )
                }
                val empty = (1f - naturalFraction - subFraction).coerceAtLeast(0f)
                if (empty > 0.001f) {
                    Box(modifier = Modifier.weight(empty))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LegendPill(
                    color = NaturalProteinColor,
                    label = String.format(Locale.UK, "Natural: %.1fg", summary.naturalProteinGrams)
                )
                LegendPill(
                    color = SubstituteProteinColor,
                    label = String.format(Locale.UK, "Substitutes: %.1fg", summary.substituteProteinGrams)
                )
            }

            if (summary.freeFoodProteinGrams > 0.0) {
                LegendPill(
                    color = FreeFoodColor,
                    label = String.format(Locale.UK, "NSPKU Free Foods: %.1fg (0 ex)", summary.freeFoodProteinGrams)
                )
            }
        }
    }
}

@Composable
private fun LegendPill(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PerMealBreakdownCard(meals: List<MealBreakdown>) {
    OutlinedCard(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            meals.forEachIndexed { idx, meal ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meal.mealSlot.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val subtitle = if (meal.mealSlot.isSubstituteSlot) {
                            "Counts toward Gym Protein · 0 natural exchanges"
                        } else {
                            String.format(Locale.UK, "%.0f kcal", meal.calories)
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = String.format(Locale.UK, "%.1fg protein", meal.totalProteinGrams),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (meal.mealSlot.isSubstituteSlot) {
                                SubstituteProteinColor
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        val exText = if (meal.mealSlot.isSubstituteSlot) {
                            "0.0 ex (Sub)"
                        } else {
                            String.format(Locale.UK, "%.1f ex", meal.exchanges)
                        }
                        Text(
                            text = exText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < meals.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun PerFoodSetupHintCard(
    hasMfpUsername: Boolean,
    onOpenSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Unlocking Individual Food Items",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = if (hasMfpUsername) {
                    "Health Connect only receives meal totals from MyFitnessPal. Make sure your MFP Food Diary is set to Public in MFP Web Settings, then tap Sync to view individual foods."
                } else {
                    "MyFitnessPal sends meal totals (not individual food names) to Health Connect. Add your public MFP username in Settings to see every food item individually and tap items to mark NSPKU Free Foods or Substitutes."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Configure Per-Food Sync in Settings")
            }
        }
    }
}

@Composable
private fun PerFoodBreakdownCard(
    meals: List<MealBreakdown>,
    onCycleClassification: (FoodItemEntry) -> Unit
) {
    val nonEmptyMeals = meals.filter { it.items.isNotEmpty() }
    if (nonEmptyMeals.isEmpty()) {
        OutlinedCard(shape = RoundedCornerShape(16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No foods synced yet today. Log a meal in MyFitnessPal and tap Sync.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        nonEmptyMeals.forEach { meal ->
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = meal.mealSlot.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = String.format(
                                Locale.UK,
                                "%.1fg · %.1f ex",
                                meal.totalProteinGrams,
                                meal.exchanges
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    meal.items.forEachIndexed { idx, item ->
                        FoodItemRow(
                            item = item,
                            onCycleClassification = { onCycleClassification(item) }
                        )
                        if (idx < meal.items.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodItemRow(
    item: FoodItemEntry,
    onCycleClassification: () -> Unit
) {
    val badgeColor = when (item.classification) {
        FoodClassification.NATURAL -> NaturalProteinColor
        FoodClassification.SUBSTITUTE -> SubstituteProteinColor
        FoodClassification.NSPKU_FREE -> FreeFoodColor
    }
    val shortLabel = when (item.classification) {
        FoodClassification.NATURAL -> "Natural"
        FoodClassification.SUBSTITUTE -> "Substitute"
        FoodClassification.NSPKU_FREE -> "Free Food"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !item.isAggregatedMealSummary) { onCycleClassification() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (item.isAggregatedMealSummary) {
                            "$shortLabel · Meal total"
                        } else {
                            "$shortLabel · tap to override"
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                item.evaluation?.let { eval ->
                    val confColor = when (eval.confidenceLevel) {
                        com.pkusync.domain.ConfidenceLevel.HIGH -> ExchangeGreen
                        com.pkusync.domain.ConfidenceLevel.MEDIUM -> ExchangeAmber
                        com.pkusync.domain.ConfidenceLevel.LOW -> ExchangeRed
                    }
                    Surface(
                        color = confColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = eval.confidenceLevel.label,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = confColor
                        )
                    }
                }
            }

            item.evaluation?.ruleExplanation?.takeIf { it.isNotBlank() }?.let { explanation ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            item.evaluation?.warnings?.forEach { warning ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "⚠ $warning",
                    style = MaterialTheme.typography.labelSmall,
                    color = ExchangeAmber,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = String.format(Locale.UK, "%.1fg", item.proteinGrams),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.UK, "%.1f ex", item.exchanges),
                style = MaterialTheme.typography.labelSmall,
                color = if (item.classification == FoodClassification.NATURAL) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    badgeColor
                }
            )
        }
    }
}
