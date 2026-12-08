package com.pharmjeed.barq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit

/** Palette of spec §8. */
object BarqColors {
    val Surface = Color(0xFFFFF8E7)
    val Ink = Color(0xFF243047)
    val Accent = Color(0xFFC88912)
    val AccentLight = Color(0xFFFFE5A2)
    val Action = Color(0xFF276B85)
    val Success = Color(0xFF27764A)
    val Info = Color(0xFF415B8A)
    val Neutral = Color(0xFF696E78)
    val Danger = Color(0xFFA63D42)
    val Gold = Color(0xFFF2B33D)
    val Spark = Color(0xFFFFC94D)
    val Night = Color(0xFF1F3350)

    /** «mismatched» effect of a place step: dashed orange border (not red, never a punishment). */
    val Mismatch = Color(0xFFF2913D)
    val Card = Color(0xFFFFFDF6)
    val Line = Color(0xFFE6D9B8)
    val Locked = Color(0xFFBFC3CB)
}

/** Parses "#RRGGBB" / "#AARRGGBB" / "#RGB"; [fallback] when missing or invalid. */
fun parseHexColor(hex: String?, fallback: Color = BarqColors.Accent): Color {
    if (hex.isNullOrBlank()) return fallback
    var h = hex.trim().removePrefix("#")
    if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
    return try {
        when (h.length) {
            6 -> Color(("FF$h").toLong(16))
            8 -> Color(h.toLong(16))
            else -> fallback
        }
    } catch (e: NumberFormatException) {
        fallback
    }
}

/** Mixes [c] with white (amount 0..1) — soft tints of the journey colour. */
fun tint(c: Color, amount: Float): Color = Color(
    red = c.red + (1f - c.red) * amount,
    green = c.green + (1f - c.green) * amount,
    blue = c.blue + (1f - c.blue) * amount,
    alpha = 1f,
)

/** Darker shade of [c] (amount 0..1). */
fun shade(c: Color, amount: Float): Color = Color(
    red = c.red * (1f - amount),
    green = c.green * (1f - amount),
    blue = c.blue * (1f - amount),
    alpha = 1f,
)

/** Readable text colour on [bg]. */
fun onColor(bg: Color): Color {
    val lum = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
    return if (lum > 0.62f) BarqColors.Ink else Color.White
}

/**
 * Material's default text style (bodyLarge) carries a fixed 24sp line height: every Text with a bigger fontSize and
 * no explicit lineHeight would be squeezed into a 24dp line and spill over its neighbours. Without it each line
 * takes the height of its font; texts that set lineHeight themselves are unchanged.
 */
private val BarqTypography: Typography = Typography().let { t ->
    Typography(bodyLarge = t.bodyLarge.copy(lineHeight = TextUnit.Unspecified))
}

@Composable
fun BarqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = BarqTypography,
        colorScheme = lightColorScheme(
            primary = BarqColors.Action,
            onPrimary = Color.White,
            secondary = BarqColors.Accent,
            onSecondary = Color.White,
            background = BarqColors.Surface,
            onBackground = BarqColors.Ink,
            surface = BarqColors.Surface,
            onSurface = BarqColors.Ink,
            error = BarqColors.Danger,
        ),
        content = content,
    )
}
