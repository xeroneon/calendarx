package dev.calendarx.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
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

/** Paper Signal palette (MailX/DriveX visual family) — the app is fixed to this skin. */
val PaperInk = Color(0xFF0A0B09)
val Paper = Color(0xFFF0EFE8)
val PaperHi = Color(0xFFFBFAF4)
val PaperDim = Color(0xFFE6E3D7)
val PaperLimeDefault = Color(0xFFC8FF14)

/**
 * The signal accent. Defaults to Paper Signal lime; the Material You accent preference
 * swaps it for an accessible wallpaper-derived bright accent while paper/ink stay fixed.
 * Backed by Compose snapshot state so every direct usage recomposes when it changes.
 */
private val CxAccentState = mutableStateOf(PaperLimeDefault)
val PaperLime: Color get() = CxAccentState.value
internal fun setPaperAccent(color: Color) {
    if (CxAccentState.value != color) CxAccentState.value = color
}
val PaperAlert = Color(0xFFFF5A1F)
val PaperAlertDeep = Color(0xFF9D3110)

/** Die-cut chamfer shapes used across the Paper Signal skin. */
val CxCut = CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 14.dp)
val CxCutSmall = CutCornerShape(topStart = 0.dp, topEnd = 9.dp, bottomEnd = 0.dp, bottomStart = 9.dp)
val CxCutTop = CutCornerShape(topStart = 0.dp, topEnd = 18.dp, bottomEnd = 0.dp, bottomStart = 0.dp)
val CxCutTab = CutCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 9.dp, bottomStart = 0.dp)
val CxCutHero = CutCornerShape(topStart = 0.dp, topEnd = 20.dp, bottomEnd = 0.dp, bottomStart = 20.dp)

/** Theme-dependent tokens; names match the existing design system so screens inherit the skin. */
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
    val dark: Boolean = false,
) {
    /** Full-strength ink outline in Paper; a visible paper outline in Carbon. */
    val inkLine: Color get() = if (text == PaperInk) PaperInk else borderHover
}

val PaperSignal = CxSurfaceColors(
    bg = Paper,
    surface = Paper,
    surfaceHover = PaperDim,
    surfaceActive = Color(0xFFDDD9CB),
    surfaceRaised = PaperHi,
    border = Color(0x330A0B09),
    borderStrong = Color(0x660A0B09),
    borderHover = Color(0x990A0B09),
    text = PaperInk,
    textMuted = Color(0xFF43463E),
    textSubtle = Color(0xFF5F6259),
    textFaint = Color(0xFF8C8F84),
    textInverse = PaperHi,
    overlay = Color(0x8F0A0B09),
    selection = PaperLime,
    accent = PaperInk,
    accentFill = PaperInk,
    onAccent = PaperLime,
    accentSoft = PaperLime,
    accentSoftStrong = Color(0x66C8FF14),
    accentBorder = PaperInk,
    accentOnSoft = PaperInk,
    dangerText = PaperAlertDeep,
    dangerFill = Color(0xFFD63B21),
    dangerSoft = Color(0xFFF6DCD4),
    successText = Color(0xFF3D6B2E),
    warningText = Color(0xFF8A3F12),
    amber = Color(0xFFD64512),
    bannerBg = Color(0xFFFBE6DD),
    bannerBorder = Color(0xFFE7B5A3),
    inputBorder = Color(0x800A0B09),
    mono = Color(0xFF5F6259),
)

/** Paper Signal — Carbon (dark): warm carbon paper, paper ink, full lime signal. */
val CxCarbon = CxSurfaceColors(
    bg = Color(0xFF11120E),
    surface = Color(0xFF11120E),
    surfaceHover = Color(0xFF22251C),
    surfaceActive = Color(0xFF2A2D23),
    surfaceRaised = Color(0xFF1A1C16),
    border = Color(0x29F2F0E7),
    borderStrong = Color(0x57F2F0E7),
    borderHover = Color(0x8AF2F0E7),
    text = Color(0xFFF2F0E7),
    textMuted = Color(0xFFBFC0B8),
    textSubtle = Color(0xFF9E9D96),
    textFaint = Color(0xFF66675F),
    textInverse = PaperInk,
    overlay = Color(0xA6000000),
    selection = PaperLime,
    accent = PaperLime,
    accentFill = PaperLime,
    onAccent = PaperInk,
    accentSoft = PaperLime,
    accentSoftStrong = Color(0x40C8FF14),
    accentBorder = PaperLime,
    accentOnSoft = PaperInk,
    dangerText = Color(0xFFFF8A7D),
    dangerFill = Color(0xFFC93A20),
    dangerSoft = Color(0x29FF6A3D),
    successText = Color(0xFFB9F06A),
    warningText = Color(0xFFFFC857),
    amber = Color(0xFFFFB020),
    bannerBg = Color(0xFF2A1C14),
    bannerBorder = Color(0xFF5A3A26),
    inputBorder = Color(0x80F2F0E7),
    mono = Color(0xCCF2F0E7),
    dark = true,
)

