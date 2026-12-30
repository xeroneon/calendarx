package dev.calendarx.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.SyncLabels
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.theme.CxCut
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxCutTab
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxFonts
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.CxIsDark
import dev.calendarx.app.ui.theme.Paper
import dev.calendarx.app.ui.theme.PaperAlert
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime

@Composable
fun CxIconButton(
    icon: CxIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalCxColors.current.text,
    enabled: Boolean = true,
    iconSize: Int = 24,
) {
    val c = LocalCxColors.current
    // Paper Signal masthead buttons: a 36dp ink-outlined paper square inside a 48dp target.
    val iconTint = if (!enabled) c.textFaint else if (tint == c.textMuted || tint == c.textSubtle) c.text else tint
    Box(
        modifier = modifier
            .size(CxDims.iconButton)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CxCutSmall)
                .background(c.surfaceRaised)
                .border(1.dp, c.borderStrong, CxCutSmall),
            contentAlignment = Alignment.Center,
        ) {
            CxIconView(icon, tint = iconTint, size = (iconSize - 3).coerceAtLeast(14).dp)
        }
    }
}

@Composable
fun CxBrandMark(size: androidx.compose.ui.unit.Dp = 32.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        // Paper Daylight Rail (same mark as the launcher icon and web favicon), 108-unit grid.
        val s = this.size.width / 108f
        val tile = Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, 108f, 108f), CornerRadius(24f, 24f)))
        }
        fun poly(vararg pts: Pair<Float, Float>): Path = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) lineTo(pts[i].first, pts[i].second)
            close()
        }
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            clipPath(tile) {
                drawRect(Paper, Offset.Zero, Size(108f, 108f))
                drawPath(poly(108f to 12f, 108f to 108f, 12f to 108f), PaperLime)
                // hour rail + ticks
                drawRect(PaperInk, Offset(37.4f, 26f), Size(5.6f, 56f))
                drawRect(PaperInk, Offset(29.5f, 32.5f), Size(5.6f, 4f))
                drawRect(PaperInk, Offset(29.5f, 45.4f), Size(5.6f, 4f))
                drawRect(PaperInk, Offset(29.5f, 70.5f), Size(5.6f, 4f))
                // ghost later event
                val ghost = poly(47f to 67.5f, 65.4f to 67.5f, 69f to 71.1f, 69f to 79f, 50.6f to 79f, 47f to 75.4f)
                drawPath(ghost, PaperHi)
                drawPath(ghost, PaperInk, style = Stroke(width = 1.8f))
                // event ticket: ink hard shadow + paper card
                drawPath(poly(49f to 39.2f, 75.8f to 39.2f, 80f to 43.4f, 80f to 55.8f, 53.2f to 55.8f, 49f to 51.6f), PaperInk)
                val card = poly(46f to 36.8f, 72.8f to 36.8f, 77f to 41f, 77f to 53.4f, 50.2f to 53.4f, 46f to 49.2f)
                drawPath(card, PaperHi)
                drawPath(card, PaperInk, style = Stroke(width = 2f))
                drawRect(PaperInk, Offset(52f, 41.8f), Size(18f, 4.4f))
                drawRect(PaperInk.copy(alpha = 0.6f), Offset(52f, 48.4f), Size(10f, 2.6f))
                drawRect(PaperLime, Offset(69f, 41.8f), Size(4.6f, 4.4f))
                // now line + dot
                drawRect(PaperInk, Offset(29.5f, 58.4f), Size(51f, 4.2f))
                drawCircle(PaperHi, radius = 5.8f, center = Offset(40.6f, 60.5f))
                drawCircle(PaperInk, radius = 5.8f, center = Offset(40.6f, 60.5f), style = Stroke(width = 2.2f))
            }
        }
    }
}

/** Top bar — Paper Signal masthead on paper with an ink rule. */
@Composable
fun CxTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: CxIcon? = null,
    navigationDescription: String = Copy.BACK,
    onNavigation: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CxDims.topBar)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null && onNavigation != null) {
                CxIconButton(navigationIcon, navigationDescription, onNavigation)
                Spacer(Modifier.width(6.dp))
            } else {
                CxBrandMark(32.dp)
                Spacer(Modifier.width(8.dp))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = CxFonts.sans,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        lineHeight = 23.sp,
                        letterSpacing = (-0.025).em,
                    ),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle.uppercase(),
                        style = CxType.xs.copy(fontWeight = FontWeight.SemiBold, fontSize = 9.8.sp, lineHeight = 12.sp, letterSpacing = 0.07.em),
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.text))
    }
}

