package dev.calendarx.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ScrollState
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.DayAgenda
import dev.calendarx.app.domain.DayBlock
import dev.calendarx.app.domain.DayBlockTier
import dev.calendarx.app.domain.DayItem
import dev.calendarx.app.domain.DayReminder
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.LocalCxDark
import dev.calendarx.app.ui.theme.tabular
import java.time.LocalDate
import java.util.Locale

// ── Colours (§3.5) ──────────────────────────────────────────────────────────

@Composable
private fun blockFill(calendarColor: String?): Color {
    val c = LocalCxColors.current
    val dark = LocalCxDark.current
    val base = parseCxColor(calendarColor) ?: return c.accentSoft
    return softFill(base, c.surface, if (dark) 0.18f else 0.14f)
}

@Composable
private fun blockBar(calendarColor: String?): Color {
    val c = LocalCxColors.current
    val dark = LocalCxDark.current
    val base = parseCxColor(calendarColor) ?: c.accent
    if (!dark) return base
    val surface = Color(0xFF18181B)
    val l1 = base.luminance()
    val l2 = surface.luminance()
    val ratio = (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
    if (ratio >= 3f) return base
    val lift = Color(0xFFF4F4F5)
    return Color(
        red = base.red + (lift.red - base.red) * 0.35f,
        green = base.green + (lift.green - base.green) * 0.35f,
        blue = base.blue + (lift.blue - base.blue) * 0.35f,
        alpha = base.alpha,
    )
}

// ── All-day strip (§3.6) ────────────────────────────────────────────────────

@Composable
fun AllDayStrip(
    items: List<DayItem>,
    onOpen: (DayItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CxDims.agendaStrip)
            .background(c.surfaceHover),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .fillMaxHeight()
                    .padding(start = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    Copy.ALL_DAY,
                    style = CxType.xs.copy(fontWeight = FontWeight.Normal, lineHeight = 15.sp),
                    color = c.textMuted,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val bar = blockBar(item.calendarColor)
                    Row(
                        modifier = Modifier
                            .height(CxDims.agendaChipH)
                            .widthIn(max = CxDims.agendaChipMaxW)
                            .clip(RoundedCornerShape(CxDims.agendaChipRadius))
                            .background(c.accentSoft)
                            .clickable(role = Role.Button) { onOpen(item) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${item.title}, all day. Open details"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(CxDims.agendaChipBar)
                                .fillMaxHeight()
                                .background(bar),
                        )
                        Text(
                            item.title,
                            style = CxType.xs.copy(fontSize = 11.5.sp, lineHeight = 20.sp),
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(c.border),
        )
    }
}

// ── Reminder rows (§3.7) ────────────────────────────────────────────────────

@Composable
fun ReminderRow(
    reminder: DayReminder,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val view = LocalView.current
    val timeLabel = reminder.dueMinute?.let { m ->
        "%02d:%02d".format(Locale.US, m / 60, m % 60)
    } ?: Copy.AGENDA_ANYTIME
    val rowDescription = buildString {
        append(timeLabel)
        append(", ")
        append(reminder.title)
        append(", reminder")
        if (reminder.completed) append(", completed")
    }
    val toggle = {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.LONG_PRESS,
        )
        onToggle()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CxDims.agendaReminderRow)
            .background(c.surface),
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(8.dp))
            CxCheckbox(
                checked = reminder.completed,
                onToggle = toggle,
                contentDescription = if (reminder.completed) {
                    "Mark ${reminder.title} not complete"
                } else {
                    "Mark ${reminder.title} complete"
                },
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClickLabel = "Open details", onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = rowDescription
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(58.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(timeLabel, style = CxType.xs.tabular, color = c.textMuted, maxLines = 1)
                }
                Text(
                    reminder.title,
                    style = CxType.md,
                    color = if (reminder.completed) c.textMuted else c.text,
                    textDecoration = if (reminder.completed) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    Copy.AGENDA_REMINDER_TAG,
                    style = CxType.taskTag,
                    color = if (reminder.completed) c.textMuted else c.accent,
                )
                Spacer(Modifier.width(16.dp))
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(c.border),
        )
    }
}

