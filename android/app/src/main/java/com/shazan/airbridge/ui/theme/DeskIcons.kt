package com.shazan.airbridge.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The design's own line icons (24 × 24, 1.5 stroke); the tint comes from [androidx.compose.material3.Icon]. */
object DeskIcons {
    val Desk = line("Desk", "M3 4h13v10H3zM7 18h5M18 9h3v11h-3z")
    val Transfers = line("Transfers", "M7 20V5M3 9l4-4 4 4M17 4v15M13 15l4 4 4-4")
    val Clipboard = line("Clipboard", "M9 3h6v4H9zM9 5H5v16h14V5h-4")
    val Settings = line("Settings", "M4 7h10M18 7h2M4 17h4M12 17h8M14 5v4h4V5zM8 15v4h4v-4z")
    val Send = line("Send", "M22 2 11 13M22 2l-7 20-4-9-9-4z")
    val Trackpad = line("Trackpad", "M3 4h18v16H3zM3 15h18M12 15v5")
    val Keyboard = line("Keyboard", "M2 6h20v12H2zM6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10")
    val Screen = line("Screen", "M2 4h20v13H2zM8 21h8M12 17v4")

    private fun line(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ).build()
}
