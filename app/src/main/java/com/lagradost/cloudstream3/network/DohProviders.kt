package com.lagradost.cloudstream3.network

import android.os.Build
import android.util.Log
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Strips IPv6 addresses from any DNS result, returning IPv4-only.
 * Android TV firmware often has a broken IPv6 stack — looks available but
 * connections silently fail or hang, causing ExoPlayer errors 2004/2001
 * while the same stream works fine on mobile over the same Wi-Fi.
 */
class IPv4OnlyDns(private val delegate: Dns = Dns.SYSTEM) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = delegate.lookup(hostname)
        val ipv4Only = addresses.filterIsInstance<Inet4Address>()
        return ipv4Only.ifEmpty { addresses }
    }
}

class ResilientDns(
    private val primary: Dns,
    private val fallback: Dns = Dns.SYSTEM
) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        return try {
            val addresses = primary.lookup(hostname)
            if (addresses.isNotEmpty()) addresses else fallback.lookup(hostname)
        } catch (_: Exception) {
            fallback.lookup(hostname)
        }
    }
}

/**
 * Cached DNS Record representation.
 * Hot-path lookup returns [addresses] directly with zero allocations.
 */
data class CachedDnsRecord(
    val addresses: List<InetAddress>,
    val expiryTimeMs: Long
)

/**
 * Enterprise-Grade Resilient DNS Resolver with:
 * 1. Multi-tier DoH upstream failover (Cloudflare -> Google -> AdGuard -> Quad9 -> Terminal System)
 * 2. Zero-allocation in-memory L1 cache (<1ms response on cache hits)
 * 3. ISP DNS poisoning & bogon/sinkhole IP rejection (0.0.0.0, 127.0.0.1, RFC 1918 private ranges)
 * 4. IPv4 prioritization for Android TV firmware resilience
 */
