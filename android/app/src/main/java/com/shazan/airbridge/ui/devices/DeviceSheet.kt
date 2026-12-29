package com.shazan.airbridge.ui.devices

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shazan.airbridge.R
import com.shazan.airbridge.connection.pairing.PairedPeer
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.platformLabel

/** Everything else about one device. Every device gets the same choices, however it is reached. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceSheet(
    peer: PairedPeer,
    actions: DeskActions,
    onDismiss: () -> Unit,
    onTrackpad: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onSetFiles: (Boolean) -> Unit,
    onForget: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = Dimens.md, end = Dimens.md, bottom = Dimens.lg)) {
            Text(peer.name, style = MaterialTheme.typography.titleMedium)
            Text("${platformLabel(peer.plat)} · ${if (peer.via == "nearby") "Nearby" else "Wi-Fi"}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Dimens.sm))
            if (actions.trackpad) Option(onDismiss, stringResource(R.string.use_as_trackpad), pick = onTrackpad)
            if (actions.disconnect) Option(onDismiss, stringResource(R.string.disconnect), pick = onDisconnect)
            if (actions.connect) Option(onDismiss, stringResource(R.string.connect), pick = onConnect)
            Option(onDismiss, stringResource(if (peer.allowFiles) R.string.ctl_files_block else R.string.ctl_files_allow)) { onSetFiles(!peer.allowFiles) }
            Option(onDismiss, stringResource(R.string.forget_device), color = MaterialTheme.colorScheme.error, pick = onForget)
        }
    }
}

@Composable
private fun Option(onDismiss: () -> Unit, label: String, color: Color = MaterialTheme.colorScheme.onSurface, pick: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Box(Modifier.fillMaxWidth().clickable { onDismiss(); pick() }.heightIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = color)
    }
}
