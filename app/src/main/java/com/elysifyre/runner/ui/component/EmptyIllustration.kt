package com.elysifyre.runner.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme

/** Which empty state an illustration belongs to (docs/DESIGN.md 搂5.8). */
enum class EmptyKind { Downloads, Completed, Search, History }

/**
 * A self-drawn empty-state illustration (docs/DESIGN.md 搂5.8): 160dp, 2dp round strokes, a
 * single `container*` colour with a `primary` accent 鈥?no bitmaps, so it follows the theme.
 *
 * [EmptyKind.Downloads] is a tray with a download arrow, [EmptyKind.Completed] a tray with a
 * tick, [EmptyKind.Search] a magnifier and [EmptyKind.History] a clock.
 */
@Composable
fun EmptyIllustration(
    kind: EmptyKind,
    modifier: Modifier = Modifier,
    accent: Color = COUITheme.colorScheme.primary,
) {
    val colors = COUITheme.colorScheme
    val line = if (colors.isDark) colors.container16 else colors.container8
    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        val strokeWidth = 2.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.22f
        when (kind) {
            EmptyKind.Downloads -> {
                // tray
                val tray =
                    Path().apply {
                        moveTo(cx - r, cy + r * 0.35f)
                        lineTo(cx - r, cy + r * 0.9f)
                        lineTo(cx + r, cy + r * 0.9f)
                        lineTo(cx + r, cy + r * 0.35f)
                    }
                drawPath(tray, line, style = stroke)
                // arrow
                drawLine(
                    accent,
                    Offset(cx, cy - r),
                    Offset(cx, cy + r * 0.5f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    accent,
                    Offset(cx - r * 0.45f, cy + r * 0.05f),
                    Offset(cx, cy + r * 0.5f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    accent,
                    Offset(cx + r * 0.45f, cy + r * 0.05f),
                    Offset(cx, cy + r * 0.5f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
            EmptyKind.Completed -> {
                val tray =
                    Path().apply {
                        moveTo(cx - r, cy + r * 0.35f)
                        lineTo(cx - r, cy + r * 0.9f)
                        lineTo(cx + r, cy + r * 0.9f)
                        lineTo(cx + r, cy + r * 0.35f)
                    }
                drawPath(tray, line, style = stroke)
                // tick
                val tick =
                    Path().apply {
                        moveTo(cx - r * 0.5f, cy)
                        lineTo(cx - r * 0.1f, cy + r * 0.4f)
                        lineTo(cx + r * 0.55f, cy - r * 0.4f)
                    }
                drawPath(tick, accent, style = stroke)
            }
            EmptyKind.Search -> {
                drawCircle(line, radius = r, center = Offset(cx - r * 0.15f, cy - r * 0.15f), style = stroke)
                drawLine(
                    accent,
                    Offset(cx + r * 0.5f, cy + r * 0.5f),
                    Offset(cx + r * 0.95f, cy + r * 0.95f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
            EmptyKind.History -> {
                drawCircle(line, radius = r, center = Offset(cx, cy), style = stroke)
                drawLine(
                    line,
                    Offset(cx, cy),
                    Offset(cx, cy - r * 0.6f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    accent,
                    Offset(cx, cy),
                    Offset(cx + r * 0.5f, cy + r * 0.2f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
