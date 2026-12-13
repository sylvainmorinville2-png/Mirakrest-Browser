package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.*
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.WorkbenchMode
import org.mozilla.geckoview.GeckoView

@Composable
fun BrowserAppScreen(viewModel: BrowserViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val chameraBitmap by viewModel.chameraPreviewBitmap.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val userscripts by viewModel.userscripts.collectAsStateWithLifecycle()
    val scopeRules by viewModel.scopeRules.collectAsStateWithLifecycle()
    val domainShieldRules by viewModel.domainShieldRules.collectAsStateWithLifecycle()
    val siteDeceptionOverrides by viewModel.siteDeceptionOverrides.collectAsStateWithLifecycle()
    val siteApiPermissions by viewModel.siteApiPermissions.collectAsStateWithLifecycle()
    val siteTrafficShapingOverrides by viewModel.siteTrafficShapingOverrides.collectAsStateWithLifecycle()
    val browserSettings by viewModel.browserSettings.collectAsStateWithLifecycle()
    val browsingHistory by viewModel.browsingHistory.collectAsStateWithLifecycle()

    val activeTab = state.activeTab
    val activeProfile = remember(profiles, activeTab?.profileId, state.activeProfileId) {
        viewModel.activeProfile()
    }
    var showVideoSplash by rememberSaveable { mutableStateOf(true) }

    // Zero-permission SAF OpenDocument launcher for direct selection of .jpg, .jpeg, .png, and .mp4 from local file manager
    val localFileManagerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onChameraMediaPicked(uri)
    }
    val launchChameraFilePicker = {
        localFileManagerLauncher.launch(arrayOf("image/jpeg", "image/png", "video/mp4"))
    }
    // Zero-permission SAF OpenMultipleDocuments launcher for chaining multiple .mp4 and .jpg/.jpeg/.png files back-to-back
    val multiChainFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onChameraMultipleMediaPicked(uris, appendToChain = true)
    }
    val launchChameraMultiChainPicker = {
        multiChainFileLauncher.launch(arrayOf("image/jpeg", "image/png", "video/mp4"))
    }

    // Zero-permission SAF CreateDocument / OpenDocument launchers for AES-256-GCM .chameleon bundles
    var pendingBundlePassphrase by remember { mutableStateOf("") }
    val exportBundleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingBundlePassphrase.isNotBlank()) {
            viewModel.exportProfileBundleToUri(uri, pendingBundlePassphrase)
        }
        pendingBundlePassphrase = ""
    }
    val importBundleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && pendingBundlePassphrase.isNotBlank()) {
            viewModel.importProfileBundleFromUri(uri, pendingBundlePassphrase)
        }
        pendingBundlePassphrase = ""
    }

    // Zero-permission SAF launchers for web <input type="file"> prompts
    var pendingWebFilePrompt by remember { mutableStateOf<com.example.model.WebPromptRequest.FilePicker?>(null) }
    val webSingleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val req = pendingWebFilePrompt
        pendingWebFilePrompt = null
        if (req != null) {
            if (uri != null) req.onConfirmUris(listOf(uri)) else req.onDismiss()
            viewModel.clearActiveWebPrompt()
        }
    }
    val webMultiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val req = pendingWebFilePrompt
        pendingWebFilePrompt = null
        if (req != null) {
            if (uris.isNotEmpty()) req.onConfirmUris(uris) else req.onDismiss()
            viewModel.clearActiveWebPrompt()
        }
    }

    // Zero-permission SAF OpenDocument launcher for Cookie Lab Session Vault files (Bookmarks, Usernames/Passwords, Accounts & Cookies)
    val cookieLabVaultFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onCookieLabVaultFilePicked(uri)
    }
    val launchCookieLabVaultPicker = {
        cookieLabVaultFileLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
    }

    val privacyAdvState = PrivacyAdvancedUiState(
        isGeoLockRunning = state.isGeoLockRunning,
        geoLockStatusMessage = state.geoLockStatusMessage,
        isJa4TestRunning = state.isJa4TestRunning,
        ja4SelfTestReport = state.ja4SelfTestReport,
        ja4ErrorMessage = state.ja4ErrorMessage,
        domainShieldRules = domainShieldRules,
        activeSiteUrl = activeTab?.url.orEmpty(),
        siteDeceptionOverrides = siteDeceptionOverrides,
        deceptionAuditLog = state.deceptionAuditLog,
        labBreakageCount = state.labBreakageCount,
        browsingHistoryCount = browsingHistory.size,
        isProxMintBusy = state.isProxMintBusy,
        proxMintAccount = state.proxMintAccount,
        proxMintUsage = state.proxMintUsage,
        proxMintCheckResult = state.proxMintCheckResult,
        proxMintGeneratedLines = state.proxMintGeneratedLines,
        proxMintStatusMessage = state.proxMintStatusMessage,
        proxMintErrorMessage = state.proxMintErrorMessage,
        trafficShapingStats = state.trafficShapingStats,
        siteTrafficShapingOverrides = siteTrafficShapingOverrides,
        siteApiPermissions = siteApiPermissions,
        apiConsentAuditLog = state.apiConsentAuditLog,
        browserSettings = browserSettings,
        webRtcLeakReport = state.webRtcLeakReport,
        tripwireEvents = state.tripwireEvents,
        liveDomFingerprintSnapshot = state.liveDomFingerprintSnapshot,
        exportedCookiesText = state.cookieLabExportedText,
        parsedCookieVaultBundle = state.cookieLabParsedBundle,
        stagedSessionAccounts = state.stagedSessionAccounts
    )
    val privacyAdvCallbacks = remember(viewModel) {
        PrivacyAdvancedCallbacks(
            onOpenBurnerTab = { viewModel.openBurnerTab() },
            onPanicShred = { viewModel.panicShredActiveContainer() },
            onOpenBundleDialog = { viewModel.toggleBundleDialog(true) },
            onRunProxyGeoLock = viewModel::runProxyGeoLock,
            onRunJa4SelfTest = viewModel::runJa4SelfTest,
            onAddDomainShieldRule = viewModel::addDomainShieldRule,
            onRemoveDomainShieldRule = viewModel::removeDomainShieldRule,
            onTogglePolymorphicDeception = { enabled, draft -> viewModel.togglePolymorphicDeceptionExperimental(enabled, draft) },
            onSelectDeceptionLevel = { level, draft -> viewModel.setDeceptionLevel(level, draft) },
            onUpsertSiteDeceptionOverride = viewModel::upsertSiteDeceptionOverride,
            onRemoveSiteDeceptionOverride = viewModel::removeSiteDeceptionOverride,
            onClearDeceptionAuditLog = viewModel::clearDeceptionAuditLog,
            onToggleCookieBot = { enabled, persona, draft -> viewModel.toggleCookieBot(enabled, persona, draft) },
            onRunCookieBotWarmup = { persona, draft -> viewModel.runCookieBotSessionWarmup(persona, draft) },
            onOpenHistory = {
                viewModel.toggleCookieLabSubmenu(false)
                viewModel.togglePrivacySubmenu(false)
                viewModel.toggleHistoryDialog(true)
            },
            onOpenMiraketNetwork = {
                viewModel.togglePrivacySubmenu(false)
                viewModel.toggleMiraketNetworkSubmenu(true)
            },
            onSyncProxMintAccount = viewModel::syncProxMintAccount,
            onTestProxMintConnection = viewModel::testProxMintConnection,
            onGenerateProxMintLines = viewModel::generateProxMintLines,
            onRotateProxMintStickyIp = viewModel::rotateProxMintStickySession,
            onApplyProxMintProfile = viewModel::applyProxMintProfile,
            onToggleHumanCadenceShaping = { enabled, draft -> viewModel.toggleHumanCadenceShaping(enabled, draft) },
            onUpsertSiteTrafficShapingOverride = viewModel::upsertSiteTrafficShapingOverride,
            onRemoveSiteTrafficShapingOverride = viewModel::removeSiteTrafficShapingOverride,
            onToggleConsentApiDegradation = { enabled, draft -> viewModel.toggleConsentApiDegradation(enabled, draft) },
            onRevokeSiteApiPermission = viewModel::revokeSiteApiPermission,
            onApplyPrivacyQuickFix = viewModel::applyPrivacyQuickFix,
            onHardenAllPrivacy = viewModel::hardenAllSessionPrivacy,
            onRunLiveDomProbe = viewModel::runLiveDomFingerprintProbe,
            onOpenCookieLabSubmenu = {
                viewModel.togglePrivacySubmenu(false)
                viewModel.toggleCookieLabSubmenu(true)
            },
            onImportCookiesFromLab = viewModel::importCookiesFromLab,
            onRequestLiveCookiesExport = viewModel::requestLiveCookiesExport,
            onUploadCookieVaultFile = launchCookieLabVaultPicker,
            onApplyParsedVaultBundle = viewModel::applyParsedVaultBundle
        )
    }

    val miraketNetworkState = MiraketNetworkUiState(
        isProxMintBusy = state.isProxMintBusy,
        proxMintAccount = state.proxMintAccount,
        proxMintUsage = state.proxMintUsage,
        proxMintCheckResult = state.proxMintCheckResult,
        proxMintGeneratedLines = state.proxMintGeneratedLines,
        proxMintStatusMessage = state.proxMintStatusMessage,
        proxMintErrorMessage = state.proxMintErrorMessage,
        isDnsProbeRunning = state.isDnsProbeRunning,
        dnsProbeResult = state.dnsProbeResult,
        isWebRtcTestRunning = state.isWebRtcTestRunning,
        webRtcLeakReport = state.webRtcLeakReport
    )

    // Runtime permission launcher for Physical Camera Passthrough mode
    var pendingPermissionCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val hardwareCameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.CAMERA] == true
        pendingPermissionCallback?.invoke(granted)
        pendingPermissionCallback = null
    }

    LaunchedEffect(Unit) {
        viewModel.registerHardwarePermissionHandler { callback ->
            pendingPermissionCallback = callback
            hardwareCameraPermLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Complete LIFO mobile BackHandler so Android system back never exits prematurely while any modal/picker/drawer is active
    val hasActiveBackTarget = showVideoSplash ||
        state.activeWebPrompt != null ||
        state.showBundleDialog ||
        state.showBookmarksDialog ||
        state.showHistoryDialog ||
        state.showSettingsOverlay ||
        state.showCookieLabSubmenu ||
        state.showChameraSubmenu ||
        state.showMiraketNetworkSubmenu ||
        state.showPrivacySubmenu ||
        state.showTabSwitcher ||
        state.isDomPickerActive ||
        state.workbenchMode != WorkbenchMode.NONE ||
        activeTab?.canGoBack == true

    BackHandler(enabled = hasActiveBackTarget) {
        when {
            showVideoSplash -> showVideoSplash = false
            state.activeWebPrompt != null -> viewModel.clearActiveWebPrompt()
            state.showBundleDialog -> viewModel.toggleBundleDialog(false)
            state.showBookmarksDialog -> viewModel.toggleBookmarksDialog(false)
            state.showHistoryDialog -> viewModel.toggleHistoryDialog(false)
            state.showSettingsOverlay -> viewModel.toggleSettingsOverlay(false)
            state.showCookieLabSubmenu -> viewModel.toggleCookieLabSubmenu(false)
            state.showChameraSubmenu -> viewModel.toggleChameraSubmenu(false)
            state.showMiraketNetworkSubmenu -> viewModel.toggleMiraketNetworkSubmenu(false)
            state.showPrivacySubmenu -> viewModel.togglePrivacySubmenu(false)
            state.showTabSwitcher -> viewModel.toggleTabSwitcher(false)
            state.isDomPickerActive -> viewModel.toggleDomPicker(false)
            state.workbenchMode != WorkbenchMode.NONE -> viewModel.setWorkbenchMode(state.workbenchMode)
            activeTab?.canGoBack == true -> viewModel.goBack()
        }
    }

    val context = LocalContext.current
    val activeDeviceLabel = "${activeProfile.deviceBrand} ${activeProfile.deviceModelCode}"
    val toolbarAtBottom = browserSettings.toolbarPlacement == com.example.model.ToolbarPlacement.BOTTOM
    val addressBarContent: @Composable () -> Unit = {
        BrowserTopChromeBar(
            activeTab = activeTab,
            activeProfile = activeProfile,
            tabCount = state.tabs.size,
            chameraArmed = state.chameraConfig.isArmed,
            chameraStreams = state.chameraConfig.activeStreamCount,
            chameraFacingMode = state.chameraConfig.facingMode,
            interceptEnabled = state.isInterceptEnabled,
            interceptPendingCount = state.interceptQueue.size,
            dnsOverHttpsEnabled = browserSettings.dnsOverHttpsEnabled,
            toolbarAtBottom = toolbarAtBottom,
            onNavigateInput = viewModel::navigateToInput,
            onBack = viewModel::goBack,
            onForward = viewModel::goForward,
            onReload = viewModel::reloadActiveTab,
            onGoHome = { viewModel.navigateToInput("about:newtab") },
            onOpenSecurityAudit = { viewModel.setWorkbenchMode(WorkbenchMode.PENTEST) },
            onOpenDevTools = { viewModel.setWorkbenchMode(WorkbenchMode.DEVTOOLS) },
            onOpenProfiles = { viewModel.setWorkbenchMode(WorkbenchMode.PROFILES) },
            onOpenPrivacySubmenu = { viewModel.togglePrivacySubmenu(true) },
            onOpenMiraketNetwork = { viewModel.toggleMiraketNetworkSubmenu(true) },
            onOpenChameraSubmenu = { viewModel.toggleChameraSubmenu(true) },
            onOpenChamera = { viewModel.setWorkbenchMode(WorkbenchMode.CHAMERA) },
            onOpenTabSwitcher = { viewModel.toggleTabSwitcher(true) },
            onOpenBookmarks = { viewModel.toggleBookmarksDialog(true) },
            onBookmarkCurrent = viewModel::bookmarkCurrentPage,
            onCopyCurrentUrl = {
                val url = activeTab?.url.orEmpty()
                if (url.isNotBlank() && !url.startsWith("about:")) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Page URL", url))
                    viewModel.postStatusMessage("Copied URL to clipboard")
                }
            },
            onShareCurrentUrl = {
                val url = activeTab?.url.orEmpty()
                if (url.isNotBlank() && !url.startsWith("about:")) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, activeTab?.title.orEmpty())
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Share page"))
                    }
                }
            },
            onOpenHistory = { viewModel.toggleHistoryDialog(true) },
            onOpenSettings = { viewModel.toggleSettingsOverlay(true) },
            onOpenTestLab = viewModel::openTestLab,
            onOpenBurnerTab = { viewModel.openBurnerTab() },
            onPanicShred = { viewModel.panicShredActiveContainer() }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!toolbarAtBottom) {
                    addressBarContent()
                }
            },
            bottomBar = {
                Column {
                    if (toolbarAtBottom) {
                        addressBarContent()
                    }
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        modifier = Modifier.testTag("bottom_workbench_nav")
                    ) {
                        val navItems = listOf(
                            Triple(WorkbenchMode.NONE, stringResource(R.string.nav_browser), Icons.Filled.Language to Icons.Outlined.Language),
                            Triple(WorkbenchMode.PROFILES, stringResource(R.string.nav_profiles), Icons.Filled.Fingerprint to Icons.Outlined.Fingerprint),
                            Triple(WorkbenchMode.DEVTOOLS, stringResource(R.string.nav_devtools), Icons.Filled.Code to Icons.Outlined.Code),
                            Triple(WorkbenchMode.PENTEST, stringResource(R.string.nav_pentest), Icons.Filled.Security to Icons.Outlined.Security),
                            Triple(WorkbenchMode.CHAMERA, stringResource(R.string.nav_chamera), Icons.Filled.Videocam to Icons.Outlined.Videocam)
                        )
                        navItems.forEach { (mode, title, iconPair) ->
                            val selected = state.workbenchMode == mode
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (mode == WorkbenchMode.NONE) {
                                        if (state.workbenchMode != WorkbenchMode.NONE) {
                                            viewModel.setWorkbenchMode(state.workbenchMode) // collapses active drawer
                                        }
                                    } else {
                                        viewModel.setWorkbenchMode(mode)
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) iconPair.first else iconPair.second,
                                        contentDescription = title
                                    )
                                },
                                label = { Text(title, maxLines = 1) },
                                modifier = Modifier.testTag("nav_item_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = if (toolbarAtBottom) {
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                }
            ) {
                // Live Paused HTTP Request Alert Strip (visible even if Pentest drawer is collapsed!)
                val topPaused = state.interceptQueue.firstOrNull()
                if (topPaused != null && state.workbenchMode != WorkbenchMode.PENTEST) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "INTERCEPTED: ${topPaused.method} ${topPaused.url.take(36)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.setWorkbenchMode(WorkbenchMode.PENTEST) }) {
                                Text("Inspect")
                            }
                            TextButton(onClick = { viewModel.resolveInterceptedRequest(topPaused.requestId, "FORWARD") }) {
                                Text("Forward")
                            }
                        }
                    }
                }

                // Top Split: Browser Viewport (New Tab Dashboard or Live GeckoView)
                val browserWeight = when {
                    state.workbenchMode == WorkbenchMode.NONE -> 1f
                    state.isWorkbenchExpanded -> 0.25f
                    else -> 0.50f
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(browserWeight)
                ) {
                    if (activeTab == null || activeTab.url == "about:newtab") {
                        NewTabDashboard(
                            activeProfile = activeProfile,
                            chameraConfig = state.chameraConfig,
                            bookmarks = bookmarks,
                            tripwireCount = state.tripwireEvents.size,
                            onOpenTestLab = viewModel::openTestLab,
                            onOpenUrl = viewModel::navigateToInput,
                            onSelectWorkbench = viewModel::setWorkbenchMode
                        )
                    } else {
                        GeckoBrowserViewport(
                            tabId = activeTab.id,
                            viewModel = viewModel
                        )
                    }

                    // Adversarial Self-Audit HUD ("Live Creep Meter")
                    if (activeProfile.creepMeterHudEnabled) {
                        LiveCreepMeterHud(
                            creepScore = state.creepMeterScore,
                            categories = state.creepMeterCategories,
                            tripwireCount = state.tripwireEvents.size,
                            onClick = { viewModel.togglePrivacySubmenu(true) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        )
                    }

                    // Mobile Touch Escape Pill when DevTools DOM Element Picker is active
                    if (state.isDomPickerActive) {
                        Surface(
                            onClick = { viewModel.toggleDomPicker(false) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .testTag("dom_picker_exit_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TouchApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "DOM Picker Active • Tap to Exit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Draggable Floating Chamera PiP Director HUD (collapsible & bounded away from system edge gestures)
                    if (state.chameraConfig.isArmed && state.chameraConfig.showFloatingPipHud) {
                        ChameraFloatingPipHud(
                            config = state.chameraConfig,
                            previewBitmap = chameraBitmap,
                            onPlay = viewModel::playChamera,
                            onPause = viewModel::pauseChamera,
                            onStop = viewModel::stopChamera,
                            onFlipLens = {
                                val nextFacing = if (state.chameraConfig.facingMode == "environment") "user" else "environment"
                                viewModel.switchChameraLens(nextFacing, reason = "PiP lens flip", autoSwitched = false)
                            },
                            onOpenLocalFileManager = launchChameraFilePicker,
                            onOpenStudio = {
                                if (state.chameraConfig.activeStreamCount > 0) {
                                    // During a live camera session, open split-screen Chamera workbench so the live webpage stays visible & active!
                                    if (state.workbenchMode != WorkbenchMode.CHAMERA) {
                                        viewModel.setWorkbenchMode(WorkbenchMode.CHAMERA)
                                    }
                                } else {
                                    viewModel.toggleChameraSubmenu(true)
                                }
                            },
                            onNextChainItem = { viewModel.advanceChameraChainNext(fromAutoAdvance = false) },
                            onPrevChainItem = viewModel::previousChameraChainItem,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        )
                    }

                    // Experimental #12 Non-Blocking API Consent HUD Chip
                    state.pendingApiConsentPrompt?.let { consentPrompt ->
                        ApiConsentHudChip(
                            prompt = consentPrompt,
                            onDecision = { decision -> viewModel.resolveApiConsentPrompt(consentPrompt, decision) },
                            onDismiss = viewModel::dismissPendingApiConsentPrompt,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                        )
                    }

                    // Transient Toast / Status Banner
                    state.statusBannerMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(8.dp))
                                IconButton(
                                    onClick = viewModel::dismissStatusMessage,
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss notification", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                // Bottom Split: Dockable Resizable Engineering Workbench
                if (state.workbenchMode != WorkbenchMode.NONE) {
                    val drawerWeight = if (state.isWorkbenchExpanded) 0.75f else 0.50f
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(drawerWeight)
                            .imePadding()
                            .testTag("dockable_workbench_sheet"),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Workbench Header Bar (Resize Split + Close)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${state.workbenchMode.label.uppercase()} WORKBENCH",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(
                                        onClick = viewModel::toggleWorkbenchExpanded,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("toggle_workbench_height_button")
                                    ) {
                                        Icon(
                                            imageVector = if (state.isWorkbenchExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                            contentDescription = if (state.isWorkbenchExpanded) "Restore 50/50 split" else "Expand workbench"
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.setWorkbenchMode(state.workbenchMode) },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("close_workbench_button")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close workbench")
                                    }
                                }
                            }

                            when (state.workbenchMode) {
                                WorkbenchMode.PROFILES -> ProfilesAntidetectPanel(
                                    profiles = profiles,
                                    activeProfile = activeProfile,
                                    tripwireEvents = state.tripwireEvents,
                                    creepMeterScore = state.creepMeterScore,
                                    creepMeterCategories = state.creepMeterCategories,
                                    advState = privacyAdvState,
                                    advCallbacks = privacyAdvCallbacks,
                                    onSwitchProfile = viewModel::switchActiveTabProfile,
                                    onSaveProfile = viewModel::saveAndApplyProfile,
                                    onLaunchInNewIsolatedTab = { prof ->
                                        viewModel.launchProfileInNewIsolatedTab(prof, openCurrentUrl = true)
                                    },
                                    onOpenPrivacySubmenu = { viewModel.togglePrivacySubmenu(true) },
                                    onCreateProfile = viewModel::createNewContainerProfile,
                                    onAutoAlign = viewModel::autoAlignActiveProfile,
                                    onClearTripwires = viewModel::clearTripwires
                                )

                                WorkbenchMode.DEVTOOLS -> DevToolsPanel(
                                    isPickerActive = state.isDomPickerActive,
                                    selectedElement = state.selectedDomElement,
                                    consoleLogs = state.consoleLogs,
                                    userscripts = userscripts,
                                    networkLogs = state.networkLogs,
                                    wsAndGraphQlFrames = state.wsAndGraphQlFrames,
                                    tracerEvents = state.tracerEvents,
                                    sourceScripts = state.sourceScripts,
                                    beautifiedCodePreview = state.beautifiedCodePreview,
                                    unpackedSourceMap = state.unpackedSourceMap,
                                    storageSnapshot = state.storageSnapshot,
                                    activeTabUrl = activeTab?.url.orEmpty(),
                                    reactReduxState = state.reactReduxState,
                                    wappalyzerReport = state.wappalyzerReport,
                                    octotreeState = state.octotreeState,
                                    webDeveloperState = state.webDeveloperState,
                                    jsonViewerRawText = state.jsonViewerRawText,
                                    onTogglePicker = viewModel::toggleDomPicker,
                                    onUpdateDomStyle = viewModel::updateSelectedDomStyle,
                                    onEvalJs = viewModel::evaluateConsoleJs,
                                    onClearConsole = viewModel::clearConsoleLogs,
                                    onToggleUserscript = viewModel::toggleUserscriptEnabled,
                                    onAddUserscript = viewModel::addCustomUserscript,
                                    onClearNetwork = viewModel::clearNetworkLogs,
                                    onSendToRepeater = viewModel::sendNetworkEntryToRepeater,
                                    onRefreshSources = viewModel::requestReconAndSources,
                                    onDeMinifyScript = viewModel::deMinifyScript,
                                    onRefreshStorage = viewModel::requestStorageSnapshot,
                                    onMutateStorage = viewModel::mutatePageStorage,
                                    onScanReactAndRedux = viewModel::scanReactAndRedux,
                                    onHighlightDomSelector = viewModel::highlightDomSelector,
                                    onReduxTimeTravelJump = viewModel::reduxTimeTravelJump,
                                    onReduxDispatchAction = viewModel::reduxDispatchAction,
                                    onRunWappalyzer = viewModel::runWappalyzerScan,
                                    onLoadOctotreeRepo = viewModel::loadOctotreeRepository,
                                    onPreviewOctotreeFile = viewModel::previewOctotreeRawFile,
                                    onOpenUrlInTab = viewModel::navigateToInput,
                                    onRunWebDeveloperTool = viewModel::runWebDeveloperTool,
                                    onUpdateJsonViewerText = viewModel::updateJsonViewerText,
                                    onExtractPageJson = viewModel::extractPageJsonToViewer
                                )

                                WorkbenchMode.PENTEST -> PentestPanel(
                                    auditReport = state.securityAuditReport,
                                    isActiveScanRunning = state.isActiveScanRunning,
                                    activeScanProgress = state.activeScanProgress,
                                    oastDomain = state.oastDomain,
                                    minConfidenceThreshold = state.minConfidenceThreshold,
                                    clientRuntimeThreats = state.clientRuntimeThreats,
                                    activeTabUrl = activeTab?.url.orEmpty(),
                                    isInterceptEnabled = state.isInterceptEnabled,
                                    interceptQueue = state.interceptQueue,
                                    repeaterTabs = state.repeaterTabs,
                                    activeRepeaterTabId = state.activeRepeaterTabId,
                                    domSinkAlerts = state.domSinkAlerts,
                                    canaryToken = state.canaryToken,
                                    jsRecon = state.jsReconInventory,
                                    encoderInput = state.encoderInput,
                                    encoderOutput = state.encoderOutput,
                                    jwtAuditResult = state.jwtAuditResult,
                                    scopeRules = scopeRules,
                                    boundaryProbeResults = state.boundaryProbeResults,
                                    boundaryProbeStatus = state.boundaryProbeStatus,
                                    loopbackEchoUrl = "http://127.0.0.1:${viewModel.loopbackServer.port}/api/echo",
                                    networkLogs = state.networkLogs,
                                    isMitmRulesEnabled = state.isMitmRulesEnabled,
                                    mitmRules = state.mitmRules,
                                    mitmFlowEvents = state.mitmFlowEvents,
                                    autoSecretFinderEnabled = state.autoSecretFinderEnabled,
                                    secretFinderEntries = state.secretFinderEntries,
                                    isDbDiscoveryRunning = state.isDbDiscoveryRunning,
                                    dbDiscoveryReport = state.dbDiscoveryReport,
                                    onRunDatabaseDiscovery = viewModel::runDatabaseDiscovery,
                                    onRunActiveScan = viewModel::runActiveSecurityScan,
                                    onUpdateOastDomain = viewModel::updateOastDomain,
                                    onUpdateMinConfidence = viewModel::updateMinConfidenceThreshold,
                                    onToggleIntercept = viewModel::toggleHttpIntercept,
                                    onResolveIntercept = viewModel::resolveInterceptedRequest,
                                    onResolveMitmIntercept = viewModel::resolveMitmIntercept,
                                    onToggleMitmRulesEngine = viewModel::toggleMitmRulesEngine,
                                    onSendPausedToRepeater = viewModel::sendPausedInterceptToRepeater,
                                    onToggleMitmRule = viewModel::toggleMitmRule,
                                    onAddMitmRule = viewModel::addMitmRule,
                                    onRemoveMitmRule = viewModel::removeMitmRule,
                                    onClearMitmFlowLog = viewModel::clearMitmFlowLog,
                                    onToggleAutoSecretFinder = viewModel::toggleAutoSecretFinder,
                                    onClearSecretFinderLog = viewModel::clearSecretFinderLog,
                                    onSendEndpointToRepeater = viewModel::sendDiscoveredEndpointToRepeater,
                                    onNotifyStatus = viewModel::postStatusMessage,
                                    onAddRepeaterTab = viewModel::addRepeaterTab,
                                    onSelectRepeaterTab = viewModel::selectRepeaterTab,
                                    onUpdateRepeaterDraft = viewModel::updateActiveRepeaterDraft,
                                    onExecuteRepeater = viewModel::executeActiveRepeaterRequest,
                                    onUpdateCanary = viewModel::updateCanaryToken,
                                    onRefreshRecon = viewModel::requestReconAndSources,
                                    onRunTransform = viewModel::runEncoderTransform,
                                    onInspectJwt = viewModel::inspectJwtToken,
                                    onAddScopeDomain = viewModel::addScopeDomain,
                                    onRemoveScopeDomain = viewModel::removeScopeDomain,
                                    onRunBoundaryProbes = viewModel::runBoundaryProbes
                                )

                                WorkbenchMode.CHAMERA -> ChameraStudioPanel(
                                    config = state.chameraConfig,
                                    previewBitmap = chameraBitmap,
                                    isNativePlaybackSupported = viewModel.geckoController.isNativeEngineAvailable,
                                    onUpdateConfig = viewModel::updateChameraConfig,
                                    onOpenLocalFileManager = launchChameraFilePicker,
                                    onPlay = viewModel::playChamera,
                                    onPause = viewModel::pauseChamera,
                                    onStop = viewModel::stopChamera,
                                    onRequestPhysicalCameraPermission = {
                                        hardwareCameraPermLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                    activeDeviceLabel = activeDeviceLabel,
                                    liveApiEvents = state.chameraLiveApiEvents,
                                    onReapplyDeviceMetadata = viewModel::reapplyChameraDeviceMetadata,
                                    onClearLiveApiEvents = viewModel::clearChameraLiveApiEvents,
                                    onChainMultipleFiles = launchChameraMultiChainPicker,
                                    onSelectChainItem = viewModel::selectChameraChainItem,
                                    onNextChainItem = { viewModel.advanceChameraChainNext(fromAutoAdvance = false) },
                                    onPrevChainItem = viewModel::previousChameraChainItem,
                                    onMoveChainItem = viewModel::moveChameraChainItem,
                                    onRemoveChainItem = viewModel::removeChameraChainItem,
                                    onClearChain = viewModel::clearChameraChain,
                                    onSetDefaultImageHoldSeconds = viewModel::setChameraDefaultImageHoldSeconds
                                )

                                WorkbenchMode.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Card Tab Switcher
        AnimatedVisibility(visible = state.showTabSwitcher) {
            TabSwitcherModal(
                tabs = state.tabs,
                activeTabId = state.activeTabId,
                profiles = profiles,
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab,
                onNewTabInProfile = { profId -> viewModel.createNewTab(profileId = profId) },
                onDismiss = { viewModel.toggleTabSwitcher(false) }
            )
        }

        // On-the-Fly Privacy / Antidetect Submenu Sheet
        AnimatedVisibility(visible = state.showPrivacySubmenu) {
            PrivacyAntidetectSubmenuOverlay(
                activeProfile = activeProfile,
                profiles = profiles,
                creepMeterScore = state.creepMeterScore,
                creepMeterCategories = state.creepMeterCategories,
                activeTabUrl = activeTab?.url.orEmpty(),
                advState = privacyAdvState,
                advCallbacks = privacyAdvCallbacks,
                onSwitchContainer = { prof ->
                    viewModel.switchActiveTabProfile(prof)
                    viewModel.togglePrivacySubmenu(false)
                },
                onApplyLive = viewModel::applyProfileOnTheFly,
                onLaunchInNewIsolatedTab = viewModel::launchProfileInNewIsolatedTab,
                onOpenFullWorkbench = { viewModel.setWorkbenchMode(WorkbenchMode.PROFILES) },
                onDismiss = { viewModel.togglePrivacySubmenu(false) }
            )
        }

        // Dedicated Cookie Lab & Session Vault Submenu Overlay
        AnimatedVisibility(visible = state.showCookieLabSubmenu) {
            CookieLabSubmenuOverlay(
                activeProfile = activeProfile,
                activeTabUrl = activeTab?.url.orEmpty(),
                browsingHistoryCount = browsingHistory.size,
                exportedCookiesText = state.cookieLabExportedText,
                parsedBundle = state.cookieLabParsedBundle,
                stagedAccounts = state.stagedSessionAccounts,
                onProfileUpdated = { updated -> viewModel.applyProfileOnTheFly(updated, reloadPage = false) },
                onToggleCookieBot = { enabled, persona, draft -> viewModel.toggleCookieBot(enabled, persona, draft) },
                onRunCookieBotWarmup = { persona, draft -> viewModel.runCookieBotSessionWarmup(persona, draft) },
                onOpenHistory = {
                    viewModel.toggleCookieLabSubmenu(false)
                    viewModel.toggleHistoryDialog(true)
                },
                onImportCookiesRaw = viewModel::importCookiesFromLab,
                onRequestLiveExport = viewModel::requestLiveCookiesExport,
                onUploadSessionVaultFile = launchCookieLabVaultPicker,
                onApplyParsedVaultBundle = viewModel::applyParsedVaultBundle,
                onDismiss = { viewModel.toggleCookieLabSubmenu(false) }
            )
        }

        // Standalone Miraket Network Submenu (ProxMint • DoH • DNS Directory • WebRTC Leak Test)
        AnimatedVisibility(visible = state.showMiraketNetworkSubmenu) {
            MiraketNetworkSubmenuOverlay(
                activeProfile = activeProfile,
                browserSettings = browserSettings,
                networkState = miraketNetworkState,
                onApplyProfile = viewModel::applyProxMintProfile,
                onUpdateSettings = viewModel::updateBrowserSettings,
                onSyncProxMintAccount = viewModel::syncProxMintAccount,
                onTestProxMintConnection = viewModel::testProxMintConnection,
                onGenerateProxMintLines = viewModel::generateProxMintLines,
                onRotateProxMintStickyIp = viewModel::rotateProxMintStickySession,
                onProbeDnsResolver = viewModel::probeDnsResolver,
                onRunWebRtcLeakTest = viewModel::runWebRtcLeakTest,
                onDismiss = { viewModel.toggleMiraketNetworkSubmenu(false) }
            )
        }

        // Dedicated Chamera Virtual Camera Submenu (Unified Single Viewer + Media Upload + Multi-Chain + Smart Lens)
        AnimatedVisibility(visible = state.showChameraSubmenu) {
            ChameraSubmenuOverlay(
                config = state.chameraConfig,
                previewBitmap = chameraBitmap,
                isNativePlaybackSupported = viewModel.geckoController.isNativeEngineAvailable,
                onUpdateConfig = viewModel::updateChameraConfig,
                onOpenLocalFileManager = launchChameraFilePicker,
                onPlay = viewModel::playChamera,
                onPause = viewModel::pauseChamera,
                onStop = viewModel::stopChamera,
                onRequestPhysicalCameraPermission = {
                    hardwareCameraPermLauncher.launch(
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    )
                },
                onDismiss = { viewModel.toggleChameraSubmenu(false) },
                activeDeviceLabel = activeDeviceLabel,
                liveApiEvents = state.chameraLiveApiEvents,
                onReapplyDeviceMetadata = viewModel::reapplyChameraDeviceMetadata,
                onClearLiveApiEvents = viewModel::clearChameraLiveApiEvents,
                onChainMultipleFiles = launchChameraMultiChainPicker,
                onSelectChainItem = viewModel::selectChameraChainItem,
                onNextChainItem = { viewModel.advanceChameraChainNext(fromAutoAdvance = false) },
                onPrevChainItem = viewModel::previousChameraChainItem,
                onMoveChainItem = viewModel::moveChameraChainItem,
                onRemoveChainItem = viewModel::removeChameraChainItem,
                onClearChain = viewModel::clearChameraChain,
                onSetDefaultImageHoldSeconds = viewModel::setChameraDefaultImageHoldSeconds,
                onDockSplitScreenOverLivePage = {
                    viewModel.toggleChameraSubmenu(false)
                    if (state.workbenchMode != WorkbenchMode.CHAMERA) {
                        viewModel.setWorkbenchMode(WorkbenchMode.CHAMERA)
                    }
                }
            )
        }

        // Full-Screen Mirakest Main Settings Overlay
        AnimatedVisibility(visible = state.showSettingsOverlay) {
            BrowserSettingsOverlay(
                settings = browserSettings,
                browsingHistoryCount = browsingHistory.size,
                chameraConfig = state.chameraConfig,
                onUpdateSettings = viewModel::updateBrowserSettings,
                onClearBrowsingData = viewModel::clearBrowsingData,
                onOpenHistory = { viewModel.toggleHistoryDialog(true) },
                onOpenPrivacySubmenu = { viewModel.togglePrivacySubmenu(true) },
                onOpenMiraketNetwork = { viewModel.toggleMiraketNetworkSubmenu(true) },
                onOpenChameraSubmenu = { viewModel.toggleChameraSubmenu(true) },
                onDismiss = { viewModel.toggleSettingsOverlay(false) }
            )
        }

        // Full-Screen Browsing History Overlay (Real Visits + CookieBot Seeded Sessions)
        AnimatedVisibility(visible = state.showHistoryDialog) {
            BrowsingHistoryOverlay(
                entries = browsingHistory,
                onOpenUrl = viewModel::navigateToInput,
                onDeleteEntry = viewModel::removeHistoryEntry,
                onClearAll = {
                    viewModel.clearBrowsingData(
                        clearHistory = true,
                        clearCookiesAndStorage = false,
                        clearTelemetryLogs = false
                    )
                },
                onDismiss = { viewModel.toggleHistoryDialog(false) }
            )
        }

        if (state.showBookmarksDialog) {
            BookmarksModalDialog(
                bookmarks = bookmarks,
                onSelectUrl = { u ->
                    if (u.contains("%d/testlab")) viewModel.openTestLab() else viewModel.navigateToInput(u)
                },
                onDeleteBookmark = viewModel::deleteBookmark,
                onDismiss = { viewModel.toggleBookmarksDialog(false) }
            )
        }

        if (state.showBundleDialog) {
            EncryptedBundleDialog(
                activeProfileName = activeProfile.name,
                statusMessage = state.bundleStatusMessage,
                onExportClick = { pass ->
                    pendingBundlePassphrase = pass
                    val safeName = activeProfile.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "profile" }
                    exportBundleLauncher.launch("${safeName}.chameleon.json")
                },
                onImportClick = { pass ->
                    pendingBundlePassphrase = pass
                    importBundleLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                },
                onDismiss = { viewModel.toggleBundleDialog(false) }
            )
        }

        // Native Material 3 Web Prompts (Date/Time Pickers, <select> Dropdowns, Alert/Confirm/Prompt, Auth, Color, File)
        state.activeWebPrompt?.let { prompt ->
            WebPromptHostDialog(
                prompt = prompt,
                onLaunchFilePicker = { fileReq ->
                    pendingWebFilePrompt = fileReq
                    val mimes = fileReq.mimeTypes.ifEmpty { listOf("*/*") }.toTypedArray()
                    if (fileReq.allowMultiple) {
                        webMultiFileLauncher.launch(mimes)
                    } else {
                        webSingleFileLauncher.launch(mimes)
                    }
                },
                onClearPrompt = viewModel::clearActiveWebPrompt
            )
        }

        // Full-Screen Mirakest Browser Visual Video Splash Screen
        AnimatedVisibility(
            visible = showVideoSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 420))
        ) {
            MirakestVideoSplashOverlay(
                isNativeVideoPlaybackSupported = viewModel.geckoController.isNativeEngineAvailable,
                onFinished = { showVideoSplash = false }
            )
        }
    }
}

@Composable
private fun GeckoBrowserViewport(
    tabId: String,
    viewModel: BrowserViewModel
) {
    val isNativeAvailable = viewModel.geckoController.isNativeEngineAvailable
    if (!isNativeAvailable) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("gecko_viewport_fallback"),
            contentAlignment = Alignment.Center
        ) {
            Text("GeckoView Session Active ($tabId)")
        }
        return
    }

    val session = remember(tabId) { viewModel.getGeckoSessionForActiveTab() }
    AndroidView(
        factory = { ctx ->
            GeckoView(ctx).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                session?.let { setSession(it) }
            }
        },
        update = { view ->
            val targetSession = viewModel.getGeckoSessionForActiveTab()
            if (targetSession != null && view.session !== targetSession) {
                view.releaseSession()
                view.setSession(targetSession)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("gecko_browser_view")
    )
}
