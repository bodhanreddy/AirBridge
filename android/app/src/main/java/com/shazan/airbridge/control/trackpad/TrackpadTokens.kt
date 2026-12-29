package com.shazan.airbridge.control.trackpad

import com.shazan.airbridge.ui.theme.LightDesk
import com.shazan.airbridge.ui.theme.DeskColors
import com.shazan.airbridge.ui.theme.DarkDesk
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import android.content.Context
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Design tokens of the trackpad / keyboard / screen UI: the Desk colours (ui/theme/Color.kt), light or dark with the
 * app's theme. [dark] is set by RemoteTheme.
 */
internal object Tp {
    var dark by mutableStateOf(true)
    private val c: DeskColors get() = if (dark) DarkDesk else LightDesk

    val Background: Color get() = c.bg
    val Surface: Color get() = c.surface
    val Line: Color get() = c.line
    val Foreground: Color get() = c.ink
    val MutedForeground: Color get() = c.muted
    val Accent: Color get() = c.accent
    val Destructive: Color get() = c.danger
    val Warning: Color get() = c.accent
    val KeyFace: Color get() = c.surface
    // Pressed key / Caps on: an ink key with a paper label, like a lit physical key. No accent on keys.
    val KeyLatched: Color get() = c.ink
    val OnKeyLatched: Color get() = c.bg
    // Caps Lock LED: orange when lit (on the ink fill), grey when off.
    val LedOn: Color get() = c.accent
    val LedOff: Color get() = c.muted.copy(alpha = 0.45f)
    val KeyboardBg: Color get() = c.bg
    /** Shortcut tiles beside the mirrored screen. */
    val Tile: Color get() = c.bg
    val TilePressed: Color get() = c.line

    val TouchTarget = 48.dp
    val BarHeight = 56.dp
    /** Screen mode: slimmer, so the mirrored picture is as tall as it can be. */
    val BarHeightScreen = 44.dp
    /** Screen mode: kept free above the bottom edge, so a drag near it isn't taken as Android's swipe-home. */
    val SwipeMargin = 16.dp
    /** Full screen: kept free below the top edge, where a touch can start the notification shade. */
    val TopMargin = 10.dp
    /** Full screen with a trackpad: the pad beside the picture is never narrower than this. */
    val HybridPadMin = 160.dp
    val Radius = 12.dp
    /** Chips, toggles, tiles. */
    val ControlRadius = 8.dp
}

/** True when the user turned animations off (Settings › Accessibility › Remove animations). */
internal fun reducedMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Throwable) { false }
