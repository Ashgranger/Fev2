package com.ashgranger.fevro.engine

import java.net.URI
import java.util.Locale

/**
 * Pure-Kotlin browser engine helpers for Desktop Mode URL/User-Agent handling and
 * defense-in-depth security validation (scheme guards, HTTPS-First upgrades, redirect
 * credential isolation, sandboxed local HTML CSP wrapping, and executable download checks).
 */
object BrowserEngineGuards {

    const val FALLBACK_CHROMIUM_VERSION = "131.0.0.0"

    private val BLOCKED_NAVIGATION_SCHEMES = setOf(
        "file",
        "content",
        "javascript",
        "data",
        "about",
        "android-app",
        "blob",
        "vbscript"
    )

    private val BLOCKED_SUBRESOURCE_SCHEMES = setOf(
        "file",
        "content",
        "android-app"
    )

    private val ALLOWED_EXTERNAL_SCHEMES = setOf(
        "mailto",
        "tel",
        "sms",
        "smsto",
        "geo",
        "market",
        "intent"
    )

    private val DANGEROUS_DOWNLOAD_EXTENSIONS = setOf(
        ".apk",
        ".xapk",
        ".apks",
        ".apkm",
        ".dex",
        ".jar",
        ".so",
        ".sh",
        ".exe",
        ".msi",
        ".bat",
        ".scr"
    )

    private val DANGEROUS_DOWNLOAD_MIMES = setOf(
        "application/vnd.android.package-archive",
        "application/java-archive",
        "application/x-msdownload",
        "application/x-sh",
        "application/x-executable",
        "application/x-sharedlib"
    )

    private val CHROME_VERSION_REGEX = Regex("""Chrome/(\d+(?:\.\d+){1,3})""")

    private const val LOCAL_HTML_CSP_META =
        "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src data:; media-src 'none'; connect-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none';\">"

    fun extractChromiumVersion(defaultSystemUa: String?): String {
        if (defaultSystemUa.isNullOrBlank()) return FALLBACK_CHROMIUM_VERSION
        val match = CHROME_VERSION_REGEX.find(defaultSystemUa)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: FALLBACK_CHROMIUM_VERSION
    }

    fun extractChromiumMajorVersion(chromiumVersion: String): String {
        return chromiumVersion.substringBefore('.').takeIf { it.all(Char::isDigit) && it.isNotEmpty() } ?: "131"
    }

    fun buildDesktopUserAgent(defaultSystemUa: String?): String {
        val chromeVer = extractChromiumVersion(defaultSystemUa)
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Safari/537.36"
    }

    fun buildMobileUserAgent(defaultSystemUa: String?): String {
        val chromeVer = extractChromiumVersion(defaultSystemUa)
        return "Mozilla/5.0 (Linux; Android 15; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Mobile Safari/537.36"
    }

    /**
     * Rewrites mobile-specific subdomains & query flags so toggling Desktop Site genuinely loads
     * the full desktop experience on sites like YouTube, Wikipedia, Facebook, Reddit, IMDb, X, etc.
     */
    fun rewriteUrlForDesktopMode(rawUrl: String, desktopEnabled: Boolean): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase(Locale.US) ?: return trimmed

        var newHost = host
        val queryPairs = parseQueryPairs(uri.rawQuery).toMutableList()
        var queryChanged = false

