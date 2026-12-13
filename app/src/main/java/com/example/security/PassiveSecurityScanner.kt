package com.example.security

import com.example.model.*

/**
 * Passive & Client-Side Posture Auditor with built-in False-Positive Filtering.
 * Classifies findings across Common, Uncommon, Rare, and Extremely Dangerous tiers,
 * correlates SCA/library versions, credential hygiene, TLS/header posture, and
 * live client-side runtime security events (keylogger listeners, form skimming, AiTM, phishing).
 */
object PassiveSecurityScanner {

    val DEFAULT_COVERAGE_NOTES = listOf(
        "Browser-side DAST/TLS/DNS/SCA cannot observe custom server business-logic workflows (checkout step bypasses, negative quantities).",
        "Broken Object-Level Authorization (IDOR / BOLA) requires multi-role session comparison matrices.",
        "Kernel-mode rootkits, Active Directory / ADCS paths, firmware microcode, and compiled binary memory bugs require authenticated host/EDR agents."
    )

    fun auditPage(
        url: String,
        responseHeaders: Map<String, String>,
        hasMixedContent: Boolean = false,
        missingSriCount: Int = 0,
        clientSideCookiesCount: Int = 0,
        sourceScripts: List<SourceScriptEntry> = emptyList(),
        runtimeThreats: List<ClientRuntimeThreatEvent> = emptyList(),
        domSinkAlerts: List<DomSinkAlert> = emptyList(),
        hasPasswordOrCheckoutForm: Boolean = false,
        hasCsrfTokenInForms: Boolean = true,
        hasWebAuthnReference: Boolean = false,
        extraActiveFindings: List<SecurityFinding> = emptyList(),
        extraSuppressedFps: List<SecurityFinding> = emptyList(),
        activeScanCompleted: Boolean = false,
        activeScanSummary: String = "",
        tlsSummary: String = "",
        dnsEmailSummary: String = ""
    ): SecurityAuditReport {
        if (url.startsWith("about:")) {
            return SecurityAuditReport(
                url = url,
                grade = "A+",
                numericScore = 100,
                findings = emptyList(),
                suppressedFalsePositives = emptyList(),
                auditedHeadersCount = 0,
                coverageNotes = DEFAULT_COVERAGE_NOTES
            )
        }

        val lowerHeaders = responseHeaders.entries.associate { it.key.lowercase() to it.value }
        val rawFindings = mutableListOf<SecurityFinding>()
        val suppressedFps = mutableListOf<SecurityFinding>()
        suppressedFps.addAll(extraSuppressedFps)

        val isHttps = url.startsWith("https://", ignoreCase = true)
        val isLoopback = url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")

        // 1. Transport & Cleartext Check (Common / AiTM)
        if (!isHttps) {
            if (isLoopback) {
                suppressedFps.add(
                    SecurityFinding(
                        severity = FindingSeverity.INFO,
                        category = "Transport",
                        title = "Local Loopback HTTP Cleartext",
                        detail = "Loopback development host ($url) uses local HTTP.",
                        remediation = "Use HTTPS in staging and production environments.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.NETWORK_TLS,
                        verification = VerificationStatus.SUPPRESSED_FP,
                        confidenceScore = 100,
                        threatTag = ThreatVectorTag.AITM_MITM,
                        evidence = url,
                        fpFilterReason = "Filtered: 127.0.0.1/localhost is an isolated device-local secure context."
                    )
                )
            } else {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.CRITICAL,
                        category = "Transport",
                        title = "Unencrypted HTTP Transport (MitM Exposure)",
                        detail = "Page loaded over cleartext HTTP, exposing credentials and session cookies to network interception.",
                        remediation = "Enforce 301 HTTPS redirects and deploy Strict-Transport-Security.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.NETWORK_TLS,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 99,
                        threatTag = ThreatVectorTag.AITM_MITM,
                        evidence = "URL scheme: http://"
                    )
                )
            }
        }

        // 2. Server Banner & Framework Version Disclosure (Common / SCA)
        val serverBanner = lowerHeaders["server"]
        val poweredBy = lowerHeaders["x-powered-by"] ?: lowerHeaders["x-aspnet-version"]
        if (!serverBanner.isNullOrBlank() && Regex("""\d+\.\d+""").containsMatchIn(serverBanner)) {
            val isLegacy = Regex("""(Apache/2\.2|nginx/1\.(1[0-7]|[0-9])|IIS/[6-8]\.|PHP/[57]\.)""", RegexOption.IGNORE_CASE)
                .containsMatchIn(serverBanner)
            rawFindings.add(
                SecurityFinding(
                    severity = if (isLegacy) FindingSeverity.HIGH else FindingSeverity.LOW,
                    category = "Banner / Patching",
                    title = if (isLegacy) "Outdated Server Version Banner Detected" else "Verbose Server Version Banner",
                    detail = "Response advertises exact software version ($serverBanner), aiding version-to-CVE correlation.",
                    remediation = "Upgrade to a supported release and suppress minor version banners (e.g., server_tokens off).",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.SCA_SECRETS,
                    verification = if (isLegacy) VerificationStatus.CONFIRMED else VerificationStatus.PROBABLE,
                    confidenceScore = if (isLegacy) 92 else 80,
                    evidence = "Server: $serverBanner"
                )
            )
        }
        if (!poweredBy.isNullOrBlank()) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.LOW,
                    category = "Misconfiguration",
                    title = "Framework Version Leaked via Header",
                    detail = "Response exposes backend runtime metadata ($poweredBy).",
                    remediation = "Remove X-Powered-By / X-AspNet-Version headers in production reverse proxies.",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.DAST,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 95,
                    evidence = "Header: $poweredBy"
                )
            )
        }

        // 3. CSP & Magecart Script / Connect Enforcement
        val csp = lowerHeaders["content-security-policy"]
        if (csp.isNullOrBlank()) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.HIGH,
                    category = "CSP",
                    title = "Missing Content-Security-Policy (XSS & Skimmer Enabler)",
                    detail = "No CSP header restricts unauthorized script origins or outbound data exfiltration endpoints.",
                    remediation = "Deploy nonce-based CSP with strict script-src, connect-src, and frame-ancestors directives.",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.DAST,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 98,
                    threatTag = if (hasPasswordOrCheckoutForm) ThreatVectorTag.MAGECART else ThreatVectorTag.GENERAL,
                    evidence = "Header content-security-policy absent"
                )
            )
        } else {
            if (csp.contains("'unsafe-inline'", ignoreCase = true) || csp.contains("'unsafe-eval'", ignoreCase = true)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.MEDIUM,
                        category = "CSP",
                        title = "Permissive CSP Directives ('unsafe-inline' / 'unsafe-eval')",
                        detail = "CSP allows inline scripts or dynamic evaluation, weakening XSS and client-side skimmer defenses.",
                        remediation = "Replace 'unsafe-inline' with per-response cryptographic nonces and 'strict-dynamic'.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.DAST,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 94,
                        evidence = csp.take(140)
                    )
                )
            }
            if (Regex("""script-src[^;]*\*""").containsMatchIn(csp)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.HIGH,
                        category = "CSP",
                        title = "Wildcard (*) in CSP script-src",
                        detail = "Wildcard script-src allows loading arbitrary JavaScript from untrusted third-party domains.",
                        remediation = "Pin explicit trusted script origins or use strict-dynamic with nonces.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.DAST,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 95,
                        threatTag = ThreatVectorTag.MAGECART,
                        evidence = csp.take(140)
                    )
                )
            }
            if (hasPasswordOrCheckoutForm && !csp.contains("connect-src", ignoreCase = true)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.MEDIUM,
                        category = "Magecart Defense",
                        title = "Sensitive Form Page Missing CSP connect-src Allowlist",
                        detail = "Sensitive form/checkout page has no connect-src restriction to prevent unauthorized off-origin data beacons.",
                        remediation = "Add explicit CSP connect-src allowlisting only first-party and approved payment API origins.",
                        tier = VulnerabilityTier.UNCOMMON,
                        engine = ScannerEngineType.CLIENT_RUNTIME,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 88,
                        threatTag = ThreatVectorTag.MAGECART,
                        evidence = "Sensitive form detected without CSP connect-src"
                    )
                )
            }
        }

        // 4. HSTS & SSL-Stripping (Common / AiTM)
        val hsts = lowerHeaders["strict-transport-security"]
        if (isHttps && hsts.isNullOrBlank()) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.MEDIUM,
                    category = "HSTS",
                    title = "Missing Strict-Transport-Security (SSL-Strip Risk)",
                    detail = "HTTPS response lacks HSTS policy, leaving initial connections vulnerable to downgrade MitM.",
                    remediation = "Add Strict-Transport-Security: max-age=63072000; includeSubDomains; preload",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.NETWORK_TLS,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 96,
                    threatTag = ThreatVectorTag.AITM_MITM,
                    evidence = "HTTPS response missing strict-transport-security"
                )
            )
        }

        // 5. Clickjacking & Browser-in-the-Browser (BitB) Framing Defense
        val xfo = lowerHeaders["x-frame-options"]
        val hasFrameAncestors = csp?.contains("frame-ancestors", ignoreCase = true) == true
        if (xfo.isNullOrBlank() && !hasFrameAncestors) {
            rawFindings.add(
                SecurityFinding(
                    severity = if (hasPasswordOrCheckoutForm) FindingSeverity.HIGH else FindingSeverity.MEDIUM,
                    category = "Framing / BitB",
                    title = if (hasPasswordOrCheckoutForm) "Login/Checkout Page Missing Framing Defense (BitB Risk)" else "Missing Clickjacking Defense",
                    detail = "Neither CSP frame-ancestors nor X-Frame-Options prevents framing inside deceptive overlays or Browser-in-the-Browser phishing windows.",
                    remediation = "Set Content-Security-Policy: frame-ancestors 'none' and X-Frame-Options: DENY.",
                    tier = if (hasPasswordOrCheckoutForm) VulnerabilityTier.RARE else VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.DAST,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 95,
                    threatTag = ThreatVectorTag.PHISHING,
                    evidence = "No X-Frame-Options or CSP frame-ancestors"
                )
            )
        }

        // 6. Passive CORS Header Check
        val acao = lowerHeaders["access-control-allow-origin"]
        val acac = lowerHeaders["access-control-allow-credentials"]
        if (acao == "*" && acac.equals("true", ignoreCase = true)) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.CRITICAL,
                    category = "CORS",
                    title = "Wildcard CORS Combined With Credentials",
                    detail = "Access-Control-Allow-Origin: * alongside Allow-Credentials: true indicates unsafe cross-origin policy.",
                    remediation = "Validate Origin against an exact server-side allowlist when credentials are enabled.",
                    tier = VulnerabilityTier.UNCOMMON,
                    engine = ScannerEngineType.DAST,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 99,
                    evidence = "ACAO: * | ACAC: true"
                )
            )
        }

        // 7. Cookie Flags & CSRF Posture
        val setCookie = lowerHeaders["set-cookie"]
        if (!setCookie.isNullOrBlank()) {
            if (!setCookie.contains("httponly", ignoreCase = true)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.MEDIUM,
                        category = "Session Cookies",
                        title = "Cookie Missing HttpOnly Flag",
                        detail = "Set-Cookie lacks HttpOnly, allowing client-side scripts to read the token via document.cookie.",
                        remediation = "Append ; HttpOnly; Secure; SameSite=Lax (or Strict) to session cookies.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.DAST,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 96,
                        evidence = setCookie.take(90)
                    )
                )
            }
            if (isHttps && !setCookie.contains("secure", ignoreCase = true)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.MEDIUM,
                        category = "Session Cookies",
                        title = "Cookie Missing Secure Flag on HTTPS",
                        detail = "Cookie can be sent over unencrypted HTTP requests during downgrade attacks.",
                        remediation = "Append ; Secure to all cookies issued over HTTPS.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.DAST,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 96,
                        threatTag = ThreatVectorTag.AITM_MITM,
                        evidence = setCookie.take(90)
                    )
                )
            }
            if (!setCookie.contains("samesite", ignoreCase = true)) {
                rawFindings.add(
                    SecurityFinding(
                        severity = FindingSeverity.LOW,
                        category = "CSRF / Cookies",
                        title = "Cookie Missing Explicit SameSite Attribute",
                        detail = "Without SameSite=Lax/Strict, cross-site state-changing requests may carry session cookies.",
                        remediation = "Set SameSite=Lax or SameSite=Strict and verify anti-CSRF tokens.",
                        tier = VulnerabilityTier.COMMON,
                        engine = ScannerEngineType.DAST,
                        verification = VerificationStatus.CONFIRMED,
                        confidenceScore = 90,
                        evidence = setCookie.take(90)
                    )
                )
            }
        } else if (clientSideCookiesCount > 0) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.LOW,
                    category = "Session Cookies",
                    title = "$clientSideCookiesCount Non-HttpOnly Cookie(s) Accessible to JS",
                    detail = "Page scripts can read $clientSideCookiesCount cookie entries via document.cookie.",
                    remediation = "Move authentication and session identifiers to HttpOnly cookies.",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.CLIENT_RUNTIME,
                    verification = VerificationStatus.PROBABLE,
                    confidenceScore = 82,
                    evidence = "document.cookie entry count: $clientSideCookiesCount"
                )
            )
        }

        if (hasPasswordOrCheckoutForm && !hasCsrfTokenInForms) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.MEDIUM,
                    category = "CSRF",
                    title = "Form Missing Apparent Anti-CSRF Token Field",
                    detail = "Sensitive form has no visible hidden CSRF/nonce input field (verify header-based CSRF protection).",
                    remediation = "Include cryptographically random synchronizer CSRF tokens or enforce SameSite=Strict + custom headers.",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.CLIENT_RUNTIME,
                    verification = VerificationStatus.PROBABLE,
                    confidenceScore = 72,
                    evidence = "Sensitive <form> lacked csrf/nonce hidden field"
                )
            )
        }

        // 8. AiTM Posture: Password Login Without FIDO2/WebAuthn Support
        if (hasPasswordOrCheckoutForm && !hasWebAuthnReference && isHttps) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.INFO,
                    category = "AiTM Resilience",
                    title = "Login Flow Lacks Detected FIDO2 / WebAuthn Passkey Binding",
                    detail = "Origin-bound passkeys (WebAuthn) neutralize transparent AiTM reverse-proxy session relay attacks.",
                    remediation = "Adopt WebAuthn / FIDO2 passkeys alongside token binding for phishing-resistant authentication.",
                    tier = VulnerabilityTier.EXTREMELY_DANGEROUS,
                    engine = ScannerEngineType.CLIENT_RUNTIME,
                    verification = VerificationStatus.PROBABLE,
                    confidenceScore = 68,
                    threatTag = ThreatVectorTag.AITM_MITM,
                    evidence = "Password form present without navigator.credentials WebAuthn reference"
                )
            )
        }

        // 9. Mixed Content & Missing SRI (Magecart Supply-Chain Enabler)
        if (hasMixedContent) {
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.HIGH,
                    category = "Transport",
                    title = "Mixed Content Subresources on HTTPS Page",
                    detail = "HTTPS document loads cleartext http:// subresources, enabling active MitM script injection.",
                    remediation = "Serve all subresources over HTTPS and enable CSP upgrade-insecure-requests.",
                    tier = VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.NETWORK_TLS,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 98,
                    threatTag = ThreatVectorTag.AITM_MITM,
                    evidence = "Cleartext http:// asset reference inside HTTPS document"
                )
            )
        }

        if (missingSriCount > 0) {
            rawFindings.add(
                SecurityFinding(
                    severity = if (hasPasswordOrCheckoutForm) FindingSeverity.HIGH else FindingSeverity.MEDIUM,
                    category = "Supply Chain / SRI",
                    title = "$missingSriCount Third-Party Asset(s) Missing Subresource Integrity (SRI)",
                    detail = "External scripts/stylesheets lack integrity=\"sha384-...\" hashes, leaving the page exposed to CDN supply-chain tampering or Magecart skimming.",
                    remediation = "Pin cryptographic SRI integrity hashes and crossorigin=\"anonymous\" on third-party assets.",
                    tier = if (hasPasswordOrCheckoutForm) VulnerabilityTier.EXTREMELY_DANGEROUS else VulnerabilityTier.COMMON,
                    engine = ScannerEngineType.SCA_SECRETS,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 94,
                    threatTag = ThreatVectorTag.MAGECART,
                    evidence = "$missingSriCount external <script>/<link> tag(s) without integrity attribute"
                )
            )
        }

        // 10. Client-Side SCA & Leaked Credential Hygiene Scanner (with placeholder FP filter)
        if (sourceScripts.isNotEmpty()) {
            val (scaFindings, scaSuppressed) = scanScriptsForScaAndLeaks(sourceScripts)
            rawFindings.addAll(scaFindings)
            suppressedFps.addAll(scaSuppressed)
        }

        // 11. Correlate Live DOM Sink Alerts (Uncommon / DOM-XSS)
        domSinkAlerts.forEach { sink ->
            rawFindings.add(
                SecurityFinding(
                    severity = FindingSeverity.HIGH,
                    category = "DOM-XSS Sink",
                    title = "Unsanitized Source-to-Sink Flow into ${sink.sinkName}",
                    detail = "Client-side data from ${sink.matchedSource} reached ${sink.sinkName} with token '${sink.taintedToken}'.",
                    remediation = "Sanitize untrusted DOM inputs with Trusted Types or textContent instead of innerHTML/eval.",
                    tier = VulnerabilityTier.UNCOMMON,
                    engine = ScannerEngineType.CLIENT_RUNTIME,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 96,
                    evidence = sink.valueSnippet.take(120)
                )
            )
        }

        // 12. Correlate Live Client-Side Runtime Threats (Keylogger, Magecart, Prototype Pollution, Phishing)
        runtimeThreats.forEach { rt ->
            rawFindings.add(
                SecurityFinding(
                    severity = rt.severity,
                    category = rt.threatTag.label,
                    title = rt.title,
                    detail = rt.detail,
                    remediation = when (rt.threatTag) {
                        ThreatVectorTag.KEYLOGGER -> "Audit page scripts for unauthorized keyboard event bindings and enforce strict CSP connect-src/script-src."
                        ThreatVectorTag.MAGECART -> "Isolate payment inputs in PCI-compliant hosted iframes, enable SRI hashes, and monitor DOM mutations per PCI DSS 4.0 (6.4.3 / 11.6.1)."
                        ThreatVectorTag.PHISHING -> "Validate redirect URLs against a strict allowlist and enforce CSP frame-ancestors 'none'."
                        ThreatVectorTag.AITM_MITM -> "Enforce FIDO2/WebAuthn passkeys, HSTS preload, and strict origin verification."
                        ThreatVectorTag.GENERAL -> "Freeze Object.prototype or validate recursive JSON merge keys against __proto__/constructor/prototype."
                    },
                    tier = rt.tier,
                    engine = ScannerEngineType.CLIENT_RUNTIME,
                    verification = VerificationStatus.CONFIRMED,
                    confidenceScore = 93,
                    threatTag = rt.threatTag,
                    evidence = rt.evidence
                )
            )
        }

        // 13. Merge verified active scan findings & deduplicate
        rawFindings.addAll(extraActiveFindings)
        val deduplicated = rawFindings
            .distinctBy { "${it.category}|${it.title}|${it.evidence.take(40)}" }
            .sortedWith(
                compareBy<SecurityFinding> { it.severity.ordinal }
                    .thenByDescending { it.confidenceScore }
            )

        val dedupSuppressed = suppressedFps
            .distinctBy { "${it.category}|${it.title}|${it.fpFilterReason}" }

        // Compute posture score strictly from confirmed/probable non-suppressed findings
        var penalty = 0
        deduplicated.forEach { f ->
            if (f.verification != VerificationStatus.SUPPRESSED_FP) {
                penalty += when (f.severity) {
                    FindingSeverity.CRITICAL -> 26
                    FindingSeverity.HIGH -> 15
                    FindingSeverity.MEDIUM -> 8
                    FindingSeverity.LOW -> 4
                    FindingSeverity.INFO -> 1
                }
            }
        }
        val score = (100 - penalty).coerceIn(0, 100)
        val grade = when {
            score >= 95 -> "A+"
            score >= 85 -> "A"
            score >= 75 -> "B"
            score >= 60 -> "C"
            score >= 45 -> "D"
            else -> "F"
        }

        return SecurityAuditReport(
            url = url,
            grade = grade,
            numericScore = score,
            findings = deduplicated,
            suppressedFalsePositives = dedupSuppressed,
            auditedHeadersCount = lowerHeaders.size,
            activeScanCompleted = activeScanCompleted,
            activeScanSummary = activeScanSummary,
            tlsSummary = tlsSummary,
            dnsEmailSummary = dnsEmailSummary,
            coverageNotes = DEFAULT_COVERAGE_NOTES
        )
    }

    /**
     * Client-side SCA & Credential Hygiene Analyzer with False-Positive suppression
     * for dummy/example placeholder tokens.
     */
    fun scanScriptsForScaAndLeaks(
        scripts: List<SourceScriptEntry>
    ): Pair<List<SecurityFinding>, List<SecurityFinding>> {
        val confirmed = mutableListOf<SecurityFinding>()
        val suppressed = mutableListOf<SecurityFinding>()

        val legacyLibPatterns = listOf(
            Triple(Regex("""jQuery\s+v?(1\.\d+\.\d+|2\.\d+\.\d+|3\.[0-4]\.\d+)""", RegexOption.IGNORE_CASE), "Outdated jQuery Library", "Upgrade jQuery to 3.7+ to remediate known DOM XSS CVEs."),
            Triple(Regex("""AngularJS\s+v?(1\.\d+\.\d+)""", RegexOption.IGNORE_CASE), "End-of-Life AngularJS 1.x Detected", "Migrate off EOL AngularJS 1.x which is vulnerable to template sandbox escapes."),
            Triple(Regex("""lodash\s+v?(4\.17\.(?:[0-9]|1[0-9]|20)\b|[0-3]\.\d+\.\d+)""", RegexOption.IGNORE_CASE), "Outdated Lodash Library (Prototype Pollution Risk)", "Upgrade Lodash to 4.17.21+ to patch prototype pollution advisories.")
        )

        val secretPatterns = listOf(
            "AWS Access Key ID" to Regex("""\bAKIA[0-9A-Z]{16}\b"""),
            "GitHub Personal Access Token" to Regex("""\bghp_[A-Za-z0-9]{24,}\b"""),
            "Private Key Material" to Regex("""-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"""),
            "Live Payment Secret Key" to Regex("""\bsk_live_[0-9A-Za-z]{16,}\b""")
        )

        val placeholderMarkers = listOf("EXAMPLE", "DUMMY", "PLACEHOLDER", "YOUR_", "TEST1234", "00000000", "XXXXXXXX")

        scripts.forEach { script ->
            val code = script.rawCode
            if (code.isBlank()) return@forEach

            // Outdated JS libraries (SCA)
            legacyLibPatterns.forEach { (regex, title, fix) ->
                val match = regex.find(code)
                if (match != null) {
                    confirmed.add(
                        SecurityFinding(
                            severity = FindingSeverity.HIGH,
                            category = "SCA / Libraries",
                            title = "$title (${match.value})",
                            detail = "Client bundle ${script.url.substringAfterLast('/')} contains an outdated third-party library.",
                            remediation = fix,
                            tier = VulnerabilityTier.COMMON,
                            engine = ScannerEngineType.SCA_SECRETS,
                            verification = VerificationStatus.CONFIRMED,
                            confidenceScore = 91,
                            evidence = "${match.value} in ${script.url.take(60)}"
                        )
                    )
                }
            }

            // Hardcoded secrets with entropy & placeholder false-positive filtering
            secretPatterns.forEach { (label, regex) ->
                val match = regex.find(code)
                if (match != null) {
                    val token = match.value
                    val upper = token.uppercase()
                    val isPlaceholder = placeholderMarkers.any { upper.contains(it) } ||
                        token.toSet().size < 6
                    if (isPlaceholder) {
                        suppressed.add(
                            SecurityFinding(
                                severity = FindingSeverity.INFO,
                                category = "Secret Hygiene",
                                title = "Suppressed Placeholder $label",
                                detail = "Matched pattern in ${script.url.substringAfterLast('/')} but identified as low-entropy or example placeholder.",
                                remediation = "No action required if strictly a documentation placeholder.",
                                tier = VulnerabilityTier.EXTREMELY_DANGEROUS,
                                engine = ScannerEngineType.SCA_SECRETS,
                                verification = VerificationStatus.SUPPRESSED_FP,
                                confidenceScore = 95,
                                evidence = token.take(10) + "…",
                                fpFilterReason = "Filtered: Token failed Shannon-diversity / placeholder check (dummy example string)."
                            )
                        )
                    } else {
                        confirmed.add(
                            SecurityFinding(
                                severity = FindingSeverity.CRITICAL,
                                category = "Supply Chain / Secrets",
                                title = "Potential Leaked $label in Client Bundle",
                                detail = "High-entropy credential pattern found in publicly served script ${script.url.substringAfterLast('/')}.",
                                remediation = "Revoke and rotate the credential immediately; move all secret material to server-side vaults.",
                                tier = VulnerabilityTier.EXTREMELY_DANGEROUS,
                                engine = ScannerEngineType.SCA_SECRETS,
                                verification = VerificationStatus.CONFIRMED,
                                confidenceScore = 94,
                                evidence = "${token.take(8)}… (in ${script.url.take(48)})"
                            )
                        )
                    }
                }
            }
        }

        return confirmed to suppressed
    }
}
