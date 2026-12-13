package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.MonoFontFamily

/**
 * Full-featured, mobile-friendly Privacy / Antidetect Submenu overlay.
 * Includes one-click Mobile Device Presets (18 NA models), one-click Telecom Carrier Presets
 * (12 CA/US/UK operators), optional fingerprint rotation, synthetic IMEI/Serial/Android ID/
 * Ad ID/Wi-Fi MAC/BT MAC/Widevine/IMSI/ICCID generation, Silicon Hardware Clades,
 * Biomechanical Kinematics, Living Profile Evolution, Split-Stack Radio, Side-Channel Shield,
 * and Zero-Knowledge Seed Vault — apply on the fly OR launch in a new isolated Gecko tab.
 */
@Composable
fun PrivacyAntidetectSubmenuOverlay(
    activeProfile: ContainerProfile,
    profiles: List<ContainerProfile>,
    creepMeterScore: Int,
    creepMeterCategories: List<String>,
    activeTabUrl: String,
    advState: PrivacyAdvancedUiState,
    advCallbacks: PrivacyAdvancedCallbacks,
    onSwitchContainer: (ContainerProfile) -> Unit,
    onApplyLive: (ContainerProfile, Boolean) -> Unit,
    onLaunchInNewIsolatedTab: (ContainerProfile, Boolean) -> Unit,
    onOpenFullWorkbench: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var draft by remember(activeProfile.id) { mutableStateOf(activeProfile) }
    var vaultPassphrase by remember { mutableStateOf("") }
    var openCurrentUrlInIsolatedTab by remember(activeTabUrl) {
        mutableStateOf(activeTabUrl.isNotBlank() && activeTabUrl != "about:newtab")
    }
    var reloadOnLiveApply by remember { mutableStateOf(false) }
    var submenuCategory by remember { mutableStateOf("ALL") }

    val coherence = remember(draft) { FingerprintCoherenceValidator.validate(draft) }
    val isCoherent = coherence.score >= 85
    val coherenceColor = if (isCoherent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Backdrop scrim as a sibling so TalkBack & semantics never merge sheet controls into the scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onDismiss)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.92f)
                .testTag("privacy_antidetect_submenu"),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Privacy & Antidetect Submenu",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${draft.deviceBrand} ${draft.deviceModelCode} • ${draft.carrierName} (${draft.carrierPlmn})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenFullWorkbench()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Full Panel")
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_privacy_submenu_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Privacy Submenu")
                    }
                }

                // Category Filter Bar ("ALL" selected by default so all items mount for direct scroll access)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All Controls",
                        "ADVISOR" to "Advisor & OpSec",
                        "DEVICE_SIM" to "Device & SIM",
                        "COOKIE_LAB" to "Cookie Lab",
                        "HARDWARE" to "Hardware & Deception",
                        "NETWORK" to "Network & Vault"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = submenuCategory == key,
                            onClick = { submenuCategory = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("privacy_cat_${key.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Scrollable Controls Body
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("privacy_submenu_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    // 1. Pre-Flight Coherence + Live Creep Meter Snapshot
                    if (submenuCategory == "ALL" || submenuCategory == "ADVISOR") {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, coherenceColor.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pre-Flight Coherence: ${coherence.score}/100",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = coherenceColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = coherence.statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { draft = FingerprintCoherenceValidator.autoAlign(draft) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("submenu_auto_heal_button")
                                    ) {
                                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Auto-Heal")
                                    }
                                }
                                if (coherence.issues.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    coherence.issues.take(3).forEach { issue ->
                                        Text(
                                            text = "• [${issue.severity}] ${issue.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val creepColor = when {
                                        creepMeterScore >= 60 -> MaterialTheme.colorScheme.error
                                        creepMeterScore >= 25 -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    Text(
                                        text = "Live Creep Meter: $creepMeterScore/100" +
                                            if (creepMeterCategories.isNotEmpty()) " (${creepMeterCategories.take(3).joinToString(", ")})" else " (Quiet)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = creepColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("HUD", style = MaterialTheme.typography.labelSmall)
                                        Spacer(Modifier.width(4.dp))
                                        Switch(
                                            checked = draft.creepMeterHudEnabled,
                                            onCheckedChange = { draft = draft.copy(creepMeterHudEnabled = it) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1b. 1-Tap Burner Tab, Panic Shred & Encrypted .chameleon Vault Quick Actions
                    item(key = "submenu_opsec_actions") {
                        OpSecQuickActionBar(
                            onOpenBurnerTab = advCallbacks.onOpenBurnerTab,
                            onPanicShred = advCallbacks.onPanicShred,
                            onOpenBundleDialog = advCallbacks.onOpenBundleDialog,
                            tagPrefix = "submenu_"
                        )
                    }

                    // 1c. In dedicated ADVISOR filter, pin Fingerprint Uniqueness & Vulnerability Advisor right at the top
                    if (submenuCategory == "ADVISOR") {
                        item(key = "submenu_fingerprint_advisor") {
                            FingerprintPrivacyAdvisorCard(
                                profile = draft,
                                browserSettings = advState.browserSettings,
                                webRtcReport = advState.webRtcLeakReport,
                                tripwireEvents = advState.tripwireEvents,
                                liveDomSnapshot = advState.liveDomFingerprintSnapshot,
                                onApplyQuickFix = { fixId ->
                                    advCallbacks.onApplyPrivacyQuickFix(fixId, draft) { updated -> draft = updated }
                                },
                                onHardenAll = {
                                    advCallbacks.onHardenAllPrivacy(draft) { updated -> draft = updated }
                                },
                                onRunLiveDomProbe = advCallbacks.onRunLiveDomProbe,
                                onOpenMiraketNetwork = advCallbacks.onOpenMiraketNetwork,
                                tagPrefix = "submenu_"
                            )
                        }
                    }
                    }

                    // 2. One-Click Mobile Device Presets (18 NA Models) + Telecom Carrier Presets (12 CA/US/UK) + Optional Rotation + Synthetic IDs
                    if (submenuCategory == "ALL" || submenuCategory == "DEVICE_SIM") {
                    mobileDeviceAndCarrierPresetItems(
                        profile = draft,
                        onProfileUpdated = { draft = it },
                        testTagPrefix = "submenu"
                    )
                    }

                    // 2a. Fingerprint Uniqueness, Session Vulnerability & Privacy Improvement Advisor (in ALL Controls view)
                    if (submenuCategory == "ALL") {
                        item(key = "submenu_fingerprint_advisor") {
                            FingerprintPrivacyAdvisorCard(
                                profile = draft,
                                browserSettings = advState.browserSettings,
                                webRtcReport = advState.webRtcLeakReport,
                                tripwireEvents = advState.tripwireEvents,
                                liveDomSnapshot = advState.liveDomFingerprintSnapshot,
                                onApplyQuickFix = { fixId ->
                                    advCallbacks.onApplyPrivacyQuickFix(fixId, draft) { updated -> draft = updated }
                                },
                                onHardenAll = {
                                    advCallbacks.onHardenAllPrivacy(draft) { updated -> draft = updated }
                                },
                                onRunLiveDomProbe = advCallbacks.onRunLiveDomProbe,
                                onOpenMiraketNetwork = advCallbacks.onOpenMiraketNetwork,
                                tagPrefix = "submenu_"
                            )
                        }
                    }

                    // 2b. Dedicated Cookie Lab Submenu Section (CookieBot moved here + Cookie Import/Export + TXT/Java->Netscape + Vault File Loader)
                    if (submenuCategory == "ALL" || submenuCategory == "COOKIE_LAB") {
                        item(key = "submenu_cookie_lab_launcher") {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                                            text = "Cookie Lab (Import/Export • Netscape • Vault Files)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "TXT & Java -> Netscape formatters, live cookie import/export, and bookmark/login/account file loader.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = advCallbacks.onOpenCookieLabSubmenu,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("open_cookie_lab_submenu_button")
                                    ) {
                                        Text("Open Lab")
                                    }
                                }
                            }
                        }

                        item(key = "submenu_cookiebot_card") {
                            CookieBotSessionWarmupCard(
                                profile = draft,
                                totalHistoryCount = advState.browsingHistoryCount,
                                onProfileUpdated = { draft = it },
                                onToggleCookieBot = advCallbacks.onToggleCookieBot,
                                onRunCookieBotWarmup = advCallbacks.onRunCookieBotWarmup,
                                onOpenHistory = advCallbacks.onOpenHistory,
                                tagPrefix = "submenu_"
                            )
                        }

                        if (submenuCategory == "COOKIE_LAB") {
                            item(key = "submenu_cookie_lab_inline_tools") {
                                CookieLabInteractiveToolsCard(
                                    activeTabUrl = activeTabUrl,
                                    exportedCookiesText = advState.exportedCookiesText,
                                    parsedBundle = advState.parsedCookieVaultBundle,
                                    stagedAccounts = advState.stagedSessionAccounts,
                                    onImportCookiesRaw = advCallbacks.onImportCookiesFromLab,
                                    onRequestLiveExport = advCallbacks.onRequestLiveCookiesExport,
                                    onUploadSessionVaultFile = advCallbacks.onUploadCookieVaultFile,
                                    onApplyParsedVaultBundle = advCallbacks.onApplyParsedVaultBundle,
                                    tagPrefix = "inline_"
                                )
                            }
                        }
                    }

                    if (submenuCategory == "ALL" || submenuCategory == "HARDWARE") {
                    // 2c. Experimental Layered Polymorphic Deception Engine (Off by Default)
                    item(key = "submenu_deception_card") {
                        DeceptionSettingsCard(
                            profile = draft,
                            activeSiteUrl = activeTabUrl,
                            overrides = advState.siteDeceptionOverrides,
                            auditEvents = advState.deceptionAuditLog,
                            labBreakageCount = advState.labBreakageCount,
                            onProfileUpdated = { draft = it },
                            onToggleExperimentalDeception = advCallbacks.onTogglePolymorphicDeception,
                            onSelectDeceptionLevel = advCallbacks.onSelectDeceptionLevel,
                            onUpsertSiteOverride = advCallbacks.onUpsertSiteDeceptionOverride,
                            onRemoveSiteOverride = advCallbacks.onRemoveSiteDeceptionOverride,
                            onClearAuditLog = advCallbacks.onClearDeceptionAuditLog,
                            tagPrefix = "submenu_"
                        )
                    }

                    // 3. Quick Existing Container Switcher
                    item {
                        Text("Switch Existing Container", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            profiles.forEach { prof ->
                                val c = Color(prof.badgeColorHex)
                                FilterChip(
                                    selected = prof.id == activeProfile.id,
                                    onClick = { onSwitchContainer(prof) },
                                    label = { Text(prof.name, maxLines = 1) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    // 4. Silicon-Coherent Hardware Clade Lockstep
                    item {
                        Text("Silicon Hardware Clade (WebGL + WebGPU + MediaCaps)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Locks GPU bytecode limits, DPR (${draft.devicePixelRatio}x), ${draft.colorGamut.uppercase()} gamut, ${draft.hardwareConcurrency}c/${draft.deviceMemoryGb}GB in unison.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HardwareClade.entries.forEach { clade ->
                                FilterChip(
                                    selected = draft.hardwareClade == clade,
                                    onClick = { draft = draft.withHardwareClade(clade) },
                                    label = { Text(clade.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("submenu_clade_${clade.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "GPU: ${draft.webglVendor} / ${draft.webglRenderer} • WebGPU: ${draft.webgpuArch} (${draft.webgpuMaxTex2d}px)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // 5. Biomechanical Touch & Coupled IMU Sensor Physics
                    item {
                        Text("Biomechanical Touch & Coupled IMU Physics", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        SubmenuToggleRow(
                            title = "Touch-Ellipse Kinematics Resampling",
                            subtitle = "Normalizes touch radiusX/radiusY & pressure curves to human averages",
                            checked = draft.touchKinematicsEnabled,
                            onCheckedChange = { draft = draft.copy(touchKinematicsEnabled = it) }
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ImuPhysicsMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.imuPhysicsMode == mode,
                                    onClick = { draft = draft.copy(imuPhysicsModeName = mode.name) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Text(
                            text = draft.imuPhysicsMode.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 6. Temporal "Living Profile" Evolution (Anti-Stasis)
                    item {
                        Text("Living Profile Evolution (Anti-Stasis Engine)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        SubmenuToggleRow(
                            title = "Dynamic Battery & Storage Aging (${draft.profileAgeDays}d old)",
                            subtitle = "Drains battery naturally over session & models aged storage quota",
                            checked = draft.livingProfileEnabled,
                            onCheckedChange = { draft = draft.copy(livingProfileEnabled = it) }
                        )
                        SubmenuToggleRow(
                            title = "Circadian Color-Scheme Sync",
                            subtitle = "Aligns prefers-color-scheme with persona local time",
                            checked = draft.circadianColorSchemeEnabled,
                            onCheckedChange = { draft = draft.copy(circadianColorSchemeEnabled = it) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Battery ${draft.batteryLevelPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(86.dp)
                            )
                            Slider(
                                value = draft.batteryLevelPercent.toFloat(),
                                onValueChange = { draft = draft.copy(batteryLevelPercent = it.toInt()) },
                                valueRange = 12f..99f,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = draft.batteryCharging,
                                onClick = { draft = draft.copy(batteryCharging = !draft.batteryCharging) },
                                label = { Text(if (draft.batteryCharging) "Charging" else "Drain") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    }

                    if (submenuCategory == "ALL" || submenuCategory == "NETWORK") {
                    // 7. Split-Stack Network Radio & WebRTC Lock
                    item {
                        Text("Split-Stack Radio & WebRTC Alignment", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NetworkRadioPreset.entries.forEach { radio ->
                                FilterChip(
                                    selected = draft.networkRadioPreset == radio,
                                    onClick = { draft = draft.copy(networkRadioPresetName = radio.name) },
                                    label = { Text(radio.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Text(
                            text = "${draft.networkRadioPreset.tlsProfileLabel} • RTT ${draft.networkRadioPreset.rttMs}ms • ${draft.networkRadioPreset.downlinkMbps} Mbps",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WebRtcPolicy.entries.forEach { pol ->
                                FilterChip(
                                    selected = draft.webrtcPolicy == pol,
                                    onClick = { draft = draft.copy(webrtcPolicyName = pol.name) },
                                    label = { Text(pol.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    // 8. Side-Channel Timing Governor & Hermetic Font Shield
                    item {
                        Text("Side-Channel Timing & Hermetic Font Shield", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        SubmenuToggleRow(
                            title = "Big.LITTLE Timing Governor (${draft.timingJitterUs}µs)",
                            subtitle = "Quantizes performance.now() to mask CPU/GPU micro-timing probes",
                            checked = draft.timingGovernorEnabled,
                            onCheckedChange = { draft = draft.copy(timingGovernorEnabled = it) }
                        )
                        SubmenuToggleRow(
                            title = "Hermetic Font Metrics Virtualization",
                            subtitle = "Normalizes Canvas2D.measureText() widths to target OS font stack",
                            checked = draft.hermeticFontMetricsEnabled,
                            onCheckedChange = { draft = draft.copy(hermeticFontMetricsEnabled = it) }
                        )
                    }

                    // 9. Zero-Knowledge Deterministic Seed Vault
                    item {
                        Text("Zero-Knowledge Deterministic Seed Vault", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Active Seed Tag: ${draft.vaultSeedFingerprint} (Canvas #${draft.canvasNoiseSeed} / Audio #${draft.audioNoiseSeed})",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = vaultPassphrase,
                                onValueChange = { vaultPassphrase = it },
                                label = { Text("Local Passphrase / Seed") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    if (vaultPassphrase.isNotBlank()) {
                                        draft = draft.withDerivedVaultSeed(vaultPassphrase)
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("submenu_derive_seed_button")
                            ) {
                                Text("Derive")
                            }
                        }
                    }

                    // 10. Per-Container Proxy, Exit Geo-Lock, JA4 Self-Test, Virtual GPS, Surface/Tracker Defenses & Per-Domain Shield Overrides
                    privacyAdvancedSectionItems(
                        profile = draft,
                        onProfileUpdated = { draft = it },
                        advState = advState,
                        callbacks = advCallbacks,
                        tagPrefix = ""
                    )

                    // Launch behavior options
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = reloadOnLiveApply,
                                onClick = { reloadOnLiveApply = !reloadOnLiveApply },
                                label = { Text("Reload on Live Apply") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = openCurrentUrlInIsolatedTab,
                                onClick = { openCurrentUrlInIsolatedTab = !openCurrentUrlInIsolatedTab },
                                label = { Text("Carry Current URL to New Tab") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Pinned Dual-Action Footer: Apply Live vs New Isolated Tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onApplyLive(draft, reloadOnLiveApply) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("submenu_apply_live_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Live", maxLines = 1)
                    }

                    Button(
                        onClick = { onLaunchInNewIsolatedTab(draft, openCurrentUrlInIsolatedTab) },
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 50.dp)
                            .testTag("submenu_new_isolated_tab_button")
                    ) {
                        Icon(Icons.Default.Tab, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Isolated Tab", maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Adds the 3 modular preset & synthetic identity cards (Mobile Device Presets,
 * Telecom Carrier Presets, and Generated Hardware & SIM Identity Readout) as individual
 * LazyColumn items for optimal Compose recycling and scroll-to-node navigation.
 */
fun androidx.compose.foundation.lazy.LazyListScope.mobileDeviceAndCarrierPresetItems(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    testTagPrefix: String
) {
    item(key = "${testTagPrefix}_device_presets_card") {
        MobileDevicePresetCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated,
            testTagPrefix = testTagPrefix
        )
    }
    item(key = "${testTagPrefix}_carrier_presets_card") {
        TelecomCarrierPresetCard(
            profile = profile,
            onProfileUpdated = onProfileUpdated,
            testTagPrefix = testTagPrefix
        )
    }
    item(key = "${testTagPrefix}_synthetic_identity_card") {
        SyntheticIdentityReadoutCard(
            profile = profile,
            testTagPrefix = testTagPrefix
        )
    }
}

@Composable
fun MobileDevicePresetCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    testTagPrefix: String
) {
    var selectedBrand by remember(profile.mobileDevicePresetName) {
        mutableStateOf(profile.mobileDevicePreset.brand)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "One-Click Mobile Device Preset (18 NA Models)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Generates Luhn IMEI (TAC), Serial, Android ID, Ad ID, Wi-Fi & BT MAC, and Widevine ID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        onProfileUpdated(
                            profile.rotateSyntheticIdentity(rotateFingerprint = profile.autoRotateFingerprintOnPreset)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_rotate_ids_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rotate IDs")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto-rotate Canvas/Audio/Living fingerprint on preset tap",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = profile.autoRotateFingerprintOnPreset,
                    onCheckedChange = {
                        onProfileUpdated(profile.copy(autoRotateFingerprintOnPreset = it))
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_rotate_fingerprint_toggle")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MobileDevicePreset.brands.forEach { brand ->
                    FilterChip(
                        selected = selectedBrand == brand,
                        onClick = { selectedBrand = brand },
                        label = { Text(brand) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_brand_${brand.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MobileDevicePreset.byBrand(selectedBrand).forEach { preset ->
                    val isSelected = profile.mobileDevicePreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onProfileUpdated(
                                profile.withMobileDevicePreset(
                                    preset = preset,
                                    rotateFingerprint = profile.autoRotateFingerprintOnPreset
                                )
                            )
                        },
                        label = { Text("${preset.displayName} (${preset.modelCode})") },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_device_${preset.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun TelecomCarrierPresetCard(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    testTagPrefix: String
) {
    var selectedCountry by remember(profile.telecomCarrierPresetName) {
        mutableStateOf(profile.telecomCarrierPreset.countryName)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier.testTag("${testTagPrefix}_carrier_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "One-Click Telecom Carrier Preset (12 CA / US / UK)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Aligns MCC/MNC/PLMN, TADIG, APN, 15-digit IMSI, Luhn ICCID, Timezone & Locale",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelecomCarrierPreset.countries.forEach { country ->
                    FilterChip(
                        selected = selectedCountry == country,
                        onClick = { selectedCountry = country },
                        label = { Text(country) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_country_${country.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelecomCarrierPreset.byCountry(selectedCountry).forEach { carrier ->
                    val isSelected = profile.telecomCarrierPreset == carrier
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onProfileUpdated(
                                profile.withTelecomCarrierPreset(
                                    carrier = carrier,
                                    rotateFingerprint = profile.autoRotateFingerprintOnPreset
                                )
                            )
                        },
                        label = { Text("${carrier.displayName} (${carrier.plmnId})") },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.SimCard, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_carrier_${carrier.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun SyntheticIdentityReadoutCard(
    profile: ContainerProfile,
    testTagPrefix: String
) {
    val imeiOk = MobileIdentityGenerator.verifyLuhn(profile.deviceImei)
    val iccidOk = MobileIdentityGenerator.verifyLuhn(profile.carrierIccid)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_synthetic_identity_card")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Generated Synthetic Device & SIM Persona",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            IdentityLine("Device", "${profile.deviceBrand} ${profile.mobileDevicePreset.displayName} (${profile.deviceModelCode}) • TAC ${profile.deviceTac}")
            IdentityLine("IMEI ${if (imeiOk) "[Luhn ✓]" else "[!]"}", profile.deviceImei)
            IdentityLine("Serial", profile.deviceSerial)
            IdentityLine("Android ID", profile.androidId)
            IdentityLine("Ad ID", profile.advertisingId)
            IdentityLine("Wi-Fi MAC", profile.wifiMacAddress)
            IdentityLine("BT MAC", profile.bluetoothMacAddress)
            IdentityLine("Widevine (${profile.widevineLevel})", profile.widevineId)
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 3.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            )
            IdentityLine("Carrier", "${profile.carrierName} • MCC ${profile.carrierMcc} / MNC ${profile.carrierMnc} • PLMN ${profile.carrierPlmn} • TADIG ${profile.carrierTadig}")
            IdentityLine("IMSI (15d)", profile.carrierImsi)
            IdentityLine("ICCID ${if (iccidOk) "[Luhn ✓]" else "[!]"}", profile.carrierIccid)
            IdentityLine("APN / Geo", "${profile.carrierApn} • ISO ${profile.carrierCountryIso.uppercase()} • ${profile.timezoneId} (${profile.localeTag})")
        }
    }
}

@Composable
fun MobileDeviceAndCarrierPresetSection(
    profile: ContainerProfile,
    onProfileUpdated: (ContainerProfile) -> Unit,
    testTagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MobileDevicePresetCard(profile, onProfileUpdated, testTagPrefix)
        TelecomCarrierPresetCard(profile, onProfileUpdated, testTagPrefix)
        SyntheticIdentityReadoutCard(profile, testTagPrefix)
    }
}

@Composable
private fun IdentityLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(102.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = MonoFontFamily,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SubmenuToggleRow(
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
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Compact floating Live Creep Meter HUD showing real-time adversarial fingerprinting
 * intensity (0–100) and probed API categories in the top-right corner of the viewport.
 */
@Composable
fun LiveCreepMeterHud(
    creepScore: Int,
    categories: List<String>,
    tripwireCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        creepScore >= 60 -> MaterialTheme.colorScheme.error
        creepScore >= 25 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .heightIn(min = 36.dp)
            .testTag("live_creep_meter_hud")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = if (tripwireCount == 0) "CREEP 0" else "CREEP $creepScore (${categories.size} API)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
