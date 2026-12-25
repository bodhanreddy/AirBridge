package com.shazan.airbridge.update

import org.json.JSONObject

/** GitHub's answer for the fork's latest release. Every green build of main is one, tagged build-<number>. Pure. */
internal object LatestRelease {
    data class Release(val build: Int, val url: String, val size: Long, val sha256: String)

    /** The download of [file], when the release is a newer build than [mine]. A build made outside GitHub Actions (0) is offered nothing. */
    fun newer(json: String, file: String, mine: Int): Release? {
        if (mine <= 0) return null
        val o = JSONObject(json)
        val tag = o.optString("tag_name")
        if (!tag.startsWith("build-")) return null
        val build = tag.removePrefix("build-").toIntOrNull() ?: return null
        if (build <= mine) return null
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name") != file) continue
            val r = Release(build, a.optString("browser_download_url"), a.optLong("size"),
                a.optString("digest").removePrefix("sha256:").lowercase())
            return r.takeIf { it.url.startsWith("https://") && it.size > 0 && it.sha256.length == 64 }
        }
        return null
    }
}
