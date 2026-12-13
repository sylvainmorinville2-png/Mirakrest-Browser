package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.security.ProxMintApiClient
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

/**
 * ProxMint Premium Residential Proxies integration card.
 * Connects to `https://proxmint.com/api/v1` using `BuildConfig.PROXMINT_API_KEY`
 * (configured via AI Studio Secrets panel) and builds live `gw.proxmint.com`
 * HTTP (:823), SOCKS5 (:824), and Sticky (:10000-20000 or `sessid` + `sessttl`)
 * residential exit configurations with Country/State/City/ZIP/ASN targeting.
 */
@Composable
fun ProxMintResidentialCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    advState: PrivacyAdvancedUiState,
    callbacks: PrivacyAdvancedCallbacks,
    tagPrefix: String
) {
    val apiKeyConfigured = remember { ProxMintApiClient.isApiKeyConfigured() }
    val isActive = profile.proxMintEnabled && profile.proxyProtocol != ProxyProtocol.NONE
    val accentColor = when {
        isActive -> MaterialTheme.colorScheme.primary
        apiKeyConfigured -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}proxmint_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header + Live Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "ProxMint Residential Proxies",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "gw.proxmint.com • HTTP :823 • SOCKS5 :824 • Sticky 10000–20000",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = when {
                            isActive -> "ACTIVE"
                            apiKeyConfigured -> "API READY"
                            else -> "SECRETS KEY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!apiKeyConfigured) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Set PROXMINT_API_KEY (pmk_...) in the AI Studio Secrets panel to auto-sync your ProxMint residential balance, credentials, and generator API. You can also enter gateway credentials below.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Account Balance & Bandwidth Pack Snapshot (when synced via GET /api/v1/account)
            advState.proxMintAccount?.let { acct ->
                val primaryPack = acct.products.firstOrNull()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}proxmint_account_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = acct.summary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (primaryPack != null && primaryPack.totalGb > 0.0) {
                            val ratio = (primaryPack.remainingGb / primaryPack.totalGb).toFloat().coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.2f GB left of %.2f GB • Gateway %s",
                                    primaryPack.remainingGb,
                                    primaryPack.totalGb,
                                    primaryPack.gatewayHost
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        advState.proxMintUsage?.let { usage ->
                            Text(
                                text = usage.summary,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 1-Tap API Sync, Test Connection & Generate Lines Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { callbacks.onSyncProxMintAccount(profile, onProfileUpdated) },
                    enabled = !advState.isProxMintBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_sync_button")
                ) {
                    if (advState.isProxMintBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("Sync Account", maxLines = 1)
                }

                FilledTonalButton(
                    onClick = { callbacks.onTestProxMintConnection(profile) },
                    enabled = !advState.isProxMintBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_test_button")
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Test Connection", maxLines = 1)
                }

                OutlinedButton(
                    onClick = { callbacks.onGenerateProxMintLines(profile) },
                    enabled = !advState.isProxMintBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_generate_button")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Generator API", maxLines = 1)
                }
            }

            // Protocol Quick Selector: HTTP (:823) | SOCKS5 (:824) | Direct (Off)
            Text("Gateway Protocol", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = profile.proxMintEnabled && profile.proxyProtocol == ProxyProtocol.HTTP,
                    onClick = {
                        val updated = ProxMintGatewayBuilder.applyToProfile(
                            profile = profile,
                            protocol = ProxyProtocol.HTTP
                        )
                        onProfileUpdated(updated)
                        callbacks.onApplyProxMintProfile(updated)
                    },
                    label = { Text("HTTP/HTTPS (:823)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_proto_http")
                )
                FilterChip(
                    selected = profile.proxMintEnabled && profile.proxyProtocol == ProxyProtocol.SOCKS5,
                    onClick = {
                        val updated = ProxMintGatewayBuilder.applyToProfile(
                            profile = profile,
                            protocol = ProxyProtocol.SOCKS5
                        )
                        onProfileUpdated(updated)
                        callbacks.onApplyProxMintProfile(updated)
                    },
                    label = { Text("SOCKS5 (:824)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_proto_socks5")
                )
                FilterChip(
                    selected = !profile.proxMintEnabled || profile.proxyProtocol == ProxyProtocol.NONE,
                    onClick = {
                        val disabled = profile.copy(
                            proxMintEnabled = false,
                            proxyProtocolName = ProxyProtocol.NONE.name
                        )
                        onProfileUpdated(disabled)
                        callbacks.onApplyProxMintProfile(disabled)
                    },
                    label = { Text("Direct (Off)") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxmint_proto_off")
                )
            }

            // Session Mode: Rotating | Sticky (TTL) | Sticky (Port 10000-20000)
            Text("IP Rotation & Sticky Session", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProxMintSessionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = profile.proxMintSessionMode == mode,
                        onClick = {
                            val updated = ProxMintGatewayBuilder.applyToProfile(
                                profile = profile,
                                sessionMode = mode
                            )
                            onProfileUpdated(updated)
                            callbacks.onApplyProxMintProfile(updated)
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}proxmint_session_${mode.name.lowercase()}")
                    )
                }
            }
            Text(
                text = profile.proxMintSessionMode.summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Sticky Session TTL or Sticky Port Controls + 1-Tap Rotate IP
            AnimatedVisibility(visible = profile.proxMintSessionMode != ProxMintSessionMode.ROTATING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (profile.proxMintSessionMode == ProxMintSessionMode.STICKY_USERNAME) {
                        listOf(10, 30, 60, 120).forEach { mins ->
                            FilterChip(
                                selected = profile.proxMintStickyTtlMinutes == mins,
                                onClick = {
                                    val updated = ProxMintGatewayBuilder.applyToProfile(
                                        profile = profile,
                                        stickyTtlMinutes = mins
                                    )
                                    onProfileUpdated(updated)
                                    callbacks.onApplyProxMintProfile(updated)
                                },
                                label = { Text("${mins}m TTL") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Sticky Port: ${profile.proxMintStickyPort}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = { callbacks.onRotateProxMintStickyIp(profile, onProfileUpdated) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}proxmint_rotate_ip_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (profile.proxMintSessionMode == ProxMintSessionMode.STICKY_PORT) "New Port" else "Rotate IP",
                            maxLines = 1
                        )
                    }
                }
            }

            // Geo-Targeting Country Chips + Carrier Match
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Residential Geo-Targeting", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                TextButton(
                    onClick = {
                        val updated = ProxMintGatewayBuilder.applyToProfile(
                            profile = profile,
                            countryCode = profile.carrierCountryIso
                        )
                        onProfileUpdated(updated)
                        callbacks.onApplyProxMintProfile(updated)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Match SIM (${profile.carrierCountryIso.uppercase(Locale.US)})")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProxMintCountryPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = profile.proxMintCountryCode.equals(preset.code, ignoreCase = true),
                        onClick = {
                            val updated = ProxMintGatewayBuilder.applyToProfile(
                                profile = profile,
                                countryCode = preset.code
                            )
                            onProfileUpdated(updated)
                            callbacks.onApplyProxMintProfile(updated)
                        },
                        label = { Text(preset.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}proxmint_country_${preset.name.lowercase()}")
                    )
                }
            }

            // Granular State / City / ZIP / ASN (available when a country is targeted)
            AnimatedVisibility(visible = profile.proxMintCountryCode.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = profile.proxMintState,
                            onValueChange = { v ->
                                onProfileUpdated(ProxMintGatewayBuilder.applyToProfile(profile, state = v))
                            },
                            label = { Text("State / Region") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = profile.proxMintCity,
                            onValueChange = { v ->
                                onProfileUpdated(ProxMintGatewayBuilder.applyToProfile(profile, city = v))
                            },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = profile.proxMintZip,
                            onValueChange = { v ->
                                onProfileUpdated(ProxMintGatewayBuilder.applyToProfile(profile, zip = v))
                            },
                            label = { Text("ZIP / Postal") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = profile.proxMintAsn,
                            onValueChange = { v ->
                                onProfileUpdated(ProxMintGatewayBuilder.applyToProfile(profile, asn = v))
                            },
                            label = { Text("ASN (e.g. 7922)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Live Computed Endpoint Preview
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}proxmint_endpoint_preview")
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Resolved Gateway: ${profile.proxyProtocol.label} • ${profile.proxyHost.ifBlank { ProxMintGatewayBuilder.GATEWAY_HOST }}:${profile.proxyPort}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Targeted Auth User: ${profile.proxyUsername.ifBlank { "(Sync Account or enter gateway user below)" }}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Status / Connectivity Check / Generated Lines feedback
            advState.proxMintCheckResult?.let { check ->
                Text(
                    text = check.summary,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = if (check.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            if (advState.proxMintStatusMessage.isNotBlank()) {
                Text(
                    text = advState.proxMintStatusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (advState.proxMintErrorMessage.isNotBlank()) {
                Text(
                    text = advState.proxMintErrorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (advState.proxMintGeneratedLines.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Generated ProxMint Lines (${advState.proxMintGeneratedLines.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        advState.proxMintGeneratedLines.take(3).forEach { line ->
                            val redacted = line.replace(Regex(":([^:@/]+)@"), ":••••@")
                            Text(
                                text = redacted,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
