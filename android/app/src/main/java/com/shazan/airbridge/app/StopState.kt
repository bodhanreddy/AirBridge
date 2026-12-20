package com.shazan.airbridge.app

import android.content.Context

/**
 * "Stopped" is the user's own Stop: the service, AirWeb and mirroring stay off, across restarts and reboots, until the user
 * opens the app or taps Connect. It is kept in the same preferences as the other settings.
 */
object StopState {
    private const val PREFS = "AirBridgePrefs"
    private const val KEY = "STOPPED"

    fun isStopped(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(ctx: Context, stopped: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, stopped).apply()
    }

    /** Whether the service may run: only when something wants it and the user has not stopped it. */
    fun allows(stopped: Boolean, wanted: Boolean): Boolean = wanted && !stopped
}
