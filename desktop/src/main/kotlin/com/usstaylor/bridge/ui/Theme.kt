package com.usstaylor.bridge.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** The twelve LCARS tokens from the design spec. Every screen pulls colour from here. */
object L {
    val Black = Color(0xFF000000)
    val Orange = Color(0xFFD9752E)
    val Peach = Color(0xFFD89A6A)
    val Sky = Color(0xFF4F8CC4)
    val Lav = Color(0xFF8E7CC3)
    val Gold = Color(0xFFC9A260)
    val Peri = Color(0xFF6670B8)
    val Red = Color(0xFFC4553A)
    val Tan = Color(0xFFA88560)
    val Panel = Color(0xFF0A0B10)
    val Bubble = Color(0xFF0F1016)
    val Hair = Color(0xFF1E2030)
    val Ink = Color(0xFFE4E0EA)
    val Mute = Color(0xFF8A90A3)
}

val Antonio = FontFamily(
    Font("font/antonio_regular.ttf", FontWeight.Normal),
    Font("font/antonio_semibold.ttf", FontWeight.SemiBold),
    Font("font/antonio_bold.ttf", FontWeight.Bold),
)

val Inter = FontFamily(
    Font("font/inter_regular.ttf", FontWeight.Normal),
    Font("font/inter_medium.ttf", FontWeight.Medium),
    Font("font/inter_semibold.ttf", FontWeight.SemiBold),
)

/** Condensed LCARS label style (Antonio). Callers uppercase their own text. */
fun lc(size: TextUnit, color: Color = L.Black, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Antonio, fontWeight = weight, fontSize = size, color = color, letterSpacing = 0.3.sp)

/** Reading style for message text (Inter). */
fun body(size: TextUnit = 15.sp, color: Color = L.Ink) =
    TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = size, color = color, lineHeight = size * 1.4f)
