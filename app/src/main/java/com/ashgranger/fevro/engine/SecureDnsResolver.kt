package com.ashgranger.fevro.engine

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.ashgranger.fevro.data.SecureDnsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

data class DnsTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val resolvedIp: String,
    val message: String
)

data class DnsLookupRecord(
    val addresses: List<InetAddress>,
    val ttlSeconds: Long
)

/**
 * High-speed DNS-over-HTTPS (DoH) resolver + OkHttp Dns implementation.
 * - Supports both DNS-JSON and RFC 8484 binary wire format (application/dns-message) over HTTPS.
 * - Bounded in-memory LRU cache honoring actual DNS record TTLs (clamped to 30s..3600s).
 * - Deduplicates concurrent in-flight lookups for the same hostname.
 * - Exposes a single shared OkHttpClient/ConnectionPool reused across all browser network services.
 */
object SecureDnsResolver : Dns {

    private const val MAX_DOH_RESPONSE_BYTES = 64 * 1024
    internal const val MAX_CACHE_ENTRIES = 256
    internal const val MIN_TTL_SECONDS = 30L
    internal const val DEFAULT_TTL_SECONDS = 300L
    internal const val MAX_TTL_SECONDS = 3600L

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private class InFlightLookup {
        val latch = CountDownLatch(1)
        @Volatile
        var result: DnsLookupRecord? = null
    }

    @Volatile
    private var activeProvider: SecureDnsProvider = SecureDnsProvider.SYSTEM

    @Volatile
    private var customDohUrl: String = ""

