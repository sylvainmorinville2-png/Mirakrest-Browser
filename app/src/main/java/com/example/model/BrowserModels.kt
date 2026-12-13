package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.security.MessageDigest
import java.util.UUID

enum class UserAgentPreset(
    val label: String,
    val userAgent: String,
    val platform: String,
    val chUa: String,
    val chMobile: String,
    val chPlatform: String,
    val defaultWebglVendor: String,
    val defaultWebglRenderer: String,
    val defaultViewport: String
) {
    ANDROID_GECKO(
        label = "Android Mobile (Gecko 135)",
        userAgent = "Mozilla/5.0 (Android 15; Mobile; rv:135.0) Gecko/135.0 Firefox/135.0",
        platform = "Linux armv81",
        chUa = "",
        chMobile = "?1",
        chPlatform = "\"Android\"",
        defaultWebglVendor = "Qualcomm",
        defaultWebglRenderer = "Adreno (TM) 750",
        defaultViewport = "412x915"
    ),
    ANDROID_CHROME(
        label = "Android Mobile (Blink 133)",
        userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36",
        platform = "Linux armv81",
        chUa = "\"Chromium\";v=\"133\", \"Google Chrome\";v=\"133\", \"Not(A:Brand\";v=\"99\"",
        chMobile = "?1",
        chPlatform = "\"Android\"",
        defaultWebglVendor = "ARM",
        defaultWebglRenderer = "Mali-G715",
        defaultViewport = "412x915"
    ),
    LINUX_DESKTOP(
        label = "Linux x86_64 (Gecko 135)",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:135.0) Gecko/20100101 Firefox/135.0",
        platform = "Linux x86_64",
        chUa = "",
        chMobile = "?0",
        chPlatform = "\"Linux\"",
        defaultWebglVendor = "Mesa",
        defaultWebglRenderer = "AMD Radeon Graphics (radeonsi, navi31, LLVM 18.1.8)",
        defaultViewport = "1920x1080"
    ),
    WINDOWS_DESKTOP(
        label = "Windows 11 (Blink 133)",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36",
        platform = "Win32",
        chUa = "\"Chromium\";v=\"133\", \"Google Chrome\";v=\"133\", \"Not(A:Brand\";v=\"99\"",
        chMobile = "?0",
        chPlatform = "\"Windows\"",
        defaultWebglVendor = "Google Inc. (NVIDIA)",
        defaultWebglRenderer = "ANGLE (NVIDIA, NVIDIA GeForce RTX 4070 Direct3D11 vs_5_0 ps_5_0)",
        defaultViewport = "1920x1080"
    ),
    IOS_SAFARI(
        label = "iOS 18 iPhone (Safari)",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Mobile/15E148 Safari/604.1",
        platform = "iPhone",
        chUa = "",
        chMobile = "?1",
        chPlatform = "\"iOS\"",
        defaultWebglVendor = "Apple Inc.",
        defaultWebglRenderer = "Apple GPU",
        defaultViewport = "393x852"
    )
}

/**
 * Silicon-Coherent Hardware Clade profiles locking GPU, WebGPU limits, DPR, HDR gamut,
 * MediaCapabilities codec matrix, CPU cores, and memory to real physical device specs.
 */