/** Row 2 tool row — cut paper calendar chip + ink TODAY stamp. */
@Composable
fun CxToolRow(
    calendarName: String,
    calendarColor: String?,
    onToday: () -> Unit,
    onCalendar: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    calendarClickable: Boolean = true,
) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.toolRow)
            .background(c.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(CxCutSmall)
                .background(PaperInk)
                .border(1.dp, c.borderStrong, CxCutSmall)
                .clickable(role = Role.Button, onClick = onToday)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                Copy.TODAY.uppercase(),
                style = CxType.xsSemi.copy(fontSize = 9.2.sp, letterSpacing = 0.06.em),
                color = PaperLime,
            )
        }
        Spacer(Modifier.width(6.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(CxCutSmall)
                .background(c.surfaceRaised)
                .border(1.dp, c.borderStrong, CxCutSmall)
                .then(
                    if (calendarClickable) Modifier.clickable(role = Role.Button, onClick = onCalendar)
                    else Modifier
                )
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .background(parseCxColor(calendarColor) ?: PaperLime)
                    .border(1.dp, c.borderStrong),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                calendarName.uppercase(),
                style = CxType.xsSemi.copy(fontSize = 9.2.sp, letterSpacing = 0.05.em),
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (calendarClickable) {
                CxIconView(CxIcon.CHEVRON_DOWN, tint = c.text, size = 14.dp)
            }
        }
        CxIconButton(
            CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings,
            modifier = Modifier.padding(start = 2.dp),
            tint = c.textMuted, iconSize = 22,
        )
    }
}

enum class SyncTone { FRESH, STALE, SYNCING, ERROR }

/** Status slot — compact mono sync line on paper (34 dp). */
@Composable
fun CxSyncRow(
    label: String,
    tone: SyncTone,
    onRefresh: () -> Unit,
    refreshing: Boolean = false,
) {
    val c = LocalCxColors.current
    val accent = when (tone) {
        SyncTone.FRESH -> c.text
        SyncTone.STALE -> c.warningText
        SyncTone.SYNCING -> c.text
        SyncTone.ERROR -> c.dangerText
    }
    val bg = when (tone) {
        SyncTone.STALE -> c.bannerBg
        SyncTone.ERROR -> c.dangerSoft
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.syncRow)
            .background(bg)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(if (tone == SyncTone.FRESH) PaperLime else accent)
                .border(1.dp, c.borderStrong),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            label.uppercase(),
            style = CxType.xs.copy(fontSize = 9.4.sp, lineHeight = 12.sp, letterSpacing = 0.06.em, fontWeight = FontWeight.Medium),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (refreshing) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = c.text,
                    strokeWidth = 2.dp,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(role = Role.Button, onClick = onRefresh)
                    .semantics { contentDescription = Copy.REFRESH_CD },
                contentAlignment = Alignment.Center,
            ) {
                CxIconView(CxIcon.REFRESH, tint = c.text, size = 15.dp)
            }
        }
    }
}

/** Offline bar (52 dp, surfaceHover fill + hairline). */
@Composable
fun CxOfflineBar(line1: String, line2: String, onRefresh: () -> Unit) {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surfaceHover)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CxDims.offlineBar)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CxIconView(CxIcon.WIFI_OFF, tint = c.amber, size = 18.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(line1, style = CxType.xsSemi, color = c.text)
                Text(line2, style = CxType.xs.copy(fontSize = 11.5.sp), color = c.textSubtle)
            }
            CxIconButton(CxIcon.REFRESH, Copy.REFRESH_CD, onRefresh, tint = c.textMuted, iconSize = 18)
        }
        HorizontalDivider(color = c.border, thickness = 1.dp)
    }
}

