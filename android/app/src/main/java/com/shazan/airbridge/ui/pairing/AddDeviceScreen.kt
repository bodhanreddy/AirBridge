package com.shazan.airbridge.ui.pairing

import com.shazan.airbridge.ui.theme.RowDivider
import com.shazan.airbridge.ui.theme.RowButton
import com.shazan.airbridge.ui.theme.PrimaryButton
import com.shazan.airbridge.ui.theme.LocalRowPadding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import android.Manifest
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import com.shazan.airbridge.R
import com.shazan.airbridge.airweb.AirWebActivity
import com.shazan.airbridge.app.AirBridgeService
import com.shazan.airbridge.connection.discovery.DiscoveredHost
import com.shazan.airbridge.connection.discovery.Discovery
import com.shazan.airbridge.connection.transport.NearbyTransport
import com.shazan.airbridge.ui.common.SearchingCard
import com.shazan.airbridge.ui.common.granted
import com.shazan.airbridge.ui.common.toast
import com.shazan.airbridge.ui.theme.AbScaffold
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.InfoRow
import com.shazan.airbridge.ui.theme.SecondaryButton
import com.shazan.airbridge.ui.theme.SectionHeader
import com.shazan.airbridge.ui.theme.platformLabel
import kotlinx.coroutines.launch

