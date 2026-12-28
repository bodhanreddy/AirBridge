package com.shazan.airbridge.ui.devices

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeskModelTest {
    private fun actions(
        link: Link = Link.CONNECTED, phone: Boolean = false, desktop: Boolean = !phone, caps: Set<String> = emptySet(),
        canReceive: Boolean = true, allowFiles: Boolean = true, controllingYou: Boolean = false,
    ) = deskActions(link, phone, desktop, caps, "ctl_target", canReceive, allowFiles, controllingYou)

    @Test fun connectedComputerCanDoEverything() = assertEquals(
        DeskActions(send = true, disconnect = true, trackpad = true, keyboard = true, screen = true), actions())

    @Test fun phoneWithoutControlServiceOnlyGetsTheHint() = assertEquals(
        DeskActions(send = true, disconnect = true, controlHint = true), actions(phone = true))

    @Test fun drivablePhoneNeedsMirrorSourceForScreen() {
        assertEquals(DeskActions(send = true, disconnect = true, trackpad = true, keyboard = true), actions(phone = true, caps = setOf("ctl_target")))
        assertEquals(DeskActions(send = true, disconnect = true, trackpad = true, keyboard = true, screen = true),
            actions(phone = true, caps = setOf("ctl_target", "mirror_source")))
    }

    @Test fun blockedOrUnsupportedFilesHideSend() {
        assertEquals(false, actions(allowFiles = false).send)
        assertEquals(false, actions(canReceive = false).send)
    }

    @Test fun whoControlsThisPhoneIsNotControlledBack() {
        assertEquals(DeskActions(send = true, disconnect = true), actions(controllingYou = true))
        assertEquals(DeskActions(send = true, disconnect = true), actions(phone = true, controllingYou = true))
    }

    @Test fun downOffersOnlyConnect() = assertEquals(DeskActions(connect = true), actions(link = Link.DOWN))

    @Test fun onTheWayOffersOnlyDisconnect() = assertEquals(DeskActions(disconnect = true), actions(link = Link.BUSY))

    @Test fun pickKeepsTheChosenDeviceAndFallsBackWhenItIsGone() {
        val list = listOf("a", "b")
        assertEquals("b", deskPick(list, "b") { it })
        assertEquals("a", deskPick(list, "gone") { it })
        assertEquals("a", deskPick(list, null) { it })
        assertNull(deskPick(emptyList<String>(), "a") { it })
    }
}
