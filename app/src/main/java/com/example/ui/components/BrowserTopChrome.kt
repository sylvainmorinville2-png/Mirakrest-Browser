package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BookmarkEntity
import com.example.model.BrowserTab
import com.example.model.ContainerProfile
import com.example.ui.theme.MonoFontFamily

@Composable
fun BrowserTopChromeBar(
    activeTab: BrowserTab?,
    activeProfile: ContainerProfile,
    tabCount: Int,
    chameraArmed: Boolean,
    chameraStreams: Int,
    chameraFacingMode: String = "user",
    interceptEnabled: Boolean,
    interceptPendingCount: Int,
    dnsOverHttpsEnabled: Boolean = true,
    toolbarAtBottom: Boolean = false,
    onNavigateInput: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onGoHome: () -> Unit,
    onOpenSecurityAudit: () -> Unit,
    onOpenDevTools: () -> Unit = {},
    onOpenProfiles: () -> Unit,
    onOpenPrivacySubmenu: () -> Unit,
    onOpenMiraketNetwork: () -> Unit = {},
    onOpenChameraSubmenu: () -> Unit = {},
    onOpenChamera: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onBookmarkCurrent: () -> Unit,
    onCopyCurrentUrl: () -> Unit = {},
    onShareCurrentUrl: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTestLab: () -> Unit,
    onOpenBurnerTab: () -> Unit,
    onPanicShred: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var urlDraft by remember(activeTab?.id, activeTab?.url) {
        mutableStateOf(if (activeTab?.url == "about:newtab") "" else activeTab?.url.orEmpty())
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = if (toolbarAtBottom) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            }
        ) {
            // Row 1: Omnibox + Tab Switcher + Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onGoHome,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = stringResource(R.string.cd_home_tab),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                // Omnibox Pill
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Security Grade Pill inside Omnibox
                        val grade = activeTab?.securityGrade ?: "A"
                        val gradeColor = when {
                            grade.startsWith("A") -> MaterialTheme.colorScheme.primary
                            grade == "B" || grade == "C" -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            onClick = onOpenSecurityAudit,
                            shape = RoundedCornerShape(14.dp),
                            color = gradeColor.copy(alpha = 0.18f),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                                .testTag("security_grade_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (activeTab?.isSecure != false) Icons.Default.Lock else Icons.Default.Warning,
                                    contentDescription = stringResource(R.string.cd_security_badge),
                                    tint = gradeColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = grade,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = gradeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        TextField(
                            value = urlDraft,
                            onValueChange = { urlDraft = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.omnibox_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    focusManager.clearFocus()
                                    onNavigateInput(urlDraft)
                                }
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("omnibox_input")
                        )

                        if (urlDraft.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    onNavigateInput(urlDraft)
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("omnibox_go_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Navigate to URL",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(4.dp))

                // Tab Counter Box
                IconButton(
                    onClick = onOpenTabSwitcher,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tab_switcher_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(activeProfile.badgeColorHex).copy(alpha = 0.2f))
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(activeProfile.badgeColorHex)
                        )
                    }
                }

                // Overflow Menu
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("browser_overflow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_browser_menu)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        val canShareUrl = activeTab != null && !activeTab.url.startsWith("about:")
                        // Mobile-friendly top quick-action bar (48dp touch targets)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onBack()
                                },
                                enabled = activeTab?.canGoBack == true,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate Back")
                            }
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onForward()
                                },
                                enabled = activeTab?.canGoForward == true,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Navigate Forward")
                            }
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onReload()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reload Page")
                            }
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onBookmarkCurrent()
                                },
                                enabled = activeTab?.url != "about:newtab",
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Bookmark Current Page")
                            }
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onCopyCurrentUrl()
                                },
                                enabled = canShareUrl,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("menu_copy_url_item")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Page URL")
                            }
                            IconButton(
                                onClick = {
                                    menuExpanded = false
                                    onShareCurrentUrl()
                                },
                                enabled = canShareUrl,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("menu_share_url_item")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Page")
                            }
                        }
                        HorizontalDivider()
                        Text(
                            text = "ANTIDETECT, NETWORK & CHAMERA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                        DropdownMenuItem(
                            text = { Text("Privacy & Antidetect Submenu") },
                            leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenPrivacySubmenu()
                            },
                            modifier = Modifier.testTag("menu_privacy_submenu_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Miraket Network (ProxMint • DoH • WebRTC)") },
                            leadingIcon = { Icon(Icons.Default.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                            onClick = {
                                menuExpanded = false
                                onOpenMiraketNetwork()
                            },
                            modifier = Modifier.testTag("menu_miraket_network_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Chamera Virtual Camera (Upload & Queue)") },
                            leadingIcon = { Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenChameraSubmenu()
                            },
                            modifier = Modifier.testTag("menu_chamera_submenu_item")
                        )
                        DropdownMenuItem(
                            text = { Text("New Ephemeral Burner Tab") },
                            leadingIcon = { Icon(Icons.Default.Whatshot, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onOpenBurnerTab()
                            },
                            modifier = Modifier.testTag("menu_burner_tab_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Panic Shred Active Container") },
                            leadingIcon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onPanicShred()
                            },
                            modifier = Modifier.testTag("menu_panic_shred_item")
                        )
                        HorizontalDivider()
                        Text(
                            text = "DEVTOOLS & PENTEST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                        DropdownMenuItem(
                            text = { Text("DevTools Workbench") },
                            leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                            onClick = {
                                menuExpanded = false
                                onOpenDevTools()
                            },
                            modifier = Modifier.testTag("menu_devtools_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Pentest, MITM & Secret Finder") },
                            leadingIcon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                            onClick = {
                                menuExpanded = false
                                onOpenSecurityAudit()
                            },
                            modifier = Modifier.testTag("menu_pentest_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Interactive QA Test Lab") },
                            leadingIcon = { Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                menuExpanded = false
                                onOpenTestLab()
                            }
                        )
                        HorizontalDivider()
                        Text(
                            text = "LIBRARY & GENERAL SETTINGS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                        DropdownMenuItem(
                            text = { Text("Bookmarks & Targets") },
                            leadingIcon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenBookmarks()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Browsing History") },
                            leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenHistory()
                            },
                            modifier = Modifier.testTag("menu_history_item")
                        )
                        DropdownMenuItem(
                            text = { Text("Settings (General)") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("menu_settings_item")
                        )
                    }
                }
            }

            // Row 2: Live Container Identity, Miraket Network, Chamera Status & HTTP Intercept Telemetry Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val profileColor = Color(activeProfile.badgeColorHex)
                Surface(
                    onClick = onOpenPrivacySubmenu,
                    shape = RoundedCornerShape(50),
                    color = profileColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, profileColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("active_profile_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(profileColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = activeProfile.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Open Privacy & Antidetect Submenu",
                            tint = profileColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Standalone Miraket Network Status Pill (ProxMint • DoH • WebRTC)
                val proxMintActive = activeProfile.proxyProtocol != com.example.model.ProxyProtocol.NONE &&
                    activeProfile.proxyHost.contains("proxmint", ignoreCase = true)
                val netAccent = if (proxMintActive || dnsOverHttpsEnabled) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val netLabel = when {
                    proxMintActive && dnsOverHttpsEnabled -> "PROXMINT • DoH"
                    proxMintActive -> "PROXMINT"
                    dnsOverHttpsEnabled -> "MIRAKET NET • DoH"
                    else -> "MIRAKET NET"
                }
                Surface(
                    onClick = onOpenMiraketNetwork,
                    shape = RoundedCornerShape(50),
                    color = if (proxMintActive || dnsOverHttpsEnabled) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (proxMintActive || dnsOverHttpsEnabled) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("miraket_network_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = "Open Miraket Network submenu",
                            tint = netAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = netLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = netAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Chamera Status Pill (displays active FRONT/REAR lens and opens dedicated Chamera Submenu)
                val lensTag = if (chameraFacingMode == "environment") "REAR" else "FRONT"
                Surface(
                    onClick = onOpenChameraSubmenu,
                    shape = RoundedCornerShape(50),
                    color = if (chameraArmed) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (chameraArmed) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("chamera_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "Chamera virtual camera status",
                            tint = if (chameraArmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (chameraArmed) {
                                if (chameraStreams > 0) "CHAMERA LIVE ($chameraStreams) • $lensTag" else "CHAMERA • $lensTag"
                            } else "CAM PASSTHROUGH",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (chameraArmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (interceptEnabled) {
                    Surface(
                        onClick = onOpenSecurityAudit,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
                    ) {
                        Text(
                            text = if (interceptPendingCount > 0) "INT PAUSED ($interceptPendingCount)" else "INT ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (activeTab?.isLoading == true) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            }
        }
    }
}

@Composable
fun TabSwitcherModal(
    tabs: List<BrowserTab>,
    activeTabId: String,
    profiles: List<ContainerProfile>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTabInProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_switcher_modal"),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            val columns = if (maxWidth > 640.dp) 3 else 2

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Isolated Tabs (${tabs.size})",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_tab_switcher_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close tab switcher")
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Quick Container Tab Launch Row
                Text(
                    text = "Open New Tab in Container:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.take(3).forEach { prof ->
                        val c = Color(prof.badgeColorHex)
                        AssistChip(
                            onClick = { onNewTabInProfile(prof.id) },
                            label = { Text("+ ${prof.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            border = BorderStroke(1.dp, c.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("new_tab_profile_${prof.id}")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(tabs, key = { it.id }) { tab ->
                        val prof = profiles.firstOrNull { it.id == tab.profileId }
                        val accent = Color(prof?.badgeColorHex ?: 0xFF10B981)
                        val isSelected = tab.id == activeTabId

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .clickable { onSelectTab(tab.id) }
                                .testTag("tab_card_${tab.id}"),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) accent else accent.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (prof?.isEphemeralBurner == true) "BURNER • ${prof.name}" else (prof?.name ?: "Container"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = { onCloseTab(tab.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Close tab ${tab.title}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = tab.title.ifBlank { "New Tab" },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = tab.url,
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
        }
    }
}

@Composable
fun BookmarksModalDialog(
    bookmarks: List<BookmarkEntity>,
    onSelectUrl: (String) -> Unit,
    onDeleteBookmark: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saved Targets & Bookmarks") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(bookmarks, key = { it.id }) { bm ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSelectUrl(bm.url)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    bm.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBookmark(bm.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete bookmark")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        }
    )
}
