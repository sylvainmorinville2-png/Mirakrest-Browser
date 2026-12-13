package com.example

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ExperimentalAntidetectAndDeficienciesTest {

    @Test
    fun miraketDnsCatalog_containsAll20ResolversWithExactIpsAndExcludesDns0Eu() {
        assertEquals(10, MiraketDnsCatalog.top10Public.size)
        assertEquals(10, MiraketDnsCatalog.uncommonNiche.size)
        assertEquals(20, MiraketDnsCatalog.allResolvers.size)

        // Verify Top 10 Public resolvers & IPv4 addresses
        val cf = MiraketDnsCatalog.findById("cloudflare")
        assertEquals("1.1.1.1", cf.ipv4Primary)
        assertEquals("1.0.0.1", cf.ipv4Secondary)
        assertTrue(cf.supportsDoh)

        val q9 = MiraketDnsCatalog.findById("quad9")
        assertEquals("9.9.9.9", q9.ipv4Primary)
        assertEquals("149.112.112.112", q9.ipv4Secondary)

        val google = MiraketDnsCatalog.findById("google_dns")
        assertEquals("8.8.8.8", google.ipv4Primary)
        assertEquals("8.8.4.4", google.ipv4Secondary)

        val adguard = MiraketDnsCatalog.findById("adguard")
        assertEquals("94.140.14.14", adguard.ipv4Primary)
        assertEquals("94.140.15.15", adguard.ipv4Secondary)

        val opendns = MiraketDnsCatalog.findById("opendns")
        assertEquals("208.67.222.222", opendns.ipv4Primary)
        assertEquals("208.67.220.220", opendns.ipv4Secondary)

        val nextdns = MiraketDnsCatalog.findById("nextdns")
        assertTrue(nextdns.supportsCustomNextDnsId)
        assertEquals("https://dns.nextdns.io/ab12cd", nextdns.effectiveDohUrl("ab12cd"))
        assertEquals("https://dns.nextdns.io", nextdns.effectiveDohUrl(""))

        val clean = MiraketDnsCatalog.findById("cleanbrowsing")
        assertEquals("185.228.168.9", clean.ipv4Primary)
        val comodo = MiraketDnsCatalog.findById("comodo_secure")
        assertEquals("8.26.56.26", comodo.ipv4Primary)
        val dnsWatch = MiraketDnsCatalog.findById("dns_watch")
        assertEquals("84.200.69.80", dnsWatch.ipv4Primary)
        val verisign = MiraketDnsCatalog.findById("verisign")
        assertEquals("64.6.64.6", verisign.ipv4Primary)

        // Verify 10 Uncommon / Niche resolvers
        assertEquals("185.222.222.222", MiraketDnsCatalog.findById("dns_sb").ipv4Primary)
        assertEquals("95.85.95.85", MiraketDnsCatalog.findById("gcore_dns").ipv4Primary)
        assertEquals("195.140.195.21", MiraketDnsCatalog.findById("trex_finland").ipv4Primary)
        assertEquals("62.76.76.62", MiraketDnsCatalog.findById("msk_ix").ipv4Primary)
        assertEquals("129.250.35.250", MiraketDnsCatalog.findById("ntt_gin").ipv4Primary)
        assertEquals("101.101.101.101", MiraketDnsCatalog.findById("quad101_twnic").ipv4Primary)
        assertEquals("74.82.42.42", MiraketDnsCatalog.findById("hurricane_electric").ipv4Primary)
        assertEquals("77.88.8.8", MiraketDnsCatalog.findById("yandex_dns").ipv4Primary)
        assertEquals("64.6.64.6", MiraketDnsCatalog.findById("verisign_niche").ipv4Primary)
        assertEquals("80.80.80.80", MiraketDnsCatalog.findById("freenom_world").ipv4Primary)

        // Ensure retired dns0.eu is never included
        assertFalse(MiraketDnsCatalog.allResolvers.any { it.name.contains("dns0", ignoreCase = true) || it.dohUrl.contains("dns0.eu", ignoreCase = true) })
    }

    @Test
    fun miraketGeoCatalogAndProxMintBuilder_wireCountryProvinceCityAndProtocols() {
        val usProvinces = MiraketGeoCatalog.provincesForCountry("us")
        assertTrue(usProvinces.any { it.code == "california" })
        val caCities = MiraketGeoCatalog.citiesForProvince("us", "california")
        assertTrue(caCities.contains("Los Angeles"))

        val base = ContainerProfile(name = "Test Profile")
        val socksProfile = ProxMintGatewayBuilder.applyToProfile(
            profile = base,
            protocol = ProxyProtocol.SOCKS5,
            baseUsername = "user123",
            password = "secret",
            sessionMode = ProxMintSessionMode.ROTATING,
            countryCode = "ca",
            state = "ontario",
            city = "Toronto"
        )
        assertEquals(ProxyProtocol.SOCKS5, socksProfile.proxyProtocol)
        assertEquals(824, socksProfile.proxyPort)
        assertEquals(ProxMintGatewayBuilder.GATEWAY_HOST, socksProfile.proxyHost)
        assertTrue(socksProfile.proxyUsername.contains("cr.ca"))
        assertTrue(socksProfile.proxyUsername.contains("state.ontario"))
        assertTrue(socksProfile.proxyUsername.contains("city.toronto"))

        val httpProfile = ProxMintGatewayBuilder.applyToProfile(
            profile = base,
            protocol = ProxyProtocol.HTTP,
            baseUsername = "user123",
            password = "secret",
            sessionMode = ProxMintSessionMode.ROTATING,
            countryCode = "us",
            state = "texas",
            city = "Dallas"
        )
        assertEquals(ProxyProtocol.HTTP, httpProfile.proxyProtocol)
        assertEquals(823, httpProfile.proxyPort)
    }

    @Test
    fun webRtcLeakAnalyzer_accuratelyClassifiesDisabledRelayLocalAndPublicLeaks() {
        val disabled = WebRtcLeakAnalyzer.evaluate(
            policy = WebRtcPolicy.DISABLED,
            proxyActive = true,
            exitIpObserved = "198.51.100.12",
            localInterfaceIps = listOf("192.168.1.44"),
            rawIceCandidates = emptyList(),
            blockedByPolicy = true
        )
        assertEquals(WebRtcLeakVerdict.NO_LEAK_DISABLED, disabled.verdict)
        assertTrue(disabled.verdict.isSafe)

        val relayOnly = WebRtcLeakAnalyzer.evaluate(
            policy = WebRtcPolicy.PROXY_ONLY,
            proxyActive = true,
            exitIpObserved = "198.51.100.12",
            localInterfaceIps = listOf("192.168.1.44"),
            rawIceCandidates = listOf("candidate:1 1 udp 16777295 198.51.100.12 52011 typ relay"),
            blockedByPolicy = false
        )
        assertEquals(WebRtcLeakVerdict.NO_LEAK_RELAY_LOCKED, relayOnly.verdict)
        assertTrue(relayOnly.verdict.isSafe)
        assertEquals(listOf("198.51.100.12"), relayOnly.iceRelayCandidates)

        val localExposed = WebRtcLeakAnalyzer.evaluate(
            policy = WebRtcPolicy.DEFAULT,
            proxyActive = false,
            exitIpObserved = "203.0.113.5",
            localInterfaceIps = listOf("192.168.1.44"),
            rawIceCandidates = listOf("candidate:0 1 udp 2122260223 192.168.1.44 55102 typ host"),
            blockedByPolicy = false
        )
        assertEquals(WebRtcLeakVerdict.CAUTION_LOCAL_EXPOSED, localExposed.verdict)
        assertFalse(localExposed.verdict.isSafe)

        val publicLeak = WebRtcLeakAnalyzer.evaluate(
            policy = WebRtcPolicy.DEFAULT,
            proxyActive = true,
            exitIpObserved = "198.51.100.12",
            localInterfaceIps = listOf("192.168.1.44"),
            rawIceCandidates = listOf("candidate:2 1 udp 1686052607 203.0.113.99 61234 typ srflx raddr 192.168.1.44 rport 61234"),
            blockedByPolicy = false
        )
        assertEquals(WebRtcLeakVerdict.LEAK_DETECTED, publicLeak.verdict)
        assertEquals(listOf("203.0.113.99"), publicLeak.iceSrflxCandidates)
    }

    @Test
    fun humanCadenceTrafficEngine_respectsTwoPlaneSplitClampedDelaysAndOrderPerturbation() {
        // Default flags on ContainerProfile MUST be OFF for experimental #6 & #12, ON for CAPTCHA shield
        val defaultProfile = ContainerProfile(name = "Default")
        assertFalse(defaultProfile.humanCadenceShapingEnabled)
        assertFalse(defaultProfile.consentApiDegradationEnabled)
        assertTrue(defaultProfile.captchaCompatibilityShieldEnabled)

        // User-blocking and challenge URLs must never be shaped
        assertEquals(
            TrafficPlane.USER_BLOCKING,
            HumanCadenceTrafficEngine.classifyRequest("https://example.com/app.js", "script")
        )
        assertEquals(
            TrafficPlane.STREAMING_BYPASS,
            HumanCadenceTrafficEngine.classifyRequest("https://challenges.cloudflare.com/turnstile/v0/api.js", "script")
        )
        assertEquals(
            TrafficPlane.STREAMING_BYPASS,
            HumanCadenceTrafficEngine.classifyRequest("https://www.google.com/recaptcha/api2/anchor", "sub_frame")
        )
        assertEquals(
            TrafficPlane.STREAMING_BYPASS,
            HumanCadenceTrafficEngine.classifyRequest("https://cdn.example.com/live/stream.m3u8", "media")
        )
        assertEquals(
            TrafficPlane.BEACON_FLUSH,
            HumanCadenceTrafficEngine.classifyRequest("https://metrics.example.com/collect", "beacon", isKeepaliveBeacon = true, isPageHiding = true)
        )
        assertEquals(
            TrafficPlane.BACKGROUND,
            HumanCadenceTrafficEngine.classifyRequest("https://metrics.example.com/analytics/collect", "fetch")
        )
        // Unknown resources default conservatively to USER_BLOCKING
        assertEquals(
            TrafficPlane.USER_BLOCKING,
            HumanCadenceTrafficEngine.classifyRequest("https://shop.example.com/api/cart", "fetch")
        )

        // Log-normal delays are clamped & bypass returns 0
        assertEquals(0, HumanCadenceTrafficEngine.sampleLogNormalDelayMs(SessionCadenceMood.FAST_READER, TrafficShapingMode.BYPASS))
        val rng = Random(42L)
        repeat(50) {
            val d = HumanCadenceTrafficEngine.sampleLogNormalDelayMs(SessionCadenceMood.DISTRACTED, TrafficShapingMode.STRICT, maxDelayMs = 1800, random = rng)
            assertTrue("Delay $d out of bounds", d in 40..1800)
        }

        // Reading dwell stays clamped inside mood window
        val shortDwell = HumanCadenceTrafficEngine.estimateReadingDwellMs(100, SessionCadenceMood.IDLE_SCROLLER)
        val longDwell = HumanCadenceTrafficEngine.estimateReadingDwellMs(999_999, SessionCadenceMood.IDLE_SCROLLER)
        assertTrue(shortDwell in SessionCadenceMood.IDLE_SCROLLER.readingDwellMinMs..SessionCadenceMood.IDLE_SCROLLER.readingDwellMaxMs)
        assertEquals(SessionCadenceMood.IDLE_SCROLLER.readingDwellMaxMs, longDwell)

        // Order perturbation preserves items deterministically
        val input = listOf("a", "b", "c", "d", "e")
        val p1 = HumanCadenceTrafficEngine.perturbIndependentOrder(input, seed = 777L)
        val p2 = HumanCadenceTrafficEngine.perturbIndependentOrder(input, seed = 777L)
        assertEquals(p1, p2)
        assertEquals(input.toSet(), p1.toSet())
    }

    @Test
    fun personaCoherentStubFactory_alignsWithProfileAndEscalatesCorrectly() {
        val prof = ContainerProfile(
            name = "Stub Test",
            webglVendor = "ARM",
            webglRenderer = "Mali-G715",
            batteryLevelPercent = 77,
            geoCityLabel = "Toronto"
        )
        val webglStub = PersonaCoherentStubFactory.describeCoherentStub(GatedApiCapability.WEBGL, prof)
        assertTrue(webglStub.contains("ARM") && webglStub.contains("Mali-G715"))

        val geoStub = PersonaCoherentStubFactory.describeCoherentStub(GatedApiCapability.GEOLOCATION, prof)
        assertTrue(geoStub.contains("Toronto"))
        assertEquals(ApiCapabilityTier.HIGH_RISK, GatedApiCapability.GEOLOCATION.tier)
        assertFalse(GatedApiCapability.GEOLOCATION.canBeStubbedSafely)

        assertFalse(PersonaCoherentStubFactory.shouldAutoEscalate(probeCount = 1, usedInRenderPath = false, threshold = 3))
        assertTrue(PersonaCoherentStubFactory.shouldAutoEscalate(probeCount = 3, usedInRenderPath = false, threshold = 3))
        assertTrue(PersonaCoherentStubFactory.shouldAutoEscalate(probeCount = 1, usedInRenderPath = true, threshold = 5))
    }

    @Test
    fun webDateTimeFormatter_parsesFormatsAndClampsHtml5Inputs() {
        val dateMillis = WebDateTimeFormatter.parseInitialUtcDateMillis(WebDateTimeKind.DATE, "2026-07-15")
        assertEquals("2026-07-15", WebDateTimeFormatter.formatValue(WebDateTimeKind.DATE, dateMillis))

        val (h, m) = WebDateTimeFormatter.parseInitialHourMinute("2026-07-15T14:35")
        assertEquals(14, h)
        assertEquals(35, m)
        assertEquals("14:35", WebDateTimeFormatter.formatValue(WebDateTimeKind.TIME, dateMillis, h, m))
        assertEquals("2026-07-15T14:35", WebDateTimeFormatter.formatValue(WebDateTimeKind.DATETIME_LOCAL, dateMillis, h, m))
        assertEquals("2026-07", WebDateTimeFormatter.formatValue(WebDateTimeKind.MONTH, dateMillis))

        val clampedLow = WebDateTimeFormatter.clampToBounds(WebDateTimeKind.DATE, "2020-01-01", "2025-01-01", "2027-12-31")
        assertEquals("2025-01-01", clampedLow)
        val clampedHigh = WebDateTimeFormatter.clampToBounds(WebDateTimeKind.DATE, "2030-05-05", "2025-01-01", "2027-12-31")
        assertEquals("2027-12-31", clampedHigh)
    }
}