@Composable
fun ReminderOverflowRow(
    count: Int,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CxDims.agendaReminderRow)
            .background(c.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(role = Role.Button, onClick = onMore)
                .semantics {
                    contentDescription = "Show $count more reminders"
                }
                .padding(start = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                Copy.agendaMoreReminders(count),
                style = CxType.smSemi.copy(lineHeight = 16.sp),
                color = c.accent,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(c.border),
        )
    }
}

// ── Timeline blocks (§3.5) ──────────────────────────────────────────────────

@Composable
fun AgendaBlock(
    block: DayBlock,
    heightDp: Int,
    is24: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val locale = Locale.getDefault()
    val fontScale = LocalDensity.current.fontScale
    val tier = DayAgenda.tierFor(heightDp, fontScale)
    val fill = blockFill(block.calendarColor)
    val bar = blockBar(block.calendarColor)
    val radius = CxDims.spanRadius
    val shape = RoundedCornerShape(
        topStart = if (block.startsBeforeDay) 0.dp else radius,
        topEnd = if (block.startsBeforeDay) 0.dp else radius,
        bottomStart = if (block.continuesAfterDay) 0.dp else radius,
        bottomEnd = if (block.continuesAfterDay) 0.dp else radius,
    )
    val description = DayAgenda.blockA11yLabel(block, is24, locale)
    Box(
        modifier = modifier
            .height(heightDp.dp)
            .clip(shape)
            .background(fill)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                onClick(label = "Open details") {
                    onOpen()
                    true
                }
            },
    ) {
        Box(
            Modifier
                .width(CxDims.agendaBlockBar)
                .fillMaxHeight()
                .background(bar),
        )
        when (tier) {
            DayBlockTier.ONE_LINE -> Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = CxDims.agendaBlockBar + CxDims.agendaBlockPadL,
                        end = CxDims.agendaBlockPadR,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    DayAgenda.tierOneTimeLabel(block.startMin, block.endMin, is24, locale),
                    style = CxType.inSpanTime.tabular,
                    color = c.accentOnSoft,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    block.title,
                    style = CxType.inSpanTitle,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DayBlockTier.TWO_LINE -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = CxDims.agendaBlockBar + CxDims.agendaBlockPadL,
                        end = CxDims.agendaBlockPadR,
                        top = CxDims.agendaBlockPadY,
                        bottom = CxDims.agendaBlockPadY,
                    ),
            ) {
                Text(
                    DayAgenda.formatTimeLabel(block.startMin, block.endMin, is24, locale),
                    style = CxType.inSpanTime.tabular,
                    color = c.accentOnSoft,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    block.title,
                    style = CxType.inSpanTitle,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DayBlockTier.THREE_LINE -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = CxDims.agendaBlockBar + CxDims.agendaBlockPadL,
                        end = CxDims.agendaBlockPadR,
                        top = CxDims.agendaBlockPadY,
                        bottom = CxDims.agendaBlockPadY,
                    ),
            ) {
                Text(
                    DayAgenda.formatTimeLabel(block.startMin, block.endMin, is24, locale),
                    style = CxType.inSpanTime.tabular,
                    color = c.accentOnSoft,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    block.title,
                    style = CxType.inSpanTitle,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    DayAgenda.secondaryText(block),
                    style = CxType.inSpanLocation,
                    color = c.textSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TimelineRail(modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .width(CxDims.agendaRailW)
            .fillMaxHeight()
            .background(c.surfaceActive),
    )
}

@Composable
fun UnscheduledCaption(
    minutes: Int,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Text(
        Copy.agendaUnscheduledCaption(minutes),
        style = CxType.agendaCaption,
        color = c.textMuted,
        modifier = modifier,
    )
}

@Composable
fun AgendaTimeline(
    day: DayAgenda,
    viewed: LocalDate,
    T: Int,
    is24: Boolean,
    scrollState: ScrollState,
    onOpen: (DayBlock) -> Unit,
    onPrevDay: (() -> Unit)? = null,
    onNextDay: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val layout = remember(day.blocks, T) {
        DayAgenda.layoutTimeline(T, day.blocks.map { it.durationMin })
    }
    val currentOpen by rememberUpdatedState(onOpen)
    val locale = Locale.getDefault()
    val announcement = remember(day, locale) { DayAgenda.dayAnnouncement(day, locale) }
    val unscheduled = remember(day.blocks) {
        DayAgenda.unscheduledMinutes(day.blocks.map { it.startMin to it.endMin })
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = announcement
                if (onPrevDay != null || onNextDay != null) {
                    customActions = listOf(
                        CustomAccessibilityAction("Previous day") { onPrevDay?.invoke(); true },
                        CustomAccessibilityAction("Next day") { onNextDay?.invoke(); true },
                    )
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(layout.contentHeight.dp)
                    .pointerInput(layout, day.blocks, viewed) {
                        detectTapGestures { offset ->
                            val xDp = offset.x / density
                            val yDp = offset.y / density
                            val widthDp = size.width / density
                            if (xDp < 16f || xDp > widthDp - 16f) return@detectTapGestures
                            val index = DayAgenda.blockAt(layout, yDp)
                            if (index != null && index in day.blocks.indices) {
                                currentOpen(day.blocks[index])
                            }
                        }
                    },
            ) {
                TimelineRail(
                    modifier = Modifier
                        .offset(x = 16.dp)
                        .height(layout.contentHeight.dp),
                )
                day.blocks.forEachIndexed { index, block ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = layout.tops[index].dp)
                            .padding(start = 16.dp, end = 16.dp),
                    ) {
                        AgendaBlock(
                            block = block,
                            heightDp = layout.heights[index],
                            is24 = is24,
                            onOpen = { currentOpen(block) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (layout.leftover >= CxDims.agendaUnschedMinGap.value.toInt() && day.blocks.isNotEmpty()) {
                    UnscheduledCaption(
                        minutes = unscheduled,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 29.dp, bottom = CxDims.agendaUnschedPad),
                    )
                }
            }
        }
        if (layout.scrolls && layout.contentHeight > T) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(CxDims.agendaFade)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.surface))),
            )
        }
    }
}

