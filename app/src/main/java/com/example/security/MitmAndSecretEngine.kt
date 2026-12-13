package com.example.security

import com.example.model.FindingSeverity
import com.example.model.JsReconInventory
import com.example.model.NetworkLogEntry
import com.example.model.SourceScriptEntry
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

// ============================================================================
// 1. IN-BROWSER MITM PROXY & REQUEST/RESPONSE TAMPER ENGINE (AUTHORIZED SCOPE)
// ============================================================================

enum class MitmRuleStage(val label: String, val directionBadge: String) {
    REQUEST_HEADER("Set Request Header", "REQ+"),
    REMOVE_REQUEST_HEADER("Strip Request Header", "REQ-"),
    RESPONSE_HEADER("Set Response Header", "RESP+"),
    REMOVE_RESPONSE_HEADER("Strip Response Header", "RESP-"),
    URL_PARAM_REWRITE("Rewrite URL / Query", "URL~")
}

data class MitmTamperRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val stage: MitmRuleStage,
    val hostFilter: String = "*",
    val matchKeyOrPattern: String,
    val replacementValue: String = "",
    val enabled: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("stage", stage.name)
        put("hostFilter", hostFilter)
        put("matchKeyOrPattern", matchKeyOrPattern)
        put("replacementValue", replacementValue)
        put("enabled", enabled)
    }
}