        if (desktopEnabled) {
            when {
                host == "m.youtube.com" || host == "mobile.youtube.com" -> {
                    newHost = "www.youtube.com"
                    queryChanged = upsertQueryParam(queryPairs, "app", "desktop") || queryChanged
                }
                host == "www.youtube.com" || host == "youtube.com" -> {
                    val hasMobileAppParam = queryPairs.any { (k, v) ->
                        k.equals("app", ignoreCase = true) && v.equals("m", ignoreCase = true)
                    }
                    if (hasMobileAppParam) {
                        queryChanged = upsertQueryParam(queryPairs, "app", "desktop") || queryChanged
                    }
                }
                host.endsWith(".m.wikipedia.org") -> {
                    newHost = host.replace(".m.wikipedia.org", ".wikipedia.org")
                }
                host == "m.wikipedia.org" -> {
                    newHost = "wikipedia.org"
                }
                host == "m.facebook.com" || host == "mbasic.facebook.com" || host == "touch.facebook.com" -> {
                    newHost = "www.facebook.com"
                }
                host == "mobile.twitter.com" || host == "m.twitter.com" -> {
                    newHost = "twitter.com"
                }
                host == "mobile.x.com" || host == "m.x.com" -> {
                    newHost = "x.com"
                }
                host == "m.reddit.com" || host == "i.reddit.com" -> {
                    newHost = "www.reddit.com"
                }
                host == "m.imdb.com" -> {
                    newHost = "www.imdb.com"
                }
                host == "m.twitch.tv" -> {
                    newHost = "www.twitch.tv"
                }
                host.startsWith("mobile.") && host.removePrefix("mobile.").contains('.') -> {
                    newHost = host.removePrefix("mobile.")
                }
                host.startsWith("m.") && host.removePrefix("m.").contains('.') -> {
                    newHost = "www." + host.removePrefix("m.")
                }
            }
        } else {
            // Turning desktop mode OFF: strip explicit desktop-forcing query flags on YouTube
            if (host == "www.youtube.com" || host == "youtube.com" || host == "m.youtube.com") {
                val removed = queryPairs.removeAll { (k, v) ->
                    (k.equals("app", ignoreCase = true) && v.equals("desktop", ignoreCase = true)) ||
                        k.equals("persist_app", ignoreCase = true)
                }
                if (removed) queryChanged = true
            }
        }

        if (newHost == host && !queryChanged) {
            return trimmed
        }

