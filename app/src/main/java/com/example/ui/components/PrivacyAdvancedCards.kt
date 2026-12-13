package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApiConsentAuditEvent
import com.example.model.ContainerProfile
import com.example.model.CookieBotPersona
import com.example.model.DeceptionAuditEvent
import com.example.model.DeceptionLevel
import com.example.model.DomainShieldRuleEntity
import com.example.model.ProxMintAccountSnapshot
import com.example.model.ProxMintCheckResult
import com.example.model.ProxMintUsageSummary
import com.example.model.ProxyProtocol
import com.example.model.SiteApiPermissionEntity
import com.example.model.SiteDeceptionOverrideEntity
import com.example.model.SiteDeceptionPolicy
import com.example.model.SiteTrafficShapingOverrideEntity
import com.example.model.TrafficShapingMode
import com.example.model.TrafficShapingStats
import com.example.security.Ja4LeakSelfTestReport
import com.example.security.PrivacyOpSecEngine
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

data class PrivacyAdvancedUiState(
    val isGeoLockRunning: Boolean = false,
    val geoLockStatusMessage: String = "",
    val isJa4TestRunning: Boolean = false,
    val ja4SelfTestReport: Ja4LeakSelfTestReport? = null,
    val ja4ErrorMessage: String = "",
    val domainShieldRules: List<DomainShieldRuleEntity> = emptyList(),
    val activeSiteUrl: String = "",
    val siteDeceptionOverrides: List<SiteDeceptionOverrideEntity> = emptyList(),
    val deceptionAuditLog: List<DeceptionAuditEvent> = emptyList(),
    val labBreakageCount: Int = 0,
    val browsingHistoryCount: Int = 0,
    val isProxMintBusy: Boolean = false,
    val proxMintAccount: ProxMintAccountSnapshot? = null,
    val proxMintUsage: ProxMintUsageSummary? = null,
    val proxMintCheckResult: ProxMintCheckResult? = null,
    val proxMintGeneratedLines: List<String> = emptyList(),
    val proxMintStatusMessage: String = "",
    val proxMintErrorMessage: String = "",
    val trafficShapingStats: TrafficShapingStats = TrafficShapingStats(),
    val siteTrafficShapingOverrides: List<SiteTrafficShapingOverrideEntity> = emptyList(),
    val siteApiPermissions: List<SiteApiPermissionEntity> = emptyList(),
    val apiConsentAuditLog: List<ApiConsentAuditEvent> = emptyList(),
    val browserSettings: com.example.model.BrowserSettingsEntity = com.example.model.BrowserSettingsEntity(),
    val webRtcLeakReport: com.example.model.WebRtcLeakTestReport? = null,
    val tripwireEvents: List<com.example.model.FingerprinterTripwireEvent> = emptyList(),
    val liveDomFingerprintSnapshot: com.example.security.LiveDomFingerprintSnapshot? = null,
    val exportedCookiesText: String = "",
    val parsedCookieVaultBundle: com.example.security.ParsedSessionVaultBundle? = null,
    val stagedSessionAccounts: List<com.example.security.ImportedAccountCredential> = emptyList()
)

