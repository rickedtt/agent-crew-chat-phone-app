package com.usstaylor.bridge.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * LCARS shapes in the Captain's dark slate scheme (his network-monitor screenshot, Dec 20 2026):
 * near-black ground, slate-navy frame and panels, cyan for names and actions, salmon for alerts,
 * green for status, white and grey text. Every screen pulls colour from here. Same tokens as Android v1.4.
 */
object L {
    val Black = Color(0xFF000000)
    /** Frame, elbows, title bar, message dock. */
    val Frame = Color(0xFF303646)
    /** Lighter slate for idle rail buttons. */
    val FrameHi = Color(0xFF51566B)
    val Orange = Color(0xFFEF8E74)   // salmon: alerts, update, Riker, Bills
    val Peach = Color(0xFFF7B4A0)    // light salmon: Captain, Coordination
    val Sky = Color(0xFF3DBFE6)      // cyan: names, actions, active screen, T'Pol, Savings
    val Lav = Color(0xFF9298AD)      // slate grey: stardate, Data, Review
    val Gold = Color(0xFF5BD68A)     // green: status, version, La Forge, Cash box
    val Peri = Color(0xFF35A3C7)     // teal: Spock, Systems check
    val Red = Color(0xFFD0604C)      // brick red: Torres, Build
    val Tan = Color(0xFFD0D3DD)      // light grey: Quark, Verified
    val Panel = Color(0xFF12151C)
    val Bubble = Color(0xFF171B23)
    val Hair = Color(0xFF2A3040)
    val Ink = Color(0xFFF1F2F5)
    val Mute = Color(0xFF9AA0AE)
    /** Text and line art on a bright fill. On the slate Frame use Ink. */
    val OnFill = Color(0xFF0B0D12)

    /** Kept for call sites that lift a colour for text on black; this palette is already bright. */
    fun tint(c: Color): Color = c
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
fun lc(size: TextUnit, color: Color = L.OnFill, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Antonio, fontWeight = weight, fontSize = size, color = L.tint(color), letterSpacing = 0.3.sp)

/** Reading style for message text (Inter). */
fun body(size: TextUnit = 15.sp, color: Color = L.Ink) =
    TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = size, color = L.tint(color), lineHeight = size * 1.4f)
