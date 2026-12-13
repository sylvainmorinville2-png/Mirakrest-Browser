package com.example.engine

import android.content.Context
import com.example.model.ContainerProfile
import com.example.model.ProxyProtocol
import com.example.model.WebRtcPolicy
import java.io.File

data class Http2AkamaiCoherenceAudit(
    val isFullyCoherent: Boolean,
    val score: Int,
    val claimedBrowserFamily: String,
    val wireEngineFamily: String = "Gecko 135 (Necko C++ / NSS TLS 1.3)",
    val h2PseudoHeaderOrder: String = ":method, :path, :authority, :scheme (m,p,a,s)",
    val h2SettingsFingerprint: String = "1:65536;4:131072;5:16384|12517377",
    val expectedJa4Prefix: String = "t13d1715h2_5b57614c22b0",
    val clientHintsWireState: String,
    val cppConfigActive: Boolean,
    val antiBotLayersSummary: String,
    val findings: List<String>
)

/**
 * Generates native GeckoView C++ runtime configuration YAML (`geckoview-config.yaml`) consumed directly
 * by `libxul.so` (Necko HTTP/2, NSS TLS 1.3, WebRTC C++ ICE/mDNS, SpiderMonkey & Layout font visibility)
 * via `GeckoRuntimeSettings.Builder().configFilePath(...)`, and audits HTTP/2 Akamai + TLS JA4 wire coherence.
 */
object GeckoCppConfigEngine {

    private const val CONFIG_FILE_NAME = "mirakest-geckoview-config.yaml"
    const val GECKO_RELEASE_VERSION = "135.0"

    /**
     * Builds and writes the native GeckoView YAML preference file read directly by Mozilla's C++ engine
     * at runtime startup (and kept updated whenever container network/WebRTC/TLS posture changes).
     */
    fun writeRuntimeConfigYaml(
        context: Context,
        profile: ContainerProfile,
        dohEnabled: Boolean = true,
        dohUri: String = profile.dohEndpoint
    ): File {
        val outFile = File(context.filesDir, CONFIG_FILE_NAME)
        val yaml = buildYamlContent(profile, dohEnabled, dohUri)
        runCatching {
            outFile.writeText(yaml, Charsets.UTF_8)
        }
        return outFile
    }

    fun buildYamlContent(
        profile: ContainerProfile,
        dohEnabled: Boolean = true,
        dohUri: String = profile.dohEndpoint
    ): String {
        val strictWebRtcDisabled = profile.webrtcPolicy == WebRtcPolicy.DISABLED
        val proxyOnlyIce = profile.webrtcPolicy == WebRtcPolicy.PROXY_ONLY
        val hasProxy = profile.proxyProtocol != ProxyProtocol.NONE && profile.proxyHost.isNotBlank()
        val trrMode = if (dohEnabled && dohUri.isNotBlank()) 2 else 0
        val cleanDohUri = dohUri.replace("\"", "").trim()

        // Authentic Firefox/Gecko 135 Android C++ Necko HTTP/2 + NSS TLS 1.3 + ICE + Font visibility prefs
        return buildString {
            appendLine("# Mirakest Native C++ GeckoView Engine Config (libxul / Necko / NSS / SpiderMonkey)")
            appendLine("prefs:")
            // 1. SpiderMonkey C++ Automation & Navigator Hygiene
            appendLine("  dom.webdriver.enabled: false")
            appendLine("  marionette.enabled: false")
            appendLine("  remote.enabled: false")
            // 2. C++ Necko HTTP/2 Akamai Frame & Flow-Control Alignment (Authentic Gecko Mobile Profile)
            appendLine("  network.http.http2.enabled: true")
            appendLine("  network.http.http2.websockets: true")
            appendLine("  network.http.http2.enforce-tls-profile: true")
            appendLine("  network.http.spdy.default-concurrent: 100")
            appendLine("  network.http.spdy.default-hpack-buffer: 65536")
            appendLine("  network.http.spdy.send-buffer-size: 131072")
            appendLine("  network.http.http3.enable: ${!hasProxy}")
            // 3. C++ NSS TLS 1.3 / JA4 Handshake Coherence (TLS 1.2–1.3, ML-KEM/X25519, ECH GREASE)
            appendLine("  security.tls.version.min: 3")
            appendLine("  security.tls.version.max: 4")
            appendLine("  security.tls.enable_0rtt_data: true")
            appendLine("  security.tls.ech.grease_http3: true")
            appendLine("  security.ssl.enable_ocsp_stapling: true")
            // 4. C++ WebRTC PeerConnection & mDNS / Host Candidate Gates
            appendLine("  media.peerconnection.enabled: ${!strictWebRtcDisabled}")
            appendLine("  media.peerconnection.ice.default_address_only: ${proxyOnlyIce || hasProxy}")
            appendLine("  media.peerconnection.ice.no_host: $proxyOnlyIce")
            appendLine("  media.peerconnection.ice.proxy_only_if_behind_proxy: true")
            appendLine("  media.peerconnection.ice.obfuscate_host_addresses: true")
            appendLine("  media.navigator.permission.disabled: false")
            // 5. C++ Layout Font-Visibility Isolation (Blocks installed-APK/custom-font enumeration without breaking locale)
            appendLine("  layout.css.font-visibility.standard: ${if (profile.hermeticFontMetricsEnabled) 1 else 3}")
            appendLine("  layout.css.font-visibility.trackingprotection: 1")
            // 6. C++ DNS-over-HTTPS (Trusted Recursive Resolver) & Proxy Remote DNS Leak Prevention
            appendLine("  network.trr.mode: $trrMode")
            if (cleanDohUri.isNotBlank()) {
                appendLine("  network.trr.uri: \"$cleanDohUri\"")
            }
            appendLine("  network.proxy.socks_remote_dns: true")
            // 7. Battery / Gamepad / Beacon C++ Surface Tightening
            appendLine("  dom.gamepad.enabled: false")
            appendLine("  beacon.enabled: true")
        }
    }

