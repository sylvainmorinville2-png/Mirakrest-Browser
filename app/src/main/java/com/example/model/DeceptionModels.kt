package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.security.MessageDigest
import java.util.UUID

/**
 * Outcome-framed graduated deception levels (never a single binary polymorphism toggle).
 * - OFF: Frozen container baseline (Tier 0 silent safety defenses still run underneath).
 * - STANDARD (Default): Tier 1 chimeric morphing with per-site stability + auto-freeze safety net.
 * - AGGRESSIVE (Opt-In): Tier 2 per-session/time-drifting morphing, identity fission, tarpits & decoys.
 */
enum class DeceptionLevel(
    val label: String,
    val outcomeSummary: String,
    val breakageRiskLabel: String
) {
    OFF(
        label = "Off",
        outcomeSummary = "Frozen container identity everywhere. Tier 0 silent honeypots & baseline shields remain active.",
        breakageRiskLabel = "Minimal breakage"
    ),
    STANDARD(
        label = "Standard",
        outcomeSummary = "Stable chimeric persona per site, morphs across sites. Auto-freezes on login loops or CAPTCHA storms.",
        breakageRiskLabel = "Low breakage • Recommended"
    ),
    AGGRESSIVE(
        label = "Aggressive",
        outcomeSummary = "Time-drifting morphing, identity fission, click/scroll tarpits & poisoned decoy personas.",
        breakageRiskLabel = "Higher breakage • Opt-in"
    )
}

/**
 * Morph cadence for the Polymorphic Identity Engine (PIE).
 */
enum class MorphCadence(val label: String) {
    PER_SITE("Per-Site"),
    PER_SESSION("Per-Session"),
    TIME_DRIFTING("Time-Drifting")
}

/**
 * Local tracker classifier categories for the Tracker-Aware Adversarial Layer
 * & Per-Tracker Consistency Firewall.
 */
enum class TrackerClass(val label: String, val tailoredStrategy: String) {
    FINGERPRINTER("Fingerprinter", "Chimeric seeded noise + canary trap"),
    AD_EXCHANGE("Ad Exchange", "Rotated synthetic ad ID + decoy _uid bait"),
    ANALYTICS("Analytics", "Beacon counter-poisoning + DP telemetry noise"),
    SESSION_REPLAY("Session Replay", "Click/scroll tarpit + synthetic interaction cadence"),
    FIRST_PARTY("First-Party", "Coherent site persona (breakage-safe)")
}

/**
 * Per-site override sitting above all tiers (e.g., pin frozen persona for banking/checkout,
 * or force aggressive deception for research/shopping).
 */
enum class SiteDeceptionPolicy(
    val label: String,
    val shortBadge: String
) {
    PIN_FROZEN("Pin Frozen Persona", "FROZEN"),
    FORCE_STANDARD("Force Standard", "STANDARD"),
    FORCE_AGGRESSIVE("Force Aggressive", "AGGRESSIVE")
}

@Entity(tableName = "site_deception_overrides")
data class SiteDeceptionOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val domainPattern: String,
    val policyName: String = SiteDeceptionPolicy.PIN_FROZEN.name,
    val pinnedSeedTag: String = "",
    val reason: String = "Manual Per-Site Override",
    val isAutoFrozen: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val policy: SiteDeceptionPolicy
        get() = runCatching { SiteDeceptionPolicy.valueOf(policyName) }.getOrDefault(SiteDeceptionPolicy.PIN_FROZEN)
}

enum class DeceptionTier(val badge: String, val label: String) {
    TIER_0("T0", "Always-On Honeypot"),
    TIER_1("T1", "Per-Site Chimeric"),
    TIER_2("T2", "Aggressive Deception"),
    TIER_3("T3", "Experimental Lab"),
    AUTO_FREEZE("FREEZE", "Auto-Freeze Safety"),
    OVERRIDE("SITE", "Per-Site Override")
}

