package com.example.engine

import android.content.Context
import android.util.Log
import com.example.model.BrowserSettingsEntity
import com.example.model.ChameraConfig
import com.example.model.ContainerProfile
import com.example.model.DomainShieldRuleEntity
import com.example.model.ScopeRuleEntity
import com.example.model.SiteApiPermissionEntity
import com.example.model.SiteDeceptionOverrideEntity
import com.example.model.SiteTrafficShapingOverrideEntity
import com.example.model.UserscriptEntity
import com.example.model.WebChoiceMode
import com.example.model.WebChoiceOption
import com.example.model.WebDateTimeKind
import com.example.model.WebPromptRequest
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError

interface GeckoBridgeListener {
    fun onTabUrlChanged(tabId: String, url: String)
    fun onTabTitleChanged(tabId: String, title: String)
    fun onTabProgress(tabId: String, progress: Int, isLoading: Boolean)
    fun onTabNavigationState(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onTabSecurityChanged(tabId: String, isSecure: Boolean)
    fun onExtensionTelemetry(message: JSONObject)
    fun onHardwareMediaPermissionRequested(onResult: (Boolean) -> Unit)
    fun onWebPromptRequested(prompt: WebPromptRequest)
    fun onNewSessionRequested(parentTabId: String, uri: String): GeckoSession?
    fun onTabProcessRecovered(tabId: String, reason: String) {}
}

class GeckoEngineController(
    private val context: Context,
    private val listener: GeckoBridgeListener
) {
    private var runtime: GeckoRuntime? = null
    private var extensionPort: WebExtension.Port? = null
    private val sessions = mutableMapOf<String, GeckoSession>()
    private val canGoBackMap = mutableMapOf<String, Boolean>()
    private val canGoForwardMap = mutableMapOf<String, Boolean>()
    private var lastSyncedStateJson: JSONObject? = null
    @Volatile
    var chameraExclusiveLockActive: Boolean = true
        private set

    val lastSyncedPayload: JSONObject?
        get() = lastSyncedStateJson

    fun shouldBlockHardwareCamera(): Boolean = chameraExclusiveLockActive

    val isNativeEngineAvailable: Boolean by lazy {
        // Detect Robolectric JVM unit test environment where JNI libmozglue.so is unavailable
        val isRobolectric = runCatching {
            Class.forName("org.robolectric.Robolectric") != null
        }.getOrDefault(false)
        !isRobolectric
    }

    private var activeCppConfigProfile: ContainerProfile = ContainerProfile(name = "Boot")

    fun initializeIfNeeded(seedProfile: ContainerProfile = activeCppConfigProfile) {
        activeCppConfigProfile = seedProfile
        if (!isNativeEngineAvailable || runtime != null) return
        try {
            // Total Cookie Protection (dFPI): partitions third-party trackers while keeping
            // reCAPTCHA, Turnstile, hCaptcha, and OAuth third-party storage/tokens working reliably.
            val contentBlocking = ContentBlocking.Settings.Builder()
                .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
                .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                .build()

            val builder = GeckoRuntimeSettings.Builder()
                .consoleOutput(false)
                .aboutConfigEnabled(true)
                .javaScriptEnabled(true)
                .contentBlocking(contentBlocking)

            if (seedProfile.cppGeckoEngineHardeningEnabled) {
                val yamlFile = GeckoCppConfigEngine.writeRuntimeConfigYaml(
                    context = context.applicationContext,
                    profile = seedProfile
                )
                if (yamlFile.exists()) {
                    builder.configFilePath(yamlFile.absolutePath)
                }
            }

            val rt = GeckoRuntime.create(context.applicationContext, builder.build())
            runtime = rt
            installPrivilegedExtension(rt)
        } catch (t: Throwable) {
            Log.e("GeckoController", "Failed to initialize GeckoRuntime", t)
        }
    }

    private fun installPrivilegedExtension(rt: GeckoRuntime) {
        val messageDelegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                extensionPort = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        if (message is JSONObject) {
                            listener.onExtensionTelemetry(message)
                        }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (extensionPort === port) {
                            extensionPort = null
                        }
                    }
                })
                lastSyncedStateJson?.let { port.postMessage(it) }
            }
        }

        rt.webExtensionController
            .ensureBuiltIn("resource://android/assets/extensions/chameleon/", "chameleon@aistudio.dev")
            .accept(
                { ext ->
                    ext?.setMessageDelegate(messageDelegate, "chameleon_bridge")
                },
                { err ->
                    Log.e("GeckoController", "Failed installing built-in extension", err)
                }
            )
    }

    fun getOrCreateSession(tabId: String, profile: ContainerProfile, desktopMode: Boolean = false): GeckoSession? {
        if (!isNativeEngineAvailable) return null
        initializeIfNeeded(profile)
        val rt = runtime ?: return null

        sessions[tabId]?.let { return it }

        val wireUa = GeckoCppConfigEngine.resolveWireUserAgent(profile)
        val sessionSettings = GeckoSessionSettings.Builder()
            .contextId(profile.contextId)
            .userAgentOverride(wireUa)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .useTrackingProtection(!profile.captchaCompatibilityShieldEnabled)
            .build()

        val session = GeckoSession(sessionSettings)
        attachDelegates(tabId, session)
        session.open(rt)
        sessions[tabId] = session
        return session
    }

    /**
     * Creates an un-opened GeckoSession registered for a popup/new-window request (`onNewSession`).
     * GeckoView opens the returned session automatically when returning from `NavigationDelegate.onNewSession`.
     */
    fun createSessionForNewWindow(tabId: String, profile: ContainerProfile): GeckoSession? {
        if (!isNativeEngineAvailable) return null
        initializeIfNeeded(profile)
        val wireUa = GeckoCppConfigEngine.resolveWireUserAgent(profile)
        val sessionSettings = GeckoSessionSettings.Builder()
            .contextId(profile.contextId)
            .userAgentOverride(wireUa)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .useTrackingProtection(!profile.captchaCompatibilityShieldEnabled)
            .build()

        val session = GeckoSession(sessionSettings)
        attachDelegates(tabId, session)
        sessions[tabId] = session
        return session
    }

    fun recreateSessionForProfile(tabId: String, profile: ContainerProfile, currentUrl: String, desktopMode: Boolean) {
        sessions.remove(tabId)?.close()
        val newSession = getOrCreateSession(tabId, profile, desktopMode)
        if (newSession != null && !currentUrl.startsWith("about:newtab")) {
            newSession.loadUri(currentUrl)
        }
    }

    fun updateSessionProfileLive(tabId: String, profile: ContainerProfile) {
        val session = sessions[tabId] ?: return
        runCatching {
            session.settings.userAgentOverride = GeckoCppConfigEngine.resolveWireUserAgent(profile)
            session.settings.useTrackingProtection = !profile.captchaCompatibilityShieldEnabled
        }
    }

    fun loadUrl(tabId: String, url: String, profile: ContainerProfile, desktopMode: Boolean = false) {
        val session = getOrCreateSession(tabId, profile, desktopMode) ?: return
        if (!url.startsWith("about:newtab")) {
            session.loadUri(url)
        }
    }

    fun reload(tabId: String) {
        sessions[tabId]?.reload()
    }

    fun goBack(tabId: String) {
        sessions[tabId]?.goBack()
    }

    fun goForward(tabId: String) {
        sessions[tabId]?.goForward()
    }

    fun closeSession(tabId: String) {
        canGoBackMap.remove(tabId)
        canGoForwardMap.remove(tabId)
        sessions.remove(tabId)?.close()
    }

    fun postExtensionCommand(payload: JSONObject) {
        try {
            extensionPort?.postMessage(payload)
        } catch (e: Exception) {
            Log.w("GeckoController", "Extension port post failed", e)
        }
    }

    fun shredContainerContext(contextId: String) {
        if (contextId.isBlank()) return
        runCatching {
            runtime?.storageController?.clearDataForSessionContext(contextId)
        }.onFailure { e ->
            Log.w("GeckoController", "Context shred skipped for $contextId", e)
        }
    }

    /**
     * Applies Miraket Network DNS-over-HTTPS (TRR) settings to GeckoRuntime when supported
     * by the active runtime build, using the selected resolver's DoH URI or TRR_MODE_OFF when disabled.
     */
    fun applyDnsOverHttpsSettings(
        enabled: Boolean,
        resolver: com.example.model.DnsResolverPreset,
        customNextDnsProfileId: String = ""
    ) {
        val rt = runtime ?: return
        val dohUri = resolver.effectiveDohUrl(customNextDnsProfileId)
        runCatching {
            val settingsObj = rt.settings
            val settingsClass = settingsObj.javaClass
            val modeValue = if (enabled && dohUri.isNotBlank()) 2 else 0 // TRR_MODE_FIRST (2) or OFF (0)
            settingsClass.methods.firstOrNull { it.name == "setTrustedRecursiveResolverMode" && it.parameterTypes.size == 1 }
                ?.invoke(settingsObj, modeValue)
            if (enabled && dohUri.isNotBlank()) {
                settingsClass.methods.firstOrNull { it.name == "setTrustedRecursiveResolverUri" && it.parameterTypes.size == 1 }
                    ?.invoke(settingsObj, dohUri)
            }
        }.onFailure { err ->
            Log.d("GeckoController", "TRR runtime setter skipped: ${err.message}")
        }
    }

    fun syncStateToExtension(
        profile: ContainerProfile,
        chamera: ChameraConfig,
        interceptEnabled: Boolean,
        canaryToken: String,
        scopeRules: List<ScopeRuleEntity>,
        userscripts: List<UserscriptEntity>,
        domainShieldRules: List<DomainShieldRuleEntity> = emptyList(),
        siteDeceptionOverrides: List<SiteDeceptionOverrideEntity> = emptyList(),
        siteApiPermissions: List<SiteApiPermissionEntity> = emptyList(),
        siteTrafficShapingOverrides: List<SiteTrafficShapingOverrideEntity> = emptyList(),
        browserSettings: BrowserSettingsEntity = BrowserSettingsEntity(),
        mitmRulesEnabled: Boolean = false,
        mitmRules: List<com.example.security.MitmTamperRule> = emptyList(),
        autoSecretFinderEnabled: Boolean = true
    ) {
        val resSplit = profile.screenResolution.lowercase().split("x")
        val sw = resSplit.getOrNull(0)?.toIntOrNull() ?: 412
        val sh = resSplit.getOrNull(1)?.toIntOrNull() ?: 915
        val wireUa = GeckoCppConfigEngine.resolveWireUserAgent(profile)
        activeCppConfigProfile = profile
        if (profile.cppGeckoEngineHardeningEnabled) {
            GeckoCppConfigEngine.writeRuntimeConfigYaml(
                context = context.applicationContext,
                profile = profile,
                dohEnabled = browserSettings.dnsOverHttpsEnabled,
                dohUri = browserSettings.selectedDnsResolver.effectiveDohUrl(browserSettings.customNextDnsProfileId)
            )
        }

        val profileObj = JSONObject().apply {
            put("userAgent", wireUa)
            put("hardwareClade", profile.hardwareClade.name)
            put("platformOverride", profile.platformOverride)
            put("webglVendor", profile.webglVendor)
            put("webglRenderer", profile.webglRenderer)
            put("webgpuArch", profile.webgpuArch)
            put("webgpuMaxTex2d", profile.webgpuMaxTex2d)
            put("hardwareConcurrency", profile.hardwareConcurrency)
            put("deviceMemoryGb", profile.deviceMemoryGb)
            put("screenWidth", sw)
            put("screenHeight", sh)
            put("devicePixelRatio", profile.devicePixelRatio.toDouble())
            put("colorGamut", profile.colorGamut)
            put("supportsAv1Hw", profile.hardwareClade.supportsAv1Hw)
            put("supportsHevcHw", profile.hardwareClade.supportsHevcHw)
            put("localeTag", profile.localeTag)
            put("timezoneId", profile.timezoneId)
            put("canvasNoiseSeed", profile.canvasNoiseSeed)
            put("audioNoiseSeed", profile.audioNoiseSeed)
            put("touchKinematicsEnabled", profile.touchKinematicsEnabled)
            put("imuPhysicsMode", profile.imuPhysicsMode.name)
            put("livingProfileEnabled", profile.livingProfileEnabled)
            put("profileAgeDays", profile.profileAgeDays)
            put("batteryLevelPercent", profile.batteryLevelPercent)
            put("batteryCharging", profile.batteryCharging)
            put("circadianColorSchemeEnabled", profile.circadianColorSchemeEnabled)
            put("netEffectiveType", profile.networkRadioPreset.effectiveType)
            put("netConnectionType", profile.networkRadioPreset.connectionType)
            put("netRttMs", profile.networkRadioPreset.rttMs)
            put("netDownlinkMbps", profile.networkRadioPreset.downlinkMbps.toDouble())
            put("webrtcPolicy", profile.webrtcPolicy.name)
            put("sensorShieldEnabled", profile.sensorShieldEnabled)
            put("fingerprinterTripwireEnabled", profile.fingerprinterTripwireEnabled)
            put("clientHintsAlignEnabled", profile.clientHintsAlignEnabled)
            put("timingGovernorEnabled", profile.timingGovernorEnabled)
            put("timingJitterUs", profile.timingJitterUs)
            put("hermeticFontMetricsEnabled", profile.hermeticFontMetricsEnabled)
            put("chUa", profile.uaPreset.chUa)
            put("chMobile", profile.uaPreset.chMobile)
            put("chPlatform", profile.uaPreset.chPlatform)
            put("deviceBrand", profile.deviceBrand)
            put("deviceModelCode", profile.deviceModelCode)
            put("deviceDisplayName", profile.mobileDevicePreset.displayName)
            put("widevineLevel", profile.widevineLevel)
            put("carrierName", profile.carrierName)
            put("carrierPlmn", profile.carrierPlmn)
            put("carrierCountryIso", profile.carrierCountryIso)
            put("carrierApn", profile.carrierApn)
            // Virtual Geolocation & Movement Jitter
            put("geoSpoofEnabled", profile.geoSpoofEnabled)
            put("geoLatitude", profile.geoLatitude)
            put("geoLongitude", profile.geoLongitude)
            put("geoAccuracyMeters", profile.geoAccuracyMeters.toDouble())
            put("geoCityLabel", profile.geoCityLabel)
            put("geoDriftEnabled", profile.geoDriftEnabled)
            // Tracker Defenses & Surface Hardening
            put("stripTrackingParamsEnabled", profile.stripTrackingParamsEnabled)
            put("trimCrossSiteRefererEnabled", profile.trimCrossSiteRefererEnabled)
            put("bounceTrackerDefenseEnabled", profile.bounceTrackerDefenseEnabled)
            put("speechVoicesAlignEnabled", profile.speechVoicesAlignEnabled)
            put("cssMediaHardenEnabled", profile.cssMediaHardenEnabled)
            put("clipboardGuardEnabled", profile.clipboardGuardEnabled)
            put("autofillGuardEnabled", profile.autofillGuardEnabled)
            put("canvasDifferentialAuditEnabled", profile.canvasDifferentialAuditEnabled)
            put("deviceCoherentMediaLabelsEnabled", profile.deviceCoherentMediaLabelsEnabled)
            // Layered Polymorphic Deception Engine (Experimental — OFF by default)
            put("polymorphicDeceptionEnabled", profile.polymorphicDeceptionEnabled)
            put("vaultSeedFingerprint", profile.vaultSeedFingerprint)
            put("deceptionLevel", profile.deceptionLevel.name)
            put("deceptionAutoFreezeEnabled", profile.deceptionAutoFreezeEnabled)
            put("aggressiveTimeDriftMinutes", profile.aggressiveTimeDriftMinutes)
            put("aggressiveIdentityFissionEnabled", profile.aggressiveIdentityFissionEnabled)
            put("aggressiveClickScrollTarpitEnabled", profile.aggressiveClickScrollTarpitEnabled)
            put("aggressiveDecoyPersonasEnabled", profile.aggressiveDecoyPersonasEnabled)
            put("labFlagVersion", profile.labFlagVersion)
            put("labExperimentalUnlocked", profile.labExperimentalUnlocked)
            put("labGradientAdversarialMorphEnabled", profile.labGradientAdversarialMorphEnabled)
            put("labP2pSeedPoolEnabled", profile.labP2pSeedPoolEnabled)
            put("labGraphFusionAttackEnabled", profile.labGraphFusionAttackEnabled)
            put("cookieBotEnabled", profile.cookieBotEnabled)
            put("cookieBotPersona", profile.cookieBotPersona.name)
            // #6 Human-Cadence Traffic Shaping (Experimental — OFF by default)
            put("humanCadenceShapingEnabled", profile.humanCadenceShapingEnabled)
            put("trafficShapingMood", profile.trafficShapingMood.name)
            put("trafficShapingMaxConcurrentBg", profile.trafficShapingMaxConcurrentBg)
            put("trafficShapingMaxDelayMs", profile.trafficShapingMaxDelayMs)
            put("trafficShapingOrderPerturbEnabled", profile.trafficShapingOrderPerturbEnabled)
            put("trafficShapingMu", profile.trafficShapingMood.logNormalMu)
            put("trafficShapingSigma", profile.trafficShapingMood.logNormalSigma)
            // #12 Consent-Aware API Degradation (Experimental — OFF by default)
            put("consentApiDegradationEnabled", profile.consentApiDegradationEnabled)
            put("consentAutoEscalateThreshold", profile.consentAutoEscalateThreshold)
            // CAPTCHA & Web Form Compatibility Shield (ON by default)
            put("captchaCompatibilityShieldEnabled", profile.captchaCompatibilityShieldEnabled)
            // Native C++ Gecko Config, HTTP/2 Akamai / TLS JA4 Coherence & Anti-Bot Stealth Layers
            put("cppGeckoEngineHardeningEnabled", profile.cppGeckoEngineHardeningEnabled)
            put("http2AkamaiCoherentModeEnabled", profile.http2AkamaiCoherentModeEnabled)
            put("zeroRaceDocStartStealthEnabled", profile.zeroRaceDocStartStealthEnabled)
            put("workerAndIframeRealmSyncEnabled", profile.workerAndIframeRealmSyncEnabled)
            put("descriptorAndStackHygieneEnabled", profile.descriptorAndStackHygieneEnabled)
            // Live Per-Container Proxy / ProxMint Residential Gateway Routing
            put("proxMintEnabled", profile.proxMintEnabled)
            put("proxyProtocol", profile.proxyProtocol.name)
            put("proxyHost", profile.proxyHost)
            put("proxyPort", profile.proxyPort)
            put("proxyUsername", profile.proxyUsername)
            put("proxyPassword", profile.proxyPassword)
        }

        chameraExclusiveLockActive = chamera.isExclusiveVirtualCameraActive()
        val activeHostCam = chamera.activeHostCamera()

        fun hostCamToJson(cam: com.example.model.HostCameraProfile): JSONObject = JSONObject().apply {
            put("cameraId", cam.cameraId)
            put("facingMode", cam.facingMode)
            put("hardwareLabel", cam.hardwareLabel)
            put("opaqueDeviceId", cam.opaqueDeviceId)
            put("opaqueGroupId", cam.opaqueGroupId)
            put("minWidth", cam.minWidth)
            put("maxWidth", cam.maxWidth)
            put("minHeight", cam.minHeight)
            put("maxHeight", cam.maxHeight)
            put("defaultWidth", cam.defaultWidth)
            put("defaultHeight", cam.defaultHeight)
            put("minFps", cam.minFps)
            put("maxFps", cam.maxFps)
            put("defaultFps", cam.defaultFps)
            put("sensorOrientation", cam.sensorOrientation)
            put("hasFlash", cam.hasFlash)
            put("focalLengthMm", cam.focalLengthMm.toDouble())
        }

        val chameraObj = JSONObject().apply {
            put("isArmed", chamera.isArmed)
            put("exclusiveCameraLock", chamera.exclusiveCameraLock)
            put("matchHostCamera", chamera.matchHostCamera)
            put("autoSwitchLensOnSiteRequest", chamera.autoSwitchLensOnSiteRequest)
            put("sourceType", chamera.sourceType.name)
            put("playbackState", chamera.playbackState.name)
            put("stopEpoch", chamera.stopEpoch)
            put("loopbackMediaUrl", chamera.loopbackMediaUrl)
            put("imageDataUrl", chamera.imageDataUrl)
            put("mediaMimeType", chamera.mediaMimeType)
            put("chainPlaybackEnabled", chamera.chainPlaybackEnabled)
            put("loopChainSequence", chamera.loopChainSequence)
            put("activeChainIndex", chamera.activeChainIndex)
            put("defaultImageHoldSeconds", chamera.defaultImageHoldSeconds)
            val chainArr = JSONArray()
            chamera.chainedItems.forEach { item ->
                chainArr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("displayName", item.displayName)
                        put("mimeType", item.mimeType)
                        put("loopbackUrl", item.loopbackUrl)
                        put("imageDataUrl", item.imageDataUrl)
                        put("imageDurationSec", item.imageDurationSec)
                    }
                )
            }
            put("chainedItems", chainArr)
            put("width", chamera.resolution.width)
            put("height", chamera.resolution.height)
            put("targetFps", chamera.targetFps)
            put("facingMode", chamera.facingMode)
            put("emulatedDeviceLabel", if (chamera.matchHostCamera) activeHostCam.hardwareLabel else chamera.emulatedDeviceLabel)
            put("emulatedDeviceId", if (chamera.matchHostCamera) activeHostCam.opaqueDeviceId else chamera.emulatedDeviceId)
            put("emulatedGroupId", if (chamera.matchHostCamera) activeHostCam.opaqueGroupId else chamera.emulatedGroupId)
            put("emulatedAudioId", chamera.emulatedAudioId)
            put("hostCameraId", activeHostCam.cameraId)
            put("hostMinWidth", activeHostCam.minWidth)
            put("hostMaxWidth", activeHostCam.maxWidth)
            put("hostMinHeight", activeHostCam.minHeight)
            put("hostMaxHeight", activeHostCam.maxHeight)
            put("hostMinFps", activeHostCam.minFps)
            put("hostMaxFps", activeHostCam.maxFps)
            put("hostSensorOrientation", activeHostCam.sensorOrientation)
            put("hostHasFlash", activeHostCam.hasFlash)
            put("hostFocalLengthMm", activeHostCam.focalLengthMm.toDouble())
            put("hostFront", hostCamToJson(chamera.hostFrontCamera))
            put("hostBack", hostCamToJson(chamera.hostBackCamera))
            put("zoom", chamera.zoom.toDouble())
            put("panX", chamera.panX.toDouble())
            put("panY", chamera.panY.toDouble())
            put("rotationDegrees", chamera.rotationDegrees)
            put("mirrorHorizontal", chamera.mirrorHorizontal)
            put("fitMode", chamera.fitMode.name)
            put("isFrozen", chamera.isFrozen)
            put("isVideoPlaying", chamera.isVideoPlaying)
            put("videoSeekPercent", chamera.videoSeekPercent.toDouble())
            put("brightness", chamera.brightness.toDouble())
            put("contrast", chamera.contrast.toDouble())
            put("syntheticQrPayload", chamera.syntheticQrPayload)
            put("sensorGrainIntensity", chamera.sensorGrainIntensity.toDouble())
            put("autoExposureBreathing", chamera.autoExposureBreathing)
            put("microJitterStabilization", chamera.microJitterStabilization)
            put("muteVirtualAudio", chamera.muteVirtualAudio)
            // Host / Spoofed Metadata, Resolution & Lighting Upscaler, Optics & Optional GPS
            put("autoMatchDeviceMetadataAndAspect", chamera.autoMatchDeviceMetadataAndAspect)
            put("autoResolutionAndLightingBoost", chamera.autoResolutionAndLightingBoost)
            put("textLegibilitySharpenStrength", chamera.textLegibilitySharpenStrength.toDouble())
            put("sensorType", chamera.sensorType.name)
            put("sensorBadge", chamera.sensorType.shortBadge)
            put("rollingShutterUs", chamera.sensorType.rollingShutterUs)
            put("apertureF", chamera.sensorType.apertureF.toDouble())
            put("sensorIso", chamera.sensorType.defaultIso)
            put("lensDistortionK1", chamera.lensDistortionK1.toDouble())
            put("lensDistortionK2", chamera.lensDistortionK2.toDouble())
            put("lensChromaticMicroVignette", chamera.lensChromaticMicroVignette)
            put("deviceMake", profile.deviceBrand.ifBlank { "Google" })
            put("deviceModel", profile.deviceModelCode.ifBlank { profile.mobileDevicePreset.modelCode })
            val gps = chamera.parsedGpsCoordinates()
            put("gpsMetadataEnabled", gps != null)
            put("gpsLatitude", gps?.first ?: 0.0)
            put("gpsLongitude", gps?.second ?: 0.0)
            // Experimental Adaptive Pan (Smart Conference / Media Injection Pan-In & Pan-Out)
            put("experimentalAdaptivePanEnabled", chamera.experimentalAdaptivePanEnabled)
            put("adaptivePanSpeed", chamera.adaptivePanSpeed.toDouble())
            put("adaptivePanRange", chamera.adaptivePanRange.toDouble())
            // Live Feed API Observer, Always-Valid Mode & Deep Payload Manipulation
            put("liveApiObserverEnabled", chamera.liveApiObserverEnabled)
            put("alwaysReturnValidApiResponses", chamera.alwaysReturnValidApiResponses)
            put("deepPayloadManipulationEnabled", chamera.deepPayloadManipulationEnabled)
            put("sdpPreferredCodec", chamera.sdpPreferredCodec)
            put("sdpMaxBitrateKbps", chamera.sdpMaxBitrateKbps)
            put("stripRtpOrientationExtensions", chamera.stripRtpOrientationExtensions)
            put("rewriteCapturedBlobExifAndMime", chamera.rewriteCapturedBlobExifAndMime)
            put("payloadMutationSearchKey", chamera.payloadMutationSearchKey)
            put("payloadMutationReplaceValue", chamera.payloadMutationReplaceValue)
        }

        val scopeArr = JSONArray()
        scopeRules.filter { it.enabled }.forEach { scopeArr.put(it.hostPattern) }

        val mitmRulesArr = JSONArray()
        mitmRules.filter { it.enabled }.forEach { mitmRulesArr.put(it.toJson()) }

        val securityObj = JSONObject().apply {
            put("interceptEnabled", interceptEnabled)
            put("mitmRulesEnabled", mitmRulesEnabled)
            put("mitmRules", mitmRulesArr)
            put("autoSecretFinderEnabled", autoSecretFinderEnabled)
            put("canaryToken", canaryToken)
            put("scopeHosts", scopeArr)
        }

        val scriptsArr = JSONArray()
        userscripts.filter { it.enabled }.forEach { sc ->
            scriptsArr.put(JSONObject().put("name", sc.name).put("code", sc.code))
        }

        val domainRulesArr = JSONArray()
        domainShieldRules.forEach { rule ->
            domainRulesArr.put(
                JSONObject()
                    .put("domainPattern", rule.domainPattern)
                    .put("relaxCanvasWebgl", rule.relaxCanvasWebgl)
                    .put("relaxFonts", rule.relaxFonts)
                    .put("relaxTiming", rule.relaxTiming)
                    .put("relaxClipboard", rule.relaxClipboard)
                    .put("relaxWebRtc", rule.relaxWebRtc)
            )
        }

        val deceptionOverridesArr = JSONArray()
        siteDeceptionOverrides.forEach { rule ->
            deceptionOverridesArr.put(
                JSONObject()
                    .put("domainPattern", rule.domainPattern)
                    .put("policy", rule.policy.name)
                    .put("pinnedSeedTag", rule.pinnedSeedTag)
                    .put("reason", rule.reason)
                    .put("isAutoFrozen", rule.isAutoFrozen)
            )
        }

        val apiPermissionsArr = JSONArray()
        siteApiPermissions.forEach { perm ->
            apiPermissionsArr.put(
                JSONObject()
                    .put("domain", perm.domain)
                    .put("capability", perm.capability.name)
                    .put("decision", perm.decision.name)
                    .put("probeCount", perm.probeCount)
            )
        }

        val shapingOverridesArr = JSONArray()
        siteTrafficShapingOverrides.forEach { ov ->
            shapingOverridesArr.put(
                JSONObject()
                    .put("domainPattern", ov.domainPattern)
                    .put("mode", ov.mode.name)
                    .put("multiplier", ov.mode.multiplier)
            )
        }

        val settingsObj = JSONObject().apply {
            put("httpsOnlyMode", browserSettings.httpsOnlyMode)
            put("sendDntHeader", browserSettings.sendDntHeader)
            put("sendGpcHeader", browserSettings.sendGpcHeader)
            put("blockPopupsEnabled", browserSettings.blockPopupsEnabled)
            put("forceDarkWebContent", browserSettings.forceDarkWebContent)
            put("textZoomPercent", browserSettings.textZoomPercent)
            put("cookiePolicy", browserSettings.cookiePolicy.name)
            put("trackingProtectionLevel", browserSettings.trackingProtectionLevel.name)
            put("autoplayPolicy", browserSettings.autoplayPolicy.name)
            put("dnsOverHttpsEnabled", browserSettings.dnsOverHttpsEnabled)
            put("selectedDnsResolverId", browserSettings.selectedDnsResolverId)
            put("selectedDnsDohUri", browserSettings.selectedDnsResolver.effectiveDohUrl(browserSettings.customNextDnsProfileId))
        }
        applyDnsOverHttpsSettings(
            enabled = browserSettings.dnsOverHttpsEnabled,
            resolver = browserSettings.selectedDnsResolver,
            customNextDnsProfileId = browserSettings.customNextDnsProfileId
        )

        val root = JSONObject().apply {
            put("type", "SYNC_STATE")
            put("profile", profileObj)
            put("chamera", chameraObj)
            put("security", securityObj)
            put("autoUserscripts", scriptsArr)
            put("domainShieldRules", domainRulesArr)
            put("siteDeceptionOverrides", deceptionOverridesArr)
            put("siteApiPermissions", apiPermissionsArr)
            put("siteTrafficShapingOverrides", shapingOverridesArr)
            put("browserSettings", settingsObj)
        }
        lastSyncedStateJson = root
        postExtensionCommand(root)
    }

    private fun attachDelegates(tabId: String, session: GeckoSession) {
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    listener.onTabTitleChanged(tabId, title)
                }
            }

            override fun onFocusRequest(session: GeckoSession) {
                // Allow focused web inputs/date pickers to retain focus cleanly
            }

            override fun onCrash(session: GeckoSession) {
                recoverSessionProcess(tabId, session, "Content process restarted after crash")
            }

            override fun onKill(session: GeckoSession) {
                recoverSessionProcess(tabId, session, "Background tab process recovered from low memory")
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    listener.onTabUrlChanged(tabId, url)
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                canGoBackMap[tabId] = canGoBack
                listener.onTabNavigationState(tabId, canGoBack, canGoForwardMap[tabId] ?: false)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                canGoForwardMap[tabId] = canGoForward
                listener.onTabNavigationState(tabId, canGoBackMap[tabId] ?: false, canGoForward)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val created = listener.onNewSessionRequested(tabId, uri)
                return GeckoResult.fromValue(created)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val htmlPage = buildLoadErrorDataUrl(uri.orEmpty(), error)
                return GeckoResult.fromValue(htmlPage)
            }
        }

        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession,
                historyList: GeckoSession.HistoryDelegate.HistoryList
            ) {
                val idx = historyList.currentIndex
                val canBack = idx > 0
                val canFwd = idx >= 0 && idx < historyList.size - 1
                canGoBackMap[tabId] = canBack
                canGoForwardMap[tabId] = canFwd
                listener.onTabNavigationState(tabId, canBack, canFwd)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                listener.onTabProgress(tabId, 12, true)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                listener.onTabProgress(tabId, progress, progress < 100)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                listener.onTabProgress(tabId, 100, false)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                listener.onTabSecurityChanged(tabId, securityInfo.isSecure)
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<out String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                val reqList = permissions?.toList().orEmpty()
                val requestsCamera = reqList.any { it.contains("CAMERA", ignoreCase = true) }
                // Exclusive Chamera Lock: NEVER allow physical hardware camera permission while Chamera is ON
                if (chameraExclusiveLockActive && requestsCamera) {
                    callback.reject()
                    return
                }
                listener.onHardwareMediaPermissionRequested { granted ->
                    if (granted) callback.grant() else callback.reject()
                }
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                val aSrc = audio?.firstOrNull()
                if (chameraExclusiveLockActive) {
                    // Exclusive Chamera Lock: physical hardware video source is strictly blocked.
                    // Only audio-only requests (no video requested) may proceed to hardware mic.
                    if (video.isNullOrEmpty() && aSrc != null) {
                        callback.grant(null, aSrc)
                    } else {
                        callback.reject()
                    }
                    return
                }
                val vSrc = video?.firstOrNull()
                if (vSrc != null || aSrc != null) {
                    callback.grant(vSrc, aSrc)
                } else {
                    callback.reject()
                }
            }
        }

        // Complete PromptDelegate: fixes missing <input type="date|time|datetime-local|month|week">,
        // <select> dropdown menus, alert(), confirm(), prompt(), color pickers, HTTP Auth,
        // popup confirmations, and <input type="file"> dialogs across all web applications.
        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                listener.onWebPromptRequested(
                    WebPromptRequest.Alert(
                        title = prompt.title.orEmpty(),
                        message = prompt.message.orEmpty(),
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                listener.onWebPromptRequested(
                    WebPromptRequest.Confirm(
                        title = prompt.title.orEmpty(),
                        message = prompt.message.orEmpty(),
                        onResult = { accepted ->
                            val btn = if (accepted) {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE
                            } else {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE
                            }
                            result.complete(prompt.confirm(btn))
                        }
                    )
                )
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                listener.onWebPromptRequested(
                    WebPromptRequest.TextInput(
                        title = prompt.title.orEmpty(),
                        message = prompt.message.orEmpty(),
                        defaultValue = prompt.defaultValue.orEmpty(),
                        onConfirm = { text -> result.complete(prompt.confirm(text)) },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val mode = when (prompt.type) {
                    GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE -> WebChoiceMode.MULTIPLE
                    GeckoSession.PromptDelegate.ChoicePrompt.Type.MENU -> WebChoiceMode.MENU
                    else -> WebChoiceMode.SINGLE
                }
                val flattened = mutableListOf<WebChoiceOption>()
                fun flattenChoices(items: Array<GeckoSession.PromptDelegate.ChoicePrompt.Choice>?, group: String = "") {
                    items?.forEach { c ->
                        if (c.separator) return@forEach
                        val children = c.items
                        if (children != null && children.isNotEmpty()) {
                            flattened.add(
                                WebChoiceOption(
                                    id = "grp_${c.id}",
                                    label = c.label,
                                    isGroupHeader = true
                                )
                            )
                            flattenChoices(children, c.label)
                        } else {
                            flattened.add(
                                WebChoiceOption(
                                    id = c.id,
                                    label = c.label,
                                    selected = c.selected,
                                    disabled = c.disabled,
                                    groupLabel = group
                                )
                            )
                        }
                    }
                }
                flattenChoices(prompt.choices)

                listener.onWebPromptRequested(
                    WebPromptRequest.Choice(
                        title = prompt.title.orEmpty(),
                        message = prompt.message.orEmpty(),
                        mode = mode,
                        options = flattened,
                        onConfirmSingle = { selectedId -> result.complete(prompt.confirm(selectedId)) },
                        onConfirmMultiple = { ids -> result.complete(prompt.confirm(ids.toTypedArray())) },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onDateTimePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.DateTimePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val kind = when (prompt.type) {
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.TIME -> WebDateTimeKind.TIME
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.DATETIME_LOCAL -> WebDateTimeKind.DATETIME_LOCAL
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.MONTH -> WebDateTimeKind.MONTH
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.WEEK -> WebDateTimeKind.WEEK
                    else -> WebDateTimeKind.DATE
                }
                listener.onWebPromptRequested(
                    WebPromptRequest.DateTime(
                        title = prompt.title.orEmpty(),
                        kind = kind,
                        defaultValue = prompt.defaultValue.orEmpty(),
                        minValue = prompt.minValue.orEmpty(),
                        maxValue = prompt.maxValue.orEmpty(),
                        onConfirm = { formatted -> result.complete(prompt.confirm(formatted)) },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onColorPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ColorPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                listener.onWebPromptRequested(
                    WebPromptRequest.ColorPicker(
                        title = prompt.title.orEmpty(),
                        defaultColorHex = prompt.defaultValue.orEmpty(),
                        predefinedHexes = prompt.predefinedValues?.toList().orEmpty(),
                        onConfirm = { hex -> result.complete(prompt.confirm(hex)) },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val flags = prompt.authOptions.flags
                val passwordOnly = (flags and GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0
                listener.onWebPromptRequested(
                    WebPromptRequest.HttpAuth(
                        title = prompt.title.orEmpty(),
                        message = prompt.message.orEmpty(),
                        defaultUsername = prompt.authOptions.username.orEmpty(),
                        passwordOnly = passwordOnly,
                        onConfirm = { user, pass ->
                            if (passwordOnly) result.complete(prompt.confirm(pass))
                            else result.complete(prompt.confirm(user, pass))
                        },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onPopupPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.PopupPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                listener.onWebPromptRequested(
                    WebPromptRequest.PopupConfirm(
                        targetUrl = prompt.targetUri.orEmpty(),
                        onAllow = { result.complete(prompt.confirm(AllowOrDeny.ALLOW)) },
                        onDeny = { result.complete(prompt.confirm(AllowOrDeny.DENY)) }
                    )
                )
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                listener.onWebPromptRequested(
                    WebPromptRequest.FilePicker(
                        title = prompt.title.orEmpty(),
                        mimeTypes = prompt.mimeTypes?.toList().orEmpty(),
                        allowMultiple = allowMultiple,
                        onConfirmUris = { uris ->
                            if (uris.isEmpty()) {
                                result.complete(prompt.dismiss())
                            } else {
                                result.complete(prompt.confirm(context, uris.toTypedArray()))
                            }
                        },
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }
        }
    }

    private fun recoverSessionProcess(tabId: String, session: GeckoSession, reason: String) {
        val rt = runtime ?: return
        runCatching {
            if (!session.isOpen) {
                session.open(rt)
            }
            session.reload()
            listener.onTabProcessRecovered(tabId, reason)
        }.onFailure { err ->
            Log.w("GeckoController", "Session process recovery failed for tab=$tabId", err)
        }
    }

    internal fun buildLoadErrorDataUrl(uri: String, error: WebRequestError): String {
        val safeUri = escapeHtml(uri.ifBlank { "Requested page" })
        val categoryLabel = when (error.category) {
            WebRequestError.ERROR_CATEGORY_SECURITY -> "TLS / Certificate Security Error"
            WebRequestError.ERROR_CATEGORY_NETWORK -> "Network or Proxy Connection Error"
            WebRequestError.ERROR_CATEGORY_CONTENT -> "Content Load Error"
            WebRequestError.ERROR_CATEGORY_URI -> "Invalid Address"
            WebRequestError.ERROR_CATEGORY_PROXY -> "Proxy Gateway Unreachable"
            else -> "Page Load Interrupted"
        }
        val safeCategory = escapeHtml(categoryLabel)
        val hint = when (error.category) {
            WebRequestError.ERROR_CATEGORY_PROXY, WebRequestError.ERROR_CATEGORY_NETWORK ->
                "Check your internet connection, Miraket Network proxy gateway, or DNS-over-HTTPS resolver."
            WebRequestError.ERROR_CATEGORY_SECURITY ->
                "The destination certificate could not be verified safely."
            else ->
                "Verify the address or tap Retry to load the page again."
        }
        val html = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>$safeCategory</title>
              <style>
                body{margin:0;padding:24px;background:#08101c;color:#e2e8f0;font-family:system-ui,-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;box-sizing:border-box}
                .card{max-width:440px;width:100%;background:#111d30;border:1px solid #243957;border-radius:16px;padding:20px}
                .tag{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(16,185,129,.16);color:#10b981;font-size:11px;font-weight:700;letter-spacing:.4px}
                h1{font-size:19px;margin:12px 0 6px}
                p{font-size:13px;color:#94a3b8;line-height:1.5;margin:6px 0}
                .url{font-family:monospace;font-size:12px;color:#38bdf8;word-break:break-all;background:#08101c;padding:8px 10px;border-radius:8px;margin:10px 0}
                button{margin-top:12px;width:100%;padding:12px;border:0;border-radius:10px;background:#10b981;color:#022c1e;font-weight:700;font-size:14px;cursor:pointer}
              </style>
            </head>
            <body>
              <div class="card">
                <span class="tag">MIRAKEST DIAGNOSTIC • CODE ${error.code}</span>
                <h1>$safeCategory</h1>
                <div class="url">$safeUri</div>
                <p>${escapeHtml(hint)}</p>
                <button onclick="location.reload()">Retry Connection</button>
              </div>
            </body>
            </html>
        """.trimIndent()
        val encoded = android.net.Uri.encode(html)
        return "data:text/html;charset=utf-8,$encoded"
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
