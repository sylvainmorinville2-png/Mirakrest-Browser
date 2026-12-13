package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ContainerProfile
import com.example.model.CookieBotPersona
import com.example.security.CookieLabEngine
import com.example.security.ImportedAccountCredential
import com.example.security.ParsedSessionVaultBundle
import com.example.ui.theme.MonoFontFamily

@Composable
fun CookieLabSubmenuOverlay(
    activeProfile: ContainerProfile,
    activeTabUrl: String,
    browsingHistoryCount: Int,
    exportedCookiesText: String,
    parsedBundle: ParsedSessionVaultBundle?,
    stagedAccounts: List<ImportedAccountCredential>,
    onProfileUpdated: (ContainerProfile) -> Unit,
    onToggleCookieBot: (Boolean, CookieBotPersona, ContainerProfile) -> Unit,
    onRunCookieBotWarmup: (CookieBotPersona, ContainerProfile) -> Unit,
    onOpenHistory: () -> Unit,
    onImportCookiesRaw: (String, String, Boolean) -> Unit,
    onRequestLiveExport: (String) -> Unit,
    onUploadSessionVaultFile: () -> Unit,
    onApplyParsedVaultBundle: (ParsedSessionVaultBundle, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cookie_lab_submenu_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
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
                        .testTag("close_cookie_lab_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close Cookie Lab")
                }
                Icon(Icons.Default.Cookie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cookie Lab & Session Vault",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CookieBot • Import/Export • TXT & Java -> Netscape • Bookmarks & Account Loader",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("cookie_lab_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item(key = "cookie_lab_cookiebot") {
                    CookieBotSessionWarmupCard(
                        profile = activeProfile,
                        totalHistoryCount = browsingHistoryCount,
                        onProfileUpdated = onProfileUpdated,
                        onToggleCookieBot = onToggleCookieBot,
                        onRunCookieBotWarmup = onRunCookieBotWarmup,
                        onOpenHistory = onOpenHistory,
                        tagPrefix = "cookielab_"
                    )
                }

                item(key = "cookie_lab_workbench") {
                    CookieLabInteractiveToolsCard(
                        activeTabUrl = activeTabUrl,
                        exportedCookiesText = exportedCookiesText,
                        parsedBundle = parsedBundle,
                        stagedAccounts = stagedAccounts,
                        onImportCookiesRaw = onImportCookiesRaw,
                        onRequestLiveExport = onRequestLiveExport,
                        onUploadSessionVaultFile = onUploadSessionVaultFile,
                        onApplyParsedVaultBundle = onApplyParsedVaultBundle,
                        tagPrefix = ""
                    )
                }
            }
        }
    }
}

@Composable
fun CookieLabInteractiveToolsCard(
    activeTabUrl: String,
    exportedCookiesText: String,
    parsedBundle: ParsedSessionVaultBundle?,
    stagedAccounts: List<ImportedAccountCredential>,
    onImportCookiesRaw: (String, String, Boolean) -> Unit,
    onRequestLiveExport: (String) -> Unit,
    onUploadSessionVaultFile: () -> Unit,
    onApplyParsedVaultBundle: (ParsedSessionVaultBundle, Boolean) -> Unit,
    tagPrefix: String = ""
) {
    val clipboard = LocalClipboardManager.current
    val initialDom = remember(activeTabUrl) { CookieLabEngine.normalizeCookieDomain(activeTabUrl) }
    var defaultDomain by remember(initialDom) { mutableStateOf(initialDom) }
    var rawCookieInput by remember { mutableStateOf("") }
    var formattedNetscapeOutput by remember { mutableStateOf("") }

    LaunchedEffect(exportedCookiesText) {
        if (exportedCookiesText.isNotBlank()) {
            formattedNetscapeOutput = exportedCookiesText
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}cookie_lab_tools_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Cookie Import / Export & Netscape Formatters",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = defaultDomain,
                onValueChange = { defaultDomain = it },
                label = { Text("Fallback Cookie Domain") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}cookie_lab_domain_input")
            )

            OutlinedTextField(
                value = rawCookieInput,
                onValueChange = { rawCookieInput = it },
                label = { Text("Paste Cookies (TXT key=val, Java HttpCookie/Selenium, JSON, or Netscape)") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                minLines = 3,
                maxLines = 7,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}cookie_lab_raw_input")
            )

            // Formatters: TXT -> Netscape and Java -> Netscape
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        formattedNetscapeOutput = CookieLabEngine.convertTxtToNetscape(rawCookieInput, defaultDomain)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_txt_to_netscape_button")
                ) {
                    Text("TXT -> Netscape")
                }
                FilledTonalButton(
                    onClick = {
                        formattedNetscapeOutput = CookieLabEngine.convertJavaToNetscape(rawCookieInput, defaultDomain)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_java_to_netscape_button")
                ) {
                    Text("Java -> Netscape")
                }
                OutlinedButton(
                    onClick = { onRequestLiveExport("NETSCAPE") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_export_netscape_button")
                ) {
                    Text("Export Session (Netscape)")
                }
                OutlinedButton(
                    onClick = { onRequestLiveExport("JSON") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_export_json_button")
                ) {
                    Text("Export Session (JSON)")
                }
            }

            // Apply Cookies to Session or New Tab
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val payloadToApply = formattedNetscapeOutput.ifBlank { rawCookieInput }
                Button(
                    onClick = { onImportCookiesRaw(payloadToApply, defaultDomain, false) },
                    enabled = payloadToApply.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_import_session_button")
                ) {
                    Text("Import to Session", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onImportCookiesRaw(payloadToApply, defaultDomain, true) },
                    enabled = payloadToApply.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}cookie_lab_import_new_tab_button")
                ) {
                    Text("Import to New Tab", maxLines = 1)
                }
            }

            if (formattedNetscapeOutput.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Formatted Cookie Output",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(formattedNetscapeOutput)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Copy")
                            }
                        }
                        Text(
                            text = formattedNetscapeOutput.take(2200),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // Multi-Asset Session File Loader (Bookmarks, Usernames/Passwords, Accounts & Cookies)
            Text(
                text = "Upload Bookmarks, Accounts (Usernames/Passwords) & Cookie Files",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Supports Netscape HTML bookmarks, CSV logins (url,username,password), JSON vaults, cookies.txt, and site:user:pass files.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FilledTonalButton(
                onClick = onUploadSessionVaultFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}cookie_lab_upload_file_button")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Select File (Bookmarks / Logins / Cookies)")
            }

            if (parsedBundle != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = parsedBundle.summary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onApplyParsedVaultBundle(parsedBundle, false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("${tagPrefix}cookie_lab_apply_session_button")
                            ) {
                                Text("Apply to Session", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onApplyParsedVaultBundle(parsedBundle, true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("${tagPrefix}cookie_lab_apply_new_tab_button")
                            ) {
                                Text("Apply in New Tab", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (stagedAccounts.isNotEmpty()) {
                Text(
                    text = "Staged Session Logins (${stagedAccounts.size} ready for autofill): " +
                        stagedAccounts.take(4).joinToString(", ") { "${it.username}@${it.siteUrlOrDomain}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
