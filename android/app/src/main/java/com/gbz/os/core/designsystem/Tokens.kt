package com.gbz.os.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/** Central design tokens. Screens must use these instead of ad-hoc values. */
object GbzSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object GbzRadius {
    val sm = 10.dp
    val md = 16.dp
    val lg = 22.dp
    val xl = 28.dp
}

object GbzElevation {
    val none = 0.dp
    val low = 2.dp
    val medium = 6.dp
    val high = 12.dp
}

object GbzBorder {
    val hairline = 1.dp
    val focus = 2.dp
}

object GbzIconSize {
    val sm = 18.dp
    val md = 24.dp
    val lg = 32.dp
    val app = 56.dp
    val dock = 52.dp
}

object GbzWidgetSize {
    val minHeight = 96.dp
    val cardHeight = 120.dp
}

object GbzMotion {
    const val FAST = 150
    const val NORMAL = 300
    const val SLOW = 520
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}