class ResilientDnsResolver(
    private val upstreams: List<Dns>,
    private val fallback: Dns = Dns.SYSTEM,
    private val ttlMs: Long = 300_000L // 5 minutes default
) : Dns {

    companion object {
        private const val TAG = "ResilientDns"
        const val MIN_TTL_MS = 60_000L       // 1 minute min
        const val MAX_TTL_MS = 3_600_000L   // 1 hour max
        private const val MAX_CACHE_ENTRIES = 512

        // Known streaming hoster domains that should never accept poisoned ISP bogons
        val STREAMING_HOST_KEYWORDS = listOf(
            "vidplay", "filemoon", "streamwish", "streamtape", "dood", "mixdrop",
            "mp4upload", "superstream", "megacloud", "rabbitstream", "cutt.ly",
            "upcloud", "dokicloud", "embed", "stream", "cloudstream", "hubcloud"
        )

        /**
         * Checks whether an IP address is an ISP sinkhole, loopback, or unauthorized private range bogon.
         */
        fun isPoisonedAddress(address: InetAddress): Boolean {
            if (address.isAnyLocalAddress || address.isLoopbackAddress) return true
            val hostAddress = address.hostAddress ?: return false

            // 0.0.0.0 or 127.x.x.x loopback
            if (hostAddress == "0.0.0.0" || hostAddress.startsWith("127.")) return true

            // ISP benchmark / sinkhole space (198.18.0.0/15)
            if (hostAddress.startsWith("198.18.") || hostAddress.startsWith("198.19.")) return true

            // Link-local (169.254.0.0/16)
            if (hostAddress.startsWith("169.254.")) return true

            // RFC 1918 private IP ranges on public domain resolutions
            if (hostAddress.startsWith("10.") || hostAddress.startsWith("192.168.")) return true
            if (hostAddress.startsWith("172.")) {
                val secondOctet = hostAddress.substringAfter('.').substringBefore('.').toIntOrNull()
                if (secondOctet != null && secondOctet in 16..31) return true
            }

            return false
        }

        /**
         * Fast numeric IP check. Validates if host string is already an IPv4 or IPv6 literal,
         * bypassing DoH queries and preventing UnresolvedAddressException on IP endpoints.
         */
        fun isNumericIpAddress(host: String): Boolean {
            if (host.contains(':')) {
                val clean = host.removePrefix("[").removeSuffix("]")
                if (clean == "::1" || clean == "::") return true
                return try {
                    val addr = InetAddress.getByName(clean)
                    addr is java.net.Inet6Address
                } catch (_: Throwable) {
                    clean.length >= 2 && clean.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' }
                }
            }
            val parts = host.split('.')
            if (parts.size == 4) {
                return parts.all { part ->
                    part.isNotEmpty() && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
                }
            }
            return false
        }
    }

    private val cache = ConcurrentHashMap<String, CachedDnsRecord>()
    val clampedTtlMs = ttlMs.coerceIn(MIN_TTL_MS, MAX_TTL_MS)

    fun clearCache() {
        cache.clear()
    }

    fun getCacheSize(): Int = cache.size

    fun getCachedRecord(hostname: String): CachedDnsRecord? = cache[hostname.lowercase()]

    fun putCachedRecord(hostname: String, addresses: List<InetAddress>, expiryMs: Long) {
        cache[hostname.lowercase()] = CachedDnsRecord(addresses, expiryMs)
    }

    private fun filterAndSanitize(addresses: List<InetAddress>): List<InetAddress> {
        val unpoisoned = addresses.filterNot(::isPoisonedAddress)
        val ipv4Only = unpoisoned.filterIsInstance<Inet4Address>()
        return if (ipv4Only.isNotEmpty()) ipv4Only else unpoisoned
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val lowerHost = hostname.lowercase().trim()
        if (lowerHost.isBlank()) {
            throw UnknownHostException("ResilientDns: Hostname is empty or blank")
        }

        // Fast-path: If hostname is already an IP address literal, resolve directly without querying DoH
        if (isNumericIpAddress(lowerHost)) {
            try {
                val clean = lowerHost.removePrefix("[").removeSuffix("]")
                val ip = try {
                    InetAddress.getByName(clean)
                } catch (_: Throwable) {
                    if (clean == "::1") {
                        InetAddress.getByAddress(clean, ByteArray(16).apply { this[15] = 1 })
                    } else if (clean == "::") {
                        InetAddress.getByAddress(clean, ByteArray(16))
                    } else {
                        throw UnknownHostException("Invalid IP literal: $clean")
                    }
                }
                return listOf(ip)
            } catch (_: Throwable) {
                // If it failed to parse as IP literal, fall through to resolution
            }
        }

        // 1. Hot-Path L1 Cache (Zero temporary wrapper allocations on hit)
        val cached = cache[lowerHost]
        val now = System.currentTimeMillis()
        if (cached != null && now < cached.expiryTimeMs) {
            return cached.addresses
        }

        // Bounded cache maintenance (evict expired entries if cache exceeds capacity)
        if (cache.size > MAX_CACHE_ENTRIES) {
            val iterator = cache.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now >= entry.value.expiryTimeMs) {
                    iterator.remove()
                }
            }
            if (cache.size > MAX_CACHE_ENTRIES) {
                cache.clear()
            }
        }

        var lastException: Throwable? = null

        // 2. Query Multi-Tier Upstream Providers
        for (upstream in upstreams) {
            try {
                val resolved = upstream.lookup(hostname)
                val sanitized = filterAndSanitize(resolved)
                if (sanitized.isNotEmpty()) {
                    cache[lowerHost] = CachedDnsRecord(sanitized, now + clampedTtlMs)
                    return sanitized
                }
            } catch (t: Throwable) {
                lastException = t
            }
        }

        // 3. Terminal Fallback to System DNS
        try {
            val systemResolved = fallback.lookup(hostname)
            val sanitized = filterAndSanitize(systemResolved)
            if (sanitized.isNotEmpty()) {
                cache[lowerHost] = CachedDnsRecord(sanitized, now + clampedTtlMs)
                return sanitized
            }
        } catch (t: Throwable) {
            lastException = t
        }

        val uhe = UnknownHostException("ResilientDns: Unable to resolve hostname $hostname across all DoH tiers")
        lastException?.let { uhe.initCause(it) }
        throw uhe
    }
}

/**
 * Lazy factory for bootstrap DoH clients and upstream resolvers.
 */
