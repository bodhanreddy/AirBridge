package com.shazan.airbridge.share

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SendFilesTest {
    @Test fun canReceive_isTrueWithXfer() {
        assertTrue(SendFiles.canReceive(setOf("clip", "xfer")))
    }

    @Test fun canReceive_isFalseWithoutXfer() {
        assertFalse(SendFiles.canReceive(setOf("clip")))
    }
}
