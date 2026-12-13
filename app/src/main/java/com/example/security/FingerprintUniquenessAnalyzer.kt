package com.example.security

import com.example.model.*
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class UniquenessRiskTier(val label: String, val badge: String) {
    CROWD_BLENDED("Crowd-Blended (Low Uniqueness)", "BLENDED"),
    MODERATELY_DISTINCT("Moderately Distinct", "MODERATE"),
    HIGHLY_UNIQUE("Highly Unique — Trackable", "UNIQUE"),
    CRITICAL_EXPOSURE("Critical Leak / Contradiction", "EXPOSED")
}

data class EntropySurfaceVector(
    val name: String,
    val observedValue: String,
    val entropyBits: Double,
    val maxBits: Double,
    val status: String, // "PROTECTED", "MODERATE", "EXPOSED"
    val note: String
)

data class SessionVulnerabilityItem(
    val id: String,
    val severity: FindingSeverity,
    val title: String,
    val whyVulnerable: String,
    val howToImprove: String,
    val quickFixId: String,
    val quickFixLabel: String
)

data class LiveDomFingerprintSnapshot(
    val pageUrl: String = "",
    val userAgent: String = "",
    val platform: String = "",
    val webglVendor: String = "",
    val webglRenderer: String = "",
    val screenMetrics: String = "",
    val timezone: String = "",
    val language: String = "",
    val hardwareConcurrency: Int = 0,
    val deviceMemoryGb: Int = 0,
    val canvasHashPreview: String = "",
    val webrtcStatus: String = "",
    val gpcEnabled: Boolean = false,
    val capturedAtEpochMs: Long = System.currentTimeMillis()
)

data class FingerprintUniquenessReport(
    val privacyScore: Int,
    val totalEntropyBits: Double,
    val crowdBucketSizeEstimate: Long,
    val crowdAnonymityLabel: String,
    val uniquenessTier: UniquenessRiskTier,
    val verdictSummary: String,
    val vectors: List<EntropySurfaceVector>,
    val vulnerabilities: List<SessionVulnerabilityItem>,
    val recommendations: List<String>,
    val liveDomSnapshot: LiveDomFingerprintSnapshot? = null
)

/**
 * Evaluates actual active container persona, global browser settings, network/proxy state,
 * WebRTC leak results, and live page tripwires to report:
 * 1. Accurate Shannon entropy & fingerprint uniqueness tier
 * 2. Exact factors making the current browser session vulnerable
 * 3. Concrete actions (with 1-tap auto-remediation) to improve privacy
 */
object FingerprintUniquenessAnalyzer {

    private val countryTimezonePrefixes = mapOf(
        "us" to listOf("America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Phoenix"),
        "ca" to listOf("America/Toronto", "America/Vancouver", "America/Edmonton", "America/Winnipeg", "America/Regina", "America/Halifax"),
        "gb" to listOf("Europe/London"),
        "de" to listOf("Europe/Berlin"),
        "fr" to listOf("Europe/Paris"),
        "nl" to listOf("Europe/Amsterdam"),
        "es" to listOf("Europe/Madrid"),
        "it" to listOf("Europe/Rome"),
        "ch" to listOf("Europe/Zurich"),
        "se" to listOf("Europe/Stockholm"),
        "pl" to listOf("Europe/Warsaw"),
        "au" to listOf("Australia/Sydney", "Australia/Melbourne", "Australia/Brisbane"),
        "jp" to listOf("Asia/Tokyo"),
        "sg" to listOf("Asia/Singapore"),
        "kr" to listOf("Asia/Seoul"),
        "in" to listOf("Asia/Kolkata"),
        "ae" to listOf("Asia/Dubai"),
        "br" to listOf("America/Sao_Paulo"),
        "mx" to listOf("America/Mexico_City"),
        "za" to listOf("Africa/Johannesburg")
    )

