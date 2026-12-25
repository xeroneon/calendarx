package dev.calendarx.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.MonthCell
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.tabular
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val PickerDate = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

/**
 * CalendarX date picker (design tokens, not the stock Material picker): a rounded card with a
 * selected-date headline, month arrows, a 6×7 grid of circular day cells, Today / Cancel / Select.
 */
@Composable
fun CxDatePicker(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    title: String? = null,
) {
    val c = LocalCxColors.current
    val today = remember { LocalDate.now() }
    val start = initial ?: today
    var selected by remember(initial) { mutableStateOf(start) }
    var visibleMonth by remember(initial) { mutableStateOf(YearMonth.from(start)) }
    val locale = remember { Locale.getDefault() }
    val weekStart = remember(locale) { MonthGrid.weekStartsOn(locale) }
    val cells = remember(visibleMonth, today, selected, weekStart) {
        MonthGrid.cells(visibleMonth, today, selected, weekStart)
    }
    val weekdays = remember(weekStart, locale) {
        List(7) { offset -> weekStart.plus(offset.toLong()) }
    }
    val shape = RoundedCornerShape(24.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .shadow(20.dp, shape)
                .clip(shape)
                .background(c.surfaceRaised)
                .border(1.dp, c.border, shape)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    title ?: Copy.SELECT_DATE,
                    style = CxType.xsMedium,
                    color = c.textMuted,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    Labels.longDate(selected),
                    style = CxType.lgSemi,
                    color = c.text,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerArrow(CxIcon.CHEVRON_LEFT, "Previous month") {
                    visibleMonth = visibleMonth.minusMonths(1)
                }
                Text(
                    Labels.monthTitle(visibleMonth),
                    style = CxType.mdSemi.tabular,
                    color = c.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                PickerArrow(CxIcon.CHEVRON_RIGHT, "Next month") {
                    visibleMonth = visibleMonth.plusMonths(1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                weekdays.forEach { dayOfWeek ->
                    Text(
                        dayOfWeek.getDisplayName(JavaTextStyle.NARROW, locale)
                            .uppercase(locale),
                        style = CxType.xsSemi,
                        color = c.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                for (row in 0 until MonthGrid.ROWS) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cell = cells[row * 7 + col]
                            DayCell(
                                cell = cell,
                                onClick = {
                                    selected = cell.date
                                    if (!cell.inMonth) visibleMonth = YearMonth.from(cell.date)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxTextAction(
                    label = Copy.TODAY,
                    onClick = {
                        selected = today
                        visibleMonth = YearMonth.from(today)
                    },
                    color = c.accent,
                    modifier = Modifier.padding(start = 0.dp),
                )
                Spacer(Modifier.weight(1f))
                CxTextAction(Copy.CANCEL, onDismiss, color = c.textMuted)
                Spacer(Modifier.size(4.dp))
                CxPrimaryButton("Select", { onPick(selected) })
            }
        }
    }
}

@Composable
private fun PickerArrow(
    icon: CxIcon,
    description: String,
    onClick: () -> Unit,
) {
    val c = LocalCxColors.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(c.surfaceHover)
                .border(1.dp, c.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CxIconView(icon, tint = c.text, size = 18.dp)
        }
    }
}

@Composable
private fun DayCell(
    cell: MonthCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val isSelected = cell.selected
    val container by animateColorAsState(
        targetValue = when {
            isSelected -> c.accentFill
            cell.isToday -> c.accentSoft
            else -> Color.Transparent
        },
        animationSpec = tween(CxMotion.fast),
        label = "dayPickerContainer",
    )
    val content by animateColorAsState(
        targetValue = when {
            isSelected -> c.onAccent
            cell.isToday -> c.accentOnSoft
            cell.inMonth -> c.text
            else -> c.textFaint
        },
        animationSpec = tween(CxMotion.fast),
        label = "dayPickerContent",
    )
    val description = remember(cell.date) { PickerDate.format(cell.date) }
    Box(
        modifier = modifier
            .height(CxDims.pickerDayRow)
            .selectable(
                selected = isSelected,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                style = if (isSelected) CxType.mdSemi.tabular else CxType.md.tabular,
                color = content,
            )
        }
    }
}
