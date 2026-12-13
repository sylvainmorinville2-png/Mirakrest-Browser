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
import com.example.security.*
import com.example.ui.theme.MonoFontFamily

@Composable
fun FingerprintPrivacyAdvisorCard(
    profile: ContainerProfile,
    browserSettings: BrowserSettingsEntity,
    webRtcReport: WebRtcLeakTestReport?,
    tripwireEvents: List<FingerprinterTripwireEvent>,
    liveDomSnapshot: LiveDomFingerprintSnapshot?,
    onApplyQuickFix: (String) -> Unit,
    onHardenAll: () -> Unit,
    onRunLiveDomProbe: () -> Unit,
    onOpenMiraketNetwork: () -> Unit,
    tagPrefix: String = ""
) {
    val report = remember(profile, browserSettings, webRtcReport, tripwireEvents, liveDomSnapshot) {
        FingerprintUniquenessAnalyzer.analyze(
            profile = profile,
            settings = browserSettings,
            webRtcReport = webRtcReport,
            tripwireEvents = tripwireEvents,
            liveDomSnapshot = liveDomSnapshot
        )
    }

    var showSurfaceBreakdown by remember { mutableStateOf(false) }

    val tierColor = when (report.uniquenessTier) {
        UniquenessRiskTier.CROWD_BLENDED -> MaterialTheme.colorScheme.primary
        UniquenessRiskTier.MODERATELY_DISTINCT -> MaterialTheme.colorScheme.secondary
        UniquenessRiskTier.HIGHLY_UNIQUE -> MaterialTheme.colorScheme.tertiary
        UniquenessRiskTier.CRITICAL_EXPOSURE -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, tierColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}fingerprint_advisor_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Uniqueness & Privacy Resilience Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fingerprint Uniqueness & Privacy Diagnostic",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${report.uniquenessTier.label} • ${report.totalEntropyBits} bits entropy",
                        style = MaterialTheme.typography.labelMedium,
                        color = tierColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tierColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, tierColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${report.privacyScore}/100",
                        style = MaterialTheme.typography.titleMedium,
                        color = tierColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("${tagPrefix}fp_privacy_score_badge")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Crowd Anonymity: ${report.crowdAnonymityLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily,
                        color = tierColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = report.verdictSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Action Buttons: 1-Tap Harden Session + Live DOM Probe + Miraket Proxy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onHardenAll,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}fp_harden_all_button")
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("1-Tap Harden Session")
                }
                OutlinedButton(
                    onClick = onRunLiveDomProbe,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}fp_live_probe_button")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Probe Live Tab")
                }
                OutlinedButton(
                    onClick = onOpenMiraketNetwork,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}fp_open_network_button")
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Proxy / DoH")
                }
            }

            // Optional Live DOM Probe Verification Banner
            liveDomSnapshot?.let { snap ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Verified Live DOM Fingerprint (${snap.pageUrl.take(44)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Platform: ${snap.platform} • GPU: ${snap.webglVendor} / ${snap.webglRenderer}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                        )
                        Text(
                            text = "Screen: ${snap.screenMetrics} • TZ: ${snap.timezone} (${snap.language}) • ${snap.hardwareConcurrency}c/${snap.deviceMemoryGb}GB",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                        )
                        Text(
                            text = "Canvas Hash: ${snap.canvasHashPreview} • WebRTC: ${snap.webrtcStatus} • GPC: ${if (snap.gpcEnabled) "1" else "0"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))

            // 2. What Is Making Your Browser Session Vulnerable
            Text(
                text = "What Is Making Your Session Vulnerable (${report.vulnerabilities.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )

            if (report.vulnerabilities.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "No active fingerprint leaks or signal contradictions detected. Your session blends cleanly into a coherent mobile cohort.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                report.vulnerabilities.forEach { vuln ->
                    val vColor = when (vuln.severity) {
                        FindingSeverity.CRITICAL, FindingSeverity.HIGH -> MaterialTheme.colorScheme.error
                        FindingSeverity.MEDIUM -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, vColor.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "[${vuln.severity.badge}] ${vuln.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = vColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                AssistChip(
                                    onClick = {
                                        if (vuln.quickFixId == "OPEN_MIRAKET_PROXY") onOpenMiraketNetwork()
                                        else onApplyQuickFix(vuln.quickFixId)
                                    },
                                    label = { Text(vuln.quickFixLabel, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .testTag("${tagPrefix}fp_fix_${vuln.id}")
                                )
                            }
                            Text(
                                text = vuln.whyVulnerable,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Action: ${vuln.howToImprove}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))

            // 3. What Can Be Done To Improve Privacy
            Text(
                text = "What Can Be Done To Improve Privacy",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                report.recommendations.forEach { rec ->
                    Text(
                        text = "• $rec",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 4. Expandable 12-Surface Shannon Entropy Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "12-Vector Entropy Surface Breakdown",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showSurfaceBreakdown = !showSurfaceBreakdown },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("${tagPrefix}fp_toggle_vectors_button")
                ) {
                    Text(if (showSurfaceBreakdown) "Hide Vectors" else "Show Vectors (${report.vectors.size})")
                }
            }

            if (showSurfaceBreakdown) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.vectors.forEach { vec ->
                        val sColor = when (vec.status) {
                            "PROTECTED" -> MaterialTheme.colorScheme.primary
                            "MODERATE" -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = vec.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${vec.entropyBits} / ${vec.maxBits} bits [${vec.status}]",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = sColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = vec.observedValue,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = vec.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
