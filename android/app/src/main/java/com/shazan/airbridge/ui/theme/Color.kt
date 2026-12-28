package com.shazan.airbridge.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The Desk palette (same as the Windows app): paper and ink, with one orange accent for the connection.
 * Raw ARGB values live only here; screens use MaterialTheme.colorScheme / [AbTheme.status].
 * [Palette] is the dark set, also used by what floats over other apps (bubble, guide overlay, share targets).
 */
object Palette {
    const val BACKGROUND = 0xFF141414
    const val SURFACE = 0xFF1E1E1E
    const val SURFACE_HIGH = 0xFF303030
    const val ON_SURFACE = 0xFFEDEDED
    const val ON_SURFACE_MUTED = 0xFF9C9C9C
    const val OUTLINE_VARIANT = 0xFF303030
    const val ACCENT = 0xFFFF8A4C
    const val DANGER = 0xFFFF7A7A
    const val DANGER_FILL = 0xFFB3261E
    const val WARNING = 0xFFFF8A4C
    const val SCRIM = 0xCC141414

    fun argb(v: Long): Int = v.toInt()
}

/** One theme's colours. */
@Immutable
class DeskColors(
    val bg: Color,
    val surface: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val danger: Color,
)

val LightDesk = DeskColors(
    bg = Color(0xFFFFFFFF), surface = Color(0xFFF2F2F1), line = Color(0xFFDEDEDD), ink = Color(0xFF141414),
    muted = Color(0xFF616161), accent = Color(0xFFC2410C), danger = Color(0xFFB3261E),
)

val DarkDesk = DeskColors(
    bg = Color(Palette.BACKGROUND), surface = Color(Palette.SURFACE), line = Color(Palette.OUTLINE_VARIANT), ink = Color(Palette.ON_SURFACE),
    muted = Color(Palette.ON_SURFACE_MUTED), accent = Color(Palette.ACCENT), danger = Color(Palette.DANGER),
)

/** Semantic status colours (device status, transfer results). Always paired with a text label. */
@Immutable
data class StatusColors(
    val success: Color,
    val warning: Color,
    val info: Color,
    val neutral: Color,
    val danger: Color,
)

internal fun statusColors(c: DeskColors) = StatusColors(success = c.accent, warning = c.muted, info = c.accent, neutral = c.muted, danger = c.danger)

val LocalStatusColors = staticCompositionLocalOf { statusColors(DarkDesk) }