enum class HardwareClade(
    val label: String,
    val socLabel: String,
    val preferredUaPreset: UserAgentPreset,
    val platform: String,
    val webglVendor: String,
    val webglRenderer: String,
    val webgpuArch: String,
    val webgpuMaxTex2d: Int,
    val screenResolution: String,
    val devicePixelRatio: Float,
    val colorGamut: String,
    val hardwareConcurrency: Int,
    val deviceMemoryGb: Int,
    val supportsAv1Hw: Boolean,
    val supportsHevcHw: Boolean
) {
    SNAPDRAGON_8_GEN3(
        label = "Snapdragon 8 Gen 3",
        socLabel = "Adreno 750 • 8c / 12GB • P3 HDR",
        preferredUaPreset = UserAgentPreset.ANDROID_GECKO,
        platform = "Linux armv81",
        webglVendor = "Qualcomm",
        webglRenderer = "Adreno (TM) 750",
        webgpuArch = "adreno-7xx",
        webgpuMaxTex2d = 16384,
        screenResolution = "412x915",
        devicePixelRatio = 3.0f,
        colorGamut = "p3",
        hardwareConcurrency = 8,
        deviceMemoryGb = 12,
        supportsAv1Hw = true,
        supportsHevcHw = true
    ),
    TENSOR_G4(
        label = "Google Tensor G4",
        socLabel = "Mali-G715 • 8c / 16GB • P3 HDR",
        preferredUaPreset = UserAgentPreset.ANDROID_CHROME,
        platform = "Linux armv81",
        webglVendor = "ARM",
        webglRenderer = "Mali-G715",
        webgpuArch = "valhall-g715",
        webgpuMaxTex2d = 8192,
        screenResolution = "412x915",
        devicePixelRatio = 3.0f,
        colorGamut = "p3",
        hardwareConcurrency = 8,
        deviceMemoryGb = 16,
        supportsAv1Hw = true,
        supportsHevcHw = true
    ),
    APPLE_A18_PRO(
        label = "Apple A18 Pro",
        socLabel = "Apple GPU • 6c / 8GB • P3",
        preferredUaPreset = UserAgentPreset.IOS_SAFARI,
        platform = "iPhone",
        webglVendor = "Apple Inc.",
        webglRenderer = "Apple GPU",
        webgpuArch = "apple-gpu-gen9",
        webgpuMaxTex2d = 16384,
        screenResolution = "393x852",
        devicePixelRatio = 3.0f,
        colorGamut = "p3",
        hardwareConcurrency = 6,
        deviceMemoryGb = 8,
        supportsAv1Hw = true,
        supportsHevcHw = true
    ),
    DESKTOP_AMD_LINUX(
        label = "AMD Navi31 Linux",
        socLabel = "Radeon Navi31 • 16c / 16GB • sRGB",
        preferredUaPreset = UserAgentPreset.LINUX_DESKTOP,
        platform = "Linux x86_64",
        webglVendor = "Mesa",
        webglRenderer = "AMD Radeon Graphics (radeonsi, navi31, LLVM 18.1.8)",
        webgpuArch = "rdna3",
        webgpuMaxTex2d = 16384,
        screenResolution = "1920x1080",
        devicePixelRatio = 1.0f,
        colorGamut = "srgb",
        hardwareConcurrency = 16,
        deviceMemoryGb = 16,
        supportsAv1Hw = true,
        supportsHevcHw = true
    ),
    DESKTOP_RTX_WIN11(
        label = "NVIDIA RTX 4070 Win11",
        socLabel = "ANGLE D3D11 • 16c / 32GB • P3",
        preferredUaPreset = UserAgentPreset.WINDOWS_DESKTOP,
        platform = "Win32",
        webglVendor = "Google Inc. (NVIDIA)",
        webglRenderer = "ANGLE (NVIDIA, NVIDIA GeForce RTX 4070 Direct3D11 vs_5_0 ps_5_0)",
        webgpuArch = "ada-lovelace",
        webgpuMaxTex2d = 16384,
        screenResolution = "1920x1080",
        devicePixelRatio = 1.25f,
        colorGamut = "p3",
        hardwareConcurrency = 16,
        deviceMemoryGb = 32,
        supportsAv1Hw = true,
        supportsHevcHw = true
    )
}

enum class ImuPhysicsMode(val label: String, val detail: String) {
    HANDHELD_COUPLED("Handheld Coupled", "Synthesizes natural hand micro-tremor coupled to touch/scroll events"),
    DESK_REST("Desk Rest", "Subtle micro-noise floor with flat gravity vector on surface"),
    WALKING_GAIT("Walking Gait", "Periodic human stride accelerometer & gyro wave"),
    SUPPRESSED("Strict Block", "Drops devicemotion/deviceorientation listeners completely")
}

enum class NetworkRadioPreset(
    val label: String,
    val effectiveType: String,
    val connectionType: String,
    val rttMs: Int,
    val downlinkMbps: Float,
    val tlsProfileLabel: String
) {
    FIVE_G_CARRIER("5G Carrier (CGNAT)", "4g", "cellular", 38, 42.5f, "Mobile H3/QUIC • MTU 1420"),
    FOUR_G_LTE("4G LTE Mobile", "4g", "cellular", 62, 16.4f, "Mobile H2/H3 • MTU 1420"),
    RESIDENTIAL_WIFI("Residential Wi-Fi", "4g", "wifi", 18, 94.0f, "Wi-Fi H3/QUIC • MTU 1500"),
    PROXY_ALIGNED("Proxy Exit Sync", "4g", "other", 85, 24.0f, "Split-Stack JA4 Aligned")
}

enum class WebRtcPolicy(val label: String) {
    DEFAULT("Standard ICE"),
    PROXY_ONLY("Force Proxy / Relay Only"),
    DISABLED("Strict Block (No PeerConnection)")
}

enum class ProxyProtocol(val label: String) {
    NONE("Direct Connection"),
    HTTP("HTTP Connect"),
    SOCKS5("SOCKS5")
}

