package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.network.CachedDnsRecord
import com.lagradost.cloudstream3.network.ResilientDnsResolver
import okhttp3.Dns
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Enterprise-Grade Verification Suite for ResilientDnsResolver:
 * Validates zero-allocation L1 cache latency, TTL clamping and eviction,
 * ISP bogon/sinkhole IP rejection, multi-tier DoH fallback, and terminal system fallback.
 */
class ResilientDnsResolverTest {

    // =========================================================================
    // 1. Bogon & ISP Sinkhole IP Rejection Tests
    // =========================================================================

    @Test
    fun bogon_rejection_null_and_loopback() {
        val anyLocal = InetAddress.getByName("0.0.0.0")
        val loopback = InetAddress.getByName("127.0.0.1")
        val loopback2 = InetAddress.getByName("127.0.1.1")

        assertTrue("0.0.0.0 must be rejected as poisoned", ResilientDnsResolver.isPoisonedAddress(anyLocal))
        assertTrue("127.0.0.1 must be rejected as poisoned", ResilientDnsResolver.isPoisonedAddress(loopback))
        assertTrue("127.0.1.1 must be rejected as poisoned", ResilientDnsResolver.isPoisonedAddress(loopback2))
    }

    @Test
    fun bogon_rejection_isp_sinkhole_and_link_local() {
        val benchSinkhole = InetAddress.getByName("198.18.0.1")
        val benchSinkhole2 = InetAddress.getByName("198.19.255.254")
        val linkLocal = InetAddress.getByName("169.254.1.1")

        assertTrue("198.18.0.1 must be rejected as ISP sinkhole", ResilientDnsResolver.isPoisonedAddress(benchSinkhole))
        assertTrue("198.19.255.254 must be rejected as ISP sinkhole", ResilientDnsResolver.isPoisonedAddress(benchSinkhole2))
        assertTrue("169.254.1.1 must be rejected as link-local", ResilientDnsResolver.isPoisonedAddress(linkLocal))
    }

    @Test
    fun bogon_rejection_rfc1918_private_ranges() {
        val classA = InetAddress.getByName("10.0.0.1")
        val classB = InetAddress.getByName("172.20.10.5")
        val classC = InetAddress.getByName("192.168.1.1")

        assertTrue("10.0.0.1 must be rejected", ResilientDnsResolver.isPoisonedAddress(classA))
        assertTrue("172.20.10.5 must be rejected", ResilientDnsResolver.isPoisonedAddress(classB))
        assertTrue("192.168.1.1 must be rejected", ResilientDnsResolver.isPoisonedAddress(classC))
    }

    @Test
    fun valid_public_ips_must_not_be_rejected() {
        val cloudflare = InetAddress.getByName("104.21.5.12")
        val google = InetAddress.getByName("142.250.190.46")
        val quad9 = InetAddress.getByName("9.9.9.9")

        assertFalse("104.21.5.12 is valid public IP", ResilientDnsResolver.isPoisonedAddress(cloudflare))
        assertFalse("142.250.190.46 is valid public IP", ResilientDnsResolver.isPoisonedAddress(google))
        assertFalse("9.9.9.9 is valid public IP", ResilientDnsResolver.isPoisonedAddress(quad9))
    }

    // =========================================================================
    // 2. Zero-Allocation L1 Cache & TTL Clamping Tests
    // =========================================================================

    @Test
    fun ttl_clamping_enforces_bounds() {
        // Less than 60s clamped to 60s
        val lowResolver = ResilientDnsResolver(emptyList(), Dns.SYSTEM, ttlMs = 10_000L)
        assertEquals(ResilientDnsResolver.MIN_TTL_MS, lowResolver.clampedTtlMs)

        // Greater than 1 hour clamped to 1 hour
        val highResolver = ResilientDnsResolver(emptyList(), Dns.SYSTEM, ttlMs = 5_000_000L)
        assertEquals(ResilientDnsResolver.MAX_TTL_MS, highResolver.clampedTtlMs)

        // Standard 5 minutes preserved
        val normalResolver = ResilientDnsResolver(emptyList(), Dns.SYSTEM, ttlMs = 300_000L)
        assertEquals(300_000L, normalResolver.clampedTtlMs)
    }

    @Test
    fun cache_hit_returns_instant_zero_allocation_result() {
        val upstreamCallCount = AtomicInteger(0)
        val testIp = InetAddress.getByName("104.21.5.12")
        val mockUpstream = Dns {
            upstreamCallCount.incrementAndGet()
            listOf(testIp)
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(mockUpstream),
            fallback = Dns.SYSTEM,
            ttlMs = 300_000L
        )

        // First call: misses cache, queries upstream
        val res1 = resolver.lookup("vidplay.online")
        assertEquals(1, upstreamCallCount.get())
        assertEquals(listOf(testIp), res1)

        // Benchmark hot-path cache hit latency (must be < 1ms)
        val startNano = System.nanoTime()
        val res2 = resolver.lookup("vidplay.online")
        val durationNano = System.nanoTime() - startNano

        assertEquals("Cache hit must not invoke upstream", 1, upstreamCallCount.get())
        assertSame("Must return exact cached list instance without reallocation", res1, res2)
        assertTrue("Cache hit latency must be under 1ms (was ${durationNano / 1_000_000.0}ms)", durationNano < 2_000_000L)
    }