data class MitmFlowEvent(
    val id: String = UUID.randomUUID().toString(),
    val direction: String, // "REQ", "RESP", "BREAKPOINT"
    val method: String,
    val url: String,
    val ruleOrAction: String,
    val detail: String,
    val statusCode: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

data class MitmExposureVector(
    val severity: FindingSeverity,
    val title: String,
    val evidence: String,
    val mitigation: String
)

data class MitmTransportAssessment(
    val resilienceScore: Int,
    val statusLabel: String,
    val totalFlowsInspected: Int,
    val cleartextFlowCount: Int,
    val unguardedCookieFlowCount: Int,
    val missingHsts: Boolean,
    val vectors: List<MitmExposureVector>
)

/**
 * Browser-internal HTTP/HTTPS MitM Proxy & Tamper Rule Engine.
 * Operates strictly within the user's own browser tabs against Authorized Scope hosts.
 */
object MitmProxyEngine {

    fun defaultPresetRules(): List<MitmTamperRule> = listOf(
        MitmTamperRule(
            id = "mitm_preset_strip_csp",
            name = "Strip Content-Security-Policy (Staging Test)",
            stage = MitmRuleStage.REMOVE_RESPONSE_HEADER,
            hostFilter = "*",
            matchKeyOrPattern = "content-security-policy",
            enabled = false
        ),
        MitmTamperRule(
            id = "mitm_preset_strip_xfo",
            name = "Strip X-Frame-Options (Framing Audit)",
            stage = MitmRuleStage.REMOVE_RESPONSE_HEADER,
            hostFilter = "*",
            matchKeyOrPattern = "x-frame-options",
            enabled = false
        ),
        MitmTamperRule(
            id = "mitm_preset_xff_probe",
            name = "Inject X-Forwarded-For Proxy Header",
            stage = MitmRuleStage.REQUEST_HEADER,
            hostFilter = "*",
            matchKeyOrPattern = "X-Forwarded-For",
            replacementValue = "127.0.0.1",
            enabled = false
        ),
        MitmTamperRule(
            id = "mitm_preset_cors_origin",
            name = "Inject CORS Origin Audit Header",
            stage = MitmRuleStage.REQUEST_HEADER,
            hostFilter = "*",
            matchKeyOrPattern = "X-Audit-Origin-Probe",
            replacementValue = "mirakest-authorized-scope",
            enabled = false
        )
    )

    fun assessTransportPosture(
        activeUrl: String,
        mainFrameHeaders: Map<String, String>,
        networkLogs: List<NetworkLogEntry>
    ): MitmTransportAssessment {
        val vectors = mutableListOf<MitmExposureVector>()
        val lowerMain = mainFrameHeaders.entries.associate { it.key.lowercase() to it.value }

        val nonLoopbackLogs = networkLogs.filterNot {
            it.url.startsWith("http://127.0.0.1") || it.url.startsWith("http://localhost") || it.url.startsWith("about:")
        }
        val cleartextFlows = nonLoopbackLogs.filter { it.url.startsWith("http://", ignoreCase = true) }

        val isHttpsPage = activeUrl.startsWith("https://", ignoreCase = true)
        val isLoopbackPage = activeUrl.startsWith("http://127.0.0.1") || activeUrl.startsWith("http://localhost")
        val hsts = lowerMain["strict-transport-security"].orEmpty()
        val missingHsts = isHttpsPage && hsts.isBlank()

        if (activeUrl.startsWith("http://", ignoreCase = true) && !isLoopbackPage) {
            vectors.add(
                MitmExposureVector(
                    severity = FindingSeverity.CRITICAL,
                    title = "Top-Level Cleartext HTTP Navigation",
                    evidence = activeUrl.take(80),
                    mitigation = "Serve over TLS 1.3 and enforce 301 redirect + HSTS preload."
                )
            )
        }

        if (missingHsts) {
            vectors.add(
                MitmExposureVector(
                    severity = FindingSeverity.MEDIUM,
                    title = "Missing HSTS Downgrade Protection",
                    evidence = "strict-transport-security header absent on HTTPS document",
                    mitigation = "Deploy Strict-Transport-Security: max-age=63072000; includeSubDomains; preload."
                )
            )
        } else if (hsts.isNotBlank()) {
            val maxAge = Regex("""max-age=(\d+)""", RegexOption.IGNORE_CASE)
                .find(hsts)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            if (maxAge in 1..15_551_999) {
                vectors.add(
                    MitmExposureVector(
                        severity = FindingSeverity.LOW,
                        title = "Short HSTS max-age Window (${maxAge}s)",
                        evidence = hsts.take(80),
                        mitigation = "Increase HSTS max-age to at least 31536000 (1 year) and add includeSubDomains."
                    )
                )
            }
        }

        if (cleartextFlows.isNotEmpty()) {
            vectors.add(
                MitmExposureVector(
                    severity = FindingSeverity.HIGH,
                    title = "${cleartextFlows.size} Cleartext HTTP Subresource/API Flow(s)",
                    evidence = cleartextFlows.first().url.take(80),
                    mitigation = "Upgrade all API and asset calls to HTTPS; add CSP upgrade-insecure-requests."
                )
            )
        }

        var unguardedCookieCount = 0
        nonLoopbackLogs.forEach { entry ->
            val setCookie = entry.responseHeaders.entries
                .firstOrNull { it.key.equals("set-cookie", ignoreCase = true) }?.value.orEmpty()
            if (setCookie.isNotBlank()) {
                if (!setCookie.contains("secure", ignoreCase = true) || !setCookie.contains("httponly", ignoreCase = true)) {
                    unguardedCookieCount++
                }
            }
        }
        if (unguardedCookieCount > 0) {
            vectors.add(
                MitmExposureVector(
                    severity = FindingSeverity.MEDIUM,
                    title = "$unguardedCookieCount Set-Cookie Flow(s) Missing Secure/HttpOnly",
                    evidence = "Observed in live network responses",
                    mitigation = "Mark session cookies Secure, HttpOnly, and SameSite=Lax/Strict to block SSL-strip harvesting."
                )
            )
        }

        val corsWildcardFlows = nonLoopbackLogs.filter { entry ->
            val acao = entry.responseHeaders.entries.firstOrNull { it.key.equals("access-control-allow-origin", true) }?.value
            val acac = entry.responseHeaders.entries.firstOrNull { it.key.equals("access-control-allow-credentials", true) }?.value
            acao == "*" && acac.equals("true", ignoreCase = true)
        }
        if (corsWildcardFlows.isNotEmpty()) {
            vectors.add(
                MitmExposureVector(
                    severity = FindingSeverity.CRITICAL,
                    title = "Credentialed Wildcard CORS Flow Observed",
                    evidence = corsWildcardFlows.first().url.take(80),
                    mitigation = "Restrict Access-Control-Allow-Origin to explicit trusted origins when credentials are enabled."
                )
            )
        }

        var penalty = 0
        vectors.forEach { v ->
            penalty += when (v.severity) {
                FindingSeverity.CRITICAL -> 32
                FindingSeverity.HIGH -> 20
                FindingSeverity.MEDIUM -> 12
                FindingSeverity.LOW -> 5
                FindingSeverity.INFO -> 1
            }
        }
        val score = (100 - penalty).coerceIn(0, 100)
        val label = when {
            score >= 90 -> "Hardened Transport"
            score >= 70 -> "Moderate Downgrade Surface"
            else -> "High MitM / Downgrade Exposure"
        }
        return MitmTransportAssessment(
            resilienceScore = score,
            statusLabel = label,
            totalFlowsInspected = networkLogs.size,
            cleartextFlowCount = cleartextFlows.size,
            unguardedCookieFlowCount = unguardedCookieCount,
            missingHsts = missingHsts,
            vectors = vectors
        )
    }
}

// ============================================================================
// 2. AUTOMATIC SECRET, CREDENTIAL & API ENDPOINT FINDER (PASSIVE AUTO-LOGGER)
// ============================================================================

enum class SecretFindingCategory(val label: String, val badge: String) {
    API_ENDPOINT("API Endpoints", "ENDPOINT"),
    API_KEY_TOKEN("API Keys & Tokens", "KEY/TOKEN"),
    EXPOSED_CREDENTIAL("Credentials & User/Pass", "USER/PASS"),
    EXPOSED_DATA_CONFIG("Exposed Data & Config", "DATA/CFG")
}

data class AutoLoggedSecretEntry(
    val id: String = UUID.randomUUID().toString(),
    val dedupKey: String,
    val category: SecretFindingCategory,
    val severity: FindingSeverity,
    val detectorName: String,
    val matchedValue: String,
    val maskedPreview: String,
    val sourceLocation: String,
    val pageOriginUrl: String,
    val contextSnippet: String,
    val remediation: String,
    val discoveredAt: Long = System.currentTimeMillis()
)

/**
 * Passive, zero-keylogger Secret & Endpoint Auditor that inspects server-delivered scripts,
 * HTML comments, recon inventories, and network URLs/headers as the user browses and logs
 * discovered API endpoints, hardcoded tokens, exposed credentials, and leaked config data locally.
 */
object SecretEndpointFinderEngine {

    private data class DetectorRule(
        val name: String,
        val category: SecretFindingCategory,
        val severity: FindingSeverity,
        val regex: Regex,
        val remediation: String,
        val valueGroup: Int = 0
    )

    private val scriptAndMarkupRules = listOf(
        // Cloud & SaaS API Keys / Tokens
        DetectorRule(
            name = "AWS Access Key ID",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""\b((?:AKIA|ASIA)[0-9A-Z]{16})\b"""),
            remediation = "Revoke IAM key immediately and replace with short-lived server-side STS credentials.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Google Cloud / Firebase API Key",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.HIGH,
            regex = Regex("""\b(AIza[0-9A-Za-z\-_]{35})\b"""),
            remediation = "Restrict key by HTTP referrer/API scope in Cloud Console or move privileged calls server-side.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "GitHub Access Token",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""\b((?:ghp|gho|ghu|ghs)_[A-Za-z0-9]{24,}|github_pat_[A-Za-z0-9_]{24,})\b"""),
            remediation = "Revoke GitHub Personal Access Token and remove from client-facing bundles.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Live Payment Secret Key",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""\b((?:sk|rk)_live_[0-9A-Za-z]{16,})\b"""),
            remediation = "Never ship secret payment keys to browsers; use publishable keys (pk_) only on client.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Slack Token / Webhook",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""\b(xox[baprs]-[0-9A-Za-z\-]{16,}|https://hooks\.slack\.com/services/T[A-Z0-9]+/B[A-Z0-9]+/[A-Za-z0-9]+)\b"""),
            remediation = "Rotate Slack token/webhook and proxy notifications through an authenticated backend endpoint.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "SendGrid API Key",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""\b(SG\.[A-Za-z0-9_\-]{16,}\.[A-Za-z0-9_\-]{16,})\b"""),
            remediation = "Revoke SendGrid key immediately; email dispatch must occur strictly on the backend.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Embedded Private Key Block",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""(-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----)"""),
            remediation = "Purge private key material from web assets and reissue affected certificates/keys.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Hardcoded JWT Bearer Token",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.HIGH,
            regex = Regex("""\b(eyJ[A-Za-z0-9_\-]{10,}\.eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{8,})\b"""),
            remediation = "Avoid embedding static JWTs in scripts; issue short-lived HttpOnly session tokens dynamically.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Hardcoded API Secret / Access Token Assignment",
            category = SecretFindingCategory.API_KEY_TOKEN,
            severity = FindingSeverity.HIGH,
            regex = Regex("""(?i)\b(?:api[_-]?key|apikey|x-api-key|access[_-]?token|auth[_-]?token|client[_-]?secret|api[_-]?secret|jwt[_-]?secret)\b\s*["']?\s*[:=]\s*["']([A-Za-z0-9_\-\.~+/]{10,120})["']"""),
            remediation = "Move API secrets to backend environment vaults; never embed static secrets in client JS.",
            valueGroup = 0
        ),

        // Exposed Credentials / Usernames & Passwords in Source, URLs, DB URIs & Comments
        DetectorRule(
            name = "Basic-Auth Username:Password in URL",
            category = SecretFindingCategory.EXPOSED_CREDENTIAL,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""(https?://[A-Za-z0-9._%\-]+:[^@\s/"'<>]{3,}@[A-Za-z0-9.\-]+(?::\d+)?)"""),
            remediation = "Remove embedded RFC-3986 user:password credentials from URLs and migrate to header/session auth.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Database / Broker URI With Credentials",
            category = SecretFindingCategory.EXPOSED_CREDENTIAL,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""((?:mongodb(?:\+srv)?|postgres(?:ql)?|mysql|redis|amqp|mssql)://[^:\s"'<>]+:[^@\s"'<>]+@[^\s"'<>]+)"""),
            remediation = "Rotate database password immediately and restrict DB network ingress strictly to backend tiers.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Hardcoded Password / Credential Assignment",
            category = SecretFindingCategory.EXPOSED_CREDENTIAL,
            severity = FindingSeverity.CRITICAL,
            regex = Regex("""(?i)\b(?:password|passwd|pwd|db_pass|db_password|admin_pass|default_password|smtp_pass|login_pass)\b\s*["']?\s*[:=]\s*["']([^"'\r\n]{4,64})["']"""),
            remediation = "Remove hardcoded password literals from client scripts/comments and rotate compromised accounts.",
            valueGroup = 0
        ),
        DetectorRule(
            name = "Hardcoded Username / Admin Account Literal",
            category = SecretFindingCategory.EXPOSED_CREDENTIAL,
            severity = FindingSeverity.MEDIUM,
            regex = Regex("""(?i)\b(?:admin_user|db_user|default_user|service_user|auth_user|ftp_user|username)\b\s*["']?\s*[:=]\s*["']([A-Za-z0-9._@\-]{3,64})["']"""),
            remediation = "Eliminate hardcoded account identifiers and test credentials from production frontend bundles.",
            valueGroup = 0
        ),

        // Exposed Data, Env Blocks, Cloud Buckets & Internal Infrastructure
        DetectorRule(
            name = "Exposed .env / Backend Config Variable",
            category = SecretFindingCategory.EXPOSED_DATA_CONFIG,
            severity = FindingSeverity.HIGH,
            regex = Regex("""\b((?:AWS_SECRET_ACCESS_KEY|DATABASE_URL|DB_PASSWORD|STRIPE_SECRET_KEY|PRIVATE_KEY|SMTP_PASSWORD|SESSION_SECRET)\s*=\s*[^\s"'<>]{4,100})"""),
            remediation = "Block public access to .env files and strip server environment variables from client build outputs.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Cloud Storage Bucket / Realtime DB Endpoint",
            category = SecretFindingCategory.EXPOSED_DATA_CONFIG,
            severity = FindingSeverity.MEDIUM,
            regex = Regex("""\b((?:https?://)?(?:[a-z0-9.\-]+\.s3(?:-[a-z0-9\-]+)?\.amazonaws\.com|[a-z0-9\-]+\.firebaseio\.com|[a-z0-9\-]+\.blob\.core\.windows\.net)(?:/[A-Za-z0-9_\-./]*)?)"""),
            remediation = "Verify bucket ACLs / security rules prevent unauthenticated public listing or write access.",
            valueGroup = 1
        ),
        DetectorRule(
            name = "Internal RFC-1918 Backend Endpoint Leaked",
            category = SecretFindingCategory.EXPOSED_DATA_CONFIG,
            severity = FindingSeverity.LOW,
            regex = Regex("""(https?://(?:10\.\d{1,3}\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[0-1])\.\d{1,3}\.\d{1,3})(?::\d+)?(?:/[A-Za-z0-9_\-./]*)?)"""),
            remediation = "Strip internal staging/intranet IP addresses from production JavaScript bundles.",
            valueGroup = 1
        )
    )

    private val endpointExtractRegex = Regex(
        """["'`]((?:https?://[A-Za-z0-9.\-]+(?::\d+)?)?/(?:api|v1|v2|v3|graphql|oauth|auth|admin|internal|rest|rpc|actuator|swagger|openapi)[A-Za-z0-9_\-./?=&#]*|wss?://[A-Za-z0-9.\-]+(?::\d+)?/[A-Za-z0-9_\-./?=&#]*)["'`]"""
    )

    private val queryCredLeakRegex = Regex(
        """(?i)[?&](password|passwd|pwd|api_key|apikey|access_token|auth_token|client_secret|secret|token)=([^&\s#]{4,120})"""
    )

    private val ignoredFalsePositiveValues = setOf(
        "password", "username", "undefined", "null", "true", "false",
        "required", "optional", "enter password", "your_password", "your_api_key"
    )

    fun maskValue(raw: String, category: SecretFindingCategory): String {
        val clean = raw.trim()
        if (category == SecretFindingCategory.API_ENDPOINT) return clean.take(110)
        if (clean.length <= 8) return clean.take(2) + "••••"
        if (clean.contains("=") || clean.contains(":")) {
            val sepIdx = clean.indexOfFirst { it == '=' || it == ':' }
            if (sepIdx in 1 until clean.length - 4) {
                val keyPart = clean.substring(0, sepIdx + 1)
                val valPart = clean.substring(sepIdx + 1).trim().trim('"', '\'')
                val maskedVal = if (valPart.length <= 6) {
                    valPart.take(1) + "••••"
                } else {
                    "${valPart.take(3)}••••${valPart.takeLast(2)}"
                }
                return "$keyPart \"$maskedVal\""
            }
        }
        return "${clean.take(5)}••••${clean.takeLast(3)}"
    }

    private fun buildDedupKey(category: SecretFindingCategory, detector: String, matched: String, originHost: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${category.name}|$detector|${matched.trim()}|$originHost".toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }

    private fun hostOf(url: String): String {
        return runCatching { java.net.URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
            .ifBlank { url.take(40) }
    }

    /**
     * Automatically scans recon endpoints, loaded inline/external scripts, and HTML comments
     * whenever a page loads while browsing.
     */
    fun scanPageArtifacts(
        pageUrl: String,
        recon: JsReconInventory,
        scripts: List<SourceScriptEntry>,
        htmlComments: List<String> = emptyList()
    ): List<AutoLoggedSecretEntry> {
        if (pageUrl.isBlank() || pageUrl.startsWith("about:")) return emptyList()
        val originHost = hostOf(pageUrl)
        val out = LinkedHashMap<String, AutoLoggedSecretEntry>()

        fun record(
            category: SecretFindingCategory,
            severity: FindingSeverity,
            detector: String,
            matched: String,
            sourceLoc: String,
            context: String,
            remediation: String
        ) {
            val trimmed = matched.trim()
            if (trimmed.isBlank()) return
            val key = buildDedupKey(category, detector, trimmed, originHost)
            if (!out.containsKey(key)) {
                out[key] = AutoLoggedSecretEntry(
                    dedupKey = key,
                    category = category,
                    severity = severity,
                    detectorName = detector,
                    matchedValue = trimmed.take(180),
                    maskedPreview = maskValue(trimmed, category),
                    sourceLocation = sourceLoc.take(120),
                    pageOriginUrl = pageUrl,
                    contextSnippet = context.replace(Regex("""\s+"""), " ").trim().take(160),
                    remediation = remediation
                )
            }
        }

        // 1. Log discovered REST, GraphQL, Well-Known & Admin API endpoints
        recon.apiEndpoints.take(40).forEach { ep ->
            val isPrivileged = ep.contains("admin", true) || ep.contains("internal", true) ||
                ep.contains("graphql", true) || ep.contains("actuator", true) || ep.contains("swagger", true)
            record(
                category = SecretFindingCategory.API_ENDPOINT,
                severity = if (isPrivileged) FindingSeverity.MEDIUM else FindingSeverity.INFO,
                detector = if (isPrivileged) "Privileged / Schema API Endpoint" else "Discovered REST API Route",
                matched = ep,
                sourceLoc = pageUrl,
                context = "Extracted from page DOM / JS bundle inventory",
                remediation = "Ensure server-side authentication, RBAC, and rate limiting cover all discovered routes."
            )
        }
        recon.graphqlOperations.take(20).forEach { op ->
            record(
                category = SecretFindingCategory.API_ENDPOINT,
                severity = FindingSeverity.LOW,
                detector = "GraphQL Operation Signature",
                matched = op,
                sourceLoc = pageUrl,
                context = "GraphQL query/mutation discovered in client script",
                remediation = "Disable unauthenticated GraphQL introspection in production and enforce field-level auth."
            )
        }
        recon.wellKnownPaths.take(15).forEach { wk ->
            record(
                category = SecretFindingCategory.API_ENDPOINT,
                severity = FindingSeverity.INFO,
                detector = "Well-Known Discovery Endpoint",
                matched = wk,
                sourceLoc = pageUrl,
                context = "Referenced /.well-known/ metadata route",
                remediation = "Verify /.well-known/ manifests expose only intended public OIDC/asset metadata."
            )
        }

        // 2. Scan all inline & external JS bundles
        scripts.forEach { script ->
            val code = script.rawCode
            if (code.isBlank()) return@forEach
            val srcLabel = script.url.ifBlank { "$pageUrl (inline-script)" }

            endpointExtractRegex.findAll(code).take(35).forEach { m ->
                val ep = m.groupValues.getOrNull(1).orEmpty()
                if (ep.length >= 4) {
                    record(
                        category = SecretFindingCategory.API_ENDPOINT,
                        severity = if (ep.contains("admin", true) || ep.contains("internal", true)) FindingSeverity.MEDIUM else FindingSeverity.INFO,
                        detector = if (ep.startsWith("ws", true)) "WebSocket Endpoint" else "JS Bundle API Endpoint",
                        matched = ep,
                        sourceLoc = srcLabel,
                        context = snippetAround(code, m.range.first, m.range.last),
                        remediation = "Verify endpoint authorization and avoid exposing undocumented internal routes."
                    )
                }
            }

            scanTextWithDetectors(code, srcLabel) { rule, rawMatch, ctx ->
                record(
                    category = rule.category,
                    severity = rule.severity,
                    detector = rule.name,
                    matched = rawMatch,
                    sourceLoc = srcLabel,
                    context = ctx,
                    remediation = rule.remediation
                )
            }
        }

        // 3. Scan HTML comments for leaked staging notes, endpoints, or credentials
        htmlComments.forEachIndexed { idx, comment ->
            if (comment.isBlank()) return@forEachIndexed
            val loc = "$pageUrl (HTML comment #${idx + 1})"
            endpointExtractRegex.findAll(comment).take(10).forEach { m ->
                val ep = m.groupValues.getOrNull(1).orEmpty()
                if (ep.isNotBlank()) {
                    record(
                        category = SecretFindingCategory.API_ENDPOINT,
                        severity = FindingSeverity.LOW,
                        detector = "Endpoint in HTML Comment",
                        matched = ep,
                        sourceLoc = loc,
                        context = comment.take(140),
                        remediation = "Strip developer HTML comments from production build templates."
                    )
                }
            }
            scanTextWithDetectors(comment, loc) { rule, rawMatch, ctx ->
                record(
                    category = rule.category,
                    severity = rule.severity,
                    detector = "${rule.name} (HTML Comment)",
                    matched = rawMatch,
                    sourceLoc = loc,
                    context = ctx,
                    remediation = rule.remediation
                )
            }
        }

        return out.values.toList()
    }

    /**
     * Passively inspects live HTTP/HTTPS network entries while browsing to automatically log
     * API endpoints, GraphQL routes, URL query-string credential leaks, and exposed auth headers.
     */
    fun scanNetworkEntry(
        entry: NetworkLogEntry,
        activePageUrl: String
    ): List<AutoLoggedSecretEntry> {
        val url = entry.url.trim()
        if (url.isBlank() || url.startsWith("about:") || url.contains("/chamera/media")) return emptyList()
        val originHost = hostOf(activePageUrl.ifBlank { url })
        val out = LinkedHashMap<String, AutoLoggedSecretEntry>()

        fun add(
            category: SecretFindingCategory,
            severity: FindingSeverity,
            detector: String,
            matched: String,
            context: String,
            remediation: String
        ) {
            val key = buildDedupKey(category, detector, matched, originHost)
            out[key] = AutoLoggedSecretEntry(
                dedupKey = key,
                category = category,
                severity = severity,
                detectorName = detector,
                matchedValue = matched.take(180),
                maskedPreview = maskValue(matched, category),
                sourceLocation = "${entry.method} ${url.take(100)}",
                pageOriginUrl = activePageUrl.ifBlank { url },
                contextSnippet = context.take(160),
                remediation = remediation
            )
        }

        // 1. Live API / GraphQL traffic endpoint auto-discovery
        val lowerUrl = url.lowercase()
        val isApiTraffic = entry.isGraphQl ||
            entry.mimeType.contains("json", ignoreCase = true) ||
            Regex("""/(?:api|v1|v2|v3|graphql|oauth|auth|rest|rpc|internal|admin)(?:/|\?|$)""").containsMatchIn(lowerUrl)
        if (isApiTraffic) {
            val cleanEndpoint = url.substringBefore("?")
            add(
                category = SecretFindingCategory.API_ENDPOINT,
                severity = if (entry.isGraphQl) FindingSeverity.LOW else FindingSeverity.INFO,
                detector = if (entry.isGraphQl) "Live GraphQL Endpoint" else "Live XHR/API Endpoint (${entry.method})",
                matched = "${entry.method} $cleanEndpoint",
                context = "HTTP ${entry.statusCode} • ${entry.mimeType.ifBlank { entry.resourceType }}" +
                    if (entry.graphQlOperation.isNotBlank()) " • op=${entry.graphQlOperation}" else "",
                remediation = "Audit endpoint authentication, object-level authorization (BOLA/IDOR), and rate limits."
            )
        }

        // 2. Query-string secret / password / token leak
        queryCredLeakRegex.findAll(url).forEach { m ->
            val paramName = m.groupValues[1]
            val paramVal = m.groupValues[2]
            if (paramVal.lowercase() !in ignoredFalsePositiveValues) {
                val isPass = paramName.contains("pass", true) || paramName.equals("pwd", true)
                add(
                    category = if (isPass) SecretFindingCategory.EXPOSED_CREDENTIAL else SecretFindingCategory.API_KEY_TOKEN,
                    severity = FindingSeverity.HIGH,
                    detector = "Sensitive '${paramName}' Leaked in URL Query",
                    matched = "$paramName=$paramVal",
                    context = "Sent in URL query string (${entry.method} ${url.substringBefore("?")}) — logged by proxies, browser history & Referer headers",
                    remediation = "Never transmit passwords, API keys, or bearer tokens in URL query parameters; move to POST body or Authorization headers over HTTPS."
                )
            }
        }

        // 3. Basic Auth or Bearer token sent over cleartext HTTP (non-loopback)
        val authHeader = entry.requestHeaders.entries
            .firstOrNull { it.key.equals("authorization", ignoreCase = true) }?.value.orEmpty()
        val isCleartextExternal = lowerUrl.startsWith("http://") &&
            !lowerUrl.startsWith("http://127.0.0.1") && !lowerUrl.startsWith("http://localhost")
        if (authHeader.isNotBlank() && isCleartextExternal) {
            add(
                category = SecretFindingCategory.EXPOSED_CREDENTIAL,
                severity = FindingSeverity.CRITICAL,
                detector = "Authorization Header Sent Over Cleartext HTTP",
                matched = "Authorization: $authHeader",
                context = "Credentials transmitted unencrypted to $url",
                remediation = "Block HTTP transport immediately; rotate exposed credentials/tokens and enforce HTTPS + HSTS."
            )
        }

        // 4. Inspect request body for hardcoded secret patterns if non-empty
        if (entry.requestBody.isNotBlank()) {
            scanTextWithDetectors(entry.requestBody, "${entry.method} $url") { rule, rawMatch, ctx ->
                add(
                    category = rule.category,
                    severity = rule.severity,
                    detector = "${rule.name} (Network Payload)",
                    matched = rawMatch,
                    context = ctx,
                    remediation = rule.remediation
                )
            }
        }

        return out.values.toList()
    }

    private fun scanTextWithDetectors(
        text: String,
        sourceLoc: String,
        onMatch: (DetectorRule, String, String) -> Unit
    ) {
        scriptAndMarkupRules.forEach { rule ->
            rule.regex.findAll(text).take(12).forEach { match ->
                val extracted = if (rule.valueGroup in 1 until match.groupValues.size) {
                    match.groupValues[rule.valueGroup]
                } else {
                    match.value
                }
                val candidateValue = if (match.groupValues.size > 1) match.groupValues[1].trim() else extracted.trim()
                if (!isLikelyFalsePositive(candidateValue)) {
                    val ctx = snippetAround(text, match.range.first, match.range.last)
                    onMatch(rule, match.value.trim(), "$ctx  [$sourceLoc]")
                }
            }
        }
    }

    private fun isLikelyFalsePositive(candidate: String): Boolean {
        val clean = candidate.trim().trim('"', '\'')
        if (clean.length < 3) return true
        val lower = clean.lowercase()
        if (lower in ignoredFalsePositiveValues) return true
        if (lower.startsWith("http://www.w3.org") || lower.startsWith("data:image/")) return true
        if (clean.all { it == 'x' || it == 'X' || it == '*' || it == '0' }) return true
        return false
    }

    private fun snippetAround(source: String, start: Int, end: Int): String {
        val from = (start - 28).coerceAtLeast(0)
        val to = (end + 36).coerceAtMost(source.length)
        return source.substring(from, to)
    }

    fun exportFindingsJson(entries: List<AutoLoggedSecretEntry>): String {
        val root = JSONObject()
        root.put("tool", "Mirakest Secret & Endpoint Finder")
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        root.put("totalCount", entries.size)
        val arr = JSONArray()
        entries.forEach { item ->
            arr.put(
                JSONObject()
                    .put("category", item.category.name)
                    .put("severity", item.severity.name)
                    .put("detector", item.detectorName)
                    .put("matchedPreview", item.maskedPreview)
                    .put("matchedValue", item.matchedValue)
                    .put("sourceLocation", item.sourceLocation)
                    .put("pageOriginUrl", item.pageOriginUrl)
                    .put("remediation", item.remediation)
                    .put("discoveredAt", item.discoveredAt)
            )
        }
        root.put("findings", arr)
        return root.toString(2)
    }
}
