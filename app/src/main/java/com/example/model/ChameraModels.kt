package com.example.model

enum class ChameraSourceType(val label: String, val subtitle: String) {
    SYNTH_SMPTE("SMPTE Test Bars", "HD color bars, live timecode, FPS & audio tone"),
    SYNTH_QR_MATRIX("Dynamic QR / Payload", "Live scannable QR matrix card for scanner QA"),
    STATIC_IMAGE("Uploaded Image (JPG/PNG)", "Render local .jpg, .jpeg, or .png image into feed"),
    VIDEO_LOOP("Uploaded Video (.MP4)", "Stream local .mp4 video with Play/Pause/Stop"),
    PRIVACY_SLATE("Privacy Shield Slate", "Clean 'Camera Paused' placeholder feed"),
    PHYSICAL_PASS("Physical Camera", "Passthrough hardware camera (requires permission)")
}

enum class ChameraPlaybackState(val label: String) {
    PLAYING("LIVE / PLAYING"),
    PAUSED("PAUSED"),
    STOPPED("STOPPED")
}

enum class ChameraResolution(val label: String, val width: Int, val height: Int) {
    SD_480P("480p (640x480)", 640, 480),
    HD_720P("720p HD (1280x720)", 1280, 720),
    FHD_1080P("1080p FHD (1920x1080)", 1920, 1080)
}

enum class ChameraFitMode(val label: String) {
    COVER("Cover / Fill"),
    CONTAIN("Contain / Letterbox"),
    STRETCH("Exact Stretch")
}

enum class ChameraSensorType(
    val label: String,
    val shortBadge: String,
    val rollingShutterUs: Int,
    val defaultIso: Int,
    val apertureF: Float,
    val baseRadialK1: Float,
    val baseRadialK2: Float
) {
    SONY_IMX_STACKED_CMOS(
        label = "Sony IMX Stacked CMOS (Bayer RGGB)",
        shortBadge = "Sony IMX CMOS",
        rollingShutterUs = 14200,
        defaultIso = 100,
        apertureF = 1.78f,
        baseRadialK1 = -0.042f,
        baseRadialK2 = 0.011f
    ),
    SAMSUNG_ISOCELL_TETRA(
        label = "Samsung ISOCELL Nonacell CMOS",
        shortBadge = "Samsung ISOCELL",
        rollingShutterUs = 15600,
        defaultIso = 80,
        apertureF = 1.69f,
        baseRadialK1 = -0.050f,
        baseRadialK2 = 0.014f
    ),
    OMNIVISION_PURECEL_FRONT(
        label = "OmniVision PureCel Front Ultra-Wide CMOS",
        shortBadge = "OmniVision Front",
        rollingShutterUs = 18400,
        defaultIso = 125,
        apertureF = 2.20f,
        baseRadialK1 = -0.072f,
        baseRadialK2 = 0.020f
    )
}

data class HostCameraProfile(
    val cameraId: String = "1",
    val facingMode: String = "user",
    val hardwareLabel: String = "camera2 1, facing front",
    val opaqueDeviceId: String = "8f4a2c9e71b0d356a8c4e1f29d0b73a5c6e8f1249a3b",
    val opaqueGroupId: String = "3d9c7e2b40a1f865d2c9b4a7e1f08362a5c4d8e9f201",
    val minWidth: Int = 176,
    val maxWidth: Int = 1920,
    val minHeight: Int = 144,
    val maxHeight: Int = 1080,
    val defaultWidth: Int = 1280,
    val defaultHeight: Int = 720,
    val minFps: Int = 15,
    val maxFps: Int = 30,
    val defaultFps: Int = 30,
    val sensorOrientation: Int = 270,
    val hasFlash: Boolean = false,
    val focalLengthMm: Float = 3.2f,
    val isHardwareProbed: Boolean = false
)

data class ChameraChainItem(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val cachedUriString: String,
    val loopbackUrl: String,
    val imageDataUrl: String = "",
    val imageDurationSec: Int = 5
) {
    val isVideo: Boolean
        get() = mimeType == "video/mp4"
}