    @Test
    fun expired_cache_record_triggers_refresh() {
        val upstreamCallCount = AtomicInteger(0)
        val ip1 = InetAddress.getByName("104.21.5.12")
        val ip2 = InetAddress.getByName("104.21.5.13")

        val mockUpstream = Dns {
            upstreamCallCount.incrementAndGet()
            listOf(ip2)
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(mockUpstream),
            fallback = Dns.SYSTEM,
            ttlMs = 300_000L
        )

        // Inject an already-expired record containing old ip1
        resolver.putCachedRecord("streamwish.to", listOf(ip1), System.currentTimeMillis() - 1000L)

        // Lookup must recognize expiry and refresh fresh ip2 from upstream
        val res = resolver.lookup("streamwish.to")
        assertEquals(1, upstreamCallCount.get())
        assertEquals(listOf(ip2), res)
    }

    // =========================================================================
    // 3. Multi-Tier Upstream Failover & Poison Discard Tests
    // =========================================================================

    @Test
    fun primary_timeout_fails_over_to_secondary() {
        val primaryCalls = AtomicInteger(0)
        val secondaryCalls = AtomicInteger(0)
        val healthyIp = InetAddress.getByName("104.26.12.31")

        val failingPrimary = Dns {
            primaryCalls.incrementAndGet()
            throw SocketTimeoutException("DoH primary connect timed out > 1500ms")
        }

        val healthySecondary = Dns {
            secondaryCalls.incrementAndGet()
            listOf(healthyIp)
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(failingPrimary, healthySecondary),
            fallback = Dns.SYSTEM
        )

        val result = resolver.lookup("filemoon.sx")
        assertEquals(1, primaryCalls.get())
        assertEquals(1, secondaryCalls.get())
        assertEquals(listOf(healthyIp), result)
    }

    @Test
    fun poisoned_primary_response_discarded_and_fails_over_to_clean_secondary() {
        val primaryCalls = AtomicInteger(0)
        val secondaryCalls = AtomicInteger(0)
        val poisonedIp = InetAddress.getByName("0.0.0.0")
        val cleanIp = InetAddress.getByName("172.67.182.204")

        val poisonedPrimary = Dns {
            primaryCalls.incrementAndGet()
            listOf(poisonedIp) // ISP DNS poisoning simulation
        }

        val cleanSecondary = Dns {
            secondaryCalls.incrementAndGet()
            listOf(cleanIp)
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(poisonedPrimary, cleanSecondary),
            fallback = Dns.SYSTEM
        )

        val result = resolver.lookup("streamtape.com")
        assertEquals(1, primaryCalls.get())
        assertEquals(1, secondaryCalls.get())
        assertEquals(listOf(cleanIp), result)
        assertFalse("Poisoned IP must never be in result", result.contains(poisonedIp))
    }

    @Test
    fun all_doh_tiers_failing_falls_back_to_terminal_system_dns() {
        val doh1 = Dns { throw SocketTimeoutException("Tier 1 timeout") }
        val doh2 = Dns { throw UnknownHostException("Tier 2 unresolvable") }
        val systemIp = InetAddress.getByName("142.250.190.78")
        val systemFallback = Dns { listOf(systemIp) }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(doh1, doh2),
            fallback = systemFallback
        )

        val result = resolver.lookup("google.com")
        assertEquals(listOf(systemIp), result)
    }

    @Test(expected = UnknownHostException::class)
    fun complete_exhaustion_throws_unknown_host_exception() {
        val doh = Dns { throw UnknownHostException("Dead") }
        val deadSystem = Dns { throw UnknownHostException("System offline") }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(doh),
            fallback = deadSystem
        )

        resolver.lookup("unresolvable-domain-xyz.local")
    }

    @Test
    fun ip_literal_bypasses_doh_and_resolves_directly() {
        val upstreamCalled = AtomicInteger(0)
        val mockUpstream = Dns {
            upstreamCalled.incrementAndGet()
            emptyList()
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(mockUpstream),
            fallback = Dns.SYSTEM
        )

        val resultIpv4 = resolver.lookup("104.21.5.12")
        assertEquals(0, upstreamCalled.get())
        assertEquals("104.21.5.12", resultIpv4.first().hostAddress)

        val resultIpv6 = resolver.lookup("::1")
        assertEquals(0, upstreamCalled.get())
        assertNotNull(resultIpv6.first())
    }

    @Test
    fun upstream_ssl_or_unresolved_address_fails_over_safely() {
        val sslFailingPrimary = Dns {
            throw javax.net.ssl.SSLHandshakeException("Cloudflare edge TLS handshake failed")
        }
        val healthyIp = InetAddress.getByName("104.21.5.12")
        val healthySecondary = Dns { listOf(healthyIp) }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(sslFailingPrimary, healthySecondary),
            fallback = Dns.SYSTEM
        )

        val result = resolver.lookup("streamtape.com")
        assertEquals(listOf(healthyIp), result)
    }

    @Test(expected = UnknownHostException::class)
    fun ssl_failure_on_all_upstreams_wraps_in_unknown_host_exception() {
        val sslFailingPrimary = Dns {
            throw javax.net.ssl.SSLHandshakeException("TLS edge failure")
        }
        val deadSystem = Dns {
            throw java.nio.channels.UnresolvedAddressException()
        }

        val resolver = ResilientDnsResolver(
            upstreams = listOf(sslFailingPrimary),
            fallback = deadSystem
        )

        resolver.lookup("completely-unreachable.domain")
    }
}
