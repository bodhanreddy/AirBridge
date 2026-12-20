package com.shazan.airbridge.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopStateTest {
    @Test fun allows_isFalseWhileStopped() {
        assertFalse(StopState.allows(stopped = true, wanted = true))
        assertFalse(StopState.allows(stopped = true, wanted = false))
    }

    @Test fun allows_followsWantedWhenNotStopped() {
        assertTrue(StopState.allows(stopped = false, wanted = true))
        assertFalse(StopState.allows(stopped = false, wanted = false))
    }
}