data class PrivacyAdvancedCallbacks(
    val onOpenBurnerTab: () -> Unit,
    val onPanicShred: () -> Unit,
    val onOpenBundleDialog: () -> Unit,
    val onRunProxyGeoLock: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit,
    val onRunJa4SelfTest: (ContainerProfile) -> Unit,
    val onAddDomainShieldRule: (String, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    val onRemoveDomainShieldRule: (Int) -> Unit,
    val onTogglePolymorphicDeception: (Boolean, ContainerProfile) -> Unit = { _, _ -> },
    val onSelectDeceptionLevel: (DeceptionLevel, ContainerProfile) -> Unit = { _, _ -> },
    val onUpsertSiteDeceptionOverride: (String, SiteDeceptionPolicy, String) -> Unit = { _, _, _ -> },
    val onRemoveSiteDeceptionOverride: (Int) -> Unit = {},
    val onClearDeceptionAuditLog: () -> Unit = {},
    val onToggleCookieBot: (Boolean, CookieBotPersona, ContainerProfile) -> Unit = { _, _, _ -> },
    val onRunCookieBotWarmup: (CookieBotPersona, ContainerProfile) -> Unit = { _, _ -> },
    val onOpenHistory: () -> Unit = {},
    val onOpenMiraketNetwork: () -> Unit = {},
    val onSyncProxMintAccount: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit = { _, _ -> },
    val onTestProxMintConnection: (ContainerProfile) -> Unit = {},
    val onGenerateProxMintLines: (ContainerProfile) -> Unit = {},
    val onRotateProxMintStickyIp: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit = { _, _ -> },
    val onApplyProxMintProfile: (ContainerProfile) -> Unit = {},
    val onToggleHumanCadenceShaping: (Boolean, ContainerProfile) -> Unit = { _, _ -> },
    val onUpsertSiteTrafficShapingOverride: (String, TrafficShapingMode) -> Unit = { _, _ -> },
    val onRemoveSiteTrafficShapingOverride: (Int) -> Unit = {},
    val onToggleConsentApiDegradation: (Boolean, ContainerProfile) -> Unit = { _, _ -> },
    val onRevokeSiteApiPermission: (Int) -> Unit = {},
    val onApplyPrivacyQuickFix: (String, ContainerProfile, (ContainerProfile) -> Unit) -> Unit = { _, _, _ -> },
    val onHardenAllPrivacy: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit = { _, _ -> },
    val onRunLiveDomProbe: () -> Unit = {},
    val onOpenCookieLabSubmenu: () -> Unit = {},
    val onImportCookiesFromLab: (String, String, Boolean) -> Unit = { _, _, _ -> },
    val onRequestLiveCookiesExport: (String) -> Unit = {},
    val onUploadCookieVaultFile: () -> Unit = {},
    val onApplyParsedVaultBundle: (com.example.security.ParsedSessionVaultBundle, Boolean) -> Unit = { _, _ -> }
)

/**
 * Emits all next-gen OpSec, C++ Gecko / HTTP2 Akamai / JA4 Coherence, CAPTCHA/Form Compatibility,
 * Miraket Network launcher, Experimental #6 Traffic Shaping & #12 Consent-Aware API Degradation,
 * Exit Geo-Lock, JA4 Self-Test, Virtual Geolocation, Surface/Tracker Defense, and Per-Domain Shield cards.
 */
fun LazyListScope.privacyAdvancedSectionItems(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    advState: PrivacyAdvancedUiState,
    callbacks: PrivacyAdvancedCallbacks,
    tagPrefix: String
) {
    item(key = "${tagPrefix}_cpp_http2_coherence_card") {
        CppStealthAndHttp2CoherenceCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated,
            tagPrefix = tagPrefix
        )
    }
    item(key = "${tagPrefix}_compat_health_card") {
        BrowserCompatibilityHealthCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated,
            tagPrefix = tagPrefix
        )
    }
    item(key = "${tagPrefix}_miraket_network_launcher_card") {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}miraket_network_launcher")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Miraket Network (ProxMint • DoH • WebRTC)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Configure ProxMint Country/Province/City (SOCKS5 or HTTP/HTTPS), DNS-over-HTTPS resolvers, and run the live WebRTC Leak Test.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = callbacks.onOpenMiraketNetwork,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}open_miraket_network_button")
                ) {
                    Text("Open")
                }
            }
        }
    }
    item(key = "${tagPrefix}_traffic_shaping_card") {
        HumanCadenceTrafficShapingCard(
            profile = profile,
            stats = advState.trafficShapingStats,
            overrides = advState.siteTrafficShapingOverrides,
            activeSiteUrl = advState.activeSiteUrl,
            onProfileUpdated = onProfileUpdated,
            onToggleShaping = callbacks.onToggleHumanCadenceShaping,
            onUpsertOverride = callbacks.onUpsertSiteTrafficShapingOverride,
            onRemoveOverride = callbacks.onRemoveSiteTrafficShapingOverride,
            tagPrefix = tagPrefix
        )
    }
    item(key = "${tagPrefix}_consent_api_card") {
        ConsentApiDegradationCard(
            profile = profile,
            sitePermissions = advState.siteApiPermissions,
            auditLog = advState.apiConsentAuditLog,
            onProfileUpdated = onProfileUpdated,
            onToggleConsentDegradation = callbacks.onToggleConsentApiDegradation,
            onRevokePermission = callbacks.onRevokeSiteApiPermission,
            tagPrefix = tagPrefix
        )
    }
    item(key = "${tagPrefix}_proxy_geolock_card") {
        ProxyGeoLockAndJa4Card(
            profile = profile,
            onProfileUpdated = onProfileUpdated,
            advState = advState,
            callbacks = callbacks,
            tagPrefix = tagPrefix
        )
    }
    item(key = "${tagPrefix}_virtual_geo_card") {
        VirtualGeolocationCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated
        )
    }
    item(key = "${tagPrefix}_surface_tracker_card") {
        SurfaceAndTrackerDefenseCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated
        )
    }
    item(key = "${tagPrefix}_domain_shields_card") {
        PerDomainShieldOverridesCard(
            rules = advState.domainShieldRules,
            onAddRule = callbacks.onAddDomainShieldRule,
            onRemoveRule = callbacks.onRemoveDomainShieldRule,
            tagPrefix = tagPrefix
        )
    }
}

