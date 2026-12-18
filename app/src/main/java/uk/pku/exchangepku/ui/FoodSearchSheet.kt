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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import uk.pku.exchangepku.data.local.FoodProductEntity
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.CatalogUnitType
import uk.pku.exchangepku.domain.MealSlot
import uk.pku.exchangepku.domain.PkuExchangeCalculator
import uk.pku.exchangepku.ui.scanner.ScannerMode
import uk.pku.exchangepku.ui.theme.ExchangeAmber
import uk.pku.exchangepku.ui.theme.ExchangeGreen
import uk.pku.exchangepku.ui.theme.ExchangeRed
import uk.pku.exchangepku.ui.theme.FreeFoodColor
import uk.pku.exchangepku.ui.theme.SubstituteProteinColor
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSearchSheet(
    uiState: ExchangePkuUiState,
    engine: PkuExchangeCalculator,
    onDismiss: () -> Unit,
    onOpenScanner: (ScannerMode) -> Unit,
    onSearchChange: (String, CatalogCategory?) -> Unit,
    onSearchOnline: () -> Unit,
    onLogCatalogFood: (FoodProductEntity, Double, MealSlot) -> Unit,
    onAddCustomFood: (String, String, Double, Double, Double, Double, Double, MealSlot, String?, Boolean, Boolean) -> Unit
) {
    var showCustomTab by remember(uiState.customFoodPrefill) {
        mutableStateOf(uiState.customFoodPrefill != null)
    }
    var selectedProduct by remember(uiState.preselectedProduct) {
        mutableStateOf(uiState.preselectedProduct)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (selectedProduct != null) "Verify & Log Portion" else "Log Food",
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
                // Quick Camera Actions (Barcode + OCR Label)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onOpenScanner(ScannerMode.BARCODE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Barcode")
                    }
                    FilledTonalButton(
                        onClick = { onOpenScanner(ScannerMode.OCR_LABEL) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Label OCR")
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        selected = !showCustomTab,
                        onClick = { showCustomTab = false }
                    ) { Text("UK PKU & Supermarkets") }
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        selected = showCustomTab,
                        onClick = { showCustomTab = true }
                    ) { Text("Custom / OCR Label") }
                }

                if (!showCustomTab) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { onSearchChange(it, uiState.searchCategoryFilter) },
                        placeholder = { Text("Search Promin, Loprofin, PKU air, Tesco, Broccoli...") },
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

                    if (uiState.searchQuery.trim().length >= 2) {
                        FilledTonalButton(
                            onClick = onSearchOnline,
                            enabled = !uiState.isSearchingOnline,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isSearchingOnline) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Searching Open Food Facts UK...")
                            } else {
                                Text("Search UK Supermarkets (Open Food Facts) for \"${uiState.searchQuery.trim()}\"")
                            }
                        }
                    }

                    uiState.onlineSearchNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.onlineSearchResults.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Open Food Facts UK Results",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(uiState.onlineSearchResults, key = { "off_${it.id}" }) { product ->
                                SearchResultRow(
                                    product = product,
                                    onClick = { selectedProduct = product }
                                )
                            }
                        }

                        if (uiState.searchResults.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Offline UK PKU Library & Saved Foods",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(uiState.searchResults, key = { it.id }) { product ->
                                SearchResultRow(
                                    product = product,
                                    onClick = { selectedProduct = product }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                } else {
                    CustomFoodEntryPane(
                        prefill = uiState.customFoodPrefill,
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
    val (badgeLabel, badgeColor) = when {
        product.hasAspartame -> "⚠ Aspartame" to ExchangeRed
        category == CatalogCategory.PROTEIN_SUBSTITUTE -> "Substitute" to SubstituteProteinColor
        category == CatalogCategory.ACBS_LOW_PROTEIN_FREE -> "ACBS · 0 ex" to FreeFoodColor
        category == CatalogCategory.ACBS_EXCHANGE_EXCEPTION -> "ACBS Mix" to ExchangeAmber
        category == CatalogCategory.NSPKU_AMBER -> "Amber (${product.amberGramsPerExchange?.toInt() ?: 60}g=1ex)" to ExchangeAmber
        category == CatalogCategory.NSPKU_GREEN -> "Green · 0 ex" to ExchangeGreen
        else -> String.format(Locale.UK, "%.1fg/100g", product.proteinPer100g) to MaterialTheme.colorScheme.primary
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
                val meta = buildString {
                    if (product.brand.isNotBlank()) append(product.brand).append(" · ")
                    append(product.servingLabel)
                    if (product.source == "OPEN_FOOD_FACTS") append(" · Open Food Facts")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
    var showLabelPhoto by remember(product) { mutableStateOf(false) }

    val qty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val previewEval = engine.evaluateCatalogItem(catalogItem, qty, uiState.settings)

    val unitLabel = when (catalogItem.unitType) {
        CatalogUnitType.GRAMS -> "Weight (g)"
        CatalogUnitType.MILLILITERS -> "Volume (ml)"
        CatalogUnitType.SERVING -> "Servings (${catalogItem.servingLabel})"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${product.brand} ${product.name}".trim(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        // Prominent Red PKU Safety Banner for Aspartame (E951)
        if (product.hasAspartame) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ExchangeRed.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = ExchangeRed)
                    Column {
                        Text(
                            text = "ASPARTAME (E951) DETECTED — AVOID ON PKU DIET",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ExchangeRed
                        )
                        Text(
                            text = "Aspartame contains Phenylalanine that is NOT reflected in protein grams. Check physical packaging before consuming.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Amber Gelatine Warning
        if (product.hasGelatine) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ExchangeAmber.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = ExchangeAmber)
                    Text(
                        text = "Contains Gelatine — animal collagen protein, not exchange-free.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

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
                if (product.source == "OPEN_FOOD_FACTS") {
                    Text(
                        text = String.format(
                            Locale.UK,
                            "Per 100g/ml: %.1fg protein · %.0f kcal · %.1fg carbs · %.1fg fat",
                            product.proteinPer100g,
                            product.kcalPer100g,
                            product.carbsPer100g,
                            product.fatPer100g
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

        // Open Food Facts Back-of-Pack Nutrition Label Photo Verification
        if (!product.nutritionImageUrl.isNullOrBlank()) {
            OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Verify Nutrition Label Photo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { showLabelPhoto = !showLabelPhoto }) {
                            Text(if (showLabelPhoto) "Hide Photo" else "Show Photo")
                        }
                    }
                    if (showLabelPhoto) {
                        AsyncImage(
                            model = product.nutritionImageUrl,
                            contentDescription = "Back-of-pack nutrition label from Open Food Facts",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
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
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CustomFoodEntryPane(
    prefill: CustomFoodPrefill?,
    onAddCustomFood: (String, String, Double, Double, Double, Double, Double, MealSlot, String?, Boolean, Boolean) -> Unit
) {
    var name by remember(prefill) { mutableStateOf("") }
    var brand by remember(prefill) { mutableStateOf("") }
    var proteinPer100 by remember(prefill) {
        mutableStateOf(prefill?.proteinPer100g?.let { String.format(Locale.UK, "%.1f", it) }.orEmpty())
    }
    var kcalPer100 by remember(prefill) {
        mutableStateOf(prefill?.kcalPer100g?.let { String.format(Locale.UK, "%.0f", it) } ?: "0")
    }
    var carbsPer100 by remember(prefill) {
        mutableStateOf(prefill?.carbsPer100g?.let { String.format(Locale.UK, "%.1f", it) } ?: "0")
    }
    var fatPer100 by remember(prefill) {
        mutableStateOf(prefill?.fatPer100g?.let { String.format(Locale.UK, "%.1f", it) } ?: "0")
    }
    var servingGrams by remember { mutableStateOf("100") }
    var slot by remember { mutableStateOf(MealSlot.LUNCH) }
    var showRawOcr by remember(prefill) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (prefill?.hasAspartame == true) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ExchangeRed.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "⚠ OCR detected Aspartame / Phenylalanine source on this label — avoid on PKU diet!",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = ExchangeRed
                )
            }
        }
        if (prefill?.barcode != null) {
            Text(
                text = "Saving permanently offline for barcode ${prefill.barcode}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Text(
                text = "Enter nutrition per 100g from the packet (or tap 'Scan Label OCR' above to pre-fill automatically).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!prefill?.rawOcrText.isNullOrBlank()) {
            OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Scanned Label Text (OCR)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { showRawOcr = !showRawOcr }) {
                            Text(if (showRawOcr) "Hide" else "Show")
                        }
                    }
                    if (showRawOcr) {
                        Text(
                            text = prefill!!.rawOcrText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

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
                    slot,
                    prefill?.barcode,
                    prefill?.hasAspartame ?: false,
                    prefill?.hasGelatine ?: false
                )
            },
            enabled = name.isNotBlank() && proteinPer100.toDoubleOrNull() != null && (servingGrams.toDoubleOrNull() ?: 0.0) > 0.0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save to Library & Log")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
