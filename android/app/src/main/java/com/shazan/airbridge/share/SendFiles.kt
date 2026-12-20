package com.shazan.airbridge.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shazan.airbridge.app.AirBridgeService

/** Sending chosen files to paired devices: shared by the Share sheet and the Send button on a device card. */
object SendFiles {
    /** Whether a device that advertises [caps] can receive files at all. */
    fun canReceive(caps: Set<String>): Boolean = "xfer" in caps

    fun send(ctx: Context, peerId: String, uris: List<Uri>) = send(ctx, listOf(peerId), uris)

    /**
     * Hands the URIs (and our read grant) to the long-lived service, which sends to each device on its own transfer.
     * Throws [SecurityException] if the app that provided the URIs did not let us pass them on.
     */
    fun send(ctx: Context, peerIds: List<String>, uris: List<Uri>) {
        if (peerIds.isEmpty() || uris.isEmpty()) return
        val clip = ClipData.newRawUri("files", uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        ctx.startService(
            Intent(ctx, AirBridgeService::class.java)
                .setAction(AirBridgeService.ACTION_SEND_FILES)
                .putExtra(AirBridgeService.EXTRA_PEERS, peerIds.toTypedArray())
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .also { it.clipData = clip }
        )
    }
}