/**
 * Auditable, explainable record of every spoof, honeypot hit, beacon counter-poison,
 * consistency-firewall lie, or auto-freeze decision ("Explainable Lies").
 */
data class DeceptionAuditEvent(
    val id: String = UUID.randomUUID().toString(),
    val domain: String,
    val tier: DeceptionTier,
    val trackerClass: TrackerClass = TrackerClass.FIRST_PARTY,
    val isHoneypotHit: Boolean = false,
    val action: String,
    val explanation: String,
    val personaSeedTag: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class DeceptionScoreSummary(
    val totalScore: Int,
    val postureLabel: String,
    val trackersFedFakes: Int,
    val honeypotsTripped: Int,
    val profileFragmentationPercent: Int,
    val tier0ActiveCount: Int,
    val tier1SitesMorphed: Int,
    val tier2ActiveMechanisms: Int,
    val tier3ActiveFlags: Int,
    val autoFrozenSiteCount: Int,
    val pinnedOverrideCount: Int
)

/**
 * Core deterministic PRNG, tracker classifier, Consistency Firewall, scoring, and explainable
 * auto-freeze logic for Mirakest's Layered Polymorphic Deception Engine.
 */
object DeceptionEngine {

    const val LAB_FLAG_VERSION = "lab-v0.4"

    private val fingerprinterHints = listOf("fpjs", "fingerprint", "creep", "datadome", "perimeterx", "akamai", "kasada", "arkose", "iovation", "threatmetrix")
    private val replayHints = listOf("hotjar", "fullstory", "logrocket", "clarity.ms", "mouseflow", "smartlook", "rrweb", "inspectlet")
    private val adExchangeHints = listOf("doubleclick", "googlesyndication", "adnxs", "rubicon", "pubmatic", "criteo", "taboola", "outbrain", "adsrvr", "openx", "amazon-adsystem")
    private val analyticsHints = listOf("google-analytics", "googletagmanager", "segment", "mixpanel", "amplitude", "heap", "snowplow", "matomo", "plausible", "beacon", "telemetry", "collect")

    /**
     * Local zero-cloud classifier tagging tracker domains/scripts into targeted adversarial strategies.
     */
    fun classifyTracker(originOrUrl: String): TrackerClass {
        val lower = originOrUrl.lowercase()
        return when {
            fingerprinterHints.any { lower.contains(it) } -> TrackerClass.FINGERPRINTER
            replayHints.any { lower.contains(it) } -> TrackerClass.SESSION_REPLAY
            adExchangeHints.any { lower.contains(it) } -> TrackerClass.AD_EXCHANGE
            analyticsHints.any { lower.contains(it) } -> TrackerClass.ANALYTICS
            else -> TrackerClass.FIRST_PARTY
        }
    }

    /**
     * Deterministic PRNG keyed by (seed, site/tracker, surface) so the Consistency Firewall
     * remembers its lies per-tracker while feeding different trackers completely unrelated personas.
     * - OFF / PIN_FROZEN: stable container seed regardless of domain or time.
     * - STANDARD: stable per (site, trackerClass, surface), distinct across different sites/trackers.
     * - AGGRESSIVE: morphs across domains/trackers AND drifts across time buckets + frame fission.
     */
    fun deriveSitePersonaSeed(
        containerVaultSeed: String,
        domain: String,
        effectiveLevel: DeceptionLevel,
        timeDriftMinutes: Int = 15,
        nowEpochMs: Long = System.currentTimeMillis(),
        frameScope: String = "top",
        surface: String = "chimera",
        trackerClass: TrackerClass = TrackerClass.FIRST_PARTY
    ): String {
        val cleanDomain = normalizeDomain(domain).ifBlank { "default.local" }
        val material = when (effectiveLevel) {
            DeceptionLevel.OFF -> "$containerVaultSeed|FROZEN_BASELINE|$surface"
            DeceptionLevel.STANDARD -> "$containerVaultSeed|SITE:$cleanDomain|TRK:${trackerClass.name}|S:$surface"
            DeceptionLevel.AGGRESSIVE -> {
                val intervalMs = (timeDriftMinutes.coerceIn(1, 120) * 60_000L)
                val bucket = nowEpochMs / intervalMs
                "$containerVaultSeed|AGG:$cleanDomain|TRK:${trackerClass.name}|T:$bucket|F:$frameScope|S:$surface"
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02x".format(it) }
    }

    /**
     * Resolves the effective DeceptionLevel for a domain, giving per-site overrides priority above all tiers.
     */
    fun resolveEffectiveLevel(
        profile: ContainerProfile,
        domain: String,
        overrides: List<SiteDeceptionOverrideEntity>
    ): Pair<DeceptionLevel, SiteDeceptionOverrideEntity?> {
        val clean = normalizeDomain(domain)
        val matched = overrides.firstOrNull { rule -> matchesDomain(clean, rule.domainPattern) }
        if (matched != null) {
            val forced = when (matched.policy) {
                SiteDeceptionPolicy.PIN_FROZEN -> DeceptionLevel.OFF
                SiteDeceptionPolicy.FORCE_STANDARD -> DeceptionLevel.STANDARD
                SiteDeceptionPolicy.FORCE_AGGRESSIVE -> DeceptionLevel.AGGRESSIVE
            }
            return forced to matched
        }
        return profile.deceptionLevel to null
    }

    /**
     * Computes an auditable Deception Score (0–100) plus Trackers Fed Fakes, Honeypots Tripped,
     * and estimated Profile Fragmentation % across sites/trackers.
     */
    fun computeScore(
        profile: ContainerProfile,
        overrides: List<SiteDeceptionOverrideEntity>,
        auditEvents: List<DeceptionAuditEvent>
    ): DeceptionScoreSummary {
        if (!profile.polymorphicDeceptionEnabled) {
            return DeceptionScoreSummary(
                totalScore = 0,
                postureLabel = "Experimental (Off by Default)",
                trackersFedFakes = 0,
                honeypotsTripped = 0,
                profileFragmentationPercent = 0,
                tier0ActiveCount = 0,
                tier1SitesMorphed = 0,
                tier2ActiveMechanisms = 0,
                tier3ActiveFlags = 0,
                autoFrozenSiteCount = overrides.count { it.isAutoFrozen },
                pinnedOverrideCount = overrides.size
            )
        }
        // Tier 0 is always active invisibly (canary fields, decoy DOM, fake storage bait, beacon counter-poisoning)
        val tier0Base = 24
        val tier0Hits = auditEvents.count { it.tier == DeceptionTier.TIER_0 }
        val honeypotsTripped = auditEvents.count { it.isHoneypotHit }
        val trackersFedFakes = auditEvents.count {
            it.tier == DeceptionTier.TIER_0 ||
                it.tier == DeceptionTier.TIER_1 ||
                it.tier == DeceptionTier.TIER_2 ||
                it.tier == DeceptionTier.TIER_3
        }

        val tier1Points = when (profile.deceptionLevel) {
            DeceptionLevel.OFF -> 0
            DeceptionLevel.STANDARD -> 40 + if (profile.deceptionAutoFreezeEnabled) 6 else 0
            DeceptionLevel.AGGRESSIVE -> 46
        }

        val tier2Mechanisms = if (profile.deceptionLevel == DeceptionLevel.AGGRESSIVE) {
            listOf(
                true, // time-drifting morphing
                profile.aggressiveIdentityFissionEnabled,
                profile.aggressiveClickScrollTarpitEnabled,
                profile.aggressiveDecoyPersonasEnabled
            ).count { it }
        } else 0
        val tier2Points = tier2Mechanisms * 5

        val tier3Flags = if (profile.labExperimentalUnlocked) {
            listOf(
                profile.labGradientAdversarialMorphEnabled,
                profile.labP2pSeedPoolEnabled,
                profile.labGraphFusionAttackEnabled
            ).count { it }
        } else 0
        val tier3Points = tier3Flags * 3

        val liveBonus = (auditEvents.size * 2).coerceAtMost(8)
        val total = (tier0Base + tier1Points + tier2Points + tier3Points + liveBonus).coerceIn(0, 100)

        // Estimated profile fragmentation (% unlinkability across visited sites & trackers)
        val baseFrag = when (profile.deceptionLevel) {
            DeceptionLevel.OFF -> 18
            DeceptionLevel.STANDARD -> 72
            DeceptionLevel.AGGRESSIVE -> 92
        }
        val fragBoost = (tier2Mechanisms * 2) + (tier3Flags * 2) + (honeypotsTripped.coerceAtMost(5))
        val fragmentationPct = (baseFrag + fragBoost).coerceIn(10, 99)

        val posture = when {
            total >= 85 -> "High-Entropy Active Deception"
            total >= 65 -> "Balanced Per-Site Chimeric"
            total >= 35 -> "Hardened Baseline"
            else -> "Tier 0 Silent Baseline"
        }

        val morphedSites = auditEvents
            .filter { it.tier == DeceptionTier.TIER_1 || it.tier == DeceptionTier.TIER_2 }
            .map { it.domain }
            .distinct()
            .size

        return DeceptionScoreSummary(
            totalScore = total,
            postureLabel = posture,
            trackersFedFakes = trackersFedFakes,
            honeypotsTripped = honeypotsTripped,
            profileFragmentationPercent = fragmentationPct,
            tier0ActiveCount = tier0Hits,
            tier1SitesMorphed = morphedSites,
            tier2ActiveMechanisms = tier2Mechanisms,
            tier3ActiveFlags = tier3Flags,
            autoFrozenSiteCount = overrides.count { it.isAutoFrozen },
            pinnedOverrideCount = overrides.size
        )
    }

    /**
     * Builds an explainable auto-freeze site override + matching audit event when breakage
     * (e.g. login loops or repeated CAPTCHA challenges) is detected.
     */
    fun buildAutoFreezeArtifacts(
        profile: ContainerProfile,
        domain: String,
        triggerReason: String
    ): Pair<SiteDeceptionOverrideEntity, DeceptionAuditEvent> {
        val cleanDomain = normalizeDomain(domain).ifBlank { "unknown.site" }
        val frozenSeed = deriveSitePersonaSeed(
            containerVaultSeed = profile.vaultSeedFingerprint,
            domain = cleanDomain,
            effectiveLevel = DeceptionLevel.OFF
        )
        val explanation = "Auto-froze persona to seed #$frozenSeed on $cleanDomain: $triggerReason"
        val override = SiteDeceptionOverrideEntity(
            domainPattern = cleanDomain,
            policyName = SiteDeceptionPolicy.PIN_FROZEN.name,
            pinnedSeedTag = frozenSeed,
            reason = "Auto-Frozen: $triggerReason",
            isAutoFrozen = true
        )
        val audit = DeceptionAuditEvent(
            domain = cleanDomain,
            tier = DeceptionTier.AUTO_FREEZE,
            trackerClass = TrackerClass.FIRST_PARTY,
            isHoneypotHit = false,
            action = "Graceful Auto-Freeze Fallback",
            explanation = explanation,
            personaSeedTag = frozenSeed
        )
        return override to audit
    }

    fun normalizeDomain(raw: String): String {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isBlank()) return ""
        return trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
    }

    fun matchesDomain(host: String, pattern: String): Boolean {
        val cleanHost = normalizeDomain(host)
        val cleanPat = normalizeDomain(pattern)
        if (cleanHost.isBlank() || cleanPat.isBlank()) return false
        return if (cleanPat.startsWith("*.")) {
            val suf = cleanPat.removePrefix("*.")
            cleanHost == suf || cleanHost.endsWith(".$suf")
        } else {
            cleanHost == cleanPat || cleanHost.endsWith(".$cleanPat")
        }
    }
}