    /**
     * Computes the wire-coherent User-Agent string when `http2AkamaiCoherentModeEnabled` is ON,
     * preserving mobile vs desktop OS posture from the active persona while ensuring 100% alignment
     * with Gecko's C++ NSS JA4 TLS handshake and Necko `:method,:path,:authority,:scheme` HTTP/2 frames.
     */
    fun resolveWireUserAgent(profile: ContainerProfile): String {
        val rawUa = profile.effectiveUserAgent
        if (!profile.http2AkamaiCoherentModeEnabled) return rawUa

        val lower = rawUa.lowercase()
        val alreadyGecko = lower.contains("gecko/") && !lower.contains("like gecko") && lower.contains("firefox/")
        if (alreadyGecko) return rawUa

        return when {
            lower.contains("windows nt") ->
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:$GECKO_RELEASE_VERSION) Gecko/20100101 Firefox/$GECKO_RELEASE_VERSION"
            lower.contains("x11; linux") && !lower.contains("android") ->
                "Mozilla/5.0 (X11; Linux x86_64; rv:$GECKO_RELEASE_VERSION) Gecko/20100101 Firefox/$GECKO_RELEASE_VERSION"
            else -> {
                // Extract Android OS major version if present in the device preset UA (default Android 15)
                val androidVer = Regex("android\\s+(\\d{1,2})").find(lower)?.groupValues?.getOrNull(1) ?: "15"
                "Mozilla/5.0 (Android $androidVer; Mobile; rv:$GECKO_RELEASE_VERSION) Gecko/$GECKO_RELEASE_VERSION Firefox/$GECKO_RELEASE_VERSION"
            }
        }
    }

    /**
     * Audits whether the active container's User-Agent, Client Hints, HTTP/2 Akamai frame profile,
     * TLS JA4 signature, and anti-bot JS stealth layers agree without cross-layer contradictions.
     */
    fun auditHttp2AndJa4Coherence(profile: ContainerProfile): Http2AkamaiCoherenceAudit {
        val effectiveWireUa = resolveWireUserAgent(profile)
        val uaLower = effectiveWireUa.lowercase()
        val isGeckoWireUa = uaLower.contains("gecko/") && !uaLower.contains("like gecko")
        val isSafariWireUa = uaLower.contains("iphone") || (uaLower.contains("safari/") && !uaLower.contains("chrome/"))

        val claimedFamily = when {
            isGeckoWireUa -> "Gecko / Mobile RV $GECKO_RELEASE_VERSION"
            isSafariWireUa -> "WebKit / iOS Safari"
            else -> "Blink / Chromium"
        }

        val findings = mutableListOf<String>()
        var score = 100

        if (!isGeckoWireUa) {
            score -= 28
            findings.add(
                "HTTP/2 Akamai Mismatch Risk: UA claims $claimedFamily (which sends :method,:authority,:scheme,:path on BoringSSL), while engine wire stack sends Gecko m,p,a,s + NSS JA4. Enable 'HTTP/2 Akamai & JA4 Wire-Coherent Mode' to eliminate this mismatch."
            )
        }

        val chState = if (isGeckoWireUa || profile.http2AkamaiCoherentModeEnabled) {
            "Clean (Sec-CH-UA suppressed — matches real Gecko HTTP/2 wire)"
        } else if (profile.clientHintsAlignEnabled) {
            "Emitting Sec-CH-UA Client Hints on NSS TLS socket"
        } else {
            "Unaligned Client Hints"
        }

        if (!profile.cppGeckoEngineHardeningEnabled) {
            score -= 14
            findings.add("Native C++ geckoview-config.yaml hardening is disabled; C++ ICE/font/TLS defaults rely on JS layer only.")
        }
        if (!profile.zeroRaceDocStartStealthEnabled) {
            score -= 18
            findings.add("Zero-Race document_start script registration is off; fast inline <head> anti-bot scripts may observe a 1–3ms boot race.")
        }
        if (!profile.workerAndIframeRealmSyncEnabled) {
            score -= 18
            findings.add("Worker & Cross-Realm iframe sync is off; CreepJS/DataDome Blob Workers or about:blank iframes can diff raw prototypes.")
        }
        if (!profile.descriptorAndStackHygieneEnabled) {
            score -= 12
            findings.add("Native Property Descriptor & Error.stack scrubbing is off; deep prototype inspection may spot non-native getters.")
        }

        val activeLayers = buildList {
            if (profile.cppGeckoEngineHardeningEnabled) add("C++ YAML")
            if (profile.http2AkamaiCoherentModeEnabled) add("H2/JA4 Lock")
            if (profile.zeroRaceDocStartStealthEnabled) add("0ms doc_start")
            if (profile.workerAndIframeRealmSyncEnabled) add("Worker+iframe")
            if (profile.descriptorAndStackHygieneEnabled) add("Descriptor+Stack")
        }

        val clampedScore = score.coerceIn(0, 100)
        return Http2AkamaiCoherenceAudit(
            isFullyCoherent = clampedScore >= 90 && isGeckoWireUa,
            score = clampedScore,
            claimedBrowserFamily = claimedFamily,
            clientHintsWireState = chState,
            cppConfigActive = profile.cppGeckoEngineHardeningEnabled,
            antiBotLayersSummary = if (activeLayers.isEmpty()) "Baseline Only" else activeLayers.joinToString(" • "),
            findings = findings
        )
    }
}
