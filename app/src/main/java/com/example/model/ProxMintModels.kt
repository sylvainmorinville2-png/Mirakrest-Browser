package com.example.model

import java.util.Locale
import java.util.UUID

enum class ProxMintSessionMode(val label: String, val summary: String) {
    ROTATING(
        label = "Rotating",
        summary = "Fresh residential IP on every request (Port 823 HTTP / 824 SOCKS5)"
    ),
    STICKY_USERNAME(
        label = "Sticky (TTL)",
        summary = "Holds one residential IP via sessid + sessttl targeting in username"
    ),
    STICKY_PORT(
        label = "Sticky (Port)",
        summary = "Holds one residential IP on a dedicated sticky port (10000–20000)"
    )
}

enum class ProxMintCountryPreset(val code: String, val label: String) {
    WORLDWIDE("", "Worldwide"),
    US("us", "United States"),
    CA("ca", "Canada"),
    GB("gb", "United Kingdom"),
    DE("de", "Germany"),
    FR("fr", "France"),
    NL("nl", "Netherlands"),
    AU("au", "Australia"),
    JP("jp", "Japan")
}

data class ProxMintProductInfo(
    val id: String,
    val name: String,
    val status: String,
    val remainingGb: Double,
    val totalGb: Double,
    val gatewayHost: String = ProxMintGatewayBuilder.GATEWAY_HOST,
    val httpPort: Int = ProxMintGatewayBuilder.HTTP_PORT,
    val socks5Port: Int = ProxMintGatewayBuilder.SOCKS5_PORT,
    val username: String = "",
    val password: String = ""
)

data class ProxMintAccountSnapshot(
    val walletBalanceUsd: Double?,
    val products: List<ProxMintProductInfo>,
    val summary: String,
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)

data class ProxMintUsageSummary(
    val totalRequests: Long,
    val totalBytes: Long,
    val summary: String
)

data class ProxMintCheckResult(
    val ok: Boolean,
    val exitIp: String,
    val country: String,
    val latencyMs: Long,
    val summary: String
)

/**
 * Pure Kotlin builder for ProxMint Premium Residential Proxy endpoints,
 * geo-targeting username suffixes (`__cr.us;state.california;city.losangeles;sessid.xxx;sessttl.30`),
 * and rotating/sticky port resolution (`gw.proxmint.com`, ports `823`, `824`, `10000..20000`).
 */
object ProxMintGatewayBuilder {
    const val API_BASE_URL = "https://proxmint.com/api/v1"
    const val GATEWAY_HOST = "gw.proxmint.com"
    const val HTTP_PORT = 823
    const val SOCKS5_PORT = 824
    const val STICKY_PORT_MIN = 10000
    const val STICKY_PORT_MAX = 20000

    fun stripTargetingSuffix(username: String): String {
        val trimmed = username.trim()
        val idx = trimmed.indexOf("__")
        return if (idx >= 0) trimmed.substring(0, idx) else trimmed
    }

    fun generateFreshSessionId(): String {
        return "mk" + UUID.randomUUID().toString().replace("-", "").take(8)
    }

    fun generateFreshStickyPort(): Int {
        return (STICKY_PORT_MIN..STICKY_PORT_MAX).random()
    }

    fun resolvePort(
        protocol: ProxyProtocol,
        sessionMode: ProxMintSessionMode,
        stickyPort: Int
    ): Int {
        return when (sessionMode) {
            ProxMintSessionMode.STICKY_PORT -> stickyPort.coerceIn(STICKY_PORT_MIN, STICKY_PORT_MAX)
            ProxMintSessionMode.ROTATING,
            ProxMintSessionMode.STICKY_USERNAME -> when (protocol) {
                ProxyProtocol.SOCKS5 -> SOCKS5_PORT
                ProxyProtocol.HTTP, ProxyProtocol.NONE -> HTTP_PORT
            }
        }
    }

