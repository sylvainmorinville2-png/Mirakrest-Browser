package com.example.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Localhost (127.0.0.1) loopback server providing:
 * 1. /chamera/media -> Zero-copy byte-range streaming of user-picked & chained images/MP4 videos for Chamera
 * 2. /testlab -> Interactive Secure-Context (127.0.0.1) Chamera, Antidetect, DevTools & Security Test Lab
 * 3. /api/graphql & /api/echo -> Local developer test endpoints for GraphQL, WS/SSE, and HTTP Repeater testing
 */
class ChameraLoopbackServer(private val context: Context) {

    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService = Executors.newFixedThreadPool(12)
    @Volatile
    private var running = false

    val authToken: String = UUID.randomUUID().toString().replace("-", "")

    private data class ActiveMediaAsset(
        val uri: Uri,
        val mimeType: String
    )

    private val activeMedia = AtomicReference<ActiveMediaAsset?>(null)
    private val chainedMediaAssets = ConcurrentHashMap<String, ActiveMediaAsset>()

    var port: Int = 0
        private set

    val testLabUrl: String
        get() = "http://127.0.0.1:$port/testlab"

    fun updateMediaAsset(uri: Uri?, mimeType: String) {
        if (uri == null) {
            activeMedia.set(null)
        } else {
            activeMedia.set(ActiveMediaAsset(uri, mimeType.ifBlank { "application/octet-stream" }))
        }
    }

    fun registerChainAsset(itemId: String, uri: Uri, mimeType: String) {
        if (itemId.isBlank()) return
        chainedMediaAssets[itemId] = ActiveMediaAsset(uri, mimeType.ifBlank { "application/octet-stream" })
    }

    fun removeChainAsset(itemId: String) {
        if (itemId.isNotBlank()) {
            chainedMediaAssets.remove(itemId)
        }
    }

    fun clearChainAssets() {
        chainedMediaAssets.clear()
    }

    fun currentMediaLoopbackUrl(): String {
        val ts = System.currentTimeMillis()
        return "http://127.0.0.1:$port/chamera/media?token=$authToken&t=$ts"
    }

    fun chainMediaLoopbackUrl(itemId: String): String {
        val ts = System.currentTimeMillis()
        return "http://127.0.0.1:$port/chamera/media?token=$authToken&id=${Uri.encode(itemId)}&t=$ts"
    }

    @Synchronized
    fun startIfNeeded(): Int {
        if (running && port > 0) return port
        return try {
            if (executor.isShutdown || executor.isTerminated) {
                executor = Executors.newFixedThreadPool(12)
            }
            val ss = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
            serverSocket = ss
            port = ss.localPort
            running = true
            executor.execute { acceptLoop(ss) }
            port
        } catch (e: Exception) {
            Log.e("ChameraServer", "Failed to bind loopback server", e)
            0
        }
    }

