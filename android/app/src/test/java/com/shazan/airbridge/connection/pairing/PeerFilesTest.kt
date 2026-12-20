package com.shazan.airbridge.connection.pairing

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeerFilesTest {
    @Test fun parseAllow_missingKeyIsAllowed() {
        assertTrue(PeerFiles.parseAllow(JSONObject("{\"name\":\"PC\"}")))
    }

    @Test fun parseAllow_falseIsDenied() {
        assertFalse(PeerFiles.parseAllow(JSONObject("{\"files\":false}")))
    }

    @Test fun writeAllow_trueRemovesKey() {
        val j = JSONObject().put("files", false)
        PeerFiles.writeAllow(j, true)
        assertFalse(j.has("files"))
        PeerFiles.writeAllow(j, false)
        assertFalse(PeerFiles.parseAllow(j))
    }

    @Test fun carryOver_keepsDeniedFromOldRecord() {
        val old = JSONObject().put("files", false)
        val fresh = JSONObject().put("name", "PC")
        PeerFiles.carryOver(old, fresh)
        assertFalse(PeerFiles.parseAllow(fresh))
    }

    @Test fun carryOver_withNoOldRecordLeavesDefault() {
        val fresh = JSONObject().put("name", "PC")
        PeerFiles.carryOver(null, fresh)
        assertTrue(PeerFiles.parseAllow(fresh))
        assertFalse(fresh.has("files"))
    }

    @Test fun denied_isTheWireReason() {
        assertEquals("denied", PeerFiles.DENIED)
    }
}
