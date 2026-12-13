package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.MonoFontFamily

@Composable
fun ProfilesAntidetectPanel(
    profiles: List<ContainerProfile>,
    activeProfile: ContainerProfile,
    tripwireEvents: List<FingerprinterTripwireEvent>,
    creepMeterScore: Int,
    creepMeterCategories: List<String>,
    advState: PrivacyAdvancedUiState,
    advCallbacks: PrivacyAdvancedCallbacks,
    onSwitchProfile: (ContainerProfile) -> Unit,
    onSaveProfile: (ContainerProfile) -> Unit,
    onLaunchInNewIsolatedTab: (ContainerProfile) -> Unit,
    onOpenPrivacySubmenu: () -> Unit,
    onCreateProfile: (String, UserAgentPreset) -> Unit,
    onAutoAlign: () -> Unit,
    onClearTripwires: () -> Unit
) {
    // 0=Clade & Identity, 1=Kinematics & Living, 2=Radio, Proxy & Timing, 3=Creep Ledger
    var subTab by remember { mutableIntStateOf(0) }
    var draft by remember(activeProfile.id, activeProfile.hardwareCladeName, activeProfile.webrtcPolicyName) {
        mutableStateOf(activeProfile)
    }
    var newContainerName by remember { mutableStateOf("") }
    var showCreateRow by remember { mutableStateOf(false) }
    var vaultPassphrase by remember { mutableStateOf("") }

    val coherence = remember(draft) { FingerprintCoherenceValidator.validate(draft) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profiles_antidetect_panel")
    ) {
        // Sub-tab Pills + Quick Submenu button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = { Text("Clade & Identity (${coherence.score}%)") },
                modifier = Modifier.testTag("profile_subtab_identity")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = { Text("Kinematics & Living") },
                modifier = Modifier.testTag("profile_subtab_kinematics")
            )
            FilterChip(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                label = { Text("Radio, Proxy & Timing") },
                modifier = Modifier.testTag("profile_subtab_network")
            )
            FilterChip(
                selected = subTab == 3,
                onClick = { subTab = 3 },
                label = { Text("Creep Ledger (${tripwireEvents.size})") },
                modifier = Modifier.testTag("profile_subtab_tripwires")
            )
            FilterChip(
                selected = subTab == 4,
                onClick = { subTab = 4 },
                label = {
                    Text(
                        if (draft.polymorphicDeceptionEnabled) "Deception (${draft.deceptionLevel.label})"
                        else "Deception (Exp)"
                    )
                },
                modifier = Modifier.testTag("profile_subtab_deception")
            )
            FilterChip(
                selected = subTab == 5,
                onClick = { subTab = 5 },
                label = { Text("Uniqueness & Privacy") },
                modifier = Modifier.testTag("profile_subtab_uniqueness")
            )
            AssistChip(
                onClick = onOpenPrivacySubmenu,
                label = { Text("Quick Submenu") },
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("open_submenu_from_panel_chip")
            )
        }

        when (subTab) {
            0 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                // Container Selector Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Container Context", style = MaterialTheme.typography.titleSmall)
                        TextButton(
                            onClick = { showCreateRow = !showCreateRow },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Container")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        profiles.forEach { prof ->
                            val selected = prof.id == activeProfile.id
                            val c = Color(prof.badgeColorHex)
                            FilterChip(
                                selected = selected,
                                onClick = { onSwitchProfile(prof) },
                                label = { Text(prof.name) },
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

                    if (showCreateRow) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newContainerName,
                                onValueChange = { newContainerName = it },
                                label = { Text("Container Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onCreateProfile(newContainerName, UserAgentPreset.ANDROID_GECKO)
                                    newContainerName = ""
                                    showCreateRow = false
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Create")
                            }
                        }
                    }
                }

                // 1-Tap Burner Tab, Panic Shred & Encrypted .chameleon Vault Quick Actions
                item(key = "panel_opsec_actions") {
                    OpSecQuickActionBar(
                        onOpenBurnerTab = advCallbacks.onOpenBurnerTab,
                        onPanicShred = advCallbacks.onPanicShred,
                        onOpenBundleDialog = advCallbacks.onOpenBundleDialog,
                        tagPrefix = "panel_"
                    )
                }

                // Pre-Flight Cross-Layer Coherence Validator Card
                item {
                    val isGood = coherence.score >= 85
                    val badgeColor = if (isGood) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Fingerprint Coherence Score: ${coherence.score}/100",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = coherence.statusLabel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = onAutoAlign,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("auto_align_profile_button")
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Auto-Align")
                                }
                            }
                            coherence.issues.forEach { issue ->
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "• [${issue.severity}] ${issue.title}: ${issue.detail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // One-Click Mobile Device (18 NA Models) & Telecom Carrier (12 CA/US/UK) Presets + Optional Rotation
                item {
                    MobileDeviceAndCarrierPresetSection(
                        profile = draft,
                        onProfileUpdated = { draft = it },
                        testTagPrefix = "panel"
                    )
                }

                // Silicon-Coherent Hardware Clade Emulation Selector
                item {
                    Text("Silicon-Coherent Hardware Clade (WebGL + WebGPU + MediaCaps)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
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
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${draft.hardwareClade.socLabel} • WebGPU ${draft.webgpuArch} (${draft.webgpuMaxTex2d}px) • DPR ${draft.devicePixelRatio}x • Gamut ${draft.colorGamut.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // User-Agent Preset Selector
                item {
                    Text("OS & User-Agent Matrix Preset", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAgentPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = draft.uaPreset == preset,
                                onClick = {
                                    draft = draft.copy(
                                        uaPresetName = preset.name,
                                        platformOverride = preset.platform,
                                        webglVendor = preset.defaultWebglVendor,
                                        webglRenderer = preset.defaultWebglRenderer,
                                        screenResolution = preset.defaultViewport
                                    )
                                },
                                label = { Text(preset.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // WebGL & Platform Overrides
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.platformOverride,
                            onValueChange = { draft = draft.copy(platformOverride = it) },
                            label = { Text("navigator.platform") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.screenResolution,
                            onValueChange = { draft = draft.copy(screenResolution = it) },
                            label = { Text("Screen WxH") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.webglVendor,
                            onValueChange = { draft = draft.copy(webglVendor = it) },
                            label = { Text("WebGL Vendor") },
                            singleLine = true,
                            modifier = Modifier.weight(0.42f)
                        )
                        OutlinedTextField(
                            value = draft.webglRenderer,
                            onValueChange = { draft = draft.copy(webglRenderer = it) },
                            label = { Text("WebGL Renderer") },
                            singleLine = true,
                            modifier = Modifier.weight(0.58f)
                        )
                    }
                }

                // Zero-Knowledge Deterministic Seed Vault + Dual Action Bar
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Zero-Knowledge Seed Vault (${draft.vaultSeedFingerprint})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        draft = draft.copy(
                                            canvasNoiseSeed = (10000..99999).random(),
                                            audioNoiseSeed = (10000..99999).random(),
                                            vaultSeedFingerprint = "zk_rot${(1000..9999).random()}"
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Rotate")
                                }
                            }
                            Text(
                                text = "Canvas #${draft.canvasNoiseSeed} • Audio #${draft.audioNoiseSeed} • ${draft.hardwareConcurrency}c / ${draft.deviceMemoryGb}GB",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = vaultPassphrase,
                                    onValueChange = { vaultPassphrase = it },
                                    label = { Text("Passphrase for Deterministic Seed") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (vaultPassphrase.isNotBlank()) {
                                            draft = draft.withDerivedVaultSeed(vaultPassphrase)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Derive")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSaveProfile(draft) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("apply_profile_changes_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Apply Live", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onLaunchInNewIsolatedTab(draft) },
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("panel_new_isolated_tab_button")
                        ) {
                            Icon(Icons.Default.Tab, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Isolated Tab", maxLines = 1)
                        }
                    }
                }
            }

            // Tab 1: Biomechanical Touch/IMU Kinematics & Living Profile Evolution
            1 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                item {
                    Text("Biomechanical Touch & Coupled IMU Sensor Physics", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    PanelToggleRow(
                        title = "Touch-Ellipse Kinematics Resampling",
                        subtitle = "Resamples Touch radiusX/radiusY & pressure curves to mask personal finger geometry",
                        checked = draft.touchKinematicsEnabled,
                        onCheckedChange = { draft = draft.copy(touchKinematicsEnabled = it) }
                    )
                    Spacer(Modifier.height(6.dp))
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
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Spacer(Modifier.height(4.dp))
                    Text("Temporal \"Living Profile\" Evolution (Anti-Stasis)", style = MaterialTheme.typography.titleSmall)
                    PanelToggleRow(
                        title = "Living Profile Aging & Battery Discharge",
                        subtitle = "Eliminates static 100%-battery / empty-cache bot red flags over session lifetime",
                        checked = draft.livingProfileEnabled,
                        onCheckedChange = { draft = draft.copy(livingProfileEnabled = it) }
                    )
                    PanelToggleRow(
                        title = "Circadian Color-Scheme Sync",
                        subtitle = "Automatically shifts prefers-color-scheme day/night for persona timezone",
                        checked = draft.circadianColorSchemeEnabled,
                        onCheckedChange = { draft = draft.copy(circadianColorSchemeEnabled = it) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Age: ${draft.profileAgeDays}d", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(74.dp))
                        Slider(
                            value = draft.profileAgeDays.toFloat(),
                            onValueChange = { draft = draft.copy(profileAgeDays = it.toInt()) },
                            valueRange = 1f..365f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Battery: ${draft.batteryLevelPercent}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(86.dp))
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

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveProfile(draft) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Apply Live")
                        }
                        FilledTonalButton(
                            onClick = { onLaunchInNewIsolatedTab(draft) },
                            modifier = Modifier.weight(1.1f).heightIn(min = 48.dp)
                        ) {
                            Text("New Isolated Tab")
                        }
                    }
                }
            }

            // Tab 2: Split-Stack Radio, WebRTC, Side-Channel Timing & Proxy
            2 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                item {
                    Text("Split-Stack Radio & Transport Alignment", style = MaterialTheme.typography.titleSmall)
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
                        text = "${draft.networkRadioPreset.tlsProfileLabel} • navigator.connection: ${draft.networkRadioPreset.connectionType} / ${draft.networkRadioPreset.rttMs}ms / ${draft.networkRadioPreset.downlinkMbps}Mbps",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                item {
                    Text("WebRTC IP Leak Lock Policy", style = MaterialTheme.typography.titleSmall)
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

                item {
                    Text("Microarchitectural Side-Channel & Font Shields", style = MaterialTheme.typography.titleSmall)
                    PanelToggleRow(
                        title = "Big.LITTLE Timing Governor (${draft.timingJitterUs}µs)",
                        subtitle = "Quantizes performance.now() to mask CPU/GPU micro-timing probes",
                        checked = draft.timingGovernorEnabled,
                        onCheckedChange = { draft = draft.copy(timingGovernorEnabled = it) }
                    )
                    if (draft.timingGovernorEnabled) {
                        Slider(
                            value = draft.timingJitterUs.toFloat(),
                            onValueChange = { draft = draft.copy(timingJitterUs = it.toInt()) },
                            valueRange = 20f..500f
                        )
                    }
                    PanelToggleRow(
                        title = "Hermetic Font Metrics Virtualization",
                        subtitle = "Normalizes Canvas2D.measureText() widths to target OS font stack",
                        checked = draft.hermeticFontMetricsEnabled,
                        onCheckedChange = { draft = draft.copy(hermeticFontMetricsEnabled = it) }
                    )
                    PanelToggleRow(
                        title = "Sec-CH-UA Client Hints Alignment",
                        subtitle = "Synchronizes HTTP Sec-CH-UA headers with active User-Agent preset",
                        checked = draft.clientHintsAlignEnabled,
                        onCheckedChange = { draft = draft.copy(clientHintsAlignEnabled = it) }
                    )
                    PanelToggleRow(
                        title = "Show Floating Live Creep Meter HUD",
                        subtitle = "Displays real-time site fingerprinting score (0–100) in viewport corner",
                        checked = draft.creepMeterHudEnabled,
                        onCheckedChange = { draft = draft.copy(creepMeterHudEnabled = it) }
                    )
                }

                privacyAdvancedSectionItems(
                    profile = draft,
                    onProfileUpdated = { draft = it },
                    advState = advState,
                    callbacks = advCallbacks,
                    tagPrefix = "panel_"
                )

                item {
                    Button(
                        onClick = { onSaveProfile(draft) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Save Radio, Proxy, Geo & Shield Policy")
                    }
                }
            }

            // Tab 3: Adversarial Self-Audit ("Live Creep Meter") & Tripwire Ledger
            3 -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                val creepColor = when {
                    creepMeterScore >= 60 -> MaterialTheme.colorScheme.error
                    creepMeterScore >= 25 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, creepColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Adversarial Creep Score: $creepMeterScore / 100",
                                style = MaterialTheme.typography.titleSmall,
                                color = creepColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (creepMeterCategories.isEmpty()) "No fingerprinting interrogation detected yet."
                                else "Probed APIs: ${creepMeterCategories.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onClearTripwires, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Clear")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (tripwireEvents.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No fingerprinting reads detected yet. Run the Probe in Test Lab or browse any site.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(tripwireEvents, key = { it.id }) { ev ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "[${ev.category}] ${ev.apiMethod}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = ev.callerOrigin.take(28),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = ev.mitigationApplied,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tab 4: Experimental Polymorphic Deception Engine & CookieBot Warm-Up
            4 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
                    .testTag("panel_deception_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                item(key = "panel_deception_card") {
                    DeceptionSettingsCard(
                        profile = draft,
                        activeSiteUrl = advState.activeSiteUrl,
                        overrides = advState.siteDeceptionOverrides,
                        auditEvents = advState.deceptionAuditLog,
                        labBreakageCount = advState.labBreakageCount,
                        onProfileUpdated = { draft = it },
                        onToggleExperimentalDeception = advCallbacks.onTogglePolymorphicDeception,
                        onSelectDeceptionLevel = advCallbacks.onSelectDeceptionLevel,
                        onUpsertSiteOverride = advCallbacks.onUpsertSiteDeceptionOverride,
                        onRemoveSiteOverride = advCallbacks.onRemoveSiteDeceptionOverride,
                        onClearAuditLog = advCallbacks.onClearDeceptionAuditLog,
                        tagPrefix = "panel_"
                    )
                }
                item(key = "panel_cookiebot_card") {
                    CookieBotSessionWarmupCard(
                        profile = draft,
                        totalHistoryCount = advState.browsingHistoryCount,
                        onProfileUpdated = { draft = it },
                        onToggleCookieBot = advCallbacks.onToggleCookieBot,
                        onRunCookieBotWarmup = advCallbacks.onRunCookieBotWarmup,
                        onOpenHistory = advCallbacks.onOpenHistory,
                        tagPrefix = "panel_"
                    )
                }
                item {
                    Button(
                        onClick = { onSaveProfile(draft) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("panel_save_deception_button")
                    ) {
                        Text("Save Deception Policy & Lab Flags")
                    }
                }
            }

            // Tab 5: Fingerprint Uniqueness, Session Vulnerability & Privacy Improvement Diagnostic
            5 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
                    .testTag("panel_uniqueness_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                item(key = "panel_fingerprint_advisor") {
                    FingerprintPrivacyAdvisorCard(
                        profile = draft,
                        browserSettings = advState.browserSettings,
                        webRtcReport = advState.webRtcLeakReport,
                        tripwireEvents = tripwireEvents,
                        liveDomSnapshot = advState.liveDomFingerprintSnapshot,
                        onApplyQuickFix = { fixId ->
                            advCallbacks.onApplyPrivacyQuickFix(fixId, draft) { updated -> draft = updated }
                        },
                        onHardenAll = {
                            advCallbacks.onHardenAllPrivacy(draft) { updated -> draft = updated }
                        },
                        onRunLiveDomProbe = advCallbacks.onRunLiveDomProbe,
                        onOpenMiraketNetwork = advCallbacks.onOpenMiraketNetwork,
                        tagPrefix = "panel_"
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelToggleRow(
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
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
