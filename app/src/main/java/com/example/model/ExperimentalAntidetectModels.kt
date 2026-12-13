package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale
import java.util.UUID
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * #6 — Human-Cadence Traffic Shaping (Experimental, OFF by default)
 * Models realistic mobile human request cadence across a conservative two-plane split:
 * - User-blocking plane (main_frame, critical CSS/JS, streaming, CAPTCHA/challenge, unknown): UNSHAPED (0ms delay)
 * - Background plane (analytics, prefetch, non-critical beacons, below-fold images): log-normal spaced & bounded concurrency
 */
enum class SessionCadenceMood(
    val label: String,
    val summary: String,
    val readingDwellMinMs: Int,
    val readingDwellMaxMs: Int,
    val tapReactionMinMs: Int,
    val tapReactionMaxMs: Int,
    val logNormalMu: Double,
    val logNormalSigma: Double,
    val defaultMaxConcurrentBg: Int
) {
    FAST_READER(
        label = "Fast Reader",
        summary = "Crisp taps (120–240ms), short reading dwell (0.8–2.5s), tighter background cadence",
        readingDwellMinMs = 800,
        readingDwellMaxMs = 2500,
        tapReactionMinMs = 120,
        tapReactionMaxMs = 240,
        logNormalMu = 4.6,
        logNormalSigma = 0.45,
        defaultMaxConcurrentBg = 3
    ),
    DISTRACTED(
        label = "Distracted",
        summary = "Variable pauses (1.6–4.5s), uneven scroll bursts, wider log-normal tails",
        readingDwellMinMs = 1600,
        readingDwellMaxMs = 4500,
        tapReactionMinMs = 180,
        tapReactionMaxMs = 360,
        logNormalMu = 5.3,
        logNormalSigma = 0.65,
        defaultMaxConcurrentBg = 2
    ),
    IDLE_SCROLLER(
        label = "Idle Scroller",
        summary = "Long dwell (2.2–6.0s), gentle 2-wide background queue, slow scroll-triggered fetches",
        readingDwellMinMs = 2200,
        readingDwellMaxMs = 6000,
        tapReactionMinMs = 220,
        tapReactionMaxMs = 400,
        logNormalMu = 5.65,
        logNormalSigma = 0.55,
        defaultMaxConcurrentBg = 2
    )
}

enum class TrafficShapingMode(val label: String, val multiplier: Double) {
    STRICT("Strict Shaping", 1.0),
    RELAXED("Relaxed (Low Delay)", 0.45),
    BYPASS("Bypass Site", 0.0)
}

enum class TrafficPlane(val label: String) {
    USER_BLOCKING("User-Blocking (Unshaped)"),
    BACKGROUND("Background (Shaped)"),
    STREAMING_BYPASS("Streaming / Challenge (Bypass)"),
    BEACON_FLUSH("Page-Hide Beacon Flush")
}

@Entity(tableName = "site_shaping_overrides")
data class SiteTrafficShapingOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val domainPattern: String,
    val modeName: String = TrafficShapingMode.RELAXED.name,
    val createdAt: Long = System.currentTimeMillis()
) {
    val mode: TrafficShapingMode
        get() = runCatching { TrafficShapingMode.valueOf(modeName) }.getOrDefault(TrafficShapingMode.RELAXED)
}

data class TrafficShapingStats(
    val shapedBackgroundCount: Int = 0,
    val unshapedCriticalCount: Int = 0,
    val flushedBeaconCount: Int = 0,
    val reorderedBatchCount: Int = 0,
    val avgBgDelayMs: Int = 0,
    val estimatedTtiDeltaPercent: Double = 0.0
)

/**
 * Pure Kotlin two-plane request classifier, log-normal inter-arrival sampler,
 * think-time dwell estimator, and order perturbation engine.
 */
object HumanCadenceTrafficEngine {

    private val challengeHosts = listOf(
        "recaptcha.net",
        "google.com/recaptcha",
        "gstatic.com/recaptcha",
        "challenges.cloudflare.com",
        "hcaptcha.com",
        "arkoselabs.com",
        "funcaptcha.com"
    )

    private val backgroundPathHints = listOf(
        "analytics", "telemetry", "beacon", "collect", "pixel", "metrics",
        "prefetch", "prerender", "track", "log", "events", "impression",
        "doubleclick", "googlesyndication", "segment.io", "mixpanel", "amplitude"
    )

    fun isChallengeOrLoopbackUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (lower.contains("127.0.0.1") || lower.contains("localhost") || lower.contains(".local")) return true
        return challengeHosts.any { lower.contains(it) }
    }

    /**
     * Conservatively classifies requests into User-Blocking vs Background planes.
     * Unknown resource types default to USER_BLOCKING so `DOMContentLoaded` and TTI never regress.
     */
    fun classifyRequest(
        url: String,
        resourceType: String,
        isKeepaliveBeacon: Boolean = false,
        isPageHiding: Boolean = false
    ): TrafficPlane {
        if (isChallengeOrLoopbackUrl(url)) return TrafficPlane.STREAMING_BYPASS
        if (isPageHiding && isKeepaliveBeacon) return TrafficPlane.BEACON_FLUSH

        val type = resourceType.trim().lowercase(Locale.US)
        val lowerUrl = url.lowercase(Locale.US)

        if (type == "websocket" || type == "media" || lowerUrl.endsWith(".m3u8") || lowerUrl.endsWith(".mpd")) {
            return TrafficPlane.STREAMING_BYPASS
        }
        // Critical render-blocking plane — never delay
        if (type in setOf("main_frame", "sub_frame", "stylesheet", "script", "font")) {
            // Only shape explicitly known third-party analytics/telemetry scripts? No — classify conservatively!
            return TrafficPlane.USER_BLOCKING
        }
        if (type in setOf("beacon", "ping", "speculative", "csp_report")) {
            return TrafficPlane.BACKGROUND
        }
        if (type in setOf("image", "imageset", "xmlhttprequest", "fetch", "other")) {
            if (backgroundPathHints.any { lowerUrl.contains(it) }) {
                return TrafficPlane.BACKGROUND
            }
            if (type == "image" && (lowerUrl.contains("lazy") || lowerUrl.contains("thumb") || lowerUrl.contains("below"))) {
                return TrafficPlane.BACKGROUND
            }
        }
        // Default unknown resources to unshaped
        return TrafficPlane.USER_BLOCKING
    }

    /**
     * Samples a realistic human log-normal inter-arrival delay clamped to [40ms, maxDelayMs].
     */
    fun sampleLogNormalDelayMs(
        mood: SessionCadenceMood,
        siteMode: TrafficShapingMode = TrafficShapingMode.STRICT,
        maxDelayMs: Int = 2200,
        random: Random = Random.Default
    ): Int {
        if (siteMode == TrafficShapingMode.BYPASS || maxDelayMs <= 0) return 0
        val u1 = random.nextDouble().coerceIn(1e-6, 1.0 - 1e-6)
        val u2 = random.nextDouble()
        val z = sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
        val raw = exp(mood.logNormalMu + mood.logNormalSigma * z) * siteMode.multiplier
        return raw.roundToInt().coerceIn(40, maxDelayMs.coerceAtLeast(100))
    }

    /**
     * Reading dwell proportional to content length, clamped strictly to [mood.readingDwellMinMs, mood.readingDwellMaxMs].
     */
    fun estimateReadingDwellMs(contentCharLength: Int, mood: SessionCadenceMood): Int {
        val normalized = (contentCharLength.coerceIn(0, 12000) / 12000.0)
        val span = mood.readingDwellMaxMs - mood.readingDwellMinMs
        return (mood.readingDwellMinMs + (span * normalized)).roundToInt()
            .coerceIn(mood.readingDwellMinMs, mood.readingDwellMaxMs)
    }

    /**
     * Perturbs dispatch order of independent background resource keys using a deterministic seed.
     */
    fun <T> perturbIndependentOrder(items: List<T>, seed: Long): List<T> {
        if (items.size <= 1) return items
        return items.shuffled(Random(seed))
    }
}

/**
 * #12 — Consent-Aware API Degradation (Experimental, OFF by default)
 * Least-privilege capability gating backed by persona-coherent synthetic stubs,
 * usage-driven escalation, and auditable per-site consent policies.
 */
enum class ApiCapabilityTier(val label: String, val summary: String) {
    BASELINE("Baseline (Always On)", "DOM, storage, basic canvas — zero breakage"),
    GATED("Gated (Coherent Stub First)", "Returns persona-coherent stub first & shows non-blocking consent chip"),
    HIGH_RISK("High-Risk (Hard Prompt)", "Never silently stubbed — requires explicit recorded consent")
}

