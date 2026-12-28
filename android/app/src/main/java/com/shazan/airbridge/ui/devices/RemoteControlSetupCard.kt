package com.shazan.airbridge.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import com.shazan.airbridge.R
import com.shazan.airbridge.ui.theme.AbCard
import com.shazan.airbridge.ui.theme.Dimens
import com.shazan.airbridge.ui.theme.RowButton

/**
 * Top-of-list warning while the core accessibility service ("AirBridge Universal Control") is off:
 * the computer would otherwise try to move its cursor onto a phone that can't show it (§8.1
 * `unavailable`). The optional typing service is never mentioned here.
 */
@Composable
internal fun RemoteControlSetupCard(noun: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    AbCard(border = MaterialTheme.colorScheme.tertiary) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.md, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.cant_control_yet, noun), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.cant_control_body),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.padding(top = Dimens.xs), horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                RowButton(stringResource(R.string.turn_on), onClick = onOpen, primary = true)
                RowButton(stringResource(R.string.dismiss), onClick = onDismiss)
            }
        }
    }
}