        val rebuiltQuery = if (queryPairs.isEmpty()) {
            null
        } else {
            queryPairs.joinToString("&") { (k, v) -> if (v == null) k else "$k=$v" }
        }
        return runCatching {
            rebuildUriPreservingEncoding(
                scheme = uri.scheme,
                userInfo = uri.rawUserInfo,
                host = newHost,
                port = uri.port,
                rawPath = uri.rawPath,
                rawQuery = rebuiltQuery,
                rawFragment = uri.rawFragment
            )
        }.getOrDefault(trimmed)
    }

    fun isMobileSubdomainHost(host: String): Boolean {
        val h = host.lowercase(Locale.US).trim()
        if (h.isBlank()) return false
        return h.startsWith("m.") && h.removePrefix("m.").contains('.') ||
            h.startsWith("mobile.") && h.removePrefix("mobile.").contains('.') ||
            h.endsWith(".m.wikipedia.org") ||
            h == "mbasic.facebook.com" ||
            h == "touch.facebook.com"
    }

    fun isBlockedNavigationScheme(scheme: String?): Boolean {
        val s = scheme?.lowercase(Locale.US)?.trim().orEmpty()
        return s.isEmpty() || s in BLOCKED_NAVIGATION_SCHEMES
    }

    fun isBlockedSubresourceScheme(scheme: String?): Boolean {
        val s = scheme?.lowercase(Locale.US)?.trim().orEmpty()
        return s in BLOCKED_SUBRESOURCE_SCHEMES
    }

    fun isAllowedExternalAppScheme(scheme: String?): Boolean {
        val s = scheme?.lowercase(Locale.US)?.trim().orEmpty()
        return s in ALLOWED_EXTERNAL_SCHEMES
    }

    fun isPrivateOrLoopbackHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val h = host.lowercase(Locale.US).trim().trim('[', ']')
        if (h == "localhost" || h.endsWith(".local") || h.endsWith(".localhost") || h == "0.0.0.0" || h == "::1") {
            return true
        }
        if (h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.") || h.startsWith("169.254.")) {
            return true
        }
        if (h.startsWith("fc") || h.startsWith("fd") || h.startsWith("fe80:")) {
            return h.contains(':')
        }
        if (h.startsWith("172.")) {
            val secondOctet = h.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (secondOctet != null && secondOctet in 16..31) return true
        }
        return false
    }

    fun upgradeToHttpsIfEligible(rawUrl: String, httpsOnlyMode: Boolean): String {
        if (!httpsOnlyMode) return rawUrl
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host ?: return trimmed
        if (isPrivateOrLoopbackHost(host)) return trimmed
        return "https://" + trimmed.substring("http://".length)
    }

    /**
     * Prevents session cookies or auth headers from leaking when an HTTP download redirects
     * across different hosts.
     */
    fun shouldStripSensitiveHeadersOnRedirect(originalHost: String?, targetHost: String?): Boolean {
        val orig = originalHost?.lowercase(Locale.US)?.trim()?.trimEnd('.').orEmpty()
        val target = targetHost?.lowercase(Locale.US)?.trim()?.trimEnd('.').orEmpty()
        if (orig.isEmpty() || target.isEmpty()) return true
        return orig != target
    }

    /**
     * Blocks public downloads from redirecting into private/loopback LAN services.
     */
    fun isUnsafeRedirectTarget(originalHost: String?, targetScheme: String?, targetHost: String?): Boolean {
        val scheme = targetScheme?.lowercase(Locale.US).orEmpty()
        if (scheme != "http" && scheme != "https") return true
        if (!isPrivateOrLoopbackHost(originalHost) && isPrivateOrLoopbackHost(targetHost)) {
            return true
        }
        return false
    }

    /**
     * Injects a strict Content-Security-Policy into locally opened HTML files so untrusted files
     * cannot execute scripts, load remote trackers, or exfiltrate local data over the network.
     */
    fun wrapLocalHtmlWithCsp(html: String): String {
        val headMatch = Regex("<head(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE).find(html)
        if (headMatch != null) {
            val insertPos = headMatch.range.last + 1
            return buildString(html.length + LOCAL_HTML_CSP_META.length + 2) {
                append(html, 0, insertPos)
                append('\n')
                append(LOCAL_HTML_CSP_META)
                append(html, insertPos, html.length)
            }
        }
        return "$LOCAL_HTML_CSP_META\n$html"
    }

    fun isDangerousExecutableDownload(fileName: String, mimeType: String?): Boolean {
        val lowerName = fileName.trim().lowercase(Locale.US)
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        if (cleanMime in DANGEROUS_DOWNLOAD_MIMES) return true
        return DANGEROUS_DOWNLOAD_EXTENSIONS.any { lowerName.endsWith(it) }
    }

    private fun parseQueryPairs(rawQuery: String?): List<Pair<String, String?>> {
        if (rawQuery.isNullOrEmpty()) return emptyList()
        return rawQuery.split('&').filter { it.isNotEmpty() }.map { part ->
            val eq = part.indexOf('=')
            if (eq == -1) part to null else part.substring(0, eq) to part.substring(eq + 1)
        }
    }

    private fun upsertQueryParam(
        pairs: MutableList<Pair<String, String?>>,
        key: String,
        value: String
    ): Boolean {
        var found = false
        var changed = false
        val iter = pairs.listIterator()
        while (iter.hasNext()) {
            val (k, v) = iter.next()
            if (k.equals(key, ignoreCase = true)) {
                if (!found) {
                    found = true
                    if (v != value) {
                        iter.set(key to value)
                        changed = true
                    }
                } else {
                    iter.remove()
                    changed = true
                }
            }
        }
        if (!found) {
            pairs.add(key to value)
            changed = true
        }
        return changed
    }

    private fun rebuildUriPreservingEncoding(
        scheme: String,
        userInfo: String?,
        host: String,
        port: Int,
        rawPath: String?,
        rawQuery: String?,
        rawFragment: String?
    ): String {
        return buildString {
            append(scheme).append("://")
            if (!userInfo.isNullOrEmpty()) {
                append(userInfo).append('@')
            }
            append(host)
            if (port != -1) {
                append(':').append(port)
            }
            if (!rawPath.isNullOrEmpty()) {
                append(rawPath)
            }
            if (!rawQuery.isNullOrEmpty()) {
                append('?').append(rawQuery)
            }
            if (!rawFragment.isNullOrEmpty()) {
                append('#').append(rawFragment)
            }
        }
    }
}
