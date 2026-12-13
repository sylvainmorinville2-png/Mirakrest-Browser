package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.engine.ChameraLoopbackServer
import com.example.engine.HostCameraSpecProber
import com.example.model.ChameraConfig
import com.example.model.ChameraPlaybackState
import com.example.model.ChameraSourceType
import com.example.model.ContainerProfile
import com.example.model.FingerprintCoherenceValidator
import com.example.model.MiraketDnsCatalog
import com.example.model.NetworkLogEntry
import com.example.model.ProxMintGatewayBuilder
import com.example.model.ProxMintSessionMode
import com.example.model.ProxyProtocol
import com.example.model.ScopeRuleEntity
import com.example.model.SourceScriptEntry
import com.example.model.TelecomCarrierPreset
import com.example.model.UserAgentPreset
import com.example.model.DeceptionLevel
import com.example.model.MobileDevicePreset
import com.example.security.CookieLabEngine
import com.example.security.CryptoEncoderWorkbench
import com.example.security.DatabaseDiscoveryEngine
import com.example.security.DetectedDatabaseFamily
import com.example.security.DevToolsExtensionsEngine
import com.example.security.HttpRepeaterEngine
import com.example.security.JsFormatterAndSourceMap
import com.example.security.TransformOperation
import com.example.viewmodel.BrowserViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class FullBrowserVerificationTest {

    private fun appContext(): Application = ApplicationProvider.getApplicationContext()

    private fun createSamplePngFile(name: String = "sample_chamera.png"): File {
        val file = File(appContext().cacheDir, name)
        val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(16, 185, 129))
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    private fun createSampleJpegFile(name: String = "sample_chamera.jpg"): File {
        val file = File(appContext().cacheDir, name)
        val bmp = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(6, 182, 212))
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        return file
    }

    private fun createSampleMp4File(name: String = "sample_clip.mp4"): File {
        val file = File(appContext().cacheDir, name)
        // Minimal valid ISO-BMFF ftyp + mdat byte container for byte-range & MIME streaming QA
        val ftypHeader = byteArrayOf(
            0x00, 0x00, 0x00, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00, 0x00, 0x02, 0x00,
            'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '1'.code.toByte()
        )
        val payload = ByteArray(2048) { idx -> (idx % 251).toByte() }
        FileOutputStream(file).use { out ->
            out.write(ftypHeader)
            out.write(payload)
        }
        return file
    }

    // ---------------------------------------------------------------------
    // 1. CHAMERA EXTENSIVE TESTS (Images, MP4, Host Camera Match, Exclusive Lock)
    // ---------------------------------------------------------------------

    @Test
    fun chamera_mimeResolution_supportsJpgJpegPngAndMp4() {
        assertEquals("image/jpeg", ChameraConfig.resolveSupportedMimeType(null, "portrait.jpg"))
        assertEquals("image/jpeg", ChameraConfig.resolveSupportedMimeType("image/jpeg", "photo.jpeg"))
        assertEquals("image/png", ChameraConfig.resolveSupportedMimeType("image/png", "overlay.png"))
        assertEquals("video/mp4", ChameraConfig.resolveSupportedMimeType("video/mp4", "loop_clip.mp4"))
        assertEquals("video/mp4", ChameraConfig.resolveSupportedMimeType(null, "CLIP.MP4"))
        assertEquals(null, ChameraConfig.resolveSupportedMimeType("application/pdf", "doc.pdf"))
    }

    @Test
    fun chamera_loopbackServer_streamsImagesAndMp4WithHeadAndRange206() {
        val server = ChameraLoopbackServer(appContext())
        try {
            val port = server.startIfNeeded()
            assertTrue("Loopback server should bind an ephemeral port", port > 0)

            // Test PNG image delivery + HEAD + CORP/CORS headers
            val pngFile = createSamplePngFile("qa_img.png")
            server.updateMediaAsset(Uri.fromFile(pngFile), "image/png")
            val imgUrl = server.currentMediaLoopbackUrl()

            val headConn = (URL(imgUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connect()
            }
            assertEquals(200, headConn.responseCode)
            assertEquals("image/png", headConn.contentType)
            assertEquals("cross-origin", headConn.getHeaderField("Cross-Origin-Resource-Policy"))
            assertEquals("bytes", headConn.getHeaderField("Accept-Ranges"))
            assertEquals(pngFile.length().toString(), headConn.getHeaderField("Content-Length"))
            headConn.disconnect()

            val getImgConn = (URL(imgUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connect()
            }
            assertEquals(200, getImgConn.responseCode)
            val imgBytes = getImgConn.inputStream.use { it.readBytes() }
            assertEquals(pngFile.length().toInt(), imgBytes.size)
            getImgConn.disconnect()

            // Test MP4 video delivery with HTTP 206 byte-range seeking and full HTTP 200
            val mp4File = createSampleMp4File("qa_video.mp4")
            server.updateMediaAsset(Uri.fromFile(mp4File), "video/mp4")
            val mp4Url = server.currentMediaLoopbackUrl()

            val rangeConn = (URL(mp4Url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=0-63")
                connect()
            }
            assertEquals(206, rangeConn.responseCode)
            assertEquals("video/mp4", rangeConn.contentType)
            assertEquals("bytes 0-63/${mp4File.length()}", rangeConn.getHeaderField("Content-Range"))
            assertEquals("cross-origin", rangeConn.getHeaderField("Cross-Origin-Resource-Policy"))
            val chunk = rangeConn.inputStream.use { it.readBytes() }
            assertEquals(64, chunk.size)
            assertEquals('f'.code.toByte(), chunk[4])
            assertEquals('t'.code.toByte(), chunk[5])
            rangeConn.disconnect()

            val fullMp4Conn = (URL(mp4Url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connect()
            }
            assertEquals(200, fullMp4Conn.responseCode)
            val allMp4 = fullMp4Conn.inputStream.use { it.readBytes() }
            assertEquals(mp4File.length().toInt(), allMp4.size)
            fullMp4Conn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun chamera_hostCameraProber_matchesAndroidCamera2SpecsWithOpaqueIds() {
        val probe = HostCameraSpecProber.probe(appContext())
        val front = probe.frontCamera
        val back = probe.backCamera

        assertEquals("user", front.facingMode)
        assertEquals("environment", back.facingMode)
        assertTrue(front.hardwareLabel.startsWith("camera2 "))
        assertTrue(front.hardwareLabel.contains("facing front"))
        assertTrue(back.hardwareLabel.startsWith("camera2 "))
        assertTrue(back.hardwareLabel.contains("facing back"))

        // Opaque 44-char IDs must contain ZERO telltale virtual-camera identifiers
        assertEquals(44, front.opaqueDeviceId.length)
        assertEquals(44, front.opaqueGroupId.length)
        assertEquals(44, back.opaqueDeviceId.length)
        assertFalse(front.opaqueDeviceId.lowercase().contains("chamera"))
        assertFalse(front.opaqueGroupId.lowercase().contains("chamera"))
        assertFalse(front.hardwareLabel.lowercase().contains("chamera"))

        assertTrue(front.maxWidth >= front.minWidth && front.maxWidth >= 640)
        assertTrue(front.maxHeight >= front.minHeight && front.maxHeight >= 480)
        assertTrue(front.maxFps >= front.minFps && front.defaultFps in 15..60)

        val matchedBack = ChameraConfig(
            hostFrontCamera = front,
            hostBackCamera = back
        ).withHostCameraMatched("environment")
        assertEquals("environment", matchedBack.facingMode)
        assertEquals(back.hardwareLabel, matchedBack.emulatedDeviceLabel)
        assertEquals(back.opaqueDeviceId, matchedBack.emulatedDeviceId)
        assertEquals(back.opaqueGroupId, matchedBack.emulatedGroupId)
    }

    @Test
    fun chamera_viewModel_handlesImageAndMp4IngestionAndExclusiveSingleCameraLock() = runBlocking {
        val vm = BrowserViewModel(appContext())
        try {
            // Boot state: armed with exclusive lock active and matched to host front camera
            val initial = vm.uiState.value.chameraConfig
            assertTrue(initial.isArmed)
            assertTrue(initial.exclusiveCameraLock)
            assertTrue(initial.matchHostCamera)
            assertTrue(initial.isExclusiveVirtualCameraActive())
            assertTrue(vm.geckoController.shouldBlockHardwareCamera())
            assertFalse(initial.emulatedDeviceId.lowercase().contains("chamera"))

            // Pick a JPEG image -> switches to STATIC_IMAGE, generates data URL & preview bitmap
            val jpgFile = createSampleJpegFile("vm_test.jpg")
            vm.onChameraMediaPicked(Uri.fromFile(jpgFile))
            var waited = 0
            while (vm.uiState.value.chameraConfig.sourceType != ChameraSourceType.STATIC_IMAGE && waited < 60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(50)
                waited++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val imgState = vm.uiState.value.chameraConfig
            assertEquals(ChameraSourceType.STATIC_IMAGE, imgState.sourceType)
            assertEquals("image/jpeg", imgState.mediaMimeType)
            assertTrue(imgState.imageDataUrl.startsWith("data:image/jpeg;base64,"))
            assertTrue(imgState.loopbackMediaUrl.contains("/chamera/media?token="))
            assertTrue(imgState.isExclusiveVirtualCameraActive())
            assertNotNull(vm.chameraPreviewBitmap.value)

            // Pick an MP4 video -> switches to VIDEO_LOOP, serves via loopback, keeps exclusive lock ON
            val mp4File = createSampleMp4File("vm_test.mp4")
            vm.onChameraMediaPicked(Uri.fromFile(mp4File))
            waited = 0
            while (vm.uiState.value.chameraConfig.sourceType != ChameraSourceType.VIDEO_LOOP && waited < 60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(50)
                waited++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val vidState = vm.uiState.value.chameraConfig
            assertEquals(ChameraSourceType.VIDEO_LOOP, vidState.sourceType)
            assertEquals("video/mp4", vidState.mediaMimeType)
            assertTrue(vidState.loopbackMediaUrl.contains("/chamera/media?token="))
            assertEquals(ChameraPlaybackState.PLAYING, vidState.playbackState)
            assertTrue(vidState.isExclusiveVirtualCameraActive())
            assertTrue(vm.geckoController.shouldBlockHardwareCamera())

            // Transport controls: Pause -> Stop (increments stopEpoch) -> Play
            val epochBeforeStop = vidState.stopEpoch
            vm.pauseChamera()
            assertEquals(ChameraPlaybackState.PAUSED, vm.uiState.value.chameraConfig.playbackState)
            assertTrue(vm.uiState.value.chameraConfig.isFrozen)
            vm.stopChamera()
            assertEquals(ChameraPlaybackState.STOPPED, vm.uiState.value.chameraConfig.playbackState)
            assertEquals(epochBeforeStop + 1, vm.uiState.value.chameraConfig.stopEpoch)
            vm.playChamera()
            assertEquals(ChameraPlaybackState.PLAYING, vm.uiState.value.chameraConfig.playbackState)

            // Switch to rear host camera & verify synced payload carries host specs without virtual IDs
            vm.syncChameraToHostCamera("environment")
            val synced = vm.geckoController.lastSyncedPayload
            assertNotNull(synced)
            val chameraJson = synced!!.getJSONObject("chamera")
            assertEquals("environment", chameraJson.getString("facingMode"))
            assertTrue(chameraJson.getBoolean("exclusiveCameraLock"))
            assertTrue(chameraJson.getBoolean("matchHostCamera"))
            assertTrue(chameraJson.getString("emulatedDeviceLabel").contains("facing back"))
            assertFalse(chameraJson.getString("emulatedDeviceId").lowercase().contains("chamera"))
            assertFalse(chameraJson.getString("emulatedGroupId").lowercase().contains("chamera"))
            assertTrue(chameraJson.getInt("hostMaxWidth") >= 640)

            // Disarming / switching to PHYSICAL_PASS releases exclusive lock; re-playing re-engages lock
            vm.updateChameraConfig { it.copy(isArmed = false, sourceType = ChameraSourceType.PHYSICAL_PASS) }
            assertFalse(vm.uiState.value.chameraConfig.isExclusiveVirtualCameraActive())
            assertFalse(vm.geckoController.shouldBlockHardwareCamera())

            vm.playChamera()
            assertTrue(vm.uiState.value.chameraConfig.isExclusiveVirtualCameraActive())
            assertTrue(vm.geckoController.shouldBlockHardwareCamera())
            assertTrue(vm.uiState.value.chameraConfig.sourceType != ChameraSourceType.PHYSICAL_PASS)
        } finally {
            vm.loopbackServer.stop()
        }
    }

    @Test
    fun extensionContentScript_enforcesSingleCameraHostMatchScreenTimezoneAndRepl() {
        val contentJs = appContext().assets.open("extensions/chameleon/content.js")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

        // Exclusive single camera & legacy getUserMedia interception
        assertTrue(contentJs.contains("function isChameraExclusiveActive()"))
        assertTrue(contentJs.contains("navigator.getUserMedia = legacyGumWrapper"))
        assertTrue(contentJs.contains("navigator.webkitGetUserMedia = legacyGumWrapper"))
        assertTrue(contentJs.contains("navigator.mozGetUserMedia = legacyGumWrapper"))
        assertFalse("enumerateDevices must not expose a second virtual rear camera", contentJs.contains("_rear"))
        assertFalse("Virtual track must not expose telltale chamera_grp_01", contentJs.contains("chamera_grp_01"))
        assertFalse("Virtual audio must not expose telltale chamera_vaudio_01", contentJs.contains("chamera_vaudio_01"))

        // Full MediaStreamTrack capabilities & dynamic constraints + clone
        assertTrue(contentJs.contains("track.applyConstraints = maskAsNative"))
        assertTrue(contentJs.contains("track.clone = maskAsNative"))
        assertTrue(contentJs.contains("navigator.mediaDevices.getSupportedConstraints = maskAsNative"))

        // Reliable MP4 mounting & Xray-safe MEDIA_BINARY_READY byte copy
        assertTrue(contentJs.contains("function ensureChameraVideoMounted()"))
        assertTrue(contentJs.contains("pageBytes.set(srcView)"))

        // Screen & timezone alignment + native masking + Promise/cycle-safe REPL
        assertTrue(contentJs.contains("Screen.prototype, \"width\""))
        assertTrue(contentJs.contains("OrigDTF.prototype.resolvedOptions = maskAsNative"))
        assertTrue(contentJs.contains("Date.prototype.getTimezoneOffset = maskAsNative"))
        assertTrue(contentJs.contains("safeFormatRepl"))
        assertTrue(contentJs.contains("new WeakSet()"))

        // Intelligent Front/Rear auto-switching inside the same Chamera viewer
        assertTrue(contentJs.contains("function inferRequestedFacingMode("))
        assertTrue(contentJs.contains("function autoSwitchChameraLensIfNeeded("))
        assertTrue(contentJs.contains("CHAMERA_LENS_SWITCHED"))
        val bgJs = appContext().assets.open("extensions/chameleon/background.js")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(bgJs.contains("CHAMERA_LENS_SWITCHED"))
    }

    @Test
    fun chameraIntelligentLensAutoSwitching_preservesSameViewerMediaAndExclusiveLock() = runBlocking {
        val vm = BrowserViewModel(appContext())
        try {
            // Load an uploaded image and adjust viewer framing
            val imgFile = createSamplePngFile("id_doc_and_selfie.png")
            vm.onChameraMediaPicked(Uri.fromFile(imgFile))
            var waited = 0
            while (vm.uiState.value.chameraConfig.sourceType != ChameraSourceType.STATIC_IMAGE && waited < 60) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(50)
                waited++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.updateChameraConfig { it.copy(zoom = 1.35f, rotationDegrees = 90) }

            val beforeSwitch = vm.uiState.value.chameraConfig
            assertEquals(ChameraSourceType.STATIC_IMAGE, beforeSwitch.sourceType)
            assertEquals("user", beforeSwitch.facingMode)
            assertTrue(beforeSwitch.autoSwitchLensOnSiteRequest)

            // 1. Site requests Rear camera (QR/Document scan) -> auto-switches lens while preserving exact same viewer & media
            vm.onExtensionTelemetry(
                JSONObject()
                    .put("type", "CHAMERA_LENS_SWITCHED")
                    .put("facingMode", "environment")
                    .put("reason", "Site constraint facingMode=environment")
            )
            val rearState = vm.uiState.value.chameraConfig
            assertEquals("environment", rearState.facingMode)
            assertEquals("REAR", rearState.lensDisplayLabel())
            assertTrue(rearState.isAutoSwitchedLens)
            assertTrue(rearState.lastAutoSwitchReason.contains("environment"))
            assertEquals(rearState.hostBackCamera.hardwareLabel, rearState.emulatedDeviceLabel)
            assertEquals(rearState.hostBackCamera.opaqueDeviceId, rearState.emulatedDeviceId)
            assertEquals(rearState.hostBackCamera.opaqueGroupId, rearState.emulatedGroupId)
            // Same viewer state & uploaded media strictly preserved!
            assertEquals(ChameraSourceType.STATIC_IMAGE, rearState.sourceType)
            assertEquals(beforeSwitch.mediaUriString, rearState.mediaUriString)
            assertEquals(beforeSwitch.imageDataUrl, rearState.imageDataUrl)
            assertEquals(ChameraPlaybackState.PLAYING, rearState.playbackState)
            assertEquals(1.35f, rearState.zoom)
            assertEquals(90, rearState.rotationDegrees)
            assertTrue(rearState.isExclusiveVirtualCameraActive())
            assertTrue(vm.geckoController.shouldBlockHardwareCamera())

            // Synced payload must include both hostFront and hostBack profiles for instant JS switching
            val synced = vm.geckoController.lastSyncedPayload!!
            val chameraJson = synced.getJSONObject("chamera")
            assertTrue(chameraJson.getBoolean("autoSwitchLensOnSiteRequest"))
            assertEquals("user", chameraJson.getJSONObject("hostFront").getString("facingMode"))
            assertEquals("environment", chameraJson.getJSONObject("hostBack").getString("facingMode"))

            // 2. Site moves to Front selfie/liveness step -> seamlessly switches back to Front lens in same viewer
            vm.onExtensionTelemetry(
                JSONObject()
                    .put("type", "CHAMERA_LENS_SWITCHED")
                    .put("facingMode", "user")
                    .put("reason", "Smart page context: Front selfie/liveness flow")
            )
            val frontState = vm.uiState.value.chameraConfig
            assertEquals("user", frontState.facingMode)
            assertEquals("FRONT", frontState.lensDisplayLabel())
            assertEquals(frontState.hostFrontCamera.hardwareLabel, frontState.emulatedDeviceLabel)
            assertEquals(frontState.hostFrontCamera.opaqueDeviceId, frontState.emulatedDeviceId)
            assertEquals(beforeSwitch.mediaUriString, frontState.mediaUriString)
            assertTrue(frontState.isExclusiveVirtualCameraActive())

            // 3. Manual lock: disabling autoSwitchLensOnSiteRequest ignores site auto-switch requests
            vm.updateChameraConfig { it.copy(autoSwitchLensOnSiteRequest = false) }
            vm.onExtensionTelemetry(
                JSONObject()
                    .put("type", "CHAMERA_LENS_SWITCHED")
                    .put("facingMode", "environment")
                    .put("reason", "Should be ignored when locked")
            )
            assertEquals("user", vm.uiState.value.chameraConfig.facingMode)

            // 4. Dedicated Chamera Submenu toggles cleanly while sharing the exact same ChameraConfig state
            assertFalse(vm.uiState.value.showChameraSubmenu)
            vm.toggleChameraSubmenu(true)
            assertTrue(vm.uiState.value.showChameraSubmenu)
            vm.switchChameraLens("environment", reason = "Manual viewer flip", autoSwitched = false)
            assertEquals("environment", vm.uiState.value.chameraConfig.facingMode)
            assertFalse(vm.uiState.value.chameraConfig.isAutoSwitchedLens)
            assertEquals(beforeSwitch.mediaUriString, vm.uiState.value.chameraConfig.mediaUriString)
            vm.toggleChameraSubmenu(false)
            assertFalse(vm.uiState.value.showChameraSubmenu)
        } finally {
            vm.loopbackServer.stop()
        }
    }

    // ---------------------------------------------------------------------
    // 2. PRIVACY PROFILES, MIRAKET NETWORK & EXPERIMENTAL FEATURE GATING
    // ---------------------------------------------------------------------

    @Test
    fun privacyProfiles_coherenceValidatorAndDefaultFeatureGating() {
        val defaultProfile = ContainerProfile(name = "Default QA")
        // Experimental features MUST be OFF by default; CAPTCHA compatibility MUST be ON by default
        assertFalse(defaultProfile.polymorphicDeceptionEnabled)
        assertFalse(defaultProfile.humanCadenceShapingEnabled)
        assertFalse(defaultProfile.consentApiDegradationEnabled)
        assertTrue(defaultProfile.captchaCompatibilityShieldEnabled)

        val mismatched = defaultProfile.copy(
            uaPresetName = UserAgentPreset.IOS_SAFARI.name,
            platformOverride = "Linux armv81",
            webglVendor = "Qualcomm"
        )
        val beforeReport = FingerprintCoherenceValidator.validate(mismatched)
        assertTrue("Mismatched OS/GPU should trigger coherence deductions", beforeReport.score < 90)

        val aligned = FingerprintCoherenceValidator.autoAlign(mismatched)
        val afterReport = FingerprintCoherenceValidator.validate(aligned)
        assertTrue("Auto-aligned profile should score >= 95", afterReport.score >= 95)

        // Miraket Network: 20 DNS resolvers (10 top + 10 niche) & ProxMint SOCKS5/HTTPS targeting
        assertEquals(20, MiraketDnsCatalog.allResolvers.size)
        assertEquals(10, MiraketDnsCatalog.top10Public.size)
        assertEquals(10, MiraketDnsCatalog.uncommonNiche.size)
        val targetedUser = ProxMintGatewayBuilder.buildTargetedUsername(
            baseUsername = "acct_demo",
            countryCode = "ca",
            state = "ontario",
            city = "toronto",
            sessionMode = ProxMintSessionMode.ROTATING
        )
        assertTrue(targetedUser.contains("cr.ca"))
        assertTrue(targetedUser.contains("state.ontario"))
        assertTrue(targetedUser.contains("city.toronto"))
        assertEquals(824, ProxMintGatewayBuilder.SOCKS5_PORT)
        assertEquals(823, ProxMintGatewayBuilder.HTTP_PORT)
    }

    // ---------------------------------------------------------------------
    // 3. DEVTOOLS (Beautifier, SourceMap v3, HAR/cURL/fetch, Telemetry Bridge)
    // ---------------------------------------------------------------------

    @Test
    fun devTools_jsBeautifierSourceMapAndHarCurlExportersWorkEndToEnd() {
        val minified = "function verify(x){if(x>0){return x*2;}return 0;}"
        val pretty = JsFormatterAndSourceMap.beautifyJavaScript(minified)
        assertTrue(pretty.contains("function verify(x) {\n"))
        assertTrue(pretty.contains("return x*2;"))

        val sampleMap = """
            {
              "version": 3,
              "file": "app.min.js",
              "sourceRoot": "src",
              "sources": ["main.ts"],
              "sourcesContent": ["export const ok: boolean = true;"],
              "names": ["ok"],
              "mappings": "AAAA"
            }
        """.trimIndent()
        val unpacked = JsFormatterAndSourceMap.unpackSourceMapJson(sampleMap).getOrThrow()
        assertEquals(3, unpacked.version)
        assertEquals(1, unpacked.unpackedFiles.size)
        assertEquals("src/main.ts", unpacked.unpackedFiles.first().path)

        val vm = BrowserViewModel(appContext())
        try {
            vm.onExtensionTelemetry(
                JSONObject()
                    .put("type", "SOURCEMAP_FETCHED")
                    .put("rawJson", sampleMap)
            )
            assertNotNull(vm.uiState.value.unpackedSourceMap)
            assertEquals("src/main.ts", vm.uiState.value.unpackedSourceMap?.unpackedFiles?.first()?.path)
        } finally {
            vm.loopbackServer.stop()
        }

        val netEntry = NetworkLogEntry(
            requestId = "req_1",
            method = "POST",
            url = "https://api.example.org/graphql",
            statusCode = 200,
            resourceType = "fetch",
            mimeType = "application/json",
            durationMs = 42L,
            requestHeaders = mapOf("Content-Type" to "application/json"),
            responseHeaders = mapOf("Content-Type" to "application/json"),
            requestBody = """{"query":"{ viewer { id } }"}""",
            isGraphQl = true,
            graphQlOperation = "ViewerQuery"
        )
        val curl = netEntry.toCurlCommand()
        val fetchJs = netEntry.toFetchSnippet()
        val har = NetworkLogEntry.exportHarJson(listOf(netEntry))
        assertTrue(curl.contains("curl -i -X POST"))
        assertTrue(fetchJs.contains("fetch("))
        assertTrue(har.contains("\"version\": \"1.2\"") || har.contains("\"version\":\"1.2\""))
    }

    // ---------------------------------------------------------------------
    // 4. AUTHORIZED SECURITY TOOLS (Repeater, Diff, Scope, Boundary Probes, Encoder/JWT)
    // ---------------------------------------------------------------------

    @Test
    fun securityTools_repeaterDiffScopeBoundaryProbesAndJwtCryptoWork() = runBlocking {
        val server = ChameraLoopbackServer(appContext())
        try {
            val port = server.startIfNeeded()
            val rules = listOf(ScopeRuleEntity(hostPattern = "127.0.0.1", notes = "Local Lab", enabled = true))

            assertTrue(HttpRepeaterEngine.isUrlInAuthorizedScope("http://127.0.0.1:$port/api/echo", rules))
            assertFalse(HttpRepeaterEngine.isUrlInAuthorizedScope("https://unlisted.example.net/test", rules))

            val snapA = HttpRepeaterEngine.executeRequest(
                method = "GET",
                url = "http://127.0.0.1:$port/api/echo?probe=alpha",
                headersBlock = "X-Test: one",
                bodyText = ""
            ).getOrThrow()
            val snapB = HttpRepeaterEngine.executeRequest(
                method = "GET",
                url = "http://127.0.0.1:$port/api/echo?probe=beta_longer",
                headersBlock = "X-Test: two",
                bodyText = ""
            ).getOrThrow()
            assertEquals(200, snapA.statusCode)
            assertTrue(snapA.body.contains("probe=alpha"))
            val diff = HttpRepeaterEngine.computeDiff(snapA, snapB)
            assertFalse(diff.statusChanged)
            assertTrue(diff.unifiedDiffLines.any { it.startsWith("+ ") || it.startsWith("- ") })

            val probes = HttpRepeaterEngine.runAuthorizedBoundaryProbes(
                baseUrl = "http://127.0.0.1:$port/api/echo",
                paramName = "item_id",
                rules = rules
            ).getOrThrow()
            assertEquals(7, probes.size)
            assertTrue(probes.any { it.reflectedCanary })

            // Encoder + Custom HMAC-SHA256 secret + JWT inspector
            val b64 = CryptoEncoderWorkbench.transform("MirakestQA", TransformOperation.BASE64_ENCODE)
            assertEquals("MirakestQA", CryptoEncoderWorkbench.transform(b64, TransformOperation.BASE64_DECODE))
            val hmacA = CryptoEncoderWorkbench.transform("msg", TransformOperation.HMAC_SHA256, "secretA")
            val hmacB = CryptoEncoderWorkbench.transform("msg", TransformOperation.HMAC_SHA256, "secretB")
            assertEquals(64, hmacA.length)
            assertTrue(hmacA != hmacB)

            val unsignedJwt = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJ1c2VyXzEiLCJpYXQiOjE3MDAwMDAwMDB9."
            val jwtReport = CryptoEncoderWorkbench.inspectJwt(unsignedJwt)
            assertTrue(jwtReport.isValidStructure)
            assertEquals("none", jwtReport.algorithm)
            assertTrue(jwtReport.securityWarnings.any { it.contains("Unsigned token") })
        } finally {
            server.stop()
        }
    }

    @Test
    fun productionHardening_loopbackRange416TokenAuthPermissionsQueryAndEscapedErrorPage() = runBlocking {
        // 1. Extension hardening: permissions.query camera pre-check & bounded requestTracker
        val contentJs = appContext().assets.open("extensions/chameleon/content.js")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(contentJs.contains("navigator.permissions.query = maskAsNative"))
        assertTrue(contentJs.contains("state: \"granted\""))

        val bgJs = appContext().assets.open("extensions/chameleon/background.js")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(bgJs.contains("requestTracker.size >= 500"))

        // 2. Loopback server: exact token check, HTTP 416 on invalid byte range, and JSON-safe /api/echo
        val server = ChameraLoopbackServer(appContext())
        try {
            val port = server.startIfNeeded()
            val mp4File = createSampleMp4File("range_416_test.mp4")
            server.updateMediaAsset(Uri.fromFile(mp4File), "video/mp4")

            // Exact token match: appending extra chars must be rejected with 403
            val badTokConn = URL("http://127.0.0.1:$port/chamera/media?token=${server.authToken}extra").openConnection() as HttpURLConnection
            assertEquals(403, badTokConn.responseCode)
            badTokConn.disconnect()

            // Out-of-bounds byte range must return 416 Range Not Satisfiable
            val range416Conn = URL(server.currentMediaLoopbackUrl()).openConnection() as HttpURLConnection
            range416Conn.setRequestProperty("Range", "bytes=999999-1000000")
            assertEquals(416, range416Conn.responseCode)
            range416Conn.disconnect()

            // /api/echo with backslashes & quotes must still parse as valid JSONObject
            val echoResp = HttpRepeaterEngine.executeRequest(
                method = "POST",
                url = "http://127.0.0.1:$port/api/echo?x=a%5Cb",
                headersBlock = "Content-Type: text/plain",
                bodyText = """quote"and\slash"""
            ).getOrThrow()
            assertEquals(200, echoResp.statusCode)
            val parsedEcho = JSONObject(echoResp.body)
            assertEquals("ok", parsedEcho.getString("status"))
            assertEquals("""quote"and\slash""", parsedEcho.getString("bodyPreview"))

            // 3. GeckoEngineController load error page strictly escapes HTML/script payloads
            val vm = BrowserViewModel(appContext())
            try {
                val errUrl = vm.geckoController.buildLoadErrorDataUrl(
                    uri = "https://bad.example/<script>alert(1)</script>",
                    error = org.mozilla.geckoview.WebRequestError(
                        org.mozilla.geckoview.WebRequestError.ERROR_NET_TIMEOUT,
                        org.mozilla.geckoview.WebRequestError.ERROR_CATEGORY_NETWORK
                    )
                )
                val decodedHtml = Uri.decode(errUrl.removePrefix("data:text/html;charset=utf-8,"))
                assertFalse("Unescaped script tag must never appear in error page", decodedHtml.contains("<script>alert(1)"))
                assertTrue(decodedHtml.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
                assertTrue(decodedHtml.contains("Retry Connection"))
            } finally {
                vm.loopbackServer.stop()
            }
        } finally {
            server.stop()
        }
    }

    // ---------------------------------------------------------------------
    // 5. EXPANDED SEARCH ENGINES, MITM PROXY, SECRET FINDER, PRIVACY ADVISOR,
    //    CHAMERA ALWAYS-VALID, AUTO RES/VIDEO/LIGHTING BOOST & MULTI-FILE CHAINING
    // ---------------------------------------------------------------------

    @Test
    fun searchEnginePresets_includesAll11EnginesAndFormatsEncodedQueries() {
        val allNames = com.example.model.SearchEnginePreset.entries.map { it.name }.toSet()
        val expected = setOf(
            "GOOGLE", "BING", "BRAVE", "YANDEX", "DUCKDUCKGO",
            "MOJEEK", "QWANT", "SEZNAM", "NAVER", "GIGABLAST", "BAIDU", "AOL"
        )
        assertEquals(expected, allNames)

        val qwantUrl = com.example.model.SearchEnginePreset.QWANT.buildSearchUrl("privacy leak test")
        assertTrue(qwantUrl.startsWith("https://www.qwant.com/?q="))
        assertTrue(qwantUrl.contains("privacy+leak+test") || qwantUrl.contains("privacy%20leak%20test"))

        val mojeekUrl = com.example.model.SearchEnginePreset.MOJEEK.buildSearchUrl("mitm proxy")
        assertTrue(mojeekUrl.startsWith("https://www.mojeek.com/search?q="))

        val baiduUrl = com.example.model.SearchEnginePreset.BAIDU.buildSearchUrl("mirakest")
        assertTrue(baiduUrl.startsWith("https://www.baidu.com/s?wd="))

        val naverUrl = com.example.model.SearchEnginePreset.NAVER.buildSearchUrl("chamera")
        assertTrue(naverUrl.startsWith("https://search.naver.com/search.naver?query="))

        val seznamUrl = com.example.model.SearchEnginePreset.SEZNAM.buildSearchUrl("webrtc")
        assertTrue(seznamUrl.startsWith("https://search.seznam.cz/?q="))

        val gigablastUrl = com.example.model.SearchEnginePreset.GIGABLAST.buildSearchUrl("osint")
        assertTrue(gigablastUrl.contains("q=osint"))
    }

    @Test
    fun mitmProxyAndSecretFinder_automaticallyDiscoversEndpointsCredentialsAndAssessesTransport() {
        val recon = com.example.model.JsReconInventory(
            pageUrl = "https://staging.example.org/dashboard",
            apiEndpoints = listOf("/api/v2/admin/users", "https://staging.example.org/graphql"),
            graphqlOperations = listOf("GetAccountSecrets"),
            wellKnownPaths = listOf("/.well-known/openid-configuration")
        )
        val scripts = listOf(
            com.example.model.SourceScriptEntry(
                url = "https://staging.example.org/static/app.bundle.js",
                rawCode = """
                    const apiBase = "/api/v1/internal/billing";
                    const awsKey = "AKIAIOSFODNN7EXAMPLE";
                    const dbConn = "postgres://svc_admin:SuperSecretPass99!@db.internal.local:5432/prod";
                    const loginCfg = { username: "ops_release_bot", password: "StagingPassword2026!" };
                """.trimIndent()
            )
        )
        val comments = listOf("<!-- TODO remove before prod: DATABASE_URL=mysql://root:DevPass123@10.0.4.12:3306/app -->")

        val findings = com.example.security.SecretEndpointFinderEngine.scanPageArtifacts(
            pageUrl = "https://staging.example.org/dashboard",
            recon = recon,
            scripts = scripts,
            htmlComments = comments
        )
        assertTrue("Secret Finder must log API endpoints", findings.any { it.category == com.example.security.SecretFindingCategory.API_ENDPOINT })
        assertTrue("Secret Finder must detect AWS/API tokens", findings.any { it.category == com.example.security.SecretFindingCategory.API_KEY_TOKEN })
        assertTrue("Secret Finder must detect hardcoded usernames/passwords", findings.any { it.category == com.example.security.SecretFindingCategory.EXPOSED_CREDENTIAL })
        assertTrue("Secret Finder must detect exposed .env / internal data", findings.any { it.category == com.example.security.SecretFindingCategory.EXPOSED_DATA_CONFIG })

        val exportedJson = com.example.security.SecretEndpointFinderEngine.exportFindingsJson(findings)
        assertTrue(exportedJson.contains("Mirakest Secret & Endpoint Finder"))

        // MITM transport assessment flags missing HSTS and cleartext subresource flows
        val posture = com.example.security.MitmProxyEngine.assessTransportPosture(
            activeUrl = "https://staging.example.org/dashboard",
            mainFrameHeaders = mapOf("Content-Type" to "text/html"),
            networkLogs = listOf(
                NetworkLogEntry(
                    requestId = "r1",
                    method = "GET",
                    url = "http://api.staging.example.org/v1/token?api_key=PlaintextKey98765",
                    statusCode = 200,
                    resourceType = "xhr",
                    mimeType = "application/json",
                    durationMs = 15L
                )
            )
        )
        assertTrue(posture.missingHsts)
        assertEquals(1, posture.cleartextFlowCount)
        assertTrue(posture.resilienceScore < 95)
    }

    @Test
    fun fingerprintUniquenessAnalyzer_reportsEntropyVulnerabilitiesAnd1TapHardeningImprovesScore() {
        val weakProfile = ContainerProfile(
            name = "Weak Session",
            proxyProtocolName = ProxyProtocol.NONE.name,
            webrtcPolicyName = com.example.model.WebRtcPolicy.DEFAULT.name,
            uaPresetName = UserAgentPreset.IOS_SAFARI.name,
            platformOverride = "Linux armv81",
            webglVendor = "Qualcomm",
            stripTrackingParamsEnabled = false,
            hermeticFontMetricsEnabled = false,
            timingGovernorEnabled = false
        )
        val weakSettings = com.example.model.BrowserSettingsEntity(
            dnsOverHttpsEnabled = false,
            httpsOnlyMode = false,
            trackingProtectionLevelName = com.example.model.TrackingProtectionLevel.STANDARD.name
        )

        val before = com.example.security.FingerprintUniquenessAnalyzer.analyze(
            profile = weakProfile,
            settings = weakSettings
        )
        assertTrue("Vulnerable session must list concrete vulnerability explanations", before.vulnerabilities.isNotEmpty())
        assertTrue("Vulnerable session must list actionable privacy improvements", before.recommendations.isNotEmpty())

        val (hardenedProf, hardenedSet) = com.example.security.FingerprintUniquenessAnalyzer.hardenAll(weakProfile, weakSettings)
        val after = com.example.security.FingerprintUniquenessAnalyzer.analyze(
            profile = hardenedProf,
            settings = hardenedSet
        )
        assertTrue("1-Tap Harden All must reduce identifying entropy bits", after.totalEntropyBits < before.totalEntropyBits)
        assertTrue("1-Tap Harden All must improve privacy score", after.privacyScore > before.privacyScore)
        assertTrue(hardenedSet.dnsOverHttpsEnabled)
        assertTrue(hardenedSet.httpsOnlyMode)
    }

    @Test
    fun chamera_upscalerExifGpsAdaptivePanAlwaysValidAndMultiFileBackToBackChainingWork() = runBlocking {
        // 1. Low-res dark image with high-contrast text strokes -> upscaled, brightened & sharpened
        val darkLowRes = Bitmap.createBitmap(96, 54, Bitmap.Config.ARGB_8888)
        darkLowRes.eraseColor(Color.rgb(22, 24, 28))
        for (x in 20..76) {
            darkLowRes.setPixel(x, 27, Color.rgb(175, 180, 190))
        }
        val beforeDiag = com.example.engine.ChameraMetadataAndPacketEngine.analyzeLightingAndQuality(darkLowRes, 1280, 720)
        assertTrue(beforeDiag.isPoorLighting)
        assertTrue(beforeDiag.isLowResolution)

        val (enhancedBmp, enhSummary) = com.example.engine.ChameraMetadataAndPacketEngine.enhanceAndUpscaleBitmapForLegibility(
            source = darkLowRes,
            targetWidth = 640,
            targetHeight = 360,
            sharpenStrength = 0.72f
        )
        assertTrue(enhancedBmp.width >= 640 && enhancedBmp.height >= 360)
        assertTrue(enhSummary.contains("Low-Light Lift"))
        assertTrue(enhSummary.contains("Super-Upscaled"))
        assertTrue(enhSummary.contains("Text/Detail Crisp"))
        val afterDiag = com.example.engine.ChameraMetadataAndPacketEngine.analyzeLightingAndQuality(enhancedBmp, 640, 360)
        assertTrue("Mean luminance must increase after low-light recovery", afterDiag.meanLuma > beforeDiag.meanLuma)

        // 2. Host/Spoofed Device EXIF + Optional User GPS Lat/Lon & GPS Stripping
        val profile = ContainerProfile(name = "Pixel Spoof")
        val gpsConfig = ChameraConfig(
            gpsMetadataEnabled = true,
            gpsLatitudeInput = "37.7749",
            gpsLongitudeInput = "-122.4194",
            lensDistortionK1 = -0.04f
        )
        val conformed = com.example.engine.ChameraMetadataAndPacketEngine.conformBitmapToTargetAspectAndDistortion(
            source = enhancedBmp,
            targetWidth = 640,
            targetHeight = 480,
            fitMode = com.example.model.ChameraFitMode.COVER,
            k1 = gpsConfig.lensDistortionK1,
            k2 = 0.01f,
            applyMicroVignette = true
        )
        assertEquals(640, conformed.width)
        assertEquals(480, conformed.height)

        val outJpegWithGps = File(appContext().cacheDir, "exif_gps_test.jpg")
        val exifSummaryWithGps = com.example.engine.ChameraMetadataAndPacketEngine.writeNormalizedJpegWithDeviceExif(
            conformedBitmap = conformed,
            destJpegFile = outJpegWithGps,
            config = gpsConfig,
            profile = profile
        )
        assertTrue(exifSummaryWithGps.contains("GPS 37.77490, -122.41940"))
        val exifReadGps = android.media.ExifInterface(outJpegWithGps.absolutePath)
        assertEquals(profile.deviceBrand, exifReadGps.getAttribute(android.media.ExifInterface.TAG_MAKE))
        assertEquals(profile.deviceModelCode, exifReadGps.getAttribute(android.media.ExifInterface.TAG_MODEL))
        assertEquals("N", exifReadGps.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE_REF))
        assertEquals("W", exifReadGps.getAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE_REF))
        assertNotNull(exifReadGps.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE))

        val outJpegStripped = File(appContext().cacheDir, "exif_stripped_test.jpg")
        val strippedSummary = com.example.engine.ChameraMetadataAndPacketEngine.writeNormalizedJpegWithDeviceExif(
            conformedBitmap = conformed,
            destJpegFile = outJpegStripped,
            config = gpsConfig.copy(gpsMetadataEnabled = false),
            profile = profile
        )
        assertTrue(strippedSummary.contains("GPS Stripped"))
        val exifReadStripped = android.media.ExifInterface(outJpegStripped.absolutePath)
        assertEquals(null, exifReadStripped.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE))

        // 3. Adaptive Pan salience & WebRTC SDP deep packet manipulation
        val panDecision = com.example.engine.ChameraMetadataAndPacketEngine.analyzeAdaptivePanTarget(conformed, 0.22f)
        assertTrue(panDecision.targetZoomMultiplier in 0.85f..1.50f)
        assertTrue(panDecision.actionLabel.isNotBlank())

        val sampleSdp = """
            v=0
            m=video 9 UDP/TLS/RTP/SAVPF 96 98
            c=IN IP4 0.0.0.0
            a=rtpmap:96 VP8/90000
            a=rtpmap:98 H264/90000
            a=extmap:4 urn:3gpp:video-orientation
        """.trimIndent()
        val (mutatedSdp, sdpNotes) = com.example.engine.ChameraMetadataAndPacketEngine.mutateSdpPayload(
            rawSdp = sampleSdp,
            preferredCodec = "H264",
            maxBitrateKbps = 2400,
            stripOrientationExtension = true
        )
        assertTrue(mutatedSdp.contains("m=video 9 UDP/TLS/RTP/SAVPF 98 96"))
        assertTrue(mutatedSdp.contains("b=AS:2400"))
        assertFalse(mutatedSdp.contains("urn:3gpp:video-orientation"))
        assertEquals(3, sdpNotes.size)

        // 4. Verify content.js implements Always-Valid API toggle, video super-upscaling & back-to-back chaining
        val contentJs = appContext().assets.open("extensions/chameleon/content.js")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(contentJs.contains("alwaysReturnValidApiResponses"))
        assertTrue(contentJs.contains("function normalizeAlwaysValidJsonString("))
        assertTrue(contentJs.contains("autoResolutionAndLightingBoost"))
        assertTrue(contentJs.contains("experimentalAdaptivePanEnabled"))
        assertTrue(contentJs.contains("CHAMERA_CHAIN_INDEX_CHANGED"))

        // 5. ViewModel multi-file MP4 & Image back-to-back chaining + Always-Valid sync
        val vm = BrowserViewModel(appContext())
        try {
            vm.updateChameraConfig {
                it.copy(
                    alwaysReturnValidApiResponses = true,
                    autoResolutionAndLightingBoost = true,
                    experimentalAdaptivePanEnabled = true
                )
            }
            val syncedCfg = vm.geckoController.lastSyncedPayload!!.getJSONObject("chamera")
            assertTrue(syncedCfg.getBoolean("alwaysReturnValidApiResponses"))
            assertTrue(syncedCfg.getBoolean("autoResolutionAndLightingBoost"))
            assertTrue(syncedCfg.getBoolean("experimentalAdaptivePanEnabled"))

            val img1 = createSampleJpegFile("chain_step1.jpg")
            val vid2 = createSampleMp4File("chain_step2.mp4")
            val img3 = createSamplePngFile("chain_step3.png")

            vm.onChameraMultipleMediaPicked(
                uris = listOf(Uri.fromFile(img1), Uri.fromFile(vid2), Uri.fromFile(img3)),
                appendToChain = false
            )
            var waited = 0
            while (vm.uiState.value.chameraConfig.chainedItems.size < 3 && waited < 80) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(50)
                waited++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            val chainCfg = vm.uiState.value.chameraConfig
            assertEquals(3, chainCfg.chainedItems.size)
            assertTrue(chainCfg.isMultiItemChainActive())
            assertEquals(0, chainCfg.activeChainIndex)
            assertEquals(ChameraSourceType.STATIC_IMAGE, chainCfg.sourceType)

            // Verify each chained item streams directly via its dedicated id= loopback URL
            val secondItemUrl = chainCfg.chainedItems[1].loopbackUrl
            val chainConn = (URL(secondItemUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connect()
            }
            assertEquals(200, chainConn.responseCode)
            assertEquals("video/mp4", chainConn.contentType)
            chainConn.disconnect()

            // Advance chain: item 0 (Image) -> item 1 (MP4) -> item 2 (PNG) -> wraps to item 0
            vm.advanceChameraChainNext(fromAutoAdvance = true)
            assertEquals(1, vm.uiState.value.chameraConfig.activeChainIndex)
            assertEquals(ChameraSourceType.VIDEO_LOOP, vm.uiState.value.chameraConfig.sourceType)

            vm.advanceChameraChainNext(fromAutoAdvance = true)
            assertEquals(2, vm.uiState.value.chameraConfig.activeChainIndex)
            assertEquals(ChameraSourceType.STATIC_IMAGE, vm.uiState.value.chameraConfig.sourceType)

            vm.advanceChameraChainNext(fromAutoAdvance = true)
            assertEquals(0, vm.uiState.value.chameraConfig.activeChainIndex)

            // Reorder & remove chained item during active session without disarming Chamera
            vm.moveChameraChainItem(0, 1)
            assertEquals("chain_step2.mp4", vm.uiState.value.chameraConfig.chainedItems[0].displayName)
            val removedId = vm.uiState.value.chameraConfig.chainedItems[2].id
            vm.removeChameraChainItem(removedId)
            assertEquals(2, vm.uiState.value.chameraConfig.chainedItems.size)
            assertTrue(vm.uiState.value.chameraConfig.isArmed)
        } finally {
            vm.loopbackServer.stop()
        }
    }

    @Test
    fun `cpp gecko config http2 akamai coherence and polymorphic cross compatibility`() {
        val base = ContainerProfile(name = "Stealth Cross Test")
            .withMobileDevicePreset(MobileDevicePreset.SAMSUNG_S26_ULTRA, rotateFingerprint = true)
            .withTelecomCarrierPreset(TelecomCarrierPreset.CA_ROGERS, rotateFingerprint = false)

        // 1. Native C++ YAML config generation
        val yamlFile = com.example.engine.GeckoCppConfigEngine.writeRuntimeConfigYaml(
            context = appContext(),
            profile = base,
            dohEnabled = true,
            dohUri = "https://cloudflare-dns.com/dns-query"
        )
        assertTrue(yamlFile.exists())
        val yamlText = yamlFile.readText()
        assertTrue(yamlText.contains("dom.webdriver.enabled: false"))
        assertTrue(yamlText.contains("network.http.http2.enforce-tls-profile: true"))
        assertTrue(yamlText.contains("network.proxy.socks_remote_dns: true"))

        // 2. HTTP/2 Akamai & TLS JA4 wire-coherent mode audit
        val coherent = base.copy(http2AkamaiCoherentModeEnabled = true)
        val wireUa = com.example.engine.GeckoCppConfigEngine.resolveWireUserAgent(coherent)
        assertTrue(wireUa.contains("Gecko/"))
        val audit = com.example.engine.GeckoCppConfigEngine.auditHttp2AndJa4Coherence(coherent)
        assertTrue(audit.isFullyCoherent)
        assertEquals(100, audit.score)

        // 3. Cross-check with Experimental Layered Polymorphic Deception Engine (additive, zero conflict)
        val poly = coherent.copy(polymorphicDeceptionEnabled = true)
            .withDeceptionLevelReversible(DeceptionLevel.AGGRESSIVE)
        assertTrue(poly.http2AkamaiCoherentModeEnabled)
        assertTrue(poly.zeroRaceDocStartStealthEnabled)
        assertTrue(poly.workerAndIframeRealmSyncEnabled)
        assertTrue(poly.descriptorAndStackHygieneEnabled)
        assertEquals(DeceptionLevel.AGGRESSIVE, poly.deceptionLevel)
    }

    @Test
    fun `authorized database discovery detects loopback postgres redis and graphql and blocks out of scope`() = runBlocking {
        val server = com.example.engine.ChameraLoopbackServer(appContext())
        server.startIfNeeded()
        try {
            val rules = listOf(ScopeRuleEntity(hostPattern = "127.0.0.1", notes = "Local Test Lab"))
            val inScopeTarget = "http://127.0.0.1:${server.port}/testlab"
            val report = DatabaseDiscoveryEngine.runAuthorizedDiscovery(
                targetUrl = inScopeTarget,
                scopeRules = rules,
                performSilentNetworkProbes = true
            ).getOrThrow()

            assertTrue(report.authorizedScopeVerified)
            val families = report.detectedDatabases.map { it.family }
            assertTrue(DetectedDatabaseFamily.POSTGRESQL in families)
            assertTrue(DetectedDatabaseFamily.REDIS in families)
            assertTrue(DetectedDatabaseFamily.GRAPHQL_DATA_LAYER in families)

            // Out-of-scope host must be strictly rejected
            val blocked = DatabaseDiscoveryEngine.runAuthorizedDiscovery(
                targetUrl = "https://unauthorized.external.invalid/api",
                scopeRules = rules,
                performSilentNetworkProbes = true
            )
            assertTrue(blocked.isFailure)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `chamera audio defaults to on and camera request auto opens interactive studio panel and viewer`() {
        val vm = BrowserViewModel(appContext())
        try {
            // Audio is ON by default (!muteVirtualAudio) and autoOpenStudioOnCameraRequest is ON by default
            assertFalse(vm.uiState.value.chameraConfig.muteVirtualAudio)
            assertTrue(vm.uiState.value.chameraConfig.autoOpenStudioOnCameraRequest)
            assertTrue(vm.uiState.value.chameraConfig.showFloatingPipHud)
            assertEquals(com.example.viewmodel.WorkbenchMode.NONE, vm.uiState.value.workbenchMode)

            // Arm Chamera and simulate website requesting getUserMedia (CHAMERA_STREAM_COUNT 0 -> 1)
            vm.updateChameraConfig { it.copy(isArmed = true, sourceType = ChameraSourceType.SYNTH_SMPTE) }
            vm.onExtensionTelemetry(org.json.JSONObject().put("type", "CHAMERA_STREAM_COUNT").put("count", 1))

            // Both the interactive Chamera Studio Panel + Live Viewer Screen AND Floating PiP HUD are now active!
            assertEquals(1, vm.uiState.value.chameraConfig.activeStreamCount)
            assertEquals(com.example.viewmodel.WorkbenchMode.CHAMERA, vm.uiState.value.workbenchMode)
            assertTrue(vm.uiState.value.chameraConfig.showFloatingPipHud)

            // Toggle audio mute/unmute live without interrupting active stream
            vm.updateChameraConfig { it.copy(muteVirtualAudio = true) }
            assertTrue(vm.uiState.value.chameraConfig.muteVirtualAudio)
            assertEquals(1, vm.uiState.value.chameraConfig.activeStreamCount)
            vm.updateChameraConfig { it.copy(muteVirtualAudio = false) }
            assertFalse(vm.uiState.value.chameraConfig.muteVirtualAudio)
        } finally {
            vm.loopbackServer.stop()
        }
    }

    @Test
    fun `cookie lab formatters session vault loader and devtools extensions engine work end to end`() {
        // 1. TXT -> Netscape & Java -> Netscape formatters
        val txtNetscape = CookieLabEngine.convertTxtToNetscape("Cookie: sid=tok_991; theme=dark", ".mirakest.test")
        assertTrue(txtNetscape.contains(".mirakest.test\tTRUE\t/\tTRUE\t"))
        assertTrue(txtNetscape.contains("\tsid\ttok_991"))

        val javaDump = """new Cookie("auth_jwt", "eyJ123", ".portal.example.org", "/")"""
        val javaNetscape = CookieLabEngine.convertJavaToNetscape(javaDump, ".example.org")
        assertTrue(javaNetscape.contains(".portal.example.org\tTRUE\t/\tTRUE\t"))
        assertTrue(javaNetscape.contains("\tauth_jwt\teyJ123"))

        // 2. Multi-asset Session Vault Bundle (Bookmarks + Accounts + Cookies) applied to New Isolated Tab
        val vaultRaw = """
            Dashboard | https://portal.example.org/home
            https://portal.example.org/login:alice@example.org:S3curePass!
            .portal.example.org	TRUE	/	TRUE	1893456000	session_token	xyz_777
        """.trimIndent()
        val bundle = CookieLabEngine.parseUploadedSessionVaultFile("team_vault.txt", vaultRaw, ".portal.example.org")
        assertEquals(1, bundle.bookmarks.size)
        assertEquals(1, bundle.accounts.size)
        assertEquals(1, bundle.cookies.size)

        val vm = BrowserViewModel(appContext())
        try {
            val initialTabs = vm.uiState.value.tabs.size
            vm.applyParsedVaultBundle(bundle, openInNewTab = true)
            assertEquals(initialTabs + 1, vm.uiState.value.tabs.size)
            assertEquals(1, vm.uiState.value.stagedSessionAccounts.size)

            // 3. DevTools Extensions Suite: Wappalyzer, Octotree GitHub parser & JSON Viewer tree
            val coords = DevToolsExtensionsEngine.parseGitHubRepoCoords("https://github.com/facebook/react/tree/main/packages")
            assertEquals("facebook", coords?.owner)
            assertEquals("react", coords?.repo)
            assertEquals("main", coords?.branch)

            val sampleGhTree = """{"tree":[{"path":"src","type":"tree"},{"path":"src/index.ts","type":"blob","size":512}],"truncated":false}"""
            val octo = DevToolsExtensionsEngine.parseGitHubTreeJson("facebook", "react", "main", sampleGhTree)
            assertEquals(2, octo.entries.size)
            assertTrue(octo.entries.first().isDirectory)

            val wapp = DevToolsExtensionsEngine.analyzeWappalyzerStack(
                targetUrl = "https://app.example.org",
                mainFrameHeaders = mapOf("Server" to "cloudflare", "X-Powered-By" to "Next.js"),
                networkLogs = emptyList(),
                sourceScripts = listOf(SourceScriptEntry(url = "https://app.example.org/_next/static/chunks/main.js", rawCode = ""))
            )
            val techNames = wapp.technologies.map { it.name }
            assertTrue("Cloudflare" in techNames)
            assertTrue("Next.js" in techNames)
            assertTrue("React" in techNames)

            val treeNodes = DevToolsExtensionsEngine.parseJsonTree("""{"status":"ok","items":[{"id":42}]}""").getOrThrow()
            assertTrue(treeNodes.any { it.path == "$.items[0].id" && it.valuePreview == "42" })
        } finally {
            vm.loopbackServer.stop()
        }
    }
}
