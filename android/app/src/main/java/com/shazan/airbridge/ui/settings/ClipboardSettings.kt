package com.shazan.airbridge.ui.settings

import com.shazan.airbridge.ui.theme.RowButton
import com.shazan.airbridge.ui.theme.LocalPageShown
import com.shazan.airbridge.ui.theme.AbScaffold
import com.shazan.airbridge.ui.theme.AbGroup
import com.shazan.airbridge.ui.common.rememberResumeTick
import com.shazan.airbridge.clipboard.bubble.FloatingBubble
import com.shazan.airbridge.app.AirBridgeService
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shazan.airbridge.R
import com.shazan.airbridge.clipboard.ClipboardSync
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.InfoRow
import com.shazan.airbridge.ui.theme.RowDivider
import com.shazan.airbridge.ui.theme.SwitchRow

/** The Clipboard tab. */
@Composable
internal fun ClipboardScreen(onBack: () -> Unit) {
    BackHandler(enabled = LocalPageShown.current, onBack = onBack)
    AbScaffold(title = stringResource(R.string.clipboard)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Dimens.md)) {
            ClipboardSettingsRows()
        }
    }
}

/** Back from the overlay settings (here or from the setup guide) with it granted: show the bubble now. */
@Composable
internal fun BubbleRefreshOnGrant() {
    val ctx = LocalContext.current
    val resumeTick = rememberResumeTick()
    val hasOverlay = remember(resumeTick) { Settings.canDrawOverlays(ctx) }
    LaunchedEffect(hasOverlay) { if (hasOverlay && AirBridgeService.isRunning) AirBridgeService.start(ctx, AirBridgeService.ACTION_REFRESH_BUBBLE) }
}

/**
 * Phone → computer clipboard sync (§5): the automatic switch, a warning when the overlay permission it relies on is
 * missing, the floating bubble, and a low-key hint for ROMs (vivo, Xiaomi, …) that also gate background pop-ups.
 * On its own tab, and in Settings while nothing is paired (there are no tabs then).
 */
@Composable
internal fun ClipboardSettingsRows() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("AirBridgePrefs", Context.MODE_PRIVATE) }
    var auto by remember { mutableStateOf(ClipboardSync.autoEnabled) }
    var bubble by remember { mutableStateOf(prefs.getBoolean(FloatingBubble.PREF_ENABLED, true)) }
    val resumeTick = rememberResumeTick()
    val hasOverlay = remember(resumeTick) { Settings.canDrawOverlays(ctx) }

    fun open(intent: Intent) {
        try { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { Toast.makeText(ctx, ctx.getString(R.string.not_available), Toast.LENGTH_SHORT).show() }
    }
    fun openOverlaySettings() = open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))

    AbGroup {
        SwitchRow(
            stringResource(R.string.clip_auto),
            stringResource(R.string.clip_auto_sub),
            auto,
            { auto = it; ClipboardSync.autoEnabled = it },
        )
        if (auto && !hasOverlay) {
            RowDivider()
            InfoRow(
                title = stringResource(R.string.clip_needs_perm),
                subtitle = stringResource(R.string.clip_needs_perm_sub),
                trailing = { RowButton(stringResource(R.string.allow), onClick = { openOverlaySettings() }) },
            )
        }
        RowDivider()
        SwitchRow(
            stringResource(R.string.floating_bubble),
            if (hasOverlay) stringResource(R.string.bubble_sub) else stringResource(R.string.bubble_needs_overlay),
            bubble && hasOverlay,
            {
                bubble = it
                prefs.edit().putBoolean(FloatingBubble.PREF_ENABLED, it).apply()
                if (it && !hasOverlay) openOverlaySettings()
                else if (AirBridgeService.isRunning) AirBridgeService.start(ctx, AirBridgeService.ACTION_REFRESH_BUBBLE)
            },
        )
        if (auto) {
            RowDivider()
            Column(Modifier.padding(vertical = Dimens.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.clip_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RowButton(
                    stringResource(R.string.app_permissions),
                    onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) },
                )
            }
        }
    }
}
