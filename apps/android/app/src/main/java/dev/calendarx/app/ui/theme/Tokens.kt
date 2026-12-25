package dev.calendarx.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.R
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/** Theme-dependent tokens from the Android design spec §2.1 (same names as web `--cx-*`). */
@Immutable
data class CxSurfaceColors(
    val bg: Color,
    val surface: Color,
    val surfaceHover: Color,
    val surfaceActive: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val borderHover: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val textFaint: Color,
    val textInverse: Color,
    val overlay: Color,
    val selection: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentSoftStrong: Color,
    val accentBorder: Color,
    val accentOnSoft: Color,
    val dangerText: Color,
    val dangerFill: Color,
    val dangerSoft: Color,
    val successText: Color,
    val warningText: Color,
    val amber: Color,
    val bannerBg: Color,
    val bannerBorder: Color,
    val inputBorder: Color,
    val mono: Color,
)

val CxLight = CxSurfaceColors(
    bg = Color(0xFFFAFAFA),
    surface = Color(0xFFFFFFFF),
    surfaceHover = Color(0xFFF4F4F5),
    surfaceActive = Color(0xFFECEAE9),
    surfaceRaised = Color(0xFFFFFFFF),
    border = Color(0xFFE4E4E7),
    borderStrong = Color(0xFFD4D4D8),
    borderHover = Color(0xFFC4C4C8),
    text = Color(0xFF18181B),
    textMuted = Color(0xFF71717A),
    textSubtle = Color(0xFF52525B),
    textFaint = Color(0xFFA1A1AA),
    textInverse = Color(0xFFFFFFFF),
    overlay = Color(0x7318181B),
    selection = Color(0x336366F1),
    accent = Color(0xFF4F46E5),
    accentFill = Color(0xFF4F46E5),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFEAE9FC),
    accentSoftStrong = Color(0x336366F1),
    accentBorder = Color(0xFFC7CDFF),
    accentOnSoft = Color(0xFF4F46E5),
    dangerText = Color(0xFFB91C1C),
    dangerFill = Color(0xFFDC2626),
    dangerSoft = Color(0x14DC2626),
    successText = Color(0xFF15803D),
    warningText = Color(0xFF92400E),
    amber = Color(0xFFB45309),
    bannerBg = Color(0xFFFEF7EB),
    bannerBorder = Color(0xFFF0D9AE),
    inputBorder = Color(0xFFD4D4D8),
    mono = Color(0xFF52525B),
)

val CxDark = CxSurfaceColors(
    bg = Color(0xFF0A0A0B),
    surface = Color(0xFF18181B),
    surfaceHover = Color(0xFF1F1F22),
    surfaceActive = Color(0xFF26262A),
    surfaceRaised = Color(0xFF222225),
    border = Color(0xFF26262A),
    borderStrong = Color(0xFF333338),
    borderHover = Color(0xFF414146),
    text = Color(0xFFF4F4F5),
    textMuted = Color(0xFFA1A1AA),
    textSubtle = Color(0xFFB8B8BF),
    textFaint = Color(0xFF71717A),
    textInverse = Color(0xFFFFFFFF),
    overlay = Color(0x99000000),
    selection = Color(0x596366F1),
    accent = Color(0xFF818CF8),
    accentFill = Color(0xFF5B5EE6),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFF2B2D43),
    accentSoftStrong = Color(0x38818CF8),
    accentBorder = Color(0xFF3B3F63),
    accentOnSoft = Color(0xFFA5ABFB),
    dangerText = Color(0xFFF87171),
    dangerFill = Color(0xFFDC2626),
    dangerSoft = Color(0x1AF87171),
    successText = Color(0xFF4ADE80),
    warningText = Color(0xFFFBBF24),
    amber = Color(0xFFFBBF24),
    bannerBg = Color(0xFF2A231A),
    bannerBorder = Color(0xFF5A4520),
    inputBorder = Color(0xFF333338),
    mono = Color(0xFFB8B8BF),
)

/** Back-compat alias: `CxColors.light` / `CxColors.dark`. */
object CxColors {
    val light: CxSurfaceColors = CxLight
    val dark: CxSurfaceColors = CxDark
}

val LocalCxColors = staticCompositionLocalOf { CxLight }
val LocalCxDark = staticCompositionLocalOf { false }

/** Accent ramp (web `--cx-accent-25 … 950`). */
object CxAccent {
    val a25 = Color(0xFFF5F6FF)
    val a50 = Color(0xFFEEF0FF)
    val a100 = Color(0xFFE0E4FF)
    val a200 = Color(0xFFC7CDFF)
    val a300 = Color(0xFFA5ABFB)
    val a400 = Color(0xFF818CF8)
    val a500 = Color(0xFF6366F1)
    val a600 = Color(0xFF4F46E5)
    val a700 = Color(0xFF4338CA)
    val a800 = Color(0xFF3730A3)
    val a900 = Color(0xFF312E81)
    val a950 = Color(0xFF1E1B66)
}

