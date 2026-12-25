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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.sp
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.SyncLabels
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors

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
    Box(
        modifier = modifier
            .size(CxDims.iconButton)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        CxIconView(icon, tint = tint, size = iconSize.dp)
    }
}

/** Top bar row 1 (56 dp + status inset). */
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
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null && onNavigation != null) {
                CxIconButton(navigationIcon, navigationDescription, onNavigation)
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Text(
                    title,
                    style = CxType.screenTitle,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = CxType.xs,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

/** Row 2 tool row on Month / Week / Day (48 dp). */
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
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = CxDims.chipHit)
                .clip(RoundedCornerShape(9.dp))
                .clickable(role = Role.Button, onClick = onToday)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .height(CxDims.chip)
                    .width(56.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surfaceHover),
                contentAlignment = Alignment.Center,
            ) {
                Text(Copy.TODAY, style = CxType.smMedium, color = c.text)
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = CxDims.chipHit)
                .clip(RoundedCornerShape(9.dp))
                .then(
                    if (calendarClickable) Modifier.clickable(role = Role.Button, onClick = onCalendar)
                    else Modifier
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(parseCxColor(calendarColor) ?: c.accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                calendarName,
                style = CxType.smMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (calendarClickable) {
                CxIconView(CxIcon.CHEVRON_DOWN, tint = c.textMuted, size = 16.dp)
            }
        }
        CxIconButton(
            CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings,
            modifier = Modifier.padding(end = 4.dp),
            tint = c.textMuted, iconSize = 22,
        )
    }
}

enum class SyncTone { FRESH, STALE, SYNCING, ERROR }

/** Status slot: sync freshness row (48 dp). */
@Composable
fun CxSyncRow(
    label: String,
    tone: SyncTone,
    onRefresh: () -> Unit,
    refreshing: Boolean = false,
) {
    val c = LocalCxColors.current
    val pillBg = when (tone) {
        SyncTone.FRESH -> c.surfaceHover
        SyncTone.STALE -> c.bannerBg
        SyncTone.SYNCING -> c.accentSoft
        SyncTone.ERROR -> c.dangerSoft
    }
    val pillFg = when (tone) {
        SyncTone.FRESH -> c.textSubtle
        SyncTone.STALE -> c.warningText
        SyncTone.SYNCING -> c.accentOnSoft
        SyncTone.ERROR -> c.dangerText
    }
    val statusIcon = when (tone) {
        SyncTone.FRESH -> CxIcon.CHECK
        SyncTone.STALE -> CxIcon.CLOCK
        SyncTone.SYNCING -> CxIcon.REFRESH
        SyncTone.ERROR -> CxIcon.ALERT
    }
    val iconTint = if (tone == SyncTone.FRESH) c.successText else pillFg
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CxDims.syncRow)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(pillBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxIconView(statusIcon, tint = iconTint, size = 14.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        label,
                        style = CxType.xsMedium,
                        color = pillFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (refreshing) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = c.accent,
                        strokeWidth = 2.dp,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onRefresh)
                        .semantics { contentDescription = Copy.REFRESH_CD },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(c.surfaceHover),
                        contentAlignment = Alignment.Center,
                    ) {
                        CxIconView(CxIcon.REFRESH, tint = c.textSubtle, size = 17.dp)
                    }
                }
            }
        }
        HorizontalDivider(color = c.border, thickness = 1.dp)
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
    val shape = RoundedCornerShape(10.dp)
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
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = CxType.smSemi, color = if (enabled) color else LocalCxColors.current.textFaint)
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) c.accentFill else c.surfaceActive)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = CxType.mdSemi,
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
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, c.borderStrong, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = CxType.mdSemi, color = c.text, textAlign = TextAlign.Center)
    }
}

/** Hoisted so the highlight keeps its position across tab-screen swaps and can animate. */
class TabIndicatorState(startIndex: Int = 0) {
    val progress = Animatable(startIndex.toFloat())
}

val LocalTabIndicator = staticCompositionLocalOf<TabIndicatorState?> { null }

/** Floating bottom navigation: a pill lifted off the inset with a sliding accent highlight. */
@Composable
fun CxBottomBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    val shape = RoundedCornerShape(CxDims.bottomBarRadius)
    val tabs = Tab.entries
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val fallbackState = remember { TabIndicatorState() }
    val indicatorState = LocalTabIndicator.current ?: fallbackState
    LaunchedEffect(indicatorState, selectedIndex) {
        indicatorState.progress.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    val indicator = indicatorState.progress.value
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                start = CxDims.bottomBarMargin,
                end = CxDims.bottomBarMargin,
                bottom = CxDims.bottomBarLift,
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(CxDims.bottomBar)
                .shadow(elevation = 14.dp, shape = shape)
                .clip(shape)
                .background(c.surfaceRaised.copy(alpha = 0.96f))
                .border(1.dp, c.border, shape)
                .selectableGroup(),
        ) {
            val itemWidth = maxWidth / tabs.size
            Box(
                modifier = Modifier
                    .offset(
                        x = itemWidth * indicator + CxDims.bottomBarPad,
                        y = CxDims.bottomBarPad,
                    )
                    .width(itemWidth - CxDims.bottomBarPad * 2)
                    .height(CxDims.bottomBarItem)
                    .clip(RoundedCornerShape(CxDims.bottomBarItem / 2))
                    .background(c.accentSoft),
            )
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val active = tab == selected
                    val activation = (1f - kotlin.math.abs(indicator - index)).coerceIn(0f, 1f)
                    val tint = lerp(c.textMuted, c.accent, activation)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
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
                            CxIconView(tabIcon(tab), tint = tint, size = 21.dp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tab.label,
                                style = if (active) CxType.tabActive else CxType.tab,
                                color = tint,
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
    val c = LocalCxColors.current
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
            .clip(RoundedCornerShape(18.dp))
            .background(c.accentFill)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        CxIconView(CxIcon.PLUS, tint = c.onAccent, size = 26.dp)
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
    val shape = RoundedCornerShape(7.dp)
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
                .then(
                    if (checked) Modifier.background(c.accentFill)
                    else Modifier.border(1.5.dp, c.borderHover, shape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                CxIconView(CxIcon.CHECK, tint = c.onAccent, size = 14.dp)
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
            .clip(RoundedCornerShape(10.dp))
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) c.surface else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(1.dp, c.border, RoundedCornerShape(8.dp))
                        else Modifier
                    )
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = if (selected) CxType.smSemi else CxType.smMedium,
                    color = if (selected) c.text else c.textMuted,
                )
            }
        }
    }
}

/** Parse a server color string (`#RRGGBB` / `#RGB`) into a Compose Color, or null. */
fun parseCxColor(raw: String?): Color? {
    val text = raw?.trim()?.removePrefix("#") ?: return null
    return try {
        when (text.length) {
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
    } catch (_: Exception) {
        null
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
