package uk.pku.exchangepku.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val ExchangeGreen = Color(0xFF1B5E42)
val ExchangeAmber = Color(0xFFD97706)
val ExchangeRed = Color(0xFFC2410C)

val NaturalProteinColor = Color(0xFF1B5E42)
val SubstituteProteinColor = Color(0xFF234B8A)
val FreeFoodColor = Color(0xFF4D7C0F)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5E42),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9EFE4),
    onPrimaryContainer = Color(0xFF06291A),
    secondary = Color(0xFF234B8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF172554),
    surface = Color(0xFFF8F6F1),
    onSurface = Color(0xFF171715),
    surfaceVariant = Color(0xFFEAE5DA),
    onSurfaceVariant = Color(0xFF57534A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6EE7B7),
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF134E36),
    onPrimaryContainer = Color(0xFFD9EFE4),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF172554),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    surface = Color(0xFF111312),
    onSurface = Color(0xFFF3F2EE),
    surfaceVariant = Color(0xFF1E2220),
    onSurfaceVariant = Color(0xFFA3A096)
)

@Composable
fun ExchangePkuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
