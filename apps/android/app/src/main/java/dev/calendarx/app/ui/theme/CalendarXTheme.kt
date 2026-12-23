package dev.calendarx.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Plain P0 chrome; the design lane owns final visual tokens in P2. */
private val CalendarXColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF0B1F3A),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E6),
    surface = Color(0xFF1A1D24),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF232833),
    onSurfaceVariant = Color(0xFFB6BCC8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

@Composable
fun CalendarXTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CalendarXColors, content = content)
}
