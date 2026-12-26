package com.shazan.airbridge.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LatestReleaseTest {
    private val sum = "ab".repeat(32)
    private fun json(tag: String = "build-21", digest: String = "sha256:$sum") =
        """{"tag_name":"$tag","assets":[{"name":"AirBridge-Android.apk","size":10,"digest":"$digest","browser_download_url":"https://example.org/a.apk"}]}"""
    private fun newer(j: String, mine: Int = 20) = LatestRelease.newer(j, "AirBridge-Android.apk", mine)

    @Test fun newerBuildIsOffered() = assertEquals(LatestRelease.Release(21, "https://example.org/a.apk", 10, sum), newer(json()))

    @Test fun sameOrOlderBuildIsNot() {
        assertNull(newer(json(), mine = 21))
        assertNull(newer(json(), mine = 22))
    }

    @Test fun localBuildIsOfferedNothing() = assertNull(newer(json(), mine = 0))

    @Test fun otherTagsMissingFileAndMissingChecksumAreIgnored() {
        assertNull(newer(json(tag = "v9.0.0")))
        assertNull(LatestRelease.newer(json(), "other.apk", 20))
        assertNull(newer(json(digest = "")))
    }
}
