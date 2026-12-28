package com.shazan.airbridge.ui.devices

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shazan.airbridge.R
import com.shazan.airbridge.airweb.AirWebActivity
import com.shazan.airbridge.airweb.AirWebRunningCard
import com.shazan.airbridge.airweb.AirWebSession
import com.shazan.airbridge.app.AirBridgeService
import com.shazan.airbridge.app.StopState
import com.shazan.airbridge.connection.ConnectionHub
import com.shazan.airbridge.connection.DeviceOrder
import com.shazan.airbridge.connection.PeerStatus
import com.shazan.airbridge.connection.pairing.PairStore
import com.shazan.airbridge.connection.pairing.PairedPeer
import com.shazan.airbridge.connection.session.Protocol
import com.shazan.airbridge.control.InputRouter
import com.shazan.airbridge.control.RemoteControlSetup
import com.shazan.airbridge.control.accessibility.ControlAccessibilityService
import com.shazan.airbridge.control.trackpad.TrackpadActivity
import com.shazan.airbridge.share.SendFiles
import com.shazan.airbridge.ui.common.rememberResumeTick
import com.shazan.airbridge.ui.common.toast
import com.shazan.airbridge.ui.theme.AbCard
import com.shazan.airbridge.ui.theme.AbScaffold
import com.shazan.airbridge.ui.theme.AbTheme
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.EmptyState
import com.shazan.airbridge.ui.theme.LocalPageShown
import com.shazan.airbridge.ui.theme.RowButton
import com.shazan.airbridge.ui.theme.SecondaryButton

// ---- Desk ----

