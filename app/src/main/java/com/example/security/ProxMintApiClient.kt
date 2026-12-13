package com.example.security

import com.example.BuildConfig
import com.example.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Customer REST API and residential gateway verification client for ProxMint
 * (`https://proxmint.com/api/v1` and `gw.proxmint.com:823/824/10000-20000`).
 *
 * Uses `BuildConfig.PROXMINT_API_KEY` injected securely from the AI Studio Secrets panel.
 */
object ProxMintApiClient {

    private const val PLACEHOLDER_KEY = "MY_PROXMINT_API_KEY"
    private val socksAuthLock = Any()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val directClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    fun configuredApiKey(): String = BuildConfig.PROXMINT_API_KEY.trim()

    fun isApiKeyConfigured(overrideKey: String? = null): Boolean {
        val candidate = (overrideKey ?: configuredApiKey()).trim()
        return candidate.isNotBlank() && candidate != PLACEHOLDER_KEY
    }

    /**
     * `GET https://proxmint.com/api/v1/account`
     * Fetches wallet balance, active residential packs, remaining GB, and gateway credentials.
     */
    suspend fun fetchAccountSnapshot(
        apiKeyOverride: String? = null,
        baseUrl: String = ProxMintGatewayBuilder.API_BASE_URL
    ): Result<ProxMintAccountSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = requireApiKey(apiKeyOverride)
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/account")
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", "MirakestBrowser/1.0")
                .get()
                .build()

            directClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401 || resp.code == 403) {
                    throw IllegalStateException("ProxMint rejected API key (HTTP ${resp.code}). Verify PROXMINT_API_KEY in AI Studio Secrets.")
                }
                if (resp.code == 429) {
                    val retryAfter = resp.header("Retry-After") ?: "60"
                    throw IllegalStateException("ProxMint rate limit reached (HTTP 429). Retry after ${retryAfter}s.")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("ProxMint API error HTTP ${resp.code}: ${body.take(140)}")
                }
                parseAccountSnapshot(body)
            }
        }
    }

    /**
     * `GET https://proxmint.com/api/v1/usage`
     * Fetches historical bandwidth usage and request counts per UTC day.
     */
    suspend fun fetchUsageSummary(
        apiKeyOverride: String? = null,
        baseUrl: String = ProxMintGatewayBuilder.API_BASE_URL
    ): Result<ProxMintUsageSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = requireApiKey(apiKeyOverride)
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/usage")
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", "MirakestBrowser/1.0")
                .get()
                .build()

            directClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("ProxMint usage HTTP ${resp.code}: ${body.take(120)}")
                }
                parseUsageSummary(body)
            }
        }
    }

    /**
     * `POST https://proxmint.com/api/v1/proxies`
     * Programmatically generates ready-to-use ProxMint proxy lines matching targeting & session rules.
     */
    suspend fun generateProxiesViaApi(
        protocol: ProxyProtocol,
        countryCode: String,
        state: String,
        city: String,
        zip: String,
        asn: String,
        sessionMode: ProxMintSessionMode,
        stickyTtlMinutes: Int,
        count: Int = 5,
        apiKeyOverride: String? = null,
        baseUrl: String = ProxMintGatewayBuilder.API_BASE_URL
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = requireApiKey(apiKeyOverride)
            val payload = JSONObject().apply {
                put("protocol", if (protocol == ProxyProtocol.SOCKS5) "socks5" else "http")
                put("session", if (sessionMode == ProxMintSessionMode.ROTATING) "rotating" else "sticky")
                if (sessionMode != ProxMintSessionMode.ROTATING) {
                    put("sticky_minutes", stickyTtlMinutes.coerceIn(1, 120))
                }
                put("count", count.coerceIn(1, 50))
                if (countryCode.isNotBlank()) put("country", countryCode.trim().lowercase(Locale.US))
                if (state.isNotBlank()) put("state", state.trim().lowercase(Locale.US).replace(" ", ""))
                if (city.isNotBlank()) put("city", city.trim().lowercase(Locale.US).replace(" ", ""))
                if (zip.isNotBlank()) put("zip", zip.trim())
                if (asn.isNotBlank()) put("asn", asn.trim().removePrefix("AS").removePrefix("as"))
            }

            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/proxies")
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", "MirakestBrowser/1.0")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            directClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("ProxMint generator HTTP ${resp.code}: ${body.take(120)}")
                }
                parseGeneratedProxyLines(body)
            }
        }
    }

    /**
     * `POST https://proxmint.com/api/v1/check`
     * Runs ProxMint's server-side proxy connectivity check using the Customer API.
     */
    suspend fun runApiConnectivityCheck(
        productId: String = "",
        apiKeyOverride: String? = null,
        baseUrl: String = ProxMintGatewayBuilder.API_BASE_URL
    ): Result<ProxMintCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = requireApiKey(apiKeyOverride)
            val payload = JSONObject().apply {
                if (productId.isNotBlank()) put("product", productId)
            }
            val start = System.currentTimeMillis()
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/check")
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", "MirakestBrowser/1.0")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            directClient.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("ProxMint check HTTP ${resp.code}: ${body.take(120)}")
                }
                val root = mapAdapter.fromJson(body).orEmpty()
                val ip = (root["ip"] ?: root["exit_ip"] ?: root["origin"])?.toString().orEmpty().ifBlank { "verified" }
                val country = (root["country"] ?: root["country_code"])?.toString().orEmpty().ifBlank { "Global" }
                val latency = (root["latency_ms"] as? Number)?.toLong() ?: elapsed
                ProxMintCheckResult(
                    ok = root["ok"] as? Boolean ?: true,
                    exitIp = ip,
                    country = country,
                    latencyMs = latency,
                    summary = "ProxMint Check OK • Exit $ip ($country) • ${latency}ms"
                )
            }
        }
    }

    /**
     * Tests the active profile's live ProxMint gateway (`gw.proxmint.com:823/824/10000..20000`)
     * directly through the proxy against `https://api.ipify.org?format=json` to verify end-to-end
     * residential tunnel connectivity and measure real round-trip latency.
     */
    suspend fun testDirectGatewayConnection(profile: ContainerProfile): Result<ProxMintCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (profile.proxyProtocol == ProxyProtocol.NONE || profile.proxyHost.isBlank()) {
                throw IllegalStateException("Configure ProxMint HTTP or SOCKS5 gateway first.")
            }
            val start = System.currentTimeMillis()
            val body = executeOkHttpProxiedGet("https://api.ipify.org?format=json", profile)
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val root = mapAdapter.fromJson(body).orEmpty()
            val ip = root["ip"]?.toString().orEmpty().ifBlank { body.trim().take(45) }
            ProxMintCheckResult(
                ok = ip.isNotBlank(),
                exitIp = ip,
                country = profile.proxMintCountryCode.uppercase(Locale.US).ifBlank { "Global" },
                latencyMs = elapsed,
                summary = "Gateway Live (${profile.proxyProtocol.label} :${profile.proxyPort}) • Exit $ip • ${elapsed}ms"
            )
        }
    }

    /**
     * Executes an HTTPS/HTTP GET routed through the container's HTTP or SOCKS5 proxy
     * using OkHttp with proper HTTP CONNECT `Proxy-Authorization` and SOCKS5 auth support.
     */
    fun executeOkHttpProxiedGet(urlStr: String, profile: ContainerProfile): String {
        val javaProxy = when {
            profile.proxyProtocol == ProxyProtocol.NONE || profile.proxyHost.isBlank() -> Proxy.NO_PROXY
            profile.proxyProtocol == ProxyProtocol.SOCKS5 -> Proxy(
                Proxy.Type.SOCKS,
                InetSocketAddress(profile.proxyHost.trim(), profile.proxyPort.coerceIn(1, 65535))
            )
            else -> Proxy(
                Proxy.Type.HTTP,
                InetSocketAddress(profile.proxyHost.trim(), profile.proxyPort.coerceIn(1, 65535))
            )
        }

        val needsSocksAuth = profile.proxyProtocol == ProxyProtocol.SOCKS5 && profile.proxyUsername.isNotBlank()

        fun executeCall(): String {
            val builder = directClient.newBuilder()
                .proxy(javaProxy)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)

            if (profile.proxyProtocol == ProxyProtocol.HTTP && profile.proxyUsername.isNotBlank()) {
                val credential = Credentials.basic(profile.proxyUsername, profile.proxyPassword)
                builder.proxyAuthenticator { _, response ->
                    if (response.request.header("Proxy-Authorization") != null) {
                        null
                    } else {
                        response.request.newBuilder()
                            .header("Proxy-Authorization", credential)
                            .build()
                    }
                }
            }

            val req = Request.Builder()
                .url(urlStr)
                .header("User-Agent", profile.effectiveUserAgent)
                .header("Accept-Language", "${profile.localeTag},en;q=0.8")
                .header("Accept", "application/json")
                .get()
                .build()

            builder.build().newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code} via ${profile.proxyHost}:${profile.proxyPort}")
                }
                return text
            }
        }

        return if (needsSocksAuth) {
            synchronized(socksAuthLock) {
                Authenticator.setDefault(object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(profile.proxyUsername, profile.proxyPassword.toCharArray())
                    }
                })
                try {
                    executeCall()
                } finally {
                    Authenticator.setDefault(null)
                }
            }
        } else {
            executeCall()
        }
    }

    internal fun parseAccountSnapshot(rawJson: String): ProxMintAccountSnapshot {
        val root = mapAdapter.fromJson(rawJson).orEmpty()
        val dataObj = (root["data"] as? Map<*, *>) ?: root
        val balance = (dataObj["wallet_balance"]
            ?: dataObj["balance"]
            ?: dataObj["wallet_usd"]
            ?: (dataObj["wallet"] as? Map<*, *>)?.get("balance"))
            ?.let { (it as? Number)?.toDouble() ?: it.toString().toDoubleOrNull() }

        val rawProducts = (dataObj["products"] as? List<*>)
            ?: (dataObj["packs"] as? List<*>)
            ?: (root["products"] as? List<*>)
            ?: emptyList<Any?>()

        val products = rawProducts.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val creds = (m["credentials"] as? Map<*, *>) ?: (m["auth"] as? Map<*, *>) ?: m
            val gw = (m["gateway"] as? Map<*, *>) ?: m
            val remainingBytes = (m["remaining_bytes"] as? Number)?.toDouble()
            val totalBytes = (m["total_bytes"] as? Number)?.toDouble()
            val remainingGb = (m["remaining_gb"] ?: m["left_gb"])?.let { (it as? Number)?.toDouble() ?: it.toString().toDoubleOrNull() }
                ?: remainingBytes?.let { it / (1024.0 * 1024.0 * 1024.0) }
                ?: 0.0
            val totalGb = (m["total_gb"] ?: m["quota_gb"])?.let { (it as? Number)?.toDouble() ?: it.toString().toDoubleOrNull() }
                ?: totalBytes?.let { it / (1024.0 * 1024.0 * 1024.0) }
                ?: remainingGb
            ProxMintProductInfo(
                id = (m["id"] ?: m["slug"] ?: m["type"] ?: "residential_$idx").toString(),
                name = (m["name"] ?: m["title"] ?: m["product"] ?: "Residential Proxies").toString(),
                status = (m["status"] ?: "active").toString().uppercase(Locale.US),
                remainingGb = remainingGb,
                totalGb = totalGb,
                gatewayHost = (gw["host"] ?: gw["gateway_host"] ?: ProxMintGatewayBuilder.GATEWAY_HOST).toString(),
                httpPort = ((gw["http_port"] ?: gw["port_http"] ?: ProxMintGatewayBuilder.HTTP_PORT) as? Number)?.toInt()
                    ?: ProxMintGatewayBuilder.HTTP_PORT,
                socks5Port = ((gw["socks5_port"] ?: gw["port_socks5"] ?: ProxMintGatewayBuilder.SOCKS5_PORT) as? Number)?.toInt()
                    ?: ProxMintGatewayBuilder.SOCKS5_PORT,
                username = (creds["username"] ?: creds["proxy_username"] ?: creds["user"] ?: "").toString(),
                password = (creds["password"] ?: creds["proxy_password"] ?: creds["pass"] ?: "").toString()
            )
        }

        val primary = products.firstOrNull()
        val balText = balance?.let { String.format(Locale.US, "$%.2f wallet", it) } ?: "Account synced"
        val packText = primary?.let {
            String.format(Locale.US, "%s • %.2f / %.2f GB left (%s)", it.name, it.remainingGb, it.totalGb, it.status)
        } ?: "${products.size} active product(s)"

        return ProxMintAccountSnapshot(
            walletBalanceUsd = balance,
            products = products,
            summary = "$balText • $packText"
        )
    }

    internal fun parseUsageSummary(rawJson: String): ProxMintUsageSummary {
        val root = mapAdapter.fromJson(rawJson).orEmpty()
        val rows = (root["usage"] as? List<*>)
            ?: (root["days"] as? List<*>)
            ?: (root["data"] as? List<*>)
            ?: emptyList<Any?>()
        var totalReq = 0L
        var totalBytes = 0L
        rows.forEach { r ->
            val m = r as? Map<*, *> ?: return@forEach
            totalReq += (m["requests"] as? Number)?.toLong() ?: 0L
            totalBytes += (m["bytes"] ?: m["bandwidth_bytes"])?.let { (it as? Number)?.toLong() } ?: 0L
        }
        val mb = totalBytes / (1024.0 * 1024.0)
        return ProxMintUsageSummary(
            totalRequests = totalReq,
            totalBytes = totalBytes,
            summary = String.format(Locale.US, "Usage: %d reqs • %.2f MB across %d day(s)", totalReq, mb, rows.size)
        )
    }

    internal fun parseGeneratedProxyLines(rawJson: String): List<String> {
        val root = mapAdapter.fromJson(rawJson).orEmpty()
        val list = (root["proxies"] as? List<*>)
            ?: (root["lines"] as? List<*>)
            ?: (root["data"] as? List<*>)
            ?: emptyList<Any?>()
        return list.mapNotNull { item ->
            when (item) {
                is String -> item.trim().takeIf { it.isNotBlank() }
                is Map<*, *> -> (item["url"] ?: item["line"] ?: item["proxy"])?.toString()?.trim()?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }

    private fun requireApiKey(overrideKey: String?): String {
        val key = (overrideKey ?: configuredApiKey()).trim()
        if (key.isBlank() || key == PLACEHOLDER_KEY) {
            throw IllegalStateException(
                "PROXMINT_API_KEY not configured. Add your pmk_... key in the AI Studio Secrets panel."
            )
        }
        return key
    }
}
