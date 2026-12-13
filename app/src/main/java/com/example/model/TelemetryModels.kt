package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class NetworkLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val requestId: String = "",
    val tabId: String = "",
    val method: String,
    val url: String,
    val statusCode: Int = 0,
    val resourceType: String = "xhr",
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val requestHeaders: Map<String, String> = emptyMap(),
    val responseHeaders: Map<String, String> = emptyMap(),
    val requestBody: String = "",
    val isGraphQl: Boolean = false,
    val graphQlOperation: String = "",
    val graphQlVariables: String = "",
    val wasIntercepted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toCurlCommand(): String {
        val sb = StringBuilder("curl -i -X $method")
        requestHeaders.forEach { (k, v) ->
            val safeV = v.replace("'", "'\\''")
            sb.append(" \\\n  -H '$k: $safeV'")
        }
        if (requestBody.isNotBlank()) {
            val safeBody = requestBody.replace("'", "'\\''")
            sb.append(" \\\n  --data-raw '$safeBody'")
        }
        sb.append(" \\\n  '${url.replace("'", "%27")}'")
        return sb.toString()
    }

    fun toFetchSnippet(): String {
        val headersJson = JSONObject(requestHeaders).toString(2)
        val bodyPart = if (requestBody.isNotBlank() && method !in listOf("GET", "HEAD")) {
            ",\n  body: ${JSONObject.quote(requestBody)}"
        } else ""
        return """
            fetch(${JSONObject.quote(url)}, {
              method: ${JSONObject.quote(method)},
              headers: $headersJson$bodyPart
            }).then(r => r.text()).then(console.log);
        """.trimIndent()
    }

    companion object {
        fun exportHarJson(entries: List<NetworkLogEntry>): String {
            val root = JSONObject()
            val log = JSONObject()
            log.put("version", "1.2")
            log.put("creator", JSONObject().put("name", "Mirakest Browser").put("version", "1.0"))
            val harEntries = JSONArray()
            entries.forEach { item ->
                val obj = JSONObject()
                obj.put("startedDateTime", java.time.Instant.ofEpochMilli(item.timestamp).toString())
                obj.put("time", item.durationMs)
                val reqHeaders = JSONArray()
                item.requestHeaders.forEach { (k, v) ->
                    reqHeaders.put(JSONObject().put("name", k).put("value", v))
                }
                val respHeaders = JSONArray()
                item.responseHeaders.forEach { (k, v) ->
                    respHeaders.put(JSONObject().put("name", k).put("value", v))
                }
                obj.put(
                    "request",
                    JSONObject()
                        .put("method", item.method)
                        .put("url", item.url)
                        .put("headers", reqHeaders)
                        .put("bodySize", item.requestBody.length)
                )
                obj.put(
                    "response",
                    JSONObject()
                        .put("status", item.statusCode)
                        .put("headers", respHeaders)
                        .put("content", JSONObject().put("mimeType", item.mimeType))
                )
                harEntries.put(obj)
            }
            log.put("entries", harEntries)
            root.put("log", log)
            return root.toString(2)
        }
    }
}

data class InterceptedRequestItem(
    val requestId: String,
    val method: String,
    val url: String,
    val resourceType: String,
    val headers: Map<String, String>,
    val bodyPreview: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class ConsoleLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val level: String, // "LOG", "INFO", "WARN", "ERROR", "REPL"
    val message: String,
    val source: String = "page",
    val timestamp: Long = System.currentTimeMillis()
)

data class DomElementSummary(
    val selector: String = "body",
    val tagName: String = "BODY",
    val elementId: String = "",
    val classNames: String = "",
    val dimensions: String = "0 x 0",
    val boxModelSummary: String = "margin: 0 | padding: 0",
    val attributes: Map<String, String> = emptyMap(),
    val computedStyles: Map<String, String> = emptyMap(),
    val innerHtmlPreview: String = "",
    val childCount: Int = 0
)

data class StorageSnapshot(
    val origin: String = "",
    val cookies: Map<String, String> = emptyMap(),
    val localStorage: Map<String, String> = emptyMap(),
    val sessionStorage: Map<String, String> = emptyMap(),
    val indexedDbDatabases: List<String> = emptyList(),
    val cacheKeys: List<String> = emptyList(),
    val serviceWorkers: List<String> = emptyList()
)

