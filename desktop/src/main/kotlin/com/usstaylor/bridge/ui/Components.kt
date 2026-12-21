package com.usstaylor.bridge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usstaylor.bridge.Emblem
import com.usstaylor.bridge.Officer

@Composable
fun T(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** A flat LCARS pill: black condensed caps on colour. */
@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    shape: Shape = RoundedCornerShape(50),
    pad: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    textColor: Color = L.OnFill,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier
            .clip(shape)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(pad),
        contentAlignment = Alignment.CenterStart,
    ) { T(text.uppercase(), lc(size, textColor), maxLines = 1) }
}

/** Outline pill, used for hollow states (OFF DUTY, OFFLINE, later stages). */
@Composable
fun OutlinePill(text: String, color: Color, modifier: Modifier = Modifier, size: TextUnit = 11.sp, onClick: (() -> Unit)? = null) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, L.tint(color), RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) { T(text.uppercase(), lc(size, color), maxLines = 1) }
}

/** Officer badge: rounded left corners, emblem in black line art. */
@Composable
fun Badge(emblem: Emblem, color: Color, w: Dp, h: Dp, shape: Shape = RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp)) {
    Box(Modifier.size(w, h).clip(shape).background(color), contentAlignment = Alignment.Center) {
        EmblemIcon(emblem, Modifier.size(minOf(w, h) * 0.76f))
    }
}

@Composable
fun UnknownBadge(name: String, size: Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(L.Mute), contentAlignment = Alignment.Center) {
        T(name.take(1).uppercase(), lc(14.sp))
    }
}

/**
 * Status chip. Only shows what the relay reported. Filled with a dot for active states;
 * an outline with a hollow dot for OFF DUTY and NO REPORT.
 */
@Composable
fun Chip(status: String?, color: Color, size: TextUnit = 8.sp) {
    val label = status?.takeIf { it.isNotBlank() } ?: "NO REPORT"
    val hollow = status == null || label.contains("OFF") || label.contains("NO REPORT")
    val c = if (hollow) L.Peri else color
    Row(
        Modifier
            .padding(top = 2.dp)
            .clip(RoundedCornerShape(50))
            .then(if (hollow) Modifier.border(1.dp, L.tint(c), RoundedCornerShape(50)) else Modifier.background(c))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(5.dp).clip(CircleShape)
                .then(if (hollow) Modifier.border(1.dp, L.tint(c), CircleShape) else Modifier.background(L.OnFill)),
        )
        Spacer(Modifier.width(3.dp))
        T(label.uppercase(), lc(size, if (hollow) c else L.OnFill), maxLines = 1)
    }
}

/** Segmented meter. No fill value means no lit segments, never a guess. */
@Composable
fun Meter(fill: Float?, color: Color, modifier: Modifier = Modifier, seg: Dp = 4.dp, gap: Dp = 2.dp) {
    Canvas(modifier) {
        val s = seg.toPx(); val g = gap.toPx()
        val n = ((size.width + g) / (s + g)).toInt().coerceAtLeast(1)
        val lit = if (fill == null) 0 else (fill * n).toInt()
        for (i in 0 until n) {
            drawRoundRect(
                if (i < lit) L.tint(color) else L.Hair,
                Offset(i * (s + g), 0f), Size(s, size.height), CornerRadius(1.5.dp.toPx()),
            )
        }
    }
}

@Composable
fun OfficerBadge(o: Officer?, raw: String, size: Dp) {
    if (o != null) Badge(o.emblem, o.color, size, size, RoundedCornerShape(8.dp)) else UnknownBadge(raw, size)
}

/** Panel header pill in the colour of the rail button that opened it. */
@Composable
fun PanelHeader(text: String, color: Color, right: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Pill(text, color, size = 14.sp)
        Spacer(Modifier.weight(1f))
        right()
    }
}
