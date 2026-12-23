package dev.calendarx.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.calendarx.app.ui.theme.LocalCxColors

enum class CxIcon {
    LIST, CALENDAR, COLUMNS, CHECKBOX, SEARCH, SETTINGS, PLUS,
    CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_DOWN, ARROW_LEFT, CLOSE, REFRESH,
    CHECK, TRASH, CLOCK, PIN, USERS, BELL, REPEAT, ALERT, WIFI_OFF, EYE,
}

/** Minimal 24 dp outline icon set matching the design's 1.8 dp stroke glyphs. */
@Composable
fun CxIconView(
    icon: CxIcon,
    modifier: Modifier = Modifier,
    tint: Color = LocalCxColors.current.text,
    size: Dp = 24.dp,
) {
    val surface = LocalCxColors.current.surface
    Canvas(modifier = modifier.then(Modifier.sizeSquare(size))) {
        val u = this.size.minDimension / 24f
        val stroke = 1.8f * u
        fun pt(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
            tint, pt(x1, y1), pt(x2, y2), strokeWidth = stroke,
            cap = StrokeCap.Round, pathEffect = null,
        )
        fun poly(vararg pts: Float) {
            val path = Path()
            var i = 0
            while (i + 1 < pts.size) {
                val off = pt(pts[i], pts[i + 1])
                if (i == 0) path.moveTo(off.x, off.y) else path.lineTo(off.x, off.y)
                i += 2
            }
            drawPath(path, tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun circle(cx: Float, cy: Float, r: Float, fill: Boolean = false) {
            drawCircle(tint, radius = r * u, center = pt(cx, cy),
                style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else Stroke(stroke))
        }
        fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
            drawRoundRect(tint, topLeft = pt(x, y), size = Size(w * u, h * u),
                cornerRadius = CornerRadius(r * u, r * u), style = Stroke(stroke))
        }

        when (icon) {
            CxIcon.LIST -> {
                listOf(6f, 12f, 18f).forEach { y ->
                    circle(5f, y, 1f, fill = true)
                    line(9f, y, 20f, y)
                }
            }
            CxIcon.CALENDAR -> {
                roundRect(3f, 5f, 18f, 15f, 3f)
                line(3f, 9.5f, 21f, 9.5f)
                line(8f, 3f, 8f, 6f)
                line(16f, 3f, 16f, 6f)
            }
            CxIcon.COLUMNS -> {
                roundRect(3f, 5f, 18f, 15f, 2.5f)
                line(9.2f, 5f, 9.2f, 20f)
                line(14.8f, 5f, 14.8f, 20f)
            }
            CxIcon.CHECKBOX -> {
                roundRect(4f, 4f, 16f, 16f, 3.5f)
                poly(8f, 12f, 11f, 15f, 16f, 9f)
            }
            CxIcon.SEARCH -> {
                circle(10.5f, 10.5f, 6.5f)
                line(15.3f, 15.3f, 20f, 20f)
            }
            CxIcon.SETTINGS -> {
                listOf(7f, 12f, 17f).forEachIndexed { i, y ->
                    line(3f, y, 21f, y)
                    val x = if (i == 1) 15f else 9f
                    drawCircle(surface, 3f * u, pt(x, y))
                    circle(x, y, 2f)
                }
            }
            CxIcon.PLUS -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            CxIcon.CHEVRON_LEFT -> poly(14f, 6f, 9f, 12f, 14f, 18f)
            CxIcon.CHEVRON_RIGHT -> poly(10f, 6f, 15f, 12f, 10f, 18f)
            CxIcon.CHEVRON_DOWN -> poly(6f, 9f, 12f, 15f, 18f, 9f)
            CxIcon.ARROW_LEFT -> {
                line(20f, 12f, 5f, 12f)
                poly(11f, 6f, 5f, 12f, 11f, 18f)
            }
            CxIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }
            CxIcon.REFRESH -> {
                drawArc(
                    color = tint, startAngle = -55f, sweepAngle = 285f, useCenter = false,
                    topLeft = pt(5f, 5f), size = Size(14f * u, 14f * u),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                poly(18f, 4f, 18.5f, 9.5f, 13f, 9f)
            }
            CxIcon.CHECK -> poly(5f, 12.5f, 10f, 17.5f, 19f, 7f)
            CxIcon.TRASH -> {
                line(4f, 7f, 20f, 7f)
                poly(9f, 7f, 8f, 20f, 16f, 20f, 15f, 7f)
                line(10f, 11f, 10f, 16f)
                line(14f, 11f, 14f, 16f)
                poly(9f, 4f, 15f, 4f)
            }
            CxIcon.CLOCK -> {
                circle(12f, 12f, 8f)
                poly(12f, 7.5f, 12f, 12f, 15.5f, 14f)
            }
            CxIcon.PIN -> {
                circle(12f, 10f, 5f)
                line(12f, 15f, 12f, 21f)
            }
            CxIcon.USERS -> {
                circle(9f, 9f, 3f)
                drawArc(
                    tint, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                    topLeft = pt(4f, 12f), size = Size(10f * u, 9f * u),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                circle(17f, 8.5f, 2.2f)
                drawArc(
                    tint, startAngle = 250f, sweepAngle = 90f, useCenter = false,
                    topLeft = pt(14.5f, 12.5f), size = Size(6f * u, 6f * u),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            CxIcon.BELL -> {
                poly(6f, 17f, 6f, 11f, 8f, 6.5f, 12f, 5f, 16f, 6.5f, 18f, 11f, 18f, 17f)
                line(4f, 17f, 20f, 17f)
                drawArc(
                    tint, 0f, 180f, false, topLeft = pt(10f, 17f),
                    size = Size(4f * u, 4f * u), style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            CxIcon.REPEAT -> {
                poly(5f, 9f, 8f, 5f, 17f, 5f, 20f, 9f)
                line(5f, 9f, 17f, 9f)
                poly(19f, 15f, 16f, 19f, 7f, 19f, 4f, 15f)
                line(19f, 15f, 7f, 15f)
            }
            CxIcon.ALERT -> {
                poly(12f, 4f, 21.5f, 20f, 2.5f, 20f, 12f, 4f)
                line(12f, 9.5f, 12f, 14f)
                drawCircle(tint, radius = 1.1f * u, center = pt(12f, 17f))
            }
            CxIcon.WIFI_OFF -> {
                drawArc(tint, 205f, 130f, false, pt(2.5f, 5f), Size(19f * u, 18f * u), style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(tint, 205f, 130f, false, pt(6f, 9.5f), Size(12f * u, 13f * u), style = Stroke(stroke, cap = StrokeCap.Round))
                circle(12f, 18.5f, 1.2f, fill = true)
                line(4f, 4f, 20f, 20f)
            }
            CxIcon.EYE -> {
                val path = Path().apply {
                    moveTo(2f * u, 12f * u)
                    quadraticBezierTo(12f * u, 2.5f * u, 22f * u, 12f * u)
                    quadraticBezierTo(12f * u, 21.5f * u, 2f * u, 12f * u)
                    close()
                }
                drawPath(path, tint, style = Stroke(stroke, join = StrokeJoin.Round))
                circle(12f, 12f, 3f)
            }
        }
    }
}

private fun Modifier.sizeSquare(size: Dp): Modifier = this.size(size)
