package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChameleonRepository
import com.example.engine.ChameraLiveApiEvent
import com.example.engine.ChameraLoopbackServer
import com.example.engine.ChameraMetadataAndPacketEngine
import com.example.engine.GeckoBridgeListener
import com.example.engine.GeckoEngineController
import com.example.engine.HostCameraSpecProber
import com.example.model.*
import com.example.security.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class WorkbenchMode(val label: String) {
    NONE("Browser"),
    PROFILES("Antidetect"),
    DEVTOOLS("DevTools"),
    PENTEST("Pentest"),
    CHAMERA("Chamera")
}

data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "",
    val showTabSwitcher: Boolean = false,
    val showBookmarksDialog: Boolean = false,
    val showPrivacySubmenu: Boolean = false,
    val showMiraketNetworkSubmenu: Boolean = false,
    val showChameraSubmenu: Boolean = false,
    val showSettingsOverlay: Boolean = false,
    val showHistoryDialog: Boolean = false,
    val activeWebPrompt: WebPromptRequest? = null,
    val workbenchMode: WorkbenchMode = WorkbenchMode.NONE,
    val isWorkbenchExpanded: Boolean = false,
    val activeProfileId: String = "prof_stealth_mobile",
    // DevTools state
    val isDomPickerActive: Boolean = false,
    val selectedDomElement: DomElementSummary = DomElementSummary(),
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val networkLogs: List<NetworkLogEntry> = emptyList(),
    val storageSnapshot: StorageSnapshot = StorageSnapshot(),
    val wsAndGraphQlFrames: List<WsFrameEntry> = emptyList(),
    val tracerEvents: List<PostMessageEntry> = emptyList(),
    val sourceScripts: List<SourceScriptEntry> = emptyList(),
    val beautifiedCodePreview: String = "",
    val unpackedSourceMap: SourceMapInspectionResult? = null,
    // Antidetect telemetry, Layered Deception & Experimental #6 / #12 State
    val tripwireEvents: List<FingerprinterTripwireEvent> = emptyList(),
    val deceptionAuditLog: List<DeceptionAuditEvent> = emptyList(),
    val labBreakageCount: Int = 0,
    val trafficShapingStats: TrafficShapingStats = TrafficShapingStats(),
    val pendingApiConsentPrompt: PendingApiConsentPrompt? = null,
    val apiConsentAuditLog: List<ApiConsentAuditEvent> = emptyList(),
    // Pentest & Security state
    val securityAuditReport: SecurityAuditReport = SecurityAuditReport(),
    val isActiveScanRunning: Boolean = false,
    val activeScanProgress: String = "",
    val oastDomain: String = "",
    val minConfidenceThreshold: Int = 70,
    val clientRuntimeThreats: List<ClientRuntimeThreatEvent> = emptyList(),
    val isInterceptEnabled: Boolean = false,
    val interceptQueue: List<InterceptedRequestItem> = emptyList(),
    val repeaterTabs: List<RepeaterSessionTab> = listOf(RepeaterSessionTab()),
    val activeRepeaterTabId: String = "",
    val domSinkAlerts: List<DomSinkAlert> = emptyList(),
    val canaryToken: String = "CHAMELEON_CANARY_7X",
    val jsReconInventory: JsReconInventory = JsReconInventory(),
    val boundaryProbeResults: List<BoundaryProbeCase> = emptyList(),
    val boundaryProbeStatus: String = "",
    val mainFrameResponseHeaders: Map<String, String> = emptyMap(),
    val isMitmRulesEnabled: Boolean = false,
    val mitmRules: List<MitmTamperRule> = MitmProxyEngine.defaultPresetRules(),
    val mitmFlowEvents: List<MitmFlowEvent> = emptyList(),
    val autoSecretFinderEnabled: Boolean = true,
    val secretFinderEntries: List<AutoLoggedSecretEntry> = emptyList(),
    val liveDomFingerprintSnapshot: LiveDomFingerprintSnapshot? = null,
    // Encoder & JWT state
    val encoderInput: String = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJkZXZfNDIiLCJyb2xlIjoiYWRtaW4iLCJpYXQiOjE3MzU2ODk2MDB9.",
    val encoderOutput: String = "",
    val jwtAuditResult: JwtAuditResult? = null,
    // Chamera state
    val chameraConfig: ChameraConfig = ChameraConfig(),
    val chameraLiveApiEvents: List<ChameraLiveApiEvent> = emptyList(),
    // Miraket Network (ProxMint, DoH Probe, WebRTC Leak Test), Proxy Exit Geo-Lock, JA4 Self-Test & Vault state
    val isGeoLockRunning: Boolean = false,
    val geoLockStatusMessage: String = "",
    val isJa4TestRunning: Boolean = false,
    val ja4SelfTestReport: Ja4LeakSelfTestReport? = null,
    val ja4ErrorMessage: String = "",
    val isProxMintBusy: Boolean = false,
    val proxMintAccount: ProxMintAccountSnapshot? = null,
    val proxMintUsage: ProxMintUsageSummary? = null,
    val proxMintCheckResult: ProxMintCheckResult? = null,
    val proxMintGeneratedLines: List<String> = emptyList(),
    val proxMintStatusMessage: String = "",
    val proxMintErrorMessage: String = "",
    val isDnsProbeRunning: Boolean = false,
    val dnsProbeResult: DnsProbeResult? = null,
    val isWebRtcTestRunning: Boolean = false,
    val webRtcLeakReport: WebRtcLeakTestReport? = null,
    val showBundleDialog: Boolean = false,
    val bundleStatusMessage: String = "",
    // Cookie Lab & Session Vault state
    val showCookieLabSubmenu: Boolean = false,
    val cookieLabExportedText: String = "",
    val cookieLabExportFormat: String = "NETSCAPE",
    val cookieLabParsedBundle: ParsedSessionVaultBundle? = null,
    val stagedSessionAccounts: List<ImportedAccountCredential> = emptyList(),
    // Pentest Database Discovery state
    val isDbDiscoveryRunning: Boolean = false,
    val dbDiscoveryReport: DatabaseDiscoveryReport? = null,
    // DevTools Extensions Suite state (React/Redux, Wappalyzer, Octotree, Web Developer, JSON Viewer)
    val reactReduxState: ReactReduxInspectorState = ReactReduxInspectorState(),
    val wappalyzerReport: WappalyzerReport = WappalyzerReport(),
    val octotreeState: OctotreeState = OctotreeState(),
    val webDeveloperState: WebDeveloperAuditState = WebDeveloperAuditState(),
    val jsonViewerRawText: String = "{\n  \"mirakest\": \"ready\",\n  \"extensions\": [\"React\", \"Redux\", \"Wappalyzer\", \"Octotree\", \"WebDeveloper\", \"JsonViewer\"]\n}",
    val statusBannerMessage: String? = null
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    val creepMeterCategories: List<String>
        get() = tripwireEvents.map { it.category.uppercase() }.distinct()

    val creepMeterScore: Int
        get() {
            if (tripwireEvents.isEmpty()) return 0
            val catPoints = creepMeterCategories.sumOf { cat ->
                when (cat) {
                    "WEBGL", "WEBGPU", "CANVAS", "AUDIO", "WEBRTC" -> 16
                    "SENSOR", "TIMING", "FONT" -> 12
                    else -> 8
                }
            }
            val volumeBonus = (tripwireEvents.size * 2).coerceAtMost(20)
            return (catPoints + volumeBonus).coerceIn(0, 100)
        }
}

class BrowserViewModel(application: Application) : AndroidViewModel(application), GeckoBridgeListener {

    private val repository = ChameleonRepository.getInstance(application)
    val loopbackServer = ChameraLoopbackServer(application)

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _chameraPreviewBitmap = MutableStateFlow<ImageBitmap?>(null)
    val chameraPreviewBitmap: StateFlow<ImageBitmap?> = _chameraPreviewBitmap.asStateFlow()
    private var chameraNativeImageDwellJob: Job? = null

    val profiles: StateFlow<List<ContainerProfile>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userscripts: StateFlow<List<UserscriptEntity>> = repository.userscripts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val scopeRules: StateFlow<List<ScopeRuleEntity>> = repository.scopeRules
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val domainShieldRules: StateFlow<List<DomainShieldRuleEntity>> = repository.domainShieldRules
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val siteDeceptionOverrides: StateFlow<List<SiteDeceptionOverrideEntity>> = repository.siteDeceptionOverrides
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val siteApiPermissions: StateFlow<List<SiteApiPermissionEntity>> = repository.siteApiPermissions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val siteTrafficShapingOverrides: StateFlow<List<SiteTrafficShapingOverrideEntity>> = repository.siteTrafficShapingOverrides
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _browserSettings = MutableStateFlow(BrowserSettingsEntity())
    val browserSettings: StateFlow<BrowserSettingsEntity> = _browserSettings.asStateFlow()

    val browsingHistory: StateFlow<List<BrowsingHistoryEntity>> = repository.browsingHistory
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var permissionRequester: (((Boolean) -> Unit) -> Unit)? = null
    val geckoController = GeckoEngineController(application, this)

    private var latestMainFrameHeaders: Map<String, String> = emptyMap()
    private var latestAuditUrl: String = ""
    private var latestHasMixedContent: Boolean = false
    private var latestMissingSriCount: Int = 0
    private var latestClientCookiesCount: Int = 0
    private var latestHasSensitiveForm: Boolean = false
    private var latestHasCsrfToken: Boolean = true
    private var latestHasWebAuthn: Boolean = false
    private var latestActiveFindings: List<SecurityFinding> = emptyList()
    private var latestActiveSuppressedFps: List<SecurityFinding> = emptyList()
    private var latestActiveCompleted: Boolean = false
    private var latestActiveSummary: String = ""
    private var latestTlsSummary: String = ""
    private var latestDnsSummary: String = ""

    init {
        loopbackServer.startIfNeeded()
        val hostCamProbe = HostCameraSpecProber.probe(application)
        val initialChamera = ChameraConfig(
            hostFrontCamera = hostCamProbe.frontCamera,
            hostBackCamera = hostCamProbe.backCamera,
            hostCameraProbed = hostCamProbe.hardwareProbed,
            detectedHostCameraCount = hostCamProbe.detectedPhysicalCameraCount
        ).withHostCameraMatched("user")
        val firstTab = BrowserTab(
            id = "tab_initial",
            title = "New Tab",
            url = "about:newtab",
            profileId = "prof_stealth_mobile"
        )
        val firstRepeater = RepeaterSessionTab(
            label = "Req #1",
            method = "GET",
            url = "http://127.0.0.1:${loopbackServer.port}/api/echo?probe=alpha"
        )
        _uiState.update {
            it.copy(
                tabs = listOf(firstTab),
                activeTabId = firstTab.id,
                repeaterTabs = listOf(firstRepeater),
                activeRepeaterTabId = firstRepeater.id,
                chameraConfig = initialChamera,
                jwtAuditResult = CryptoEncoderWorkbench.inspectJwt(it.encoderInput)
            )
        }

        viewModelScope.launch {
            repository.ensureSeeded()
            geckoController.initializeIfNeeded()
            pushExtensionSync()
        }
        viewModelScope.launch {
            repository.browserSettings.collect { persisted ->
                _browserSettings.value = persisted
                geckoController.applyDnsOverHttpsSettings(
                    enabled = persisted.dnsOverHttpsEnabled,
                    resolver = persisted.selectedDnsResolver,
                    customNextDnsProfileId = persisted.customNextDnsProfileId
                )
            }
        }
    }

    fun registerHardwarePermissionHandler(handler: ((Boolean) -> Unit) -> Unit) {
        permissionRequester = handler
    }

    fun activeProfile(): ContainerProfile {
        val list = profiles.value
        val wantedId = _uiState.value.activeTab?.profileId ?: _uiState.value.activeProfileId
        return list.firstOrNull { it.id == wantedId }
            ?: list.firstOrNull()
            ?: ContainerProfile(id = "prof_stealth_mobile", name = "Stealth Mobile")
    }

    fun getGeckoSessionForActiveTab(): GeckoSession? {
        val tab = _uiState.value.activeTab ?: return null
        return geckoController.getOrCreateSession(tab.id, activeProfile(), tab.desktopMode)
    }

    // --- Navigation & Tab Actions ---
    fun navigateToInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val settings = browserSettings.value
        val rawResolvedUrl = when {
            trimmed == "about:newtab" -> "about:newtab"
            trimmed == "about:testlab" || trimmed.contains("%d/testlab") -> loopbackServer.testLabUrl
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) || trimmed.startsWith("about:", true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> settings.searchEngine.buildSearchUrl(trimmed)
        }
        val upgradedUrl = if (
            settings.httpsOnlyMode &&
            rawResolvedUrl.startsWith("http://", true) &&
            !rawResolvedUrl.startsWith("http://127.0.0.1", true) &&
            !rawResolvedUrl.startsWith("http://localhost", true)
        ) {
            "https://" + rawResolvedUrl.removePrefix("http://").removePrefix("HTTP://")
        } else {
            rawResolvedUrl
        }
        val currentProfile = activeProfile()
        val resolvedUrl = if (
            currentProfile.stripTrackingParamsEnabled &&
            (upgradedUrl.startsWith("http://", true) || upgradedUrl.startsWith("https://", true))
        ) {
            PrivacyOpSecEngine.stripTrackingParams(upgradedUrl)
        } else {
            upgradedUrl
        }

