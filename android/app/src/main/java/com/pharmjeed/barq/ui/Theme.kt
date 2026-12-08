package com.pharmjeed.barq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.pharmjeed.barq.R

/** Palette of spec §8 (the author's brand guide, docs/BRAND.md). */
object BarqColors {
    /** Navy: titles, dark gates, primary buttons. */
    val Night = Color(0xFF1F3350)

    /** Interface text. */
    val Ink = Color(0xFF35455C)

    /** Barq gold: the main action and the spark effect only. */
    val Gold = Color(0xFFF2B33D)

    /** Focus ring and gold-coloured text on light backgrounds. */
    val GoldDeep = Color(0xFFA25A00)

    /** Spark buttons and highlights; the text on them is navy. */
    val Spark = Color(0xFFFFC94D)

    /** Paper: the background. */
    val Surface = Color(0xFFFAF8F2)

    /** Cream: cards and warm panels. */
    val Cream = Color(0xFFFFFFFF)
    val Card = Cream

    /** Borders. */
    val Line = Color(0xFFDCDCD3)

    /** Small overlines and parent-area accents. */
    val Violet = Color(0xFF126663)

    val Success = Color(0xFF24674D)
    val Info = Color(0xFF415B8A)
    val Neutral = Color(0xFF546174)

    /** Parent area only. */
    val Danger = Color(0xFFA63D42)

    /** «mismatched» effect of a place step: dashed orange border (not red, never a punishment). */
    val Mismatch = Color(0xFFF2913D)
    val Locked = Color(0xFFBFC3CB)

    // World colours of the child screens (from the cover of «عباقرة بحجم أصغر»).
    val SkyTop = Color(0xFF1B1464)
    val SkyMid = Color(0xFF4A2BA6)
    val SkyLow = Color(0xFF9A5BD6)
    val Hill = Color(0xFF58B947)
    val HillDeep = Color(0xFF2F8F3A)

    /** Locked nodes and levels on the world background. */
    val LockedOnSky = Color(0xFF6A58B0)

    // Former names, kept as aliases of brand colours (the old accent / action colours are no longer used).
    val Accent = GoldDeep
    val AccentLight = Cream
    val Action = Night
}

/** Bundled brand fonts (SIL OFL): Baloo Bhaijaan 2 Bold for titles, Noto Sans Arabic for everything else. */
object BarqFonts {
    val Title = FontFamily(Font(R.font.baloo_bhaijaan2_bold, FontWeight.Bold))
    val Body = FontFamily(Font(R.font.noto_sans_arabic_regular, FontWeight.Normal))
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
    return if (lum > 0.62f) BarqColors.Night else Color.White
}

/**
 * Every Material style takes the Noto family (texts without a style inherit bodyLarge); display / headline / title
 * styles take Baloo.
 *
 * Material's default text style (bodyLarge) carries a fixed 24sp line height: every Text with a bigger fontSize and
 * no explicit lineHeight would be squeezed into a 24dp line and spill over its neighbours. Its line height is
 * relative to the font size instead (1.5 em): the natural line of Noto Sans Arabic is 2.1 em, which would stretch
 * every bar, button and card. Texts that set lineHeight themselves are unchanged.
 */
private val BarqTypography: Typography = Typography().let { t ->
    fun body(s: TextStyle): TextStyle = s.copy(fontFamily = BarqFonts.Body)
    fun title(s: TextStyle): TextStyle = s.copy(fontFamily = BarqFonts.Title, fontWeight = FontWeight.Bold)
    Typography(
        displayLarge = title(t.displayLarge),
        displayMedium = title(t.displayMedium),
        displaySmall = title(t.displaySmall),
        headlineLarge = title(t.headlineLarge),
        headlineMedium = title(t.headlineMedium),
        headlineSmall = title(t.headlineSmall),
        titleLarge = title(t.titleLarge),
        titleMedium = title(t.titleMedium),
        titleSmall = title(t.titleSmall),
        bodyLarge = body(t.bodyLarge).copy(lineHeight = 1.5.em),
        bodyMedium = body(t.bodyMedium),
        bodySmall = body(t.bodySmall),
        labelLarge = body(t.labelLarge),
        labelMedium = body(t.labelMedium),
        labelSmall = body(t.labelSmall),
    )
}

@Composable
fun BarqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = BarqTypography,
        colorScheme = lightColorScheme(
            primary = BarqColors.Night,
            onPrimary = Color.White,
            secondary = BarqColors.Gold,
            onSecondary = BarqColors.Night,
            tertiary = BarqColors.Violet,
            onTertiary = Color.White,
            background = BarqColors.Surface,
            onBackground = BarqColors.Ink,
            surface = BarqColors.Surface,
            onSurface = BarqColors.Ink,
            surfaceVariant = BarqColors.Cream,
            onSurfaceVariant = BarqColors.Ink,
            outline = BarqColors.Line,
            error = BarqColors.Danger,
            onError = Color.White,
        ),
        content = content,
    )
}
