package com.lagradost.cloudstream3.network

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException

/**
 * Resilient DNS wrapper that queries primary DNS (e.g. DoH) and
 * falls back to secondary (e.g. System) if resolution fails or times out.
 */
/**
 * Strips IPv6 addresses from any DNS result, returning IPv4-only.
 * Android TV firmware often has a broken IPv6 stack — looks available but
 * connections silently fail or hang, causing ExoPlayer errors 2004/2001
 * while the same stream works fine on mobile over the same Wi-Fi.
 */
class IPv4OnlyDns(private val delegate: Dns = Dns.SYSTEM) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = delegate.lookup(hostname)
        val ipv4Only = addresses.filterIsInstance<java.net.Inet4Address>()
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
 * Smart Auto-DNS: tries system DNS first, but if an ISP blocks or hijacks the domain
 * (throwing UnknownHostException), automatically falls back to Cloudflare DNS-over-HTTPS.
 */
class AutoFallbackDns(
    private val dohDns: Dns
) : Dns {
    companion object {
        private val STREAMING_HOST_KEYWORDS = listOf(
            "vidplay", "filemoon", "streamwish", "streamtape", "dood", "mixdrop",
            "mp4upload", "superstream", "megacloud", "rabbitstream", "cutt.ly",
            "upcloud", "dokicloud", "embed", "stream", "cloudstream", "hubcloud"
        )
    }

    private fun isPoisonedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress) return true
        val hostAddress = address.hostAddress ?: return false
        return hostAddress == "0.0.0.0" || hostAddress.startsWith("127.") || hostAddress.startsWith("198.18.")
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val lowerHost = hostname.lowercase()
        val preferDoh = STREAMING_HOST_KEYWORDS.any { lowerHost.contains(it) }

        if (preferDoh) {
            try {
                val dohAddrs = dohDns.lookup(hostname).filterNot(::isPoisonedAddress)
                if (dohAddrs.isNotEmpty()) return dohAddrs
            } catch (_: Throwable) {
                // fall through
            }
        }

        return try {
            val systemAddrs = Dns.SYSTEM.lookup(hostname).filterNot(::isPoisonedAddress)
            if (systemAddrs.isNotEmpty()) {
                systemAddrs
            } else {
                dohDns.lookup(hostname).filterNot(::isPoisonedAddress)
            }
        } catch (_: UnknownHostException) {
            dohDns.lookup(hostname).filterNot(::isPoisonedAddress)
        } catch (_: Exception) {
            try {
                dohDns.lookup(hostname).filterNot(::isPoisonedAddress)
            } catch (_: Exception) {
                Dns.SYSTEM.lookup(hostname)
            }
        }
    }
}

/**
 * Based on https://github.com/tachiyomiorg/tachiyomi/blob/master/app/src/main/java/eu/kanade/tachiyomi/network/DohProviders.kt
 */

fun OkHttpClient.Builder.addGenericDns(url: String, ips: List<String>): OkHttpClient.Builder {
    val doh = DnsOverHttps
        .Builder()
        .client(build())
        .url(url.toHttpUrl())
        .bootstrapDnsHosts(
            ips.map { InetAddress.getByName(it) }
        )
        .build()
    return dns(IPv4OnlyDns(ResilientDns(doh, Dns.SYSTEM)))
}

fun OkHttpClient.Builder.addSmartAutoDns(): OkHttpClient.Builder {
    val doh = DnsOverHttps
        .Builder()
        .client(build())
        .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            listOf("1.1.1.1", "1.0.0.1").map { InetAddress.getByName(it) }
        )
        .build()
    return dns(IPv4OnlyDns(AutoFallbackDns(doh)))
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
            // https://www.cloudflare.com/ips/
            listOf(
                "1.1.1.1",
                "1.0.0.1",
                "2606:4700:4700::1111",
                "2606:4700:4700::1001"
            )
        ))

// Commented out as it doesn't work
//fun OkHttpClient.Builder.addOpenDns() = (
//        addGenericDns(
//            "https://doh.opendns.com/dns-query",
//            // https://support.opendns.com/hc/en-us/articles/360038086532-Using-DNS-over-HTTPS-DoH-with-OpenDNS
//            listOf(
//                "208.67.222.222",
//                "208.67.220.220",
//                "2620:119:35::35",
//                "2620:119:53::53",
//            )
//        ))


fun OkHttpClient.Builder.addAdGuardDns() = (
        addGenericDns(
            "https://dns.adguard.com/dns-query",
            // https://github.com/AdguardTeam/AdGuardDNS
            listOf(
                // "Non-filtering"
                "94.140.14.140",
                "94.140.14.141",
            )
        ))

fun OkHttpClient.Builder.addDNSWatchDns() = (
    addGenericDns(
        "https://resolver2.dns.watch/dns-query",
        // https://dns.watch/
        listOf(
            "84.200.69.80",
            "84.200.70.40",
        )
    ))

fun OkHttpClient.Builder.addQuad9Dns() = (
    addGenericDns(
        "https://dns.quad9.net/dns-query",
        // https://www.quad9.net/service/service-addresses-and-features
        listOf(
            "9.9.9.9",
            "149.112.112.112",
        )
    ))

fun OkHttpClient.Builder.addDnsSbDns() = (
        addGenericDns(
            "https://doh.dns.sb/dns-query",
            //https://dns.sb/guide/
            listOf(
                "185.222.222.222",
                "45.11.45.11",
            )
        ))

fun OkHttpClient.Builder.addCanadianShieldDns() = (
        addGenericDns(
            "https://private.canadianshield.cira.ca/dns-query",
            //https://www.cira.ca/en/canadian-shield/configure/summary-cira-canadian-shield-dns-resolver-addresses/
            listOf(
                "149.112.121.10",
                "149.112.122.10",
            )
        ))