        val tab = _uiState.value.activeTab ?: return
        val pageTitle = if (resolvedUrl == "about:newtab") "New Tab" else resolvedUrl.removePrefix("https://").removePrefix("http://").take(40)
        updateTab(tab.id) {
            it.copy(
                url = resolvedUrl,
                title = pageTitle
            )
        }
        if (resolvedUrl != "about:newtab") {
            viewModelScope.launch {
                repository.recordHistoryVisit(currentProfile.id, pageTitle, resolvedUrl)
            }
            pushExtensionSync()
            geckoController.loadUrl(tab.id, resolvedUrl, currentProfile, desktopMode = false)
        }
    }

    fun openTestLab() {
        val port = loopbackServer.startIfNeeded()
        navigateToInput("http://127.0.0.1:$port/testlab")
    }

    fun createNewTab(
        profileId: String = activeProfile().id,
        initialUrl: String = "about:newtab",
        overrideProfile: ContainerProfile? = null
    ) {
        val newTab = BrowserTab(
            title = if (initialUrl == "about:newtab") "New Tab" else "Loading…",
            url = initialUrl,
            profileId = profileId
        )
        _uiState.update {
            it.copy(
                tabs = it.tabs + newTab,
                activeTabId = newTab.id,
                showTabSwitcher = false,
                showPrivacySubmenu = false,
                activeProfileId = profileId
            )
        }
        val resolvedProfile = overrideProfile ?: profiles.value.firstOrNull { it.id == profileId } ?: activeProfile()
        pushExtensionSync(overrideProfile = resolvedProfile)
        if (initialUrl != "about:newtab") {
            geckoController.loadUrl(newTab.id, initialUrl, resolvedProfile, false)
        }
    }

    fun selectTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update {
            it.copy(
                activeTabId = tabId,
                activeProfileId = target.profileId,
                showTabSwitcher = false
            )
        }
        pushExtensionSync()
    }

    fun closeTab(tabId: String) {
        val closingTab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        val closingProfile = closingTab?.let { tab -> profiles.value.firstOrNull { it.id == tab.profileId } }
        geckoController.closeSession(tabId)
        val remaining = _uiState.value.tabs.filterNot { it.id == tabId }

        if (closingProfile != null && closingProfile.isEphemeralBurner && remaining.none { it.profileId == closingProfile.id }) {
            geckoController.shredContainerContext(closingProfile.contextId)
            viewModelScope.launch { repository.deleteProfile(closingProfile.id) }
            postStatusMessage("Shredded ephemeral burner container '${closingProfile.name}'")
        }

        if (remaining.isEmpty()) {
            val fallbackProfId = profiles.value.firstOrNull { !it.isEphemeralBurner }?.id ?: "prof_stealth_mobile"
            val fallback = BrowserTab(profileId = fallbackProfId)
            _uiState.update {
                it.copy(
                    tabs = listOf(fallback),
                    activeTabId = fallback.id,
                    activeProfileId = fallbackProfId,
                    showTabSwitcher = false
                )
            }
        } else {
            val nextActiveTab = if (_uiState.value.activeTabId == tabId) remaining.last() else remaining.firstOrNull { it.id == _uiState.value.activeTabId } ?: remaining.last()
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActiveTab.id,
                    activeProfileId = nextActiveTab.profileId
                )
            }
        }
    }

    fun toggleTabSwitcher(show: Boolean) {
        _uiState.update { it.copy(showTabSwitcher = show) }
    }

    fun toggleBookmarksDialog(show: Boolean) {
        _uiState.update { it.copy(showBookmarksDialog = show) }
    }

    fun togglePrivacySubmenu(show: Boolean) {
        _uiState.update { it.copy(showPrivacySubmenu = show) }
    }

    fun toggleMiraketNetworkSubmenu(show: Boolean) {
        _uiState.update { it.copy(showMiraketNetworkSubmenu = show) }
    }

    fun toggleChameraSubmenu(show: Boolean) {
        _uiState.update { it.copy(showChameraSubmenu = show) }
    }

    fun clearActiveWebPrompt() {
        _uiState.update { it.copy(activeWebPrompt = null) }
    }

    fun bookmarkCurrentPage() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.url == "about:newtab") return
        viewModelScope.launch {
            repository.addBookmark(tab.title.ifBlank { tab.url }, tab.url)
            postStatusMessage("Saved bookmark: ${tab.title.take(26)}")
        }
    }

    fun deleteBookmark(id: Int) {
        viewModelScope.launch { repository.removeBookmark(id) }
    }

    fun goBack() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.canGoBack) geckoController.goBack(tab.id)
    }

    fun goForward() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.canGoForward) geckoController.goForward(tab.id)
    }

    fun reloadActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.url == "about:newtab") return
        pushExtensionSync()
        geckoController.reload(tab.id)
    }

    fun toggleDesktopMode() {
        val tab = _uiState.value.activeTab ?: return
        val nextDesktop = !tab.desktopMode
        updateTab(tab.id) { it.copy(desktopMode = nextDesktop) }
        geckoController.recreateSessionForProfile(tab.id, activeProfile(), tab.url, nextDesktop)
    }

    fun setWorkbenchMode(mode: WorkbenchMode) {
        val previousMode = _uiState.value.workbenchMode
        val resolved = if (previousMode == mode) WorkbenchMode.NONE else mode
        if (resolved != WorkbenchMode.DEVTOOLS && _uiState.value.isDomPickerActive) {
            toggleDomPicker(false)
        }
        _uiState.update { state ->
            state.copy(workbenchMode = resolved)
        }
        if (resolved == WorkbenchMode.DEVTOOLS || resolved == WorkbenchMode.PENTEST) {
            requestStorageSnapshot()
            requestReconAndSources()
        }
    }

    fun toggleWorkbenchExpanded() {
        _uiState.update { it.copy(isWorkbenchExpanded = !it.isWorkbenchExpanded) }
    }

    // --- Profile & Antidetect Controls ---
    fun switchActiveTabProfile(profile: ContainerProfile) {
        val tab = _uiState.value.activeTab ?: return
        updateTab(tab.id) { it.copy(profileId = profile.id) }
        _uiState.update { it.copy(activeProfileId = profile.id) }
        pushExtensionSync(overrideProfile = profile)
        geckoController.recreateSessionForProfile(tab.id, profile, tab.url, tab.desktopMode)
        postStatusMessage("Switched tab container -> ${profile.name}")
    }

    fun saveAndApplyProfile(updated: ContainerProfile) {
        viewModelScope.launch {
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
            val tab = _uiState.value.activeTab
            if (tab != null && tab.profileId == updated.id) {
                geckoController.updateSessionProfileLive(tab.id, updated)
                if (tab.url != "about:newtab") {
                    geckoController.reload(tab.id)
                }
            }
            postStatusMessage("Updated container profile '${updated.name}'")
        }
    }

    fun applyProfileOnTheFly(updated: ContainerProfile, reloadPage: Boolean = false) {
        viewModelScope.launch {
            repository.saveProfile(updated)
            _uiState.update { it.copy(showPrivacySubmenu = false) }
            pushExtensionSync(overrideProfile = updated)
            val tab = _uiState.value.activeTab
            if (tab != null && tab.profileId == updated.id) {
                geckoController.updateSessionProfileLive(tab.id, updated)
                if (reloadPage && tab.url != "about:newtab") {
                    geckoController.reload(tab.id)
                }
            }
            postStatusMessage("Applied '${updated.name}' (${updated.hardwareClade.label}) live")
        }
    }

    fun launchProfileInNewIsolatedTab(configuredProfile: ContainerProfile, openCurrentUrl: Boolean = true) {
        val palette = listOf(0xFF10B981, 0xFF06B6D4, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899, 0xFF38BDF8)
        val seq = profiles.value.size + 1
        val baseName = configuredProfile.name.substringBefore(" [Iso").trim().ifBlank { configuredProfile.hardwareClade.label }
        val isolated = configuredProfile.copy(
            id = UUID.randomUUID().toString(),
            name = "$baseName [Iso #$seq]",
            contextId = "ctx_${UUID.randomUUID().toString().take(8)}",
            badgeColorHex = palette[seq % palette.size]
        )
        val currentUrl = _uiState.value.activeTab?.url.orEmpty()
        val targetUrl = if (openCurrentUrl && currentUrl.isNotBlank() && currentUrl != "about:newtab") {
            currentUrl
        } else {
            "about:newtab"
        }
        viewModelScope.launch {
            repository.saveProfile(isolated)
        }
        createNewTab(profileId = isolated.id, initialUrl = targetUrl, overrideProfile = isolated)
        postStatusMessage("Opened isolated container tab '${isolated.name}' (${isolated.contextId})")
    }

    fun createNewContainerProfile(name: String, preset: UserAgentPreset) {
        val colors = listOf(0xFF10B981, 0xFF06B6D4, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899)
        val clade = HardwareClade.entries.firstOrNull { it.preferredUaPreset == preset } ?: HardwareClade.SNAPDRAGON_8_GEN3
        val newProf = ContainerProfile(
            name = name.ifBlank { "Container ${(profiles.value.size + 1)}" },
            badgeColorHex = colors[profiles.value.size % colors.size],
            canvasNoiseSeed = (10000..99999).random(),
            audioNoiseSeed = (10000..99999).random()
        ).withHardwareClade(clade)
        viewModelScope.launch {
            repository.saveProfile(newProf)
            switchActiveTabProfile(newProf)
        }
    }

    fun autoAlignActiveProfile() {
        val aligned = FingerprintCoherenceValidator.autoAlign(activeProfile())
        saveAndApplyProfile(aligned)
    }

    fun clearTripwires() {
        _uiState.update { it.copy(tripwireEvents = emptyList()) }
    }

    // --- Fingerprint Uniqueness, Session Vulnerability & 1-Tap Privacy Hardening ---
    fun applyPrivacyQuickFix(
        fixId: String,
        draft: ContainerProfile,
        onUpdated: (ContainerProfile) -> Unit
    ) {
        when (fixId) {
            "OPEN_MIRAKET_PROXY" -> {
                togglePrivacySubmenu(false)
                toggleMiraketNetworkSubmenu(true)
                return
            }
            "ENABLE_DOH" -> {
                updateBrowserSettings { it.copy(dnsOverHttpsEnabled = true) }
                postStatusMessage("Enabled encrypted DNS-over-HTTPS (DoH)")
                return
            }
            "STRICT_COOKIES_HTTPS" -> {
                updateBrowserSettings {
                    it.copy(
                        cookiePolicyName = CookiePolicyMode.TOTAL_COOKIE_PROTECTION.name,
                        trackingProtectionLevelName = TrackingProtectionLevel.STRICT.name,
                        httpsOnlyMode = true,
                        sendGpcHeader = true
                    )
                }
                postStatusMessage("Enabled Strict Tracking Protection, Total Cookie Protection & HTTPS-Only")
                return
            }
        }

        val nextProfile = when (fixId) {
            "LOCK_WEBRTC" -> draft.copy(webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name)
            "ALIGN_COHERENCE" -> FingerprintCoherenceValidator.autoAlign(draft)
            "ALIGN_GEO_TIMEZONE" -> FingerprintUniquenessAnalyzer.alignGeoAndTimezoneToExit(draft)
            "HARDEN_SURFACES" -> draft.copy(
                hermeticFontMetricsEnabled = true,
                speechVoicesAlignEnabled = true,
                timingGovernorEnabled = true,
                cssMediaHardenEnabled = true,
                sensorShieldEnabled = true,
                touchKinematicsEnabled = true,
                livingProfileEnabled = true
            )
            "ENABLE_TRACKER_SHIELDS" -> draft.copy(
                stripTrackingParamsEnabled = true,
                trimCrossSiteRefererEnabled = true,
                bounceTrackerDefenseEnabled = true
            )
            "ENABLE_API_GATING" -> draft.copy(consentApiDegradationEnabled = true)
            else -> draft
        }

        onUpdated(nextProfile)
        viewModelScope.launch {
            repository.saveProfile(nextProfile)
            pushExtensionSync(overrideProfile = nextProfile)
            postStatusMessage("Applied privacy improvement ($fixId)")
        }
    }

    fun hardenAllSessionPrivacy(
        draft: ContainerProfile,
        onUpdated: (ContainerProfile) -> Unit
    ) {
        val (hardenedProfile, hardenedSettings) = FingerprintUniquenessAnalyzer.hardenAll(
            profile = draft,
            settings = _browserSettings.value
        )
        onUpdated(hardenedProfile)
        updateBrowserSettings { hardenedSettings }
        viewModelScope.launch {
            repository.saveProfile(hardenedProfile)
            pushExtensionSync(overrideProfile = hardenedProfile, overrideSettings = hardenedSettings)
            postStatusMessage("1-Tap Privacy Hardening applied: session fingerprint & network shields aligned")
        }
    }

    fun runLiveDomFingerprintProbe() {
        geckoController.postExtensionCommand(
            JSONObject().put("type", "RUN_LIVE_FINGERPRINT_PROBE")
        )
        postStatusMessage("Probing live tab DOM fingerprint entropy…")
    }

    // --- OpSec Burner Tab, Panic Shred, Proxy Geo-Lock, JA4 Self-Test & Domain Shields ---
    fun openBurnerTab(initialUrl: String = "about:newtab") {
        val randomDevice = MobileDevicePreset.entries.random()
        val randomCarrier = TelecomCarrierPreset.entries.random()
        val seq = profiles.value.count { it.isEphemeralBurner } + 1
        val burner = ContainerProfile(
            id = "burner_${UUID.randomUUID().toString().take(8)}",
            name = "Burner #$seq",
            contextId = "ctx_burn_${UUID.randomUUID().toString().take(8)}",
            badgeColorHex = 0xFFEF4444,
            webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name,
            sensorShieldEnabled = true,
            fingerprinterTripwireEnabled = true,
            stripTrackingParamsEnabled = true,
            trimCrossSiteRefererEnabled = true,
            bounceTrackerDefenseEnabled = true,
            clipboardGuardEnabled = true,
            autofillGuardEnabled = true,
            isEphemeralBurner = true
        ).withMobileDevicePreset(randomDevice, rotateFingerprint = true)
            .withTelecomCarrierPreset(randomCarrier, rotateFingerprint = false)

        viewModelScope.launch { repository.saveProfile(burner) }
        createNewTab(profileId = burner.id, initialUrl = initialUrl, overrideProfile = burner)
        postStatusMessage("Burner Tab active: ${randomDevice.displayName} • ${randomCarrier.displayName} (auto-shreds on close)")
    }

    fun panicShredActiveContainer() {
        val tab = _uiState.value.activeTab ?: return
        val prof = activeProfile()
        geckoController.shredContainerContext(prof.contextId)
        _uiState.update { st ->
            st.copy(
                showPrivacySubmenu = false,
                tripwireEvents = emptyList(),
                networkLogs = emptyList(),
                consoleLogs = emptyList(),
                wsAndGraphQlFrames = emptyList(),
                tracerEvents = emptyList(),
                ja4SelfTestReport = null
            )
        }
        val rotated = prof.rotateSyntheticIdentity(rotateFingerprint = true)
        viewModelScope.launch {
            if (prof.isEphemeralBurner) {
                repository.deleteProfile(prof.id)
                val fallback = profiles.value.firstOrNull { !it.isEphemeralBurner } ?: rotated.copy(isEphemeralBurner = false)
                updateTab(tab.id) { it.copy(url = "about:newtab", title = "New Tab", profileId = fallback.id) }
                _uiState.update { it.copy(activeProfileId = fallback.id) }
                geckoController.recreateSessionForProfile(tab.id, fallback, "about:newtab", false)
                pushExtensionSync(overrideProfile = fallback)
            } else {
                repository.saveProfile(rotated)
                updateTab(tab.id) { it.copy(url = "about:newtab", title = "New Tab") }
                geckoController.recreateSessionForProfile(tab.id, rotated, "about:newtab", tab.desktopMode)
                pushExtensionSync(overrideProfile = rotated)
            }
            postStatusMessage("PANIC SHRED COMPLETE: container wiped & synthetic IDs rotated")
        }
    }

    fun runProxyGeoLock(draft: ContainerProfile, onUpdated: (ContainerProfile) -> Unit) {
        _uiState.update { it.copy(isGeoLockRunning = true, geoLockStatusMessage = "Probing exit IP & geo coordinates…") }
        viewModelScope.launch {
            ProxyDiagnosticsClient.probeExitGeo(draft).fold(
                onSuccess = { geo ->
                    val suggestedCarrier = ProxyDiagnosticsClient.suggestCarrierForCountry(geo.countryCode)
                    val carrierAligned = if (suggestedCarrier != null && !draft.carrierCountryIso.equals(geo.countryCode, true)) {
                        draft.withTelecomCarrierPreset(suggestedCarrier, rotateFingerprint = false)
                    } else {
                        draft
                    }
                    val locked = carrierAligned.copy(
                        timezoneId = geo.timezoneId,
                        geoSpoofEnabled = true,
                        geoLatitude = geo.latitude,
                        geoLongitude = geo.longitude,
                        geoCityLabel = "${geo.city}, ${geo.countryCode.uppercase()}",
                        lastProxyExitIp = geo.exitIp,
                        lastProxyExitSummary = "${geo.exitIp} • ${geo.city}, ${geo.countryCode.uppercase()} • ${geo.ispOrAsn}"
                    )
                    repository.saveProfile(locked)
                    pushExtensionSync(overrideProfile = locked)
                    onUpdated(locked)
                    _uiState.update {
                        it.copy(
                            isGeoLockRunning = false,
                            geoLockStatusMessage = "Geo-Locked -> ${geo.exitIp} (${geo.city}, ${geo.timezoneId})"
                        )
                    }
                    postStatusMessage("Geo-Locked container to ${geo.city}, ${geo.countryCode.uppercase()} (${geo.timezoneId})")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeoLockRunning = false,
                            geoLockStatusMessage = err.message ?: "Geo-Lock probe failed"
                        )
                    }
                }
            )
        }
    }

    fun runJa4SelfTest(draft: ContainerProfile) {
        _uiState.update {
            it.copy(
                isJa4TestRunning = true,
                ja4ErrorMessage = "",
                ja4SelfTestReport = null
            )
        }
        viewModelScope.launch {
            ProxyDiagnosticsClient.runJa4AndLeakSelfTest(draft).fold(
                onSuccess = { report ->
                    _uiState.update {
                        it.copy(
                            isJa4TestRunning = false,
                            ja4SelfTestReport = report,
                            ja4ErrorMessage = ""
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isJa4TestRunning = false,
                            ja4ErrorMessage = err.message ?: "JA4 self-test failed"
                        )
                    }
                }
            )
        }
    }

    // --- ProxMint Premium Residential Proxies Integration ---
    fun syncProxMintAccount(draft: ContainerProfile, onUpdated: (ContainerProfile) -> Unit) {
        _uiState.update {
            it.copy(
                isProxMintBusy = true,
                proxMintErrorMessage = "",
                proxMintStatusMessage = "Syncing ProxMint account & residential packs…"
            )
        }
        viewModelScope.launch {
            val acctResult = ProxMintApiClient.fetchAccountSnapshot()
            val usageResult = ProxMintApiClient.fetchUsageSummary()
            acctResult.fold(
                onSuccess = { snapshot ->
                    val primary = snapshot.products.firstOrNull { it.username.isNotBlank() } ?: snapshot.products.firstOrNull()
                    var nextProfile = draft
                    if (primary != null && primary.username.isNotBlank()) {
                        nextProfile = ProxMintGatewayBuilder.applyToProfile(
                            profile = draft,
                            protocol = if (draft.proxyProtocol == ProxyProtocol.SOCKS5) ProxyProtocol.SOCKS5 else ProxyProtocol.HTTP,
                            baseUsername = primary.username,
                            password = primary.password.ifBlank { draft.proxyPassword },
                            gatewayHost = primary.gatewayHost
                        )
                        repository.saveProfile(nextProfile)
                        pushExtensionSync(overrideProfile = nextProfile)
                        onUpdated(nextProfile)
                    }
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintAccount = snapshot,
                            proxMintUsage = usageResult.getOrNull(),
                            proxMintStatusMessage = if (primary != null && primary.username.isNotBlank()) {
                                "Synced ${primary.name} -> ${nextProfile.proxyHost}:${nextProfile.proxyPort}"
                            } else {
                                snapshot.summary
                            },
                            proxMintErrorMessage = ""
                        )
                    }
                    postStatusMessage("ProxMint residential account synced")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintStatusMessage = "",
                            proxMintErrorMessage = err.message ?: "ProxMint API sync failed"
                        )
                    }
                }
            )
        }
    }

    fun testProxMintConnection(draft: ContainerProfile) {
        _uiState.update {
            it.copy(
                isProxMintBusy = true,
                proxMintErrorMessage = "",
                proxMintCheckResult = null,
                proxMintStatusMessage = "Testing ProxMint residential exit…"
            )
        }
        viewModelScope.launch {
            val result = if (draft.proxyProtocol != ProxyProtocol.NONE && draft.proxyHost.isNotBlank() && draft.proxyUsername.isNotBlank()) {
                ProxMintApiClient.testDirectGatewayConnection(draft)
            } else {
                ProxMintApiClient.runApiConnectivityCheck()
            }
            result.fold(
                onSuccess = { check ->
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintCheckResult = check,
                            proxMintStatusMessage = "",
                            proxMintErrorMessage = ""
                        )
                    }
                    postStatusMessage("ProxMint exit verified: ${check.exitIp} (${check.latencyMs}ms)")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintStatusMessage = "",
                            proxMintErrorMessage = err.message ?: "ProxMint connectivity check failed"
                        )
                    }
                }
            )
        }
    }

    fun generateProxMintLines(draft: ContainerProfile) {
        _uiState.update {
            it.copy(
                isProxMintBusy = true,
                proxMintErrorMessage = "",
                proxMintStatusMessage = "Generating targeted ProxMint lines via API…"
            )
        }
        viewModelScope.launch {
            ProxMintApiClient.generateProxiesViaApi(
                protocol = if (draft.proxyProtocol == ProxyProtocol.SOCKS5) ProxyProtocol.SOCKS5 else ProxyProtocol.HTTP,
                countryCode = draft.proxMintCountryCode,
                state = draft.proxMintState,
                city = draft.proxMintCity,
                zip = draft.proxMintZip,
                asn = draft.proxMintAsn,
                sessionMode = draft.proxMintSessionMode,
                stickyTtlMinutes = draft.proxMintStickyTtlMinutes,
                count = 5
            ).fold(
                onSuccess = { lines ->
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintGeneratedLines = lines,
                            proxMintStatusMessage = "Generated ${lines.size} ProxMint residential line(s)",
                            proxMintErrorMessage = ""
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isProxMintBusy = false,
                            proxMintStatusMessage = "",
                            proxMintErrorMessage = err.message ?: "ProxMint generator API failed"
                        )
                    }
                }
            )
        }
    }

    fun rotateProxMintStickySession(draft: ContainerProfile, onUpdated: (ContainerProfile) -> Unit) {
        val rotated = when (draft.proxMintSessionMode) {
            ProxMintSessionMode.STICKY_PORT -> ProxMintGatewayBuilder.applyToProfile(
                profile = draft,
                stickyPort = ProxMintGatewayBuilder.generateFreshStickyPort()
            )
            else -> ProxMintGatewayBuilder.applyToProfile(
                profile = draft,
                sessionMode = ProxMintSessionMode.STICKY_USERNAME,
                sessionId = ProxMintGatewayBuilder.generateFreshSessionId()
            )
        }
        onUpdated(rotated)
        viewModelScope.launch {
            repository.saveProfile(rotated)
            pushExtensionSync(overrideProfile = rotated)
            _uiState.update {
                it.copy(
                    proxMintStatusMessage = if (rotated.proxMintSessionMode == ProxMintSessionMode.STICKY_PORT) {
                        "Rotated ProxMint sticky port -> :${rotated.proxMintStickyPort}"
                    } else {
                        "Rotated ProxMint sticky session -> #${rotated.proxMintStickySessionId}"
                    }
                )
            }
            postStatusMessage("Rotated ProxMint residential IP session")
        }
    }

    fun applyProxMintProfile(updated: ContainerProfile) {
        viewModelScope.launch {
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
        }
    }

    // --- Miraket Network: DNS-over-HTTPS Probe & Live WebRTC Leak Test ---
    fun probeDnsResolver(
        resolver: DnsResolverPreset,
        dohEnabled: Boolean,
        customNextDnsId: String = ""
    ) {
        _uiState.update { it.copy(isDnsProbeRunning = true, dnsProbeResult = null) }
        viewModelScope.launch {
            val result = MiraketNetworkDiagnostics.probeDnsResolver(
                resolver = resolver,
                dohEnabled = dohEnabled,
                customNextDnsId = customNextDnsId
            )
            _uiState.update { it.copy(isDnsProbeRunning = false, dnsProbeResult = result) }
            postStatusMessage("${resolver.name}: ${if (result.reachable) "${result.latencyMs}ms" else "unreachable"}")
        }
    }

    fun runWebRtcLeakTest(draft: ContainerProfile = activeProfile()) {
        _uiState.update { it.copy(isWebRtcTestRunning = true) }
        // Trigger live in-page ICE candidate probe in GeckoView extension if a page is loaded
        geckoController.postExtensionCommand(JSONObject().put("type", "RUN_WEBRTC_LEAK_TEST"))
        viewModelScope.launch {
            val report = MiraketNetworkDiagnostics.runNativeWebRtcLeakAudit(
                profile = draft,
                rawIceCandidates = emptyList(),
                blockedByPolicy = draft.webrtcPolicy == WebRtcPolicy.DISABLED
            )
            _uiState.update { it.copy(isWebRtcTestRunning = false, webRtcLeakReport = report) }
            postStatusMessage("WebRTC Test: ${report.verdict.label}")
        }
    }

    // --- Experimental #6: Human-Cadence Traffic Shaping Actions ---
    fun toggleHumanCadenceShaping(enabled: Boolean, draftProfile: ContainerProfile? = null) {
        val base = draftProfile ?: activeProfile()
        val updated = base.copy(humanCadenceShapingEnabled = enabled)
        viewModelScope.launch {
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
            postStatusMessage(
                if (enabled) "Experimental Human-Cadence Traffic Shaping enabled (${updated.trafficShapingMood.label})"
                else "Experimental Human-Cadence Traffic Shaping disabled"
            )
        }
    }

    fun upsertSiteTrafficShapingOverride(rawDomain: String, mode: TrafficShapingMode) {
        val clean = DeceptionEngine.normalizeDomain(rawDomain)
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.saveSiteTrafficShapingOverride(
                SiteTrafficShapingOverrideEntity(domainPattern = clean, modeName = mode.name)
            )
            pushExtensionSync()
            postStatusMessage("Traffic shaping for $clean -> ${mode.label}")
        }
    }

    fun removeSiteTrafficShapingOverride(id: Int) {
        viewModelScope.launch {
            repository.removeSiteTrafficShapingOverride(id)
            pushExtensionSync()
        }
    }

    // --- Experimental #12: Consent-Aware API Degradation Actions ---
    fun toggleConsentApiDegradation(enabled: Boolean, draftProfile: ContainerProfile? = null) {
        val base = draftProfile ?: activeProfile()
        val updated = base.copy(consentApiDegradationEnabled = enabled)
        viewModelScope.launch {
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
            postStatusMessage(
                if (enabled) "Experimental Consent-Aware API Degradation enabled (coherent stubs active)"
                else "Experimental Consent-Aware API Degradation disabled"
            )
        }
    }

    fun dismissPendingApiConsentPrompt() {
        val pending = _uiState.value.pendingApiConsentPrompt
        _uiState.update { it.copy(pendingApiConsentPrompt = null) }
        if (pending != null && pending.isHardPrompt) {
            geckoController.postExtensionCommand(
                JSONObject()
                    .put("type", "API_CONSENT_DECISION")
                    .put("requestId", pending.requestId)
                    .put("domain", pending.domain)
                    .put("capability", pending.capability.name)
                    .put("decision", ApiConsentDecision.BLOCKED.name)
            )
        }
    }

    fun resolveApiConsentPrompt(prompt: PendingApiConsentPrompt, decision: ApiConsentDecision) {
        val prof = activeProfile()
        val personaTag = "${prof.mobileDevicePreset.displayName} • ${prof.webglRenderer}"
        val audit = ApiConsentAuditEvent(
            domain = prompt.domain,
            capability = prompt.capability,
            decision = decision,
            note = if (decision == ApiConsentDecision.ALWAYS_ALLOW) {
                "Persisted per-site consent (bounded to active persona)"
            } else {
                "Recorded ${decision.label}"
            },
            personaSeedTag = personaTag
        )
        _uiState.update { st ->
            st.copy(
                pendingApiConsentPrompt = null,
                apiConsentAuditLog = (listOf(audit) + st.apiConsentAuditLog).take(100)
            )
        }
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "API_CONSENT_DECISION")
                .put("requestId", prompt.requestId)
                .put("domain", prompt.domain)
                .put("capability", prompt.capability.name)
                .put("decision", decision.name)
        )
        viewModelScope.launch {
            repository.saveSiteApiPermission(
                SiteApiPermissionEntity(
                    domain = prompt.domain,
                    capabilityName = prompt.capability.name,
                    decisionName = decision.name,
                    probeCount = prompt.probeCount,
                    personaSeedTag = personaTag,
                    consentEventNote = audit.note
                )
            )
            pushExtensionSync()
            postStatusMessage("${prompt.domain}: ${prompt.capability.label} -> ${decision.label}")
        }
    }

    fun revokeSiteApiPermission(id: Int) {
        viewModelScope.launch {
            repository.removeSiteApiPermission(id)
            pushExtensionSync()
            postStatusMessage("Revoked site API permission -> reverted to persona stub")
        }
    }

    fun addDomainShieldRule(
        domainPattern: String,
        relaxCanvasWebgl: Boolean,
        relaxFonts: Boolean,
        relaxTiming: Boolean,
        relaxClipboard: Boolean,
        relaxWebRtc: Boolean
    ) {
        val cleaned = domainPattern.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            repository.saveDomainShieldRule(
                DomainShieldRuleEntity(
                    domainPattern = cleaned,
                    relaxCanvasWebgl = relaxCanvasWebgl,
                    relaxFonts = relaxFonts,
                    relaxTiming = relaxTiming,
                    relaxClipboard = relaxClipboard,
                    relaxWebRtc = relaxWebRtc
                )
            )
            pushExtensionSync()
            postStatusMessage("Saved Per-Domain Shield override for $cleaned")
        }
    }

    fun removeDomainShieldRule(id: Int) {
        viewModelScope.launch {
            repository.removeDomainShieldRule(id)
            pushExtensionSync()
        }
    }

    // --- Layered Polymorphic Deception Engine Actions (Reversible + Per-Site Overrides + Auto-Freeze) ---
    fun setDeceptionLevel(level: DeceptionLevel, draftProfile: ContainerProfile? = null) {
        val base = draftProfile ?: activeProfile()
        val oldContextId = base.contextId
        val updated = base.withDeceptionLevelReversible(level)
        if (updated.contextId != oldContextId) {
            geckoController.shredContainerContext(oldContextId)
        }
        val activeHost = DeceptionEngine.normalizeDomain(_uiState.value.activeTab?.url.orEmpty()).ifBlank { "global.container" }
        val seedTag = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = updated.vaultSeedFingerprint,
            domain = activeHost,
            effectiveLevel = level,
            timeDriftMinutes = updated.aggressiveTimeDriftMinutes
        )
        val tier = when (level) {
            DeceptionLevel.OFF -> DeceptionTier.TIER_0
            DeceptionLevel.STANDARD -> DeceptionTier.TIER_1
            DeceptionLevel.AGGRESSIVE -> DeceptionTier.TIER_2
        }
        val event = DeceptionAuditEvent(
            domain = activeHost,
            tier = tier,
            trackerClass = TrackerClass.FIRST_PARTY,
            isHoneypotHit = false,
            action = "Deception Level -> ${level.label}",
            explanation = "Switched cleanly to ${level.label} with rotated isolated container context (${updated.contextId}) to prevent identity bleed.",
            personaSeedTag = seedTag
        )
        _uiState.update { st ->
            st.copy(deceptionAuditLog = (listOf(event) + st.deceptionAuditLog).take(120))
        }
        viewModelScope.launch {
            repository.saveProfile(updated)
            val tab = _uiState.value.activeTab
            if (tab != null && updated.contextId != oldContextId) {
                geckoController.recreateSessionForProfile(tab.id, updated, tab.url, tab.desktopMode)
            }
            pushExtensionSync(overrideProfile = updated)
            postStatusMessage("Deception Level set to ${level.label} (isolated context rotated)")
        }
    }

    fun upsertSiteDeceptionOverride(
        rawDomain: String,
        policy: SiteDeceptionPolicy,
        reason: String = ""
    ) {
        val cleanDomain = DeceptionEngine.normalizeDomain(rawDomain)
        if (cleanDomain.isBlank()) return
        val prof = activeProfile()
        val seedTag = DeceptionEngine.deriveSitePersonaSeed(
            containerVaultSeed = prof.vaultSeedFingerprint,
            domain = cleanDomain,
            effectiveLevel = when (policy) {
                SiteDeceptionPolicy.PIN_FROZEN -> DeceptionLevel.OFF
                SiteDeceptionPolicy.FORCE_STANDARD -> DeceptionLevel.STANDARD
                SiteDeceptionPolicy.FORCE_AGGRESSIVE -> DeceptionLevel.AGGRESSIVE
            }
        )
        val effectiveReason = reason.ifBlank {
            when (policy) {
                SiteDeceptionPolicy.PIN_FROZEN -> "Pinned Frozen Persona (Banking / Checkout Stability)"
                SiteDeceptionPolicy.FORCE_STANDARD -> "Forced Standard Per-Site Chimeric Persona"
                SiteDeceptionPolicy.FORCE_AGGRESSIVE -> "Forced Aggressive Deception (Research / Shopping)"
            }
        }
        val entity = SiteDeceptionOverrideEntity(
            domainPattern = cleanDomain,
            policyName = policy.name,
            pinnedSeedTag = seedTag,
            reason = effectiveReason,
            isAutoFrozen = false
        )
        val audit = DeceptionAuditEvent(
            domain = cleanDomain,
            tier = DeceptionTier.OVERRIDE,
            trackerClass = TrackerClass.FIRST_PARTY,
            isHoneypotHit = false,
            action = "Per-Site Override: ${policy.shortBadge}",
            explanation = "$effectiveReason (seed #$seedTag)",
            personaSeedTag = seedTag
        )
        _uiState.update { st ->
            st.copy(deceptionAuditLog = (listOf(audit) + st.deceptionAuditLog).take(120))
        }
        viewModelScope.launch {
            repository.saveSiteDeceptionOverride(entity)
            pushExtensionSync()
            postStatusMessage("Per-site override saved: $cleanDomain -> ${policy.label}")
        }
    }

    fun removeSiteDeceptionOverride(id: Int) {
        viewModelScope.launch {
            repository.removeSiteDeceptionOverride(id)
            pushExtensionSync()
            postStatusMessage("Removed per-site deception override")
        }
    }

    fun triggerExplainableAutoFreeze(rawDomain: String, reason: String) {
        val prof = activeProfile()
        val (overrideEntity, auditEvent) = DeceptionEngine.buildAutoFreezeArtifacts(
            profile = prof,
            domain = rawDomain,
            triggerReason = reason
        )
        val incrementLabBreakage = prof.labExperimentalUnlocked && (
            prof.labGradientAdversarialMorphEnabled ||
                prof.labP2pSeedPoolEnabled ||
                prof.labGraphFusionAttackEnabled
            )
        _uiState.update { st ->
            st.copy(
                deceptionAuditLog = (listOf(auditEvent) + st.deceptionAuditLog).take(120),
                labBreakageCount = if (incrementLabBreakage) st.labBreakageCount + 1 else st.labBreakageCount
            )
        }
        viewModelScope.launch {
            repository.saveSiteDeceptionOverride(overrideEntity)
            pushExtensionSync()
            postStatusMessage("Auto-Froze ${overrideEntity.domainPattern}: $reason")
        }
    }

    fun clearDeceptionAuditLog() {
        _uiState.update { it.copy(deceptionAuditLog = emptyList()) }
    }

    fun togglePolymorphicDeceptionExperimental(enabled: Boolean, draftProfile: ContainerProfile? = null) {
        val base = draftProfile ?: activeProfile()
        val updated = base.copy(polymorphicDeceptionEnabled = enabled)
        viewModelScope.launch {
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
            postStatusMessage(
                if (enabled) "Experimental Polymorphic Deception enabled (${updated.deceptionLevel.label})"
                else "Experimental Polymorphic Deception disabled"
            )
        }
    }

    // --- CookieBot Session History & Cookie Warm-Up ---
    fun toggleCookieBot(
        enabled: Boolean,
        persona: CookieBotPersona? = null,
        draftProfile: ContainerProfile? = null
    ) {
        val base = draftProfile ?: activeProfile()
        val targetPersona = persona ?: base.cookieBotPersona
        if (enabled) {
            runCookieBotSessionWarmup(targetPersona, base.copy(cookieBotEnabled = true))
        } else {
            val updated = base.copy(cookieBotEnabled = false, cookieBotPersonaName = targetPersona.name)
            viewModelScope.launch {
                repository.saveProfile(updated)
                pushExtensionSync(overrideProfile = updated)
                postStatusMessage("CookieBot disabled for ${updated.name}")
            }
        }
    }

    fun runCookieBotSessionWarmup(
        persona: CookieBotPersona? = null,
        draftProfile: ContainerProfile? = null
    ) {
        val base = draftProfile ?: activeProfile()
        val targetPersona = persona ?: base.cookieBotPersona
        val generatedHistory = CookieBotEngine.buildSessionHistoryEntries(base, targetPersona)
        val updated = base.copy(
            cookieBotEnabled = true,
            cookieBotPersonaName = targetPersona.name,
            cookieBotSeededCount = base.cookieBotSeededCount + generatedHistory.size
        )
        viewModelScope.launch {
            repository.insertHistoryEntries(generatedHistory)
            repository.saveProfile(updated)
            pushExtensionSync(overrideProfile = updated)
            geckoController.postExtensionCommand(
                JSONObject()
                    .put("type", "SEED_COOKIEBOT_FOOTPRINT")
                    .put("persona", targetPersona.name)
                    .put("visitCount", generatedHistory.size)
            )
            postStatusMessage("CookieBot populated ${generatedHistory.size} ${targetPersona.label} history visits into session")
        }
    }

    // --- Main Browser Settings (Full Mobile Browser Capabilities, No Desktop Mode) & History ---
    fun toggleSettingsOverlay(show: Boolean) {
        _uiState.update { it.copy(showSettingsOverlay = show) }
    }

    fun toggleHistoryDialog(show: Boolean) {
        _uiState.update { it.copy(showHistoryDialog = show) }
    }

    fun updateBrowserSettings(transform: (BrowserSettingsEntity) -> BrowserSettingsEntity) {
        val next = transform(_browserSettings.value).copy(id = 1)
        _browserSettings.value = next
        geckoController.applyDnsOverHttpsSettings(
            enabled = next.dnsOverHttpsEnabled,
            resolver = next.selectedDnsResolver,
            customNextDnsProfileId = next.customNextDnsProfileId
        )
        viewModelScope.launch {
            repository.saveBrowserSettings(next)
            pushExtensionSync(overrideSettings = next)
        }
    }

    fun removeHistoryEntry(id: Int) {
        viewModelScope.launch { repository.removeHistoryEntry(id) }
    }

    fun clearBrowsingData(
        clearHistory: Boolean,
        clearCookiesAndStorage: Boolean,
        clearTelemetryLogs: Boolean
    ) {
        viewModelScope.launch {
            if (clearHistory) {
                repository.clearAllHistory()
            }
            if (clearCookiesAndStorage) {
                geckoController.shredContainerContext(activeProfile().contextId)
            }
            if (clearTelemetryLogs) {
                _uiState.update {
                    it.copy(
                        networkLogs = emptyList(),
                        consoleLogs = emptyList(),
                        tripwireEvents = emptyList(),
                        deceptionAuditLog = emptyList()
                    )
                }
            }
            postStatusMessage("Selected browsing data cleared")
        }
    }

    fun toggleBundleDialog(show: Boolean) {
        _uiState.update { it.copy(showBundleDialog = show, bundleStatusMessage = "") }
    }

    fun exportProfileBundleToUri(uri: Uri, passphrase: String) {
        val prof = activeProfile()
        val rules = domainShieldRules.value
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val res = PrivacyOpSecEngine.exportEncryptedBundle(prof, rules, passphrase)
            res.fold(
                onSuccess = { jsonText ->
                    val writeRes = runCatching {
                        app.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsonText.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: throw IllegalStateException("Unable to open destination file")
                    }
                    withContext(Dispatchers.Main) {
                        writeRes.fold(
                            onSuccess = {
                                _uiState.update { it.copy(bundleStatusMessage = "Exported AES-256-GCM bundle for '${prof.name}'") }
                                postStatusMessage("Encrypted .chameleon bundle exported")
                            },
                            onFailure = { err ->
                                _uiState.update { it.copy(bundleStatusMessage = "Export write error: ${err.message}") }
                            }
                        )
                    }
                },
                onFailure = { err ->
                    withContext(Dispatchers.Main) {
                        _uiState.update { it.copy(bundleStatusMessage = err.message ?: "Encryption failed") }
                    }
                }
            )
        }
    }

    fun importProfileBundleFromUri(uri: Uri, passphrase: String) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val rawText = runCatching {
                app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to read selected file")
            }
            rawText.fold(
                onSuccess = { content ->
                    PrivacyOpSecEngine.importEncryptedBundle(content, passphrase).fold(
                        onSuccess = { payload ->
                            val imported = payload.profile.copy(
                                id = UUID.randomUUID().toString(),
                                contextId = "ctx_imp_${UUID.randomUUID().toString().take(8)}",
                                isEphemeralBurner = false
                            )
                            repository.saveProfile(imported)
                            payload.domainShieldRules.forEach { rule ->
                                repository.saveDomainShieldRule(rule.copy(id = 0))
                            }
                            withContext(Dispatchers.Main) {
                                switchActiveTabProfile(imported)
                                _uiState.update {
                                    it.copy(
                                        showBundleDialog = false,
                                        bundleStatusMessage = "Imported '${imported.name}'"
                                    )
                                }
                                postStatusMessage("Imported encrypted container '${imported.name}' + ${payload.domainShieldRules.size} shield rule(s)")
                            }
                        },
                        onFailure = { err ->
                            withContext(Dispatchers.Main) {
                                _uiState.update { it.copy(bundleStatusMessage = "Decrypt failed: ${err.message ?: "wrong passphrase or invalid file"}") }
                            }
                        }
                    )
                },
                onFailure = { err ->
                    withContext(Dispatchers.Main) {
                        _uiState.update { it.copy(bundleStatusMessage = "Read failed: ${err.message}") }
                    }
                }
            )
        }
    }

    // --- DevTools Actions ---
    fun toggleDomPicker(enabled: Boolean) {
        _uiState.update { it.copy(isDomPickerActive = enabled) }
        geckoController.postExtensionCommand(
            JSONObject().put("type", "TOGGLE_PICKER").put("enabled", enabled)
        )
    }

    fun updateSelectedDomStyle(styleKey: String, styleValue: String, attrKey: String = "", attrValue: String = "") {
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "UPDATE_ELEMENT_STYLE")
                .put("styleKey", styleKey)
                .put("styleValue", styleValue)
                .put("attrKey", attrKey)
                .put("attrValue", attrValue)
        )
    }

    fun evaluateConsoleJs(code: String) {
        if (code.isBlank()) return
        appendConsoleLog(ConsoleLogEntry(level = "REPL", message = "> $code"))
        geckoController.postExtensionCommand(
            JSONObject().put("type", "EVAL_JS").put("code", code)
        )
    }

    fun clearConsoleLogs() {
        _uiState.update { it.copy(consoleLogs = emptyList()) }
    }

    fun clearNetworkLogs() {
        _uiState.update { it.copy(networkLogs = emptyList(), wsAndGraphQlFrames = emptyList()) }
    }

    fun toggleUserscriptEnabled(script: UserscriptEntity) {
        viewModelScope.launch {
            repository.saveUserscript(script.copy(enabled = !script.enabled))
            pushExtensionSync()
        }
    }

    fun addCustomUserscript(name: String, code: String) {
        if (name.isBlank() || code.isBlank()) return
        viewModelScope.launch {
            repository.saveUserscript(
                UserscriptEntity(name = name.trim(), description = "Custom developer snippet", code = code, enabled = true)
            )
            pushExtensionSync()
        }
    }

    fun requestStorageSnapshot() {
        geckoController.postExtensionCommand(JSONObject().put("type", "REQUEST_STORAGE_SNAPSHOT"))
    }

    fun mutatePageStorage(scope: String, action: String, key: String = "", value: String = "") {
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "MUTATE_STORAGE")
                .put("scope", scope)
                .put("action", action)
                .put("key", key)
                .put("value", value)
        )
    }

    fun requestReconAndSources() {
        geckoController.postExtensionCommand(JSONObject().put("type", "REQUEST_RECON_AND_SOURCES"))
    }

    fun deMinifyScript(script: SourceScriptEntry) {
        _uiState.update { it.copy(unpackedSourceMap = null) }
        viewModelScope.launch(Dispatchers.Default) {
            val formatted = JsFormatterAndSourceMap.beautifyJavaScript(script.rawCode)
            _uiState.update { it.copy(beautifiedCodePreview = formatted) }
        }
        if (script.sourceMapUrl.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                val res = HttpRepeaterEngine.executeRequest("GET", script.sourceMapUrl, "", "")
                if (res.isSuccess) {
                    val snap = res.getOrThrow()
                    JsFormatterAndSourceMap.unpackSourceMapJson(snap.body).onSuccess { unpacked ->
                        _uiState.update { it.copy(unpackedSourceMap = unpacked) }
                    }
                } else {
                    geckoController.postExtensionCommand(
                        JSONObject()
                            .put("type", "FETCH_SOURCEMAP")
                            .put("url", script.sourceMapUrl)
                    )
                }
            }
        }
    }

    // --- Pentest & Authorized Security Actions ---
    fun toggleHttpIntercept(enabled: Boolean) {
        _uiState.update { it.copy(isInterceptEnabled = enabled) }
        pushExtensionSync(overrideIntercept = enabled)
    }

    fun resolveInterceptedRequest(requestId: String, action: String, editedHeadersText: String? = null) {
        resolveMitmIntercept(requestId, action, editedHeadersText, redirectUrl = null)
    }

    fun resolveMitmIntercept(
        requestId: String,
        action: String,
        editedHeadersText: String? = null,
        redirectUrl: String? = null
    ) {
        val pausedItem = _uiState.value.interceptQueue.firstOrNull { it.requestId == requestId }
        val cmd = JSONObject()
            .put("type", "INTERCEPT_DECISION")
            .put("requestId", requestId)
            .put("action", action)
        if (!editedHeadersText.isNullOrBlank()) {
            val map = HttpRepeaterEngine.parseHeadersBlock(editedHeadersText)
            cmd.put("editedHeaders", JSONObject(map))
        }
        val cleanRedirect = redirectUrl?.trim().orEmpty()
        if (cleanRedirect.isNotBlank()) {
            cmd.put("redirectUrl", cleanRedirect)
        }
        geckoController.postExtensionCommand(cmd)
        val flowEv = if (pausedItem != null) {
            MitmFlowEvent(
                direction = "BREAKPOINT",
                method = pausedItem.method,
                url = pausedItem.url,
                ruleOrAction = action,
                detail = when {
                    action == "DROP" -> "Dropped request at MITM breakpoint"
                    cleanRedirect.isNotBlank() -> "Redirected -> $cleanRedirect"
                    !editedHeadersText.isNullOrBlank() -> "Forwarded with modified headers"
                    else -> "Forwarded unmodified"
                }
            )
        } else null
        _uiState.update { st ->
            st.copy(
                interceptQueue = st.interceptQueue.filterNot { it.requestId == requestId },
                mitmFlowEvents = if (flowEv != null) (listOf(flowEv) + st.mitmFlowEvents).take(160) else st.mitmFlowEvents
            )
        }
    }

    fun sendPausedInterceptToRepeater(item: InterceptedRequestItem) {
        val hdrText = item.headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }
        val newRep = RepeaterSessionTab(
            label = "MITM #${_uiState.value.repeaterTabs.size + 1}",
            method = item.method,
            url = item.url,
            headersText = hdrText,
            bodyText = item.bodyPreview
        )
        _uiState.update {
            it.copy(
                repeaterTabs = it.repeaterTabs + newRep,
                activeRepeaterTabId = newRep.id,
                workbenchMode = WorkbenchMode.PENTEST
            )
        }
        postStatusMessage("Sent paused ${item.method} request to Repeater ${newRep.label}")
    }

    fun toggleMitmRulesEngine(enabled: Boolean) {
        _uiState.update { it.copy(isMitmRulesEnabled = enabled) }
        pushExtensionSync()
        postStatusMessage(if (enabled) "MITM Auto-Tamper Rules Engine enabled (in-scope tabs)" else "MITM Auto-Tamper Rules Engine paused")
    }

    fun toggleMitmRule(ruleId: String) {
        _uiState.update { st ->
            st.copy(
                mitmRules = st.mitmRules.map { r ->
                    if (r.id == ruleId) r.copy(enabled = !r.enabled) else r
                }
            )
        }
        pushExtensionSync()
    }

    fun addMitmRule(
        name: String,
        stage: MitmRuleStage,
        hostFilter: String,
        matchKey: String,
        replacementValue: String
    ) {
        if (matchKey.isBlank()) return
        val rule = MitmTamperRule(
            name = name.trim().ifBlank { "${stage.directionBadge}: ${matchKey.take(20)}" },
            enabled = true,
            stage = stage,
            hostFilter = hostFilter.trim().ifBlank { "*" },
            matchKeyOrPattern = matchKey.trim(),
            replacementValue = replacementValue.trim()
        )
        _uiState.update { st -> st.copy(mitmRules = listOf(rule) + st.mitmRules) }
        pushExtensionSync()
        postStatusMessage("Added MITM rule: ${rule.name}")
    }

    fun removeMitmRule(ruleId: String) {
        _uiState.update { st -> st.copy(mitmRules = st.mitmRules.filterNot { it.id == ruleId }) }
        pushExtensionSync()
    }

    fun clearMitmFlowLog() {
        _uiState.update { it.copy(mitmFlowEvents = emptyList()) }
    }

    // --- Pentest Automatic Secret, Credential & Endpoint Finder ---
    fun toggleAutoSecretFinder(enabled: Boolean) {
        _uiState.update { it.copy(autoSecretFinderEnabled = enabled) }
        pushExtensionSync()
        if (enabled) {
            requestReconAndSources()
        }
        postStatusMessage(
            if (enabled) "Automatic Secret & Endpoint Finder active while browsing"
            else "Automatic Secret & Endpoint Finder paused"
        )
    }

    fun clearSecretFinderLog() {
        _uiState.update { it.copy(secretFinderEntries = emptyList()) }
    }

    fun sendDiscoveredEndpointToRepeater(rawMatched: String) {
        val activeUrl = _uiState.value.activeTab?.url.orEmpty()
        val resolvedUrl = when {
            rawMatched.startsWith("http://", true) || rawMatched.startsWith("https://", true) -> rawMatched
            rawMatched.startsWith("ws://", true) -> "http://" + rawMatched.removePrefix("ws://")
            rawMatched.startsWith("wss://", true) -> "https://" + rawMatched.removePrefix("wss://")
            rawMatched.startsWith("/") && (activeUrl.startsWith("http://") || activeUrl.startsWith("https://")) -> {
                val origin = runCatching {
                    val u = Uri.parse(activeUrl)
                    "${u.scheme}://${u.authority}"
                }.getOrDefault("http://127.0.0.1:${loopbackServer.port}")
                "$origin$rawMatched"
            }
            else -> "http://127.0.0.1:${loopbackServer.port}/api/echo?endpoint=${Uri.encode(rawMatched)}"
        }
        val newRep = RepeaterSessionTab(
            label = "Endpoint #${_uiState.value.repeaterTabs.size + 1}",
            method = "GET",
            url = resolvedUrl
        )
        _uiState.update {
            it.copy(
                repeaterTabs = it.repeaterTabs + newRep,
                activeRepeaterTabId = newRep.id,
                workbenchMode = WorkbenchMode.PENTEST
            )
        }
        postStatusMessage("Loaded discovered endpoint in Repeater: ${resolvedUrl.take(44)}")
    }

    private fun mergeAutoLoggedSecrets(found: List<AutoLoggedSecretEntry>) {
        if (found.isEmpty()) return
        _uiState.update { st ->
            val existingKeys = st.secretFinderEntries.mapTo(HashSet()) { it.dedupKey }
            val fresh = found.filter { existingKeys.add(it.dedupKey) }
            if (fresh.isEmpty()) st
            else st.copy(secretFinderEntries = (fresh + st.secretFinderEntries).take(300))
        }
    }

    fun sendNetworkEntryToRepeater(entry: NetworkLogEntry) {
        val hdrText = entry.requestHeaders.entries.joinToString("\n") { "${it.key}: ${it.value}" }
        val newRep = RepeaterSessionTab(
            label = "Req #${_uiState.value.repeaterTabs.size + 1}",
            method = entry.method,
            url = entry.url,
            headersText = hdrText,
            bodyText = entry.requestBody
        )
        _uiState.update {
            it.copy(
                repeaterTabs = it.repeaterTabs + newRep,
                activeRepeaterTabId = newRep.id,
                workbenchMode = WorkbenchMode.PENTEST
            )
        }
        postStatusMessage("Copied ${entry.method} request to Repeater ${newRep.label}")
    }

    fun addRepeaterTab() {
        val next = RepeaterSessionTab(
            label = "Req #${_uiState.value.repeaterTabs.size + 1}",
            url = "http://127.0.0.1:${loopbackServer.port}/api/echo?probe=beta"
        )
        _uiState.update { it.copy(repeaterTabs = it.repeaterTabs + next, activeRepeaterTabId = next.id) }
    }

    fun selectRepeaterTab(id: String) {
        _uiState.update { it.copy(activeRepeaterTabId = id) }
    }

    fun updateActiveRepeaterDraft(method: String, url: String, headersText: String, bodyText: String) {
        val activeId = _uiState.value.activeRepeaterTabId
        _uiState.update { st ->
            st.copy(
                repeaterTabs = st.repeaterTabs.map { tab ->
                    if (tab.id == activeId) {
                        tab.copy(method = method, url = url, headersText = headersText, bodyText = bodyText)
                    } else tab
                }
            )
        }
    }

    fun executeActiveRepeaterRequest(pinAsBaseline: Boolean = false) {
        val st = _uiState.value
        val rep = st.repeaterTabs.firstOrNull { it.id == st.activeRepeaterTabId } ?: st.repeaterTabs.firstOrNull() ?: return
        if (!HttpRepeaterEngine.isUrlInAuthorizedScope(rep.url, scopeRules.value)) {
            _uiState.update { s ->
                s.copy(
                    repeaterTabs = s.repeaterTabs.map {
                        if (it.id == rep.id) it.copy(errorMessage = "Blocked: Host not in Authorized Scope Allowlist. Add domain in Scope tab first.") else it
                    }
                )
            }
            return
        }

        _uiState.update { s ->
            s.copy(
                repeaterTabs = s.repeaterTabs.map {
                    if (it.id == rep.id) it.copy(isSending = true, errorMessage = null) else it
                }
            )
        }

        viewModelScope.launch {
            val res = HttpRepeaterEngine.executeRequest(
                method = rep.method,
                url = rep.url,
                headersBlock = rep.headersText,
                bodyText = rep.bodyText,
                profile = activeProfile()
            )
            _uiState.update { s ->
                s.copy(
                    repeaterTabs = s.repeaterTabs.map { item ->
                        if (item.id != rep.id) return@map item
                        res.fold(
                            onSuccess = { snap ->
                                val base = if (pinAsBaseline || item.baselineResponse == null) snap else item.baselineResponse
                                val diff = HttpRepeaterEngine.computeDiff(base, snap)
                                item.copy(
                                    isSending = false,
                                    baselineResponse = base,
                                    latestResponse = snap,
                                    diffSummary = diff,
                                    errorMessage = null
                                )
                            },
                            onFailure = { err ->
                                item.copy(isSending = false, errorMessage = err.message ?: "Request failed")
                            }
                        )
                    }
                )
            }
        }
    }

    fun updateCanaryToken(token: String) {
        _uiState.update { it.copy(canaryToken = token) }
        pushExtensionSync()
    }

    fun addScopeDomain(hostPattern: String, notes: String) {
        if (hostPattern.isBlank()) return
        viewModelScope.launch {
            repository.addScopeRule(hostPattern, notes.ifBlank { "User Authorized Target" })
            pushExtensionSync()
        }
    }

    fun removeScopeDomain(id: Int) {
        viewModelScope.launch {
            repository.removeScopeRule(id)
            pushExtensionSync()
        }
    }

    fun updateOastDomain(domain: String) {
        _uiState.update { it.copy(oastDomain = domain.trim()) }
    }

    fun updateMinConfidenceThreshold(threshold: Int) {
        _uiState.update { it.copy(minConfidenceThreshold = threshold.coerceIn(50, 95)) }
    }

    fun runActiveSecurityScan(customUrl: String? = null) {
        val tabUrl = _uiState.value.activeTab?.url.orEmpty()
        val target = customUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: if (tabUrl.startsWith("http://") || tabUrl.startsWith("https://")) tabUrl else loopbackServer.testLabUrl

        _uiState.update {
            it.copy(
                isActiveScanRunning = true,
                activeScanProgress = "Starting scope-locked proof scan on $target…"
            )
        }

        viewModelScope.launch {
            val rules = scopeRules.value
            val result = ActiveVulnerabilityScanner.runAuthorizedScan(
                targetUrl = target,
                scopeRules = rules,
                oastDomain = _uiState.value.oastDomain,
                onProgress = { msg ->
                    _uiState.update { it.copy(activeScanProgress = msg) }
                }
            )
            result.onSuccess { scanRes ->
                latestAuditUrl = target
                latestActiveFindings = scanRes.confirmedFindings
                latestActiveSuppressedFps = scanRes.suppressedFalsePositives
                latestActiveCompleted = true
                latestActiveSummary = scanRes.summaryLine
                latestTlsSummary = scanRes.tlsSummary
                latestDnsSummary = scanRes.dnsEmailSummary
                rebuildAuditReport(target)
                _uiState.update {
                    it.copy(
                        isActiveScanRunning = false,
                        activeScanProgress = scanRes.summaryLine
                    )
                }
                postStatusMessage("Active scan complete: ${scanRes.summaryLine}")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isActiveScanRunning = false,
                        activeScanProgress = err.message ?: "Scan blocked by scope guardrails"
                    )
                }
                postStatusMessage(err.message ?: "Active scan blocked")
            }
        }
    }

    private fun rebuildAuditReport(urlOverride: String = latestAuditUrl) {
        val effectiveUrl = urlOverride.ifBlank { _uiState.value.activeTab?.url.orEmpty() }
        if (effectiveUrl.isBlank()) return
        val st = _uiState.value
        val report = PassiveSecurityScanner.auditPage(
            url = effectiveUrl,
            responseHeaders = latestMainFrameHeaders,
            hasMixedContent = latestHasMixedContent,
            missingSriCount = latestMissingSriCount,
            clientSideCookiesCount = latestClientCookiesCount,
            sourceScripts = st.sourceScripts,
            runtimeThreats = st.clientRuntimeThreats,
            domSinkAlerts = st.domSinkAlerts,
            hasPasswordOrCheckoutForm = latestHasSensitiveForm,
            hasCsrfTokenInForms = latestHasCsrfToken,
            hasWebAuthnReference = latestHasWebAuthn,
            extraActiveFindings = latestActiveFindings,
            extraSuppressedFps = latestActiveSuppressedFps,
            activeScanCompleted = latestActiveCompleted,
            activeScanSummary = latestActiveSummary,
            tlsSummary = latestTlsSummary,
            dnsEmailSummary = latestDnsSummary
        )
        val activeId = st.activeTabId
        _uiState.update { current ->
            current.copy(
                securityAuditReport = report,
                tabs = current.tabs.map { if (it.id == activeId) it.copy(securityGrade = report.grade) else it }
            )
        }
    }

    fun runBoundaryProbes(targetUrl: String, paramName: String) {
        _uiState.update { it.copy(boundaryProbeStatus = "Running 7 benign boundary probes…") }
        viewModelScope.launch {
            HttpRepeaterEngine.runAuthorizedBoundaryProbes(targetUrl, paramName, scopeRules.value)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            boundaryProbeResults = list,
                            boundaryProbeStatus = "Completed ${list.size} boundary checks."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            boundaryProbeResults = emptyList(),
                            boundaryProbeStatus = err.message ?: "Probe blocked"
                        )
                    }
                }
        }
    }

    fun runEncoderTransform(input: String, op: TransformOperation, secret: String = "") {
        val out = CryptoEncoderWorkbench.transform(input, op, secret)
        _uiState.update {
            it.copy(
                encoderInput = input,
                encoderOutput = out,
                jwtAuditResult = if (input.count { c -> c == '.' } == 2) CryptoEncoderWorkbench.inspectJwt(input) else it.jwtAuditResult
            )
        }
    }

    fun inspectJwtToken(token: String) {
        _uiState.update {
            it.copy(encoderInput = token, jwtAuditResult = CryptoEncoderWorkbench.inspectJwt(token))
        }
    }

    // --- Chamera (ChameleonCam) Virtual MediaStream Actions ---
    fun updateChameraConfig(transform: (ChameraConfig) -> ChameraConfig) {
        val next = transform(_uiState.value.chameraConfig)
        _uiState.update { it.copy(chameraConfig = next) }
        pushExtensionSync(overrideChamera = next)
        scheduleNativeChameraImageDwellIfNeeded(next)
    }

    private fun scheduleNativeChameraImageDwellIfNeeded(cfg: ChameraConfig) {
        chameraNativeImageDwellJob?.cancel()
        chameraNativeImageDwellJob = null
        // When a live webpage stream is active (activeStreamCount > 0), content.js drives the in-page
        // image dwell timer and reports CHAMERA_CHAIN_INDEX_CHANGED. When previewing natively with
        // activeStreamCount == 0, drive the back-to-back image timer here so native preview chains too.
        if (
            cfg.isMultiItemChainActive() &&
            cfg.activeStreamCount == 0 &&
            cfg.sourceType == ChameraSourceType.STATIC_IMAGE &&
            cfg.playbackState == ChameraPlaybackState.PLAYING &&
            !cfg.isFrozen
        ) {
            val item = cfg.chainedItems.getOrNull(cfg.activeChainIndex)
            val holdSec = (item?.imageDurationSec ?: cfg.defaultImageHoldSeconds).coerceIn(1, 120)
            val expectedIndex = cfg.activeChainIndex
            val expectedId = item?.id.orEmpty()
            chameraNativeImageDwellJob = viewModelScope.launch {
                delay(holdSec * 1000L)
                val cur = _uiState.value.chameraConfig
                if (
                    cur.isMultiItemChainActive() &&
                    cur.activeStreamCount == 0 &&
                    cur.activeChainIndex == expectedIndex &&
                    cur.chainedItems.getOrNull(cur.activeChainIndex)?.id == expectedId &&
                    cur.playbackState == ChameraPlaybackState.PLAYING &&
                    !cur.isFrozen
                ) {
                    advanceChameraChainNext(fromAutoAdvance = true)
                }
            }
        }
    }

    fun syncChameraToHostCamera(facingMode: String = _uiState.value.chameraConfig.facingMode) {
        val probed = HostCameraSpecProber.probe(getApplication())
        updateChameraConfig { old ->
            old.copy(
                hostFrontCamera = probed.frontCamera,
                hostBackCamera = probed.backCamera,
                hostCameraProbed = probed.hardwareProbed,
                detectedHostCameraCount = probed.detectedPhysicalCameraCount
            ).withHostCameraMatched(facingMode)
        }
    }

    /**
     * Switches between Front ("user") and Rear ("environment") lenses inside the exact same
     * Chamera viewer without resetting loaded image/MP4 media or interrupting playback.
     */
    fun switchChameraLens(
        facingMode: String,
        reason: String = "Manual flip",
        autoSwitched: Boolean = false
    ) {
        updateChameraConfig { old ->
            old.switchLensPreservingViewer(
                targetFacingMode = facingMode,
                reason = reason,
                autoSwitched = autoSwitched
            )
        }
    }

    fun playChamera() {
        updateChameraConfig { old ->
            val safeSource = if (old.sourceType == ChameraSourceType.PHYSICAL_PASS) {
                when {
                    old.mediaMimeType == "video/mp4" && old.mediaUriString.isNotBlank() -> ChameraSourceType.VIDEO_LOOP
                    old.mediaMimeType.startsWith("image/") && old.mediaUriString.isNotBlank() -> ChameraSourceType.STATIC_IMAGE
                    else -> ChameraSourceType.SYNTH_SMPTE
                }
            } else old.sourceType
            old.copy(
                isArmed = true,
                exclusiveCameraLock = true,
                sourceType = safeSource,
                playbackState = ChameraPlaybackState.PLAYING,
                isFrozen = false,
                isVideoPlaying = true
            )
        }
    }

    fun pauseChamera() {
        updateChameraConfig {
            it.copy(
                playbackState = ChameraPlaybackState.PAUSED,
                isFrozen = true,
                isVideoPlaying = false
            )
        }
    }

    fun stopChamera() {
        updateChameraConfig {
            it.copy(
                playbackState = ChameraPlaybackState.STOPPED,
                stopEpoch = it.stopEpoch + 1,
                isFrozen = false,
                isVideoPlaying = false,
                videoSeekPercent = 0f
            )
        }
    }

    fun clearChameraLiveApiEvents() {
        _uiState.update { it.copy(chameraLiveApiEvents = emptyList()) }
    }

    private data class ProcessedChameraAsset(
        val chainItem: ChameraChainItem,
        val rawSourceUri: Uri,
        val servedUri: Uri,
        val servedMime: String,
        val previewBitmap: ImageBitmap?,
        val enhancementSummary: String,
        val metadataSummary: String,
        val panZoom: Float,
        val panOffX: Float,
        val panOffY: Float,
        val panStatus: String
    )

    private fun processPickedChameraUri(
        uri: Uri,
        itemId: String,
        snapshotConfig: ChameraConfig,
        snapshotProfile: ContainerProfile
    ): ProcessedChameraAsset? {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val rawMime = runCatching { app.contentResolver.getType(uri) }.getOrNull()
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected_media"
        runCatching {
            app.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
        }

        val resolvedMime = ChameraConfig.resolveSupportedMimeType(rawMime, displayName)
            ?: snapshotConfig.mediaMimeType.takeIf { it.isNotBlank() }
            ?: return null

        val isVideo = resolvedMime == "video/mp4"
        val ext = when (resolvedMime) {
            "image/png" -> "png"
            "video/mp4" -> "mp4"
            else -> "jpg"
        }

        val rawCachedFile = File(app.cacheDir, "chamera_raw_${itemId}.$ext")
        val copiedOk = runCatching {
            val srcFile = if (uri.scheme == "file") uri.path?.let(::File) else null
            if (srcFile != null && srcFile.exists() && srcFile.canonicalPath == rawCachedFile.canonicalPath) {
                true
            } else {
                openUriInputStream(uri)?.use { input ->
                    FileOutputStream(rawCachedFile).use { out ->
                        input.copyTo(out, bufferSize = 32_768)
                    }
                } != null
            }
        }.getOrDefault(false)

        val rawSourceUri = if (copiedOk && rawCachedFile.exists() && rawCachedFile.length() > 0L) {
            Uri.fromFile(rawCachedFile)
        } else {
            uri
        }

        val (targetW, targetH) = ChameraMetadataAndPacketEngine.resolveTargetDimensions(snapshotConfig)
        var compactDataUrl = ""
        var decodedImgBitmap: ImageBitmap? = null
        var enhancementSummary = ""
        var metadataSummary = ""
        var panZoom = snapshotConfig.adaptivePanTargetZoom
        var panOffX = snapshotConfig.adaptivePanTargetX
        var panOffY = snapshotConfig.adaptivePanTargetY
        var panStatus = snapshotConfig.adaptivePanStatus
        var servedUri = rawSourceUri
        var servedMime = resolvedMime

        if (!isVideo) {
            val (_, rawBmp) = decodeAndNormalizeImage(rawSourceUri, resolvedMime)
            if (rawBmp != null) {
                var workingBmp = rawBmp
                if (snapshotConfig.autoResolutionAndLightingBoost) {
                    val (enhancedBmp, enhSum) = ChameraMetadataAndPacketEngine.enhanceAndUpscaleBitmapForLegibility(
                        source = workingBmp,
                        targetWidth = targetW,
                        targetHeight = targetH,
                        sharpenStrength = snapshotConfig.textLegibilitySharpenStrength
                    )
                    workingBmp = enhancedBmp
                    enhancementSummary = enhSum
                } else {
                    enhancementSummary = "Raw ${workingBmp.width}x${workingBmp.height} (Auto Boost off)"
                }

                val panDecision = ChameraMetadataAndPacketEngine.analyzeAdaptivePanTarget(
                    bitmap = workingBmp,
                    maxZoomExcursion = snapshotConfig.adaptivePanRange
                )
                panZoom = panDecision.targetZoomMultiplier
                panOffX = panDecision.targetPanX
                panOffY = panDecision.targetPanY
                panStatus = panDecision.actionLabel

                if (snapshotConfig.autoMatchDeviceMetadataAndAspect) {
                    workingBmp = ChameraMetadataAndPacketEngine.conformBitmapToTargetAspectAndDistortion(
                        source = workingBmp,
                        targetWidth = targetW,
                        targetHeight = targetH,
                        fitMode = snapshotConfig.fitMode,
                        k1 = snapshotConfig.lensDistortionK1,
                        k2 = snapshotConfig.lensDistortionK2,
                        applyMicroVignette = snapshotConfig.lensChromaticMicroVignette
                    )
                    val normalizedJpeg = File(app.cacheDir, "chamera_norm_${itemId}.jpg")
                    metadataSummary = ChameraMetadataAndPacketEngine.writeNormalizedJpegWithDeviceExif(
                        conformedBitmap = workingBmp,
                        destJpegFile = normalizedJpeg,
                        config = snapshotConfig,
                        profile = snapshotProfile
                    )
                    if (normalizedJpeg.exists() && normalizedJpeg.length() > 0L) {
                        servedUri = Uri.fromFile(normalizedJpeg)
                        servedMime = "image/jpeg"
                    }
                } else {
                    metadataSummary = "Original aspect (${workingBmp.width}x${workingBmp.height}) preserved"
                }

                val bos = ByteArrayOutputStream()
                workingBmp.compress(Bitmap.CompressFormat.JPEG, 92, bos)
                compactDataUrl = "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
                decodedImgBitmap = workingBmp.asImageBitmap()
            }
        } else {
            var frameBmp = extractMp4PreviewFrame(rawSourceUri)
            if (frameBmp != null) {
                val panDecision = ChameraMetadataAndPacketEngine.analyzeAdaptivePanTarget(
                    bitmap = frameBmp,
                    maxZoomExcursion = snapshotConfig.adaptivePanRange
                )
                panZoom = panDecision.targetZoomMultiplier
                panOffX = panDecision.targetPanX
                panOffY = panDecision.targetPanY
                panStatus = panDecision.actionLabel

                if (snapshotConfig.autoResolutionAndLightingBoost) {
                    val (enhFrame, enhSum) = ChameraMetadataAndPacketEngine.enhanceAndUpscaleBitmapForLegibility(
                        source = frameBmp,
                        targetWidth = targetW,
                        targetHeight = targetH,
                        sharpenStrength = snapshotConfig.textLegibilitySharpenStrength
                    )
                    frameBmp = enhFrame
                    enhancementSummary = "Live Video Super-Canvas + $enhSum"
                } else {
                    enhancementSummary = "Native MP4 stream (${frameBmp.width}x${frameBmp.height})"
                }

                if (snapshotConfig.autoMatchDeviceMetadataAndAspect) {
                    frameBmp = ChameraMetadataAndPacketEngine.conformBitmapToTargetAspectAndDistortion(
                        source = frameBmp,
                        targetWidth = targetW,
                        targetHeight = targetH,
                        fitMode = snapshotConfig.fitMode,
                        k1 = snapshotConfig.lensDistortionK1,
                        k2 = snapshotConfig.lensDistortionK2,
                        applyMicroVignette = snapshotConfig.lensChromaticMicroVignette
                    )
                }
                decodedImgBitmap = frameBmp.asImageBitmap()
            } else if (snapshotConfig.autoResolutionAndLightingBoost) {
                enhancementSummary = "Live Video Super-Canvas HD Upscale + Adaptive Low-Light & Text Sharpening"
            }
            metadataSummary = ChameraMetadataAndPacketEngine.buildNormalizedVideoMetadataSummary(
                context = app,
                videoUri = rawSourceUri,
                config = snapshotConfig,
                profile = snapshotProfile
            )
        }

        loopbackServer.startIfNeeded()
        loopbackServer.registerChainAsset(itemId, servedUri, servedMime)
        val chainUrl = loopbackServer.chainMediaLoopbackUrl(itemId)

        val chainItem = ChameraChainItem(
            id = itemId,
            displayName = displayName,
            mimeType = resolvedMime,
            cachedUriString = rawSourceUri.toString(),
            loopbackUrl = chainUrl,
            imageDataUrl = compactDataUrl,
            imageDurationSec = snapshotConfig.defaultImageHoldSeconds.coerceIn(1, 120)
        )
        return ProcessedChameraAsset(
            chainItem = chainItem,
            rawSourceUri = rawSourceUri,
            servedUri = servedUri,
            servedMime = servedMime,
            previewBitmap = decodedImgBitmap,
            enhancementSummary = enhancementSummary,
            metadataSummary = metadataSummary,
            panZoom = panZoom,
            panOffX = panOffX,
            panOffY = panOffY,
            panStatus = panStatus
        )
    }

    fun reapplyChameraDeviceMetadata() {
        val currentCfg = _uiState.value.chameraConfig
        if (currentCfg.chainedItems.size > 1) {
            val uris = currentCfg.chainedItems.mapNotNull { item ->
                item.cachedUriString.takeIf { it.isNotBlank() }?.let(Uri::parse)
            }
            if (uris.isNotEmpty()) {
                onChameraMultipleMediaPicked(uris, appendToChain = false)
                return
            }
        }
        val rawUriStr = currentCfg.mediaUriString
        if (rawUriStr.isBlank()) {
            val (tw, th) = ChameraMetadataAndPacketEngine.resolveTargetDimensions(currentCfg)
            val (mk, md) = ChameraMetadataAndPacketEngine.resolveEffectiveCameraIdentity(activeProfile())
            val gpsTag = currentCfg.parsedGpsCoordinates()?.let { (lat, lon) ->
                String.format(java.util.Locale.US, "GPS %.5f, %.5f", lat, lon)
            } ?: "GPS Stripped"
            val summary = "${currentCfg.sourceType.label} • ${tw}x${th} • $mk $md • ${currentCfg.sensorType.shortBadge} • ${currentCfg.targetFps}fps • $gpsTag"
            updateChameraConfig {
                it.copy(lastNormalizedMetadataSummary = summary)
            }
            postStatusMessage("Synced Chamera camera specs & GPS metadata profile")
            return
        }
        onChameraMediaPicked(Uri.parse(rawUriStr))
    }

    fun onChameraMediaPicked(uri: Uri) {
        val snapshotConfig = _uiState.value.chameraConfig
        val snapshotProfile = activeProfile()

        viewModelScope.launch(Dispatchers.IO) {
            val itemId = "single_" + UUID.randomUUID().toString().replace("-", "").take(10)
            val processed = processPickedChameraUri(
                uri = uri,
                itemId = itemId,
                snapshotConfig = snapshotConfig,
                snapshotProfile = snapshotProfile
            )
            if (processed == null) {
                withContext(Dispatchers.Main) {
                    postStatusMessage("Unsupported format. Select .jpg, .jpeg, .png, or .mp4.")
                }
                return@launch
            }

            loopbackServer.updateMediaAsset(processed.servedUri, processed.servedMime)
            val item = processed.chainItem
            val isVideo = item.isVideo

            withContext(Dispatchers.Main) {
                _chameraPreviewBitmap.value = processed.previewBitmap
                updateChameraConfig { old ->
                    val updatedChain = if (old.chainedItems.size <= 1) {
                        listOf(item)
                    } else {
                        val safeIdx = old.activeChainIndex.coerceIn(0, old.chainedItems.lastIndex)
                        old.chainedItems.mapIndexed { idx, existing -> if (idx == safeIdx) item else existing }
                    }
                    val activeIdx = if (old.chainedItems.size <= 1) 0 else old.activeChainIndex.coerceIn(0, updatedChain.lastIndex)
                    old.copy(
                        isArmed = true,
                        exclusiveCameraLock = true,
                        sourceType = if (isVideo) ChameraSourceType.VIDEO_LOOP else ChameraSourceType.STATIC_IMAGE,
                        playbackState = ChameraPlaybackState.PLAYING,
                        mediaUriString = processed.rawSourceUri.toString(),
                        mediaDisplayName = item.displayName,
                        mediaMimeType = item.mimeType,
                        loopbackMediaUrl = item.loopbackUrl,
                        imageDataUrl = item.imageDataUrl,
                        chainedItems = updatedChain,
                        activeChainIndex = activeIdx,
                        isFrozen = false,
                        isVideoPlaying = true,
                        videoSeekPercent = -1f,
                        lastEnhancementSummary = processed.enhancementSummary,
                        lastNormalizedMetadataSummary = processed.metadataSummary,
                        adaptivePanTargetZoom = processed.panZoom,
                        adaptivePanTargetX = processed.panOffX,
                        adaptivePanTargetY = processed.panOffY,
                        adaptivePanStatus = processed.panStatus
                    )
                }
                postStatusMessage("Chamera ready (${if (isVideo) "MP4" else "Image"}): ${item.displayName}")
            }
        }
    }

    /**
     * Multi-file MP4 and Image (.jpg, .jpeg, .png) back-to-back chaining loader.
     * Can be invoked before or during an active live camera session without dropping active streams.
     */
    fun onChameraMultipleMediaPicked(uris: List<Uri>, appendToChain: Boolean = true) {
        if (uris.isEmpty()) return
        val snapshotConfig = _uiState.value.chameraConfig
        val snapshotProfile = activeProfile()

        viewModelScope.launch(Dispatchers.IO) {
            val processedList = mutableListOf<ProcessedChameraAsset>()
            uris.forEachIndexed { idx, uri ->
                val itemId = "chain_${System.currentTimeMillis()}_${idx}_" +
                    UUID.randomUUID().toString().replace("-", "").take(6)
                val res = processPickedChameraUri(
                    uri = uri,
                    itemId = itemId,
                    snapshotConfig = snapshotConfig,
                    snapshotProfile = snapshotProfile
                )
                if (res != null) {
                    processedList += res
                }
            }

            if (processedList.isEmpty()) {
                withContext(Dispatchers.Main) {
                    postStatusMessage("No supported media found. Select .mp4, .jpg, .jpeg, or .png files.")
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                val old = _uiState.value.chameraConfig
                val baseExisting = if (appendToChain) old.chainedItems else {
                    loopbackServer.clearChainAssets()
                    processedList.forEach { p ->
                        loopbackServer.registerChainAsset(p.chainItem.id, p.servedUri, p.servedMime)
                    }
                    emptyList()
                }
                val newChain = baseExisting + processedList.map { it.chainItem }
                val keepCurrentPlaying = appendToChain &&
                    baseExisting.isNotEmpty() &&
                    (old.sourceType == ChameraSourceType.VIDEO_LOOP || old.sourceType == ChameraSourceType.STATIC_IMAGE)
                val targetIndex = if (keepCurrentPlaying) {
                    old.activeChainIndex.coerceIn(0, newChain.lastIndex)
                } else {
                    0
                }

                val activeProcessed = if (!keepCurrentPlaying) {
                    processedList.first()
                } else {
                    null
                }

                if (activeProcessed != null) {
                    loopbackServer.updateMediaAsset(activeProcessed.servedUri, activeProcessed.servedMime)
                    _chameraPreviewBitmap.value = activeProcessed.previewBitmap
                }

                updateChameraConfig { cur ->
                    val merged = cur.copy(
                        isArmed = true,
                        exclusiveCameraLock = true,
                        chainedItems = newChain,
                        chainPlaybackEnabled = true,
                        playbackState = ChameraPlaybackState.PLAYING,
                        isFrozen = false,
                        isVideoPlaying = true,
                        lastEnhancementSummary = activeProcessed?.enhancementSummary ?: cur.lastEnhancementSummary,
                        lastNormalizedMetadataSummary = activeProcessed?.metadataSummary ?: cur.lastNormalizedMetadataSummary,
                        adaptivePanTargetZoom = activeProcessed?.panZoom ?: cur.adaptivePanTargetZoom,
                        adaptivePanTargetX = activeProcessed?.panOffX ?: cur.adaptivePanTargetX,
                        adaptivePanTargetY = activeProcessed?.panOffY ?: cur.adaptivePanTargetY,
                        adaptivePanStatus = activeProcessed?.panStatus ?: cur.adaptivePanStatus
                    )
                    merged.withActivatedChainItem(targetIndex)
                }
                postStatusMessage("Chamera chain ready: ${newChain.size} item(s) queued back-to-back")
            }
        }
    }

    private fun refreshNativePreviewForChainItem(item: ChameraChainItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val rawUri = runCatching { Uri.parse(item.cachedUriString) }.getOrNull() ?: return@launch
            loopbackServer.updateMediaAsset(rawUri, item.mimeType)
            val bmp = if (item.isVideo) {
                extractMp4PreviewFrame(rawUri)?.asImageBitmap()
            } else {
                decodeAndNormalizeImage(rawUri, item.mimeType).second?.asImageBitmap()
            }
            if (bmp != null) {
                withContext(Dispatchers.Main) {
                    _chameraPreviewBitmap.value = bmp
                }
            }
        }
    }

    fun selectChameraChainItem(index: Int) {
        val cfg = _uiState.value.chameraConfig
        if (cfg.chainedItems.isEmpty()) return
        val safeIdx = index.coerceIn(0, cfg.chainedItems.lastIndex)
        val targetItem = cfg.chainedItems[safeIdx]
        updateChameraConfig { old ->
            old.copy(playbackState = ChameraPlaybackState.PLAYING, isFrozen = false, isVideoPlaying = true)
                .withActivatedChainItem(safeIdx)
        }
        refreshNativePreviewForChainItem(targetItem)
    }

    fun advanceChameraChainNext(fromAutoAdvance: Boolean = false) {
        val cfg = _uiState.value.chameraConfig
        if (cfg.chainedItems.size <= 1) return
        val nextIdx = cfg.activeChainIndex + 1
        if (nextIdx > cfg.chainedItems.lastIndex) {
            if (cfg.loopChainSequence || !fromAutoAdvance) {
                selectChameraChainItem(0)
            } else {
                pauseChamera()
            }
        } else {
            selectChameraChainItem(nextIdx)
        }
    }

    fun previousChameraChainItem() {
        val cfg = _uiState.value.chameraConfig
        if (cfg.chainedItems.size <= 1) return
        val prevIdx = if (cfg.activeChainIndex - 1 < 0) cfg.chainedItems.lastIndex else cfg.activeChainIndex - 1
        selectChameraChainItem(prevIdx)
    }

    fun removeChameraChainItem(itemId: String) {
        val cfg = _uiState.value.chameraConfig
        val idxToRemove = cfg.chainedItems.indexOfFirst { it.id == itemId }
        if (idxToRemove < 0) return
        loopbackServer.removeChainAsset(itemId)
        val remaining = cfg.chainedItems.filterNot { it.id == itemId }
        if (remaining.isEmpty()) {
            updateChameraConfig { old ->
                old.copy(
                    chainedItems = emptyList(),
                    activeChainIndex = 0,
                    sourceType = ChameraSourceType.SYNTH_SMPTE,
                    mediaDisplayName = "No file selected (.jpg, .jpeg, .png, .mp4)",
                    mediaUriString = "",
                    imageDataUrl = "",
                    loopbackMediaUrl = ""
                )
            }
            _chameraPreviewBitmap.value = null
            return
        }
        val nextIdx = when {
            idxToRemove < cfg.activeChainIndex -> (cfg.activeChainIndex - 1).coerceAtLeast(0)
            else -> cfg.activeChainIndex.coerceIn(0, remaining.lastIndex)
        }
        val nextActive = remaining[nextIdx]
        updateChameraConfig { old ->
            old.copy(chainedItems = remaining).withActivatedChainItem(nextIdx)
        }
        refreshNativePreviewForChainItem(nextActive)
    }

    fun moveChameraChainItem(fromIndex: Int, toIndex: Int) {
        val cfg = _uiState.value.chameraConfig
        val list = cfg.chainedItems.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val activeId = list.getOrNull(cfg.activeChainIndex)?.id
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val newActiveIdx = list.indexOfFirst { it.id == activeId }.takeIf { it >= 0 } ?: 0
        updateChameraConfig { old ->
            old.copy(chainedItems = list, activeChainIndex = newActiveIdx)
        }
    }

    fun clearChameraChain() {
        loopbackServer.clearChainAssets()
        _chameraPreviewBitmap.value = null
        updateChameraConfig { old ->
            old.copy(
                chainedItems = emptyList(),
                activeChainIndex = 0,
                sourceType = ChameraSourceType.SYNTH_SMPTE,
                mediaDisplayName = "No file selected (.jpg, .jpeg, .png, .mp4)",
                mediaUriString = "",
                imageDataUrl = "",
                loopbackMediaUrl = ""
            )
        }
        postStatusMessage("Cleared Chamera chained media queue")
    }

    fun setChameraDefaultImageHoldSeconds(seconds: Int) {
        val safeSec = seconds.coerceIn(1, 120)
        updateChameraConfig { old ->
            old.copy(
                defaultImageHoldSeconds = safeSec,
                chainedItems = old.chainedItems.map { item ->
                    if (item.isVideo) item else item.copy(imageDurationSec = safeSec)
                }
            )
        }
    }

    private fun openUriInputStream(uri: Uri): java.io.InputStream? {
        val app = getApplication<Application>()
        return if (uri.scheme == "file") {
            val p = uri.path ?: return null
            java.io.FileInputStream(File(p))
        } else {
            app.contentResolver.openInputStream(uri)
        }
    }

    private fun decodeAndNormalizeImage(uri: Uri, mime: String): Pair<String, Bitmap?> {
        return runCatching {
            val rawBytes = openUriInputStream(uri)?.use { it.readBytes() } ?: return "" to null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 1440 || opts.outHeight / sample > 1440) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return "" to null

            // Apply EXIF orientation for .jpg / .jpeg images
            if (mime == "image/jpeg") {
                val rotation = runCatching {
                    val exif = ExifInterface(ByteArrayInputStream(rawBytes))
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
                if (rotation != 0f) {
                    val matrix = Matrix().apply { postRotate(rotation) }
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                }
            }

            val bos = ByteArrayOutputStream()
            val isPng = mime == "image/png"
            if (isPng) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            } else {
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, bos)
            }
            val prefix = if (isPng) "data:image/png;base64," else "data:image/jpeg;base64,"
            val dataUrl = prefix + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            dataUrl to bmp
        }.getOrDefault("" to null)
    }

    private fun extractMp4PreviewFrame(uri: Uri): Bitmap? {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(getApplication(), uri)
                }
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun postStatusMessage(msg: String) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    private fun pushExtensionSync(
        overrideProfile: ContainerProfile? = null,
        overrideChamera: ChameraConfig? = null,
        overrideIntercept: Boolean? = null,
        overrideSettings: BrowserSettingsEntity? = null
    ) {
        val st = _uiState.value
        geckoController.syncStateToExtension(
            profile = overrideProfile ?: activeProfile(),
            chamera = overrideChamera ?: st.chameraConfig,
            interceptEnabled = overrideIntercept ?: st.isInterceptEnabled,
            canaryToken = st.canaryToken,
            scopeRules = scopeRules.value,
            userscripts = userscripts.value,
            domainShieldRules = domainShieldRules.value,
            siteDeceptionOverrides = siteDeceptionOverrides.value,
            siteApiPermissions = siteApiPermissions.value,
            siteTrafficShapingOverrides = siteTrafficShapingOverrides.value,
            browserSettings = overrideSettings ?: browserSettings.value,
            mitmRulesEnabled = st.isMitmRulesEnabled,
            mitmRules = st.mitmRules,
            autoSecretFinderEnabled = st.autoSecretFinderEnabled
        )
    }

    private fun updateTab(tabId: String, updater: (BrowserTab) -> BrowserTab) {
        _uiState.update { st ->
            st.copy(tabs = st.tabs.map { if (it.id == tabId) updater(it) else it })
        }
    }

    private fun appendConsoleLog(entry: ConsoleLogEntry) {
        _uiState.update { st ->
            st.copy(consoleLogs = (st.consoleLogs + entry).takeLast(200))
        }
    }

    // --- GeckoBridgeListener Callbacks ---
    override fun onTabUrlChanged(tabId: String, url: String) {
        updateTab(tabId) { it.copy(url = url) }
    }

    override fun onTabTitleChanged(tabId: String, title: String) {
        updateTab(tabId) { it.copy(title = title) }
    }

    override fun onTabProgress(tabId: String, progress: Int, isLoading: Boolean) {
        updateTab(tabId) { it.copy(progress = progress, isLoading = isLoading) }
    }

    override fun onTabNavigationState(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        updateTab(tabId) { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    override fun onTabSecurityChanged(tabId: String, isSecure: Boolean) {
        updateTab(tabId) { it.copy(isSecure = isSecure) }
    }

    override fun onHardwareMediaPermissionRequested(onResult: (Boolean) -> Unit) {
        val handler = permissionRequester
        if (handler != null) handler(onResult) else onResult(false)
    }

    override fun onWebPromptRequested(prompt: WebPromptRequest) {
        _uiState.update { it.copy(activeWebPrompt = prompt) }
    }

    override fun onTabProcessRecovered(tabId: String, reason: String) {
        postStatusMessage("Tab recovered: $reason")
    }

    override fun onNewSessionRequested(parentTabId: String, uri: String): GeckoSession? {
        val parentTab = _uiState.value.tabs.firstOrNull { it.id == parentTabId } ?: _uiState.value.activeTab
        val profileId = parentTab?.profileId ?: activeProfile().id
        val profile = profiles.value.firstOrNull { it.id == profileId } ?: activeProfile()
        val newTab = BrowserTab(
            title = uri.removePrefix("https://").removePrefix("http://").take(36).ifBlank { "New Window" },
            url = uri.ifBlank { "about:blank" },
            profileId = profile.id
        )
        val newSession = geckoController.createSessionForNewWindow(newTab.id, profile)
        _uiState.update { st ->
            st.copy(
                tabs = st.tabs + newTab,
                activeTabId = newTab.id,
                activeProfileId = profile.id
            )
        }
        pushExtensionSync(overrideProfile = profile)
        return newSession
    }

    override fun onExtensionTelemetry(message: JSONObject) {
        when (message.optString("type")) {
            "BRIDGE_READY" -> pushExtensionSync()

            "CONSOLE_EVENT" -> {
                appendConsoleLog(
                    ConsoleLogEntry(
                        level = message.optString("level", "LOG"),
                        message = message.optString("message", "")
                    )
                )
            }

            "NETWORK_LOG" -> {
                val entry = NetworkLogEntry(
                    requestId = message.optString("requestId"),
                    method = message.optString("method", "GET"),
                    url = message.optString("url"),
                    statusCode = message.optInt("statusCode", 200),
                    resourceType = message.optString("resourceType", "xhr"),
                    mimeType = message.optString("mimeType", ""),
                    durationMs = message.optLong("durationMs", 1L),
                    requestHeaders = jsonToMap(message.optJSONObject("requestHeaders")),
                    responseHeaders = jsonToMap(message.optJSONObject("responseHeaders")),
                    requestBody = message.optString("requestBody", ""),
                    isGraphQl = message.optBoolean("isGraphQl", false),
                    graphQlOperation = message.optString("graphQlOperation", ""),
                    graphQlVariables = message.optString("graphQlVariables", ""),
                    wasIntercepted = message.optBoolean("wasIntercepted", false)
                )
                _uiState.update { st ->
                    val chamera = st.chameraConfig
                    val extraChameraEvent = if (
                        chamera.isArmed &&
                        chamera.activeStreamCount > 0 &&
                        chamera.liveApiObserverEnabled &&
                        !entry.url.contains("127.0.0.1")
                    ) {
                        ChameraLiveApiEvent(
                            category = "LIVE_NETWORK",
                            apiOrMethod = "${entry.method} [${entry.statusCode}]",
                            endpointOrTarget = entry.url.take(96),
                            payloadSummary = "${entry.resourceType.uppercase()} (${entry.durationMs}ms)",
                            wasMutated = entry.wasIntercepted,
                            mutationDetail = if (entry.wasIntercepted) "Intercepted / mutated during active feed" else ""
                        )
                    } else null

                    st.copy(
                        networkLogs = (listOf(entry) + st.networkLogs).take(180),
                        chameraLiveApiEvents = if (extraChameraEvent != null) {
                            (listOf(extraChameraEvent) + st.chameraLiveApiEvents).take(160)
                        } else st.chameraLiveApiEvents
                    )
                }
                if (_uiState.value.autoSecretFinderEnabled) {
                    val discovered = SecretEndpointFinderEngine.scanNetworkEntry(
                        entry = entry,
                        activePageUrl = _uiState.value.activeTab?.url.orEmpty()
                    )
                    mergeAutoLoggedSecrets(discovered)
                }
            }

            "MAIN_FRAME_HEADERS" -> {
                val url = message.optString("url")
                val headers = jsonToMap(message.optJSONObject("responseHeaders"))
                latestMainFrameHeaders = headers
                latestAuditUrl = url
                latestActiveFindings = emptyList()
                latestActiveSuppressedFps = emptyList()
                latestActiveCompleted = false
                latestActiveSummary = ""
                latestTlsSummary = ""
                latestDnsSummary = ""
                _uiState.update { it.copy(mainFrameResponseHeaders = headers) }
                rebuildAuditReport(url)
            }

            "INTERCEPT_PAUSED" -> {
                val item = InterceptedRequestItem(
                    requestId = message.optString("requestId"),
                    method = message.optString("method", "GET"),
                    url = message.optString("url"),
                    resourceType = message.optString("resourceType", "xhr"),
                    headers = jsonToMap(message.optJSONObject("headers")),
                    bodyPreview = message.optString("bodyPreview", "")
                )
                _uiState.update { st ->
                    st.copy(interceptQueue = st.interceptQueue + item)
                }
            }

            "TRIPWIRE_ALERT" -> {
                val ev = FingerprinterTripwireEvent(
                    category = message.optString("category", "API"),
                    apiMethod = message.optString("apiMethod"),
                    callerOrigin = message.optString("callerOrigin"),
                    mitigationApplied = message.optString("mitigationApplied")
                )
                _uiState.update { st ->
                    st.copy(tripwireEvents = (listOf(ev) + st.tripwireEvents).take(120))
                }
            }

            "DECEPTION_AUDIT" -> {
                val tier = runCatching { DeceptionTier.valueOf(message.optString("tier", "TIER_1")) }
                    .getOrDefault(DeceptionTier.TIER_1)
                val trk = runCatching { TrackerClass.valueOf(message.optString("trackerClass", "FIRST_PARTY")) }
                    .getOrDefault(TrackerClass.FIRST_PARTY)
                val ev = DeceptionAuditEvent(
                    domain = message.optString("domain", "unknown"),
                    tier = tier,
                    trackerClass = trk,
                    isHoneypotHit = message.optBoolean("isHoneypotHit", false),
                    action = message.optString("action", "Deception Applied"),
                    explanation = message.optString("explanation", ""),
                    personaSeedTag = message.optString("personaSeedTag", "")
                )
                _uiState.update { st ->
                    st.copy(deceptionAuditLog = (listOf(ev) + st.deceptionAuditLog).take(120))
                }
            }

            "DECEPTION_AUTO_FREEZE" -> {
                val host = message.optString("domain", _uiState.value.activeTab?.url.orEmpty())
                val reason = message.optString("reason", "Repeated CAPTCHA / login loop detected")
                triggerExplainableAutoFreeze(host, reason)
            }

            "WS_OR_GQL_FRAME" -> {
                val frame = WsFrameEntry(
                    protocol = message.optString("protocol", "WS"),
                    endpoint = message.optString("endpoint"),
                    payload = message.optString("payload")
                )
                _uiState.update { st ->
                    st.copy(wsAndGraphQlFrames = (listOf(frame) + st.wsAndGraphQlFrames).take(120))
                }
            }

            "TRACER_EVENT" -> {
                val tr = PostMessageEntry(
                    eventType = message.optString("eventType", "POST_MESSAGE"),
                    origin = message.optString("origin"),
                    targetUrl = message.optString("targetUrl"),
                    payloadPreview = message.optString("payloadPreview")
                )
                _uiState.update { st ->
                    st.copy(tracerEvents = (listOf(tr) + st.tracerEvents).take(120))
                }
            }

            "DOM_SINK_ALERT" -> {
                val alert = DomSinkAlert(
                    sinkName = message.optString("sinkName"),
                    matchedSource = message.optString("matchedSource"),
                    taintedToken = message.optString("taintedToken"),
                    valueSnippet = message.optString("valueSnippet"),
                    pageUrl = message.optString("pageUrl")
                )
                _uiState.update { st ->
                    st.copy(domSinkAlerts = (listOf(alert) + st.domSinkAlerts).take(80))
                }
                rebuildAuditReport(alert.pageUrl)
            }

            "CLIENT_RUNTIME_THREAT" -> {
                val tag = runCatching { ThreatVectorTag.valueOf(message.optString("threatTag", "GENERAL")) }
                    .getOrDefault(ThreatVectorTag.GENERAL)
                val tier = runCatching { VulnerabilityTier.valueOf(message.optString("tier", "UNCOMMON")) }
                    .getOrDefault(VulnerabilityTier.UNCOMMON)
                val sev = runCatching { FindingSeverity.valueOf(message.optString("severity", "HIGH")) }
                    .getOrDefault(FindingSeverity.HIGH)
                val ev = ClientRuntimeThreatEvent(
                    threatTag = tag,
                    tier = tier,
                    severity = sev,
                    title = message.optString("title", "Client Runtime Anomaly"),
                    detail = message.optString("detail", ""),
                    evidence = message.optString("evidence", ""),
                    pageUrl = message.optString("pageUrl", "")
                )
                _uiState.update { st ->
                    st.copy(clientRuntimeThreats = (listOf(ev) + st.clientRuntimeThreats).take(80))
                }
                rebuildAuditReport(ev.pageUrl)
            }

            "DOM_ELEMENT_SELECTED" -> {
                val summary = DomElementSummary(
                    selector = message.optString("selector", "body"),
                    tagName = message.optString("tagName", "BODY"),
                    elementId = message.optString("elementId"),
                    classNames = message.optString("classNames"),
                    dimensions = message.optString("dimensions"),
                    boxModelSummary = message.optString("boxModelSummary"),
                    attributes = jsonToMap(message.optJSONObject("attributes")),
                    computedStyles = jsonToMap(message.optJSONObject("computedStyles")),
                    innerHtmlPreview = message.optString("innerHtmlPreview"),
                    childCount = message.optInt("childCount", 0)
                )
                _uiState.update { it.copy(selectedDomElement = summary) }
            }

            "STORAGE_SNAPSHOT" -> {
                val snap = StorageSnapshot(
                    origin = message.optString("origin"),
                    cookies = jsonToMap(message.optJSONObject("cookies")),
                    localStorage = jsonToMap(message.optJSONObject("localStorage")),
                    sessionStorage = jsonToMap(message.optJSONObject("sessionStorage")),
                    indexedDbDatabases = jsonArrayToList(message.optJSONArray("indexedDbDatabases")),
                    cacheKeys = jsonArrayToList(message.optJSONArray("cacheKeys")),
                    serviceWorkers = jsonArrayToList(message.optJSONArray("serviceWorkers"))
                )
                _uiState.update { it.copy(storageSnapshot = snap) }
            }

            "RECON_AND_SOURCES_RESULT" -> {
                val pageUrl = message.optString("pageUrl")
                val inv = JsReconInventory(
                    pageUrl = pageUrl,
                    apiEndpoints = jsonArrayToList(message.optJSONArray("apiEndpoints")),
                    graphqlOperations = jsonArrayToList(message.optJSONArray("graphqlOperations")),
                    wellKnownPaths = jsonArrayToList(message.optJSONArray("wellKnownPaths")),
                    externalOrigins = jsonArrayToList(message.optJSONArray("externalOrigins")),
                    formActions = jsonArrayToList(message.optJSONArray("formActions"))
                )
                val scriptsJson = message.optJSONArray("scripts")
                val scripts = mutableListOf<SourceScriptEntry>()
                if (scriptsJson != null) {
                    for (i in 0 until scriptsJson.length()) {
                        val o = scriptsJson.optJSONObject(i) ?: continue
                        scripts.add(
                            SourceScriptEntry(
                                url = o.optString("url"),
                                rawCode = o.optString("rawCode"),
                                sourceMapUrl = o.optString("sourceMapUrl"),
                                isInline = o.optBoolean("isInline", false)
                            )
                        )
                    }
                }
                val htmlComments = jsonArrayToList(message.optJSONArray("htmlComments"))
                latestAuditUrl = pageUrl
                latestHasMixedContent = message.optBoolean("hasMixedContent", false)
                latestMissingSriCount = message.optInt("missingSriCount", 0)
                latestClientCookiesCount = message.optInt("clientSideCookiesCount", 0)
                latestHasSensitiveForm = message.optBoolean("hasPasswordOrCheckoutForm", false)
                latestHasCsrfToken = message.optBoolean("hasCsrfTokenInForms", true)
                latestHasWebAuthn = message.optBoolean("hasWebAuthnReference", false)
                _uiState.update { st ->
                    st.copy(
                        jsReconInventory = inv,
                        sourceScripts = scripts
                    )
                }
                if (_uiState.value.autoSecretFinderEnabled) {
                    viewModelScope.launch(Dispatchers.Default) {
                        val found = SecretEndpointFinderEngine.scanPageArtifacts(
                            pageUrl = pageUrl,
                            recon = inv,
                            scripts = scripts,
                            htmlComments = htmlComments
                        )
                        mergeAutoLoggedSecrets(found)
                    }
                }
                rebuildAuditReport(pageUrl)
            }

            "CHAMERA_STREAM_COUNT" -> {
                val count = message.optInt("count", 0)
                var nextCfg: ChameraConfig? = null
                _uiState.update { st ->
                    val prevCount = st.chameraConfig.activeStreamCount
                    val updated = st.chameraConfig.copy(activeStreamCount = count)
                    nextCfg = updated
                    val shouldAutoDockPanel = prevCount == 0 && count > 0 &&
                        updated.isArmed && updated.autoOpenStudioOnCameraRequest
                    st.copy(
                        chameraConfig = updated,
                        showChameraSubmenu = if (shouldAutoDockPanel) false else st.showChameraSubmenu,
                        workbenchMode = if (shouldAutoDockPanel && st.workbenchMode == WorkbenchMode.NONE) {
                            WorkbenchMode.CHAMERA
                        } else st.workbenchMode
                    )
                }
                nextCfg?.let { scheduleNativeChameraImageDwellIfNeeded(it) }
            }

            "CHAMERA_CHAIN_INDEX_CHANGED" -> {
                val idx = message.optInt("index", 0)
                val current = _uiState.value.chameraConfig
                if (current.chainedItems.isNotEmpty()) {
                    val safeIdx = idx.coerceIn(0, current.chainedItems.lastIndex)
                    val updated = current.withActivatedChainItem(safeIdx)
                    _uiState.update { st -> st.copy(chameraConfig = updated) }
                    current.chainedItems.getOrNull(safeIdx)?.let { refreshNativePreviewForChainItem(it) }
                }
            }

            "CHAMERA_LENS_SWITCHED" -> {
                val targetFacing = message.optString("facingMode", "user")
                val reason = message.optString("reason", "Site camera request")
                val current = _uiState.value.chameraConfig
                if (current.autoSwitchLensOnSiteRequest) {
                    val updated = current.switchLensPreservingViewer(
                        targetFacingMode = targetFacing,
                        reason = reason,
                        autoSwitched = true
                    )
                    _uiState.update { st -> st.copy(chameraConfig = updated) }
                    pushExtensionSync(overrideChamera = updated)
                    val lensLabel = if (updated.facingMode == "environment") "REAR" else "FRONT"
                    postStatusMessage("Chamera auto-switched to $lensLabel lens ($reason)")
                }
            }

            "TRAFFIC_SHAPING_STATS" -> {
                val stats = TrafficShapingStats(
                    shapedBackgroundCount = message.optInt("shapedBackgroundCount", 0),
                    unshapedCriticalCount = message.optInt("unshapedCriticalCount", 0),
                    flushedBeaconCount = message.optInt("flushedBeaconCount", message.optInt("flushedOnHideCount", 0)),
                    reorderedBatchCount = message.optInt("reorderedBatchCount", message.optInt("reorderedCount", 0)),
                    avgBgDelayMs = message.optInt("avgBgDelayMs", message.optInt("avgAppliedDelayMs", 0)),
                    estimatedTtiDeltaPercent = message.optDouble("estimatedTtiDeltaPercent", 0.0)
                )
                _uiState.update { it.copy(trafficShapingStats = stats) }
            }

            "API_CONSENT_PROBE" -> {
                val cap = runCatching {
                    GatedApiCapability.valueOf(message.optString("capability", "WEBGL"))
                }.getOrDefault(GatedApiCapability.WEBGL)
                val prompt = PendingApiConsentPrompt(
                    requestId = message.optString("requestId", UUID.randomUUID().toString()),
                    domain = message.optString("domain", "unknown"),
                    capability = cap,
                    probeCount = message.optInt("probeCount", 1),
                    autoEscalated = message.optBoolean("autoEscalated", false),
                    isHardPrompt = message.optBoolean("isHardPrompt", cap.tier == ApiCapabilityTier.HIGH_RISK),
                    coherentStubSummary = message.optString(
                        "stubDescription",
                        PersonaCoherentStubFactory.describeCoherentStub(cap, activeProfile())
                    )
                )
                if (prompt.isHardPrompt || prompt.autoEscalated || _uiState.value.pendingApiConsentPrompt == null) {
                    _uiState.update { it.copy(pendingApiConsentPrompt = prompt) }
                }
            }

            "SOURCEMAP_FETCHED" -> {
                val rawMap = message.optString("rawJson")
                if (rawMap.isNotBlank()) {
                    JsFormatterAndSourceMap.unpackSourceMapJson(rawMap).onSuccess { unpacked ->
                        _uiState.update { it.copy(unpackedSourceMap = unpacked) }
                    }
                }
            }

            "WEBRTC_LEAK_TEST_RESULT" -> {
                val candidates = jsonArrayToList(message.optJSONArray("candidates"))
                val blocked = message.optBoolean("blockedByPolicy", false)
                val prof = activeProfile()
                viewModelScope.launch {
                    val report = MiraketNetworkDiagnostics.runNativeWebRtcLeakAudit(
                        profile = prof,
                        rawIceCandidates = candidates,
                        blockedByPolicy = blocked
                    )
                    _uiState.update { it.copy(isWebRtcTestRunning = false, webRtcLeakReport = report) }
                }
            }

            "MITM_FLOW_EVENT" -> {
                val ev = MitmFlowEvent(
                    direction = message.optString("direction", message.optString("stageLabel", "REQ")),
                    method = message.optString("method", "GET"),
                    url = message.optString("url", ""),
                    ruleOrAction = message.optString("ruleOrAction", message.optString("stageLabel", "MITM")),
                    detail = message.optString("detail", message.optString("actionSummary", "Rule applied")),
                    statusCode = message.optInt("statusCode", 0)
                )
                _uiState.update { st ->
                    st.copy(mitmFlowEvents = (listOf(ev) + st.mitmFlowEvents).take(160))
                }
            }

            "LIVE_FINGERPRINT_SNAPSHOT" -> {
                val snap = LiveDomFingerprintSnapshot(
                    pageUrl = message.optString("pageUrl", message.optString("pageOrigin", "active-tab")),
                    userAgent = message.optString("userAgent", ""),
                    platform = message.optString("platform", ""),
                    webglVendor = message.optString("webglVendor", ""),
                    webglRenderer = message.optString("webglRenderer", ""),
                    screenMetrics = message.optString("screenMetrics", message.optString("screenSummary", "")),
                    timezone = message.optString("timezone", ""),
                    language = message.optString("language", message.optString("languages", "")),
                    hardwareConcurrency = message.optInt("hardwareConcurrency", 0),
                    deviceMemoryGb = message.optInt("deviceMemoryGb", 0),
                    canvasHashPreview = message.optString("canvasHashPreview", message.optString("canvasSignature", "")),
                    webrtcStatus = message.optString("webrtcStatus", ""),
                    gpcEnabled = message.optBoolean("gpcEnabled", false)
                )
                _uiState.update { it.copy(liveDomFingerprintSnapshot = snap) }
                postStatusMessage("Captured live DOM fingerprint snapshot (${snap.canvasHashPreview})")
            }

            "CHAMERA_API_CALL_EVENT" -> {
                if (_uiState.value.chameraConfig.liveApiObserverEnabled) {
                    val ev = ChameraLiveApiEvent(
                        category = message.optString("category", "MEDIA_API"),
                        apiOrMethod = message.optString("apiOrMethod", message.optString("apiName", "getUserMedia")),
                        endpointOrTarget = message.optString("endpointOrTarget", "active-tab"),
                        payloadSummary = message.optString("payloadSummary", message.optString("summary", "")),
                        wasMutated = message.optBoolean("wasMutated", message.optBoolean("wasManipulated", false)),
                        mutationDetail = message.optString("mutationDetail", "")
                    )
                    _uiState.update { st ->
                        st.copy(chameraLiveApiEvents = (listOf(ev) + st.chameraLiveApiEvents).take(160))
                    }
                }
            }

            "COOKIE_LAB_IMPORT_COMPLETE" -> {
                val count = message.optInt("count", 0)
                postStatusMessage("Cookie Lab: applied $count cookie(s) to live container session")
            }

            "COOKIE_LAB_EXPORT_RESULT" -> {
                val arr = message.optJSONArray("cookies") ?: JSONArray()
                val items = mutableListOf<LabCookieItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    if (name.isBlank()) continue
                    items += LabCookieItem(
                        domain = o.optString("domain", ".example.com"),
                        includeSubdomains = o.optBoolean("includeSubdomains", true),
                        path = o.optString("path", "/"),
                        secure = o.optBoolean("secure", true),
                        httpOnly = o.optBoolean("httpOnly", false),
                        expiryEpochSec = o.optLong("expiryEpochSec", 0L),
                        name = name,
                        value = o.optString("value", "")
                    )
                }
                val fmt = _uiState.value.cookieLabExportFormat
                val text = if (fmt == "JSON") CookieLabEngine.exportToJson(items) else CookieLabEngine.exportToNetscape(items)
                _uiState.update { it.copy(cookieLabExportedText = text) }
                postStatusMessage("Exported ${items.size} cookie(s) in $fmt format")
            }

            "REACT_REDUX_SNAPSHOT" -> {
                val parsed = DevToolsExtensionsEngine.parseReactReduxTelemetry(message)
                _uiState.update { it.copy(reactReduxState = parsed) }
            }

            "WAPPALYZER_DOM_RESULT" -> {
                val domSignals = DevToolsExtensionsEngine.parseDomWappalyzerSignals(message.optJSONArray("technologies"))
                val st = _uiState.value
                val report = DevToolsExtensionsEngine.analyzeWappalyzerStack(
                    targetUrl = message.optString("pageUrl", st.activeTab?.url.orEmpty()),
                    mainFrameHeaders = st.mainFrameResponseHeaders,
                    networkLogs = st.networkLogs,
                    sourceScripts = st.sourceScripts,
                    domTechSignals = domSignals
                )
                _uiState.update { it.copy(wappalyzerReport = report) }
            }

            "WEB_DEVELOPER_TOOL_RESULT" -> {
                val toggles = jsonArrayToList(message.optJSONArray("activeToggles")).toSet()
                val metaLines = jsonArrayToList(message.optJSONArray("metaLines"))
                val summary = message.optString("summary", "Web Developer action applied.")
                _uiState.update { st ->
                    st.copy(
                        webDeveloperState = WebDeveloperAuditState(
                            activeToggles = toggles,
                            metaSummaryLines = if (metaLines.isNotEmpty()) metaLines else st.webDeveloperState.metaSummaryLines,
                            lastActionSummary = summary
                        )
                    )
                }
            }

            "PAGE_JSON_EXTRACTED" -> {
                val rawJson = message.optString("rawJson", "").trim()
                if (rawJson.isNotEmpty()) {
                    val pretty = DevToolsExtensionsEngine.prettifyJson(rawJson).getOrDefault(rawJson)
                    _uiState.update { it.copy(jsonViewerRawText = pretty) }
                    postStatusMessage("Captured JSON document from active page")
                } else {
                    postStatusMessage("No raw JSON document detected on current page")
                }
            }
        }
    }

    // --- Cookie Lab & Session Vault Actions ---
    fun toggleCookieLabSubmenu(show: Boolean) {
        _uiState.update { it.copy(showCookieLabSubmenu = show) }
    }

    fun importCookiesFromLab(
        rawText: String,
        defaultDomain: String = ".example.com",
        applyToNewTab: Boolean = false
    ) {
        val parsed = CookieLabEngine.parseCookiesAnyFormat(rawText, defaultDomain)
        if (parsed.isEmpty()) {
            postStatusMessage("Cookie Lab: no valid cookies detected in input")
            return
        }
        if (applyToNewTab) {
            val firstDom = parsed.first().domain.trimStart('.').ifBlank { "example.com" }
            val targetUrl = if (firstDom == "127.0.0.1" || firstDom == "localhost") {
                "http://127.0.0.1:${loopbackServer.port}/testlab"
            } else {
                "https://$firstDom"
            }
            val isolated = createIsolatedCookieVaultProfile("CookieLab")
            viewModelScope.launch { repository.saveProfile(isolated) }
            createNewTab(profileId = isolated.id, initialUrl = targetUrl, overrideProfile = isolated)
        }
        pushCookiesToWebExtension(parsed)
        postStatusMessage(
            if (applyToNewTab) "Imported ${parsed.size} cookie(s) into new isolated tab"
            else "Imported ${parsed.size} cookie(s) into active session"
        )
    }

    fun requestLiveCookiesExport(format: String = "NETSCAPE") {
        val cleanFmt = if (format.equals("JSON", ignoreCase = true)) "JSON" else "NETSCAPE"
        val snapshotCookies = _uiState.value.storageSnapshot.cookies
        val fallbackList = snapshotCookies.map { (k, v) ->
            LabCookieItem(
                domain = CookieLabEngine.normalizeCookieDomain(_uiState.value.activeTab?.url.orEmpty()),
                name = k,
                value = v
            )
        }
        val immediate = if (cleanFmt == "JSON") CookieLabEngine.exportToJson(fallbackList)
        else CookieLabEngine.exportToNetscape(fallbackList)
        _uiState.update { it.copy(cookieLabExportFormat = cleanFmt, cookieLabExportedText = immediate) }
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "EXPORT_LAB_COOKIES")
                .put("format", cleanFmt)
        )
    }

    fun onCookieLabVaultFilePicked(uri: Uri) {
        viewModelScope.launch {
            val (fileName, content) = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "vault_import.txt" }
                runCatching {
                    app.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && cursor.moveToFirst()) {
                            name = cursor.getString(idx) ?: name
                        }
                    }
                }
                val text = runCatching {
                    app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                name to text
            }
            parseSessionVaultRaw(fileName, content)
        }
    }

    fun parseSessionVaultRaw(fileName: String, rawContent: String) {
        val defaultDomain = CookieLabEngine.normalizeCookieDomain(_uiState.value.activeTab?.url.orEmpty())
        val bundle = CookieLabEngine.parseUploadedSessionVaultFile(
            fileName = fileName,
            rawContent = rawContent,
            defaultDomain = defaultDomain
        )
        _uiState.update { it.copy(cookieLabParsedBundle = bundle) }
        postStatusMessage(bundle.summary)
    }

    fun applyParsedVaultBundle(bundle: ParsedSessionVaultBundle, openInNewTab: Boolean = false) {
        val targetUrl = when {
            bundle.accounts.isNotEmpty() -> {
                val site = bundle.accounts.first().siteUrlOrDomain
                if (site.startsWith("http://") || site.startsWith("https://")) site else "https://${site.trimStart('.')}"
            }
            bundle.bookmarks.isNotEmpty() -> bundle.bookmarks.first().url
            bundle.cookies.isNotEmpty() -> {
                val dom = bundle.cookies.first().domain.trimStart('.')
                if (dom == "127.0.0.1" || dom == "localhost") "http://127.0.0.1:${loopbackServer.port}/testlab"
                else "https://$dom"
            }
            else -> _uiState.value.activeTab?.url.orEmpty().ifBlank { "about:newtab" }
        }

        if (openInNewTab) {
            val isolated = createIsolatedCookieVaultProfile("Vault")
            viewModelScope.launch { repository.saveProfile(isolated) }
            createNewTab(profileId = isolated.id, initialUrl = targetUrl, overrideProfile = isolated)
        }

        if (bundle.bookmarks.isNotEmpty()) {
            viewModelScope.launch {
                bundle.bookmarks.forEach { bm ->
                    repository.addBookmark(bm.title, bm.url)
                }
            }
        }
        if (bundle.cookies.isNotEmpty()) {
            pushCookiesToWebExtension(bundle.cookies)
        }
        if (bundle.accounts.isNotEmpty()) {
            _uiState.update { st ->
                st.copy(
                    stagedSessionAccounts = (bundle.accounts + st.stagedSessionAccounts)
                        .distinctBy { "${it.siteUrlOrDomain}|${it.username}" }
                )
            }
            val accArr = JSONArray()
            bundle.accounts.forEach { acc ->
                accArr.put(
                    JSONObject()
                        .put("site", acc.siteUrlOrDomain)
                        .put("username", acc.username)
                        .put("password", acc.password)
                )
            }
            geckoController.postExtensionCommand(
                JSONObject()
                    .put("type", "STAGE_ACCOUNT_AUTOFILL")
                    .put("accounts", accArr)
            )
        }
        postStatusMessage(
            (if (openInNewTab) "Applied to new isolated tab: " else "Applied to session: ") + bundle.summary
        )
    }

    private fun createIsolatedCookieVaultProfile(tag: String): ContainerProfile {
        val base = activeProfile()
        val seq = profiles.value.size + 1
        return base.copy(
            id = UUID.randomUUID().toString(),
            name = "${base.name.substringBefore(" [").trim()} [$tag #$seq]",
            contextId = "ctx_${UUID.randomUUID().toString().take(8)}"
        )
    }

    private fun pushCookiesToWebExtension(cookies: List<LabCookieItem>) {
        val arr = JSONArray()
        cookies.forEach { c ->
            arr.put(
                JSONObject()
                    .put("domain", c.domain)
                    .put("includeSubdomains", c.includeSubdomains)
                    .put("path", c.path)
                    .put("secure", c.secure)
                    .put("httpOnly", c.httpOnly)
                    .put("expiryEpochSec", c.expiryEpochSec)
                    .put("name", c.name)
                    .put("value", c.value)
            )
        }
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "IMPORT_LAB_COOKIES")
                .put("cookies", arr)
        )
    }

    // --- Authorized-Scope Silent Backend API & Database Discovery ---
    fun runDatabaseDiscovery(rawTargetUrl: String? = null) {
        val fallback = "http://127.0.0.1:${loopbackServer.port}/testlab"
        val activeUrl = _uiState.value.activeTab?.url.orEmpty()
        val target = rawTargetUrl?.takeIf { it.isNotBlank() }
            ?: activeUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: fallback

        _uiState.update { it.copy(isDbDiscoveryRunning = true) }
        viewModelScope.launch {
            val st = _uiState.value
            val res = DatabaseDiscoveryEngine.runAuthorizedDiscovery(
                targetUrl = target,
                scopeRules = scopeRules.value,
                passiveNetworkLogs = st.networkLogs,
                jsRecon = st.jsReconInventory,
                performSilentNetworkProbes = true
            )
            res.onSuccess { report ->
                _uiState.update { it.copy(isDbDiscoveryRunning = false, dbDiscoveryReport = report) }
                postStatusMessage(report.summary)
            }.onFailure { err ->
                _uiState.update { it.copy(isDbDiscoveryRunning = false) }
                postStatusMessage(err.message ?: "Database Discovery blocked by scope check")
            }
        }
    }

    // --- DevTools Extensions Actions (React/Redux, Wappalyzer, Octotree, Web Developer, JSON Viewer) ---
    fun scanReactAndRedux() {
        geckoController.postExtensionCommand(JSONObject().put("type", "INSPECT_REACT_AND_REDUX"))
    }

    fun highlightDomSelector(selector: String) {
        if (selector.isBlank()) return
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "HIGHLIGHT_DOM_SELECTOR")
                .put("selector", selector)
        )
    }

    fun reduxTimeTravelJump(index: Int) {
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "REDUX_TIME_TRAVEL_JUMP")
                .put("index", index)
        )
    }

    fun reduxDispatchAction(actionJson: String) {
        if (actionJson.isBlank()) return
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "REDUX_DISPATCH_ACTION")
                .put("actionJson", actionJson)
        )
    }

    fun runWappalyzerScan() {
        val st = _uiState.value
        val passiveReport = DevToolsExtensionsEngine.analyzeWappalyzerStack(
            targetUrl = st.activeTab?.url.orEmpty(),
            mainFrameHeaders = st.mainFrameResponseHeaders,
            networkLogs = st.networkLogs,
            sourceScripts = st.sourceScripts
        )
        _uiState.update { it.copy(wappalyzerReport = passiveReport) }
        geckoController.postExtensionCommand(JSONObject().put("type", "RUN_WAPPALYZER_SCAN"))
    }

    fun loadOctotreeRepository(repoSlugOrUrl: String, branchOverride: String = "") {
        val coords = DevToolsExtensionsEngine.parseGitHubRepoCoords(repoSlugOrUrl)
        if (coords == null) {
            _uiState.update {
                it.copy(octotreeState = it.octotreeState.copy(statusMessage = "Enter a valid owner/repo or github.com/owner/repo URL."))
            }
            return
        }
        val branch = branchOverride.ifBlank { coords.branch }
        _uiState.update {
            it.copy(octotreeState = it.octotreeState.copy(owner = coords.owner, repo = coords.repo, isLoading = true, statusMessage = "Fetching code tree from GitHub…"))
        }
        viewModelScope.launch {
            val loaded = DevToolsExtensionsEngine.fetchOctotreeRepository(coords.owner, coords.repo, branch)
            _uiState.update { it.copy(octotreeState = loaded) }
        }
    }

    fun previewOctotreeRawFile(entry: OctotreeEntry) {
        if (entry.isDirectory || entry.rawUrl.isBlank()) return
        _uiState.update {
            it.copy(octotreeState = it.octotreeState.copy(previewPath = entry.path, previewContent = "Loading ${entry.path}…"))
        }
        viewModelScope.launch {
            val content = DevToolsExtensionsEngine.fetchRawGitHubFilePreview(entry.rawUrl)
            _uiState.update {
                it.copy(octotreeState = it.octotreeState.copy(previewPath = entry.path, previewContent = content))
            }
        }
    }

    fun runWebDeveloperTool(action: WebDeveloperToolAction) {
        _uiState.update { st ->
            val current = st.webDeveloperState.activeToggles.toMutableSet()
            if (action == WebDeveloperToolAction.RESET_ALL_OVERLAYS) {
                current.clear()
            } else if (action.isToggle) {
                if (action.actionId in current) current.remove(action.actionId) else current.add(action.actionId)
            }
            st.copy(
                webDeveloperState = st.webDeveloperState.copy(
                    activeToggles = current,
                    lastActionSummary = "Applied: ${action.label}"
                )
            )
        }
        geckoController.postExtensionCommand(
            JSONObject()
                .put("type", "RUN_WEB_DEVELOPER_TOOL")
                .put("actionId", action.actionId)
        )
    }

    fun updateJsonViewerText(raw: String) {
        _uiState.update { it.copy(jsonViewerRawText = raw) }
    }

    fun extractPageJsonToViewer() {
        geckoController.postExtensionCommand(JSONObject().put("type", "EXTRACT_PAGE_JSON"))
    }

    private fun jsonToMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val res = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            res[k] = obj.optString(k, "")
        }
        return res
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx, "") }.filter { it.isNotBlank() }
    }

    override fun onCleared() {
        super.onCleared()
        loopbackServer.stop()
    }
}
