package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-featured Mirakest Browser Main Settings screen covering Search Engine presets
 * (Google default, Bing, Brave Search, Yandex, DuckDuckGo), Appearance & Accessibility,
 * Privacy & Tracking Protection, Clear Browsing Data, Site Permissions, Downloads,
 * Autofill, Startup behavior, and About — deliberately omitting Desktop Mode to protect
 * mobile fingerprint privacy.
 */
@Composable
fun BrowserSettingsOverlay(
    settings: BrowserSettingsEntity,
    browsingHistoryCount: Int,
    chameraConfig: com.example.model.ChameraConfig = com.example.model.ChameraConfig(),
    onUpdateSettings: ((BrowserSettingsEntity) -> BrowserSettingsEntity) -> Unit,
    onClearBrowsingData: (Boolean, Boolean, Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPrivacySubmenu: () -> Unit,
    onOpenMiraketNetwork: () -> Unit = {},
    onOpenChameraSubmenu: () -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var clearHistoryChecked by remember { mutableStateOf(true) }
    var clearCookiesChecked by remember { mutableStateOf(true) }
    var clearTelemetryChecked by remember { mutableStateOf(false) }
    var customHomepageDraft by remember(settings.customHomepageUrl) {
        mutableStateOf(settings.customHomepageUrl)
    }
    var selectedCategory by remember { mutableStateOf("ALL") }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("browser_settings_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Settings Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close Settings"
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mirakest Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Search • Appearance • Privacy • Site Permissions • Startup",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenPrivacySubmenu()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_antidetect_button")
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Antidetect")
                }
            }

            // Neat Settings Category Filter Strip ("ALL" default keeps all items mounted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "All Settings",
                    "SEARCH_UI" to "Search & UI",
                    "PRIVACY" to "Privacy & Security",
                    "PERMISSIONS" to "Site Permissions",
                    "DATA" to "Data & Startup"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_cat_${key.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("browser_settings_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                // 0. Quick Submenus Row (Miraket Network + Chamera Virtual Camera side-by-side)
                if (selectedCategory == "ALL" || selectedCategory == "PRIVACY") {
                item(key = "settings_section_miraket_network") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenMiraketNetwork()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp)
                                .testTag("settings_open_miraket_network_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hub,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Miraket Network",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (settings.dnsOverHttpsEnabled) "Proxy • DoH ON" else "Proxy • WebRTC",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenChameraSubmenu()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp)
                                .testTag("settings_open_chamera_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Chamera Cam",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${chameraConfig.lensDisplayLabel()} • Upload",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                }

                // 1. Search Engine Presets (12 Worldwide & Privacy Search Engines)
                if (selectedCategory == "ALL" || selectedCategory == "SEARCH_UI") {
                item(key = "settings_section_search") {
                    SettingsSectionCard(
                        title = "Search Engine (12 Engines)",
                        subtitle = "Active default: ${settings.searchEngine.label} (${settings.searchEngine.hostLabel})",
                        icon = Icons.Default.Search,
                        testTag = "settings_search_section"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchEnginePreset.entries.forEach { preset ->
                                val selected = settings.searchEngine == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateSettings { it.copy(searchEngineName = preset.name) }
                                    },
                                    label = { Text(preset.label) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_search_engine_${preset.name.lowercase()}")
                                )
                            }
                        }
                        SettingsSwitchRow(
                            title = "Search Suggestions in Address Bar",
                            subtitle = "Show query completions while typing in the omnibox",
                            checked = settings.searchSuggestionsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(searchSuggestionsEnabled = enabled) }
                            },
                            testTag = "settings_search_suggestions_toggle"
                        )
                    }
                }

                // 2. Appearance, Toolbar & Accessibility
                item(key = "settings_section_appearance") {
                    SettingsSectionCard(
                        title = "Appearance & Accessibility",
                        subtitle = "Theme, toolbar position, page zoom, and dark web rendering",
                        icon = Icons.Default.Palette,
                        testTag = "settings_appearance_section"
                    ) {
                        Text("App Theme", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onUpdateSettings { it.copy(themeModeName = mode.name) } },
                                    label = { Text(mode.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_theme_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Text("Address Bar Position", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToolbarPlacement.entries.forEach { placement ->
                                FilterChip(
                                    selected = settings.toolbarPlacement == placement,
                                    onClick = { onUpdateSettings { it.copy(toolbarPlacementName = placement.name) } },
                                    label = { Text("${placement.label} Toolbar") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_toolbar_${placement.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Text Size ${settings.textZoomPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(106.dp)
                            )
                            Slider(
                                value = settings.textZoomPercent.toFloat(),
                                onValueChange = { pct ->
                                    val snapped = ((pct / 5f).toInt() * 5).coerceIn(85, 150)
                                    onUpdateSettings { it.copy(textZoomPercent = snapped) }
                                },
                                valueRange = 85f..150f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SettingsSwitchRow(
                            title = "Force Dark Mode for Web Content",
                            subtitle = "Applies an adaptive dark palette to light websites automatically",
                            checked = settings.forceDarkWebContent,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(forceDarkWebContent = enabled) }
                            },
                            testTag = "settings_force_dark_toggle"
                        )
                    }
                }
                }

                // 3. Privacy, Enhanced Tracking Protection & Security
                if (selectedCategory == "ALL" || selectedCategory == "PRIVACY") {
                item(key = "settings_section_privacy") {
                    SettingsSectionCard(
                        title = "Privacy & Security",
                        subtitle = "Tracking protection, HTTPS-Only upgrades, cookie partitioning & safe browsing",
                        icon = Icons.Default.VerifiedUser,
                        testTag = "settings_privacy_section"
                    ) {
                        Text("Enhanced Tracking Protection", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrackingProtectionLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = settings.trackingProtectionLevel == level,
                                    onClick = { onUpdateSettings { it.copy(trackingProtectionLevelName = level.name) } },
                                    label = { Text(level.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_etp_${level.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = settings.trackingProtectionLevel.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text("Cookie Protection Policy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CookiePolicyMode.entries.forEach { policy ->
                                FilterChip(
                                    selected = settings.cookiePolicy == policy,
                                    onClick = { onUpdateSettings { it.copy(cookiePolicyName = policy.name) } },
                                    label = { Text(policy.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = "HTTPS-Only Mode",
                            subtitle = "Automatically upgrades insecure HTTP navigations to encrypted HTTPS",
                            checked = settings.httpsOnlyMode,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(httpsOnlyMode = enabled) } },
                            testTag = "settings_https_only_toggle"
                        )
                        SettingsSwitchRow(
                            title = "Global Privacy Control (Sec-GPC: 1)",
                            subtitle = "Signals sites not to sell or share browsing telemetry",
                            checked = settings.sendGpcHeader,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(sendGpcHeader = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Send Do Not Track (DNT: 1)",
                            subtitle = "Appends the standard Do Not Track request header",
                            checked = settings.sendDntHeader,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(sendDntHeader = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Safe Browsing & Phishing Protection",
                            subtitle = "Flags malicious scripts, credential traps, and deceptive redirects",
                            checked = settings.safeBrowsingEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(safeBrowsingEnabled = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Block Pop-ups and Abusive Redirects",
                            subtitle = "Prevents unsolicited windows from opening without user interaction",
                            checked = settings.blockPopupsEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(blockPopupsEnabled = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Delete Browsing Data on Quit",
                            subtitle = "Automatically clears session history and caches when closing the browser",
                            checked = settings.deleteBrowsingDataOnQuit,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(deleteBrowsingDataOnQuit = enabled) } }
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Mobile-Only Viewport Enforcement: Desktop site mode is permanently disabled to prevent viewport/GPU fingerprint mismatches.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                }

                // 4. Clear Browsing Data & History
                if (selectedCategory == "ALL" || selectedCategory == "DATA" || selectedCategory == "PRIVACY") {
                item(key = "settings_section_clear_data") {
                    SettingsSectionCard(
                        title = "Browsing History & Clear Data",
                        subtitle = "$browsingHistoryCount saved visit(s) across containers",
                        icon = Icons.Default.CleaningServices,
                        testTag = "settings_clear_data_section"
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenHistory()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_history_button")
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Browsing History ($browsingHistoryCount)")
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = clearHistoryChecked,
                                onClick = { clearHistoryChecked = !clearHistoryChecked },
                                label = { Text("History") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = clearCookiesChecked,
                                onClick = { clearCookiesChecked = !clearCookiesChecked },
                                label = { Text("Cookies & Site Data") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = clearTelemetryChecked,
                                onClick = { clearTelemetryChecked = !clearTelemetryChecked },
                                label = { Text("Telemetry Logs") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                onClearBrowsingData(clearHistoryChecked, clearCookiesChecked, clearTelemetryChecked)
                            },
                            enabled = clearHistoryChecked || clearCookiesChecked || clearTelemetryChecked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_clear_data_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Selected Browsing Data")
                        }
                    }
                }
                }

                // 5. Site Permissions & Content Controls
                if (selectedCategory == "ALL" || selectedCategory == "PERMISSIONS") {
                item(key = "settings_section_site_permissions") {
                    SettingsSectionCard(
                        title = "Site Settings & Permissions",
                        subtitle = "JavaScript, media autoplay, hardware access & gesture behavior",
                        icon = Icons.Default.Tune,
                        testTag = "settings_permissions_section"
                    ) {
                        SettingsSwitchRow(
                            title = "Allow JavaScript",
                            subtitle = "Enable script execution on standard web pages",
                            checked = settings.javascriptEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(javascriptEnabled = enabled) } }
                        )

                        Text("Media Autoplay", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoplayPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = settings.autoplayPolicy == policy,
                                    onClick = { onUpdateSettings { it.copy(autoplayPolicyName = policy.name) } },
                                    label = { Text(policy.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        PermissionPolicyRow(
                            label = "Camera",
                            selected = settings.cameraPermission,
                            onSelect = { p -> onUpdateSettings { it.copy(cameraPermissionName = p.name) } }
                        )
                        PermissionPolicyRow(
                            label = "Microphone",
                            selected = settings.microphonePermission,
                            onSelect = { p -> onUpdateSettings { it.copy(microphonePermissionName = p.name) } }
                        )
                        PermissionPolicyRow(
                            label = "Location",
                            selected = settings.locationPermission,
                            onSelect = { p -> onUpdateSettings { it.copy(locationPermissionName = p.name) } }
                        )
                        PermissionPolicyRow(
                            label = "Notifications",
                            selected = settings.notificationsPermission,
                            onSelect = { p -> onUpdateSettings { it.copy(notificationsPermissionName = p.name) } }
                        )

                        SettingsSwitchRow(
                            title = "Open Links in External Apps",
                            subtitle = "Allow deep links to hand off to installed native applications",
                            checked = settings.openLinksInExternalApps,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(openLinksInExternalApps = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Pull to Refresh",
                            subtitle = "Reload the active page by swiping down at the top of the viewport",
                            checked = settings.pullToRefreshEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(pullToRefreshEnabled = enabled) } }
                        )
                    }
                }
                }

                // 6. Downloads, Autofill & Startup Behavior
                if (selectedCategory == "ALL" || selectedCategory == "DATA") {
                item(key = "settings_section_general") {
                    SettingsSectionCard(
                        title = "Downloads, Autofill & Startup",
                        subtitle = "Storage prompts, form autofill, and launch page behavior",
                        icon = Icons.Default.SettingsApplications,
                        testTag = "settings_general_section"
                    ) {
                        SettingsSwitchRow(
                            title = "Ask Where to Save Files",
                            subtitle = "Destination: ${settings.downloadLocationLabel}",
                            checked = settings.askBeforeDownloading,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(askBeforeDownloading = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Offer to Save Passwords",
                            subtitle = "Store sign-in credentials locally per isolated profile",
                            checked = settings.savePasswordsEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(savePasswordsEnabled = enabled) } }
                        )
                        SettingsSwitchRow(
                            title = "Autofill Addresses & Forms",
                            subtitle = "Keep off for maximum anti-tracking isolation",
                            checked = settings.autofillAddressesEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(autofillAddressesEnabled = enabled) } }
                        )

                        Text("On Startup", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StartupMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.startupMode == mode,
                                    onClick = { onUpdateSettings { it.copy(startupModeName = mode.name) } },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        if (settings.startupMode == StartupMode.CUSTOM_HOMEPAGE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customHomepageDraft,
                                    onValueChange = { customHomepageDraft = it },
                                    label = { Text("Custom Homepage URL") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        onUpdateSettings { it.copy(customHomepageUrl = customHomepageDraft.trim()) }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
                }

                // 7. About Mirakest Browser
                item(key = "settings_section_about") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "About Mirakest Browser",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Isolated multi-container mobile browser with GeckoView engine, live DevTools, authorized security auditing, Chamera virtual media, and opt-in antidetect suites.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Browsing History viewer listing both live navigations and CookieBot-seeded visits.
 */
@Composable
fun BrowsingHistoryOverlay(
    entries: List<BrowsingHistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteEntry: (Int) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(entries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) entries
        else entries.filter {
            it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("browsing_history_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_history_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close History")
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Browsing History (${entries.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val seededCount = entries.count { it.isCookieBotSeeded }
                    Text(
                        text = if (seededCount > 0) "$seededCount CookieBot-seeded visit(s)" else "Recent container visits",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entries.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_clear_all_button")
                    ) {
                        Text("Clear All")
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Filter history by title or URL") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Spacer(Modifier.height(6.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No browsing history recorded yet. Visit any site or enable CookieBot in the Privacy & Antidetect submenu to warm up the session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (item.isCookieBotSeeded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onOpenUrl(item.url)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title.ifBlank { item.url },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (item.isCookieBotSeeded) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "CookieBot",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = MonoFontFamily,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatter.format(Date(item.visitedAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteEntry(item.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove ${item.title} from history"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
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

@Composable
private fun PermissionPolicyRow(
    label: String,
    selected: SitePermissionDefault,
    onSelect: (SitePermissionDefault) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(100.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SitePermissionDefault.entries.forEach { pol ->
                FilterChip(
                    selected = selected == pol,
                    onClick = { onSelect(pol) },
                    label = { Text(pol.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}
