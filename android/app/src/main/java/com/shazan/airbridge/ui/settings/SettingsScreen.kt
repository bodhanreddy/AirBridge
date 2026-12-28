package com.shazan.airbridge.ui.settings

import com.shazan.airbridge.ui.theme.ThemeSetting
import com.shazan.airbridge.ui.theme.ThemeMode
import com.shazan.airbridge.ui.theme.RowButton
import com.shazan.airbridge.ui.theme.LocalPageShown
import com.shazan.airbridge.ui.theme.AbGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import com.shazan.airbridge.BuildConfig
import com.shazan.airbridge.R
import com.shazan.airbridge.airweb.AirWebActivity
import com.shazan.airbridge.app.AirBridgeService
import com.shazan.airbridge.app.AppLanguage
import com.shazan.airbridge.connection.ConnectionHub
import com.shazan.airbridge.connection.Identity
import com.shazan.airbridge.connection.transport.NearbyTransport
import com.shazan.airbridge.connection.transport.WsClient
import com.shazan.airbridge.ui.common.granted
import com.shazan.airbridge.ui.common.rememberResumeTick
import com.shazan.airbridge.ui.common.toast
import com.shazan.airbridge.ui.pairing.rememberNearbyPermission
import com.shazan.airbridge.ui.theme.AbScaffold
import com.shazan.airbridge.ui.theme.ChipTone
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.InfoRow
import com.shazan.airbridge.ui.theme.RowDivider
import com.shazan.airbridge.ui.theme.SectionHeader
import com.shazan.airbridge.ui.theme.StatusChip
import com.shazan.airbridge.ui.theme.SwitchRow
import kotlinx.coroutines.launch

// ---- Settings ----

