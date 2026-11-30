package uk.pku.exchangepku.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import uk.pku.exchangepku.data.SettingsRepository
import uk.pku.exchangepku.data.WidgetSnapshot
import uk.pku.exchangepku.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class PkuGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PkuGlanceWidget()
}

class PkuGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = SettingsRepository(context).getWidgetSnapshot()
        provideContent {
            GlanceTheme {
                WidgetBody(snapshot = snapshot)
            }
        }
    }

    @Composable
    private fun WidgetBody(snapshot: WidgetSnapshot) {
        val isOver = snapshot.exchangesUsed > snapshot.exchangesLimit
        val isNear = !isOver && snapshot.exchangesLimit > 0.0 &&
            (snapshot.exchangesUsed / snapshot.exchangesLimit) >= 0.8

        val exchangeAccent = when {
            isOver -> ColorProvider(day = Color(0xFFC2410C), night = Color(0xFFF87171))
            isNear -> ColorProvider(day = Color(0xFFD97706), night = Color(0xFFFBBF24))
            else -> ColorProvider(day = Color(0xFF1B5E42), night = Color(0xFF6EE7B7))
        }

        val updatedLabel = if (snapshot.lastUpdatedEpochMs > 0L) {
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            "Updated ${fmt.format(Date(snapshot.lastUpdatedEpochMs))}"
        } else {
            "Tap to log"
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(12.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ExchangePKU",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = updatedLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(GlanceTheme.colors.surfaceVariant)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "NHS EXCHANGES",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = String.format(
                            Locale.UK,
                            "%.1f / %.1f",
                            snapshot.exchangesUsed,
                            snapshot.exchangesLimit
                        ),
                        style = TextStyle(
                            color = exchangeAccent,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    val remText = if (isOver) {
                        String.format(Locale.UK, "Over by %.1f ex", abs(snapshot.exchangesRemaining))
                    } else {
                        String.format(Locale.UK, "%.1f ex left", snapshot.exchangesRemaining)
                    }
                    Text(
                        text = remText,
                        style = TextStyle(
                            color = exchangeAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(GlanceTheme.colors.surfaceVariant)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "TOTAL PROTEIN",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = String.format(
                            Locale.UK,
                            "%.0fg / %.0fg",
                            snapshot.totalProteinGrams,
                            snapshot.proteinTargetGrams
                        ),
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = String.format(
                            Locale.UK,
                            "Nat %.0fg · Sub %.0fg",
                            snapshot.naturalProteinGrams,
                            snapshot.substituteProteinGrams
                        ),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }
}