@Composable
fun OpSecQuickActionBar(
    onOpenBurnerTab: () -> Unit,
    onPanicShred: () -> Unit,
    onOpenBundleDialog: () -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = onOpenBurnerTab,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("${tagPrefix}burner_tab_button")
        ) {
            Icon(Icons.Default.Whatshot, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("1-Tap Burner Tab", maxLines = 1)
        }

        OutlinedButton(
            onClick = onPanicShred,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("${tagPrefix}panic_shred_button")
        ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Panic Shred", maxLines = 1)
        }

        OutlinedButton(
            onClick = onOpenBundleDialog,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("${tagPrefix}bundle_button")
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(".chameleon Backup", maxLines = 1)
        }
    }
}

@Composable
fun ProxyGeoLockAndJa4Card(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    advState: PrivacyAdvancedUiState,
    callbacks: PrivacyAdvancedCallbacks,
    tagPrefix: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}proxy_geolock_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Per-Container Proxy • Exit Geo-Lock • JA4 Self-Test",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Route this container via Direct, HTTP, or SOCKS5 proxy, auto-align timezone/GPS/carrier to exit IP, and inspect live JA4/TLS & WebRTC posture.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Protocol chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProxyProtocol.entries.forEach { proto ->
                    FilterChip(
                        selected = profile.proxyProtocol == proto,
                        onClick = { onProfileUpdated(profile.copy(proxyProtocolName = proto.name)) },
                        label = { Text(proto.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            if (profile.proxyProtocol != ProxyProtocol.NONE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profile.proxyHost,
                        onValueChange = { onProfileUpdated(profile.copy(proxyHost = it)) },
                        label = { Text("Proxy Host / IP") },
                        singleLine = true,
                        modifier = Modifier.weight(0.68f)
                    )
                    OutlinedTextField(
                        value = profile.proxyPort.toString(),
                        onValueChange = { p -> onProfileUpdated(profile.copy(proxyPort = p.toIntOrNull() ?: 8080)) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.32f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profile.proxyUsername,
                        onValueChange = { onProfileUpdated(profile.copy(proxyUsername = it)) },
                        label = { Text("Proxy Username (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = profile.proxyPassword,
                        onValueChange = { onProfileUpdated(profile.copy(proxyPassword = it)) },
                        label = { Text("Proxy Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }

            // 1-Click Geo-Lock + Live JA4/WebRTC Self-Test
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { callbacks.onRunProxyGeoLock(profile, onProfileUpdated) },
                    enabled = !advState.isGeoLockRunning,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}proxy_geo_lock_button")
                ) {
                    if (advState.isGeoLockRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("Geo-Lock Exit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = { callbacks.onRunJa4SelfTest(profile) },
                    enabled = !advState.isJa4TestRunning,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}ja4_self_test_button")
                ) {
                    if (advState.isJa4TestRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("JA4 Self-Test", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (advState.geoLockStatusMessage.isNotBlank()) {
                Text(
                    text = advState.geoLockStatusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (profile.lastProxyExitSummary.isNotBlank()) {
                Text(
                    text = "Last Exit: ${profile.lastProxyExitSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            advState.ja4SelfTestReport?.let { rep ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "JA4 / TLS / WebRTC Self-Test Report",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Exit IP: ${rep.exitIp} (${rep.tlsVersion} / ${rep.httpVersion})", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        Text("JA4: ${rep.ja4Hash}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        Text("JA3: ${rep.ja3Hash}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        Text("Akamai H2: ${rep.akamaiHttp2Hash}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        Text("WebRTC: ${rep.webrtcLeakRisk}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            if (advState.ja4ErrorMessage.isNotBlank()) {
                Text(
                    text = "JA4 probe error: ${advState.ja4ErrorMessage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun VirtualGeolocationCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Virtual Geolocation Spoofer (Movement Jitter)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            AdvToggleRow(
                title = "Spoof navigator.geolocation Coordinates",
                subtitle = "Pins GPS coords to ${profile.geoCityLabel} (${String.format(Locale.US, "%.4f, %.4f", profile.geoLatitude, profile.geoLongitude)})",
                checked = profile.geoSpoofEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(geoSpoofEnabled = it)) }
            )
            AdvToggleRow(
                title = "Pedestrian Micro-Drift (±8m)",
                subtitle = "Prevents frozen-coordinate detection across repeated watchPosition() polls",
                checked = profile.geoDriftEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(geoDriftEnabled = it)) }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PrivacyOpSecEngine.cityPresets.forEach { city ->
                    FilterChip(
                        selected = profile.geoCityLabel == city.label,
                        onClick = {
                            onProfileUpdated(
                                profile.copy(
                                    geoSpoofEnabled = true,
                                    geoLatitude = city.latitude,
                                    geoLongitude = city.longitude,
                                    geoCityLabel = city.label,
                                    timezoneId = city.timezoneId,
                                    localeTag = city.localeTag
                                )
                            )
                        },
                        label = { Text(city.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SurfaceAndTrackerDefenseCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Deep Surface Hardening & Tracker Defenses",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            AdvToggleRow(
                title = "URL Tracker Parameter Stripping",
                subtitle = "Strips fbclid, gclid, utm_*, igshid, msclkid on navigation & requests",
                checked = profile.stripTrackingParamsEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(stripTrackingParamsEnabled = it)) }
            )
            AdvToggleRow(
                title = "Cross-Site Referer Origin Trimming",
                subtitle = "Truncates cross-origin Referer headers to scheme://origin/",
                checked = profile.trimCrossSiteRefererEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(trimCrossSiteRefererEnabled = it)) }
            )
            AdvToggleRow(
                title = "Bounce-Tracker Redirect Defense",
                subtitle = "Detects and alerts on cross-origin tracking redirect chains",
                checked = profile.bounceTrackerDefenseEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(bounceTrackerDefenseEnabled = it)) }
            )
            AdvToggleRow(
                title = "Device-Coherent enumerateDevices() & Chamera Sync",
                subtitle = "Aligns MediaDeviceInfo labels/IDs with active phone model & Chamera",
                checked = profile.deviceCoherentMediaLabelsEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(deviceCoherentMediaLabelsEnabled = it)) }
            )
            AdvToggleRow(
                title = "OS-Matched speechSynthesis.getVoices()",
                subtitle = "Prevents voice-list fingerprinting leaks across Android / iOS / Linux personas",
                checked = profile.speechVoicesAlignEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(speechVoicesAlignEnabled = it)) }
            )
            AdvToggleRow(
                title = "CSS Media Query Hardening",
                subtitle = "Locks pointer:coarse, hover:none, dynamic-range & reduced-motion to persona",
                checked = profile.cssMediaHardenEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(cssMediaHardenEnabled = it)) }
            )
            AdvToggleRow(
                title = "Clipboard Silent-Read Guard",
                subtitle = "Blocks background navigator.clipboard.readText() without user gesture",
                checked = profile.clipboardGuardEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(clipboardGuardEnabled = it)) }
            )
            AdvToggleRow(
                title = "Hidden Off-Screen Autofill Trap Guard",
                subtitle = "Flags hidden email/password/card inputs harvesting credential autofill",
                checked = profile.autofillGuardEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(autofillGuardEnabled = it)) }
            )
            AdvToggleRow(
                title = "Canvas/WebGL Differential Repeat-Read Audit",
                subtitle = "Detects consistent-draw vs random-noise anti-spoof canary scripts",
                checked = profile.canvasDifferentialAuditEnabled,
                onCheckedChange = { onProfileUpdated(profile.copy(canvasDifferentialAuditEnabled = it)) }
            )
        }
    }
}

