package com.example

import com.example.model.ContainerProfile
import com.example.model.ProxMintGatewayBuilder
import com.example.model.ProxMintSessionMode
import com.example.model.ProxyProtocol
import com.example.model.WebRtcPolicy
import com.example.security.ProxMintApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxMintClientTest {

    @Test
    fun buildTargetedUsername_handlesRotatingGeoStickyAndSuffixStripping() {
        // Worldwide rotating keeps bare base username
        assertEquals(
            "pm_user01",
            ProxMintGatewayBuilder.buildTargetedUsername(
                baseUsername = "pm_user01",
                countryCode = "",
                sessionMode = ProxMintSessionMode.ROTATING
            )
        )

        // State/city/zip/asn are ignored when no country code is specified
        assertEquals(
            "pm_user01",
            ProxMintGatewayBuilder.buildTargetedUsername(
                baseUsername = "pm_user01",
                countryCode = "",
                state = "California",
                city = "Los Angeles",
                zip = "90001",
                asn = "AS7922",
                sessionMode = ProxMintSessionMode.ROTATING
            )
        )

        // Full US + state + city + zip + asn + sticky TTL, also stripping pre-existing __ suffix
        val full = ProxMintGatewayBuilder.buildTargetedUsername(
            baseUsername = "pm_user01__cr.de;sessid.old99",
            countryCode = "US",
            state = "New York",
            city = "New York City",
            zip = "10001",
            asn = "AS7922",
            sessionMode = ProxMintSessionMode.STICKY_USERNAME,
            sessionId = "mk12ab34",
            stickyTtlMinutes = 45
        )
        assertEquals(
            "pm_user01__cr.us;state.newyork;city.newyorkcity;zip.10001;asn.7922;sessid.mk12ab34;sessttl.45",
            full
        )
    }

    @Test
    fun resolvePort_mapsHttpSocks5AndStickyPortBoundsCorrectly() {
        assertEquals(
            823,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.HTTP, ProxMintSessionMode.ROTATING, 12345)
        )
        assertEquals(
            824,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.SOCKS5, ProxMintSessionMode.ROTATING, 12345)
        )
        assertEquals(
            824,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.SOCKS5, ProxMintSessionMode.STICKY_USERNAME, 12345)
        )
        assertEquals(
            14567,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.HTTP, ProxMintSessionMode.STICKY_PORT, 14567)
        )
        assertEquals(
            10000,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.HTTP, ProxMintSessionMode.STICKY_PORT, 500)
        )
        assertEquals(
            20000,
            ProxMintGatewayBuilder.resolvePort(ProxyProtocol.HTTP, ProxMintSessionMode.STICKY_PORT, 25000)
        )
    }

    @Test
    fun applyToProfile_updatesGatewayHostPortAuthAndPromotesWebRtcProtection() {
        val base = ContainerProfile(
            name = "Test Persona",
            webrtcPolicyName = WebRtcPolicy.DEFAULT.name
        )

        val configured = ProxMintGatewayBuilder.applyToProfile(
            profile = base,
            protocol = ProxyProtocol.SOCKS5,
            baseUsername = "acct_demo",
            password = "secret_demo_password",
            sessionMode = ProxMintSessionMode.STICKY_USERNAME,
            countryCode = "us",
            state = "Texas",
            city = "Austin",
            sessionId = "mk998877",
            stickyTtlMinutes = 30
        )

        assertTrue(configured.proxMintEnabled)
        assertEquals(ProxyProtocol.SOCKS5, configured.proxyProtocol)
        assertEquals("gw.proxmint.com", configured.proxyHost)
        assertEquals(824, configured.proxyPort)
        assertEquals("acct_demo", configured.proxMintBaseUsername)
        assertEquals(
            "acct_demo__cr.us;state.texas;city.austin;sessid.mk998877;sessttl.30",
            configured.proxyUsername
        )
        assertEquals("secret_demo_password", configured.proxyPassword)
        assertEquals(WebRtcPolicy.PROXY_ONLY, configured.webrtcPolicy)
    }

    @Test
    fun parseAccountUsageAndGeneratedLines_extractsProxMintApiPayloads() {
        val accountJson = """
            {
              "data": {
                "wallet_balance": 24.5,
                "products": [
                  {
                    "id": "res_premium",
                    "name": "Premium Residential proxies",
                    "status": "active",
                    "remaining_gb": 4.75,
                    "total_gb": 5.0,
                    "gateway": {
                      "host": "gw.proxmint.com",
                      "http_port": 823,
                      "socks5_port": 824
                    },
                    "credentials": {
                      "username": "sample_user_01",
                      "password": "sample_pass_01"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val snapshot = ProxMintApiClient.parseAccountSnapshot(accountJson)
        assertEquals(24.5, snapshot.walletBalanceUsd ?: 0.0, 0.001)
        assertEquals(1, snapshot.products.size)
        val prod = snapshot.products.first()
        assertEquals("Premium Residential proxies", prod.name)
        assertEquals("ACTIVE", prod.status)
        assertEquals(4.75, prod.remainingGb, 0.001)
        assertEquals(5.0, prod.totalGb, 0.001)
        assertEquals("gw.proxmint.com", prod.gatewayHost)
        assertEquals(823, prod.httpPort)
        assertEquals(824, prod.socks5Port)
        assertEquals("sample_user_01", prod.username)
        assertEquals("sample_pass_01", prod.password)

        val usageJson = """
            {
              "usage": [
                {"date": "2026-12-11", "requests": 140, "bytes": 2097152},
                {"date": "2026-12-12", "requests": 60, "bytes": 1048576}
              ]
            }
        """.trimIndent()
        val usage = ProxMintApiClient.parseUsageSummary(usageJson)
        assertEquals(200L, usage.totalRequests)
        assertEquals(3_145_728L, usage.totalBytes)
        assertTrue(usage.summary.contains("200 reqs"))
        assertTrue(usage.summary.contains("3.00 MB"))

        val genJson = """
            {
              "proxies": [
                "http://sample_user_01__cr.us:sample_pass_01@gw.proxmint.com:823",
                {"url": "socks5://sample_user_01__cr.gb:sample_pass_01@gw.proxmint.com:824"}
              ]
            }
        """.trimIndent()
        val lines = ProxMintApiClient.parseGeneratedProxyLines(genJson)
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("gw.proxmint.com:823"))
        assertTrue(lines[1].contains("gw.proxmint.com:824"))
    }

    @Test
    fun isApiKeyConfigured_rejectsPlaceholderAndBlankAcceptsLiveKey() {
        assertFalse(ProxMintApiClient.isApiKeyConfigured(""))
        assertFalse(ProxMintApiClient.isApiKeyConfigured("   "))
        assertFalse(ProxMintApiClient.isApiKeyConfigured("MY_PROXMINT_API_KEY"))
        assertTrue(ProxMintApiClient.isApiKeyConfigured("pmk_live_sample123"))
    }
}