@Entity(tableName = "container_profiles")
data class ContainerProfile(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val contextId: String = "ctx_${UUID.randomUUID().toString().take(8)}",
    val badgeColorHex: Long = 0xFF10B981,
    val hardwareCladeName: String = HardwareClade.SNAPDRAGON_8_GEN3.name,
    val uaPresetName: String = UserAgentPreset.ANDROID_GECKO.name,
    val customUserAgent: String = "",
    val platformOverride: String = "Linux armv81",
    val webglVendor: String = "Qualcomm",
    val webglRenderer: String = "Adreno (TM) 750",
    val webgpuArch: String = "adreno-7xx",
    val webgpuMaxTex2d: Int = 16384,
    val hardwareConcurrency: Int = 8,
    val deviceMemoryGb: Int = 12,
    val screenResolution: String = "412x915",
    val devicePixelRatio: Float = 3.0f,
    val colorGamut: String = "p3",
    val timezoneId: String = "UTC",
    val localeTag: String = "en-US",
    val canvasNoiseSeed: Int = 48192,
    val audioNoiseSeed: Int = 91823,
    // Biomechanical Touch & Coupled IMU Kinematics
    val touchKinematicsEnabled: Boolean = true,
    val imuPhysicsModeName: String = ImuPhysicsMode.HANDHELD_COUPLED.name,
    // Temporal "Living Profile" Evolution (Anti-Stasis)
    val livingProfileEnabled: Boolean = true,
    val profileAgeDays: Int = 24,
    val batteryLevelPercent: Int = 78,
    val batteryCharging: Boolean = false,
    val circadianColorSchemeEnabled: Boolean = true,
    // Split-Stack Network & Radio Alignment
    val networkRadioPresetName: String = NetworkRadioPreset.FIVE_G_CARRIER.name,
    val webrtcPolicyName: String = WebRtcPolicy.PROXY_ONLY.name,
    val sensorShieldEnabled: Boolean = true,
    val fingerprinterTripwireEnabled: Boolean = true,
    val clientHintsAlignEnabled: Boolean = true,
    // Microarchitectural Side-Channel & Hermetic Font Shield
    val timingGovernorEnabled: Boolean = true,
    val timingJitterUs: Int = 120,
    val hermeticFontMetricsEnabled: Boolean = true,
    // Adversarial Self-Audit HUD ("Live Creep Meter") & Zero-Knowledge Seed Vault
    val creepMeterHudEnabled: Boolean = true,
    val vaultSeedFingerprint: String = "zk_7f4a9c2e",
    // Mobile Device Preset & Synthetic Hardware Identity (IMEI, Serial, Android ID, Ad ID, MACs, Widevine)
    val mobileDevicePresetName: String = MobileDevicePreset.SAMSUNG_S26_ULTRA.name,
    val deviceBrand: String = "Samsung",
    val deviceModelCode: String = "SM-S948U1",
    val deviceTac: String = "35291338",
    val deviceImei: String = "352913384819205",
    val deviceSerial: String = "R5CX9K48192",
    val androidId: String = "a9f4c821e70b3d54",
    val advertisingId: String = "4f8c2a19-6d3e-4b71-9e12-8a4c5f7b2d90",
    val wifiMacAddress: String = "2C:BA:BA:4A:7E:19",
    val bluetoothMacAddress: String = "2C:BA:BA:4A:7E:1A",
    val widevineId: String = "8F3C9A1E4B7D2056C4E8A1903F7B2D6E",
    val widevineLevel: String = "L1",
    // Telecom Carrier & SIM Identity (MCC, MNC, PLMN, TADIG, APN, IMSI, ICCID)
    val telecomCarrierPresetName: String = TelecomCarrierPreset.US_TMOBILE.name,
    val carrierName: String = "T-Mobile US",
    val carrierCountryIso: String = "us",
    val carrierMcc: String = "310",
    val carrierMnc: String = "260",
    val carrierPlmn: String = "310260",
    val carrierTadig: String = "USAW6",
    val carrierApn: String = "fast.t-mobile.com",
    val carrierImsi: String = "310260481920374",
    val carrierIccid: String = "8901260481920374129",
    val autoRotateFingerprintOnPreset: Boolean = true,
    // Per-Profile Proxy, ProxMint Residential Targeting & Exit Geo-Lock Telemetry
    val proxyProtocolName: String = ProxyProtocol.NONE.name,
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val proxyUsername: String = "",
    val proxyPassword: String = "",
    val proxMintEnabled: Boolean = false,
    val proxMintBaseUsername: String = "",
    val proxMintSessionModeName: String = ProxMintSessionMode.STICKY_USERNAME.name,
    val proxMintCountryCode: String = "",
    val proxMintState: String = "",
    val proxMintCity: String = "",
    val proxMintZip: String = "",
    val proxMintAsn: String = "",
    val proxMintStickySessionId: String = "mk7a9c2e",
    val proxMintStickyTtlMinutes: Int = 30,
    val proxMintStickyPort: Int = 10420,
    val lastProxyExitIp: String = "",
    val lastProxyExitSummary: String = "",
    val dohEndpoint: String = "https://cloudflare-dns.com/dns-query",
    // Virtual Geolocation & Movement Jitter
    val geoSpoofEnabled: Boolean = true,
    val geoLatitude: Double = 40.7128,
    val geoLongitude: Double = -74.0060,
    val geoAccuracyMeters: Float = 22f,
    val geoCityLabel: String = "New York, US",
    val geoDriftEnabled: Boolean = true,
    // Network Tracker Defense & Browser Surface Anti-Fingerprinting Hardening
    val stripTrackingParamsEnabled: Boolean = true,
    val trimCrossSiteRefererEnabled: Boolean = true,
    val bounceTrackerDefenseEnabled: Boolean = true,
    val speechVoicesAlignEnabled: Boolean = true,
    val cssMediaHardenEnabled: Boolean = true,
    val clipboardGuardEnabled: Boolean = true,
    val autofillGuardEnabled: Boolean = true,
    val canvasDifferentialAuditEnabled: Boolean = true,
    val deviceCoherentMediaLabelsEnabled: Boolean = true,
    // Ephemeral Burner Container Flag (auto-shreds Gecko contextId on tab close)
    val isEphemeralBurner: Boolean = false,
    // Graduated Layered Deception Engine (Experimental — OFF by default; opt-in via Antidetect/Privacy submenu)
    val polymorphicDeceptionEnabled: Boolean = false,
    val deceptionLevelName: String = DeceptionLevel.STANDARD.name,
    val deceptionAutoFreezeEnabled: Boolean = true,
    val aggressiveTimeDriftMinutes: Int = 15,
    val aggressiveIdentityFissionEnabled: Boolean = true,
    val aggressiveClickScrollTarpitEnabled: Boolean = true,
    val aggressiveDecoyPersonasEnabled: Boolean = true,
    val labFlagVersion: String = DeceptionEngine.LAB_FLAG_VERSION,
    val labExperimentalUnlocked: Boolean = false,
    val labGradientAdversarialMorphEnabled: Boolean = false,
    val labP2pSeedPoolEnabled: Boolean = false,
    val labGraphFusionAttackEnabled: Boolean = false,
    // CookieBot Session Warm-Up (populates realistic browsing history & first-party footprints)
    val cookieBotEnabled: Boolean = false,
    val cookieBotPersonaName: String = CookieBotPersona.GENERAL_CONSUMER.name,
    val cookieBotSeededCount: Int = 0,
    // #6 Human-Cadence Traffic Shaping (Experimental — OFF by default)
    val humanCadenceShapingEnabled: Boolean = false,
    val trafficShapingMoodName: String = SessionCadenceMood.FAST_READER.name,
    val trafficShapingMaxConcurrentBg: Int = 3,
    val trafficShapingMaxDelayMs: Int = 2200,
    val trafficShapingOrderPerturbEnabled: Boolean = true,
    // #12 Consent-Aware API Degradation (Experimental — OFF by default)
    val consentApiDegradationEnabled: Boolean = false,
    val consentAutoEscalateThreshold: Int = 3,
    // CAPTCHA & Web Form Compatibility Shield (ON by default — prevents reCAPTCHA/Turnstile breakage)
    val captchaCompatibilityShieldEnabled: Boolean = true,
    // Native C++ Gecko Config, HTTP/2 Akamai / TLS JA4 Wire Coherence & Anti-Bot Stealth Layers
    val cppGeckoEngineHardeningEnabled: Boolean = true,
    val http2AkamaiCoherentModeEnabled: Boolean = false,
    val zeroRaceDocStartStealthEnabled: Boolean = true,
    val workerAndIframeRealmSyncEnabled: Boolean = true,
    val descriptorAndStackHygieneEnabled: Boolean = true
) {
    val mobileDevicePreset: MobileDevicePreset
        get() = runCatching { MobileDevicePreset.valueOf(mobileDevicePresetName) }.getOrDefault(MobileDevicePreset.SAMSUNG_S26_ULTRA)

    val telecomCarrierPreset: TelecomCarrierPreset
        get() = runCatching { TelecomCarrierPreset.valueOf(telecomCarrierPresetName) }.getOrDefault(TelecomCarrierPreset.US_TMOBILE)

    val hardwareClade: HardwareClade
        get() = runCatching { HardwareClade.valueOf(hardwareCladeName) }.getOrDefault(HardwareClade.SNAPDRAGON_8_GEN3)

    val uaPreset: UserAgentPreset
        get() = runCatching { UserAgentPreset.valueOf(uaPresetName) }.getOrDefault(UserAgentPreset.ANDROID_GECKO)

    val effectiveUserAgent: String
        get() = customUserAgent.ifBlank { uaPreset.userAgent }

    val imuPhysicsMode: ImuPhysicsMode
        get() = runCatching { ImuPhysicsMode.valueOf(imuPhysicsModeName) }.getOrDefault(ImuPhysicsMode.HANDHELD_COUPLED)

    val networkRadioPreset: NetworkRadioPreset
        get() = runCatching { NetworkRadioPreset.valueOf(networkRadioPresetName) }.getOrDefault(NetworkRadioPreset.FIVE_G_CARRIER)

    val webrtcPolicy: WebRtcPolicy
        get() = runCatching { WebRtcPolicy.valueOf(webrtcPolicyName) }.getOrDefault(WebRtcPolicy.PROXY_ONLY)

    val proxyProtocol: ProxyProtocol
        get() = runCatching { ProxyProtocol.valueOf(proxyProtocolName) }.getOrDefault(ProxyProtocol.NONE)

    val proxMintSessionMode: ProxMintSessionMode
        get() = runCatching { ProxMintSessionMode.valueOf(proxMintSessionModeName) }.getOrDefault(ProxMintSessionMode.STICKY_USERNAME)

    val deceptionLevel: DeceptionLevel
        get() = runCatching { DeceptionLevel.valueOf(deceptionLevelName) }.getOrDefault(DeceptionLevel.STANDARD)

    val cookieBotPersona: CookieBotPersona
        get() = runCatching { CookieBotPersona.valueOf(cookieBotPersonaName) }.getOrDefault(CookieBotPersona.GENERAL_CONSUMER)

    val trafficShapingMood: SessionCadenceMood
        get() = runCatching { SessionCadenceMood.valueOf(trafficShapingMoodName) }.getOrDefault(SessionCadenceMood.FAST_READER)

    /**
     * Switches Deception Level reversibly without identity bleed by rotating the Gecko
     * container storage contextId cleanly per level transition.
     */
    fun withDeceptionLevelReversible(level: DeceptionLevel): ContainerProfile {
        if (deceptionLevel == level) return this
        val freshCtx = "ctx_${level.name.lowercase().take(3)}_${UUID.randomUUID().toString().take(8)}"
        return copy(
            deceptionLevelName = level.name,
            contextId = freshCtx
        )
    }

    /**
     * Applies a verified Silicon Hardware Clade in cross-signal lockstep.
     */
    fun withHardwareClade(clade: HardwareClade): ContainerProfile {
        return copy(
            hardwareCladeName = clade.name,
            uaPresetName = clade.preferredUaPreset.name,
            customUserAgent = "",
            platformOverride = clade.platform,
            webglVendor = clade.webglVendor,
            webglRenderer = clade.webglRenderer,
            webgpuArch = clade.webgpuArch,
            webgpuMaxTex2d = clade.webgpuMaxTex2d,
            screenResolution = clade.screenResolution,
            devicePixelRatio = clade.devicePixelRatio,
            colorGamut = clade.colorGamut,
            hardwareConcurrency = clade.hardwareConcurrency,
            deviceMemoryGb = clade.deviceMemoryGb,
            networkRadioPresetName = if (clade == HardwareClade.DESKTOP_AMD_LINUX || clade == HardwareClade.DESKTOP_RTX_WIN11) {
                NetworkRadioPreset.RESIDENTIAL_WIFI.name
            } else {
                NetworkRadioPreset.FIVE_G_CARRIER.name
            }
        )
    }

    /**
     * Zero-Knowledge Deterministic Seed Derivation: derives consistent Canvas, Audio,
     * and hardware entropy seeds purely locally from a master passphrase/seed string.
     */
    fun withDerivedVaultSeed(masterPassphrase: String): ContainerProfile {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${masterPassphrase.trim()}|$hardwareCladeName".toByteArray(Charsets.UTF_8))
        val cSeed = (((digest[0].toInt() and 0xFF) shl 8) or (digest[1].toInt() and 0xFF)).coerceAtLeast(1024)
        val aSeed = (((digest[2].toInt() and 0xFF) shl 8) or (digest[3].toInt() and 0xFF)).coerceAtLeast(1024)
        val fpHex = digest.take(4).joinToString("") { "%02x".format(it) }
        return copy(
            canvasNoiseSeed = cSeed,
            audioNoiseSeed = aSeed,
            vaultSeedFingerprint = "zk_$fpHex"
        )
    }

    /**
     * One-click Mobile Device Preset: applies hardware clade, model User-Agent, and generates
     * fresh Luhn-checked IMEI, serial number, Android ID, Advertising ID, Wi-Fi/BT MACs, and Widevine ID.
     * Optionally rotates Canvas/Audio/Living-Profile fingerprint entropy as well.
     */
    fun withMobileDevicePreset(
        preset: MobileDevicePreset,
        rotateFingerprint: Boolean = autoRotateFingerprintOnPreset
    ): ContainerProfile {
        val gen = MobileIdentityGenerator.generateDeviceIdentity(preset)
        val base = withHardwareClade(preset.hardwareClade).copy(
            mobileDevicePresetName = preset.name,
            deviceBrand = preset.brand,
            deviceModelCode = preset.modelCode,
            deviceTac = preset.tac8,
            deviceImei = gen.imei,
            deviceSerial = gen.serialNumber,
            androidId = gen.androidId,
            advertisingId = gen.advertisingId,
            wifiMacAddress = gen.wifiMac,
            bluetoothMacAddress = gen.bluetoothMac,
            widevineId = gen.widevineId,
            widevineLevel = gen.widevineLevel,
            customUserAgent = preset.customUa
        )
        return if (rotateFingerprint) base.rotateFingerprintEntropy() else base
    }

    /**
     * One-click Telecom Carrier Preset: applies MCC/MNC/PLMN/TADIG/APN, generates mathematically
     * valid 15-digit IMSI + Luhn-checked 19-digit ICCID, and aligns timezone/locale/5G radio state.
     * Optionally rotates Canvas/Audio fingerprint entropy as well.
     */
    fun withTelecomCarrierPreset(
        carrier: TelecomCarrierPreset,
        rotateFingerprint: Boolean = autoRotateFingerprintOnPreset
    ): ContainerProfile {
        val sim = MobileIdentityGenerator.generateSimIdentity(carrier)
        val base = copy(
            telecomCarrierPresetName = carrier.name,
            carrierName = carrier.displayName,
            carrierCountryIso = carrier.countryIso,
            carrierMcc = carrier.mcc,
            carrierMnc = carrier.mnc,
            carrierPlmn = carrier.plmnId,
            carrierTadig = carrier.tadig,
            carrierApn = carrier.primaryApn,
            carrierImsi = sim.imsi,
            carrierIccid = sim.iccid,
            timezoneId = carrier.defaultTimezone,
            localeTag = carrier.defaultLocale,
            networkRadioPresetName = NetworkRadioPreset.FIVE_G_CARRIER.name
        )
        return if (rotateFingerprint) base.rotateFingerprintEntropy() else base
    }

    /**
     * Rotates all synthetic mobile hardware IDs (keeping the selected device TAC), SIM IMSI/ICCID
     * (keeping the selected carrier MCC/MNC/IIN), and optionally Canvas/Audio/Living fingerprint seeds.
     */
    fun rotateSyntheticIdentity(rotateFingerprint: Boolean = true): ContainerProfile {
        val dev = MobileIdentityGenerator.generateDeviceIdentity(mobileDevicePreset)
        val sim = MobileIdentityGenerator.generateSimIdentity(telecomCarrierPreset)
        val updated = copy(
            deviceImei = dev.imei,
            deviceSerial = dev.serialNumber,
            androidId = dev.androidId,
            advertisingId = dev.advertisingId,
            wifiMacAddress = dev.wifiMac,
            bluetoothMacAddress = dev.bluetoothMac,
            widevineId = dev.widevineId,
            widevineLevel = dev.widevineLevel,
            carrierImsi = sim.imsi,
            carrierIccid = sim.iccid
        )
        return if (rotateFingerprint) updated.rotateFingerprintEntropy() else updated
    }

    private fun rotateFingerprintEntropy(): ContainerProfile {
        val newCanvas = (10000..99999).random()
        val newAudio = (10000..99999).random()
        val newBattery = (28..91).random()
        val newAge = (7..140).random()
        val tag = UUID.randomUUID().toString().replace("-", "").take(8)
        return copy(
            canvasNoiseSeed = newCanvas,
            audioNoiseSeed = newAudio,
            batteryLevelPercent = newBattery,
            profileAgeDays = newAge,
            vaultSeedFingerprint = "zk_$tag"
        )
    }
}

