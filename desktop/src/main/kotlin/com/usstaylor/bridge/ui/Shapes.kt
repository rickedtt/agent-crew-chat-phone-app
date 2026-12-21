package com.usstaylor.bridge.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * The LCARS elbow: a vertical bar on the left that sweeps through a large outer curve into a horizontal arm.
 * Drawn as a path so it scales on every phone. flipY draws the closing elbow at the bottom.
 */
class ElbowShape(
    private val barW: Dp,
    private val armH: Dp,
    private val outerR: Dp,
    private val innerR: Dp,
    private val roundEnd: Boolean,
    private val flipY: Boolean = false,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val w = size.width; val h = size.height
        val bw = barW.toPx(); val ah = armH.toPx()
        val or = outerR.toPx().coerceAtMost(minOf(w, h))
        val ir = innerR.toPx().coerceAtMost(minOf(w - bw, h - ah).coerceAtLeast(0f))
        fun y(v: Float) = if (flipY) h - v else v
        fun rect(l: Float, t: Float, r: Float, b: Float) = if (flipY) Rect(l, h - b, r, h - t) else Rect(l, t, r, b)
        fun a(s: Float) = if (flipY) -s else s
        val p = Path().apply {
            moveTo(0f, y(h))
            lineTo(0f, y(or))
            arcTo(rect(0f, 0f, 2 * or, 2 * or), a(180f), a(90f), false)
            if (roundEnd) {
                lineTo(w - ah / 2, y(0f))
                arcTo(rect(w - ah, 0f, w, ah), a(270f), a(180f), false)
            } else {
                lineTo(w, y(0f)); lineTo(w, y(ah))
            }
            lineTo(bw + ir, y(ah))
            arcTo(rect(bw, ah, bw + 2 * ir, ah + 2 * ir), a(270f), a(-90f), false)
            lineTo(bw, y(h))
            close()
        }
        Outline.Generic(p)
    }
}

/** Tab with a sloped right edge, for the Ship's Status header. */
class SlopeTabShape(private val bottomStartR: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val r = bottomStartR.toPx()
        val p = Path().apply {
            moveTo(0f, 0f); lineTo(size.width * 0.82f, 0f); lineTo(size.width, size.height)
            lineTo(r, size.height)
            arcTo(Rect(0f, size.height - 2 * r, 2 * r, size.height), 90f, 90f, false)
            close()
        }
        Outline.Generic(p)
    }
}