object CxSemantic {
    val success = Color(0xFF22C55E)
    val warning = Color(0xFFF59E0B)
    val danger = Color(0xFFEF4444)
    val info = Color(0xFF6366F1)
}

private val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val MonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
)

/** Typography from design §2.2. */
object CxType {
    val xs = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp,
    )
    val xsMedium = xs.copy(fontWeight = FontWeight.Medium)
    val xsSemi = xs.copy(fontWeight = FontWeight.SemiBold)
    val sm = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 20.sp,
    )
    val smMedium = sm.copy(fontWeight = FontWeight.Medium)
    val smSemi = sm.copy(fontWeight = FontWeight.SemiBold)
    val smTight = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 17.sp,
    )
    val md = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp,
    )
    val mdMedium = md.copy(fontWeight = FontWeight.Medium)
    val mdSemi = md.copy(fontWeight = FontWeight.SemiBold)
    val lg = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp,
    )
    val lgSemi = lg.copy(fontWeight = FontWeight.SemiBold)
    val xl = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp,
    )
    val screenTitle = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp,
    )
    val sheetTitle = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp,
    )
    val overline = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.06.em,
    )
    val tab = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 14.sp,
    )
    val tabActive = tab.copy(fontWeight = FontWeight.SemiBold)
    val inSpanTime = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 15.sp,
    )
    val inSpanTitle = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp, lineHeight = 17.sp,
    )
    val inSpanLocation = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 15.sp,
    )
    val taskTag = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.04.em,
    )
    val hourLabel = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 13.sp,
    )
    val monthDayNumber = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    )
    val monthWeekday = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.06.em,
    )
    val mono = TextStyle(
        fontFamily = MonoFamily, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 15.sp,
    )
    val body = md
    val label = xsMedium
    val button = mdSemi
    val emptyTitle = lgSemi
    val lead = sm.copy(color = Color.Unspecified)
    val heading = xl
    val detailLabel = xs
    val detailValue = md

    // XER-910 Agenda day view
    val agendaCaption = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp,
    )
}

/** Geometry constants (design §10). */
object CxDims {
    val topBar = 56.dp
    val toolRow = 48.dp
    val syncRow = 48.dp
    val offlineBar = 52.dp
    val bottomBar = 64.dp
    val bottomBarItem = 52.dp
    val bottomBarRadius = 24.dp
    val bottomBarMargin = 16.dp
    val bottomBarPad = 6.dp
    val bottomBarLift = 12.dp
    val fab = 56.dp
    val fabMargin = 16.dp
    val listRow = 56.dp
    val sectionHeader = 40.dp
    val taskSectionHeader = 36.dp
    val panelHeader = 44.dp
    val panelRow = 52.dp
    val monthWeekdayRow = 24.dp
    val monthCellH = 48.dp
    val monthRows = 6
    val monthDotsMax = 4
    val weekHeader = 44.dp
    val dayHeader = 44.dp
    val alldayStrip = 28.dp
    val weekGutter = 44.dp
    val dayGutter = 48.dp
    val weekHour = 44
    val dayHour = 52
    val dayOriginMinutes = 450
    val weekOriginMinutes = 420
    val spanMinHeight = 32.dp
    val spanRadius = 7.dp
    val weekSpanRadius = 3.dp
    val tapCreateMinutes = 30
    val snapMinutes = 15
    val field = 48.dp
    val chip = 36.dp
    val chipHit = 48.dp
    val segmented = 40.dp
    val checkbox = 22.dp
    val checkboxRadius = 7.dp
    val touchTarget = 48.dp
    val iconButton = 48.dp
    val icon = 24.dp
    val cardRadius = 14.dp
    val fieldRadius = 10.dp
    val sheetRadius = 20.dp
    val dialogRadius = 22.dp
    val dialogWidth = 320.dp
    val sheetMaxWidth = 360.dp
    val errorCardMargin = 12.dp
    val syncStaleMinutes = 30
    val screenGutter = 16.dp
    val sheetPeek = 468.dp

