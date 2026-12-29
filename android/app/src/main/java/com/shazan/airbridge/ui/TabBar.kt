package com.shazan.airbridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shazan.airbridge.R
import com.shazan.airbridge.ui.theme.DeskIcons
import com.shazan.airbridge.ui.theme.fitOneLine

private class TabItem(val screen: Screen, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Screen.DEVICES, R.string.desk, DeskIcons.Desk),
    TabItem(Screen.FILES, R.string.transfers, DeskIcons.Transfers),
    TabItem(Screen.CLIPBOARD, R.string.clipboard, DeskIcons.Clipboard),
    TabItem(Screen.SETTINGS, R.string.settings, DeskIcons.Settings),
)

internal fun hasTabs(s: Screen) = tabs.any { it.screen == s }

/** The four places of the app: a flat bar with a hairline above it; the chosen one is marked in ink. */
@Composable
internal fun TabBar(current: Screen, modifier: Modifier = Modifier, onPick: (Screen) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().background(c.background).navigationBarsPadding()) {
        HorizontalDivider(color = c.outlineVariant)
        Row(Modifier.fillMaxWidth().height(64.dp).selectableGroup()) {
            for (t in tabs) {
                val on = t.screen == current
                val tint = if (on) c.onSurface else c.onSurfaceVariant
                Box(Modifier.weight(1f).fillMaxHeight().selectable(on, role = Role.Tab) { if (!on) onPick(t.screen) }) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(if (on) c.onSurface else Color.Transparent))
                    Column(
                        Modifier.align(Alignment.Center).padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(t.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        val st = MaterialTheme.typography.labelSmall.copy(fontWeight = if (on) FontWeight.Medium else FontWeight.Normal)
                        Text(stringResource(t.label), style = st, color = tint, maxLines = 1, autoSize = fitOneLine(st, 8f))
                    }
                }
            }
        }
    }
}