@Composable
internal fun SettingsScreen(tab: Boolean, onBack: () -> Unit, onOpenLinkDebug: () -> Unit, onOpenSetup: () -> Unit, onOpenGuide: () -> Unit) {
    BackHandler(enabled = com.shazan.airbridge.ui.theme.LocalPageShown.current, onBack = onBack)
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("AirBridgePrefs", Context.MODE_PRIVATE) }
    val resumeTick = rememberResumeTick()
    val scope = rememberCoroutineScope()
    val myName by Identity.nameFlow.collectAsState()

    var autoConnect by remember { mutableStateOf(prefs.getBoolean(WsClient.PREF_AUTO_CONNECT, true)) }
    var visible by remember { mutableStateOf(prefs.getBoolean(NearbyTransport.PREF_VISIBLE, false)) }
    var renaming by remember { mutableStateOf(false) }
    var pickingLanguage by remember { mutableStateOf(false) }
    var pickingTheme by remember { mutableStateOf(false) }
    val themeMode = ThemeSetting.mode(ctx)
    val shown = LocalPageShown.current
    var language by remember { mutableStateOf(AppLanguage.current(ctx)) }

    val canWriteSettings = remember(resumeTick) { Settings.System.canWrite(ctx) }

    val (_, requestNearby) = rememberNearbyPermission { ok ->
        if (ok) {
            visible = true
            NearbyTransport.setVisible(true)
            AirBridgeService.startForUser(ctx)
        } else toast(ctx, ctx.getString(R.string.nearby_needed))
    }

    fun open(intent: Intent) = scope.launch {
        try { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { toast(ctx, ctx.getString(R.string.not_available)) }
    }

    if (renaming) {
        var name by remember { mutableStateOf(Identity.customName ?: "") }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.phone_name)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(64) }, singleLine = true,
                    label = { Text(stringResource(R.string.shown_on_other)) }, placeholder = { Text(Identity.defaultName) })
            },
            confirmButton = { TextButton(onClick = { ConnectionHub.renameSelf(name); renaming = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (pickingLanguage) {
        AlertDialog(
            onDismissRequest = { pickingLanguage = false },
            title = { Text(stringResource(R.string.language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for ((tag, label) in AppLanguage.choices) {
                        val shown = if (tag.isEmpty()) stringResource(R.string.language_system) else label
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = Dimens.touch).clickable {
                                pickingLanguage = false
                                language = tag
                                AppLanguage.set(ctx, tag) { (ctx as? android.app.Activity)?.recreate() }
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = tag == language, onClick = null)
                            Spacer(Modifier.width(Dimens.md))
                            Text(shown, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingLanguage = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (pickingTheme) {
        AlertDialog(
            onDismissRequest = { pickingTheme = false },
            title = { Text(stringResource(R.string.theme)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (m in ThemeMode.entries) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = Dimens.touch)
                                .selectable(selected = m == themeMode, role = Role.RadioButton) { pickingTheme = false; ThemeSetting.set(ctx, m) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = m == themeMode, onClick = null)
                            Spacer(Modifier.width(Dimens.md))
                            Text(stringResource(themeLabel(m)), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingTheme = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    // Long-press the title: hidden Wi-Fi Direct test screen (device tests S-W2/S-W3/S-W4).
    AbScaffold(title = stringResource(R.string.settings), onBack = if (tab) null else onBack, onTitleLongPress = onOpenLinkDebug) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Dimens.md)) {
            Spacer(Modifier.height(Dimens.sm))
            SetupEntryCard(onOpenSetup)

            SectionHeader(stringResource(R.string.this_phone))
            AbGroup {
                InfoRow(title = stringResource(R.string.name), subtitle = myName, trailing = {
                    IconButton(onClick = { renaming = true }) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.rename_phone)) }
                })
                RowDivider()
                InfoRow(
                    title = stringResource(R.string.theme),
                    subtitle = stringResource(themeLabel(themeMode)),
                    modifier = Modifier.clickable { pickingTheme = true },
                    trailing = { RowButton(stringResource(R.string.change), onClick = { pickingTheme = true }) },
                )
                RowDivider()
                InfoRow(
                    title = stringResource(R.string.language),
                    subtitle = AppLanguage.choices.firstOrNull { it.first == language && it.first.isNotEmpty() }?.second ?: stringResource(R.string.language_system),
                    modifier = Modifier.clickable { pickingLanguage = true },
                    trailing = { RowButton(stringResource(R.string.change), onClick = { pickingLanguage = true }) },
                )
                RowDivider()
                SwitchRow(stringResource(R.string.visible_nearby), stringResource(R.string.visible_nearby_sub), visible, { on ->
                    if (on) requestNearby()
                    else {
                        visible = false
                        NearbyTransport.setVisible(false)
                        AirBridgeService.stopIfIdle(ctx)
                    }
                })
                RowDivider()
                InfoRow(title = stringResource(R.string.cg_settings), subtitle = stringResource(R.string.cg_settings_sub), trailing = {
                    RowButton(stringResource(R.string.open), onClick = { ctx.startActivity(android.content.Intent(ctx, com.shazan.airbridge.control.target.ControlGuideActivity::class.java)) })
                })
                RowDivider()
                InfoRow(title = stringResource(R.string.airweb), subtitle = stringResource(R.string.airweb_settings_sub), trailing = {
                    RowButton(stringResource(R.string.open), onClick = { ctx.startActivity(AirWebActivity.intent(ctx, emptyList())) })
                })
                RowDivider()
                // Re-read when this tab comes back: the Desk has a Stop of its own.
                var stopped by remember(resumeTick, shown) { mutableStateOf(com.shazan.airbridge.app.StopState.isStopped(ctx)) }
                InfoRow(
                    title = stringResource(if (stopped) R.string.ctl_stopped else R.string.ctl_stop),
                    subtitle = stringResource(if (stopped) R.string.ctl_stopped_sub else R.string.ctl_stop_sub),
                    trailing = {
                        RowButton(stringResource(if (stopped) R.string.ctl_start else R.string.ctl_notif_stop), onClick = {
                            if (stopped) {
                                com.shazan.airbridge.app.StopState.set(ctx, false)
                                if (AirBridgeService.shouldRun(ctx)) AirBridgeService.start(ctx)
                                stopped = false
                            } else {
                                AirBridgeService.stopForUser(ctx)
                                stopped = true
                            }
                        })
                    },
                )
            }

            SectionHeader(stringResource(R.string.connection))
            AbGroup {
                SwitchRow(stringResource(R.string.reconnect_auto), stringResource(R.string.reconnect_auto_sub), autoConnect, {
                    autoConnect = it
                    prefs.edit().putBoolean(WsClient.PREF_AUTO_CONNECT, it).apply()
                    if (it) WsClient.retryAllNow(unpause = true)
                })
            }

            // With nothing paired there are no tabs, so the Clipboard rows live here meanwhile.
            if (!tab) {
                SectionHeader(stringResource(R.string.clipboard))
                ClipboardSettingsRows()
            }

            com.shazan.airbridge.ui.settings.PhoneNotifsSection()

            SectionHeader(stringResource(R.string.remote_control))
            AbGroup {
                com.shazan.airbridge.ui.settings.RemoteControlServiceRows()
                // Only where OemGestureSwitches has verified keys for this manufacturer.
                if (com.shazan.airbridge.control.trackpad.OsGestureGuard.switchAvailable) {
                    var osGesturesOff by remember { mutableStateOf(com.shazan.airbridge.control.trackpad.OsGestureGuard.switchEnabled(prefs)) }
                    RowDivider()
                    SwitchRow(
                        stringResource(R.string.os_gestures_off),
                        if (canWriteSettings) stringResource(R.string.os_gestures_off_sub) else stringResource(R.string.needs_modify_settings),
                        osGesturesOff,
                        { on ->
                            osGesturesOff = on
                            prefs.edit().putBoolean(com.shazan.airbridge.control.trackpad.OsGestureGuard.PREF_SWITCHES_OFF, on).apply()
                            if (on && !canWriteSettings) open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                        },
                    )
                }
            }

            SectionHeader(stringResource(R.string.pp_title))
            AbGroup {
                var ppOn by remember { mutableStateOf(com.shazan.airbridge.payment.PaymentPause.isEnabled(ctx)) }
                val usageOk = remember(resumeTick) { com.shazan.airbridge.payment.PaymentPause.hasUsageAccess(ctx) }
                SwitchRow(
                    stringResource(R.string.pp_switch), stringResource(R.string.pp_switch_sub), ppOn,
                    { on -> ppOn = on; com.shazan.airbridge.payment.PaymentPause.setEnabled(ctx, on) },
                )
                // Without usage access the switch can't do its job: say so right here, only while that is true.
                if (ppOn && !usageOk) {
                    RowDivider()
                    AccessRow(stringResource(R.string.pp_usage), stringResource(R.string.pp_usage_sub), false) {
                        open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                    }
                }
            }

            SectionHeader(stringResource(R.string.about))
            AbGroup {
                InfoRow(title = stringResource(R.string.about_version, BuildConfig.VERSION_NAME), subtitle = stringResource(R.string.about_sub),
                    modifier = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onOpenLinkDebug() }) })
                com.shazan.airbridge.update.UpdateSwitch()
            }
            Spacer(Modifier.height(Dimens.xl))
        }
    }
}
@Composable
private fun AccessRow(title: String, subtitle: String, granted: Boolean, onOpen: () -> Unit) {
    InfoRow(title = title, subtitle = subtitle, trailing = {
        if (granted) StatusChip(stringResource(R.string.allowed), ChipTone.SUCCESS)
        else RowButton(stringResource(R.string.allow), onClick = onOpen)
    })
}

private fun themeLabel(m: ThemeMode): Int = when (m) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}
