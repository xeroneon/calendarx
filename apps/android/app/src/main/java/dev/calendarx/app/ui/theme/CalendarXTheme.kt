package dev.calendarx.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import kotlin.math.pow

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
fun resolveDark(mode: ThemeMode, systemDark: Boolean = isSystemInDarkTheme()): Boolean =
    when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

@Composable
fun CalendarXTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    dynamicAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = resolveDark(mode)
    val context = LocalContext.current
    val accent = remember(dynamicAccent) {
        if (dynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            materialYouAccent(context)
        } else {
            PaperLimeDefault
        }
    }
    SideEffect {
        setPaperAccent(accent)
        if (CxIsDark.value != dark) CxIsDark.value = dark
    }
    val colors = remember(accent, dark) {
        if (dark) carbonWithAccent(CxCarbon, accent) else paperWithAccent(PaperSignal, accent)
    }
    val scheme = remember(colors, dark) { cxMaterialScheme(colors, dark) }
    CompositionLocalProvider(
        LocalCxColors provides colors,
        LocalCxDark provides dark,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = cxTypography(),
            content = content,
        )
    }
}

/**
 * Material You wallpaper accent normalised to a bright signal fill: the hue comes from the
 * dynamic primary, saturation is kept vivid, and luminance is lifted until it reaches 0.30
 * so PaperInk text/icons on accent and the accent on ink both clear WCAG AA (~6.5:1).
 */
private fun materialYouAccent(context: Context): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return PaperLimeDefault
    val seed = dynamicLightColorScheme(context).primary
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (seed.red * 255f).toInt().coerceIn(0, 255),
            (seed.green * 255f).toInt().coerceIn(0, 255),
            (seed.blue * 255f).toInt().coerceIn(0, 255),
        ),
        hsv,
    )
    val hue = hsv[0]
    val sat = hsv[1].coerceIn(0.55f, 0.90f)
    val base = colorFromHsv(hue, sat, 0.96f)
    var accent = base
    var mix = 0f
    while (relativeLuminance(accent) < 0.30f && mix < 1f) {
        mix = (mix + 0.04f).coerceAtMost(1f)
        accent = Color(
            red = base.red + (PaperHi.red - base.red) * mix,
            green = base.green + (PaperHi.green - base.green) * mix,
            blue = base.blue + (PaperHi.blue - base.blue) * mix,
            alpha = 1f,
        )
    }
    return accent
}

private fun colorFromHsv(hue: Float, saturation: Float, value: Float): Color {
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation * 100f, value * 100f))
    return Color(argb)
}

private fun relativeLuminance(c: Color): Float {
    fun channel(v: Float): Float =
        if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * channel(c.red) + 0.7152f * channel(c.green) + 0.0722f * channel(c.blue)
}

/** Tabular numerals helper used for times and counts (design §2.2). */
val TextStyle.tabular: TextStyle
    get() = copy(fontFeatureSettings = "tnum")