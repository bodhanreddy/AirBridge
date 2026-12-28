package com.shazan.airbridge.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Settings → Theme. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The chosen theme. Held as Compose state so every open screen follows a change at once. */
object ThemeSetting {
    private const val PREFS = "AirBridgePrefs"
    private const val KEY = "THEME"
    private var chosen by mutableStateOf<ThemeMode?>(null)

    fun mode(ctx: Context): ThemeMode = chosen ?: read(ctx).also { chosen = it }

    fun set(ctx: Context, mode: ThemeMode) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
        chosen = mode
    }

    private fun read(ctx: Context): ThemeMode {
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
    }

    fun isDark(ctx: Context, systemDark: Boolean): Boolean = when (mode(ctx)) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
