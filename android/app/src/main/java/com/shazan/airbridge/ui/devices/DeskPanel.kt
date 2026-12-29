package com.shazan.airbridge.ui.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shazan.airbridge.R
import com.shazan.airbridge.connection.DisconnectBy
import com.shazan.airbridge.connection.PeerStatus
import com.shazan.airbridge.connection.pairing.PairedPeer
import com.shazan.airbridge.control.trackpad.TrackpadActivity
import com.shazan.airbridge.ui.theme.DeskIcons
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.PrimaryButton
import com.shazan.airbridge.ui.theme.fitOneLine

/** The connection in words; always shown next to the colour. */
@Composable
internal fun deskStatusText(peer: PairedPeer, status: PeerStatus, controllingYou: Boolean, stopped: Boolean): String {
    val disconnected = status == PeerStatus.DISCONNECTED
    return when {
        stopped -> stringResource(R.string.ctl_stopped)
        controllingYou -> stringResource(R.string.st_controlling_you)
        status == PeerStatus.CONNECTED ->
            stringResource(if (peer.via == "nearby") R.string.desk_connected_nearby else R.string.desk_connected_wifi)
        status == PeerStatus.CONNECTING -> stringResource(R.string.st_connecting)
        status == PeerStatus.RECONNECTING -> stringResource(R.string.st_reconnecting)
        disconnected && peer.disconnectedBy == DisconnectBy.PEER -> stringResource(R.string.st_disconnected_by, peer.name)
        disconnected -> stringResource(R.string.st_disconnected)
        else -> stringResource(R.string.st_offline)
    }
}

/** The picture of the desk: the other device above, this phone below, and the link between them. */
@Composable
internal fun DeskPanel(peer: PairedPeer, statusText: String, status: PeerStatus, onOptions: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val up = status == PeerStatus.CONNECTED
    val ink = if (up) c.onSurface else c.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().heightIn(min = 320.dp).background(c.surfaceVariant, MaterialTheme.shapes.large).padding(bottom = Dimens.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(start = Dimens.md, end = Dimens.xs), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(if (up) c.tertiary else c.onSurfaceVariant, CircleShape))
            Spacer(Modifier.width(Dimens.sm))
            Text(statusText, style = MaterialTheme.typography.bodySmall, color = ink, maxLines = 2,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
            IconButton(onClick = onOptions) {
                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more_options_for, peer.name), tint = c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Dimens.sm))
        val phone = peer.plat == "android" || peer.plat == "ios"
        Box(
            Modifier.width(if (phone) 88.dp else 216.dp).height(if (phone) 140.dp else 120.dp)
                .background(c.background, RoundedCornerShape(if (phone) 16.dp else 8.dp))
                .border(6.dp, ink, RoundedCornerShape(if (phone) 16.dp else 8.dp))
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(peer.name, style = MaterialTheme.typography.titleSmall, color = ink, textAlign = TextAlign.Center,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        // The link: solid orange while connected, dashed grey otherwise.
        val link = if (up) c.tertiary else c.onSurfaceVariant
        Canvas(Modifier.width(4.dp).height(28.dp)) {
            drawLine(
                link, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = size.width,
                pathEffect = if (up) null else PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
        Box(
            Modifier.width(72.dp).height(120.dp)
                .background(c.background, RoundedCornerShape(16.dp))
                .border(4.dp, c.onSurface, RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.this_phone), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

/** Under the picture: send or connect, then the three ways to control the device. */
@Composable
internal fun DeskButtons(
    peer: PairedPeer,
    actions: DeskActions,
    onSend: () -> Unit,
    onConnect: () -> Unit,
    onRemote: (TrackpadActivity.Mode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
        if (actions.send) PrimaryButton(stringResource(R.string.ctl_send_files), onClick = onSend, icon = DeskIcons.Send)
        if (actions.connect) PrimaryButton(stringResource(R.string.connect), onClick = onConnect)
        if (actions.trackpad) Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
            for (m in TrackpadActivity.Mode.entries) {
                if (m == TrackpadActivity.Mode.Screen && !actions.screen) continue
                val icon = when (m) {
                    TrackpadActivity.Mode.Trackpad -> DeskIcons.Trackpad
                    TrackpadActivity.Mode.Keyboard -> DeskIcons.Keyboard
                    TrackpadActivity.Mode.Screen -> DeskIcons.Screen
                }
                Tile(stringResource(m.labelRes), icon, Modifier.weight(1f)) { onRemote(m) }
            }
        }
        if (actions.controlHint) Text(
            stringResource(R.string.to_control_phone, peer.name),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Outlined tile: icon over a short label. */
@Composable
private fun Tile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(64.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Dimens.iconSm))
            Spacer(Modifier.height(Dimens.xs))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, autoSize = fitOneLine(MaterialTheme.typography.labelMedium, 9f))
        }
    }
}
