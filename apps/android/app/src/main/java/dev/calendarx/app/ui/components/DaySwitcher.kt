package dev.calendarx.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.calendarx.app.domain.DayAgenda
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.util.Locale

/**
 * Day switcher header (XER-910 §2): 52 dp row, 48 dp previous/next arrows either side of a
 * 264×36 Yesterday / Today / Tomorrow / viewed-date pill. Segments and arrows are pure wiring;
 * the viewed date is the Tabs `anchor` owned by [dev.calendarx.app.ui.AppState].
 */
@Composable
fun DaySwitcher(
    viewed: LocalDate,
    today: LocalDate,
    onPick: (LocalDate) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(CxDims.daySwitcherRow)
            .background(c.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayArrow(CxIcon.CHEVRON_LEFT, "Previous day", onPrev)
        DayPill(
            viewed = viewed,
            today = today,
            onPick = onPick,
            onPickDate = onPickDate,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        DayArrow(CxIcon.CHEVRON_RIGHT, "Next day", onNext)
    }
}

@Composable
private fun DayArrow(
    icon: CxIcon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val circle by animateColorAsState(
        targetValue = if (pressed) c.surfaceHover else Color.Transparent,
        animationSpec = tween(CxMotion.fast),
        label = "dayArrowPress",
    )
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(circle),
        )
        CxIconView(icon, tint = c.text, size = 24.dp)
    }
}

@Composable
private fun DayPill(
    viewed: LocalDate,
    today: LocalDate,
    onPick: (LocalDate) -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val locale = Locale.getDefault()
    val selectedSegment = DayAgenda.selectedSegment(viewed, today)
    val labels = DayAgenda.switcherLabels(viewed, today, locale)
    val pillShape = RoundedCornerShape(18.dp)
    val segmentShape = RoundedCornerShape(15.dp)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Visual capsule: 36 dp tall, centered in the 52 dp row.
        Box(
            Modifier
                .fillMaxWidth()
                .height(CxDims.dayPillHeight)
                .clip(pillShape)
                .background(c.surfaceHover)
                .border(1.dp, c.border, pillShape),
        )
        // Touch layer: the full 52 dp row height so every segment meets the 48 dp target.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CxDims.dayPillPad)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (segment in 1..3) {
                val isSelected = selectedSegment == segment
                val date = DayAgenda.segmentDate(segment, today) ?: continue
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onPick(date) },
                        )
                        .semantics {
                            contentDescription = DayAgenda.segmentDescription(segment, viewed, today, locale)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    PillSegmentLabel(
                        label = labels[segment - 1],
                        selected = isSelected,
                        shape = segmentShape,
                        modifier = Modifier.padding(horizontal = CxDims.dayPillSegPad),
                    )
                }
            }
            val dateSelected = selectedSegment == 4
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Open date picker",
                        onClick = onPickDate,
                    )
                    .semantics {
                        selected = dateSelected
                        contentDescription = DayAgenda.segmentDescription(4, viewed, today, locale)
                    },
                contentAlignment = Alignment.Center,
            ) {
                PillSegmentLabel(
                    label = labels[3],
                    selected = dateSelected,
                    shape = segmentShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CxDims.dayPillSegPad),
                )
            }
        }
    }
}

@Composable
private fun PillSegmentLabel(
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Box(
        modifier = modifier
            .height(CxDims.dayPillSegment)
            .clip(shape)
            .background(if (selected) c.accentFill else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (selected) CxType.pillLabelSelected else CxType.pillLabel,
            color = if (selected) c.onAccent else c.textSubtle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
