package dev.calendarx.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
 * Day switcher header (design rev 4, §2): 52 dp row with two 48 dp arrow targets holding
 * 40 dp tonal circles, either side of one fixed 240×40 capsule. The capsule carries ONE label
 * for the viewed day (Yesterday / Today / Tomorrow only on those exact dates, otherwise the
 * short date), a 16 dp chevron-down and the 264×52 date-picker target. There is no segment
 * selection; the viewed date is the Tabs `anchor` owned by [dev.calendarx.app.ui.AppState].
 */
@Composable
fun DaySwitcher(
    viewed: LocalDate,
    today: LocalDate,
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
        DayCapsule(
            viewed = viewed,
            today = today,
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
    val focused by interaction.collectIsFocusedAsState()
    val fill by animateColorAsState(
        targetValue = if (pressed) c.surfaceActive else c.surfaceHover,
        animationSpec = tween(CxMotion.fast),
        label = "dayArrowFill",
    )
    val restingBorder by animateColorAsState(
        targetValue = if (pressed) c.borderHover else c.border,
        animationSpec = tween(CxMotion.fast),
        label = "dayArrowBorder",
    )
    Box(
        modifier = modifier
            .size(CxDims.iconButton)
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
                .size(CxDims.daySwitcherArrow)
                .clip(CircleShape)
                .background(fill)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) c.accent else restingBorder,
                    shape = CircleShape,
                ),
        )
        CxIconView(icon, tint = c.text, size = 24.dp)
    }
}

@Composable
private fun DayCapsule(
    viewed: LocalDate,
    today: LocalDate,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val locale = Locale.getDefault()
    val label = DayAgenda.daySwitcherLabel(viewed, today, locale)
    val description = DayAgenda.daySwitcherDescription(viewed, today, locale)
    val fill by animateColorAsState(
        targetValue = if (pressed) c.surfaceActive else c.surfaceHover,
        animationSpec = tween(CxMotion.fast),
        label = "dayCapsuleFill",
    )
    val restingBorder by animateColorAsState(
        targetValue = if (pressed) c.borderHover else c.border,
        animationSpec = tween(CxMotion.fast),
        label = "dayCapsuleBorder",
    )
    val shape = RoundedCornerShape(CxDims.daySwitcherPillR)
    Box(
        modifier = modifier
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Change date",
                onClick = onPickDate,
            )
            .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Visual capsule: fixed 240×40, centred in the 264×52 hit target.
        Box(
            Modifier
                .size(CxDims.daySwitcherPillW, CxDims.daySwitcherPillH)
                .clip(shape)
                .background(fill)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) c.accent else restingBorder,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = CxDims.daySwitcherPillPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AnimatedContent(
                    targetState = label,
                    transitionSpec = {
                        fadeIn(tween(CxMotion.base, easing = CxMotion.easeOut)) togetherWith
                            fadeOut(tween(90, easing = CxMotion.easeIn))
                    },
                    label = "daySwitcherLabel",
                ) { text ->
                    Text(
                        text = text,
                        style = CxType.mdSemi.copy(fontFeatureSettings = "tnum"),
                        color = c.text,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = CxDims.daySwitcherLabelMax),
                    )
                }
                Spacer(Modifier.width(CxDims.daySwitcherGap))
                CxIconView(CxIcon.CHEVRON_DOWN, tint = c.textMuted, size = CxDims.daySwitcherGlyph)
            }
        }
    }
}
