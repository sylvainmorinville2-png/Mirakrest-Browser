package com.example.security

import com.example.model.ContainerProfile
import com.example.model.ProxyProtocol
import com.example.model.RepeaterResponseSnapshot
import com.example.model.ResponseDiffSummary
import com.example.model.ScopeRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class BoundaryProbeCase(
    val label: String,
    val paramValue: String,
    val statusCode: Int,
    val responseLength: Int,
    val durationMs: Long,
    val reflectedCanary: Boolean
)

object HttpRepeaterEngine {

    private val baseClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    fun isUrlInAuthorizedScope(url: String, rules: List<ScopeRuleEntity>): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return rules.any { rule ->
            if (!rule.enabled) return@any false
            val pat = rule.hostPattern.trim().lowercase()
            when {
                pat.startsWith("*.") -> {
                    val suffix = pat.removePrefix("*.")
                    host == suffix || host.endsWith(".$suffix")
                }
                else -> host == pat || host.endsWith(".$pat")
            }
        }
    }

    fun parseHeadersBlock(raw: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                if (key.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    suspend fun executeRequest(
        method: String,
        url: String,
        headersBlock: String,
        bodyText: String,
        profile: ContainerProfile? = null
    ): Result<RepeaterResponseSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val client = buildClientForProfile(profile)
            val headers = parseHeadersBlock(headersBlock)
            val upperMethod = method.trim().uppercase()
            val reqBuilder = Request.Builder().url(url.trim())

            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) } && profile != null) {
                reqBuilder.header("User-Agent", profile.effectiveUserAgent)
            }

            val contentType = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
                ?: "application/json; charset=utf-8"

            val body = when {
                upperMethod in listOf("GET", "HEAD") -> null
                else -> bodyText.toRequestBody(contentType.toMediaTypeOrNull())
            }
            reqBuilder.method(upperMethod, body)

            val startNs = System.nanoTime()
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                val respHeaders = linkedMapOf<String, String>()
                resp.headers.names().forEach { name ->
                    respHeaders[name] = resp.headers.values(name).joinToString("; ")
                }
                val respBody = resp.body?.string()?.take(65_536) ?: ""
                RepeaterResponseSnapshot(
                    statusCode = resp.code,
                    statusMessage = resp.message,
                    durationMs = elapsedMs,
                    headers = respHeaders,
                    body = respBody
                )
            }
        }
    }

    /**
     * Runs benign QA boundary & canary reflection checks ONLY against authorized in-scope domains.
     */
    suspend fun runAuthorizedBoundaryProbes(
        baseUrl: String,
        paramName: String,
        rules: List<ScopeRuleEntity>
    ): Result<List<BoundaryProbeCase>> = withContext(Dispatchers.IO) {
        if (!isUrlInAuthorizedScope(baseUrl, rules)) {
            return@withContext Result.failure(
                IllegalStateException("Target host is outside your Authorized Scope Allowlist. Add it in Scope settings first.")
            )
        }
        val canary = "CHAMELEON_QA_CANARY_901"
        val benignVariations = listOf(
            "Baseline Alphanumeric" to "chameleon_ok_1",
            "Empty Value" to "",
            "Numeric Zero Boundary" to "0",
            "Negative Integer Boundary" to "-1",
            "Max Int32 Boundary" to "2147483647",
            "Canary Reflection Check" to canary,
            "Unicode UTF-8 Normalization" to "qa_test_Ω_✓"
        )
        runCatching {
            val cleanBase = baseUrl.substringBefore("?")
            benignVariations.map { (label, value) ->
                val encodedVal = java.net.URLEncoder.encode(value, "UTF-8")
                val encodedKey = java.net.URLEncoder.encode(paramName.ifBlank { "probe" }, "UTF-8")
                val target = "$cleanBase?$encodedKey=$encodedVal"
                val snap = executeRequest("GET", target, "Accept: */*", "").getOrThrow()
                BoundaryProbeCase(
                    label = label,
                    paramValue = value,
                    statusCode = snap.statusCode,
                    responseLength = snap.body.length,
                    durationMs = snap.durationMs,
                    reflectedCanary = value == canary && snap.body.contains(canary)
                )
            }
        }
    }

    fun computeDiff(
        baseline: RepeaterResponseSnapshot,
        current: RepeaterResponseSnapshot
    ): ResponseDiffSummary {
        val baseLines = formatSnapshotLines(baseline)
        val currLines = formatSnapshotLines(current)
        val diffLines = mutableListOf<String>()

        val maxLines = maxOf(baseLines.size, currLines.size).coerceAtMost(120)
        for (i in 0 until maxLines) {
            val b = baseLines.getOrNull(i)
            val c = currLines.getOrNull(i)
            when {
                b == c && b != null -> diffLines.add("  $b")
                b != null && c == null -> diffLines.add("- $b")
                b == null && c != null -> diffLines.add("+ $c")
                b != c -> {
                    diffLines.add("- $b")
                    diffLines.add("+ $c")
                }
            }
        }
        if (abs(baseLines.size - currLines.size) > 0 && maxLines == 120) {
            diffLines.add("... (diff truncated at 120 lines)")
        }

        return ResponseDiffSummary(
            statusChanged = baseline.statusCode != current.statusCode,
            baselineStatus = baseline.statusCode,
            currentStatus = current.statusCode,
            byteDelta = current.body.length - baseline.body.length,
            latencyDeltaMs = current.durationMs - baseline.durationMs,
            unifiedDiffLines = diffLines
        )
    }

    private fun formatSnapshotLines(snap: RepeaterResponseSnapshot): List<String> {
        val headerLines = snap.headers.entries.sortedBy { it.key.lowercase() }
            .map { "${it.key}: ${it.value}" }
        return listOf("HTTP ${snap.statusCode} ${snap.statusMessage}") +
            headerLines +
            listOf("") +
            snap.body.lines()
    }

    private fun buildClientForProfile(profile: ContainerProfile?): OkHttpClient {
        if (profile == null || profile.proxyProtocol == ProxyProtocol.NONE || profile.proxyHost.isBlank()) {
            return baseClient
        }
        val proxyType = when (profile.proxyProtocol) {
            ProxyProtocol.SOCKS5 -> Proxy.Type.SOCKS
            ProxyProtocol.HTTP -> Proxy.Type.HTTP
            ProxyProtocol.NONE -> return baseClient
        }
        val proxy = Proxy(proxyType, InetSocketAddress.createUnresolved(profile.proxyHost.trim(), profile.proxyPort))
        val builder = baseClient.newBuilder().proxy(proxy)
        if (profile.proxyProtocol == ProxyProtocol.HTTP &&
            profile.proxyUsername.isNotBlank() &&
            profile.proxyPassword.isNotBlank()
        ) {
            val cred = okhttp3.Credentials.basic(profile.proxyUsername, profile.proxyPassword)
            builder.proxyAuthenticator { _, response ->
                if (response.request.header("Proxy-Authorization") != null) null
                else response.request.newBuilder().header("Proxy-Authorization", cred).build()
            }
        }
        return builder.build()
    }
}
