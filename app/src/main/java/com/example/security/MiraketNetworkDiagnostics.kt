package com.example.security

import com.example.model.ContainerProfile
import com.example.model.DnsProbeResult
import com.example.model.DnsResolverPreset
import com.example.model.ProxyProtocol
import com.example.model.WebRtcLeakAnalyzer
import com.example.model.WebRtcLeakTestReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL

/**
 * Real network diagnostics for the standalone Miraket Network submenu:
 * - Real DNS-over-HTTPS (DoH JSON / RFC 8484) and TCP-53 latency & resolution testing
 * - Real Android interface inspection + live exit IP + ICE candidate WebRTC Leak Testing
 */
object MiraketNetworkDiagnostics {

    suspend fun probeDnsResolver(
        resolver: DnsResolverPreset,
        dohEnabled: Boolean,
        customNextDnsId: String = ""
    ): DnsProbeResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val effectiveDoh = resolver.effectiveDohUrl(customNextDnsId)

        if (dohEnabled && effectiveDoh.isNotBlank()) {
            // Perform a real DNS-over-HTTPS query (RFC 8484 JSON or GET dns-query)
            val result = runCatching {
                val queryUrl = if (effectiveDoh.contains("?")) {
                    "$effectiveDoh&name=example.com&type=A"
                } else {
                    "$effectiveDoh?name=example.com&type=A"
                }
                val conn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Accept", "application/dns-json")
                    setRequestProperty("User-Agent", "MirakestNetwork/1.0")
                }
                val code = conn.responseCode
                val body = runCatching {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                conn.disconnect()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

                if (code in 200..299) {
                    val sampleIp = runCatching {
                        val json = JSONObject(body)
                        val answers = json.optJSONArray("Answer")
                        if (answers != null && answers.length() > 0) {
                            answers.optJSONObject(0)?.optString("data").orEmpty()
                        } else {
                            ""
                        }
                    }.getOrDefault("")
                    DnsProbeResult(
                        resolverId = resolver.id,
                        resolverName = resolver.name,
                        usedDoh = true,
                        endpointTested = effectiveDoh,
                        reachable = true,
                        latencyMs = elapsed,
                        resolvedSample = sampleIp.ifBlank { "HTTPS 200 OK" },
                        summary = "Encrypted DoH verified in ${elapsed}ms" +
                            if (sampleIp.isNotBlank()) " (example.com -> $sampleIp)" else ""
                    )
                } else if (code == 400 || code == 415) {
                    // RFC 8484 wire-format-only endpoint responded over TLS
                    DnsProbeResult(
                        resolverId = resolver.id,
                        resolverName = resolver.name,
                        usedDoh = true,
                        endpointTested = effectiveDoh,
                        reachable = true,
                        latencyMs = elapsed,
                        resolvedSample = "RFC 8484 Wire-Format DoH Ready",
                        summary = "Encrypted DoH TLS endpoint reachable in ${elapsed}ms (binary DNS wire-format)"
                    )
                } else {
                    DnsProbeResult(
                        resolverId = resolver.id,
                        resolverName = resolver.name,
                        usedDoh = true,
                        endpointTested = effectiveDoh,
                        reachable = false,
                        latencyMs = elapsed,
                        resolvedSample = "HTTP $code",
                        summary = "DoH endpoint returned HTTP $code after ${elapsed}ms"
                    )
                }
            }
            if (result.isSuccess) return@withContext result.getOrThrow()
        }

        // Classic DNS port 53 TCP reachability probe for UDP/TCP-only resolvers or when DoH is toggled off
        val targetIp = resolver.ipv4Primary
        val elapsedResult = runCatching {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(targetIp, 53), 4500)
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            DnsProbeResult(
                resolverId = resolver.id,
                resolverName = resolver.name,
                usedDoh = false,
                endpointTested = "$targetIp:53",
                reachable = true,
                latencyMs = elapsed,
                resolvedSample = "TCP/53 Reachable",
                summary = if (dohEnabled && !resolver.supportsDoh) {
                    "Resolver reachable at $targetIp:53 in ${elapsed}ms (note: no public DoH URI; consider a DoH-capable resolver)"
                } else {
                    "Classic DNS reachable at $targetIp:53 in ${elapsed}ms"
                }
            )
        }
        elapsedResult.getOrElse { err ->
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            DnsProbeResult(
                resolverId = resolver.id,
                resolverName = resolver.name,
                usedDoh = dohEnabled && effectiveDoh.isNotBlank(),
                endpointTested = effectiveDoh.ifBlank { "$targetIp:53" },
                reachable = false,
                latencyMs = elapsed,
                resolvedSample = "Unreachable",
                summary = "Probe failed (${err.message ?: "timeout"}) after ${elapsed}ms"
            )
        }
    }

    fun collectLocalInterfaceIps(): List<String> {
        val found = mutableListOf<String>()
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        addr.hostAddress?.let { found.add(it) }
                    }
                }
            }
        }
        return found.distinct()
    }

    suspend fun runNativeWebRtcLeakAudit(
        profile: ContainerProfile,
        rawIceCandidates: List<String> = emptyList(),
        blockedByPolicy: Boolean = false
    ): WebRtcLeakTestReport = withContext(Dispatchers.IO) {
        val localIps = collectLocalInterfaceIps()
        val proxyActive = profile.proxyProtocol != ProxyProtocol.NONE && profile.proxyHost.isNotBlank()
        val exitIp = runCatching {
            if (proxyActive) {
                ProxMintApiClient.testDirectGatewayConnection(profile).getOrNull()?.exitIp.orEmpty()
            } else {
                val conn = (URL("https://api.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                JSONObject(text).optString("ip", "")
            }
        }.getOrDefault(profile.lastProxyExitIp)

        WebRtcLeakAnalyzer.evaluate(
            policy = profile.webrtcPolicy,
            proxyActive = proxyActive,
            exitIpObserved = exitIp,
            localInterfaceIps = localIps,
            rawIceCandidates = rawIceCandidates,
            blockedByPolicy = blockedByPolicy
        )
    }
}