/** Requests Nearby permissions; returns current grant state and a request function. */
@Composable
internal fun rememberNearbyPermission(onResult: (Boolean) -> Unit = {}): Pair<Boolean, () -> Unit> {
    val ctx = LocalContext.current
    var ok by remember { mutableStateOf(NearbyTransport.hasPermissions(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        ok = NearbyTransport.hasPermissions(ctx)
        onResult(ok)
    }
    return ok to { if (ok) onResult(true) else launcher.launch(NearbyTransport.requiredPermissions()) }
}
// ---- Add a device ----

@Composable
internal fun AddDeviceScreen(
    pairedIds: Set<String>,
    onPickHost: (DiscoveredHost) -> Unit,
    onPickAddress: (host: String, port: Int) -> Unit,
    onBack: (() -> Unit)?,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val hosts by Discovery.hosts.collectAsState()
    val androids by NearbyTransport.found.collectAsState()

    // Asked only from the "Nearby phones" card: phones on the same Wi-Fi pair without it.
    val (nearbyOk, requestNearby) = rememberNearbyPermission()
    // Nearby discovery only after permissions are granted.
    DisposableEffect(nearbyOk) {
        if (nearbyOk) NearbyTransport.acquireUi()
        onDispose { if (nearbyOk) NearbyTransport.releaseUi() }
    }
    // While this screen is open: this phone is listening + announced on Wi-Fi (LanHost, held by the
    // activity) and visible over Nearby (above), and it also sweeps the Wi-Fi subnet for devices whose
    // announcements the network drops (LanSweep).
    DisposableEffect(Unit) {
        Discovery.acquireSweep()
        onDispose { Discovery.releaseSweep() }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) onOpenScanner() else toast(ctx, ctx.getString(R.string.camera_needed))
    }

    val hostList = hosts.values.sortedBy { it.name.lowercase() }
    // A phone already listed on this Wi-Fi (faster) is not listed again under Nearby.
    val androidList = androids.filter { (it.peerId == null || it.peerId !in pairedIds) && it.peerId !in hosts.keys }
    var askAddress by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    if (showQr) {
        if (com.shazan.airbridge.connection.discovery.EmulatorHost.isEmulator) AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text(stringResource(R.string.emu_qr_title)) },
            text = { Text(stringResource(R.string.emu_qr_body)) },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text(stringResource(R.string.ok)) } },
        ) else ShowQrDialog(onDismiss = { showQr = false })
    }
    if (askAddress) AddressDialog(onDismiss = { askAddress = false }, onConnect = { h, p -> askAddress = false; onPickAddress(h, p) })

    AbScaffold(
        title = stringResource(R.string.add_a_device),
        onBack = onBack,
        actions = { if (onBack == null) IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings)) } },
        bottomBar = {
            Column(Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.padding(Dimens.md), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                    PrimaryButton(stringResource(R.string.scan_qr), modifier = Modifier.weight(1f), onClick = {
                        if (granted(ctx, Manifest.permission.CAMERA)) onOpenScanner() else cameraLauncher.launch(Manifest.permission.CAMERA)
                    })
                    SecondaryButton(stringResource(R.string.show_qr), modifier = Modifier.weight(1f), onClick = { showQr = true })
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalRowPadding provides 0.dp) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Text(
                    stringResource(R.string.add_intro),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { SectionHeader(stringResource(R.string.on_this_wifi)) }
            if (hostList.isEmpty()) item {
                SearchingCard(Icons.Outlined.Wifi, stringResource(R.string.looking_wifi), stringResource(R.string.looking_wifi_sub))
            }
            items(hostList, key = { it.id }) { host ->
                val isPaired = host.id in pairedIds
                Column(if (isPaired) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clickable { onPickHost(host) }) {
                    RowDivider()
                    InfoRow(
                        title = host.name,
                        subtitle = platformLabel(host.plat),
                        trailing = {
                            if (isPaired) Text(stringResource(R.string.paired), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else RowButton(stringResource(R.string.pair), onClick = { onPickHost(host) }, primary = true)
                        },
                    )
                }
            }
            item {
                // Some networks hide devices from each other (and an emulator can't see the network at all):
                // the other device can still dial this one directly.
                val mine = remember { com.shazan.airbridge.connection.transport.LanHost.localAddresses() }
                val port = com.shazan.airbridge.connection.transport.LanHost.port
                Column(Modifier.fillMaxWidth().clickable { askAddress = true }) {
                    RowDivider()
                    InfoRow(
                        title = stringResource(R.string.connect_by_address),
                        subtitle = when {
                            // An emulator's address only exists inside the computer it runs on: nobody can dial it.
                            com.shazan.airbridge.connection.discovery.EmulatorHost.isEmulator -> stringResource(R.string.by_address_emulator)
                            mine.isNotEmpty() && port > 0 -> stringResource(R.string.by_address_mine, mine.first() + if (port != 47632) ":$port" else "")
                            else -> stringResource(R.string.by_address_sub)
                        },
                        trailing = { RowButton(stringResource(R.string.enter), onClick = { askAddress = true }) },
                    )
                }
            }
            item { SectionHeader(stringResource(R.string.nearby_phones)) }
            if (!nearbyOk) item {
                Column(Modifier.fillMaxWidth()) {
                    RowDivider()
                    InfoRow(title = stringResource(R.string.find_nearby), subtitle = stringResource(R.string.find_nearby_sub))
                    RowButton(stringResource(R.string.allow_nearby), onClick = requestNearby, modifier = Modifier.padding(bottom = Dimens.sm))
                }
            } else if (androidList.isEmpty()) item {
                SearchingCard(Icons.Outlined.NearMe, stringResource(R.string.looking_phones), stringResource(R.string.looking_phones_sub))
            }
            if (nearbyOk) items(androidList, key = { "nearby:" + it.endpointId }) { a ->
                val ask = {
                    AirBridgeService.startForUser(ctx)
                    NearbyTransport.requestConnection(a.endpointId)
                    toast(ctx, ctx.getString(R.string.asking, a.name))
                }
                Column(Modifier.fillMaxWidth().clickable { ask() }) {
                    RowDivider()
                    InfoRow(
                        title = a.name,
                        subtitle = stringResource(R.string.android_nearby),
                        trailing = { RowButton(stringResource(R.string.pair), onClick = ask, primary = true) },
                    )
                }
            }
            item {
                // The other device doesn't have the app: AirWeb works through any browser, nothing to pair.
                val airWeb = { ctx.startActivity(AirWebActivity.intent(ctx, emptyList())) }
                Column(Modifier.fillMaxWidth().clickable { airWeb() }) {
                    RowDivider()
                    InfoRow(
                        title = stringResource(R.string.airweb),
                        subtitle = stringResource(R.string.airweb_card_sub),
                        trailing = { RowButton(stringResource(R.string.open), onClick = airWeb) },
                    )
                }
            }
            item { Spacer(Modifier.height(Dimens.md)) }
        }
        }
    }
}
