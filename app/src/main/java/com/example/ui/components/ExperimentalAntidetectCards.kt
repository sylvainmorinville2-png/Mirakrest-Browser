package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.MonoFontFamily

/**
 * Browser Compatibility & CAPTCHA Health Card (ON by default):
 * Controls the CAPTCHA & Web Form Compatibility Shield that fixes reCAPTCHA / Turnstile / hCaptcha
 * failures, enables native Material 3 Date/Time & <select> pickers, masks patched APIs as [native code],
 * and keeps Canvas2D readbacks non-destructive.
 */
@Composable
fun BrowserCompatibilityHealthCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    tagPrefix: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}compat_health_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "CAPTCHA & Form Compatibility Shield",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Protects reCAPTCHA, Turnstile, hCaptcha, native date pickers & <select> menus",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = profile.captchaCompatibilityShieldEnabled,
                    onCheckedChange = { onProfileUpdated(profile.copy(captchaCompatibilityShieldEnabled = it)) },
                    modifier = Modifier.testTag("${tagPrefix}captcha_shield_toggle")
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("✓ Native Date, Time & <select> Dropdown Pickers Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("✓ Function.prototype.toString() [native code] Masking Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("✓ Non-Destructive Offscreen Canvas & Intact TextMetrics/MediaQueryList", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("✓ Total Cookie Partitioning & Challenge-Frame Timing/Referer Bypass", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Experimental Feature #6 — Human-Cadence Traffic Shaping (OFF by default).
 * Shapes ONLY background requests (analytics, beacons, prefetch, below-fold images) using a
 * stable per-session mood, bounded concurrency (2–3), clamped log-normal inter-arrival timing,
 * and order perturbation while leaving user-blocking critical fetches & streaming unshaped.
 */
@Composable
fun HumanCadenceTrafficShapingCard(
    profile: ContainerProfile,
    stats: TrafficShapingStats,
    overrides: List<SiteTrafficShapingOverrideEntity>,
    activeSiteUrl: String,
    onProfileUpdated: (ContainerProfile) -> Unit,
    onToggleShaping: (Boolean, ContainerProfile) -> Unit,
    onUpsertOverride: (String, TrafficShapingMode) -> Unit,
    onRemoveOverride: (Int) -> Unit,
    tagPrefix: String
) {
    val activeHost = remember(activeSiteUrl) { DeceptionEngine.normalizeDomain(activeSiteUrl) }
    var domainDraft by remember(activeHost) { mutableStateOf(activeHost) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            1.dp,
            if (profile.humanCadenceShapingEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}traffic_shaping_card")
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Human-Cadence Traffic Shaping",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "EXPERIMENTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Two-plane split: critical fetches & streams bypass unshaped; background analytics/beacons follow a log-normal human cadence and flush on page-hide.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.humanCadenceShapingEnabled,
                    onCheckedChange = { enabled ->
                        val next = profile.copy(humanCadenceShapingEnabled = enabled)
                        onProfileUpdated(next)
                        onToggleShaping(enabled, next)
                    },
                    modifier = Modifier.testTag("${tagPrefix}traffic_shaping_toggle")
                )
            }

            if (profile.humanCadenceShapingEnabled) {
                // Live telemetry metrics strip
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Critical Unshaped: ${stats.unshapedCriticalCount}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        Text("Bg Shaped: ${stats.shapedBackgroundCount}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily, color = MaterialTheme.colorScheme.secondary)
                        Text("TTI Δ: +${stats.estimatedTtiDeltaPercent}%", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Stable Session Mood Selector
                Text("Session Cadence Mood (held stable per session)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SessionCadenceMood.entries.forEach { mood ->
                        FilterChip(
                            selected = profile.trafficShapingMood == mood,
                            onClick = { onProfileUpdated(profile.copy(trafficShapingMoodName = mood.name)) },
                            label = { Text(mood.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("${tagPrefix}mood_${mood.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = profile.trafficShapingMood.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Concurrency Cap + Order Perturbation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Background Concurrency Cap:", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3).forEach { cap ->
                            FilterChip(
                                selected = profile.trafficShapingMaxConcurrentBg == cap,
                                onClick = { onProfileUpdated(profile.copy(trafficShapingMaxConcurrentBg = cap)) },
                                label = { Text("$cap concurrent") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sub-Resource Order Perturbation", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("Shuffles non-dependent background fetches (${stats.reorderedBatchCount} reordered)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = profile.trafficShapingOrderPerturbEnabled,
                        onCheckedChange = { onProfileUpdated(profile.copy(trafficShapingOrderPerturbEnabled = it)) }
                    )
                }

                // Max Clamped Delay Slider
                Text(
                    text = "Max Background Delay Clamp: ${profile.trafficShapingMaxDelayMs}ms (prevents timeouts)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily
                )
                Slider(
                    value = profile.trafficShapingMaxDelayMs.toFloat(),
                    onValueChange = { onProfileUpdated(profile.copy(trafficShapingMaxDelayMs = it.toInt())) },
                    valueRange = 600f..5000f
                )

                // Per-site Strict / Relaxed / Bypass override
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = domainDraft,
                        onValueChange = { domainDraft = it },
                        label = { Text("Site override (e.g. bank.com)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            if (domainDraft.isNotBlank()) {
                                onUpsertOverride(domainDraft, TrafficShapingMode.RELAXED)
                                domainDraft = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Relax")
                    }
                    OutlinedButton(
                        onClick = {
                            if (domainDraft.isNotBlank()) {
                                onUpsertOverride(domainDraft, TrafficShapingMode.BYPASS)
                                domainDraft = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Bypass")
                    }
                }

                overrides.forEach { ov ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ov.domainPattern} -> ${ov.mode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveOverride(ov.id) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove traffic shaping override")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Experimental Feature #12 — Consent-Aware API Degradation (OFF by default).
 * Least-privilege capability gating: Baseline always on, Gated APIs served persona-coherent stubs
 * until user taps Allow/Always via the non-blocking HUD chip, High-Risk APIs hard-prompted.
 */
@Composable
fun ConsentApiDegradationCard(
    profile: ContainerProfile,
    sitePermissions: List<SiteApiPermissionEntity>,
    auditLog: List<ApiConsentAuditEvent>,
    onProfileUpdated: (ContainerProfile) -> Unit,
    onToggleConsentDegradation: (Boolean, ContainerProfile) -> Unit,
    onRevokePermission: (Int) -> Unit,
    tagPrefix: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            1.dp,
            if (profile.consentApiDegradationEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}consent_api_card")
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Consent-Aware API Degradation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "EXPERIMENTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Serves persona-coherent stubs for WebGL/WebGPU/Audio/Sensors/Fonts/Battery until a site earns consent via a non-blocking HUD chip. High-risk APIs hard-prompt.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.consentApiDegradationEnabled,
                    onCheckedChange = { enabled ->
                        val next = profile.copy(consentApiDegradationEnabled = enabled)
                        onProfileUpdated(next)
                        onToggleConsentDegradation(enabled, next)
                    },
                    modifier = Modifier.testTag("${tagPrefix}consent_api_toggle")
                )
            }

            if (profile.consentApiDegradationEnabled) {
                // Capability Tiers Legend
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Baseline (Always On): DOM, Layout, Fetch, Storage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Gated (Coherent Stub -> HUD Chip): WebGL, WebGPU, Audio, Sensors, Fonts, Battery, MediaDevices", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text("High-Risk (Hard Prompt, No Silent Stub): Geolocation, Clipboard, BT/USB/HID, Notifications", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }

                // Auto-escalation probe threshold
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Escalate HUD After:", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3, 5).forEach { n ->
                            FilterChip(
                                selected = profile.consentAutoEscalateThreshold == n,
                                onClick = { onProfileUpdated(profile.copy(consentAutoEscalateThreshold = n)) },
                                label = { Text("$n probes") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // "What This Site Can Touch" per-site capability matrix
                Text(
                    text = "What Sites Can Touch (${sitePermissions.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                if (sitePermissions.isEmpty()) {
                    Text(
                        text = "No per-site overrides recorded yet. All gated APIs default to persona-coherent stubs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sitePermissions.take(10).forEach { perm ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${tagPrefix}site_perm_${perm.domain}_${perm.capability.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${perm.domain} • ${perm.capability.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${perm.decision.label} (${perm.probeCount} probe(s))",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                TextButton(
                                    onClick = { onRevokePermission(perm.id) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("${tagPrefix}revoke_perm_${perm.id}")
                                ) {
                                    Text("Revoke", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                if (auditLog.isNotEmpty()) {
                    Text(
                        text = "Recorded Consent Audit (${auditLog.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    auditLog.take(4).forEach { ev ->
                        Text(
                            text = "• ${ev.domain}: ${ev.capability.label} -> ${ev.decision.label} [${ev.personaSeedTag}]",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
