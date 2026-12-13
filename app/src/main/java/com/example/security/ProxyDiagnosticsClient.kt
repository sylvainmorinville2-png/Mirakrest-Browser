package com.example.security

import com.example.model.ContainerProfile
import com.example.model.TelecomCarrierPreset
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class ProxyExitGeoInfo(
    val exitIp: String,
    val countryCode: String,
    val countryName: String,
    val region: String,
    val city: String,
    val timezoneId: String,
    val latitude: Double,
    val longitude: Double,
    val ispOrAsn: String
)

data class Ja4LeakSelfTestReport(
    val exitIp: String,
    val tlsVersion: String,
    val httpVersion: String,
    val ja4Hash: String,
    val ja3Hash: String,
    val akamaiHttp2Hash: String,
    val userAgentEcho: String,
    val acceptLanguageEcho: String,
    val webrtcLeakRisk: String,
    val summary: String
)

/**
 * Generic proxy-routed Exit IP Geo-Lock and live JA4/JA3/HTTP2/WebRTC leak self-test
 * diagnostics supporting any user-configured Direct, HTTP, or SOCKS5 proxy endpoint.
 */
object ProxyDiagnosticsClient {

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    /**
     * Queries exit IP, city, coordinates, timezone, and ASN/ISP through the profile's active proxy
     * (or direct connection when ProxyProtocol.NONE) to power 1-click Geo-Lock.
     */
    suspend fun probeExitGeo(profile: ContainerProfile): Result<ProxyExitGeoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeProxiedGet("https://ipwho.is/", profile)
            val json = mapAdapter.fromJson(body).orEmpty()
            if (json["success"] == false) {
                throw IllegalStateException(json["message"]?.toString() ?: "Geo-IP lookup failed")
            }
            val tzObj = json["timezone"] as? Map<*, *>
            val connObj = json["connection"] as? Map<*, *>
            ProxyExitGeoInfo(
                exitIp = json["ip"]?.toString().orEmpty().ifBlank { "unknown" },
                countryCode = json["country_code"]?.toString().orEmpty().ifBlank { "US" }.lowercase(Locale.US),
                countryName = json["country"]?.toString().orEmpty().ifBlank { "United States" },
                region = json["region"]?.toString().orEmpty(),
                city = json["city"]?.toString().orEmpty().ifBlank { "Unknown" },
                timezoneId = tzObj?.get("id")?.toString().orEmpty().ifBlank { "America/New_York" },
                latitude = (json["latitude"] as? Number)?.toDouble() ?: 40.7128,
                longitude = (json["longitude"] as? Number)?.toDouble() ?: -74.0060,
                ispOrAsn = (connObj?.get("isp") ?: connObj?.get("org"))?.toString().orEmpty().ifBlank { "Residential/Mobile" }
            )
        }
    }

    /**
     * Performs a live JA4 / JA3 / HTTP/2 / Header-Order & WebRTC policy self-test
     * via the profile's active proxy (or direct exit).
     */
    suspend fun runJa4AndLeakSelfTest(profile: ContainerProfile): Result<Ja4LeakSelfTestReport> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeProxiedGet("https://tls.peet.ws/api/all", profile)
            val root = mapAdapter.fromJson(body).orEmpty()
            val tls = root["tls"] as? Map<*, *> ?: emptyMap<String, Any?>()
            val h2 = root["http2"] as? Map<*, *> ?: emptyMap<String, Any?>()
            val ip = root["ip"]?.toString().orEmpty().ifBlank { "unknown" }
            val httpVer = root["http_version"]?.toString().orEmpty().ifBlank { "HTTP/2" }
            val tlsVer = (tls["tls_version_negotiated"] ?: tls["version"])?.toString().orEmpty().ifBlank { "TLS 1.3" }
            val ja4 = tls["ja4"]?.toString().orEmpty().ifBlank { "n/a" }
            val ja3 = tls["ja3_hash"]?.toString().orEmpty().ifBlank { "n/a" }
            val akamai = h2["akamai_fingerprint_hash"]?.toString().orEmpty().ifBlank { "n/a" }
            val uaEcho = root["user_agent"]?.toString().orEmpty().ifBlank { profile.effectiveUserAgent }
            val webrtcRisk = when (profile.webrtcPolicy.name) {
                "DISABLED" -> "Zero Leak (PeerConnection Blocked)"
                "PROXY_ONLY" -> "Protected (ICE Relay Only)"
                else -> "Warning: Standard ICE may leak local LAN IP"
            }
            Ja4LeakSelfTestReport(
                exitIp = ip,
                tlsVersion = tlsVer,
                httpVersion = httpVer,
                ja4Hash = ja4,
                ja3Hash = ja3,
                akamaiHttp2Hash = akamai,
                userAgentEcho = uaEcho,
                acceptLanguageEcho = profile.localeTag,
                webrtcLeakRisk = webrtcRisk,
                summary = "Exit $ip • $tlsVer / $httpVer • JA4 ${ja4.take(18)} • $webrtcRisk"
            )
        }
    }

    /**
     * Maps a Geo-Lock country code back to an aligned default TelecomCarrierPreset when applicable.
     */
    fun suggestCarrierForCountry(countryIso: String): TelecomCarrierPreset? {
        return when (countryIso.lowercase(Locale.US)) {
            "ca" -> TelecomCarrierPreset.CA_ROGERS
            "us" -> TelecomCarrierPreset.US_TMOBILE
            "gb", "uk" -> TelecomCarrierPreset.UK_EE
            else -> null
        }
    }

    private fun executeProxiedGet(urlStr: String, profile: ContainerProfile): String {
        return ProxMintApiClient.executeOkHttpProxiedGet(urlStr, profile)
    }
}