enum class GatedApiCapability(
    val label: String,
    val tier: ApiCapabilityTier,
    val apiSurface: String,
    val canBeStubbedSafely: Boolean
) {
    WEBGL("WebGL", ApiCapabilityTier.GATED, "HTMLCanvasElement.getContext('webgl')", true),
    WEBGPU("WebGPU", ApiCapabilityTier.GATED, "navigator.gpu.requestAdapter()", true),
    AUDIO_CONTEXT("AudioContext", ApiCapabilityTier.GATED, "AudioContext / OfflineAudioContext", true),
    SENSORS("Motion Sensors", ApiCapabilityTier.GATED, "devicemotion / deviceorientation", true),
    FONT_ENUM("Font Enumeration", ApiCapabilityTier.GATED, "Canvas2D.measureText() sweep", true),
    BATTERY("Battery Status", ApiCapabilityTier.GATED, "navigator.getBattery()", true),
    MEDIA_DEVICES("Media Devices", ApiCapabilityTier.GATED, "navigator.mediaDevices.enumerateDevices()", true),
    GEOLOCATION("Geolocation", ApiCapabilityTier.HIGH_RISK, "navigator.geolocation", false),
    CLIPBOARD_READ("Clipboard Read", ApiCapabilityTier.HIGH_RISK, "navigator.clipboard.readText()", false),
    BLUETOOTH_USB_HID("BT / USB / HID", ApiCapabilityTier.HIGH_RISK, "navigator.bluetooth / usb / hid / serial", false),
    NOTIFICATIONS("Notifications", ApiCapabilityTier.HIGH_RISK, "Notification.requestPermission()", false)
}

enum class ApiConsentDecision(val label: String, val shortBadge: String) {
    STUBBED("Keep Stubbed", "STUB"),
    ALLOW_ONCE("Allow (Session)", "ONCE"),
    ALWAYS_ALLOW("Always (Persona-Bounded)", "ALLOW"),
    BLOCKED("Deny / Block", "DENY")
}

@Entity(tableName = "site_api_permissions")
data class SiteApiPermissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val domain: String,
    val capabilityName: String,
    val decisionName: String = ApiConsentDecision.STUBBED.name,
    val probeCount: Int = 1,
    val personaSeedTag: String = "",
    val consentEventNote: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val capability: GatedApiCapability
        get() = runCatching { GatedApiCapability.valueOf(capabilityName) }.getOrDefault(GatedApiCapability.WEBGL)

    val decision: ApiConsentDecision
        get() = runCatching { ApiConsentDecision.valueOf(decisionName) }.getOrDefault(ApiConsentDecision.STUBBED)
}

data class PendingApiConsentPrompt(
    val id: String = UUID.randomUUID().toString(),
    val requestId: String = "",
    val domain: String,
    val capability: GatedApiCapability,
    val probeCount: Int,
    val autoEscalated: Boolean,
    val isHardPrompt: Boolean,
    val coherentStubSummary: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ApiConsentAuditEvent(
    val id: String = UUID.randomUUID().toString(),
    val domain: String,
    val capability: GatedApiCapability,
    val decision: ApiConsentDecision,
    val note: String,
    val personaSeedTag: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Shared Persona Coherence Stub Factory linking #12 API Degradation directly to the
 * active `ContainerProfile` so synthetic stubs never contradict the claimed device clade.
 */
object PersonaCoherentStubFactory {
    fun describeCoherentStub(capability: GatedApiCapability, profile: ContainerProfile): String {
        return when (capability) {
            GatedApiCapability.WEBGL ->
                "Coherent stub locked to ${profile.webglVendor} / ${profile.webglRenderer} (zeroed draw buffers)"
            GatedApiCapability.WEBGPU ->
                "Coherent stub adapter (${profile.webgpuArch}, maxTex2D=${profile.webgpuMaxTex2d})"
            GatedApiCapability.AUDIO_CONTEXT ->
                "Silent persona-seeded AudioBuffer (48kHz, seed #${profile.audioNoiseSeed})"
            GatedApiCapability.SENSORS ->
                "Flat gravity vector aligned with ${profile.imuPhysicsMode.label}"
            GatedApiCapability.FONT_ENUM ->
                "Baseline OS font stack metrics for ${profile.deviceBrand} (${profile.platformOverride})"
            GatedApiCapability.BATTERY ->
                "Coherent ${profile.batteryLevelPercent}% ${if (profile.batteryCharging) "charging" else "discharging"} stub"
            GatedApiCapability.MEDIA_DEVICES ->
                "Single generic ${profile.deviceBrand} camera/mic descriptor (labels masked)"
            GatedApiCapability.GEOLOCATION ->
                "Hard consent prompt required (virtual GPS: ${profile.geoCityLabel} if approved)"
            GatedApiCapability.CLIPBOARD_READ ->
                "Hard consent prompt required (no silent clipboard read)"
            GatedApiCapability.BLUETOOTH_USB_HID ->
                "Hard consent prompt required (hardware enumeration blocked by default)"
            GatedApiCapability.NOTIFICATIONS ->
                "Hard consent prompt required (push permission gated)"
        }
    }

    fun shouldAutoEscalate(probeCount: Int, usedInRenderPath: Boolean, threshold: Int): Boolean {
        return usedInRenderPath || probeCount >= threshold.coerceIn(1, 10)
    }
}
