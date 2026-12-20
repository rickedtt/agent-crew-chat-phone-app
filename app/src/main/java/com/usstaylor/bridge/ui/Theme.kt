package com.usstaylor.bridge.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.usstaylor.bridge.R

/** LCARS tokens, darker Picard-era palette (Captain, Dec 20 2026). Every screen pulls colour from here. */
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
    Font(R.font.antonio_regular, FontWeight.Normal),
    Font(R.font.antonio_semibold, FontWeight.SemiBold),
    Font(R.font.antonio_bold, FontWeight.Bold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/** Condensed LCARS label style (Antonio). Callers uppercase their own text. */
fun lc(size: TextUnit, color: Color = L.Black, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Antonio, fontWeight = weight, fontSize = size, color = color, letterSpacing = 0.3.sp)

/** Reading style for message text (Inter). */
fun body(size: TextUnit = 15.sp, color: Color = L.Ink) =
    TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = size, color = color, lineHeight = size * 1.4f)
