package uk.pku.exchangepku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uk.pku.exchangepku.domain.BreakdownMode
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.ConfidenceLevel
import uk.pku.exchangepku.domain.DailyNutritionSummary
import uk.pku.exchangepku.domain.FoodClassification
import uk.pku.exchangepku.domain.FoodItemEntry
import uk.pku.exchangepku.domain.MealBreakdown
import uk.pku.exchangepku.ui.theme.ExchangeAmber
import uk.pku.exchangepku.ui.theme.ExchangeGreen
import uk.pku.exchangepku.ui.theme.ExchangeRed
import uk.pku.exchangepku.ui.theme.FreeFoodColor
import uk.pku.exchangepku.ui.theme.NaturalProteinColor
import uk.pku.exchangepku.ui.theme.SubstituteProteinColor
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    uiState: ExchangePkuUiState,
    onOpenSearch: (CatalogCategory?) -> Unit,
    onOpenScanner: () -> Unit,
    onAdjustManualExchanges: (Double) -> Unit,
    onSelectBreakdownMode: (BreakdownMode) -> Unit,
    onCycleFoodClassification: (FoodItemEntry) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600
    val summary = uiState.today

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ExchangePKU",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Offline UK PKU Library (${uiState.catalogCount} items) · Rules v${summary.rulesetVersion.ifBlank { "2.1.0" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(onClick = onOpenScanner) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Scan barcode or nutrition label"
                        )
                    }
                    FilledTonalButton(onClick = { onOpenSearch(null) }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search UK PKU foods",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Food")
                    }
                }
            }
        }

        // Quick UK PKU Category Shortcuts
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onOpenSearch(CatalogCategory.PROTEIN_SUBSTITUTE) },
                    label = { Text("Protein Substitutes") }
                )
                AssistChip(
                    onClick = { onOpenSearch(CatalogCategory.ACBS_LOW_PROTEIN_FREE) },
                    label = { Text("ACBS Low-Protein") }
                )
                AssistChip(
                    onClick = { onOpenSearch(CatalogCategory.ACBS_EXCHANGE_EXCEPTION) },
                    label = { Text("ACBS Mixes (0.5–1 ex)") }
                )
                AssistChip(
                    onClick = { onOpenSearch(CatalogCategory.NSPKU_AMBER) },
                    label = { Text("NSPKU Amber") }
                )
                AssistChip(
                    onClick = { onOpenSearch(CatalogCategory.NSPKU_GREEN) },
                    label = { Text("NSPKU Green") }
                )
            }
        }

        // Hero Cards: Side-by-side when unfolded on Pixel 10 Fold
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
                        TotalProteinHeroCard(summary = summary)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExchangesHeroCard(
                        summary = summary,
                        onAdjustManualExchanges = onAdjustManualExchanges
                    )
                    TotalProteinHeroCard(summary = summary)
                }
            }
        }

        // Optional Full Macros Card (only shown when toggled on in Settings)
        if (uiState.settings.showFullMacros) {
            item {
                FullMacrosCard(
                    summary = summary,
                    kcalTarget = uiState.settings.dailyCaloriesTarget,
                    carbsTarget = uiState.settings.dailyCarbsTargetGrams,
                    fatTarget = uiState.settings.dailyFatTargetGrams
                )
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
                    text = "Today's Diary",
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

        when (uiState.settings.breakdownMode) {
            BreakdownMode.PER_MEAL -> {
                item {
                    PerMealBreakdownCard(meals = summary.meals)
                }
            }

            BreakdownMode.PER_FOOD -> {
                item {
                    PerFoodBreakdownCard(
                        meals = summary.meals,
                        onCycleClassification = onCycleFoodClassification,
                        onDeleteEntry = onDeleteEntry,
                        onAddFood = { onOpenSearch(null) }
                    )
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

            val detailParts = buildList {
                add(String.format(Locale.UK, "Food: %.1f ex", summary.naturalExchanges))
                if (summary.gmpResidualExchanges > 0.0) {
                    add(String.format(Locale.UK, "GMP: +%.2f", summary.gmpResidualExchanges))
                }
                if (abs(summary.manualAdjustmentExchanges) > 0.001) {
                    val sign = if (summary.manualAdjustmentExchanges > 0) "+" else ""
                    add(String.format(Locale.UK, "Adjust: %s%.1f", sign, summary.manualAdjustmentExchanges))
                }
            }
            Text(
                text = detailParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Manual Adjustment",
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
private fun TotalProteinHeroCard(summary: DailyNutritionSummary) {
    val total = summary.totalProteinGrams
    val target = summary.dailyProteinTargetGrams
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
                    text = "TOTAL PROTEIN",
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
                    label = String.format(Locale.UK, "Exchange-Free foods: %.1fg (0 ex)", summary.freeFoodProteinGrams)
                )
            }
        }
    }
}

@Composable
private fun FullMacrosCard(
    summary: DailyNutritionSummary,
    kcalTarget: Double,
    carbsTarget: Double,
    fatTarget: Double
) {
    OutlinedCard(shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            MacroMiniColumn("Calories", String.format(Locale.UK, "%.0f", summary.totalCalories), String.format(Locale.UK, "/ %.0f kcal", kcalTarget))
            MacroMiniColumn("Carbs", String.format(Locale.UK, "%.0fg", summary.totalCarbsGrams), String.format(Locale.UK, "/ %.0fg", carbsTarget))
            MacroMiniColumn("Fat", String.format(Locale.UK, "%.0fg", summary.totalFatGrams), String.format(Locale.UK, "/ %.0fg", fatTarget))
        }
    }
}

@Composable
private fun MacroMiniColumn(label: String, value: String, target: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text = target, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            "${meal.items.size} logged · Counts toward Total Protein only"
                        } else {
                            String.format(Locale.UK, "%d items · %.0f kcal", meal.items.size, meal.calories)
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
                            "0.0 ex (Substitute)"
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
private fun PerFoodBreakdownCard(
    meals: List<MealBreakdown>,
    onCycleClassification: (FoodItemEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAddFood: () -> Unit
) {
    val nonEmptyMeals = meals.filter { it.items.isNotEmpty() }
    if (nonEmptyMeals.isEmpty()) {
        OutlinedCard(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "No foods logged yet today",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Search the offline UK ACBS & NSPKU library (Promin, Loprofin, Vitaflo, Nutricia, Amber & Green produce) or add a custom food.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(onClick = onAddFood) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log First Food")
                }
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
                            text = String.format(Locale.UK, "%.1fg · %.1f ex", meal.totalProteinGrams, meal.exchanges),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    meal.items.forEachIndexed { idx, item ->
                        FoodItemRow(
                            item = item,
                            onCycleClassification = { onCycleClassification(item) },
                            onDelete = { onDeleteEntry(item.id) }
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
    onCycleClassification: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (item.classification) {
        FoodClassification.NATURAL -> NaturalProteinColor
        FoodClassification.SUBSTITUTE -> SubstituteProteinColor
        FoodClassification.NSPKU_FREE -> FreeFoodColor
    }
    val shortLabel = when (item.classification) {
        FoodClassification.NATURAL -> "Natural"
        FoodClassification.SUBSTITUTE -> "Substitute"
        FoodClassification.NSPKU_FREE -> "Free"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCycleClassification() }
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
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
                        text = "$shortLabel · tap to override",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                item.evaluation?.let { eval ->
                    val confColor = when (eval.confidenceLevel) {
                        ConfidenceLevel.HIGH -> ExchangeGreen
                        ConfidenceLevel.MEDIUM -> ExchangeAmber
                        ConfidenceLevel.LOW -> ExchangeRed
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

        Spacer(modifier = Modifier.width(8.dp))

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

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove entry",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