/** Error card for read failures (E3). */
@Composable
fun CxErrorCard(
    message: String,
    onRetry: () -> Unit,
    onSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val shape = CxCutSmall
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CxDims.errorCardMargin, vertical = 6.dp)
            .clip(shape)
            .background(c.bannerBg)
            .border(1.dp, c.bannerBorder, shape)
            .semantics {
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(c.amber),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CxIconView(CxIcon.ALERT, tint = c.amber, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        Copy.ERROR_TITLE,
                        style = CxType.mdSemi,
                        color = c.text,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    message,
                    style = CxType.mono,
                    color = c.mono,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    Copy.ERROR_HINT,
                    style = CxType.xs.copy(lineHeight = 17.sp),
                    color = c.textSubtle,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSettings != null) {
                        CxTextAction(Copy.SETTINGS, onSettings)
                    }
                    CxTextAction(Copy.RETRY, onRetry)
                }
            }
        }
    }
}

@Composable
fun CxTextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalCxColors.current.accent,
    enabled: Boolean = true,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CxCutSmall)
            .background(c.surfaceRaised)
            .border(1.dp, if (enabled) c.borderStrong else c.border, CxCutSmall)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            style = CxType.xsSemi.copy(fontSize = 9.2.sp, letterSpacing = 0.06.em),
            color = if (enabled) color else c.textFaint,
            maxLines = 1,
        )
    }
}

@Composable
fun CxPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CxCutSmall)
            .background(if (enabled) c.accentFill else c.surfaceActive)
            .border(1.dp, if (enabled) c.accentBorder else c.border, CxCutSmall)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            style = CxType.button,
            color = if (enabled) c.onAccent else c.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun CxSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CxCutSmall)
            .background(c.surfaceRaised)
            .border(1.dp, if (enabled) c.borderStrong else c.border, CxCutSmall)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            style = CxType.button,
            color = if (enabled) c.text else c.textFaint,
            textAlign = TextAlign.Center,
        )
    }
}

/** Hoisted so the highlight keeps its position across tab-screen swaps and can animate. */
class TabIndicatorState(startIndex: Int = 0) {
    val progress = Animatable(startIndex.toFloat())
}

val LocalTabIndicator = staticCompositionLocalOf<TabIndicatorState?> { null }

/** Bottom navigation — ink bar with lime top rule and a lime cut active tab. */
@Composable
fun CxBottomBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val tabs = Tab.entries
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PaperInk)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(Modifier.fillMaxWidth().height(CxDims.bottomBar).background(PaperInk)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(PaperLime),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 6.dp, top = 3.dp, bottom = 10.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp)
                        .then(
                            if (active) Modifier.clip(CxCutTab).background(PaperLime)
                            else Modifier
                        )
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .semantics { contentDescription = tab.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CxIconView(
                            tabIcon(tab),
                            tint = if (active) PaperInk else PaperHi.copy(alpha = 0.82f),
                            size = 20.dp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tab.label.uppercase(),
                            style = if (active) CxType.tabActive else CxType.tab,
                            color = if (active) PaperInk else PaperHi.copy(alpha = 0.82f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        }
    }
}

private fun tabIcon(tab: Tab): CxIcon = when (tab) {
    Tab.AGENDA -> CxIcon.LIST
    Tab.MONTH -> CxIcon.CALENDAR
    Tab.WEEK -> CxIcon.COLUMNS
    Tab.TASKS -> CxIcon.CHECKBOX
}

@Composable
fun CxFab(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(CxMotion.fast),
        label = "fabScale",
    )
    Box(
        modifier = modifier
            .size(CxDims.fab)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val r = size.minDimension / 2f
                drawCircle(PaperInk, radius = r - 1.5.dp.toPx(), center = Offset(size.width / 2f + 3.dp.toPx(), size.height / 2f + 3.dp.toPx()))
            }
            .clip(CircleShape)
            .background(PaperLime)
            .border(1.5.dp, PaperInk, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        CxIconView(CxIcon.PLUS, tint = PaperInk, size = 24.dp)
    }
}

@Composable
fun CxCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalCxColors.current
    val shape = CxCutSmall
    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(CxDims.checkbox)
                .clip(shape)
                .background(if (checked) PaperLime else c.surfaceRaised)
                .border(if (checked) 1.5.dp else 1.5.dp, if (checked) PaperInk else c.borderHover, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                CxIconView(CxIcon.CHECK, tint = PaperInk, size = 14.dp)
            }
        }
    }
}

