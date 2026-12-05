package com.example.engine

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.data.SecureDnsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

data class DnsTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val resolvedIp: String,
    val message: String
)

/**
 * Lightweight DNS-over-HTTPS (DoH) resolver + OkHttp Dns implementation.
 * Supports both DNS-JSON and RFC 8484 binary wire format (application/dns-message)
 * over standard HTTPS port 443, with in-memory TTL caching and system DNS fallback.
 */
object SecureDnsResolver : Dns {

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    @Volatile
    private var activeProvider: SecureDnsProvider = SecureDnsProvider.SYSTEM

    @Volatile
    private var customDohUrl: String = ""

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    fun configure(provider: SecureDnsProvider, customUrl: String) {
        if (activeProvider != provider || customDohUrl != customUrl.trim()) {
            activeProvider = provider
            customDohUrl = customUrl.trim()
            cache.clear()
        }
    }

    private const val MAX_DOH_RESPONSE_BYTES = 64 * 1024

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
        cache[hostname]?.takeIf { it.expiresAtMs > now }?.let { return it.addresses }

        val resolved = runCatching { queryDoh(endpoint, hostname) }.getOrNull()
        if (!resolved.isNullOrEmpty()) {
            cache[hostname] = CacheEntry(resolved, now + 5 * 60_000L)
            return resolved
        }
        return Dns.SYSTEM.lookup(hostname)
    }

    private fun queryDoh(endpoint: String, hostname: String): List<InetAddress> {
        // Prefer RFC 8484 wire format on /dns-query endpoints (Quad9, Cloudflare, NextDNS, standard port 443)
        if (endpoint.contains("/dns-query", ignoreCase = true)) {
            val wireResult = runCatching { queryDohWire(endpoint, hostname) }.getOrNull()
            if (!wireResult.isNullOrEmpty()) return wireResult
        }
        val jsonResult = runCatching { queryDohJson(endpoint, hostname) }.getOrNull()
        if (!jsonResult.isNullOrEmpty()) return jsonResult
        return runCatching { queryDohWire(endpoint, hostname) }.getOrDefault(emptyList())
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

    private fun queryDohJson(endpoint: String, hostname: String): List<InetAddress> {
        val baseUrl = endpoint.toHttpUrlOrNull() ?: return emptyList()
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
            if (!resp.isSuccessful) return emptyList()
            if (!isPublicRemoteHttpsUrl(resp.request.url.toString())) return emptyList()
            val bytes = resp.body?.byteStream()?.use { readBoundedBytes(it, MAX_DOH_RESPONSE_BYTES) }
                ?: return emptyList()
            val body = bytes.toString(Charsets.UTF_8)
            if (body.isBlank()) return emptyList()
            val json = JSONObject(body)
            val answers = json.optJSONArray("Answer") ?: return emptyList()
            val out = mutableListOf<InetAddress>()
            for (i in 0 until answers.length()) {
                val ans = answers.optJSONObject(i) ?: continue
                val type = ans.optInt("type", -1)
                if (type == 1 || type == 28) {
                    val data = ans.optString("data").trim()
                    if (data.isNotEmpty()) {
                        runCatching { InetAddress.getByName(data) }.getOrNull()?.let(out::add)
                    }
                }
            }
            return out
        }
    }

    private fun queryDohWire(endpoint: String, hostname: String): List<InetAddress> {
        val queryBytes = buildDnsAQueryPacket(hostname)
        val dnsMediaType = "application/dns-message".toMediaType()
        val req = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/dns-message")
            .post(queryBytes.toRequestBody(dnsMediaType))
            .build()
        bootstrapClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            if (!isPublicRemoteHttpsUrl(resp.request.url.toString())) return emptyList()
            val payload = resp.body?.byteStream()?.use { readBoundedBytes(it, MAX_DOH_RESPONSE_BYTES) }
                ?: return emptyList()
            return parseDnsAResponse(payload)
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

    private fun parseDnsAResponse(data: ByteArray): List<InetAddress> {
        if (data.size < 12) return emptyList()
        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        if (anCount <= 0) return emptyList()

        var offset = 12
        repeat(qdCount) {
            offset = skipDnsName(data, offset)
            if (offset < 0 || offset + 4 > data.size) return emptyList()
            offset += 4
        }

        val results = mutableListOf<InetAddress>()
        repeat(anCount) {
            offset = skipDnsName(data, offset)
            if (offset < 0 || offset + 10 > data.size) return results
            val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > data.size) return results
            if ((type == 1 && rdLength == 4) || (type == 28 && rdLength == 16)) {
                val addrBytes = data.copyOfRange(offset, offset + rdLength)
                runCatching { InetAddress.getByAddress(addrBytes) }.getOrNull()?.let(results::add)
            }
            offset += rdLength
        }
        return results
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
            val ips = queryDoh(endpoint, "example.com")
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (ips.isNotEmpty()) {
                DnsTestResult(
                    success = true,
                    latencyMs = elapsed,
                    resolvedIp = ips.first().hostAddress.orEmpty(),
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