    private val countryDefaultLocales = mapOf(
        "us" to "en-US",
        "ca" to "en-CA",
        "gb" to "en-GB",
        "de" to "de-DE",
        "fr" to "fr-FR",
        "nl" to "nl-NL",
        "es" to "es-ES",
        "it" to "it-IT",
        "ch" to "de-CH",
        "se" to "sv-SE",
        "pl" to "pl-PL",
        "au" to "en-AU",
        "jp" to "ja-JP",
        "sg" to "en-SG",
        "kr" to "ko-KR",
        "in" to "en-IN",
        "ae" to "en-AE",
        "br" to "pt-BR",
        "mx" to "es-MX",
        "za" to "en-ZA"
    )

    fun analyze(
        profile: ContainerProfile,
        settings: BrowserSettingsEntity,
        webRtcReport: WebRtcLeakTestReport? = null,
        tripwireEvents: List<FingerprinterTripwireEvent> = emptyList(),
        liveDomSnapshot: LiveDomFingerprintSnapshot? = null
    ): FingerprintUniquenessReport {
        val coherence = FingerprintCoherenceValidator.validate(profile)
        val vectors = mutableListOf<EntropySurfaceVector>()
        val vulnerabilities = mutableListOf<SessionVulnerabilityItem>()
        val recommendations = mutableListOf<String>()

        // 1. Network IP & Residential Proxy Routing
        val hasProxy = profile.proxyProtocol != ProxyProtocol.NONE && profile.proxyHost.isNotBlank()
        if (hasProxy) {
            vectors.add(
                EntropySurfaceVector(
                    name = "IP & Network Exit",
                    observedValue = "${profile.proxyProtocol.name} via ${profile.proxyHost}:${profile.proxyPort}",
                    entropyBits = 0.8,
                    maxBits = 4.5,
                    status = "PROTECTED",
                    note = "Origin ISP/cellular IP masked behind configured proxy tunnel."
                )
            )
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "IP & Network Exit",
                    observedValue = "Direct Connection (No Proxy)",
                    entropyBits = 3.9,
                    maxBits = 4.5,
                    status = "EXPOSED",
                    note = "Sites observe your direct carrier/ISP public IPv4/IPv6 address."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_direct_ip",
                    severity = FindingSeverity.HIGH,
                    title = "Direct Public IP Address Exposed",
                    whyVulnerable = "Without a residential SOCKS5/HTTPS proxy, every visited domain sees your real ISP or mobile carrier IP and ASN, linking sessions even across container resets.",
                    howToImprove = "Enable a residential proxy exit in Miraket Network (SOCKS5 :824 or HTTPS :823) with Sticky Session matching your container region.",
                    quickFixId = "OPEN_MIRAKET_PROXY",
                    quickFixLabel = "Open Miraket Proxy"
                )
            )
            recommendations.add("Route container traffic through Miraket Network residential SOCKS5 (:824) with remote DNS proxying enabled.")
        }

        // 2. WebRTC STUN / ICE Candidate Surface
        val webrtcLeaky = profile.webrtcPolicy == WebRtcPolicy.DEFAULT ||
            webRtcReport?.verdict == WebRtcLeakVerdict.LEAK_DETECTED ||
            webRtcReport?.verdict == WebRtcLeakVerdict.CAUTION_LOCAL_EXPOSED
        if (webrtcLeaky) {
            vectors.add(
                EntropySurfaceVector(
                    name = "WebRTC ICE / STUN",
                    observedValue = webRtcReport?.verdict?.label ?: profile.webrtcPolicy.label,
                    entropyBits = 3.6,
                    maxBits = 4.0,
                    status = "EXPOSED",
                    note = "Standard ICE allows UDP STUN probes to bypass HTTP/SOCKS proxies."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_webrtc_ice",
                    severity = if (hasProxy) FindingSeverity.CRITICAL else FindingSeverity.HIGH,
                    title = "WebRTC STUN / Local Interface Leak Risk",
                    whyVulnerable = "RTCPeerConnection in Standard ICE mode can discover your real WAN IP and local LAN addresses over UDP, bypassing proxy tunnels.",
                    howToImprove = "Lock WebRTC to 'Force Proxy / Relay Only' or 'Strict Block (No PeerConnection)'.",
                    quickFixId = "LOCK_WEBRTC",
                    quickFixLabel = "Lock WebRTC"
                )
            )
            recommendations.add("Lock WebRTC ICE policy to Proxy Relay Only (or Disabled) and verify with the Miraket WebRTC Leak Test.")
        } else {
            val bits = if (profile.webrtcPolicy == WebRtcPolicy.DISABLED) 0.3 else 0.5
            vectors.add(
                EntropySurfaceVector(
                    name = "WebRTC ICE / STUN",
                    observedValue = profile.webrtcPolicy.label,
                    entropyBits = bits,
                    maxBits = 4.0,
                    status = "PROTECTED",
                    note = "Direct UDP STUN srflx and local host candidates are suppressed."
                )
            )
        }

        // 3. User-Agent, OS & Engine Coherence
        val uaText = liveDomSnapshot?.userAgent?.takeIf { it.isNotBlank() } ?: profile.effectiveUserAgent
        if (coherence.score < 85) {
            val topIssue = coherence.issues.firstOrNull()
            vectors.add(
                EntropySurfaceVector(
                    name = "Engine & OS Coherence",
                    observedValue = "${coherence.score}/100 (${topIssue?.title ?: "Drift"})",
                    entropyBits = 3.5,
                    maxBits = 4.0,
                    status = "EXPOSED",
                    note = topIssue?.detail ?: "Cross-layer mismatch stands out to bot/fraud classifiers."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_coherence_mismatch",
                    severity = FindingSeverity.CRITICAL,
                    title = "Cross-Layer Fingerprint Contradiction (${coherence.score}/100)",
                    whyVulnerable = coherence.issues.take(2).joinToString(" ") { "${it.title}: ${it.detail}" },
                    howToImprove = "Auto-align Silicon Hardware Clade, User-Agent, navigator.platform, WebGL/WebGPU, and SIM checksums so all signals match a real physical Android device.",
                    quickFixId = "ALIGN_COHERENCE",
                    quickFixLabel = "Auto-Align Persona"
                )
            )
            recommendations.add("Keep User-Agent, navigator.platform, WebGL GPU, and viewport locked to a coherent Android mobile preset rather than emulating desktop/iOS on a mobile engine.")
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "Engine & OS Coherence",
                    observedValue = "${profile.deviceBrand} ${profile.deviceModelCode} (${coherence.score}/100)",
                    entropyBits = 0.9,
                    maxBits = 4.0,
                    status = "PROTECTED",
                    note = "UA, platform, and silicon signals match a common mobile cohort."
                )
            )
        }

        // 4. Geo, Timezone & Locale Alignment
        val targetCountry = profile.proxMintCountryCode.trim().lowercase()
            .takeIf { profile.proxMintEnabled && it.isNotBlank() }
            ?: profile.carrierCountryIso.trim().lowercase()
        val expectedTzs = countryTimezonePrefixes[targetCountry]
        val tzMismatch = (profile.timezoneId.equals("UTC", ignoreCase = true) && hasProxy) ||
            (expectedTzs != null && expectedTzs.none { profile.timezoneId.equals(it, ignoreCase = true) } &&
                !(targetCountry in listOf("us", "ca", "mx", "br") && profile.timezoneId.startsWith("America/", true)))

        if (tzMismatch || !profile.geoSpoofEnabled) {
            vectors.add(
                EntropySurfaceVector(
                    name = "Timezone, Locale & GPS",
                    observedValue = "${profile.timezoneId} • ${profile.localeTag} • GPS=${if (profile.geoSpoofEnabled) "Virtual" else "Raw"}",
                    entropyBits = 2.6,
                    maxBits = 3.2,
                    status = "EXPOSED",
                    note = if (!profile.geoSpoofEnabled) "Virtual Geolocation spoofing is disabled."
                    else "Timezone '${profile.timezoneId}' diverges from active country '${targetCountry.uppercase()}'."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_geo_tz_mismatch",
                    severity = FindingSeverity.HIGH,
                    title = if (!profile.geoSpoofEnabled) "Virtual Geolocation Shield Disabled"
                    else "Timezone (${profile.timezoneId}) Mismatches Target Country (${targetCountry.uppercase()})",
                    whyVulnerable = "Anti-fraud engines compare IP geolocation against Intl.DateTimeFormat().resolvedOptions().timeZone and Accept-Language. Mismatches immediately flag proxy/VPN usage.",
                    howToImprove = "Synchronize container Timezone, Accept-Language locale, and Virtual GPS coordinates with your proxy/carrier country.",
                    quickFixId = "ALIGN_GEO_TIMEZONE",
                    quickFixLabel = "Sync Geo & Timezone"
                )
            )
            recommendations.add("Run Proxy Exit Geo-Lock or tap Sync Geo & Timezone whenever switching proxy countries.")
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "Timezone, Locale & GPS",
                    observedValue = "${profile.timezoneId} (${profile.localeTag})",
                    entropyBits = 0.7,
                    maxBits = 3.2,
                    status = "PROTECTED",
                    note = "Timezone, Accept-Language, and Virtual GPS align coherently."
                )
            )
        }

        // 5. DNS-over-HTTPS Transport
        if (!settings.dnsOverHttpsEnabled) {
            vectors.add(
                EntropySurfaceVector(
                    name = "DNS Privacy (DoH)",
                    observedValue = "Cleartext System DNS",
                    entropyBits = 1.8,
                    maxBits = 2.2,
                    status = "EXPOSED",
                    note = "Unencrypted UDP/53 queries expose domain lookups on local networks."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_cleartext_dns",
                    severity = FindingSeverity.MEDIUM,
                    title = "DNS-over-HTTPS (DoH) Disabled",
                    whyVulnerable = "Standard OS DNS sends unencrypted domain queries to local Wi-Fi routers or carrier resolvers, leaking visited hostnames even on HTTPS sites.",
                    howToImprove = "Enable DNS-over-HTTPS in Miraket Network using a privacy-focused encrypted resolver (e.g., Cloudflare, Quad9, or DNS.SB).",
                    quickFixId = "ENABLE_DOH",
                    quickFixLabel = "Enable DoH"
                )
            )
            recommendations.add("Keep DNS-over-HTTPS enabled so hostname lookups are encrypted end-to-end.")
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "DNS Privacy (DoH)",
                    observedValue = "DoH (${settings.selectedDnsResolver.name})",
                    entropyBits = 0.3,
                    maxBits = 2.2,
                    status = "PROTECTED",
                    note = "Encrypted HTTPS DNS prevents ISP/LAN DNS snooping."
                )
            )
        }

        // 6. Canvas 2D, WebGL & WebGPU Surface
        val gpuSummary = liveDomSnapshot?.webglRenderer?.takeIf { it.isNotBlank() } ?: profile.webglRenderer
        val canvasBits = if (profile.polymorphicDeceptionEnabled) 0.5 else 0.9
        vectors.add(
            EntropySurfaceVector(
                name = "Canvas, WebGL & WebGPU",
                observedValue = "$gpuSummary (Seed #${profile.canvasNoiseSeed})",
                entropyBits = canvasBits,
                maxBits = 3.8,
                status = "PROTECTED",
                note = if (profile.polymorphicDeceptionEnabled) {
                    "Domain-keyed polymorphic noise isolates cross-site canvas/WebGL correlation."
                } else {
                    "Deterministic container seed prevents raw hardware GPU hash leakage."
                }
            )
        )

        // 7. WebAudio & Media Codecs
        vectors.add(
            EntropySurfaceVector(
                name = "WebAudio & MediaCaps",
                observedValue = "Audio Seed #${profile.audioNoiseSeed} • ${profile.hardwareClade.label}",
                entropyBits = 0.5,
                maxBits = 2.5,
                status = "PROTECTED",
                note = "AudioBuffer sample jitter and codec matrix locked to silicon clade."
            )
        )

        // 8. Screen, Viewport, DPR & CSS Media Hardening
        val screenText = liveDomSnapshot?.screenMetrics?.takeIf { it.isNotBlank() }
            ?: "${profile.screenResolution} @ ${profile.devicePixelRatio}x"
        if (!profile.cssMediaHardenEnabled) {
            vectors.add(
                EntropySurfaceVector(
                    name = "Viewport, DPR & CSS Media",
                    observedValue = "$screenText (CSS Unhardened)",
                    entropyBits = 1.9,
                    maxBits = 2.6,
                    status = "MODERATE",
                    note = "CSS prefers-reduced-motion / contrast / hdr media queries expose OS accessibility prefs."
                )
            )
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "Viewport, DPR & CSS Media",
                    observedValue = screenText,
                    entropyBits = 0.7,
                    maxBits = 2.6,
                    status = "PROTECTED",
                    note = "Standard mobile viewport bucket with hardened CSS media queries."
                )
            )
        }

        // 9. Fonts & Speech Synthesis Voices
        if (!profile.hermeticFontMetricsEnabled || !profile.speechVoicesAlignEnabled) {
            vectors.add(
                EntropySurfaceVector(
                    name = "Fonts & Speech Voices",
                    observedValue = "Hermetic=${profile.hermeticFontMetricsEnabled} • Voices=${profile.speechVoicesAlignEnabled}",
                    entropyBits = 2.3,
                    maxBits = 2.8,
                    status = "EXPOSED",
                    note = "Canvas measureText() and speechSynthesis.getVoices() leak installed language/font packs."
                )
            )
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_fonts_voices",
                    severity = FindingSeverity.MEDIUM,
                    title = "Host Font Metrics or Speech Voices Exposed",
                    whyVulnerable = "Fingerprinters measure sub-pixel glyph widths across hundreds of font families and enumerate TTS voices to identify your exact ROM build and language packs.",
                    howToImprove = "Enable Hermetic Font Metrics Virtualization and SpeechSynthesis Voice Alignment.",
                    quickFixId = "HARDEN_SURFACES",
                    quickFixLabel = "Harden Fonts & Timing"
                )
            )
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "Fonts & Speech Voices",
                    observedValue = "Hermetic Metrics + Persona Voices",
                    entropyBits = 0.5,
                    maxBits = 2.8,
                    status = "PROTECTED",
                    note = "Glyph measurements and TTS voice lists normalized to persona OS."
                )
            )
        }

        // 10. CPU, Memory & Micro-Timing Side-Channels
        val standardCores = profile.hardwareConcurrency in listOf(4, 6, 8, 12, 16)
        if (!profile.timingGovernorEnabled || !standardCores) {
            vectors.add(
                EntropySurfaceVector(
                    name = "CPU, RAM & Micro-Timing",
                    observedValue = "${profile.hardwareConcurrency}c / ${profile.deviceMemoryGb}GB • Jitter=${if (profile.timingGovernorEnabled) "${profile.timingJitterUs}µs" else "Off"}",
                    entropyBits = 1.9,
                    maxBits = 2.5,
                    status = "MODERATE",
                    note = "Unquantized performance.now() or rare core counts assist hardware profiling."
                )
            )
            if (!profile.timingGovernorEnabled) {
                vulnerabilities.add(
                    SessionVulnerabilityItem(
                        id = "vuln_timing_governor",
                        severity = FindingSeverity.MEDIUM,
                        title = "High-Resolution performance.now() Micro-Timing Unquantized",
                        whyVulnerable = "Sub-millisecond timers allow scripts to benchmark Big.LITTLE CPU cache latencies and GPU shader compile times.",
                        howToImprove = "Enable the Big.LITTLE Timing Governor to quantize high-resolution clocks.",
                        quickFixId = "HARDEN_SURFACES",
                        quickFixLabel = "Enable Timing Shield"
                    )
                )
            }
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "CPU, RAM & Micro-Timing",
                    observedValue = "${profile.hardwareConcurrency}c / ${profile.deviceMemoryGb}GB (${profile.timingJitterUs}µs Quantized)",
                    entropyBits = 0.5,
                    maxBits = 2.5,
                    status = "PROTECTED",
                    note = "Common mobile core/RAM tier with quantized performance timers."
                )
            )
        }

        // 11. Cookie Partitioning, HTTPS-Only & Link Tracker Stripping
        val weakCookiesOrHttps = settings.cookiePolicy == CookiePolicyMode.ALLOW_ALL || !settings.httpsOnlyMode
        val weakTrackerHygiene = !profile.stripTrackingParamsEnabled || !profile.trimCrossSiteRefererEnabled || !profile.bounceTrackerDefenseEnabled
        if (weakCookiesOrHttps || weakTrackerHygiene) {
            vectors.add(
                EntropySurfaceVector(
                    name = "Cookies, Referer & URL Hygiene",
                    observedValue = "${settings.cookiePolicy.label.substringBefore(" (")} • HTTPS=${settings.httpsOnlyMode}",
                    entropyBits = if (weakCookiesOrHttps) 2.8 else 1.7,
                    maxBits = 3.2,
                    status = if (weakCookiesOrHttps) "EXPOSED" else "MODERATE",
                    note = "Cross-site cookies, full Referer paths, or click-IDs (fbclid/gclid/utm_*) allow deterministic cross-domain linking."
                )
            )
            if (weakCookiesOrHttps) {
                vulnerabilities.add(
                    SessionVulnerabilityItem(
                        id = "vuln_cookies_https",
                        severity = FindingSeverity.HIGH,
                        title = "Unpartitioned Third-Party Cookies or HTTPS-Only Disabled",
                        whyVulnerable = "Allowing third-party cookies lets ad networks read the exact same identifier across unrelated websites without even needing fingerprinting.",
                        howToImprove = "Enable Total Cookie Protection (Partitioned), Strict Tracking Protection, and HTTPS-Only Mode.",
                        quickFixId = "STRICT_COOKIES_HTTPS",
                        quickFixLabel = "Lock Cookies & HTTPS"
                    )
                )
            }
            if (weakTrackerHygiene) {
                vulnerabilities.add(
                    SessionVulnerabilityItem(
                        id = "vuln_url_referer_trackers",
                        severity = FindingSeverity.MEDIUM,
                        title = "URL Click-ID Stripping or Cross-Site Referer Trimming Disabled",
                        whyVulnerable = "Outbound links carry tracking tokens (gclid, fbclid, utm_*) and full Referer URLs that link your browsing path across domains.",
                        howToImprove = "Enable URL Tracking Parameter Stripping, Cross-Site Referer Trimming, and Bounce-Tracker Defense.",
                        quickFixId = "ENABLE_TRACKER_SHIELDS",
                        quickFixLabel = "Enable Link Shields"
                    )
                )
            }
        } else {
            vectors.add(
                EntropySurfaceVector(
                    name = "Cookies, Referer & URL Hygiene",
                    observedValue = "Partitioned Cookies + Stripped Click-IDs + Origin Referer",
                    entropyBits = 0.4,
                    maxBits = 3.2,
                    status = "PROTECTED",
                    note = "First-party partitioned storage with stripped URL click-IDs and origin-trimmed Referers."
                )
            )
        }

        // 12. Sensors, Living Anti-Stasis & Consent-Aware API Gating
        val kinematicsProtected = profile.touchKinematicsEnabled && profile.livingProfileEnabled && profile.sensorShieldEnabled
        val activePageProbing = tripwireEvents.size >= 3 && !profile.consentApiDegradationEnabled
        val apiBits = when {
            kinematicsProtected && profile.consentApiDegradationEnabled -> 0.3
            kinematicsProtected -> 0.7
            else -> 2.1
        }
        vectors.add(
            EntropySurfaceVector(
                name = "Sensors, Battery & API Gate",
                observedValue = "Living=${profile.livingProfileEnabled} • API Gate=${if (profile.consentApiDegradationEnabled) "On" else "Off"}",
                entropyBits = apiBits,
                maxBits = 2.8,
                status = if (!kinematicsProtected || activePageProbing) "MODERATE" else "PROTECTED",
                note = if (profile.consentApiDegradationEnabled) {
                    "Gated APIs return persona-coherent stubs until explicit per-site consent."
                } else {
                    "Coupled IMU/touch physics and aged battery telemetry active."
                }
            )
        )
        if (!kinematicsProtected) {
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_sensors_stasis",
                    severity = FindingSeverity.MEDIUM,
                    title = "Touch Kinematics or Living Profile Anti-Stasis Disabled",
                    whyVulnerable = "Raw touch-ellipse geometry and static battery/storage quotas allow behavioral biometrics and static-bot detection.",
                    howToImprove = "Enable Touch-Ellipse Kinematics, Sensor Shield, and Living Profile Evolution.",
                    quickFixId = "HARDEN_SURFACES",
                    quickFixLabel = "Enable Kinematics"
                )
            )
        }
        if (activePageProbing) {
            vulnerabilities.add(
                SessionVulnerabilityItem(
                    id = "vuln_active_probing_ungated",
                    severity = FindingSeverity.MEDIUM,
                    title = "Current Page Probed ${tripwireEvents.size} Fingerprinting APIs Without Consent Gate",
                    whyVulnerable = "Active scripts interrogated ${tripwireEvents.map { it.category }.distinct().take(4).joinToString(", ")}. Even with seeded noise, exposing all high-entropy APIs simultaneously widens surface area.",
                    howToImprove = "Enable Experimental #12 Consent-Aware API Degradation to return coherent zero-trust stubs until you explicitly grant per-site access.",
                    quickFixId = "ENABLE_API_GATING",
                    quickFixLabel = "Enable API Gating"
                )
            )
        }

        // Build tailored "What Can Be Done To Improve Privacy" recommendations
        if (!profile.consentApiDegradationEnabled) {
            recommendations.add("Turn on Consent-Aware API Degradation (#12) when browsing untrusted sites to stub WebGL, AudioContext, Sensors, and Battery probes by default.")
        }
        if (!profile.humanCadenceShapingEnabled) {
            recommendations.add("Enable Human-Cadence Traffic Shaping (#6) during research sessions to pace background analytics/beacon bursts without slowing critical page loads.")
        }
        if (!profile.cookieBotEnabled && profile.cookieBotSeededCount == 0) {
            recommendations.add("Use CookieBot Session Warm-Up on fresh containers so anti-bot checks see natural aged first-party history instead of a sterile cold profile.")
        }
        recommendations.add("Isolate sensitive activities into separate Containers (or 1-Tap Burner Tabs) so logins and first-party storage never cross-pollinate.")

        val rawBits = vectors.sumOf { it.entropyBits }
        val roundedBits = (rawBits * 10.0).roundToInt() / 10.0
        val crowdDenom = 2.0.pow(roundedBits.coerceIn(4.0, 22.0)).roundToLong().coerceAtLeast(16L)
        val formattedDenom = NumberFormat.getNumberInstance(Locale.US).format(crowdDenom)

        val hasCritical = vulnerabilities.any { it.severity == FindingSeverity.CRITICAL }
        val tier = when {
            hasCritical -> UniquenessRiskTier.CRITICAL_EXPOSURE
            roundedBits <= 9.2 && vulnerabilities.none { it.severity == FindingSeverity.HIGH } -> UniquenessRiskTier.CROWD_BLENDED
            roundedBits <= 14.0 -> UniquenessRiskTier.MODERATELY_DISTINCT
            else -> UniquenessRiskTier.HIGHLY_UNIQUE
        }

        val crowdLabel = when (tier) {
            UniquenessRiskTier.CROWD_BLENDED ->
                "~1 in $formattedDenom mobile sessions (Blends into mainstream Android crowd)"
            UniquenessRiskTier.MODERATELY_DISTINCT ->
                "~1 in $formattedDenom browsers (Moderately distinguishable)"
            UniquenessRiskTier.HIGHLY_UNIQUE ->
                "~1 in $formattedDenom+ browsers (Highly unique — trackable across sites)"
            UniquenessRiskTier.CRITICAL_EXPOSURE ->
                "~1 in $formattedDenom+ (High-priority leak or signal contradiction)"
        }

        var scorePenalty = 0
        vulnerabilities.forEach { v ->
            scorePenalty += when (v.severity) {
                FindingSeverity.CRITICAL -> 26
                FindingSeverity.HIGH -> 16
                FindingSeverity.MEDIUM -> 8
                FindingSeverity.LOW -> 4
                FindingSeverity.INFO -> 2
            }
        }
        val privacyScore = (100 - scorePenalty).coerceIn(8, 100)

        val verdictSummary = when (tier) {
            UniquenessRiskTier.CROWD_BLENDED ->
                "Your session mimics a mainstream mobile handset (${roundedBits} bits entropy) with coherent hardware signals, encrypted DNS, and locked WebRTC."
            UniquenessRiskTier.MODERATELY_DISTINCT ->
                "Your browser blocks raw hardware IDs (${roundedBits} bits entropy), but ${vulnerabilities.size} session factor(s) still narrow your anonymity set."
            UniquenessRiskTier.HIGHLY_UNIQUE ->
                "High identifying entropy (${roundedBits} bits). Sites can correlate your session across visits until the flagged exposures below are hardened."
            UniquenessRiskTier.CRITICAL_EXPOSURE ->
                "Critical privacy exposure detected (${vulnerabilities.count { it.severity == FindingSeverity.CRITICAL || it.severity == FindingSeverity.HIGH }} high-impact issue(s)). Apply 1-Tap Harden Now below."
        }

        return FingerprintUniquenessReport(
            privacyScore = privacyScore,
            totalEntropyBits = roundedBits,
            crowdBucketSizeEstimate = crowdDenom,
            crowdAnonymityLabel = crowdLabel,
            uniquenessTier = tier,
            verdictSummary = verdictSummary,
            vectors = vectors,
            vulnerabilities = vulnerabilities.sortedBy { it.severity.ordinal },
            recommendations = recommendations.distinct().take(6),
            liveDomSnapshot = liveDomSnapshot
        )
    }

    /**
     * Resolves coherent timezone + locale for the active ProxMint or Carrier country.
     */
    fun alignGeoAndTimezoneToExit(profile: ContainerProfile): ContainerProfile {
        val targetCountry = profile.proxMintCountryCode.trim().lowercase()
            .takeIf { profile.proxMintEnabled && it.isNotBlank() }
            ?: profile.carrierCountryIso.trim().lowercase().ifBlank { "us" }
        val tz = countryTimezonePrefixes[targetCountry]?.firstOrNull() ?: profile.telecomCarrierPreset.defaultTimezone
        val loc = countryDefaultLocales[targetCountry] ?: profile.telecomCarrierPreset.defaultLocale
        return profile.copy(
            timezoneId = tz,
            localeTag = loc,
            geoSpoofEnabled = true
        )
    }

    /**
     * Applies comprehensive 1-tap privacy hardening to a ContainerProfile + BrowserSettingsEntity.
     */
    fun hardenAll(
        profile: ContainerProfile,
        settings: BrowserSettingsEntity
    ): Pair<ContainerProfile, BrowserSettingsEntity> {
        val aligned = alignGeoAndTimezoneToExit(FingerprintCoherenceValidator.autoAlign(profile)).copy(
            webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name,
            stripTrackingParamsEnabled = true,
            trimCrossSiteRefererEnabled = true,
            bounceTrackerDefenseEnabled = true,
            hermeticFontMetricsEnabled = true,
            speechVoicesAlignEnabled = true,
            timingGovernorEnabled = true,
            cssMediaHardenEnabled = true,
            clipboardGuardEnabled = true,
            autofillGuardEnabled = true,
            sensorShieldEnabled = true,
            touchKinematicsEnabled = true,
            livingProfileEnabled = true
        )
        val hardenedSettings = settings.copy(
            dnsOverHttpsEnabled = true,
            httpsOnlyMode = true,
            trackingProtectionLevelName = TrackingProtectionLevel.STRICT.name,
            cookiePolicyName = CookiePolicyMode.TOTAL_COOKIE_PROTECTION.name,
            sendGpcHeader = true,
            sendDntHeader = true,
            blockPopupsEnabled = true
        )
        return aligned to hardenedSettings
    }
}