data class ChameraConfig(
    val isArmed: Boolean = true,
    val sourceType: ChameraSourceType = ChameraSourceType.SYNTH_SMPTE,
    val playbackState: ChameraPlaybackState = ChameraPlaybackState.PLAYING,
    val stopEpoch: Int = 0,
    val mediaUriString: String = "",
    val mediaDisplayName: String = "No file selected (.jpg, .jpeg, .png, .mp4)",
    val mediaMimeType: String = "",
    val loopbackMediaUrl: String = "",
    val imageDataUrl: String = "",
    // Multi-file MP4 & Image Back-to-Back Chaining Queue
    val chainedItems: List<ChameraChainItem> = emptyList(),
    val activeChainIndex: Int = 0,
    val chainPlaybackEnabled: Boolean = true,
    val loopChainSequence: Boolean = true,
    val defaultImageHoldSeconds: Int = 5,
    val resolution: ChameraResolution = ChameraResolution.HD_720P,
    val targetFps: Int = 30,
    val facingMode: String = "user", // "user" or "environment"
    val emulatedDeviceLabel: String = "camera2 1, facing front",
    val emulatedDeviceId: String = "8f4a2c9e71b0d356a8c4e1f29d0b73a5c6e8f1249a3b",
    val emulatedGroupId: String = "3d9c7e2b40a1f865d2c9b4a7e1f08362a5c4d8e9f201",
    val emulatedAudioId: String = "a1c8e4f902d7b631e5a9c0f384b2d6e7f109a3c5b8d2",
    val matchHostCamera: Boolean = true,
    val exclusiveCameraLock: Boolean = true,
    val hostFrontCamera: HostCameraProfile = HostCameraProfile(
        cameraId = "1",
        facingMode = "user",
        hardwareLabel = "camera2 1, facing front",
        opaqueDeviceId = "8f4a2c9e71b0d356a8c4e1f29d0b73a5c6e8f1249a3b",
        opaqueGroupId = "3d9c7e2b40a1f865d2c9b4a7e1f08362a5c4d8e9f201",
        sensorOrientation = 270,
        hasFlash = false,
        focalLengthMm = 3.2f
    ),
    val hostBackCamera: HostCameraProfile = HostCameraProfile(
        cameraId = "0",
        facingMode = "environment",
        hardwareLabel = "camera2 0, facing back",
        opaqueDeviceId = "4b7e1a0c92f5d836b1e4c7a90f3d2856e9a1c4b7f023",
        opaqueGroupId = "9e2a6f4c18b3d705a4c8e1f92b6d3074c8e2a5f1d960",
        sensorOrientation = 90,
        hasFlash = true,
        focalLengthMm = 5.4f
    ),
    val hostCameraProbed: Boolean = false,
    val detectedHostCameraCount: Int = 0,
    val zoom: Float = 1.0f,
    val panX: Float = 0.0f, // -1f..1f
    val panY: Float = 0.0f, // -1f..1f
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val mirrorHorizontal: Boolean = false,
    val fitMode: ChameraFitMode = ChameraFitMode.COVER,
    val isFrozen: Boolean = false,
    val isVideoPlaying: Boolean = true,
    val videoSeekPercent: Float = -1f,
    val brightness: Float = 1.0f, // 0.5f..1.5f
    val contrast: Float = 1.0f,   // 0.5f..1.5f
    val syntheticQrPayload: String = "https://mirakest.dev/verify?token=QA-9941",
    // Bleeding-edge synthetic sensor realism options
    val sensorGrainIntensity: Float = 0.06f, // 0f..0.35f
    val autoExposureBreathing: Boolean = true,
    val microJitterStabilization: Boolean = false,
    val muteVirtualAudio: Boolean = false,
    val showFloatingPipHud: Boolean = true,
    val autoOpenStudioOnCameraRequest: Boolean = true,
    val autoSwitchLensOnSiteRequest: Boolean = true,
    val lastAutoSwitchReason: String = "",
    val lastAutoSwitchTimestamp: Long = 0L,
    val isAutoSwitchedLens: Boolean = false,
    val activeStreamCount: Int = 0,
    // Host / Spoofed Device Metadata, Aspect Ratio, Sensor Optics & Optional GPS Normalization
    val autoMatchDeviceMetadataAndAspect: Boolean = true,
    val autoResolutionAndLightingBoost: Boolean = true,
    val textLegibilitySharpenStrength: Float = 0.65f, // 0f..1.2f unsharp mask edge/text crisping
    val lastEnhancementSummary: String = "",
    val sensorType: ChameraSensorType = ChameraSensorType.OMNIVISION_PURECEL_FRONT,
    val lensDistortionK1: Float = -0.048f, // -0.22f..0.22f radial barrel (-) / pincushion (+)
    val lensDistortionK2: Float = 0.013f,
    val lensChromaticMicroVignette: Boolean = true,
    val gpsMetadataEnabled: Boolean = false,
    val gpsLatitudeInput: String = "",
    val gpsLongitudeInput: String = "",
    val lastNormalizedMetadataSummary: String = "",
    // Experimental Adaptive Pan (Conference / Media Injection Smart Pan-In & Pan-Out)
    val experimentalAdaptivePanEnabled: Boolean = false,
    val adaptivePanSpeed: Float = 0.35f, // 0.1f..1.0f gradual damping rate
    val adaptivePanRange: Float = 0.20f, // 0.05f..0.45f max zoom-in/out excursion
    val adaptivePanTargetZoom: Float = 1.08f,
    val adaptivePanTargetX: Float = 0.0f,
    val adaptivePanTargetY: Float = 0.0f,
    val adaptivePanStatus: String = "Off (Experimental)",
    // Live Feed API Call Observer, Always-Valid Capability Mode & Deep Payload Manipulation
    val liveApiObserverEnabled: Boolean = true,
    val alwaysReturnValidApiResponses: Boolean = false,
    val deepPayloadManipulationEnabled: Boolean = false,
    val sdpPreferredCodec: String = "VP8", // "UNCHANGED", "VP8", "VP9", "H264"
    val sdpMaxBitrateKbps: Int = 2500,
    val stripRtpOrientationExtensions: Boolean = true,
    val rewriteCapturedBlobExifAndMime: Boolean = true,
    val payloadMutationSearchKey: String = "",
    val payloadMutationReplaceValue: String = ""
) {
    fun activeHostCamera(): HostCameraProfile =
        if (facingMode == "environment") hostBackCamera else hostFrontCamera

    fun lensDisplayLabel(): String =
        if (facingMode == "environment") "REAR" else "FRONT"

    fun isMultiItemChainActive(): Boolean =
        chainPlaybackEnabled && chainedItems.size > 1 &&
            (sourceType == ChameraSourceType.VIDEO_LOOP || sourceType == ChameraSourceType.STATIC_IMAGE)

    fun withActivatedChainItem(index: Int): ChameraConfig {
        if (chainedItems.isEmpty()) return this
        val safeIdx = index.coerceIn(0, chainedItems.lastIndex)
        val item = chainedItems[safeIdx]
        return copy(
            isArmed = true,
            exclusiveCameraLock = true,
            activeChainIndex = safeIdx,
            sourceType = if (item.isVideo) ChameraSourceType.VIDEO_LOOP else ChameraSourceType.STATIC_IMAGE,
            mediaUriString = item.cachedUriString,
            mediaDisplayName = item.displayName,
            mediaMimeType = item.mimeType,
            loopbackMediaUrl = item.loopbackUrl,
            imageDataUrl = item.imageDataUrl,
            isFrozen = playbackState == ChameraPlaybackState.PAUSED,
            isVideoPlaying = playbackState == ChameraPlaybackState.PLAYING,
            videoSeekPercent = -1f
        )
    }

    fun parsedGpsCoordinates(): Pair<Double, Double>? {
        if (!gpsMetadataEnabled) return null
        val lat = gpsLatitudeInput.trim().toDoubleOrNull() ?: return null
        val lon = gpsLongitudeInput.trim().toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    /**
     * True whenever Chamera is toggled ON and exclusively owns the camera pipeline.
     * Guarantees no physical Android hardware camera can activate or enumerate alongside Chamera.
     */
    fun isExclusiveVirtualCameraActive(): Boolean =
        isArmed && exclusiveCameraLock && sourceType != ChameraSourceType.PHYSICAL_PASS

    /**
     * Intelligently switches between Front ("user") and Rear ("environment") lenses while
     * strictly preserving the exact same Chamera viewer, uploaded image/MP4, playback state,
     * framing transforms, and exclusive single-camera lock.
     */
    fun switchLensPreservingViewer(
        targetFacingMode: String,
        reason: String = "",
        autoSwitched: Boolean = false,
        timestampMs: Long = System.currentTimeMillis()
    ): ChameraConfig {
        val normalized = when (targetFacingMode.lowercase().trim()) {
            "environment", "back", "rear" -> "environment"
            else -> "user"
        }
        val targetHost = if (normalized == "environment") hostBackCamera else hostFrontCamera
        val nextSensor = if (autoMatchDeviceMetadataAndAspect) {
            if (normalized == "environment") ChameraSensorType.SONY_IMX_STACKED_CMOS
            else ChameraSensorType.OMNIVISION_PURECEL_FRONT
        } else sensorType
        return copy(
            facingMode = normalized,
            emulatedDeviceLabel = if (matchHostCamera) targetHost.hardwareLabel else emulatedDeviceLabel,
            emulatedDeviceId = if (matchHostCamera) targetHost.opaqueDeviceId else emulatedDeviceId,
            emulatedGroupId = if (matchHostCamera) targetHost.opaqueGroupId else emulatedGroupId,
            targetFps = if (matchHostCamera) targetHost.defaultFps.coerceIn(15, 60) else targetFps,
            sensorType = nextSensor,
            lensDistortionK1 = if (autoMatchDeviceMetadataAndAspect) nextSensor.baseRadialK1 else lensDistortionK1,
            lensDistortionK2 = if (autoMatchDeviceMetadataAndAspect) nextSensor.baseRadialK2 else lensDistortionK2,
            lastAutoSwitchReason = reason.ifBlank {
                if (normalized == "environment") "Rear lens active" else "Front lens active"
            },
            lastAutoSwitchTimestamp = timestampMs,
            isAutoSwitchedLens = autoSwitched
        )
    }

    fun withHostCameraMatched(targetFacingMode: String = this.facingMode): ChameraConfig {
        val normalized = when (targetFacingMode.lowercase().trim()) {
            "environment", "back", "rear" -> "environment"
            else -> "user"
        }
        val target = if (normalized == "environment") hostBackCamera else hostFrontCamera
        val matchedRes = ChameraResolution.entries.minByOrNull { res ->
            kotlin.math.abs(res.width * res.height - target.defaultWidth * target.defaultHeight)
        } ?: ChameraResolution.HD_720P
        val matchedSensor = if (normalized == "environment") {
            ChameraSensorType.SONY_IMX_STACKED_CMOS
        } else {
            ChameraSensorType.OMNIVISION_PURECEL_FRONT
        }
        return copy(
            facingMode = target.facingMode,
            matchHostCamera = true,
            emulatedDeviceLabel = target.hardwareLabel,
            emulatedDeviceId = target.opaqueDeviceId,
            emulatedGroupId = target.opaqueGroupId,
            resolution = matchedRes,
            targetFps = target.defaultFps.coerceIn(15, 60),
            sensorType = if (autoMatchDeviceMetadataAndAspect) matchedSensor else sensorType,
            lensDistortionK1 = if (autoMatchDeviceMetadataAndAspect) matchedSensor.baseRadialK1 else lensDistortionK1,
            lensDistortionK2 = if (autoMatchDeviceMetadataAndAspect) matchedSensor.baseRadialK2 else lensDistortionK2
        )
    }

    companion object {
        fun resolveSupportedMimeType(rawMime: String?, displayName: String?): String? {
            val lowerName = (displayName ?: "").lowercase().trim()
            val lowerMime = (rawMime ?: "").lowercase().trim()
            return when {
                lowerName.endsWith(".png") || lowerMime == "image/png" -> "image/png"
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerMime == "image/jpeg" || lowerMime == "image/jpg" -> "image/jpeg"
                lowerName.endsWith(".mp4") || lowerMime == "video/mp4" -> "video/mp4"
                lowerMime.startsWith("image/") -> "image/jpeg"
                lowerMime.startsWith("video/") -> "video/mp4"
                else -> null
            }
        }
    }
}