data class CoherenceIssue(
    val severity: String, // "HIGH", "MEDIUM", "LOW"
    val title: String,
    val detail: String
)

data class CoherenceReport(
    val score: Int,
    val statusLabel: String,
    val issues: List<CoherenceIssue>
)

object FingerprintCoherenceValidator {
    fun validate(profile: ContainerProfile): CoherenceReport {
        val issues = mutableListOf<CoherenceIssue>()
        var penalty = 0
        val ua = profile.effectiveUserAgent.lowercase()
        val platform = profile.platformOverride.lowercase()
        val renderer = profile.webglRenderer.lowercase()
        val vendor = profile.webglVendor.lowercase()
        val resParts = profile.screenResolution.lowercase().split("x").mapNotNull { it.trim().toIntOrNull() }
        val width = resParts.getOrElse(0) { 412 }

        // 1. Engine vs OS coherence checks
        if (ua.contains("iphone") || ua.contains("cpu iphone os")) {
            penalty += 25
            issues.add(
                CoherenceIssue(
                    "HIGH",
                    "iOS Safari UA on Gecko Engine",
                    "Gecko JS globals (SpiderMonkey stack format) differ from WebKit JavaScriptCore."
                )
            )
            if (!vendor.contains("apple") && !renderer.contains("apple")) {
                penalty += 25
                issues.add(
                    CoherenceIssue(
                        "HIGH",
                        "Non-Apple WebGL GPU on iOS Profile",
                        "iOS devices exclusively report Apple Inc. / Apple GPU, but '${profile.webglRenderer}' is configured."
                    )
                )
            }
            if (!platform.contains("iphone") && !platform.contains("ipad")) {
                penalty += 15
                issues.add(
                    CoherenceIssue(
                        "MEDIUM",
                        "navigator.platform Mismatch",
                        "iOS UA expects navigator.platform='iPhone', currently '${profile.platformOverride}'."
                    )
                )
            }
        }

        if (ua.contains("windows nt")) {
            if (!platform.contains("win")) {
                penalty += 20
                issues.add(
                    CoherenceIssue(
                        "HIGH",
                        "Windows UA with Non-Win32 Platform",
                        "Windows browsers report navigator.platform='Win32', found '${profile.platformOverride}'."
                    )
                )
            }
            if (renderer.contains("adreno") || renderer.contains("mali") || renderer.contains("apple")) {
                penalty += 20
                issues.add(
                    CoherenceIssue(
                        "HIGH",
                        "Mobile SoC GPU on Windows Desktop UA",
                        "Desktop Windows typically uses ANGLE Direct3D11 (NVIDIA/AMD/Intel), not '${profile.webglRenderer}'."
                    )
                )
            }
            if (width < 900) {
                penalty += 12
                issues.add(
                    CoherenceIssue(
                        "MEDIUM",
                        "Mobile Screen Metrics on Desktop UA",
                        "Screen width ${width}px is unusually narrow for a Windows desktop monitor."
                    )
                )
            }
        }

        if (ua.contains("android")) {
            if (platform.contains("win") || platform.contains("mac") || platform.contains("iphone")) {
                penalty += 20
                issues.add(
                    CoherenceIssue(
                        "HIGH",
                        "Android UA with Non-Linux Platform",
                        "Android browsers report 'Linux armv81' or 'Linux aarch64', found '${profile.platformOverride}'."
                    )
                )
            }
            if (renderer.contains("direct3d")) {
                penalty += 25
                issues.add(
                    CoherenceIssue(
                        "HIGH",
                        "Direct3D Renderer on Android OS",
                        "Direct3D ANGLE does not exist on Android OpenGL ES / Vulkan stacks."
                    )
                )
            }
            if (width > 1200) {
                penalty += 10
                issues.add(
                    CoherenceIssue(
                        "LOW",
                        "Desktop Resolution on Mobile UA",
                        "Mobile Android portraits usually report CSS viewport width between 360px and 480px."
                    )
                )
            }
            // Check WebGL vs WebGPU silicon clade agreement
            if ((renderer.contains("adreno") && !profile.webgpuArch.contains("adreno")) ||
                (renderer.contains("mali") && !profile.webgpuArch.contains("valhall") && !profile.webgpuArch.contains("mali"))
            ) {
                penalty += 15
                issues.add(
                    CoherenceIssue(
                        "MEDIUM",
                        "WebGL vs. WebGPU Silicon Mismatch",
                        "WebGL reports '${profile.webglRenderer}' while WebGPU adapter arch is '${profile.webgpuArch}'."
                    )
                )
            }
        }

        // 2. Desktop UA with Cellular 5G/LTE Radio Contradiction
        val isDesktopUa = ua.contains("windows nt") || ua.contains("x11; linux")
        if (isDesktopUa && profile.networkRadioPreset.connectionType == "cellular") {
            penalty += 12
            issues.add(
                CoherenceIssue(
                    "MEDIUM",
                    "Cellular Carrier Radio on Desktop Persona",
                    "Desktop browsers rarely expose navigator.connection.type='cellular'; switch to Residential Wi-Fi."
                )
            )
        }

        // 3. Static-Profile Stasis Risk (Living Profile disabled + 100% static charging battery)
        if (!profile.livingProfileEnabled && profile.batteryLevelPercent == 100 && profile.batteryCharging) {
            penalty += 8
            issues.add(
                CoherenceIssue(
                    "LOW",
                    "Static Battery & Anti-Stasis Disabled",
                    "Constant 100% AC charging with Living Profile disabled increases ML static-profile scoring."
                )
            )
        }

        // 4. Headless / Zeroed IMU Risk on Mobile Persona
        if (ua.contains("android") && profile.imuPhysicsMode == ImuPhysicsMode.SUPPRESSED && profile.sensorShieldEnabled) {
            penalty += 6
            issues.add(
                CoherenceIssue(
                    "LOW",
                    "Strict IMU Suppression on Mobile Persona",
                    "Zeroing all gyroscope/accelerometer events can resemble headless emulators; Handheld Coupled physics is stealthier."
                )
            )
        }

        // 5. Locale vs Timezone Pre-Flight Check
        if (profile.timezoneId.startsWith("Europe/", true) && profile.localeTag.equals("en-US", true) && profile.proxyProtocol != ProxyProtocol.NONE) {
            penalty += 10
            issues.add(
                CoherenceIssue(
                    "MEDIUM",
                    "European Timezone Paired With en-US Locale",
                    "Timezone ${profile.timezoneId} conflicts with Accept-Language '${profile.localeTag}'."
                )
            )
        }

        if (ua.contains("gecko/") && profile.clientHintsAlignEnabled && profile.uaPreset.chUa.isNotBlank()) {
            penalty += 10
            issues.add(
                CoherenceIssue(
                    "LOW",
                    "Sec-CH-UA Sent with Gecko UA",
                    "Gecko-engine user agents do not send Chromium Sec-CH-UA brand headers by default."
                )
            )
        }

        if (profile.proxyProtocol != ProxyProtocol.NONE && profile.webrtcPolicy == WebRtcPolicy.DEFAULT) {
            penalty += 20
            issues.add(
                CoherenceIssue(
                    "HIGH",
                    "Proxy Enabled Without WebRTC Leak Lock",
                    "Standard WebRTC ICE STUN probes can bypass HTTP/SOCKS proxies and expose real interface IPs."
                )
            )
        }

        if (profile.hardwareConcurrency !in listOf(2, 4, 6, 8, 10, 12, 16, 24, 32)) {
            penalty += 8
            issues.add(
                CoherenceIssue(
                    "LOW",
                    "Atypical CPU Core Count (${profile.hardwareConcurrency})",
                    "Non-standard hardwareConcurrency increases fingerprint uniqueness entropy."
                )
            )
        }

        // 6. Mobile Telephony & SIM Mathematical Alignment Checks
        if (profile.deviceImei.isNotBlank() && (!MobileIdentityGenerator.verifyLuhn(profile.deviceImei) || profile.deviceImei.length != 15)) {
            penalty += 12
            issues.add(
                CoherenceIssue(
                    "HIGH",
                    "Invalid IMEI Luhn Checksum",
                    "IMEI '${profile.deviceImei}' must be 15 digits with a valid Luhn check digit."
                )
            )
        }
        if (profile.carrierIccid.isNotBlank() && !MobileIdentityGenerator.verifyLuhn(profile.carrierIccid)) {
            penalty += 10
            issues.add(
                CoherenceIssue(
                    "MEDIUM",
                    "Invalid ICCID Luhn Checksum",
                    "SIM ICCID '${profile.carrierIccid}' fails Mod-10 Luhn validation."
                )
            )
        }
        if (profile.carrierImsi.isNotBlank() && (profile.carrierImsi.length != 15 || !profile.carrierImsi.startsWith(profile.carrierPlmn))) {
            penalty += 12
            issues.add(
                CoherenceIssue(
                    "MEDIUM",
                    "IMSI / PLMN Prefix Mismatch",
                    "IMSI must be 15 digits starting with Home PLMN '${profile.carrierPlmn}'."
                )
            )
        }
        if (profile.carrierCountryIso.equals("gb", true) && profile.timezoneId.startsWith("America/", true)) {
            penalty += 10
            issues.add(
                CoherenceIssue(
                    "MEDIUM",
                    "UK Carrier SIM Paired With North American Timezone",
                    "Carrier '${profile.carrierName}' (GB) expects Europe/London timezone instead of '${profile.timezoneId}'."
                )
            )
        }

        val score = (100 - penalty).coerceIn(10, 100)
        val label = when {
            score >= 90 -> "Coherent & Low Entropy"
            score >= 70 -> "Moderate Drift"
            else -> "High Detection Risk"
        }
        return CoherenceReport(score = score, statusLabel = label, issues = issues)
    }

