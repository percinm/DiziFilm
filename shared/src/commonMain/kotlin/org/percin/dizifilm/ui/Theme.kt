package org.percin.dizifilm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DarkBackgroundColor = Color(0xFF0B0C10)
val DarkSurfaceColor = Color(0xFF161C24)
val DarkPrimaryColor = Color(0xFF9E77F7)
val DarkSecondaryColor = Color(0xFF38B2AC)
val DarkTertiaryColor = Color(0xFFE53E3E)
val DarkSurfaceVariantColor = Color(0xFF212B36)
val BingeReadyColor = Color(0xFF48BB78)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryColor,
    secondary = DarkSecondaryColor,
    tertiary = DarkTertiaryColor,
    background = DarkBackgroundColor,
    surface = DarkSurfaceColor,
    surfaceVariant = DarkSurfaceVariantColor,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFF4F6F8),
    onSurface = Color(0xFFF4F6F8),
    onSurfaceVariant = Color(0xFF919EAB)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