/** Ink board variant for dark canvas regions (Week grid). */
val CxInkBoard = CxSurfaceColors(
    bg = PaperInk,
    surface = PaperInk,
    surfaceHover = Color(0xFF1B1D18),
    surfaceActive = Color(0xFF252820),
    surfaceRaised = Color(0xFF11130F),
    border = Color(0x47FBFAF4),
    borderStrong = Color(0x66FBFAF4),
    borderHover = Color(0x99FBFAF4),
    text = PaperHi,
    textMuted = Color(0xB3FBFAF4),
    textSubtle = Color(0xCCFBFAF4),
    textFaint = Color(0x66FBFAF4),
    textInverse = PaperInk,
    overlay = Color(0x99000000),
    selection = PaperLime,
    accent = PaperLime,
    accentFill = PaperLime,
    onAccent = PaperInk,
    accentSoft = PaperLime,
    accentSoftStrong = Color(0x40C8FF14),
    accentBorder = PaperLime,
    accentOnSoft = PaperInk,
    dangerText = PaperAlert,
    dangerFill = PaperAlert,
    dangerSoft = Color(0x40FF5A1F),
    successText = PaperLime,
    warningText = PaperAlert,
    amber = PaperAlert,
    bannerBg = Color(0xFF2A1C14),
    bannerBorder = Color(0xFF5A3A26),
    inputBorder = Color(0x66FBFAF4),
    mono = Color(0xCCFBFAF4),
    dark = true,
)

/** Light paper palette with the current signal accent (keeps ink surfaces and all text roles). */
fun paperWithAccent(base: CxSurfaceColors, accent: Color): CxSurfaceColors = base.copy(
    selection = accent,
    onAccent = accent,
    accentSoft = accent,
    accentSoftStrong = accent.copy(alpha = 0.40f),
)

/** Carbon dark palette with the current signal accent (inverted lime slabs). */
fun carbonWithAccent(base: CxSurfaceColors, accent: Color): CxSurfaceColors = base.copy(
    selection = accent,
    accent = accent,
    accentFill = accent,
    onAccent = PaperInk,
    accentSoft = accent,
    accentSoftStrong = accent.copy(alpha = 0.25f),
    accentBorder = accent,
    accentOnSoft = PaperInk,
)

/** Ink board palette with the current signal accent (Week header / board). */
fun inkBoardWithAccent(base: CxSurfaceColors, accent: Color): CxSurfaceColors = base.copy(
    selection = accent,
    accent = accent,
    accentFill = accent,
    accentSoft = accent,
    accentSoftStrong = accent.copy(alpha = 0.25f),
    accentBorder = accent,
    successText = accent,
)

val CxLight = PaperSignal
val CxDark = CxCarbon

/** Back-compat alias: `CxColors.light` / `CxColors.dark`. */
object CxColors {
    val light: CxSurfaceColors = CxLight
    val dark: CxSurfaceColors = CxDark
}

val LocalCxColors = staticCompositionLocalOf { CxLight }
val LocalCxDark = staticCompositionLocalOf { false }
/** Snapshot mirror of the active dark theme for non-composable helpers (calendar tone remap). */
internal val CxIsDark = mutableStateOf(false)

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

object CxFonts {
    val sans = FontFamily(
        Font(R.font.archivo, FontWeight.Normal),
        Font(R.font.archivo, FontWeight.Medium),
        Font(R.font.archivo, FontWeight.SemiBold),
        Font(R.font.archivo, FontWeight.Bold),
        Font(R.font.archivo, FontWeight.ExtraBold),
        Font(R.font.archivo, FontWeight.Black),
    )
    val mono = FontFamily(
        Font(R.font.plex_mono_regular, FontWeight.Normal),
        Font(R.font.plex_mono_medium, FontWeight.Medium),
        Font(R.font.plex_mono_semibold, FontWeight.SemiBold),
        Font(R.font.plex_mono_semibold, FontWeight.Bold),
    )
    val display = FontFamily(Font(R.font.anton))
}

