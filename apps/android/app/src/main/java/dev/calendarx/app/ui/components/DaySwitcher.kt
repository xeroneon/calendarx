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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.domain.DayAgenda
import dev.calendarx.app.ui.theme.CxCutHero
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxFonts
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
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
    onSelectDate: (LocalDate) -> Unit = {},
    eventDates: Set<LocalDate> = emptySet(),
    eventCount: Int? = null,
    reminderCount: Int? = null,
) {
    val locale = Locale.US
    val weekNumber = viewed.get(WeekFields.ISO.weekOfWeekBasedYear())
    val weekStart = viewed.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekDays = (0L..6L).map { weekStart.plusDays(it) }
    val weekday = viewed.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale).uppercase(locale)
    val monthYear = "${viewed.month.getDisplayName(java.time.format.TextStyle.FULL, locale).uppercase(locale)} ${viewed.year}"
    val dayOfYear = viewed.dayOfYear
    val isToday = viewed == today

    Box(modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, CxCutHero)
                .clip(CxCutHero)
                .background(PaperInk),
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(PaperLime))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 52.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(PaperLime))
                Spacer(Modifier.width(6.dp))
                Text(
                    "AGENDA / ${if (isToday) "TODAY" else viewed.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale).uppercase(locale)}",
                    style = CxType.xsSemi.copy(fontSize = 9.2.sp, letterSpacing = 0.08.em),
                    color = PaperLime,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "WEEK $weekNumber · DAY $dayOfYear",
                    style = CxType.xs.copy(fontSize = 9.2.sp, letterSpacing = 0.06.em),
                    color = PaperHi.copy(alpha = 0.92f),
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CxCutSmall)
                        .clickable(role = Role.Button, onClickLabel = "Change date", onClick = onPickDate)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Selected day $weekday $monthYear. Tap to change date"
                        },
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        viewed.dayOfMonth.toString().padStart(2, '0'),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = CxFonts.display,
                            fontWeight = FontWeight.Normal,
                            fontSize = 80.sp,
                            lineHeight = 67.sp,
                            letterSpacing = 0.01.em,
                        ),
                        color = PaperLime,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 0.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.padding(top = 1.dp, bottom = 5.dp)) {
                        Text(
                            weekday,
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = CxFonts.sans,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                lineHeight = 19.sp,
                                letterSpacing = (-0.025).em,
                            ),
                            color = PaperHi,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            monthYear,
                            style = CxType.xs.copy(fontSize = 9.2.sp, letterSpacing = 0.08.em),
                            color = PaperHi.copy(alpha = 0.86f),
                            maxLines = 1,
                        )
                        if (eventCount != null) {
                            Spacer(Modifier.height(5.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${eventCount.toString().padStart(2, '0')} EVENTS",
                                    style = CxType.xs.copy(fontSize = 8.8.sp, letterSpacing = 0.05.em),
                                    color = PaperHi.copy(alpha = 0.82f),
                                    maxLines = 1,
                                )
                                if (reminderCount != null) {
                                    Text(
                                        "${reminderCount.toString().padStart(2, '0')} REMINDERS",
                                        style = CxType.xs.copy(fontSize = 8.sp, letterSpacing = 0.06.em),
                                        color = PaperHi.copy(alpha = 0.62f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Column(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    DayArrowButton(CxIcon.CHEVRON_LEFT, "Previous day", onPrev)
                    DayArrowButton(CxIcon.CHEVRON_RIGHT, "Next day", onNext)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 1.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                weekDays.forEach { date ->
                    val active = date == viewed
                    val hasEvents = date in eventDates
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CutCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 7.dp, bottomStart = 0.dp))
                            .background(if (active) PaperLime else Color.Transparent)
                            .clickable(role = Role.Button, onClick = { onSelectDate(date) })
                            .semantics {
                                contentDescription = "${date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)} ${date.dayOfMonth}"
                            }
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale).take(2).uppercase(locale),
                            style = CxType.xs.copy(
                                fontSize = 7.6.sp, lineHeight = 9.sp, letterSpacing = 0.05.em,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (active) PaperInk.copy(alpha = 0.86f) else PaperHi.copy(alpha = 0.74f),
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            date.dayOfMonth.toString(),
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = CxFonts.sans,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                lineHeight = 15.sp,
                            ),
                            color = if (active) PaperInk else PaperHi.copy(alpha = 0.95f),
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier
                                .size(4.dp)
                                .background(
                                    when {
                                        active -> PaperInk
                                        hasEvents -> PaperLime
                                        else -> Color.Transparent
                                    }
                                ),
                        )
                    }
                }
            }
        }
        // WK sticker over the top-right corner
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-10).dp, y = (-8).dp)
                .size(40.dp),
        ) {
            Box(Modifier.matchParentSize().offset(3.dp, 3.dp).clip(CircleShape).background(PaperInk))
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(PaperLime)
                    .border(1.5.dp, PaperInk, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "WK",
                        style = CxType.xsSemi.copy(fontSize = 7.4.sp, lineHeight = 9.sp, letterSpacing = 0.05.em),
                        color = PaperInk,
                    )
                    Text(
                        weekNumber.toString().padStart(2, '0'),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = CxFonts.display,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            lineHeight = 15.sp,
                        ),
                        color = PaperInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayArrowButton(icon: CxIcon, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CxCutSmall)
            .border(1.dp, PaperHi.copy(alpha = 0.68f), CxCutSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CxIconView(icon, tint = PaperHi, size = 17.dp)
    }
}