    private val cacheLock = Any()
    private val lruCache = object : LinkedHashMap<String, CacheEntry>(MAX_CACHE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    private val inFlightLookups = ConcurrentHashMap<String, InFlightLookup>()

    private val sharedConnectionPool by lazy {
        ConnectionPool(8, 5, TimeUnit.MINUTES)
    }

    private val sharedDispatcher by lazy {
        Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 6
        }
    }

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .cookieJar(CookieJar.NO_COOKIES)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Single shared OkHttpClient backed by [SecureDnsResolver] and a shared connection pool.
     * Callers (`NewsFeedService`, `SearchSuggestionService`, `BrowserRepository`) derive lightweight
     * clients via `sharedHttpClient.newBuilder()` so sockets, TLS sessions, and threads are reused.
     */
    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            .dns(this)
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .cookieJar(CookieJar.NO_COOKIES)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .build()
    }

    fun configure(provider: SecureDnsProvider, customUrl: String) {
        val cleanUrl = customUrl.trim()
        if (activeProvider != provider || customDohUrl != cleanUrl) {
            activeProvider = provider
            customDohUrl = cleanUrl
            clearCache()
        }
    }

    fun clearCache() {
        synchronized(cacheLock) {
            lruCache.clear()
        }
    }

    fun cacheSize(): Int = synchronized(cacheLock) { lruCache.size }

    internal fun getCachedAddresses(hostname: String, nowMs: Long = System.currentTimeMillis()): List<InetAddress>? {
        val key = hostname.lowercase()
        synchronized(cacheLock) {
            val entry = lruCache[key] ?: return null
            if (entry.expiresAtMs <= nowMs) {
                lruCache.remove(key)
                return null
            }
            return entry.addresses
        }
    }

    internal fun putCachedAddresses(
        hostname: String,
        addresses: List<InetAddress>,
        ttlSeconds: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (addresses.isEmpty()) return
        val clampedTtlSec = ttlSeconds.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
        val expiresAt = nowMs + clampedTtlSec * 1000L
        val key = hostname.lowercase()
        synchronized(cacheLock) {
            lruCache[key] = CacheEntry(addresses, expiresAt)
        }
    }

    /**
     * Validates that a URL is an HTTPS endpoint targeting a public host (blocks loopback,
     * link-local, private RFC-1918/ULA addresses, and internal hostnames).
     */
    fun isPublicRemoteHttpsUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        val host = parsed.host.lowercase().trimEnd('.')
        if (host.isBlank() || isPrivateOrInternalHost(host)) return false
        return true
    }

    fun isPrivateOrInternalHost(host: String): Boolean {
        val h = host.lowercase().trim().removePrefix("[").removeSuffix("]").trimEnd('.')
        if (h.isBlank()) return true
        if (h == "localhost" ||
            h.endsWith(".localhost") ||
            h.endsWith(".local") ||
            h.endsWith(".internal") ||
            h.endsWith(".invalid") ||
            h == "0.0.0.0" ||
            h == "::1" ||
            h == "::"
        ) {
            return true
        }
        // Check IPv4/IPv6 numeric literals directly without triggering network DNS
        val looksLikeIpv4 = h.all { it.isDigit() || it == '.' } && h.count { it == '.' } == 3
        val looksLikeIpv6 = h.contains(':')
        if (looksLikeIpv4 || looksLikeIpv6) {
            val addr = runCatching { InetAddress.getByName(h) }.getOrNull() ?: return true
            if (addr.isAnyLocalAddress ||
                addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isMulticastAddress
            ) {
                return true
            }
            val bytes = addr.address
            if (bytes.size == 4) {
                val b0 = bytes[0].toInt() and 0xFF
                val b1 = bytes[1].toInt() and 0xFF
                // Block 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 127.0.0.0/8, 169.254.0.0/16
                if (b0 == 0 || b0 == 127 || (b0 == 100 && b1 in 64..127) || (b0 == 169 && b1 == 254)) {
                    return true
                }
            } else if (bytes.size == 16) {
                val b0 = bytes[0].toInt() and 0xFF
                // Block IPv6 ULA fc00::/7
                if ((b0 and 0xFE) == 0xFC) return true
            }
        }
        return false
    }

    fun resolveEndpointUrl(
        provider: SecureDnsProvider = activeProvider,
        customUrl: String = customDohUrl
    ): String? {
        return when (provider) {
            SecureDnsProvider.SYSTEM -> null
            SecureDnsProvider.CUSTOM -> customUrl.trim().takeIf { isPublicRemoteHttpsUrl(it) }
            else -> provider.dohEndpoint
        }
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val endpoint = resolveEndpointUrl() ?: return Dns.SYSTEM.lookup(hostname)
        val endpointHost = endpoint.toHttpUrlOrNull()?.host
        // Avoid recursive lookup on the DoH resolver's own hostname
        if (endpointHost != null && hostname.equals(endpointHost, ignoreCase = true)) {
            return Dns.SYSTEM.lookup(hostname)
        }

        val now = System.currentTimeMillis()
        getCachedAddresses(hostname, now)?.let { return it }

        // Coalesce concurrent DoH lookups for the same hostname
        val lookupKey = hostname.lowercase()
        val newLookup = InFlightLookup()
        val existing = inFlightLookups.putIfAbsent(lookupKey, newLookup)
        if (existing != null) {
            runCatching { existing.latch.await(4500, TimeUnit.MILLISECONDS) }
            val shared = existing.result
            if (shared != null && shared.addresses.isNotEmpty()) {
                return shared.addresses
            }
            getCachedAddresses(hostname)?.let { return it }
            return Dns.SYSTEM.lookup(hostname)
        }

        try {
            val resolved = runCatching { queryDoh(endpoint, hostname) }.getOrNull()
            newLookup.result = resolved
            if (resolved != null && resolved.addresses.isNotEmpty()) {
                putCachedAddresses(hostname, resolved.addresses, resolved.ttlSeconds, System.currentTimeMillis())
                return resolved.addresses
            }
        } finally {
            newLookup.latch.countDown()
            inFlightLookups.remove(lookupKey, newLookup)
        }
        return Dns.SYSTEM.lookup(hostname)
    }

    private fun queryDoh(endpoint: String, hostname: String): DnsLookupRecord? {
        // Prefer RFC 8484 wire format on /dns-query endpoints (Quad9, Cloudflare, NextDNS, standard port 443)
        if (endpoint.contains("/dns-query", ignoreCase = true)) {
            val wireResult = runCatching { queryDohWire(endpoint, hostname) }.getOrNull()
            if (wireResult != null && wireResult.addresses.isNotEmpty()) return wireResult
        }
        val jsonResult = runCatching { queryDohJson(endpoint, hostname) }.getOrNull()
        if (jsonResult != null && jsonResult.addresses.isNotEmpty()) return jsonResult
        return runCatching { queryDohWire(endpoint, hostname) }.getOrNull()
    }

    private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun queryDohJson(endpoint: String, hostname: String): DnsLookupRecord? {
        val baseUrl = endpoint.toHttpUrlOrNull() ?: return null
        val queryUrl = baseUrl.newBuilder()
            .addQueryParameter("name", hostname)
            .addQueryParameter("type", "A")
            .build()
        val req = Request.Builder()
            .url(queryUrl)
            .header("Accept", "application/dns-json")
            .get()
            .build()
        bootstrapClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            if (!isPublicRemoteHttpsUrl(resp.request.url.toString())) return null
            val bytes = resp.body?.byteStream()?.use { readBoundedBytes(it, MAX_DOH_RESPONSE_BYTES) }
                ?: return null
            val body = bytes.toString(Charsets.UTF_8)
            if (body.isBlank()) return null
            val json = JSONObject(body)
            val answers = json.optJSONArray("Answer") ?: return null
            val out = mutableListOf<InetAddress>()
            var minTtl = Long.MAX_VALUE
            for (i in 0 until answers.length()) {
                val ans = answers.optJSONObject(i) ?: continue
                val type = ans.optInt("type", -1)
                if (type == 1 || type == 28) {
                    val data = ans.optString("data").trim()
                    if (data.isNotEmpty()) {
                        runCatching { InetAddress.getByName(data) }.getOrNull()?.let { addr ->
                            out.add(addr)
                            val ttl = ans.optLong("TTL", DEFAULT_TTL_SECONDS)
                            if (ttl > 0L && ttl < minTtl) minTtl = ttl
                        }
                    }
                }
            }
            if (out.isEmpty()) return null
            val effectiveTtl = if (minTtl == Long.MAX_VALUE) DEFAULT_TTL_SECONDS else minTtl
            return DnsLookupRecord(out, effectiveTtl)
        }
    }

    private fun queryDohWire(endpoint: String, hostname: String): DnsLookupRecord? {
        val queryBytes = buildDnsAQueryPacket(hostname)
        val dnsMediaType = "application/dns-message".toMediaType()
        val req = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/dns-message")
            .post(queryBytes.toRequestBody(dnsMediaType))
            .build()
        bootstrapClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            if (!isPublicRemoteHttpsUrl(resp.request.url.toString())) return null
            val payload = resp.body?.byteStream()?.use { readBoundedBytes(it, MAX_DOH_RESPONSE_BYTES) }
                ?: return null
            return parseDnsAResponseWithTtl(payload)
        }
    }

    private fun buildDnsAQueryPacket(hostname: String): ByteArray {
        val out = ByteArrayOutputStream()
        // 12-byte DNS header: ID=0x0000, Flags=0x0100 (RD=1), QDCOUNT=1
        out.write(byteArrayOf(0x00, 0x00, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        hostname.trim().trimEnd('.').split('.').forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            if (bytes.isNotEmpty() && bytes.size <= 63) {
                out.write(bytes.size)
                out.write(bytes)
            }
        }
        out.write(0) // root terminator
        out.write(byteArrayOf(0x00, 0x01)) // QTYPE = A (1)
        out.write(byteArrayOf(0x00, 0x01)) // QCLASS = IN (1)
        return out.toByteArray()
    }

    internal fun parseDnsAResponseWithTtl(data: ByteArray): DnsLookupRecord? {
        if (data.size < 12) return null
        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        if (anCount <= 0) return null

        var offset = 12
        repeat(qdCount) {
            offset = skipDnsName(data, offset)
            if (offset < 0 || offset + 4 > data.size) return null
            offset += 4
        }

        val results = mutableListOf<InetAddress>()
        var minTtl = Long.MAX_VALUE
        repeat(anCount) {
            offset = skipDnsName(data, offset)
            if (offset < 0 || offset + 10 > data.size) {
                return if (results.isEmpty()) null else DnsLookupRecord(
                    results,
                    if (minTtl == Long.MAX_VALUE) DEFAULT_TTL_SECONDS else minTtl
                )
            }
            val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            val ttl = ((data[offset + 4].toLong() and 0xFFL) shl 24) or
                ((data[offset + 5].toLong() and 0xFFL) shl 16) or
                ((data[offset + 6].toLong() and 0xFFL) shl 8) or
                (data[offset + 7].toLong() and 0xFFL)
            val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > data.size) {
                return if (results.isEmpty()) null else DnsLookupRecord(
                    results,
                    if (minTtl == Long.MAX_VALUE) DEFAULT_TTL_SECONDS else minTtl
                )
            }
            if ((type == 1 && rdLength == 4) || (type == 28 && rdLength == 16)) {
                val addrBytes = data.copyOfRange(offset, offset + rdLength)
                runCatching { InetAddress.getByAddress(addrBytes) }.getOrNull()?.let { addr ->
                    results.add(addr)
                    if (ttl > 0L && ttl < minTtl) minTtl = ttl
                }
            }
            offset += rdLength
        }
        if (results.isEmpty()) return null
        return DnsLookupRecord(
            addresses = results,
            ttlSeconds = if (minTtl == Long.MAX_VALUE) DEFAULT_TTL_SECONDS else minTtl
        )
    }

    private fun skipDnsName(data: ByteArray, start: Int): Int {
        var pos = start
        while (pos < data.size) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) return pos + 1
            if ((len and 0xC0) == 0xC0) return pos + 2
            pos += 1 + len
        }
        return -1
    }

    suspend fun testConnection(
        provider: SecureDnsProvider,
        customUrl: String
    ): DnsTestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val endpoint = resolveEndpointUrl(provider, customUrl)
        if (provider == SecureDnsProvider.SYSTEM) {
            return@withContext runCatching {
                val ips = Dns.SYSTEM.lookup("example.com")
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                DnsTestResult(
                    success = ips.isNotEmpty(),
                    latencyMs = elapsed,
                    resolvedIp = ips.firstOrNull()?.hostAddress.orEmpty(),
                    message = "System DNS reachable (${elapsed} ms)"
                )
            }.getOrElse {
                DnsTestResult(false, 0L, "", "System DNS lookup failed")
            }
        }
        if (endpoint == null) {
            return@withContext DnsTestResult(false, 0L, "", "Enter a valid https:// DoH URL")
        }
        runCatching {
            val record = queryDoh(endpoint, "example.com")
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (record != null && record.addresses.isNotEmpty()) {
                DnsTestResult(
                    success = true,
                    latencyMs = elapsed,
                    resolvedIp = record.addresses.first().hostAddress.orEmpty(),
                    message = "${provider.label} verified (${elapsed} ms)"
                )
            } else {
                DnsTestResult(false, elapsed, "", "No DNS records returned")
            }
        }.getOrElse { err ->
            DnsTestResult(false, 0L, "", err.message ?: "Connection failed")
        }
    }

    fun openAndroidPrivateDnsSettings(context: Context): Boolean {
        val intents = listOf(
            Intent("android.settings.PRIVATE_DNS_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (launched) return true
        }
        return false
    }
}
