package com.example

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class DeceptionEngineTest {

    @Test
    fun standardTier_maintainsPerSiteStabilityAndMorphsAcrossSitesAndTrackers() {
        val seedA1 = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "news.example.com",
            effectiveLevel = DeceptionLevel.STANDARD,
            trackerClass = TrackerClass.FINGERPRINTER
        )
        val seedA2 = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "https://news.example.com/article/42",
            effectiveLevel = DeceptionLevel.STANDARD,
            trackerClass = TrackerClass.FINGERPRINTER
        )
        val seedB = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "shop.example.org",
            effectiveLevel = DeceptionLevel.STANDARD,
            trackerClass = TrackerClass.FINGERPRINTER
        )
        val seedDifferentTracker = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "news.example.com",
            effectiveLevel = DeceptionLevel.STANDARD,
            trackerClass = TrackerClass.AD_EXCHANGE
        )

        assertEquals("Same site + same tracker should keep consistent lie", seedA1, seedA2)
        assertNotEquals("Different sites must morph into distinct personas", seedA1, seedB)
        assertNotEquals("Consistency firewall must give different trackers distinct lies", seedA1, seedDifferentTracker)
    }

    @Test
    fun aggressiveTier_driftsOverTimeAndSplitsFramesViaIdentityFission() {
        val t0 = 1_700_000_000_000L
        val tLater = t0 + (20 * 60_000L) // +20 minutes > 15m bucket

        val seedTopT0 = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "research.example.com",
            effectiveLevel = DeceptionLevel.AGGRESSIVE,
            timeDriftMinutes = 15,
            nowEpochMs = t0,
            frameScope = "top"
        )
        val seedTopLater = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "research.example.com",
            effectiveLevel = DeceptionLevel.AGGRESSIVE,
            timeDriftMinutes = 15,
            nowEpochMs = tLater,
            frameScope = "top"
        )
        val seedIframeT0 = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = "zk_7f4a9c2e",
            domain = "research.example.com",
            effectiveLevel = DeceptionLevel.AGGRESSIVE,
            timeDriftMinutes = 15,
            nowEpochMs = t0,
            frameScope = "fission_adframe"
        )

        assertNotEquals("Aggressive mode should drift across time buckets", seedTopT0, seedTopLater)
        assertNotEquals("Identity fission must give third-party frames a distinct persona", seedTopT0, seedIframeT0)
    }

    @Test
    fun perSiteOverride_sitsAboveAllTiersAndReversibleSwitchRotatesContextId() {
        val base = ContainerProfile(name = "Primary")
        assertEquals("Default deception level must be Standard", DeceptionLevel.STANDARD, base.deceptionLevel)

        val switched = base.withDeceptionLevelReversible(DeceptionLevel.AGGRESSIVE)
        assertEquals(DeceptionLevel.AGGRESSIVE, switched.deceptionLevel)
        assertNotEquals("Switching levels must rotate isolated contextId to prevent identity bleed", base.contextId, switched.contextId)

        val overrides = listOf(
            SiteDeceptionOverrideEntity(
                domainPattern = "chase.com",
                policyName = SiteDeceptionPolicy.PIN_FROZEN.name,
                reason = "Banking Stability"
            ),
            SiteDeceptionOverrideEntity(
                domainPattern = "*.shop-tracker.io",
                policyName = SiteDeceptionPolicy.FORCE_AGGRESSIVE.name,
                reason = "Shopping Research"
            )
        )

        val (bankLevel, bankRule) = DeceptionEngine.resolveEffectiveLevel(switched, "secure.chase.com", overrides)
        assertEquals("Pin Frozen must override Aggressive down to OFF baseline", DeceptionLevel.OFF, bankLevel)
        assertNotNull(bankRule)

        val offProfile = switched.withDeceptionLevelReversible(DeceptionLevel.OFF)
        val (shopLevel, _) = DeceptionEngine.resolveEffectiveLevel(offProfile, "deals.shop-tracker.io", overrides)
        assertEquals("Force Aggressive must override OFF up to AGGRESSIVE", DeceptionLevel.AGGRESSIVE, shopLevel)
    }

    @Test
    fun autoFreezeAndTrackerClassifier_produceExplainableAuditAndScoreBreakdown() {
        assertEquals(TrackerClass.FINGERPRINTER, DeceptionEngine.classifyTracker("https://cdn.fpjs.io/v4/agent.js"))
        assertEquals(TrackerClass.SESSION_REPLAY, DeceptionEngine.classifyTracker("https://static.hotjar.com/c/hotjar.js"))
        assertEquals(TrackerClass.AD_EXCHANGE, DeceptionEngine.classifyTracker("https://securepubads.g.doubleclick.net/tag/js"))
        assertEquals(TrackerClass.ANALYTICS, DeceptionEngine.classifyTracker("https://www.google-analytics.com/g/collect"))

        val defaultProfile = ContainerProfile(name = "Standard Default")
        assertFalse("Polymorphic Deception Engine must be OFF by default", defaultProfile.polymorphicDeceptionEnabled)
        val disabledScore = DeceptionEngine.computeScore(defaultProfile, emptyList(), emptyList())
        assertEquals(0, disabledScore.totalScore)

        val profile = defaultProfile.copy(polymorphicDeceptionEnabled = true)
        val (overrideEntity, auditEvent) = DeceptionEngine.buildAutoFreezeArtifacts(
            profile = profile,
            domain = "https://auth.mybank.com/login",
            triggerReason = "Repeated CAPTCHA challenges detected"
        )
        assertTrue(overrideEntity.isAutoFrozen)
        assertEquals("auth.mybank.com", overrideEntity.domainPattern)
        assertEquals(SiteDeceptionPolicy.PIN_FROZEN, overrideEntity.policy)
        assertEquals(DeceptionTier.AUTO_FREEZE, auditEvent.tier)
        assertTrue(auditEvent.explanation.contains("Repeated CAPTCHA"))

        val honeypotAudit = DeceptionAuditEvent(
            domain = "tracker.example.com",
            tier = DeceptionTier.TIER_0,
            trackerClass = TrackerClass.ANALYTICS,
            isHoneypotHit = true,
            action = "Beacon Counter-Poisoned",
            explanation = "Injected decoy telemetry salt"
        )
        val score = DeceptionEngine.computeScore(
            profile = profile,
            overrides = listOf(overrideEntity),
            auditEvents = listOf(auditEvent, honeypotAudit)
        )
        assertTrue("Standard score should be in healthy balanced range", score.totalScore in 65..95)
        assertEquals(1, score.honeypotsTripped)
        assertEquals(1, score.autoFrozenSiteCount)
        assertTrue(score.profileFragmentationPercent >= 70)
    }

    @Test
    fun searchEnginePresetsAndCookieBotWarmup_generateExpectedUrlsAndSeededHistory() {
        val defaults = BrowserSettingsEntity()
        assertEquals("Google must be the default search engine", SearchEnginePreset.GOOGLE, defaults.searchEngine)
        assertEquals("https://www.google.com/search?q=privacy+test", SearchEnginePreset.GOOGLE.buildSearchUrl("privacy test"))
        assertEquals("https://www.bing.com/search?q=privacy+test", SearchEnginePreset.BING.buildSearchUrl("privacy test"))
        assertEquals("https://search.brave.com/search?q=privacy+test", SearchEnginePreset.BRAVE.buildSearchUrl("privacy test"))
        assertEquals("https://yandex.com/search/?text=privacy+test", SearchEnginePreset.YANDEX.buildSearchUrl("privacy test"))

        val profile = ContainerProfile(name = "Warmup Container", profileAgeDays = 14)
        val entries = CookieBotEngine.buildSessionHistoryEntries(profile, CookieBotPersona.TECH_DEVELOPER, nowMs = 1_750_000_000_000L)
        assertEquals(8, entries.size)
        assertTrue(entries.all { it.isCookieBotSeeded && it.profileId == profile.id && it.url.startsWith("https://") })
        assertTrue(entries.all { it.visitedAt < 1_750_000_000_000L })
    }
}
