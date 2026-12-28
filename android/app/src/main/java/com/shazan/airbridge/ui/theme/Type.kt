package com.shazan.airbridge.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import com.shazan.airbridge.R

/**
 * Type scale in Schibsted Grotesk 400 / 500 (bundled, Latin only; other scripts fall back to the system's fonts).
 */
private val Sans = FontFamily(
    Font(R.font.schibsted_grotesk_regular, FontWeight.Normal),
    Font(R.font.schibsted_grotesk_medium, FontWeight.Medium),
)

// Whole words only (no hyphenation: it split names like "AirBridge" across lines). Paragraph breaking keeps
// lines even; headings balance their lines. Screens never get narrower than 360 dp (see usableDensity),
// so whole words always fit.
private fun TextStyle.para() = copy(lineBreak = LineBreak.Paragraph, hyphens = Hyphens.None)
private fun TextStyle.heading() = copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.None)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Sans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)

val Typography = Typography(
    // The pairing code.
    displayMedium = text(48, 58, FontWeight.Medium).copy(fontFeatureSettings = "tnum"),
    headlineSmall = text(20, 28, FontWeight.Medium).heading(),
    titleLarge = text(20, 28, FontWeight.Medium).heading(),
    titleMedium = text(16, 24, FontWeight.Medium).heading(),
    titleSmall = text(14, 20, FontWeight.Medium).heading(),
    bodyLarge = text(16, 24).para(),
    bodyMedium = text(14, 20).para(),
    bodySmall = text(13, 18).para(),
    labelLarge = text(14, 20, FontWeight.Medium).para(),
    labelMedium = text(13, 16, FontWeight.Medium).para(),
    labelSmall = text(12, 16, FontWeight.Medium).para(),
)

/**
 * Indian (and other non-Latin) scripts: no extra letter spacing - it splits the headline (shirorekha)
 * that joins Devanagari, Bengali and Gujarati letters and breaks conjuncts apart - and roomier lines,
 * because vowel signs sit above and below the letters (ि ी ु ू ं ृ) and collide with tight Latin line heights.
 */
fun typographyFor(locale: java.util.Locale): Typography {
    if (usesLatinScript(locale)) return Typography
    fun TextStyle.script() = copy(
        letterSpacing = 0.sp,
        lineHeight = (fontSize.value * 1.6f).sp,
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
        ),
    )
    val t = Typography
    return t.copy(
        headlineSmall = t.headlineSmall.script(), titleLarge = t.titleLarge.script(), titleMedium = t.titleMedium.script(),
        titleSmall = t.titleSmall.script(), bodyLarge = t.bodyLarge.script(), bodyMedium = t.bodyMedium.script(),
        bodySmall = t.bodySmall.script(), labelLarge = t.labelLarge.script(), labelMedium = t.labelMedium.script(),
        labelSmall = t.labelSmall.script(),
    )
}

private fun usesLatinScript(locale: java.util.Locale): Boolean {
    val script = android.icu.util.ULocale.addLikelySubtags(android.icu.util.ULocale.forLocale(locale)).script
    return script.isEmpty() || script == "Latn"
}

