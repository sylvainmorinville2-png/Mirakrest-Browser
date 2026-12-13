package com.example

import com.example.model.*
import com.example.security.*
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun coherenceValidator_detectsMismatchesAndAutoAligns() {
        val mismatched = ContainerProfile(
            name = "Drifted Profile",
            uaPresetName = UserAgentPreset.IOS_SAFARI.name,
            platformOverride = "Win32",
            webglVendor = "NVIDIA",
            webglRenderer = "Direct3D11 RTX 4070",
            proxyProtocolName = ProxyProtocol.SOCKS5.name,
            webrtcPolicyName = WebRtcPolicy.DEFAULT.name
        )
        val report = FingerprintCoherenceValidator.validate(mismatched)
        assertTrue("Expected low coherence score for contradictory profile, got ${report.score}", report.score < 60)
        assertTrue(report.issues.isNotEmpty())

        val aligned = FingerprintCoherenceValidator.autoAlign(mismatched)
        val alignedReport = FingerprintCoherenceValidator.validate(aligned)
        assertTrue("Expected >= 90 coherence after autoAlign, got ${alignedReport.score}", alignedReport.score >= 90)
    }

    @Test
    fun passiveSecurityScanner_flagsWeakHeadersAndRewardsHardenedHeaders() {
        val insecureReport = PassiveSecurityScanner.auditPage(
            url = "http://vulnerable.example.com/login",
            responseHeaders = mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Access-Control-Allow-Credentials" to "true",
                "Set-Cookie" to "sid=abc123"
            ),
            hasMixedContent = true,
            missingSriCount = 2
        )
        assertTrue(insecureReport.numericScore < 45)
        assertEquals("F", insecureReport.grade)

        val hardenedReport = PassiveSecurityScanner.auditPage(
            url = "https://secure.example.com/dashboard",
            responseHeaders = mapOf(
                "Content-Security-Policy" to "default-src 'self'; frame-ancestors 'none'; object-src 'none'",
                "Strict-Transport-Security" to "max-age=63072000; includeSubDomains; preload",
                "X-Content-Type-Options" to "nosniff",
                "X-Frame-Options" to "DENY",
                "Referrer-Policy" to "no-referrer",
                "Permissions-Policy" to "camera=(), microphone=()"
            )
        )
        assertTrue(hardenedReport.numericScore >= 95)
        assertEquals("A+", hardenedReport.grade)
    }

    @Test
    fun cryptoEncoderAndJwtAuditor_decodesAndFlagsAlgNone() {
        val raw = "ChameleonBrowser?dev=true&cam=1"
        val b64 = CryptoEncoderWorkbench.transform(raw, TransformOperation.BASE64_ENCODE)
        val roundtrip = CryptoEncoderWorkbench.transform(b64, TransformOperation.BASE64_DECODE)
        assertEquals(raw, roundtrip)

        val hex = CryptoEncoderWorkbench.transform("gecko", TransformOperation.HEX_ENCODE)
        assertEquals("6765636b6f", hex)
        assertEquals("gecko", CryptoEncoderWorkbench.transform(hex, TransformOperation.HEX_DECODE))

        val unsignedJwt = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJhdWRpdG9yIiwiaWF0IjoxNzM1Njg5NjAwfQ."
        val jwtAudit = CryptoEncoderWorkbench.inspectJwt(unsignedJwt)
        assertTrue(jwtAudit.isValidStructure)
        assertEquals("none", jwtAudit.algorithm)
        assertTrue(jwtAudit.securityWarnings.any { it.contains("CRITICAL", ignoreCase = true) })
    }

    @Test
    fun jsFormatterAndSourceMap_beautifiesAndUnpacksV3Map() {
        val minified = "function probe(a,b){if(a>0){return a+b;}return 0;}"
        val pretty = JsFormatterAndSourceMap.beautifyJavaScript(minified)
        assertTrue(pretty.contains("\n  if"))
        assertTrue(pretty.contains("return a+b;"))

        val mapJson = """
            {
              "version": 3,
              "file": "bundle.min.js",
              "sourceRoot": "src",
              "sources": ["auth/token.ts"],
              "sourcesContent": ["export const TOKEN_TTL = 3600;"],
              "names": ["TOKEN_TTL"],
              "mappings": "AAAA"
            }
        """.trimIndent()
        val unpacked = JsFormatterAndSourceMap.unpackSourceMapJson(mapJson).getOrThrow()
        assertEquals(3, unpacked.version)
        assertEquals(1, unpacked.unpackedFiles.size)
        assertEquals("src/auth/token.ts", unpacked.unpackedFiles[0].path)
        assertTrue(unpacked.unpackedFiles[0].content.contains("TOKEN_TTL"))
    }

    @Test
    fun scopeGuardrail_enforcesAuthorizedDomainsAndDiffsResponses() {
        val rules = listOf(
            ScopeRuleEntity(hostPattern = "127.0.0.1"),
            ScopeRuleEntity(hostPattern = "*.staging.example.com")
        )
        assertTrue(HttpRepeaterEngine.isUrlInAuthorizedScope("http://127.0.0.1:8080/api/echo", rules))
        assertTrue(HttpRepeaterEngine.isUrlInAuthorizedScope("https://api.staging.example.com/v1/users", rules))
        assertFalse(HttpRepeaterEngine.isUrlInAuthorizedScope("https://unauthorized-bank.com/api", rules))

        val base = RepeaterResponseSnapshot(200, "OK", 15, mapOf("Content-Type" to "application/json"), "{\"ok\":true}")
        val mod = RepeaterResponseSnapshot(403, "Forbidden", 22, mapOf("Content-Type" to "application/json"), "{\"ok\":false}")
        val diff = HttpRepeaterEngine.computeDiff(base, mod)
        assertTrue(diff.statusChanged)
        assertEquals(200, diff.baselineStatus)
        assertEquals(403, diff.currentStatus)
        assertTrue(diff.unifiedDiffLines.any { it.startsWith("+ ") })
    }

    @Test
    fun chameraMimeResolver_supportsJpgJpegPngAndMp4() {
        assertEquals("image/jpeg", ChameraConfig.resolveSupportedMimeType(null, "avatar.jpg"))
        assertEquals("image/jpeg", ChameraConfig.resolveSupportedMimeType("application/octet-stream", "photo.JPEG"))
        assertEquals("image/png", ChameraConfig.resolveSupportedMimeType(null, "overlay_alpha.png"))
        assertEquals("video/mp4", ChameraConfig.resolveSupportedMimeType("application/octet-stream", "clip_720p.mp4"))
        assertEquals("video/mp4", ChameraConfig.resolveSupportedMimeType("video/mp4", "stream_file"))
        assertNull(ChameraConfig.resolveSupportedMimeType("application/pdf", "document.pdf"))
    }

    @Test
    fun scaAndSecretFilter_flagsRealIssuesAndSuppressesPlaceholders() {
        val scripts = listOf(
            SourceScriptEntry(
                url = "https://shop.example.com/vendor.js",
                rawCode = "/*! jQuery v3.4.1 */ const docExample = 'AKIAIOSFODNN7EXAMPLE'; const realKey = 'AKIA9K7M2X8Q4W1Z6P3R';"
            )
        )
        val (confirmed, suppressed) = PassiveSecurityScanner.scanScriptsForScaAndLeaks(scripts)
        assertTrue("Expected outdated jQuery confirmed", confirmed.any { it.title.contains("jQuery") })
        assertTrue("Expected placeholder token suppressed as FP", suppressed.any { it.verification == VerificationStatus.SUPPRESSED_FP })

        val baseline = Soft404Baseline(
            statusCode = 200,
            contentType = "text/html; charset=utf-8",
            bodyLength = 120,
            bodySignature = "<!doctype html><html><body>SPA Not Found</body></html>"
        )
        assertTrue(baseline.matches(200, "text/html", "<!doctype html><html><body>SPA Not Found</body></html>"))
        assertFalse(baseline.matches(200, "application/json", "{\"openapi\":\"3.0.3\",\"paths\":{}}"))
    }

    @Test
    fun all18MobileDevicePresets_generateLuhnValidImeisAndCompleteHardwareIds() {
        assertEquals(18, MobileDevicePreset.entries.size)
        assertEquals(6, MobileDevicePreset.brands.size)

        // Verify exact mathematical Luhn Mod-10 IMEI generation across all 6 brands
        val samplePairs = listOf(
            "35291338" to "481920", // Samsung S26 Ultra -> 352913384819205
            "35106801" to "519042", // Pixel 10 Pro XL
            "35463954" to "308491", // Moto Razr 50
            "35775740" to "274918", // iPhone 17 Pro Max
            "86653408" to "331904", // RedMagic 11 Pro
            "35851358" to "148920"  // Sony Xperia 1 V
        )
        assertEquals("352913384819205", MobileIdentityGenerator.buildValidImei("35291338", "481920"))
        samplePairs.forEach { (tac, snr) ->
            val imei = MobileIdentityGenerator.buildValidImei(tac, snr)
            assertEquals(15, imei.length)
            assertTrue("Expected IMEI $imei to start with $tac$snr", imei.startsWith("$tac$snr"))
            assertTrue("Expected Luhn-valid IMEI for $imei", MobileIdentityGenerator.verifyLuhn(imei))
        }

        val base = ContainerProfile(name = "Base", canvasNoiseSeed = 54321, audioNoiseSeed = 65432)
        MobileDevicePreset.entries.forEach { preset ->
            val applied = base.withMobileDevicePreset(preset, rotateFingerprint = false)
            assertEquals(15, applied.deviceImei.length)
            assertTrue("Expected IMEI to start with TAC ${preset.tac8}", applied.deviceImei.startsWith(preset.tac8))
            assertTrue("Expected Luhn-valid IMEI for ${preset.displayName}", MobileIdentityGenerator.verifyLuhn(applied.deviceImei))
            assertTrue(applied.deviceSerial.isNotBlank())
            assertEquals(16, applied.androidId.length)
            assertEquals(36, applied.advertisingId.length)
            assertTrue(applied.wifiMacAddress.startsWith(preset.ouiPrefix))
            assertTrue(applied.bluetoothMacAddress.startsWith(preset.ouiPrefix))
            assertNotEquals(applied.wifiMacAddress, applied.bluetoothMacAddress)
            assertEquals(32, applied.widevineId.length)
            // Fingerprint seeds preserved when rotateFingerprint = false
            assertEquals(54321, applied.canvasNoiseSeed)
            assertEquals(65432, applied.audioNoiseSeed)
        }

        // Verify optional fingerprint rotation changes seeds & vault tag
        val rotated = base.withMobileDevicePreset(MobileDevicePreset.PIXEL_10_PRO_XL, rotateFingerprint = true)
        assertTrue(rotated.canvasNoiseSeed != 54321 || rotated.audioNoiseSeed != 65432)
    }

    @Test
    fun all12TelecomCarrierPresets_generateValid15DigitImsiAndLuhnIccid() {
        assertEquals(12, TelecomCarrierPreset.entries.size)
        assertEquals(4, TelecomCarrierPreset.byCountry("Canada").size)
        assertEquals(4, TelecomCarrierPreset.byCountry("United States").size)
        assertEquals(4, TelecomCarrierPreset.byCountry("United Kingdom").size)

        val base = ContainerProfile(name = "Carrier Test")
        TelecomCarrierPreset.entries.forEach { carrier ->
            val applied = base.withTelecomCarrierPreset(carrier, rotateFingerprint = false)
            assertEquals(15, applied.carrierImsi.length)
            assertTrue("IMSI must start with PLMN ${carrier.plmnId}", applied.carrierImsi.startsWith(carrier.plmnId))
            assertTrue("ICCID must start with prefix ${carrier.iccidPrefix}", applied.carrierIccid.startsWith(carrier.iccidPrefix))
            assertEquals(19, applied.carrierIccid.length)
            assertTrue("ICCID must pass Luhn check for ${carrier.displayName}", MobileIdentityGenerator.verifyLuhn(applied.carrierIccid))
            assertEquals(carrier.defaultTimezone, applied.timezoneId)
            assertEquals(carrier.defaultLocale, applied.localeTag)
        }

        // Verify Zero-Knowledge deterministic seed vault reproducibility & telephony coherence healing
        val s1 = base.withDerivedVaultSeed("chameleon-master-key")
        val s2 = base.withDerivedVaultSeed("chameleon-master-key")
        assertEquals(s1.canvasNoiseSeed, s2.canvasNoiseSeed)
        assertEquals(s1.audioNoiseSeed, s2.audioNoiseSeed)
        assertEquals(s1.vaultSeedFingerprint, s2.vaultSeedFingerprint)

        val brokenSim = base.withTelecomCarrierPreset(TelecomCarrierPreset.UK_EE, rotateFingerprint = false).copy(
            deviceImei = "352913384819200", // invalid Luhn digit
            timezoneId = "America/New_York" // UK carrier + US timezone mismatch
        )
        val report = FingerprintCoherenceValidator.validate(brokenSim)
        assertTrue(report.issues.any { it.title.contains("IMEI Luhn") })
        assertTrue(report.issues.any { it.title.contains("UK Carrier") })
        val healed = FingerprintCoherenceValidator.autoAlign(brokenSim)
        assertTrue(MobileIdentityGenerator.verifyLuhn(healed.deviceImei))
        assertEquals("Europe/London", healed.timezoneId)
    }

    @Test
    fun proxyDiagnosticsClient_mapsCountryCodesToAlignedCarriers() {
        assertEquals(TelecomCarrierPreset.CA_ROGERS, ProxyDiagnosticsClient.suggestCarrierForCountry("ca"))
        assertEquals(TelecomCarrierPreset.US_TMOBILE, ProxyDiagnosticsClient.suggestCarrierForCountry("US"))
        assertEquals(TelecomCarrierPreset.UK_EE, ProxyDiagnosticsClient.suggestCarrierForCountry("gb"))
        assertNull(ProxyDiagnosticsClient.suggestCarrierForCountry("de"))
    }

    @Test
    fun privacyOpSecEngine_stripsTrackingParamsAndRoundTripsAes256GcmBundle() {
        val dirtyUrl = "https://shop.example.com/item/42?color=emerald&utm_source=ads&fbclid=IwAR12345&gclid=Cj0KCQ&page=2#details"
        val cleanUrl = PrivacyOpSecEngine.stripTrackingParams(dirtyUrl)
        assertEquals("https://shop.example.com/item/42?color=emerald&page=2#details", cleanUrl)

        val profile = ContainerProfile(
            name = "Toronto OpSec",
            proxyHost = "198.51.100.55",
            proxyPort = 40005,
            geoSpoofEnabled = true,
            geoLatitude = 43.6532,
            geoLongitude = -79.3832,
            geoCityLabel = "Toronto, CA"
        ).withMobileDevicePreset(MobileDevicePreset.SAMSUNG_S26_ULTRA, rotateFingerprint = false)
            .withTelecomCarrierPreset(TelecomCarrierPreset.CA_ROGERS, rotateFingerprint = false)
        val rules = listOf(
            DomainShieldRuleEntity(domainPattern = "figma.com", relaxCanvasWebgl = true, relaxFonts = true)
        )

        val encrypted = PrivacyOpSecEngine.exportEncryptedBundle(profile, rules, "hunter2-vault-key").getOrThrow()
        assertTrue(encrypted.contains("chameleon-bundle-v1"))
        assertFalse("Ciphertext must not leak plaintext profile name", encrypted.contains("Toronto OpSec"))

        val decrypted = PrivacyOpSecEngine.importEncryptedBundle(encrypted, "hunter2-vault-key").getOrThrow()
        assertEquals("Toronto OpSec", decrypted.profile.name)
        assertEquals("198.51.100.55", decrypted.profile.proxyHost)
        assertEquals(1, decrypted.domainShieldRules.size)
        assertEquals("figma.com", decrypted.domainShieldRules[0].domainPattern)

        val wrongKey = PrivacyOpSecEngine.importEncryptedBundle(encrypted, "wrong-passphrase")
        assertTrue("Decryption with wrong passphrase must fail", wrongKey.isFailure)
    }
}
