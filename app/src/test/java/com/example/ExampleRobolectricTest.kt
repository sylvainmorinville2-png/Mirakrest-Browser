package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.engine.ChameraLoopbackServer
import com.example.model.ChameraPlaybackState
import com.example.model.ChameraSourceType
import com.example.model.ScopeRuleEntity
import com.example.security.HttpRepeaterEngine
import com.example.viewmodel.BrowserViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appNameAndAllEngineeringWorkbenches_renderAndNavigateCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Mirakest Browser", context.getString(R.string.app_name))

        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Verify Mirakest emblem, top bar, Chamera Floating PiP HUD, and New Tab Test Lab CTA render
        composeRule.onNodeWithTag("mirakest_dashboard_logo").assertExists()
        composeRule.onNodeWithTag("omnibox_input").assertExists()
        composeRule.onNodeWithTag("chamera_floating_pip_hud").assertExists()
        composeRule.onNodeWithTag("launch_test_lab_button").assertExists()

        // 1. Open Antidetect & Profiles Workbench
        composeRule.onNodeWithTag("nav_item_profiles").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profiles_antidetect_panel").assertExists()
        composeRule.onNodeWithTag("auto_align_profile_button").assertExists()

        // 2. Open DevTools Workbench & switch sub-tabs
        composeRule.onNodeWithTag("nav_item_devtools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("devtools_panel").assertExists()
        composeRule.onNodeWithTag("dom_picker_toggle").assertExists()

        // 3. Open Pentest Workbench & verify upgraded Multi-Engine Active Scanner + FP Filter controls
        composeRule.onNodeWithTag("nav_item_pentest").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pentest_panel").assertExists()
        composeRule.onNodeWithTag("run_active_scan_button").assertExists()
        composeRule.onNodeWithTag("toggle_suppressed_fps_chip").assertExists()
        composeRule.onNodeWithTag("tier_filter_extremely_dangerous").assertExists()
        composeRule.onNodeWithTag("pentest_tab_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("http_intercept_toggle").assertExists()

        // 4. Open Chamera Studio Workbench & verify Viewer Screen + (+, Play, Pause, Stop) directly beneath it
        composeRule.onNodeWithTag("nav_item_chamera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_studio_panel").assertExists()
        composeRule.onNodeWithTag("chamera_viewer_screen").assertExists()
        composeRule.onNodeWithTag("chamera_transport_controls").assertExists()
        composeRule.onNodeWithTag("chamera_add_media_button").assertExists()
        composeRule.onNodeWithTag("chamera_play_button").assertExists()
        composeRule.onNodeWithTag("chamera_pause_button").assertExists()
        composeRule.onNodeWithTag("chamera_stop_button").assertExists()

        // Verify the (+, Play, Pause, Stop) bar sits directly beneath the Viewer Screen
        val viewerBounds = composeRule.onNodeWithTag("chamera_viewer_screen").fetchSemanticsNode().boundsInRoot
        val transportBounds = composeRule.onNodeWithTag("chamera_transport_controls").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected transport bar (${transportBounds.top}) directly beneath viewer (${viewerBounds.bottom})",
            transportBounds.top >= viewerBounds.bottom - 1f && transportBounds.top <= viewerBounds.bottom + 40f
        )

        // Exercise Pause -> Stop -> Play transitions
        composeRule.onNodeWithTag("chamera_pause_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_stop_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CHAMERA FEED STOPPED").assertExists()
        composeRule.onNodeWithTag("chamera_play_button").performClick()
        composeRule.waitForIdle()

        // 5. Open Tab Switcher modal
        composeRule.onNodeWithTag("tab_switcher_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_switcher_modal").assertExists()
        composeRule.onNodeWithTag("close_tab_switcher_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun privacyAntidetectSubmenu_selectsDeviceAndCarrierPresetsAndLaunchesIsolatedTab() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Verify Live Creep Meter HUD is rendered in the viewport
        composeRule.onNodeWithTag("live_creep_meter_hud").assertExists()

        // Open Privacy & Antidetect Submenu directly via active profile identity pill
        composeRule.onNodeWithTag("active_profile_chip").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("privacy_antidetect_submenu").assertExists()
        composeRule.onNodeWithTag("submenu_apply_live_button").assertExists()
        composeRule.onNodeWithTag("submenu_new_isolated_tab_button").assertExists()
        composeRule.onNodeWithTag("submenu_rotate_ids_button").assertExists()
        composeRule.onNodeWithTag("submenu_rotate_fingerprint_toggle").assertExists()

        // Scroll submenu list to Mobile Device Preset card & select Google Pixel -> Pixel 10 Pro XL (TAC 35106801)
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_device_presets_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_brand_google_pixel").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_device_pixel_10_pro_xl").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Scroll submenu list to Telecom Carrier Preset card
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_carrier_presets_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_country_canada").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_carrier_ca_rogers").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Scroll to Generated Synthetic Identity Readout card and assert exists
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_synthetic_identity_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_synthetic_identity_card").assertExists()

        // Scroll back to Device card and exercise Rotate IDs button
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_device_presets_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_rotate_ids_button").performClick()
        composeRule.waitForIdle()

        // Launch configured persona into a brand-new isolated container tab
        composeRule.onNodeWithTag("submenu_new_isolated_tab_button").performClick()
        composeRule.waitForIdle()

        // Submenu should dismiss and Tab Switcher should now show 2 isolated tabs
        composeRule.onNodeWithTag("privacy_antidetect_submenu").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_switcher_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Isolated Tabs (2)").assertExists()
    }

    @Test
    fun chameraMediaIngestion_supportsJpgPngAndMp4WithLoopbackByteRangeStreaming() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BrowserViewModel(app)

        // 1. Create a real PNG image file and load into Chamera
        val pngFile = File(app.cacheDir, "sample_badge.png")
        val pngBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        pngBmp.eraseColor(android.graphics.Color.CYAN)
        FileOutputStream(pngFile).use { pngBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        vm.onChameraMediaPicked(Uri.fromFile(pngFile))
        waitUntilCondition { vm.uiState.value.chameraConfig.mediaDisplayName == "sample_badge.png" }
        assertEquals(ChameraSourceType.STATIC_IMAGE, vm.uiState.value.chameraConfig.sourceType)
        assertEquals("image/png", vm.uiState.value.chameraConfig.mediaMimeType)
        assertEquals(ChameraPlaybackState.PLAYING, vm.uiState.value.chameraConfig.playbackState)
        assertNotNull("Expected decoded PNG ImageBitmap preview", vm.chameraPreviewBitmap.value)

        // 2. Create a real JPEG (.jpeg) image file and load into Chamera
        val jpegFile = File(app.cacheDir, "portrait_frame.jpeg")
        val jpgBmp = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
        jpgBmp.eraseColor(android.graphics.Color.MAGENTA)
        FileOutputStream(jpegFile).use { jpgBmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }

        vm.onChameraMediaPicked(Uri.fromFile(jpegFile))
        waitUntilCondition { vm.uiState.value.chameraConfig.mediaDisplayName == "portrait_frame.jpeg" }
        assertEquals(ChameraSourceType.STATIC_IMAGE, vm.uiState.value.chameraConfig.sourceType)
        assertEquals("image/jpeg", vm.uiState.value.chameraConfig.mediaMimeType)
        assertNotNull("Expected decoded JPEG ImageBitmap preview", vm.chameraPreviewBitmap.value)

        // 3. Create a synthetic MP4 file (ISO BMFF ftyp header) and verify VIDEO_LOOP + HTTP 206 Range streaming
        val mp4File = File(app.cacheDir, "demo_feed.mp4")
        val fakeMp4Bytes = ByteArray(1024) { idx -> (idx % 251).toByte() }
        "ftypisom".toByteArray().copyInto(fakeMp4Bytes, destinationOffset = 4)
        mp4File.writeBytes(fakeMp4Bytes)

        vm.onChameraMediaPicked(Uri.fromFile(mp4File))
        waitUntilCondition { vm.uiState.value.chameraConfig.mediaDisplayName == "demo_feed.mp4" }
        val cfg = vm.uiState.value.chameraConfig
        assertEquals(ChameraSourceType.VIDEO_LOOP, cfg.sourceType)
        assertEquals("video/mp4", cfg.mediaMimeType)
        assertTrue(cfg.loopbackMediaUrl.contains("/chamera/media"))

        // Verify HTTP 206 Partial Content byte-range response from ChameraLoopbackServer for .mp4 seeking
        val rangeResp = HttpRepeaterEngine.executeRequest(
            method = "GET",
            url = cfg.loopbackMediaUrl,
            headersBlock = "Range: bytes=0-127",
            bodyText = ""
        ).getOrThrow()
        assertEquals(206, rangeResp.statusCode)

        // Verify Pause -> Stop -> Play state transitions on ViewModel
        vm.pauseChamera()
        assertEquals(ChameraPlaybackState.PAUSED, vm.uiState.value.chameraConfig.playbackState)
        vm.stopChamera()
        assertEquals(ChameraPlaybackState.STOPPED, vm.uiState.value.chameraConfig.playbackState)
        vm.playChamera()
        assertEquals(ChameraPlaybackState.PLAYING, vm.uiState.value.chameraConfig.playbackState)
        vm.loopbackServer.stop()
    }

    @Test
    fun chameraLoopbackServer_servesTestLabAndActiveScannerVerifiesAndFiltersFps() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = ChameraLoopbackServer(context)
        val port = server.startIfNeeded()
        assertTrue("Expected loopback server port > 0", port > 0)

        try {
            val labResp = HttpRepeaterEngine.executeRequest(
                method = "GET",
                url = server.testLabUrl,
                headersBlock = "Accept: text/html",
                bodyText = ""
            ).getOrThrow()
            assertEquals(200, labResp.statusCode)
            assertTrue(labResp.body.contains("Mirakest Browser Live Test Lab"))

            val rules = listOf(ScopeRuleEntity(hostPattern = "127.0.0.1"))
            val probes = HttpRepeaterEngine.runAuthorizedBoundaryProbes(
                baseUrl = "http://127.0.0.1:$port/api/echo",
                paramName = "q",
                rules = rules
            ).getOrThrow()
            assertEquals(7, probes.size)
            assertTrue(probes.any { it.reflectedCanary })

            // Run Active Proof-Based Scanner against local Test Lab
            val activeRes = com.example.security.ActiveVulnerabilityScanner.runAuthorizedScan(
                targetUrl = server.testLabUrl,
                scopeRules = rules,
                oastDomain = "oast.local.dev"
            ).getOrThrow()
            assertTrue(
                "Expected Swagger OpenAPI schema confirmed",
                activeRes.confirmedFindings.any { it.title.contains("Swagger", ignoreCase = true) }
            )
            assertTrue(
                "Expected GraphQL introspection confirmed",
                activeRes.confirmedFindings.any { it.title.contains("GraphQL Introspection", ignoreCase = true) }
            )
            assertTrue(
                "Expected non-credentialed CORS and X-Forwarded-Host filtered as FPs",
                activeRes.suppressedFalsePositives.isNotEmpty()
            )
        } finally {
            server.stop()
        }
    }

    @Test
    fun proxyGeoLockOpSecBurnerAndDomainShields_renderAndOperateCleanly() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Open Privacy & Antidetect Submenu
        composeRule.onNodeWithTag("active_profile_chip").performClick()
        composeRule.waitForIdle()

        // Verify OpSec Quick Actions (1-Tap Burner Tab, Panic Shred, .chameleon Backup)
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_opsec_actions")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_burner_tab_button").assertExists()
        composeRule.onNodeWithTag("submenu_panic_shred_button").assertExists()
        composeRule.onNodeWithTag("submenu_bundle_button").assertExists()

        // Scroll to Per-Container Proxy, Geo-Lock & JA4 Self-Test Card
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_proxy_geolock_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("proxy_geolock_card").assertExists()
        composeRule.onNodeWithTag("proxy_geo_lock_button").assertExists()
        composeRule.onNodeWithTag("ja4_self_test_button").assertExists()

        // Scroll to Per-Domain Shield Overrides Card
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_domain_shields_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("domain_shield_overrides_card").assertExists()

        // Scroll back up and open Encrypted .chameleon Vault dialog
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_opsec_actions")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_bundle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("encrypted_bundle_dialog").assertExists()
        composeRule.onNodeWithTag("bundle_export_button").assertExists()
        composeRule.onNodeWithTag("bundle_import_button").assertExists()
        composeRule.onNodeWithTag("bundle_close_button").performClick()
        composeRule.waitForIdle()

        // Launch 1-Tap Ephemeral Burner Tab
        composeRule.onNodeWithTag("submenu_burner_tab_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify Tab Switcher now shows 2 tabs with a BURNER tab
        composeRule.onNodeWithTag("tab_switcher_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Isolated Tabs (2)").assertExists()
        composeRule.onNodeWithTag("close_tab_switcher_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun layeredDeceptionEngine_supportsGraduatedTiersPerSiteOverridesAndLabFlags() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Open Antidetect Workbench -> dedicated Deception sub-tab
        composeRule.onNodeWithTag("nav_item_profiles").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_subtab_deception").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify Polymorphic Deception is an Experimental feature OFF by default
        composeRule.onNodeWithTag("panel_deception_settings_card").assertExists()
        composeRule.onNodeWithTag("panel_deception_experimental_toggle").assertIsOff()
        composeRule.onNodeWithTag("panel_deception_level_standard").assertDoesNotExist()

        // Opt-in to Experimental Polymorphic Deception
        composeRule.onNodeWithTag("panel_deception_experimental_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("panel_deception_experimental_toggle").assertIsOn()

        // Verify outcome-framed Off / Standard (default) / Aggressive chips & Tier 0 status
        composeRule.onNodeWithTag("panel_deception_level_off").assertExists()
        composeRule.onNodeWithTag("panel_deception_level_standard").assertIsSelected()
        composeRule.onNodeWithTag("panel_deception_level_aggressive").assertExists()
        composeRule.onNodeWithTag("panel_deception_tier0_banner").assertExists()
        composeRule.onNodeWithTag("panel_deception_autofreeze_toggle").assertExists()

        // Switch to Aggressive opt-in -> verify Tier 2 panel appears
        composeRule.onNodeWithTag("panel_deception_level_aggressive").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("panel_deception_tier2_panel").performScrollTo().assertExists()

        // Add Per-Site Override pinning chase.com as Frozen above all tiers
        composeRule.onNodeWithTag("panel_deception_override_domain_input").performScrollTo().performTextInput("chase.com")
        composeRule.onNodeWithTag("panel_deception_policy_pin_frozen").performScrollTo().performClick()
        composeRule.onNodeWithTag("panel_deception_add_override_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("chase.com").assertExists()

        // Unlock Tier 3 Experimental Lab -> verify versioned adversarial ML flags appear
        composeRule.onNodeWithTag("panel_deception_lab_unlock_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("panel_deception_tier3_lab_panel").assertExists()
        composeRule.onNodeWithTag("panel_deception_lab_gradient_toggle").assertExists()
        composeRule.onNodeWithTag("panel_deception_lab_p2p_toggle").assertExists()
        composeRule.onNodeWithTag("panel_deception_lab_fusion_toggle").assertExists()

        // Verify Explainable Lies & Spoof Audit Log recorded the level switch & site override
        composeRule.onNodeWithTag("panel_deception_audit_log_section").performScrollTo().assertExists()
        composeRule.onNodeWithText("[SITE] Per-Site Override: FROZEN", substring = true).assertExists()
    }

    @Test
    fun cookieBotAndMainSettingsMenu_populateHistorySelectSearchEnginesAndOmitDesktopMode() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // 1. Open Privacy/Antidetect Submenu and enable CookieBot to populate realistic session history
        composeRule.onNodeWithTag("active_profile_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("submenu_cookiebot_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_cookiebot_toggle").assertIsOff()
        composeRule.onNodeWithTag("submenu_cookiebot_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submenu_cookiebot_toggle").assertIsOn()

        // Open History from CookieBot card and confirm seeded visits appear
        composeRule.onNodeWithTag("submenu_cookiebot_view_history_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browsing_history_overlay").assertExists()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("CookieBot").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("CookieBot").onFirst().assertExists()
        composeRule.onNodeWithTag("close_history_button").performClick()
        composeRule.waitForIdle()

        // 2. Open Overflow Menu -> verify Desktop Mode is absent and open Main Settings
        composeRule.onNodeWithTag("browser_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Request Desktop Site", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Disable Desktop Viewport", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithTag("menu_settings_item").performClick()
        composeRule.waitForIdle()

        // 3. Verify Main Settings Menu, Google default + Bing/Brave/Yandex presets, and zero external brand copy
        composeRule.onNodeWithTag("browser_settings_overlay").assertExists()
        composeRule.onNodeWithTag("settings_search_engine_google").assertIsSelected()
        composeRule.onNodeWithTag("settings_search_engine_bing").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_search_engine_bing").assertIsSelected()
        composeRule.onNodeWithTag("settings_search_engine_brave").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_search_engine_brave").assertIsSelected()
        composeRule.onNodeWithTag("settings_search_engine_yandex").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_search_engine_yandex").assertIsSelected()

        // Scroll through major mobile settings sections
        composeRule.onNodeWithTag("browser_settings_list").performScrollToKey("settings_section_appearance")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_appearance_section").assertExists()

        composeRule.onNodeWithTag("browser_settings_list").performScrollToKey("settings_section_privacy")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_privacy_section").assertExists()
        composeRule.onNodeWithTag("settings_https_only_toggle").assertExists()

        composeRule.onNodeWithTag("browser_settings_list").performScrollToKey("settings_section_site_permissions")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_permissions_section").assertExists()

        composeRule.onNodeWithTag("browser_settings_list").performScrollToKey("settings_section_general")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_general_section").assertExists()

        composeRule.onNodeWithTag("close_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_settings_overlay").assertDoesNotExist()
    }

    @Test
    fun miraketNetworkSubmenu_configuresProxMintGeoProtocolDohDnsDirectoryAndWebRtcTest() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Open standalone Miraket Network submenu from top chrome pill
        composeRule.onNodeWithTag("miraket_network_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_network_submenu").assertExists()

        // 1. ProxMint Residential: select SOCKS5 (:824), United States -> California -> Los Angeles
        composeRule.onNodeWithTag("miraket_proxmint_card").assertExists()
        composeRule.onNodeWithTag("miraket_proto_socks5").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_proto_socks5").assertIsSelected()

        composeRule.onNodeWithTag("miraket_country_us").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_country_us").assertIsSelected()

        composeRule.onNodeWithTag("miraket_province_california").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_province_california").assertIsSelected()

        composeRule.onNodeWithTag("miraket_city_losangeles").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_city_losangeles").assertIsSelected()

        // 2. DNS-over-HTTPS toggle & 20-server DNS directory (Top 10 Public + 10 Uncommon/Niche)
        composeRule.onNodeWithTag("miraket_network_list").performScrollToKey("miraket_dns_header_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_dns_card").assertExists()
        composeRule.onNodeWithTag("miraket_doh_toggle").assertIsOn()
        composeRule.onNodeWithTag("miraket_doh_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_doh_toggle").assertIsOff()
        composeRule.onNodeWithTag("miraket_doh_toggle").performClick()
        composeRule.waitForIdle()

        // Select Quad9 in Top 10 Public, then switch to Uncommon / Niche (10) and select DNS.SB
        composeRule.onNodeWithTag("miraket_network_list").performScrollToKey("quad9")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_dns_item_quad9").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("miraket_network_list").performScrollToKey("miraket_dns_header_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_dns_tier_uncommon_niche").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_network_list").performScrollToKey("dns_sb")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_dns_item_dns_sb").performClick()
        composeRule.waitForIdle()

        // 3. WebRTC Leak Test section
        composeRule.onNodeWithTag("miraket_network_list").performScrollToKey("miraket_webrtc_leak_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_webrtc_card").assertExists()
        composeRule.onNodeWithTag("miraket_run_webrtc_test_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("miraket_webrtc_report").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("miraket_webrtc_report").assertExists()

        // Dismiss Miraket Network submenu
        composeRule.onNodeWithTag("close_miraket_network_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_network_submenu").assertDoesNotExist()
    }

    @Test
    fun experimentalTrafficShapingConsentDegradationAndCaptchaShield_defaultStatesAndToggleFlow() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // Open Privacy & Antidetect Submenu
        composeRule.onNodeWithTag("active_profile_chip").performClick()
        composeRule.waitForIdle()

        // CAPTCHA & Form Compatibility Shield must be ON by default
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_compat_health_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compat_health_card").assertExists()
        composeRule.onNodeWithTag("captcha_shield_toggle").assertIsOn()

        // Miraket Network launcher shortcut inside Privacy Submenu
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_miraket_network_launcher_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("miraket_network_launcher").assertExists()

        // Experimental #6 Human-Cadence Traffic Shaping must be OFF by default and toggleable
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_traffic_shaping_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("traffic_shaping_card").assertExists()
        composeRule.onNodeWithTag("traffic_shaping_toggle").assertIsOff()
        composeRule.onNodeWithTag("traffic_shaping_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("traffic_shaping_toggle").assertIsOn()
        composeRule.onNodeWithTag("mood_distracted").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Experimental #12 Consent-Aware API Degradation must be OFF by default and toggleable
        composeRule.onNodeWithTag("privacy_submenu_list").performScrollToKey("_consent_api_card")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_api_card").assertExists()
        composeRule.onNodeWithTag("consent_api_toggle").assertIsOff()
        composeRule.onNodeWithTag("consent_api_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_api_toggle").assertIsOn()
    }

    @Test
    fun chameraSubmenu_opensFromMenuAndFlipsFrontRearInSameViewer() {
        composeRule.waitForIdle()
        dismissMirakestSplashIfVisible()

        // 1. Open dedicated Chamera Virtual Camera submenu from browser overflow menu
        composeRule.onNodeWithTag("browser_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_chamera_submenu_item").performClick()
        composeRule.waitForIdle()

        // Verify unified Chamera Submenu, direct Upload button, live Viewer, Smart Lens badge & Flip button
        composeRule.onNodeWithTag("chamera_submenu_overlay").assertExists()
        composeRule.onNodeWithTag("chamera_submenu_upload_button").assertExists()
        composeRule.onNodeWithTag("chamera_viewer_screen").assertExists()
        composeRule.onNodeWithTag("chamera_add_media_button").assertExists()
        composeRule.onNodeWithTag("chamera_viewer_lens_badge").assertExists()
        composeRule.onNodeWithTag("chamera_auto_lens_switch").assertIsOn()

        // Verify Front -> Rear -> Front lens flip right inside the same Chamera viewer
        composeRule.onNodeWithTag("chamera_viewer_lens_badge").assertTextContains("FRONT", substring = true)
        composeRule.onNodeWithTag("chamera_viewer_flip_lens_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_viewer_screen").assertExists()
        composeRule.onNodeWithTag("chamera_viewer_lens_badge").assertTextContains("REAR", substring = true)
        composeRule.onNodeWithTag("chamera_viewer_flip_lens_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_viewer_lens_badge").assertTextContains("FRONT", substring = true)

        // Close dedicated Chamera Submenu
        composeRule.onNodeWithTag("close_chamera_submenu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_submenu_overlay").assertDoesNotExist()

        // 2. Also verify opening dedicated Chamera Submenu directly from top Chamera status pill
        composeRule.onNodeWithTag("chamera_status_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_submenu_overlay").assertExists()
        composeRule.onNodeWithTag("close_chamera_submenu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chamera_submenu_overlay").assertDoesNotExist()
    }

    private fun dismissMirakestSplashIfVisible() {
        composeRule.onNodeWithTag("mirakest_video_splash").assertExists()
        composeRule.onNodeWithTag("mirakest_splash_logo").assertExists()
        composeRule.onNodeWithTag("splash_skip_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mirakest_video_splash").assertDoesNotExist()
    }

    private suspend fun waitUntilCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(30)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }
}