    fun autoAlign(profile: ContainerProfile): ContainerProfile {
        val targetClade = when (profile.uaPreset) {
            UserAgentPreset.IOS_SAFARI, UserAgentPreset.ANDROID_GECKO -> HardwareClade.SNAPDRAGON_8_GEN3
            UserAgentPreset.ANDROID_CHROME -> HardwareClade.TENSOR_G4
            UserAgentPreset.LINUX_DESKTOP -> HardwareClade.DESKTOP_AMD_LINUX
            UserAgentPreset.WINDOWS_DESKTOP -> HardwareClade.DESKTOP_RTX_WIN11
        }
        val carrier = profile.telecomCarrierPreset
        val fixedImei = if (profile.deviceImei.length == 15 && MobileIdentityGenerator.verifyLuhn(profile.deviceImei)) {
            profile.deviceImei
        } else {
            MobileIdentityGenerator.buildValidImei(profile.mobileDevicePreset.tac8, profile.mobileDevicePreset.sampleSnr6)
        }
        val fixedSim = if (profile.carrierImsi.length == 15 && profile.carrierImsi.startsWith(carrier.plmnId) && MobileIdentityGenerator.verifyLuhn(profile.carrierIccid)) {
            GeneratedSimIdentity(profile.carrierImsi, profile.carrierIccid)
        } else {
            MobileIdentityGenerator.generateSimIdentity(carrier)
        }
        return profile.withHardwareClade(targetClade).copy(
            deviceImei = fixedImei,
            carrierImsi = fixedSim.imsi,
            carrierIccid = fixedSim.iccid,
            timezoneId = carrier.defaultTimezone,
            localeTag = carrier.defaultLocale,
            webrtcPolicyName = WebRtcPolicy.PROXY_ONLY.name,
            imuPhysicsModeName = if (targetClade == HardwareClade.DESKTOP_AMD_LINUX || targetClade == HardwareClade.DESKTOP_RTX_WIN11) {
                ImuPhysicsMode.DESK_REST.name
            } else {
                ImuPhysicsMode.HANDHELD_COUPLED.name
            },
            livingProfileEnabled = true,
            batteryLevelPercent = if (profile.batteryLevelPercent >= 99) 76 else profile.batteryLevelPercent,
            batteryCharging = false,
            timingGovernorEnabled = true,
            hermeticFontMetricsEnabled = true,
            touchKinematicsEnabled = true
        )
    }
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "about:newtab",
    val profileId: String,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val isSecure: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val securityGrade: String = "A"
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val url: String,
    val category: String = "Dev & QA",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String,
    val code: String,
    val runAtDocumentStart: Boolean = false,
    val enabled: Boolean = false
)

@Entity(tableName = "scope_rules")
data class ScopeRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hostPattern: String,
    val notes: String = "Authorized QA Target",
    val enabled: Boolean = true
)

@Entity(tableName = "domain_shield_rules")
data class DomainShieldRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val domainPattern: String,
    val relaxCanvasWebgl: Boolean = true,
    val relaxFonts: Boolean = false,
    val relaxTiming: Boolean = false,
    val relaxClipboard: Boolean = false,
    val relaxWebRtc: Boolean = false,
    val notes: String = "Trusted Site Override"
)