    @Synchronized
    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor.shutdownNow() }
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (running && !ss.isClosed) {
            try {
                val client = ss.accept()
                executor.execute { handleClient(client) }
            } catch (_: Exception) {
                if (!running) break
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullPath = parts[1]
            val path = fullPath.substringBefore("?")
            val query = fullPath.substringAfter("?", "")

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 65_536) ?: 0
            val bodyChars = CharArray(contentLength)
            var readTotal = 0
            while (readTotal < contentLength) {
                val n = reader.read(bodyChars, readTotal, contentLength - readTotal)
                if (n <= 0) break
                readTotal += n
            }
            val reqBody = String(bodyChars, 0, readTotal)

            val out = BufferedOutputStream(sock.getOutputStream())
            if (method == "OPTIONS") {
                writeTextResponse(out, 204, "No Content", "text/plain", "")
                return
            }

            when {
                path == "/testlab" || path == "/testlab/" -> {
                    val html = readAssetText("testlab/index.html")
                    writeTextResponse(
                        out,
                        200,
                        "OK",
                        "text/html; charset=utf-8",
                        html,
                        extraHeaders = listOf(
                            "X-Content-Type-Options: nosniff",
                            "Referrer-Policy: strict-origin-when-cross-origin",
                            "Set-Cookie: lab_session=cham_demo_772; SameSite=Lax"
                        )
                    )
                }

                path == "/testlab/app.min.js" -> {
                    val js = "function calcChecksum(a,b){const secretEndpoint='/api/v2/internal/telemetry';return a*31+b}window.ChameleonDemoBundle={version:'1.4.0',calcChecksum};//# sourceMappingURL=/testlab/app.min.js.map"
                    writeTextResponse(out, 200, "OK", "application/javascript; charset=utf-8", js)
                }

                path == "/testlab/app.min.js.map" -> {
                    val mapJson = """
                        {
                          "version": 3,
                          "file": "app.min.js",
                          "sourceRoot": "src",
                          "sources": ["telemetry/checksum.ts", "config/endpoints.ts"],
                          "sourcesContent": [
                            "import { TELEMETRY_URL } from '../config/endpoints';\n\nexport function calcChecksum(alpha: number, beta: number): number {\n  // Unpacked TypeScript source from SourceMap v3\n  console.debug('Target:', TELEMETRY_URL);\n  return alpha * 31 + beta;\n}",
                            "export const TELEMETRY_URL = '/api/v2/internal/telemetry';\nexport const GRAPHQL_GATEWAY = '/api/graphql';"
                          ],
                          "names": ["calcChecksum", "alpha", "beta", "secretEndpoint"],
                          "mappings": "AAAA,SAASA,aAAaC,EAAEC,CAAC"
                        }
                    """.trimIndent()
                    writeTextResponse(out, 200, "OK", "application/json; charset=utf-8", mapJson)
                }

                path == "/api/graphql" -> {
                    val respJson = if (reqBody.contains("__schema")) {
                        """{"data":{"__schema":{"queryType":{"name":"Query"},"types":[{"name":"Query"},{"name":"Viewer"}]}}}"""
                    } else {
                        """{"data":{"viewer":{"role":"developer","containerIsolated":true,"chameraReady":true},"echoQueryLength":${reqBody.length}}}"""
                    }
                    writeTextResponse(out, 200, "OK", "application/json; charset=utf-8", respJson)
                }

                path == "/swagger.json" -> {
                    val specJson = """{"openapi":"3.0.3","info":{"title":"Chameleon TestLab API","version":"1.0.0"},"paths":{"/api/echo":{"get":{"summary":"Echo test endpoint"}},"/api/graphql":{"post":{"summary":"GraphQL gateway"}}}}"""
                    writeTextResponse(out, 200, "OK", "application/json; charset=utf-8", specJson)
                }

                path == "/api/health" -> {
                    val healthJson = """{"status":"healthy","services":{"database":"postgresql-16.4","cache":"redis-7.2"},"sampleRecord":{"id":"550e8400-e29b-41d4-a716-446655440000"}}"""
                    writeTextResponse(
                        out,
                        200,
                        "OK",
                        "application/json; charset=utf-8",
                        healthJson,
                        extraHeaders = listOf("X-Cache-Engine: redis")
                    )
                }

                path == "/rest/v1/" || path == "/rest/v1/meta" -> {
                    val metaJson = """{"engine":"PostgREST 12.2","schema":"public","timestamptz":true}"""
                    writeTextResponse(
                        out,
                        200,
                        "OK",
                        "application/json; charset=utf-8",
                        metaJson,
                        extraHeaders = listOf("Content-Profile: public")
                    )
                }

                path == "/api/echo" -> {
                    val json = JSONObject().apply {
                        put("status", "ok")
                        put("method", method)
                        put("query", query)
                        put("bodyPreview", reqBody)
                        put("timestamp", System.currentTimeMillis())
                    }.toString()
                    writeTextResponse(out, 200, "OK", "application/json; charset=utf-8", json)
                }

                path == "/chamera/media" -> {
                    if (!hasValidToken(query)) {
                        writeTextResponse(out, 403, "Forbidden", "text/plain", "Invalid token", isHead = method == "HEAD")
                        return
                    }
                    val requestedId = query.split("&")
                        .firstOrNull { it.startsWith("id=") }
                        ?.substringAfter("id=")
                        ?.let(Uri::decode)
                        .orEmpty()
                    streamMediaAsset(out, headers["range"], requestedId = requestedId, isHead = method == "HEAD")
                }

                else -> {
                    writeTextResponse(out, 404, "Not Found", "text/plain", "Not Found: $path", isHead = method == "HEAD")
                }
            }
        }
    }

    private fun openAssetStream(uri: Uri): java.io.InputStream? {
        return if (uri.scheme == "file") {
            val path = uri.path ?: return null
            java.io.FileInputStream(java.io.File(path))
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    private fun resolveAssetLength(uri: Uri): Long {
        if (uri.scheme == "file") {
            val f = uri.path?.let { java.io.File(it) }
            if (f != null && f.exists()) return f.length()
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun streamMediaAsset(
        out: BufferedOutputStream,
        rangeHeader: String?,
        requestedId: String = "",
        isHead: Boolean = false
    ) {
        val asset = if (requestedId.isNotBlank()) {
            chainedMediaAssets[requestedId] ?: activeMedia.get()
        } else {
            activeMedia.get()
        }
        if (asset == null) {
            writeTextResponse(out, 404, "Not Found", "text/plain", "No Chamera media selected", isHead = isHead)
            return
        }
        try {
            val totalLen = resolveAssetLength(asset.uri)

            if (totalLen > 0 && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                val spec = rangeHeader.removePrefix("bytes=").substringBefore(",").split("-")
                val start = spec.getOrNull(0)?.trim()?.toLongOrNull() ?: 0L
                val end = spec.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.toLongOrNull()
                    ?.coerceAtMost(totalLen - 1) ?: (totalLen - 1)
                if (start < 0 || start >= totalLen || start > end) {
                    writeTextResponse(
                        out = out,
                        status = 416,
                        reason = "Range Not Satisfiable",
                        contentType = "text/plain",
                        body = "Requested range not satisfiable",
                        extraHeaders = listOf("Content-Range: bytes */$totalLen"),
                        isHead = isHead
                    )
                    return
                }
                val sliceLen = (end - start + 1).coerceAtLeast(0L)

                val headerBlock = buildString {
                    append("HTTP/1.1 206 Partial Content\r\n")
                    append("Content-Type: ${asset.mimeType}\r\n")
                    append("Content-Length: $sliceLen\r\n")
                    append("Content-Range: bytes $start-$end/$totalLen\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    append("Access-Control-Expose-Headers: Content-Range, Content-Length, Accept-Ranges\r\n")
                    append("Cross-Origin-Resource-Policy: cross-origin\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headerBlock.toByteArray(Charsets.UTF_8))
                if (!isHead) {
                    openAssetStream(asset.uri)?.use { input ->
                        var skipped = 0L
                        while (skipped < start) {
                            val s = input.skip(start - skipped)
                            if (s <= 0) break
                            skipped += s
                        }
                        val buf = ByteArray(16_384)
                        var remaining = sliceLen
                        while (remaining > 0) {
                            val r = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                            if (r <= 0) break
                            out.write(buf, 0, r)
                            remaining -= r
                        }
                    }
                }
                out.flush()
            } else if (totalLen >= 0) {
                val headerBlock = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: ${asset.mimeType}\r\n")
                    append("Content-Length: $totalLen\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    append("Access-Control-Expose-Headers: Content-Range, Content-Length, Accept-Ranges\r\n")
                    append("Cross-Origin-Resource-Policy: cross-origin\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headerBlock.toByteArray(Charsets.UTF_8))
                if (!isHead) {
                    openAssetStream(asset.uri)?.use { input ->
                        val buf = ByteArray(16_384)
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                        }
                    }
                }
                out.flush()
            } else {
                val bytes = openAssetStream(asset.uri)?.use { it.readBytes() } ?: ByteArray(0)
                val headerBlock = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: ${asset.mimeType}\r\n")
                    append("Content-Length: ${bytes.size}\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    append("Access-Control-Expose-Headers: Content-Range, Content-Length, Accept-Ranges\r\n")
                    append("Cross-Origin-Resource-Policy: cross-origin\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headerBlock.toByteArray(Charsets.UTF_8))
                if (!isHead) {
                    out.write(bytes)
                }
                out.flush()
            }
        } catch (e: Exception) {
            writeTextResponse(out, 500, "Internal Server Error", "text/plain", "Stream error: ${e.message}", isHead = isHead)
        }
    }

    private fun readAssetText(assetPath: String): String {
        return runCatching {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse { "<html><body><h1>Mirakest Test Lab</h1></body></html>" }
    }

    private fun writeTextResponse(
        out: BufferedOutputStream,
        status: Int,
        reason: String,
        contentType: String,
        body: String,
        extraHeaders: List<String> = emptyList(),
        isHead: Boolean = false
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, HEAD, POST, PUT, DELETE, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: *\r\n")
            append("Cross-Origin-Resource-Policy: cross-origin\r\n")
            extraHeaders.forEach { append("$it\r\n") }
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        if (!isHead) {
            out.write(bytes)
        }
        out.flush()
    }

    private fun hasValidToken(query: String): Boolean {
        val provided = query.split("&")
            .firstOrNull { it.startsWith("token=") }
            ?.substringAfter("token=")
            ?: return false
        return MessageDigest.isEqual(
            provided.toByteArray(Charsets.UTF_8),
            authToken.toByteArray(Charsets.UTF_8)
        )
    }
}
