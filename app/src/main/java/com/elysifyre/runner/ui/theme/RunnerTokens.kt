package com.elysifyre.runner.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The design tokens of docs/DESIGN.md §4/§6: spacing, radii and motion.
 *
 * Every screen and component takes its numbers from here instead of writing `16.dp` inline —
 * the audit item of stage 13 ("全仓库审计掉散落魔法数").
 */
object Spacing {
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val xl: Dp = 24.dp

    /** Page side padding (16) and the gap between cards (12). */
    val page: Dp = l
    val cardGap: Dp = m

    /** Inside a card (16), and the icon-to-text gap (12). */
    val card: Dp = l
    val iconText: Dp = m

    /** Touch target minimum (48). */
    val touch: Dp = 48.dp
}

/** Corner radii (docs/DESIGN.md §4). */
object Radius {
    /** The 44dp file-type container. */
    val iconContainer: Dp = 12.dp
    val card: Dp = 16.dp
    val badge: Dp = 999.dp
}

/** Motion durations and curves (docs/DESIGN.md §6). Zeroed when the system animations are off. */
object Motion {
    val Easing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val pressMs: Int = 150
    val appearMs: Int = 250
    val pageMs: Int = 350
    val progressMs: Int = 400

    /** The duration to use for a press/appear animation, honouring [animationsEnabled]. */
    fun duration(
        ms: Int,
        animationsEnabled: Boolean,
    ): Int = if (animationsEnabled) ms else 0
}

/** The 44dp file-type container (docs/DESIGN.md §5.9). */
object TaskCardTokens {
    val iconContainerSize: Dp = 44.dp
    val progressHeight: Dp = 4.dp
    val badgeHeight: Dp = 20.dp

    /** Compact density keeps the card tighter and drops the ETA from the meta line (§5.2). */
    val compactCardPadding: Dp = 12.dp
    val standardCardPadding: Dp = Spacing.card

    val iconContainerShape = RoundedCornerShape(Radius.iconContainer)
}
