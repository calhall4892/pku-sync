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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uk.pku.exchangepku.domain.DailyNutritionSummary
import uk.pku.exchangepku.ui.theme.ExchangeAmber
import uk.pku.exchangepku.ui.theme.ExchangeGreen
import uk.pku.exchangepku.ui.theme.ExchangeRed
import uk.pku.exchangepku.ui.theme.SubstituteProteinColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(uiState: ExchangePkuUiState) {
    val days = uiState.last7Days

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "7-Day History",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Rolling daily NHS PKU exchanges vs. total protein (natural + substitutes)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (days.isEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = "No diary entries logged yet.",
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(days, key = { it.dateIso }) { day ->
                DayHistoryCard(summary = day)
            }
        }
    }
}

@Composable
private fun DayHistoryCard(summary: DailyNutritionSummary) {
    val displayDate = runCatching {
        val parsed = LocalDate.parse(summary.dateIso)
        when (parsed) {
            LocalDate.now() -> "Today (${parsed.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))})"
            LocalDate.now().minusDays(1) -> "Yesterday (${parsed.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))})"
            else -> parsed.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.UK))
        }
    }.getOrDefault(summary.dateIso)

    val exchangeColor = when {
        summary.isOverExchangeLimit -> ExchangeRed
        summary.isNearExchangeLimit -> ExchangeAmber
        else -> ExchangeGreen
    }

    OutlinedCard(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayDate,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(Locale.UK, "%.0f kcal", summary.totalCalories),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("NHS Exchanges", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = String.format(Locale.UK, "%.1f / %.1f ex", summary.totalExchangesUsed, summary.dailyExchangeLimit),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = exchangeColor
                )
            }
            LinearProgressIndicator(
                progress = { summary.exchangeProgressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = exchangeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.UK, "Total Protein (Nat %.0fg · Sub %.0fg)", summary.naturalProteinGrams, summary.substituteProteinGrams),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.UK, "%.0fg / %.0fg", summary.totalProteinGrams, summary.dailyProteinTargetGrams),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = SubstituteProteinColor
                )
            }
            LinearProgressIndicator(
                progress = { summary.proteinProgressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = SubstituteProteinColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}
