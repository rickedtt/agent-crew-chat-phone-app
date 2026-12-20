package com.usstaylor.bridge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import com.usstaylor.bridge.Emblem

/** Original role emblems, flat line art on a 24-unit grid (same drawings as the design spec). */
@Composable
fun EmblemIcon(e: Emblem, modifier: Modifier, color: Color = L.OnFill) {
    Canvas(modifier) {
        val k = size.minDimension / 24f
        val dx = (size.width - 24f * k) / 2f
        val dy = (size.height - 24f * k) / 2f
        val st = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        translate(dx, dy) {
            scale(k, k, pivot = Offset.Zero) {
                fun p(d: String) = drawPath(PathParser().parsePathString(d).toPath(), color, style = st)
                fun c(x: Float, y: Float, r: Float) = drawCircle(color, r, Offset(x, y), style = st)
                fun ell(rot: Float) = rotate(rot, Offset(12f, 12f)) {
                    drawOval(color, Offset(3f, 8.4f), Size(18f, 7.2f), style = st)
                }
                when (e) {
                    Emblem.CHEVRON -> { p("M12 3 20 21 12 16 4 21Z"); p("M12 9v4") }
                    Emblem.WRENCH -> p("M14.5 4a4.5 4.5 0 0 0-4.2 6.1L4 16.4 7.6 20l6.3-6.3A4.5 4.5 0 0 0 20 9.5l-2.8 2.8-3.5-.9-.9-3.5L15.6 5A4.5 4.5 0 0 0 14.5 4Z")
                    Emblem.MAST -> { p("M12 13v8M8 21h8"); c(12f, 11f, 2f); p("M8 7a5.5 5.5 0 0 0 0 8M16 7a5.5 5.5 0 0 1 0 8M5 4a10 10 0 0 0 0 14M19 4a10 10 0 0 1 0 14") }
                    Emblem.BOOK -> { p("M3 5c3-1 6-1 9 1v14c-3-2-6-2-9-1Z"); p("M21 5c-3-1-6-1-9 1v14c3-2 6-2 9-1Z") }
                    Emblem.ATOM -> { c(12f, 12f, 2f); ell(0f); ell(60f); ell(-60f) }
                    Emblem.GEAR -> { c(12f, 12f, 3f); p("M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1 7 17M17 7l2.1-2.1"); c(12f, 12f, 6.5f) }
                    Emblem.INGOT -> { p("M4 18h16l-2-5H6Z"); p("M7 13l1.5-4h7L17 13"); p("M9.5 9 10.5 6h3l1 3") }
                    Emblem.INSIGNIA -> p("M12 2 20 22 12 16 4 22Z")
                }
            }
        }
    }
}

