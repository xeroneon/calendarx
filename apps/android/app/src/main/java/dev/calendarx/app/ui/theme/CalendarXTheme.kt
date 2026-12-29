package dev.calendarx.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle

/** Appearance preference (design §4.10 / D2): System default, Light, Dark. */
enum class ThemeMode(val pref: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromPref(value: String?): ThemeMode =
            entries.firstOrNull { it.pref == value } ?: SYSTEM
    }
}

@Composable
fun resolveDark(mode: ThemeMode, systemDark: Boolean = isSystemInDarkTheme()): Boolean = false

@Composable
fun CalendarXTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    // Paper Signal is the fixed skin for CalendarX Android (theme switcher no longer applies).
    val colors = PaperSignal
    val scheme = cxMaterialScheme(colors, false)
    CompositionLocalProvider(
        LocalCxColors provides colors,
        LocalCxDark provides false,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = cxTypography(),
            content = content,
        )
    }
}

/** Tabular numerals helper used for times and counts (design §2.2). */
val TextStyle.tabular: TextStyle
    get() = copy(fontFeatureSettings = "tnum")