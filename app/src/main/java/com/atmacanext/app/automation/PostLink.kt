package com.atmacanext.app.automation

import java.net.URI
import java.util.Locale

internal data class PostLink(val author: String?, val id: String) {
    val url get() = "https://x.com/${author ?: "i"}/status/$id"

    enum class Route { NATIVE, HTTPS }

    fun uri(route: Route): String = when (route) {
        Route.NATIVE -> "twitter://status?status_id=$id"
        Route.HTTPS -> url
    }

    companion object {
        private val hosts = setOf("x.com", "www.x.com", "mobile.x.com", "twitter.com", "www.twitter.com", "mobile.twitter.com")
        private val path = Regex("^/([A-Za-z0-9_]{1,15}|i/web)/status/([1-9][0-9]{0,19})/?$")

        fun parse(input: String?): PostLink? {
            val uri = runCatching { URI(input?.trim().orEmpty()) }.getOrNull() ?: return null
            if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https") || uri.host?.lowercase(Locale.ROOT) !in hosts ||
                uri.rawUserInfo != null || uri.port != -1) return null
            val match = path.matchEntire(uri.rawPath.orEmpty()) ?: return null
            val handle = match.groupValues[1].lowercase(Locale.ROOT).takeUnless { it == "i" || it == "i/web" }
            return PostLink(handle, match.groupValues[2])
        }
    }
}