/** Empty block used after a successful read (never for failures). */
@Composable
fun CxEmptyBlock(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
    icon: CxIcon? = null,
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            CxIconView(icon, tint = c.textMuted, size = 32.dp)
            Spacer(Modifier.height(8.dp))
        }
        Text(title, style = CxType.emptyTitle, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = CxType.sm, color = c.textMuted, textAlign = TextAlign.Center)
        if (ctaLabel != null && onCta != null) {
            Spacer(Modifier.height(16.dp))
            CxPrimaryButton(ctaLabel, onCta, modifier = Modifier.width(132.dp))
        }
    }
}

@Composable
fun CxNoticeBar(text: String, modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(c.surfaceHover)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = CxType.xs, color = c.textSubtle)
    }
}

@Composable
fun CxShimmer(modifier: Modifier = Modifier, corner: Int = 6) {
    val c = LocalCxColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "shimmerAlpha",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner.dp))
            .background(c.surfaceHover)
            .alpha(alpha),
    )
}

@Composable
fun CxSectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.sectionHeader)
            .background(c.surface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = CxType.smSemi,
            color = c.text,
            modifier = Modifier.semantics { heading() },
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(subtitle, style = CxType.xs, color = c.textMuted)
        }
    }
}

@Composable
fun CxDivider(color: Color = LocalCxColors.current.border) {
    HorizontalDivider(color = color, thickness = 1.dp)
}

/** Selected chip/segment style using surface + hairline (no M3 tonal elevation). */
@Composable
fun CxSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.segmented)
            .background(c.surfaceHover)
            .padding(3.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = CxDims.segmented - 6.dp)
                    .clip(CxCutSmall)
                    .background(if (selected) PaperLime else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(1.dp, PaperInk, CxCutSmall)
                        else Modifier
                    )
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.uppercase(),
                    style = if (selected) CxType.xsSemi else CxType.xsMedium,
                    color = if (selected) PaperInk else c.textMuted,
                )
            }
        }
    }
}

/** Parse a server color string (`#RRGGBB` / `#RGB`) into a Compose Color, or null. */
fun parseCxColor(raw: String?): Color? {
    val text = raw?.trim()?.removePrefix("#") ?: return null
    return try {
        val parsed = when (text.length) {
            6 -> Color(0xFF000000 or text.toLong(16))
            8 -> Color(text.toLong(16))
            3 -> {
                val r = text[0].digitToInt(16)
                val g = text[1].digitToInt(16)
                val b = text[2].digitToInt(16)
                Color(0xFF000000 or ((r * 17).toLong() shl 16) or ((g * 17).toLong() shl 8) or (b * 17).toLong())
            }
            else -> null
        }
        parsed?.let { paperTone(it, text) }
    } catch (_: Exception) {
        null
    }
}

/** Remap arbitrary server calendar colours into the Paper Signal ink/lime/alert trio. */
private fun paperTone(color: Color, raw: String): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255),
        ),
        hsv,
    )
    val hue = hsv[0]
    val sat = hsv[1]
    val neutral = if (CxIsDark.value) Color(0xFFF2F0E7) else PaperInk
    return when {
        sat < 0.14f -> neutral
        hue < 55f || hue >= 320f -> PaperAlert
        hue < 190f -> PaperLime
        else -> if (kotlin.math.abs(raw.hashCode()) % 2 == 0) PaperLime else neutral
    }
}

/** Mix a server calendar colour into the surface for soft span fills (design §2.1). */
fun softFill(base: Color, surface: Color, fraction: Float): Color = Color(
    red = surface.red + (base.red - surface.red) * fraction,
    green = surface.green + (base.green - surface.green) * fraction,
    blue = surface.blue + (base.blue - surface.blue) * fraction,
    alpha = 1f,
)

@Composable
fun CxSyncLabelText(lastSyncedAt: Long?, now: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    return SyncLabels.label(lastSyncedAt, now, zone)
}

@Suppress("unused")
private val unusedSpImport = CxDims.syncRow