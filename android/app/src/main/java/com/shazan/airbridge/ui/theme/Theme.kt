package com.shazan.airbridge.ui.theme

import android.os.Build
import androidx.compose.material3.LocalContentColor
import android.app.Activity
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.util.DisplayMetrics
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private fun scheme(c: DeskColors, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.ink,
        onPrimary = c.bg,
        primaryContainer = c.surface,
        onPrimaryContainer = c.ink,
        secondary = c.ink,
        onSecondary = c.bg,
        secondaryContainer = c.surface,
        onSecondaryContainer = c.ink,
        tertiary = c.accent,
        onTertiary = c.bg,
        background = c.bg,
        onBackground = c.ink,
        surface = c.bg,
        onSurface = c.ink,
        surfaceVariant = c.surface,
        onSurfaceVariant = c.muted,
        surfaceTint = c.bg,
        surfaceContainerLowest = c.bg,
        surfaceContainerLow = c.bg,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.bg,
        surfaceContainerHighest = c.surface,
        inverseSurface = c.ink,
        inverseOnSurface = c.bg,
        outline = c.muted,
        outlineVariant = c.line,
        error = c.danger,
        onError = c.bg,
        errorContainer = c.surface,
        onErrorContainer = c.danger,
        scrim = Color.Black.copy(alpha = 0.55f),
    )
}

private val AirBridgeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/** Spacing (4/8 dp rhythm), touch and icon size tokens. */
object Dimens {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val touch = 48.dp
    val buttonHeight = 52.dp
    val iconSm = 20.dp
    val iconMd = 24.dp
    val avatar = 44.dp
}

/** The app's theme: light or dark as chosen in Settings. */
@Composable
fun AirBridgeTheme(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val density = remember(base.density, base.fontScale, widthDp) { usableDensity(base, widthDp) }
    val locale = LocalConfiguration.current.locales[0]
    val typography = remember(locale) { typographyFor(locale) }
    val dark = ThemeSetting.isDark(LocalContext.current, isSystemInDarkTheme())
    val colors = if (dark) DarkDesk else LightDesk
    val scheme = remember(dark) { scheme(colors, dark) }
    SystemBarIcons(dark)
    CompositionLocalProvider(LocalDensity provides density, LocalStatusColors provides statusColors(colors)) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = AirBridgeShapes, content = content)
    }
}

/** Dark whatever the setting, for what sits on a camera picture. Only the colours change (no second density clamp). */
@Composable
fun AlwaysDark(content: @Composable () -> Unit) {
    SystemBarIcons(true)
    CompositionLocalProvider(LocalStatusColors provides statusColors(DarkDesk), LocalContentColor provides DarkDesk.ink) {
        MaterialTheme(colorScheme = remember { scheme(DarkDesk, true) }, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}

/**
 * The remote-control screens: the same colours and type, but no density clamp (their layout is sized from the window).
 * [onTheme] hands the resolved light / dark to the screens' own tokens before anything reads them.
 */
@Composable
fun RemoteTheme(onTheme: (dark: Boolean) -> Unit, content: @Composable () -> Unit) {
    val dark = ThemeSetting.isDark(LocalContext.current, isSystemInDarkTheme())
    remember(dark) { onTheme(dark) }
    val colors = if (dark) DarkDesk else LightDesk
    val locale = LocalConfiguration.current.locales[0]
    val typography = remember(locale) { typographyFor(locale) }
    MaterialTheme(colorScheme = remember(dark) { scheme(colors, dark) }, typography = typography, shapes = AirBridgeShapes, content = content)
}

/** Edge to edge with a window and bar icons in the app's theme, before the first Compose frame. */
fun themedEdgeToEdge(activity: ComponentActivity) {
    fun dark(res: Resources) = ThemeSetting.isDark(activity, res.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
    val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT, ::dark)
    activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    // No scrim behind three-button navigation: the tab bar paints that area itself.
    if (Build.VERSION.SDK_INT >= 29) activity.window.isNavigationBarContrastEnforced = false
    val bg = if (dark(activity.resources)) DarkDesk.bg else LightDesk.bg
    activity.window.setBackgroundDrawable(ColorDrawable(bg.toArgb()))
}

/** Status and navigation bar icons that can be read on this theme; put back when a forced-dark screen leaves. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, dark) {
        val window = (view.context as? Activity)?.window
        if (window == null) onDispose {}
        else {
            val bars = WindowCompat.getInsetsController(window, view)
            val status = bars.isAppearanceLightStatusBars
            val nav = bars.isAppearanceLightNavigationBars
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
            onDispose {
                bars.isAppearanceLightStatusBars = status
                bars.isAppearanceLightNavigationBars = nav
            }
        }
    }
}

/**
 * Keeps every screen usable whatever the phone's "Display size" and "Font size" are set to.
 *
 * - Display size zooms the whole UI. We follow it up to 10 % past the phone's built-in density, and never
 *   so far that the screen is narrower than 360 dp: past that, cards, buttons side by side and titles
 *   no longer fit and words get broken in the middle.
 * - Font size is followed between 0.85× and 1.15×. Larger settings made titles huge and pushed text
 *   off cards; 1.15× still reads clearly on every screen here.
 */
internal fun usableDensity(base: Density, screenWidthDp: Int): Density {
    val builtIn = DisplayMetrics.DENSITY_DEVICE_STABLE / 160f
    val widthPx = screenWidthDp * base.density
    var d = minOf(base.density, builtIn * 1.10f)
    if (widthPx > 0f) d = minOf(d, widthPx / MIN_WIDTH_DP)
    d = maxOf(d, builtIn * 0.80f)
    return Density(d, base.fontScale.coerceIn(0.85f, 1.15f))
}

/** The narrowest layout the screens are designed for. */
private const val MIN_WIDTH_DP = 360f

object AbTheme {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current
}