data class WsFrameEntry(
    val id: String = UUID.randomUUID().toString(),
    val protocol: String, // "WS_SEND", "WS_RECV", "SSE", "GRAPHQL"
    val endpoint: String,
    val payload: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PostMessageEntry(
    val id: String = UUID.randomUUID().toString(),
    val eventType: String, // "POST_MESSAGE" or "DOM_MUTATION"
    val origin: String,
    val targetUrl: String,
    val payloadPreview: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SourceScriptEntry(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val rawCode: String,
    val sourceMapUrl: String = "",
    val isInline: Boolean = false
)

data class FingerprinterTripwireEvent(
    val id: String = UUID.randomUUID().toString(),
    val category: String, // "CANVAS", "WEBGL", "AUDIO", "WEBRTC", "SENSOR", "FONT"
    val apiMethod: String,
    val callerOrigin: String,
    val mitigationApplied: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class FindingSeverity(val badge: String) {
    CRITICAL("CRIT"),
    HIGH("HIGH"),
    MEDIUM("MED"),
    LOW("LOW"),
    INFO("INFO")
}

enum class VulnerabilityTier(val label: String) {
    COMMON("Common"),
    UNCOMMON("Uncommon"),
    RARE("Rare"),
    EXTREMELY_DANGEROUS("Extremely Dangerous")
}

enum class ScannerEngineType(val label: String) {
    DAST("DAST"),
    NETWORK_TLS("Network/TLS"),
    CSPM_DNS("CSPM/DNS"),
    SCA_SECRETS("SCA/Secrets"),
    CLIENT_RUNTIME("Client Runtime"),
    OAST("OAST")
}

enum class VerificationStatus(val label: String) {
    CONFIRMED("Verified"),
    PROBABLE("Probable"),
    SUPPRESSED_FP("Filtered FP")
}

enum class ThreatVectorTag(val label: String) {
    GENERAL("Web/Infra"),
    PHISHING("Phishing"),
    KEYLOGGER("Keylogger"),
    AITM_MITM("AiTM/MitM"),
    MAGECART("Magecart")
}

data class SecurityFinding(
    val id: String = UUID.randomUUID().toString(),
    val severity: FindingSeverity,
    val category: String,
    val title: String,
    val detail: String,
    val remediation: String,
    val tier: VulnerabilityTier = VulnerabilityTier.COMMON,
    val engine: ScannerEngineType = ScannerEngineType.DAST,
    val verification: VerificationStatus = VerificationStatus.CONFIRMED,
    val confidenceScore: Int = 90,
    val threatTag: ThreatVectorTag = ThreatVectorTag.GENERAL,
    val evidence: String = "",
    val fpFilterReason: String = ""
)

data class SecurityAuditReport(
    val url: String = "",
    val grade: String = "A",
    val numericScore: Int = 92,
    val findings: List<SecurityFinding> = emptyList(),
    val suppressedFalsePositives: List<SecurityFinding> = emptyList(),
    val auditedHeadersCount: Int = 0,
    val activeScanCompleted: Boolean = false,
    val activeScanSummary: String = "",
    val tlsSummary: String = "",
    val dnsEmailSummary: String = "",
    val coverageNotes: List<String> = emptyList()
)

data class ClientRuntimeThreatEvent(
    val id: String = UUID.randomUUID().toString(),
    val threatTag: ThreatVectorTag,
    val tier: VulnerabilityTier,
    val severity: FindingSeverity,
    val title: String,
    val detail: String,
    val evidence: String,
    val pageUrl: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class DomSinkAlert(
    val id: String = UUID.randomUUID().toString(),
    val sinkName: String,
    val matchedSource: String,
    val taintedToken: String,
    val valueSnippet: String,
    val pageUrl: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class JsReconInventory(
    val pageUrl: String = "",
    val apiEndpoints: List<String> = emptyList(),
    val graphqlOperations: List<String> = emptyList(),
    val wellKnownPaths: List<String> = emptyList(),
    val externalOrigins: List<String> = emptyList(),
    val formActions: List<String> = emptyList()
)

data class RepeaterResponseSnapshot(
    val statusCode: Int,
    val statusMessage: String,
    val durationMs: Long,
    val headers: Map<String, String>,
    val body: String
)

data class ResponseDiffSummary(
    val statusChanged: Boolean,
    val baselineStatus: Int,
    val currentStatus: Int,
    val byteDelta: Int,
    val latencyDeltaMs: Long,
    val unifiedDiffLines: List<String>
)

data class RepeaterSessionTab(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Req #1",
    val method: String = "GET",
    val url: String = "https://httpbin.org/get?probe=alpha",
    val headersText: String = "Accept: application/json\nUser-Agent: ChameleonAuditor/1.0",
    val bodyText: String = "",
    val isSending: Boolean = false,
    val baselineResponse: RepeaterResponseSnapshot? = null,
    val latestResponse: RepeaterResponseSnapshot? = null,
    val diffSummary: ResponseDiffSummary? = null,
    val errorMessage: String? = null
)