    // XER-910 Agenda day view (design addendum §7; day switcher rev 4)
    val daySwitcherRow = 52.dp
    val daySwitcherArrow = 40.dp
    val daySwitcherPillW = 240.dp
    val daySwitcherPillH = 40.dp
    val daySwitcherPillR = 20.dp
    val daySwitcherPillPad = 20.dp
    val daySwitcherGap = 4.dp
    val daySwitcherGlyph = 16.dp
    val daySwitcherLabelMax = 180.dp
    val agendaStrip = 28.dp
    val agendaChipH = 20.dp
    val agendaChipRadius = 4.dp
    val agendaChipBar = 2.dp
    val agendaChipMaxW = 236.dp
    val agendaReminderRow = 48.dp
    val agendaReminderMax = 2
    val agendaBlockFloor = 32.dp
    val agendaBlockGap = 2.dp
    val agendaBlockBar = 3.dp
    val agendaBlockPadL = 10.dp
    val agendaBlockPadR = 8.dp
    val agendaBlockPadY = 5.dp
    val agendaRailW = 3.dp
    val agendaTierTwo = 44.dp
    val agendaTierThree = 60.dp
    val agendaUnschedMinGap = 56.dp
    val agendaUnschedPad = 8.dp
    val agendaFade = 24.dp
    val agendaSkeletonBlocks = listOf(32.dp, 56.dp, 96.dp)

    // Date picker dialog
    val pickerDayRow = 44.dp
}

/** Motion tokens (design §2.4/§2.5) — web durations 120/150/180 ms and the four beziers. */
object CxMotion {
    const val fast = 120
    const val base = 150
    const val slow = 180
    val easeIn: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val easeOut: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
    val easeInOut: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val easePop: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    // Rev 5 (§7): Agenda day swipe + create-event editor transition. No new colours or dims.
    const val swipeOut = 140 // outgoing day slide, easeIn; swipes use max(80, round(140·(1−|tx|/W)))
    const val swipeIn = 200 // incoming day slide, easeOut
    const val swipeSnap = 180 // cancelled drag snap-back, easeOut
    const val editorIn = 260 // editor slide-up from +H, easeOut
    const val editorOut = 200 // editor slide-down to +H, easeIn
    const val scrimIn = 220 // editor scrim fade-in, easeOut
    const val scrimOut = 180 // editor scrim fade-out, easeIn
    const val swipeCommitFrac = 0.30f // × content width (108 dp at 360)
    const val swipeMaxFrac = 0.35f // × content width, hard clamp (126 dp at 360)
    const val swipeFlingDpPerSec = 600f // velocity commit (dp/s)
    const val swipeAxisRatio = 1.5f // horizontal lock: |dx| > ratio·|dy|
    const val swipeAlphaDrop = 0.45f // content alpha = 1 − drop·|tx|/W
    const val swipeSnapFloor = 80 // min outgoing slide ms for swipes
}

/** Map the Cx palette onto Material 3 so stock pickers/dialogs inherit the design. */
internal fun cxMaterialScheme(c: CxSurfaceColors, dark: Boolean) =
    androidx.compose.material3.darkColorScheme(
        primary = c.accentFill,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.accentOnSoft,
        secondary = c.accent,
        onSecondary = c.onAccent,
        secondaryContainer = c.accentSoft,
        onSecondaryContainer = c.accentOnSoft,
        tertiary = c.accent,
        onTertiary = c.onAccent,
        background = c.surface,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surfaceHover,
        onSurfaceVariant = c.textMuted,
        surfaceContainerLowest = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surfaceRaised,
        surfaceContainerHigh = c.surfaceRaised,
        surfaceContainerHighest = c.surfaceRaised,
        outline = c.borderStrong,
        outlineVariant = c.border,
        error = c.dangerFill,
        onError = Color.White,
        scrim = c.overlay,
    ).let { scheme ->
        if (dark) scheme
        else androidx.compose.material3.lightColorScheme(
            primary = c.accentFill,
            onPrimary = c.onAccent,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.accentOnSoft,
            secondary = c.accent,
            onSecondary = c.onAccent,
            secondaryContainer = c.accentSoft,
            onSecondaryContainer = c.accentOnSoft,
            tertiary = c.accent,
            onTertiary = c.onAccent,
            background = c.surface,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceVariant = c.surfaceHover,
            onSurfaceVariant = c.textMuted,
            surfaceContainerLowest = c.surface,
            surfaceContainerLow = c.surface,
            surfaceContainer = c.surfaceRaised,
            surfaceContainerHigh = c.surfaceRaised,
            surfaceContainerHighest = c.surfaceRaised,
            outline = c.borderStrong,
            outlineVariant = c.border,
            error = c.dangerFill,
            onError = Color.White,
            scrim = c.overlay,
        )
    }

internal fun cxTypography(): Typography = Typography(
    bodyLarge = CxType.md,
    bodyMedium = CxType.sm,
    bodySmall = CxType.xs,
    titleLarge = CxType.screenTitle,
    titleMedium = CxType.lgSemi,
    titleSmall = CxType.mdSemi,
    labelLarge = CxType.mdSemi,
    labelMedium = CxType.smMedium,
    labelSmall = CxType.xsMedium,
)