/** Typography — Archivo for UI/headings, Anton for numerals, IBM Plex Mono for labels. */
object CxType {
    private val Sans = CxFonts.sans
    private val Mono = CxFonts.mono
    private val Display = CxFonts.display

    val xs = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.02.em,
    )
    val xsMedium = xs.copy(fontWeight = FontWeight.Medium)
    val xsSemi = xs.copy(fontWeight = FontWeight.SemiBold)
    val sm = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 19.sp,
    )
    val smMedium = sm.copy(fontWeight = FontWeight.Medium)
    val smSemi = sm.copy(fontWeight = FontWeight.SemiBold)
    val smTight = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp, lineHeight = 16.sp,
    )
    val md = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp, lineHeight = 21.sp,
    )
    val mdMedium = md.copy(fontWeight = FontWeight.Medium)
    val mdSemi = md.copy(fontWeight = FontWeight.SemiBold)
    val lg = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 23.sp,
    )
    val lgSemi = lg.copy(fontWeight = FontWeight.Bold)
    val xl = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Black,
        fontSize = 26.sp, lineHeight = 28.sp, letterSpacing = (-0.03).em,
    )
    val screenTitle = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Black,
        fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.025).em,
    )
    val sheetTitle = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Black,
        fontSize = 26.sp, lineHeight = 28.sp, letterSpacing = (-0.03).em,
    )
    val overline = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.09.em,
    )
    val tab = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.Medium,
        fontSize = 8.8.sp, lineHeight = 11.sp, letterSpacing = 0.04.em,
    )
    val tabActive = tab.copy(fontWeight = FontWeight.SemiBold)
    val inSpanTime = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.SemiBold,
        fontSize = 9.5.sp, lineHeight = 12.sp,
    )
    val inSpanTitle = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Bold,
        fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = (-0.01).em,
    )
    val inSpanLocation = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 14.sp,
    )
    val taskTag = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.SemiBold,
        fontSize = 8.sp, lineHeight = 11.sp, letterSpacing = 0.06.em,
    )
    val hourLabel = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.Medium,
        fontSize = 10.sp, lineHeight = 12.sp,
    )
    val monthDayNumber = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    val monthWeekday = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.07.em,
    )
    val mono = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp, lineHeight = 15.sp,
    )
    val body = md
    val label = xsMedium
    val button = TextStyle(
        fontFamily = Mono, fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.08.em,
    )
    val emptyTitle = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Black,
        fontSize = 26.sp, lineHeight = 28.sp, letterSpacing = (-0.03).em,
    )
    val lead = sm.copy(color = Color.Unspecified)
    val heading = xl
    val detailLabel = xs
    val detailValue = md
    val display = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Normal,
        fontSize = 100.sp, lineHeight = 84.sp,
    )

    val agendaCaption = TextStyle(
        fontFamily = Sans, fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp, lineHeight = 18.sp,
    )
}

/** Geometry constants (design §10). */
object CxDims {
    val topBar = 54.dp
    val toolRow = 48.dp
    val syncRow = 34.dp
    val offlineBar = 52.dp
    val bottomBar = 72.dp
    val bottomBarItem = 52.dp
    val bottomBarRadius = 0.dp
    val bottomBarMargin = 0.dp
    val bottomBarPad = 4.dp
    val bottomBarLift = 0.dp
    val fab = 54.dp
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
    val spanRadius = 0.dp
    val weekSpanRadius = 0.dp
    val tapCreateMinutes = 30
    val snapMinutes = 15
    val field = 48.dp
    val chip = 36.dp
    val chipHit = 48.dp
    val segmented = 40.dp
    val checkbox = 22.dp
    val checkboxRadius = 0.dp
    val touchTarget = 48.dp
    val iconButton = 48.dp
    val icon = 24.dp
    val cardRadius = 0.dp
    val fieldRadius = 0.dp
    val sheetRadius = 0.dp
    val dialogRadius = 0.dp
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
    val daySwitcherPillR = 0.dp
    val daySwitcherPillPad = 20.dp
    val daySwitcherGap = 4.dp
    val daySwitcherGlyph = 16.dp
    val daySwitcherLabelMax = 180.dp
    val agendaStrip = 28.dp
    val agendaChipH = 20.dp
    val agendaChipRadius = 0.dp
    val agendaChipBar = 2.dp
    val agendaChipMaxW = 236.dp
    val agendaReminderRow = 48.dp
    val agendaReminderMax = 2
    val agendaBlockFloor = 32.dp
    val agendaBlockGap = 2.dp
    val agendaBlockBar = 4.dp
    val agendaBlockPadL = 8.dp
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