package com.shazan.airbridge.ui.devices

/** How the Desk sees a device's connection: there, on its way, or not. */
enum class Link { CONNECTED, BUSY, DOWN }

/** What the Desk offers for the device it shows. */
data class DeskActions(
    val send: Boolean = false,
    val connect: Boolean = false,
    val disconnect: Boolean = false,
    val trackpad: Boolean = false,
    val keyboard: Boolean = false,
    val screen: Boolean = false,
    /** A phone that could be controlled once its control service is on. */
    val controlHint: Boolean = false,
)

/**
 * A phone is controllable once it advertises [targetCap]; its screen needs `mirror_source` as well. Whoever is
 * controlling this phone is not controlled back.
 */
fun deskActions(
    link: Link, phone: Boolean, desktop: Boolean, caps: Set<String>, targetCap: String,
    canReceive: Boolean, allowFiles: Boolean, controllingYou: Boolean,
): DeskActions {
    if (link == Link.DOWN) return DeskActions(connect = true)
    if (link == Link.BUSY) return DeskActions(disconnect = true)
    val drive = !controllingYou && (desktop || (phone && targetCap in caps))
    return DeskActions(
        send = canReceive && allowFiles,
        disconnect = true,
        trackpad = drive,
        keyboard = drive,
        screen = drive && (!phone || "mirror_source" in caps),
        controlHint = phone && !controllingYou && !drive,
    )
}

/** The device on the Desk: the one picked if it is still there, else the first. */
fun <T> deskPick(sorted: List<T>, selected: String?, id: (T) -> String): T? =
    sorted.firstOrNull { id(it) == selected } ?: sorted.firstOrNull()