// ── Empty / out-of-window / skeleton ────────────────────────────────────────

@Composable
fun DayEmptyBlock(
    collectionsMissing: Boolean,
    onNewEvent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            Copy.AGENDA_EMPTY_TITLE,
            style = CxType.emptyTitle,
            color = c.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (collectionsMissing) Copy.ZERO_COLLECTIONS_BODY else Copy.AGENDA_EMPTY_BODY,
            style = CxType.sm.copy(lineHeight = 19.sp),
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        if (!collectionsMissing) {
            Spacer(Modifier.height(14.dp))
            CxPrimaryButton(Copy.NEW_EVENT, onNewEvent, modifier = Modifier.width(132.dp))
        }
    }
}

@Composable
fun DayOutOfWindowBlock(
    offline: Boolean,
    range: String?,
    viewed: LocalDate,
    onGoToToday: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CxIconView(CxIcon.CALENDAR, tint = c.textMuted, size = 32.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            if (offline) Copy.OUTSIDE_DAY_TITLE else Copy.DAY_NOT_LOADED_TITLE,
            style = CxType.emptyTitle,
            color = c.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (offline) {
                Copy.outsideDayOfflineBody(range ?: "", Labels.shortDate(viewed))
            } else {
                Copy.DAY_NOT_LOADED_BODY
            },
            style = CxType.sm.copy(lineHeight = 19.sp),
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        if (offline) {
            CxSecondaryButton(Copy.RETRY, onRetry, modifier = Modifier.width(132.dp))
        } else {
            CxSecondaryButton(Copy.GO_TO_TODAY, onGoToToday, modifier = Modifier.width(132.dp))
        }
    }
}

@Composable
fun AgendaDaySkeleton(modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.surface)
            .clearAndSetSemantics { contentDescription = "Loading" },
    ) {
        CxShimmer(
            Modifier
                .fillMaxWidth()
                .height(CxDims.agendaStrip),
            corner = 0,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            TimelineRail(
                modifier = Modifier
                    .offset(x = 16.dp, y = 12.dp)
                    .height(240.dp),
            )
            var y = 12
            CxDims.agendaSkeletonBlocks.forEach { h ->
                CxShimmer(
                    Modifier
                        .offset(x = 16.dp, y = y.dp)
                        .padding(end = 32.dp)
                        .fillMaxWidth()
                        .height(h),
                    corner = 7,
                )
                y += h.value.toInt() + 2
            }
        }
    }
}

@Composable
fun NoTimedEvents(modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    Text(
        Copy.AGENDA_NO_TIMED,
        style = CxType.sm.copy(lineHeight = 19.sp),
        color = c.textMuted,
        modifier = modifier,
    )
}
