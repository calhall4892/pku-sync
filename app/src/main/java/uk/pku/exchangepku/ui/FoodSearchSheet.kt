package uk.pku.exchangepku.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import uk.pku.exchangepku.data.local.FoodProductEntity
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.CatalogUnitType
import uk.pku.exchangepku.domain.MealSlot
import uk.pku.exchangepku.domain.PkuExchangeCalculator
import uk.pku.exchangepku.ui.theme.ExchangeAmber
import uk.pku.exchangepku.ui.theme.ExchangeGreen
import uk.pku.exchangepku.ui.theme.FreeFoodColor
import uk.pku.exchangepku.ui.theme.SubstituteProteinColor
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSearchSheet(
    uiState: ExchangePkuUiState,
    engine: PkuExchangeCalculator,
    onDismiss: () -> Unit,
    onSearchChange: (String, CatalogCategory?) -> Unit,
    onLogCatalogFood: (FoodProductEntity, Double, MealSlot) -> Unit,
    onAddCustomFood: (String, String, Double, Double, Double, Double, Double, MealSlot) -> Unit
) {
    var showCustomTab by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<FoodProductEntity?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (selectedProduct != null) "Confirm Portion" else "Log UK PKU Food",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (selectedProduct != null) {
                PortionConfirmationPane(
                    product = selectedProduct!!,
                    uiState = uiState,
                    engine = engine,
                    onBack = { selectedProduct = null },
                    onConfirm = { qty, slot -> onLogCatalogFood(selectedProduct!!, qty, slot) }
                )
            } else {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        selected = !showCustomTab,
                        onClick = { showCustomTab = false }
                    ) { Text("UK PKU Library") }
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        selected = showCustomTab,
                        onClick = { showCustomTab = true }
                    ) { Text("Custom / Label") }
                }

                if (!showCustomTab) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { onSearchChange(it, uiState.searchCategoryFilter) },
                        placeholder = { Text("Search Promin, Loprofin, PKU air, Broccoli, Potato...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val filters = listOf(
                            null to "All",
                            CatalogCategory.PROTEIN_SUBSTITUTE to "Substitutes",
                            CatalogCategory.ACBS_LOW_PROTEIN_FREE to "ACBS Free",
                            CatalogCategory.ACBS_EXCHANGE_EXCEPTION to "ACBS Mixes",
                            CatalogCategory.NSPKU_AMBER to "Amber",
                            CatalogCategory.NSPKU_GREEN to "Green"
                        )
                        filters.forEach { (cat, label) ->
                            FilterChip(
                                selected = uiState.searchCategoryFilter == cat,
                                onClick = { onSearchChange(uiState.searchQuery, cat) },
                                label = { Text(label) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.searchResults, key = { it.id }) { product ->
                            SearchResultRow(
                                product = product,
                                onClick = { selectedProduct = product }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                } else {
                    CustomFoodEntryPane(
                        onAddCustomFood = onAddCustomFood
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    product: FoodProductEntity,
    onClick: () -> Unit
) {
    val category = CatalogCategory.entries.firstOrNull { it.name == product.category } ?: CatalogCategory.PACKAGED_GENERAL
    val (badgeLabel, badgeColor) = when (category) {
        CatalogCategory.PROTEIN_SUBSTITUTE -> "Substitute" to SubstituteProteinColor
        CatalogCategory.ACBS_LOW_PROTEIN_FREE -> "ACBS · 0 ex" to FreeFoodColor
        CatalogCategory.ACBS_EXCHANGE_EXCEPTION -> "ACBS Mix" to ExchangeAmber
        CatalogCategory.NSPKU_AMBER -> "Amber (${product.amberGramsPerExchange?.toInt() ?: 60}g=1ex)" to ExchangeAmber
        CatalogCategory.NSPKU_GREEN -> "Green · 0 ex" to ExchangeGreen
        CatalogCategory.PACKAGED_GENERAL -> "Custom / Label" to MaterialTheme.colorScheme.primary
    }

    OutlinedCard(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (product.brand.isNotBlank()) {
                    Text(
                        text = "${product.brand} · Default: ${product.servingLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = badgeColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PortionConfirmationPane(
    product: FoodProductEntity,
    uiState: ExchangePkuUiState,
    engine: PkuExchangeCalculator,
    onBack: () -> Unit,
    onConfirm: (Double, MealSlot) -> Unit
) {
    val catalogItem = remember(product) { product.toCatalogFoodItem() }
    var quantityText by remember(product) {
        val defaultStr = if (catalogItem.defaultServingAmount == catalogItem.defaultServingAmount.toLong().toDouble()) {
            catalogItem.defaultServingAmount.toLong().toString()
        } else {
            String.format(Locale.UK, "%.1f", catalogItem.defaultServingAmount)
        }
        mutableStateOf(defaultStr)
    }
    var selectedSlot by remember(product) {
        mutableStateOf(
            if (catalogItem.category == CatalogCategory.PROTEIN_SUBSTITUTE) {
                MealSlot.PKU_SUBSTITUTES
            } else {
                MealSlot.LUNCH
            }
        )
    }

    val qty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val previewEval = engine.evaluateCatalogItem(catalogItem, qty, uiState.settings)

    val unitLabel = when (catalogItem.unitType) {
        CatalogUnitType.GRAMS -> "Weight (g)"
        CatalogUnitType.MILLILITERS -> "Volume (ml)"
        CatalogUnitType.SERVING -> "Servings (${catalogItem.servingLabel})"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "${product.brand} ${product.name}".trim(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = quantityText,
            onValueChange = { quantityText = it },
            label = { Text(unitLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Live Exchange & Protein Preview
        OutlinedCard(shape = RoundedCornerShape(14.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Calculated Exchanges", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = String.format(Locale.UK, "%.2f ex", previewEval.exchanges),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ExchangeGreen
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Protein Contribution", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val proLabel = if (previewEval.substituteProteinGrams > 0.0) {
                        String.format(Locale.UK, "%.1fg Substitute", previewEval.substituteProteinGrams)
                    } else {
                        String.format(Locale.UK, "%.1fg Natural", previewEval.naturalProteinGrams)
                    }
                    Text(proLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider()
                Text(
                    text = previewEval.ruleExplanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                previewEval.warnings.forEach { w ->
                    Text(
                        text = "⚠ $w",
                        style = MaterialTheme.typography.labelSmall,
                        color = ExchangeAmber,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (catalogItem.category != CatalogCategory.PROTEIN_SUBSTITUTE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACKS).forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text(slot.displayName) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            Button(
                onClick = { onConfirm(qty, selectedSlot) },
                enabled = qty > 0.0
            ) {
                Text("Log to ${selectedSlot.displayName}")
            }
        }
    }
}

@Composable
private fun CustomFoodEntryPane(
    onAddCustomFood: (String, String, Double, Double, Double, Double, Double, MealSlot) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var proteinPer100 by remember { mutableStateOf("") }
    var kcalPer100 by remember { mutableStateOf("0") }
    var carbsPer100 by remember { mutableStateOf("0") }
    var fatPer100 by remember { mutableStateOf("0") }
    var servingGrams by remember { mutableStateOf("100") }
    var slot by remember { mutableStateOf(MealSlot.LUNCH) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Enter nutrition per 100g from the packet (saved offline to your library for instant reuse).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Food Name *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = brand,
            onValueChange = { brand = it },
            label = { Text("Brand (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = proteinPer100,
                onValueChange = { proteinPer100 = it },
                label = { Text("Protein / 100g *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = servingGrams,
                onValueChange = { servingGrams = it },
                label = { Text("Portion (g) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = kcalPer100,
                onValueChange = { kcalPer100 = it },
                label = { Text("kcal/100g") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = carbsPer100,
                onValueChange = { carbsPer100 = it },
                label = { Text("Carbs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fatPer100,
                onValueChange = { fatPer100 = it },
                label = { Text("Fat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACKS).forEach { s ->
                FilterChip(
                    selected = slot == s,
                    onClick = { slot = s },
                    label = { Text(s.displayName) }
                )
            }
        }
        Button(
            onClick = {
                val pro = proteinPer100.toDoubleOrNull() ?: return@Button
                val grams = servingGrams.toDoubleOrNull() ?: return@Button
                onAddCustomFood(
                    name,
                    brand,
                    pro,
                    kcalPer100.toDoubleOrNull() ?: 0.0,
                    carbsPer100.toDoubleOrNull() ?: 0.0,
                    fatPer100.toDoubleOrNull() ?: 0.0,
                    grams,
                    slot
                )
            },
            enabled = name.isNotBlank() && proteinPer100.toDoubleOrNull() != null && (servingGrams.toDoubleOrNull() ?: 0.0) > 0.0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save to Library & Log")
        }
    }
}
