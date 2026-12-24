package dev.calendarx.app.domain

import dev.calendarx.app.ui.theme.CxMotion
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Agenda day-swipe math (design rev 5, §12.2). Every value is dp or dp/s; the Compose
 * host converts px with `LocalDensity`. No `android.*`, so the rules run as JVM tests.
 */
enum class SwipeAxis { Horizontal, Vertical, None }

/**
 * Axis lock from the down point: horizontal only when the horizontal travel both passes the
 * platform touch slop and is strictly greater than [CxMotion.swipeAxisRatio] × vertical travel.
 */
fun swipeLock(dxDp: Float, dyDp: Float, slopDp: Float): SwipeAxis {
    val ax = abs(dxDp)
    val ay = abs(dyDp)
    return when {
        ax > slopDp && ax > CxMotion.swipeAxisRatio * ay -> SwipeAxis.Horizontal
        ay > slopDp && ay >= ax -> SwipeAxis.Vertical
        else -> SwipeAxis.None
    }
}

/** Hard clamp of the drag follow to ±0.35 × content width (never overscroll or rubber-band). */
fun swipeClamp(dragDp: Float, widthDp: Float): Float {
    if (widthDp <= 0f) return 0f
    val max = CxMotion.swipeMaxFrac * widthDp
    return dragDp.coerceIn(-max, max)
}

/** Content alpha while displaced: `1 − 0.45·|tx|/W` (1 at 0, 0.865 at 108 dp, 0.55 at W). */
fun swipeAlpha(txDp: Float, widthDp: Float): Float {
    if (widthDp <= 0f) return 1f
    return (1f - CxMotion.swipeAlphaDrop * abs(txDp) / widthDp).coerceIn(0f, 1f)
}

/**
 * Release decision from the release position and velocity: `+1` next day (swipe left),
 * `−1` previous day (swipe right), `0` cancel. Position beats velocity when they disagree.
 */
fun swipeCommit(dragDp: Float, velocityDpPerSec: Float, widthDp: Float): Int {
    val threshold = CxMotion.swipeCommitFrac * widthDp
    // 0.30f × 360f is 108.000005 in binary float; a 0.01 dp tolerance keeps the exact
    // spec thresholds (108 dp at W = 360) committing on both sides.
    val eps = 0.01f
    return when {
        dragDp <= -threshold + eps -> 1
        dragDp >= threshold - eps -> -1
        velocityDpPerSec <= -CxMotion.swipeFlingDpPerSec -> 1
        velocityDpPerSec >= CxMotion.swipeFlingDpPerSec -> -1
        else -> 0
    }
}

/** Outgoing slide duration for a commit: `max(80, round(140 · (1 − |startTx|/W)))` ms. */
fun swipeOutMs(startTxDp: Float, widthDp: Float): Int {
    if (widthDp <= 0f) return CxMotion.swipeOut
    val fraction = (1f - abs(startTxDp) / widthDp).coerceIn(0f, 1f)
    val ms = (CxMotion.swipeOut * fraction).roundToInt()
    return maxOf(CxMotion.swipeSnapFloor, ms)
}

/** Direction of a date jump for the slide: `+1` if [to] is later, `−1` if earlier, `0` equal. */
fun slideDirection(from: LocalDate, to: LocalDate): Int = when {
    to > from -> 1
    to < from -> -1
    else -> 0
}
