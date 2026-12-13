package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.MonoFontFamily

/**
 * Outcome-framed Layered Polymorphic Deception settings & auditable dashboard.
 * Implements graduated tiers:
 * - Tier 0: Always-on invisible honeypots, canary fields, fake storage bait & beacon counter-poisoning (no toggle).
 * - Tier 1 (Default "Standard"): Per-site chimeric stability + Consistency Firewall + Auto-Freeze breakage guard.
 * - Tier 2 (Opt-In "Aggressive"): Time-drifting morphing, identity fission, click/scroll tarpits & decoy personas.
 * - Tier 3 (Experimental Lab): Versioned flag + breakage telemetry (Gradient Morph, P2P Seed Pool, Graph Fusion).
 * - Per-Site Override above all tiers: Pin Frozen (Banking) / Force Aggressive (Research/Shopping).
 */
@Composable
fun DeceptionSettingsCard(
    profile: ContainerProfile,
    activeSiteUrl: String,
    overrides: List<SiteDeceptionOverrideEntity>,
    auditEvents: List<DeceptionAuditEvent>,
    labBreakageCount: Int,
    onProfileUpdated: (ContainerProfile) -> Unit,
    onToggleExperimentalDeception: (Boolean, ContainerProfile) -> Unit = { _, _ -> },
    onSelectDeceptionLevel: (DeceptionLevel, ContainerProfile) -> Unit,
    onUpsertSiteOverride: (String, SiteDeceptionPolicy, String) -> Unit,
    onRemoveSiteOverride: (Int) -> Unit,
    onClearAuditLog: () -> Unit,
    tagPrefix: String
) {
    val scoreSummary = remember(profile, overrides, auditEvents) {
        DeceptionEngine.computeScore(profile, overrides, auditEvents)
    }
    val currentHost = remember(activeSiteUrl) {
        DeceptionEngine.normalizeDomain(activeSiteUrl)
            .takeIf { it.isNotBlank() && !it.startsWith("about") }
            .orEmpty()
    }
    var overrideDomainDraft by remember(currentHost) { mutableStateOf(currentHost) }
    var selectedOverridePolicy by remember { mutableStateOf(SiteDeceptionPolicy.PIN_FROZEN) }

    val scoreAccent = when {
        !profile.polymorphicDeceptionEnabled -> MaterialTheme.colorScheme.outline
        scoreSummary.totalScore >= 80 -> MaterialTheme.colorScheme.primary
        scoreSummary.totalScore >= 55 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, scoreAccent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}deception_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 0. Experimental Master Opt-In Header (OFF by default)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = null,
                            tint = if (profile.polymorphicDeceptionEnabled) scoreAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (profile.polymorphicDeceptionEnabled) {
                                "Polymorphic Deception • ${scoreSummary.totalScore}/100"
                            } else {
                                "Experimental: Polymorphic Deception"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (profile.polymorphicDeceptionEnabled) scoreAccent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (profile.polymorphicDeceptionEnabled) {
                            scoreSummary.postureLabel
                        } else {
                            "Off by default. Toggle on to activate chimeric morphing, canary traps, and per-site deception tiers."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.polymorphicDeceptionEnabled,
                    onCheckedChange = { enabled ->
                        val next = profile.copy(polymorphicDeceptionEnabled = enabled)
                        onProfileUpdated(next)
                        onToggleExperimentalDeception(enabled, next)
                    },
                    modifier = Modifier.testTag("${tagPrefix}deception_experimental_toggle")
                )
            }

            AnimatedVisibility(visible = profile.polymorphicDeceptionEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Active Mode: ${profile.deceptionLevel.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = scoreAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = scoreAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, scoreAccent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = profile.deceptionLevel.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = scoreAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { scoreSummary.totalScore / 100f },
                color = scoreAccent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Live KPI Trio: Trackers Fed Fakes | Honeypots Tripped | Profile Fragmentation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeceptionKpiPill(
                    label = "Trackers Misled",
                    value = "${scoreSummary.trackersFedFakes}",
                    modifier = Modifier.weight(1f)
                )
                DeceptionKpiPill(
                    label = "Honeypots Hit",
                    value = "${scoreSummary.honeypotsTripped}",
                    modifier = Modifier.weight(1f)
                )
                DeceptionKpiPill(
                    label = "Fragmentation",
                    value = "${scoreSummary.profileFragmentationPercent}%",
                    modifier = Modifier.weight(1f)
                )
            }

            // 2. Outcome-Framed Deception Level Selector: Off / Standard (Default) / Aggressive
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Deception Level (Reversible • Containerized Storage)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeceptionLevel.entries.forEach { level ->
                        val selected = profile.deceptionLevel == level
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = profile.withDeceptionLevelReversible(level)
                                onProfileUpdated(next)
                                onSelectDeceptionLevel(level, next)
                            },
                            label = {
                                Text(
                                    text = level.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = when (level) {
                                            DeceptionLevel.OFF -> Icons.Default.AcUnit
                                            DeceptionLevel.STANDARD -> Icons.Default.VerifiedUser
                                            DeceptionLevel.AGGRESSIVE -> Icons.Default.LocalFireDepartment
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("${tagPrefix}deception_level_${level.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = "${profile.deceptionLevel.outcomeSummary} (${profile.deceptionLevel.breakageRiskLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (profile.deceptionLevel == DeceptionLevel.AGGRESSIVE) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            // Tier 0 Always-On Status Banner (Explicitly NO toggle)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}deception_tier0_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tier 0 Baseline Honeypots — Always Active (Zero Breakage)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Canary fields, decoy DOM traps, rotating _uid/visitor_id bait & beacon counter-poisoning run silently.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Tier 1 Safety Net: Auto-Freeze Guard + Consistency Firewall summary
            DeceptionToggleRow(
                title = "Auto-Freeze Breakage Guard (Tier 1 Safety Net)",
                subtitle = "Detects login loops or repeated CAPTCHAs and auto-pins a frozen persona with an explainable audit entry.",
                checked = profile.deceptionAutoFreezeEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(deceptionAutoFreezeEnabled = it)) },
                testTag = "${tagPrefix}deception_autofreeze_toggle"
            )

            // Tier 2 Opt-In Aggressive Controls (Clearly labeled Higher Breakage)
            AnimatedVisibility(visible = profile.deceptionLevel == DeceptionLevel.AGGRESSIVE) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}deception_tier2_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tier 2 Aggressive Deception (Higher Breakage Risk)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Drift Cadence:", style = MaterialTheme.typography.labelSmall)
                            listOf(5, 15, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = profile.aggressiveTimeDriftMinutes == mins,
                                    onClick = { onProfileUpdated(profile.copy(aggressiveTimeDriftMinutes = mins)) },
                                    label = { Text("${mins}m") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        DeceptionToggleRow(
                            title = "Identity Fission (Cross-Frame Split)",
                            subtitle = "Third-party tracker iframes see unrelated personas from top-level site",
                            checked = profile.aggressiveIdentityFissionEnabled,
                            onCheckedChange = { onProfileUpdated(profile.copy(aggressiveIdentityFissionEnabled = it)) }
                        )
                        DeceptionToggleRow(
                            title = "Click & Scroll Tarpits",
                            subtitle = "Feeds damped, jittered interaction streams to detected session-replay trackers",
                            checked = profile.aggressiveClickScrollTarpitEnabled,
                            onCheckedChange = { onProfileUpdated(profile.copy(aggressiveClickScrollTarpitEnabled = it)) }
                        )
                        DeceptionToggleRow(
                            title = "Poisoned Decoy Personas",
                            subtitle = "Seeds rotating synthetic cohort bait for ad exchanges & behavioral scrapers",
                            checked = profile.aggressiveDecoyPersonasEnabled,
                            onCheckedChange = { onProfileUpdated(profile.copy(aggressiveDecoyPersonasEnabled = it)) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // 3. Per-Site Override (Sits Above All Tiers)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("${tagPrefix}deception_site_overrides_section")
            ) {
                Text(
                    text = "Per-Site Deception Overrides (${overrides.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Sits above all tiers: pin a frozen persona for banking/checkout, or force aggressive for research/shopping.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = overrideDomainDraft,
                        onValueChange = { overrideDomainDraft = it },
                        label = { Text("Domain (e.g. bank.com)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}deception_override_domain_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            if (overrideDomainDraft.isNotBlank()) {
                                onUpsertSiteOverride(overrideDomainDraft, selectedOverridePolicy, "")
                                overrideDomainDraft = ""
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}deception_add_override_button")
                    ) {
                        Text("Apply")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SiteDeceptionPolicy.entries.forEach { pol ->
                        FilterChip(
                            selected = selectedOverridePolicy == pol,
                            onClick = { selectedOverridePolicy = pol },
                            label = { Text(pol.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("${tagPrefix}deception_policy_${pol.name.lowercase()}")
                        )
                    }
                }

                overrides.forEach { rule ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rule.domainPattern,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (rule.isAutoFrozen) "[AUTO-FROZEN]" else "[${rule.policy.shortBadge}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = if (rule.isAutoFrozen || rule.policy == SiteDeceptionPolicy.PIN_FROZEN) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        }
                                    )
                                }
                                Text(
                                    text = rule.reason + if (rule.pinnedSeedTag.isNotBlank()) " • #${rule.pinnedSeedTag}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onRemoveSiteOverride(rule.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove override for ${rule.domainPattern}"
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // 4. Tier 3 Experimental / Lab (Behind Versioned Flag + Breakage Telemetry)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DeceptionToggleRow(
                    title = "Tier 3 Experimental Lab (${profile.labFlagVersion})",
                    subtitle = "Adversarial-ML exotica behind versioned flag • Recorded lab breakages: $labBreakageCount",
                    checked = profile.labExperimentalUnlocked,
                    onCheckedChange = { onProfileUpdated(profile.copy(labExperimentalUnlocked = it)) },
                    testTag = "${tagPrefix}deception_lab_unlock_toggle"
                )
                AnimatedVisibility(visible = profile.labExperimentalUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${tagPrefix}deception_tier3_lab_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DeceptionToggleRow(
                                title = "Gradient-Guided Adversarial Morphing",
                                subtitle = "Perturbs high-weight fingerprint features across ML classifier decision boundaries",
                                checked = profile.labGradientAdversarialMorphEnabled,
                                onCheckedChange = { onProfileUpdated(profile.copy(labGradientAdversarialMorphEnabled = it)) },
                                testTag = "${tagPrefix}deception_lab_gradient_toggle"
                            )
                            DeceptionToggleRow(
                                title = "P2P Metadata Seed Pool (No Traffic Relay)",
                                subtitle = "Mixes crowd-sampled plausibility seeds locally so personas blend into population density",
                                checked = profile.labP2pSeedPoolEnabled,
                                onCheckedChange = { onProfileUpdated(profile.copy(labP2pSeedPoolEnabled = it)) },
                                testTag = "${tagPrefix}deception_lab_p2p_toggle"
                            )
                            DeceptionToggleRow(
                                title = "Graph Fusion Attacks (Poison-the-Graph)",
                                subtitle = "Occasionally shares a decoy cohort token across unrelated sessions to corrupt tracker graphs",
                                checked = profile.labGraphFusionAttackEnabled,
                                onCheckedChange = { onProfileUpdated(profile.copy(labGraphFusionAttackEnabled = it)) },
                                testTag = "${tagPrefix}deception_lab_fusion_toggle"
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // 5. Auditable Per-Site Spoof & Explainable Auto-Freeze Log ("Explainable Lies")
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("${tagPrefix}deception_audit_log_section")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Explainable Lies & Spoof Audit Log (${auditEvents.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (auditEvents.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAuditLog,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }

                if (auditEvents.isEmpty()) {
                    Text(
                        text = "No per-site deception decisions logged yet. Browse any site or switch Deception Level to inspect auditable spoof seeds and auto-freeze reasons.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    auditEvents.take(8).forEach { ev ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "[${ev.tier.badge}] ${ev.action}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when (ev.tier) {
                                            DeceptionTier.AUTO_FREEZE -> MaterialTheme.colorScheme.secondary
                                            DeceptionTier.TIER_2, DeceptionTier.TIER_3 -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = ev.domain.take(24) + if (ev.personaSeedTag.isNotBlank()) " #${ev.personaSeedTag}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = ev.explanation,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
                } // end AnimatedVisibility Column
            } // end AnimatedVisibility
        }
    }
}

/**
 * CookieBot Session History Warm-Up card allowing one-toggle population of realistic,
 * time-staggered browsing history and warm first-party cookies for the active container.
 */
@Composable
fun CookieBotSessionWarmupCard(
    profile: ContainerProfile,
    totalHistoryCount: Int,
    onProfileUpdated: (ContainerProfile) -> Unit,
    onToggleCookieBot: (Boolean, CookieBotPersona, ContainerProfile) -> Unit,
    onRunCookieBotWarmup: (CookieBotPersona, ContainerProfile) -> Unit,
    onOpenHistory: () -> Unit,
    tagPrefix: String
) {
    val activePersona = profile.cookieBotPersona
    val accent = if (profile.cookieBotEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}cookiebot_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Cookie,
                            contentDescription = null,
                            tint = if (profile.cookieBotEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "CookieBot Session Warm-Up",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Populates the container session with realistic browsing history & aged first-party cookie state.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.cookieBotEnabled,
                    onCheckedChange = { enabled ->
                        val next = profile.copy(cookieBotEnabled = enabled)
                        onProfileUpdated(next)
                        onToggleCookieBot(enabled, activePersona, next)
                    },
                    modifier = Modifier.testTag("${tagPrefix}cookiebot_toggle")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CookieBotPersona.entries.forEach { persona ->
                    FilterChip(
                        selected = activePersona == persona,
                        onClick = {
                            val next = profile.copy(cookieBotPersonaName = persona.name)
                            onProfileUpdated(next)
                        },
                        label = { Text(persona.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}cookiebot_persona_${persona.name.lowercase()}")
                    )
                }
            }

            Text(
                text = "${activePersona.summary} • Seeded in session: ${profile.cookieBotSeededCount} visit(s)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val next = profile.copy(cookieBotEnabled = true, cookieBotPersonaName = activePersona.name)
                        onProfileUpdated(next)
                        onRunCookieBotWarmup(activePersona, next)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookiebot_run_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Populate History", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookiebot_view_history_button")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("History ($totalHistoryCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DeceptionKpiPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeceptionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
