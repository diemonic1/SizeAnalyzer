package com.lokal.discat.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lokal.discat.R
import com.lokal.discat.data.Prefs

/** The dark theme of Lokal / Video Player (copied from Video Player ui/Theme.kt) with its accent colours. */
object Lk {
    val bg = Color(0xFF161616)
    val surface = Color(0xFF161616)
    val elevated = Color(0xFF181818)
    val card = Color(0xFF202020)
    val border = Color(0xFF2A2A2A)
    val border2 = Color(0xFF333333)
    val text = Color(0xFFE8E8E8)
    val muted = Color(0xFF888888)
    val subtle = Color(0xFF555555)
    val white = Color.White
    val red = Color(0xFFFF5757)
    /** "Downloaded" badge (PC: green-400). */
    val green = Color(0xFF4ADE80)

    /** [name] is the English phrase, shown through t(). */
    class AccentColor(val name: String, val value: Color, val dim: Color)

    // PC's ACCENT_COLORS (src/theme.js), soft pink first (the default).
    val accents = listOf(
        AccentColor("Soft pink", Color(0xFFFFD6F0), Color(0xFFE0BCD3)),
        AccentColor("Lime", Color(0xFFC8FF57), Color(0xFFA8D94A)),
        AccentColor("Purple", Color(0xFF7C6AFF), Color(0xFF6A5AE8)),
        AccentColor("Pink", Color(0xFFFF57C8), Color(0xFFE04AB3)),
        AccentColor("Orange", Color(0xFFFF9F43), Color(0xFFE08A3A)),
        AccentColor("Blue", Color(0xFF57B8FF), Color(0xFF4AA5E8)),
        AccentColor("Red", Color(0xFFFF5757), Color(0xFFE04A4A)),
        AccentColor("Teal", Color(0xFF57FFD4), Color(0xFF4AE8C0)),
        AccentColor("White", Color(0xFFFFFFFF), Color(0xFFE0E0E0)),
        AccentColor("Yellow", Color(0xFFFFEC57), Color(0xFFE8D44A)),
        AccentColor("Cyan", Color(0xFF57FFEC), Color(0xFF4AE8D4)),
        AccentColor("Magenta", Color(0xFFFF57EC), Color(0xFFE04AD4)),
        AccentColor("Gray", Color(0xFF888888), Color(0xFF666666)),
    )

    /** The accent the user picked (Settings → Внешний вид), as in Video Player. Read in composition, it redraws on change. */
    val accent: Color get() = accents.getOrElse(Prefs.accent) { accents[0] }.value

    /** Text/icons drawn on an accent fill. */
    val onAccent = Color(0xFF161616)

    @OptIn(ExperimentalTextApi::class)
    private fun sans(weight: Int) = Font(R.font.dm_sans, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

    val Sans = FontFamily(sans(400), sans(500), sans(600), sans(700))
    val Mono = FontFamily(Font(R.font.dm_mono_regular, FontWeight.Normal), Font(R.font.dm_mono_medium, FontWeight.Medium))

    fun sansStyle(size: TextUnit, weight: FontWeight = FontWeight.Normal, color: Color = text) =
        TextStyle(fontFamily = Sans, fontSize = size, fontWeight = weight, color = color)

    /** DM Mono: headers, numbers and times (PC "font-display"). */
    fun monoStyle(size: TextUnit, color: Color = muted, spacing: TextUnit = 0.sp, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = Mono, fontSize = size, color = color, letterSpacing = spacing, fontWeight = weight)

    /** "tracking-widest" uppercase labels. */
    fun label(size: TextUnit = 11.sp, color: Color = muted) = monoStyle(size, color, 0.1.em)
}