    /**
     * Constructs a ProxMint-compliant targeted proxy username using the official `__` + `;` syntax:
     * `<baseUser>__cr.us;state.california;city.losangeles;zip.90001;asn.7922;sessid.mk12ab34;sessttl.30`
     */
    fun buildTargetedUsername(
        baseUsername: String,
        countryCode: String = "",
        state: String = "",
        city: String = "",
        zip: String = "",
        asn: String = "",
        sessionMode: ProxMintSessionMode = ProxMintSessionMode.ROTATING,
        sessionId: String = "",
        stickyTtlMinutes: Int = 30
    ): String {
        val cleanBase = stripTargetingSuffix(baseUsername)
        if (cleanBase.isBlank()) return ""

        val params = mutableListOf<String>()
        val cleanCountry = countryCode.trim().lowercase(Locale.US).replace(Regex("[^a-z,]"), "")
        if (cleanCountry.isNotBlank()) {
            params.add("cr.$cleanCountry")
            val cleanState = state.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            if (cleanState.isNotBlank()) params.add("state.$cleanState")
            val cleanCity = city.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            if (cleanCity.isNotBlank()) params.add("city.$cleanCity")
            val cleanZip = zip.trim().replace(Regex("[^a-zA-Z0-9]"), "")
            if (cleanZip.isNotBlank()) params.add("zip.$cleanZip")
            val cleanAsn = asn.trim().lowercase(Locale.US).removePrefix("as").replace(Regex("[^0-9]"), "")
            if (cleanAsn.isNotBlank()) params.add("asn.$cleanAsn")
        }

        if (sessionMode == ProxMintSessionMode.STICKY_USERNAME) {
            val cleanSess = sessionId.trim().replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { generateFreshSessionId() }
            params.add("sessid.$cleanSess")
            params.add("sessttl.${stickyTtlMinutes.coerceIn(1, 120)}")
        }

        return if (params.isEmpty()) cleanBase else "${cleanBase}__${params.joinToString(";")}"
    }

    /**
     * Applies ProxMint residential gateway configuration, protocol, port, and targeted username
     * directly onto a ContainerProfile so both GeckoView routing and diagnostics use it immediately.
     */
    fun applyToProfile(
        profile: ContainerProfile,
        protocol: ProxyProtocol = if (profile.proxyProtocol == ProxyProtocol.SOCKS5) ProxyProtocol.SOCKS5 else ProxyProtocol.HTTP,
        baseUsername: String = profile.proxMintBaseUsername.ifBlank { stripTargetingSuffix(profile.proxyUsername) },
        password: String = profile.proxyPassword,
        sessionMode: ProxMintSessionMode = profile.proxMintSessionMode,
        countryCode: String = profile.proxMintCountryCode,
        state: String = profile.proxMintState,
        city: String = profile.proxMintCity,
        zip: String = profile.proxMintZip,
        asn: String = profile.proxMintAsn,
        sessionId: String = profile.proxMintStickySessionId,
        stickyTtlMinutes: Int = profile.proxMintStickyTtlMinutes,
        stickyPort: Int = profile.proxMintStickyPort,
        gatewayHost: String = GATEWAY_HOST
    ): ContainerProfile {
        val effectiveProto = if (protocol == ProxyProtocol.NONE) ProxyProtocol.HTTP else protocol
        val cleanBase = stripTargetingSuffix(baseUsername)
        val effectiveSessionId = sessionId.ifBlank { generateFreshSessionId() }
        val effectivePort = resolvePort(effectiveProto, sessionMode, stickyPort)
        val targetedUser = buildTargetedUsername(
            baseUsername = cleanBase,
            countryCode = countryCode,
            state = state,
            city = city,
            zip = zip,
            asn = asn,
            sessionMode = sessionMode,
            sessionId = effectiveSessionId,
            stickyTtlMinutes = stickyTtlMinutes
        )
        return profile.copy(
            proxMintEnabled = true,
            proxMintBaseUsername = cleanBase,
            proxMintSessionModeName = sessionMode.name,
            proxMintCountryCode = countryCode.trim().lowercase(Locale.US),
            proxMintState = state.trim(),
            proxMintCity = city.trim(),
            proxMintZip = zip.trim(),
            proxMintAsn = asn.trim(),
            proxMintStickySessionId = effectiveSessionId,
            proxMintStickyTtlMinutes = stickyTtlMinutes.coerceIn(1, 120),
            proxMintStickyPort = stickyPort.coerceIn(STICKY_PORT_MIN, STICKY_PORT_MAX),
            proxyProtocolName = effectiveProto.name,
            proxyHost = gatewayHost.trim().ifBlank { GATEWAY_HOST },
            proxyPort = effectivePort,
            proxyUsername = targetedUser,
            proxyPassword = password,
            webrtcPolicyName = if (profile.webrtcPolicy == WebRtcPolicy.DEFAULT) WebRtcPolicy.PROXY_ONLY.name else profile.webrtcPolicyName
        )
    }
}
