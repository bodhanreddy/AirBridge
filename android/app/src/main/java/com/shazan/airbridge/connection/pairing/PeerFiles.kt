package com.shazan.airbridge.connection.pairing

import org.json.JSONObject

/**
 * The per-device files switch, over a peer's stored JSON record. The key is `files`; it is only ever written as `false`,
 * so a record from before this existed (no key) means "allowed".
 */
object PeerFiles {
    /** `xfer_reject` reason sent when files from that device are switched off. */
    const val DENIED = "denied"
    private const val KEY = "files"

    fun parseAllow(record: JSONObject): Boolean = record.optBoolean(KEY, true)

    fun writeAllow(record: JSONObject, allow: Boolean) {
        if (allow) record.remove(KEY) else record.put(KEY, false)
    }

    /** Re-pairing builds a new record: it keeps what the old one said about files. */
    fun carryOver(old: JSONObject?, into: JSONObject) {
        if (old != null) writeAllow(into, parseAllow(old))
    }
}
