package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.GeckoCppConfigEngine
import com.example.model.ContainerProfile
import com.example.ui.theme.MonoFontFamily

@Composable
fun CppStealthAndHttp2CoherenceCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    tagPrefix: String = ""
) {
    val audit = remember(profile) { GeckoCppConfigEngine.auditHttp2AndJa4Coherence(profile) }
    val statusColor = if (audit.isFullyCoherent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}cpp_http2_coherence_card")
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (audit.isFullyCoherent) Icons.Default.VerifiedUser else Icons.Default.Memory,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "C++ Engine, HTTP/2 Akamai & JA4 Coherence",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${audit.wireEngineFamily} • ${audit.antiBotLayersSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${audit.score}/100",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "H2 Pseudo-Headers: ${audit.h2PseudoHeaderOrder}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = "Akamai H2 SETTINGS: ${audit.h2SettingsFingerprint}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = "NSS TLS 1.3 JA4: ${audit.expectedJa4Prefix} • ${audit.clientHintsWireState}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            audit.findings.forEach { finding ->
                Text(
                    text = "• $finding",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            StealthSwitchRow(
                title = "Native C++ Gecko Runtime Config (YAML)",
                subtitle = "Enforces Necko HTTP/2 framing, NSS TLS 1.3, C++ ICE/mDNS & font-visibility gates",
                checked = profile.cppGeckoEngineHardeningEnabled,
                tag = "${tagPrefix}cpp_gecko_hardening_switch",
                onCheckedChange = { onProfileUpdated(profile.copy(cppGeckoEngineHardeningEnabled = it)) }
            )
            StealthSwitchRow(
                title = "HTTP/2 Akamai & TLS JA4 Wire-Coherent Mode",
                subtitle = "Aligns User-Agent & Client Hints with native m,p,a,s HTTP/2 frames and NSS JA4",
                checked = profile.http2AkamaiCoherentModeEnabled,
                tag = "${tagPrefix}http2_akamai_coherent_switch",
                onCheckedChange = { onProfileUpdated(profile.copy(http2AkamaiCoherentModeEnabled = it)) }
            )
            StealthSwitchRow(
                title = "Zero-Race Synchronous document_start Pre-Bake",
                subtitle = "Applies persona before inline <head> scripts execute (0ms race window)",
                checked = profile.zeroRaceDocStartStealthEnabled,
                tag = "${tagPrefix}zero_race_doc_start_switch",
                onCheckedChange = { onProfileUpdated(profile.copy(zeroRaceDocStartStealthEnabled = it)) }
            )
            StealthSwitchRow(
                title = "Worker & Cross-Realm iframe Prototype Sync",
                subtitle = "Synchronizes Dedicated/Shared Workers and about:blank / srcdoc child realms",
                checked = profile.workerAndIframeRealmSyncEnabled,
                tag = "${tagPrefix}worker_iframe_sync_switch",
                onCheckedChange = { onProfileUpdated(profile.copy(workerAndIframeRealmSyncEnabled = it)) }
            )
            StealthSwitchRow(
                title = "Native Property Descriptor & Error.stack Hygiene",
                subtitle = "Non-constructible native getters and clean extension-free stack traces",
                checked = profile.descriptorAndStackHygieneEnabled,
                tag = "${tagPrefix}descriptor_stack_hygiene_switch",
                onCheckedChange = { onProfileUpdated(profile.copy(descriptorAndStackHygieneEnabled = it)) }
            )
        }
    }
}

@Composable
private fun StealthSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
