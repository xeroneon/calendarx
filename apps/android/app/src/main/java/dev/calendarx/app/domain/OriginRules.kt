package dev.calendarx.app.domain

/**
 * Pure origin rules, mirroring the Capacitor shell's `ServerProbe` (same health contract):
 * `GET <origin>/api/health` must answer `{ok:true,data:{name:"calendarx",...}}`.
 * Kept free of `android.*` so the JVM tests cover the exact rules.
 */
object OriginRules {

    /**
     * Normalize a user-typed server entry to `scheme://host[:port]`.
     * Missing scheme defaults to https; paths, queries and trailing slashes are dropped.
     * Returns null for a blank or non-http(s) / unparseable entry.
     */
    fun normalize(raw: String): String? {
        var text = raw.trim()
        if (text.isEmpty()) return null
        if (!text.contains("://")) text = "https://$text"
        return try {
            val uri = java.net.URI(text)
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            if (scheme != "http" && scheme != "https") return null
            buildString {
                append(scheme).append("://").append(host)
                if (uri.port != -1) append(':').append(uri.port)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** True when the normalized origin is plain HTTP (self-hosted LAN case). */
    fun isCleartext(origin: String): Boolean =
        normalize(origin)?.startsWith("http://") == true

    /**
     * Validate the CalendarX server name reported by `/api/health`.
     * Returns null when the server is CalendarX, otherwise the message to show the user.
     */
    fun healthFailure(name: String?): String? {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return "That server answered, but it did not identify itself as CalendarX."
        }
        if (trimmed != "calendarx") {
            return "That server is '$trimmed', not a CalendarX instance."
        }
        return null
    }
}