object UpstreamDnsFactory {
    val bootstrapClient: OkHttpClient by lazy {
        ensureSecurityProviders()
        OkHttpClient.Builder()
            .connectTimeout(3000, TimeUnit.MILLISECONDS)
            .readTimeout(3000, TimeUnit.MILLISECONDS)
            .writeTimeout(3000, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectionPool(sharedConnectionPool)
            .connectionSpecs(
                listOf(
                    okhttp3.ConnectionSpec.MODERN_TLS,
                    okhttp3.ConnectionSpec.COMPATIBLE_TLS,
                    okhttp3.ConnectionSpec.CLEARTEXT
                )
            )
            .build()
    }

    val cloudflare: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                listOf("1.1.1.1", "1.0.0.1").map { InetAddress.getByName(it) }
            )
            .build()
    }

    val google: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                listOf("8.8.8.8", "8.8.4.4").map { InetAddress.getByName(it) }
            )
            .build()
    }

    val adguard: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://dns.adguard-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                listOf("94.140.14.140", "94.140.14.141").map { InetAddress.getByName(it) }
            )
            .build()
    }

    val quad9: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://dns.quad9.net/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                listOf("9.9.9.9", "149.112.112.112").map { InetAddress.getByName(it) }
            )
            .build()
    }

    /**
     * Builds a default multi-tier resilient resolver (Cloudflare -> Google -> AdGuard -> Quad9).
     */
    fun createDefaultResolver(): ResilientDnsResolver {
        return ResilientDnsResolver(
            upstreams = listOf(cloudflare, google, adguard, quad9),
            fallback = Dns.SYSTEM
        )
    }

    fun createResolverForPrimary(primary: Dns): ResilientDnsResolver {
        val others = listOf(cloudflare, google, adguard, quad9).filter { it != primary }
        return ResilientDnsResolver(
            upstreams = listOf(primary) + others,
            fallback = Dns.SYSTEM
        )
    }
}

/**
 * Smart Auto-DNS: tries resilient multi-tier DoH first, falling back across Cloudflare, Google, AdGuard, Quad9, and System.
 */
class AutoFallbackDns(
    private val dohDns: Dns = UpstreamDnsFactory.cloudflare
) : Dns {
    private val resolver by lazy {
        UpstreamDnsFactory.createResolverForPrimary(dohDns)
    }

    override fun lookup(hostname: String): List<InetAddress> {
        return resolver.lookup(hostname)
    }
}

fun OkHttpClient.Builder.addGenericDns(url: String, ips: List<String>): OkHttpClient.Builder {
    val doh = DnsOverHttps
        .Builder()
        .client(UpstreamDnsFactory.bootstrapClient)
        .url(url.toHttpUrl())
        .bootstrapDnsHosts(
            ips.mapNotNull { ip ->
                try {
                    InetAddress.getByName(ip)
                } catch (_: Throwable) {
                    null
                }
            }.let { list ->
                val v4 = list.filterIsInstance<Inet4Address>()
                if (v4.isNotEmpty()) v4 else list
            }
        )
        .build()
    return dns(UpstreamDnsFactory.createResolverForPrimary(doh))
}

fun OkHttpClient.Builder.addSmartAutoDns(): OkHttpClient.Builder {
    return dns(UpstreamDnsFactory.createDefaultResolver())
}

fun OkHttpClient.Builder.addGoogleDns() = (
    addGenericDns(
        "https://dns.google/dns-query",
        listOf(
            "8.8.4.4",
            "8.8.8.8"
        )
    ))

fun OkHttpClient.Builder.addCloudFlareDns() = (
    addGenericDns(
        "https://cloudflare-dns.com/dns-query",
        listOf(
            "1.1.1.1",
            "1.0.0.1",
            "2606:4700:4700::1111",
            "2606:4700:4700::1001"
        )
    ))

fun OkHttpClient.Builder.addAdGuardDns() = (
    addGenericDns(
        "https://dns.adguard-dns.com/dns-query",
        listOf(
            "94.140.14.140",
            "94.140.14.141"
        )
    ))

fun OkHttpClient.Builder.addDNSWatchDns() = (
    addGenericDns(
        "https://resolver2.dns.watch/dns-query",
        listOf(
            "84.200.69.80",
            "84.200.70.40"
        )
    ))

fun OkHttpClient.Builder.addQuad9Dns() = (
    addGenericDns(
        "https://dns.quad9.net/dns-query",
        listOf(
            "9.9.9.9",
            "149.112.112.112"
        )
    ))

fun OkHttpClient.Builder.addDnsSbDns() = (
    addGenericDns(
        "https://doh.dns.sb/dns-query",
        listOf(
            "185.222.222.222",
            "45.11.45.11"
        )
    ))

fun OkHttpClient.Builder.addCanadianShieldDns() = (
    addGenericDns(
        "https://private.canadianshield.cira.ca/dns-query",
        listOf(
            "149.112.121.10",
            "149.112.122.10"
        )
    ))