@Composable
fun PerDomainShieldOverridesCard(
    rules: List<DomainShieldRuleEntity>,
    onAddRule: (String, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onRemoveRule: (Int) -> Unit,
    tagPrefix: String
) {
    var domainDraft by remember { mutableStateOf("") }
    var relaxCanvas by remember { mutableStateOf(true) }
    var relaxFonts by remember { mutableStateOf(false) }
    var relaxTiming by remember { mutableStateOf(false) }
    var relaxClipboard by remember { mutableStateOf(false) }
    var relaxWebRtc by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}domain_shield_overrides_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Per-Domain Shield Overrides (${rules.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Selectively relax individual shields on trusted sites without weakening global stealth.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = domainDraft,
                    onValueChange = { domainDraft = it },
                    label = { Text("Domain (e.g. figma.com)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        if (domainDraft.isNotBlank()) {
                            onAddRule(domainDraft, relaxCanvas, relaxFonts, relaxTiming, relaxClipboard, relaxWebRtc)
                            domainDraft = ""
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}add_domain_shield_button")
                ) {
                    Text("Add")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = relaxCanvas, onClick = { relaxCanvas = !relaxCanvas }, label = { Text("Canvas/GL") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = relaxFonts, onClick = { relaxFonts = !relaxFonts }, label = { Text("Fonts") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = relaxTiming, onClick = { relaxTiming = !relaxTiming }, label = { Text("Timing") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = relaxClipboard, onClick = { relaxClipboard = !relaxClipboard }, label = { Text("Clipboard") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = relaxWebRtc, onClick = { relaxWebRtc = !relaxWebRtc }, label = { Text("WebRTC") }, modifier = Modifier.heightIn(min = 48.dp))
            }

            rules.forEach { rule ->
                val tags = buildList {
                    if (rule.relaxCanvasWebgl) add("Canvas")
                    if (rule.relaxFonts) add("Fonts")
                    if (rule.relaxTiming) add("Timing")
                    if (rule.relaxClipboard) add("Clipboard")
                    if (rule.relaxWebRtc) add("WebRTC")
                }.joinToString(", ").ifBlank { "No relaxations" }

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
                            Text(rule.domainPattern, style = MaterialTheme.typography.labelMedium, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            Text("Relaxed: $tags", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { onRemoveRule(rule.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove shield rule for ${rule.domainPattern}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EncryptedBundleDialog(
    activeProfileName: String,
    statusMessage: String,
    onExportClick: (String) -> Unit,
    onImportClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    androidx.activity.compose.BackHandler { onDismiss() }
    var passphrase by remember { mutableStateOf("") }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.68f))
                .clickable(onClick = onDismiss)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 460.dp)
                .testTag("encrypted_bundle_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Encrypted .chameleon Vault",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Export or import '$activeProfileName' + Per-Domain Shield rules using local AES-256-GCM + PBKDF2-HMAC-SHA256 encryption. Zero cloud sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Local Bundle Passphrase (min 4 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bundle_passphrase_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onExportClick(passphrase) },
                        enabled = passphrase.trim().length >= 4,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bundle_export_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onImportClick(passphrase) },
                        enabled = passphrase.trim().isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bundle_import_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import", maxLines = 1)
                    }
                }
                if (statusMessage.isNotBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bundle_close_button")
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