@Composable
internal fun DevicesScreen(
    paired: List<PairedPeer>,
    onForget: (PairedPeer) -> Unit,
    onAdd: () -> Unit,
) {
    val ctx = LocalContext.current
    val status by ConnectionHub.status.collectAsState()
    val transfers by ConnectionHub.transfers.collectAsState()
    // The lease holder as the input half reports it: cleared the moment its session ends (§8.6).
    val controller by InputRouter.controlledBy.collectAsState()
    var forgetting by remember { mutableStateOf<PairedPeer?>(null) }
    val devices = remember(paired, status) { DeviceOrder.sort(paired, status) }
    val airWeb by AirWebSession.current.collectAsState()
    val readyPeers by InputRouter.peers.collectAsState()
    val resumeTick = rememberResumeTick()
    val shown = LocalPageShown.current
    val serviceRunning by ControlAccessibilityService.runningFlow.collectAsState()
    val setupDismissed by RemoteControlSetup.cardDismissed.collectAsState()
    // Re-checked on every resume (the user comes back from the system settings).
    val ownOff by com.shazan.airbridge.payment.PaymentPause.state.collectAsState()
    // Off because AirBridge itself switched it off (payment app, or no device for a minute) is not "needs setup".
    val accessibilityOff = remember(resumeTick, serviceRunning, ownOff) { !ControlAccessibilityService.isRunning && !ownOff.ownOff }
    // Re-read when this tab comes back: Settings has a Stop of its own.
    var stopped by remember(resumeTick, shown, status) { mutableStateOf(StopState.isStopped(ctx)) }

    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var optionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    // The device the file picker was opened for: the Desk may show another one by the time files come back.
    var sendTo by rememberSaveable { mutableStateOf<String?>(null) }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val to = sendTo
        sendTo = null
        if (to != null && uris.isNotEmpty()) {
            try { SendFiles.send(ctx, to, uris) }
            catch (_: SecurityException) { Toast.makeText(ctx, R.string.sh_cant_read_files, Toast.LENGTH_SHORT).show() }
        }
    }

    fun capsOf(peer: PairedPeer): Set<String> = readyPeers.firstOrNull { it.id == peer.id }?.caps.orEmpty()
    fun actionsFor(peer: PairedPeer): DeskActions {
        val st = status[peer.id] ?: PeerStatus.OFFLINE
        val caps = capsOf(peer)
        return deskActions(
            link = when (st) {
                PeerStatus.CONNECTED -> Link.CONNECTED
                PeerStatus.CONNECTING, PeerStatus.RECONNECTING -> Link.BUSY
                else -> Link.DOWN
            },
            phone = peer.plat == "android",
            desktop = peer.plat == "macos" || peer.plat == "windows" || peer.plat == "linux",
            caps = caps, targetCap = Protocol.CAP_TARGET,
            canReceive = SendFiles.canReceive(caps), allowFiles = peer.allowFiles,
            controllingYou = st == PeerStatus.CONNECTED && controller == peer.id,
        )
    }
    fun connect(peer: PairedPeer) {
        AirBridgeService.startForUser(ctx)
        stopped = false
        // A device that dials this phone can't be dialled back from here: say what to do.
        if (!ConnectionHub.connect(peer.id)) toast(ctx, ctx.getString(R.string.connect_from_other, peer.name))
    }
    fun openRemote(peer: PairedPeer, mode: TrackpadActivity.Mode) {
        ctx.startActivity(
            Intent(ctx, TrackpadActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(TrackpadActivity.EXTRA_PEER, peer.id)
                .putExtra(TrackpadActivity.EXTRA_MODE, mode.name),
        )
    }

    forgetting?.let { p ->
        AlertDialog(
            onDismissRequest = { forgetting = null },
            title = { Text(stringResource(R.string.forget_q, p.name)) },
            text = { Text(stringResource(R.string.forget_body)) },
            confirmButton = { TextButton(onClick = { forgetting = null; onForget(p) }) { Text(stringResource(R.string.forget), color = AbTheme.status.danger) } },
            dismissButton = { TextButton(onClick = { forgetting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    paired.firstOrNull { it.id == optionsFor }?.let { peer ->
        val a = actionsFor(peer)
        DeviceSheet(
            peer = peer,
            actions = a,
            onDismiss = { optionsFor = null },
            onTrackpad = { openRemote(peer, TrackpadActivity.Mode.Trackpad) },
            onConnect = { connect(peer) },
            onDisconnect = { ConnectionHub.disconnect(peer.id) },
            onSetFiles = { PairStore.setAllowFiles(peer.id, it) },
            onForget = { forgetting = peer },
        )
    }

    val main = deskPick(devices, selected) { it.id }

    AbScaffold(
        title = stringResource(R.string.app_brand),
        actions = {
            TextButton(onClick = {
                if (stopped) {
                    StopState.set(ctx, false)
                    if (AirBridgeService.shouldRun(ctx)) AirBridgeService.start(ctx)
                    stopped = false
                } else {
                    AirBridgeService.stopForUser(ctx)
                    stopped = true
                }
            }) { Text(stringResource(if (stopped) R.string.ctl_start else R.string.ctl_notif_stop)) }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.md), verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            item(key = "update") { com.shazan.airbridge.update.UpdateCard() }
            // Only nag when a computer is paired: phone-to-phone file transfer never needs remote control
            // (it is still in Settings for anyone who wants one phone to drive another).
            if (accessibilityOff && !setupDismissed && paired.any { it.plat != "android" }) item(key = "a11y") {
                RemoteControlSetupCard(
                    noun = RemoteControlSetup.controllerNoun(),
                    onOpen = {
                        try { ctx.startActivity(RemoteControlSetup.settingsIntent()) }
                        catch (_: Exception) { toast(ctx, ctx.getString(R.string.not_available)) }
                    },
                    onDismiss = { RemoteControlSetup.dismissCard() },
                )
            }
            if (main == null) item(key = "none") {
                AbCard { EmptyState(Icons.Outlined.Devices, stringResource(R.string.no_devices), stringResource(R.string.no_devices_sub)) }
            } else {
                val st = status[main.id] ?: PeerStatus.OFFLINE
                val a = actionsFor(main)
                val controllingYou = st == PeerStatus.CONNECTED && controller == main.id
                item(key = "panel") {
                    DeskPanel(main, deskStatusText(main, st, controllingYou, stopped), st, onOptions = { optionsFor = main.id })
                }
                item(key = "actions") {
                    DeskButtons(
                        peer = main,
                        actions = a,
                        onSend = { sendTo = main.id; pickFiles.launch(arrayOf("*/*")) },
                        onConnect = { connect(main) },
                        onRemote = { openRemote(main, it) },
                    )
                }
            }
            val list = transfers.values.sortedBy { it.key }
            items(list, key = { "xfer:" + it.key }) { TransferCard(it) }
            // Other devices: a tap puts one on the Desk.
            val others = devices.filter { it.id != main?.id }
            items(others, key = { it.id }) { peer ->
                val st = status[peer.id] ?: PeerStatus.OFFLINE
                Column(Modifier.animateItem().fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().clickable { selected = peer.id }.heightIn(min = 56.dp).padding(vertical = Dimens.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(deskStatusText(peer, st, st == PeerStatus.CONNECTED && controller == peer.id, false),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(Dimens.sm))
                        if (actionsFor(peer).connect) RowButton(stringResource(R.string.connect), onClick = { connect(peer) })
                        IconButton(onClick = { optionsFor = peer.id }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more_options_for, peer.name))
                        }
                    }
                }
            }
            // AirWeb goes on after its screen closes: show that it is on, and let it be stopped from here too.
            val running = airWeb
            if (running != null) item(key = "airweb-running") { AirWebRunningCard(running) }
            else item(key = "airweb") {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(vertical = Dimens.sm), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.airweb), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.desk_airweb_sub), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(Dimens.sm))
                        RowButton(stringResource(R.string.open), onClick = { ctx.startActivity(AirWebActivity.intent(ctx, emptyList())) })
                    }
                }
            }
            item(key = "add") { SecondaryButton(stringResource(R.string.add_device), onClick = onAdd) }
            item { Spacer(Modifier.height(Dimens.sm)) }
        }
    }
}
