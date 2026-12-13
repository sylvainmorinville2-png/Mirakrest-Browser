package com.example.security

import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okio.Buffer
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class TransformOperation(val label: String) {
    BASE64_ENCODE("Base64 Encode"),
    BASE64_DECODE("Base64 Decode"),
    URL_ENCODE("URL Encode"),
    URL_DECODE("URL Decode"),
    HEX_ENCODE("Hex Encode"),
    HEX_DECODE("Hex Decode"),
    HTML_ESCAPE("HTML Entities Escape"),
    HTML_UNESCAPE("HTML Entities Unescape"),
    SHA_256("SHA-256 Digest"),
    SHA_512("SHA-512 Digest"),
    HMAC_SHA256("HMAC-SHA256")
}

data class JwtAuditResult(
    val isValidStructure: Boolean,
    val headerJson: String = "",
    val payloadJson: String = "",
    val signatureB64: String = "",
    val algorithm: String = "",
    val issuedAtText: String = "Not specified",
    val expiresAtText: String = "Not specified",
    val isExpired: Boolean = false,
    val securityWarnings: List<String> = emptyList(),
    val errorMessage: String? = null
)

object CryptoEncoderWorkbench {

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun transform(input: String, op: TransformOperation, hmacSecret: String = ""): String {
        return runCatching {
            when (op) {
                TransformOperation.BASE64_ENCODE ->
                    Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))

                TransformOperation.BASE64_DECODE -> {
                    val normalized = input.trim().replace('-', '+').replace('_', '/')
                    val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
                    String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
                }

                TransformOperation.URL_ENCODE ->
                    URLEncoder.encode(input, "UTF-8")

                TransformOperation.URL_DECODE ->
                    URLDecoder.decode(input, "UTF-8")

                TransformOperation.HEX_ENCODE ->
                    input.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }

                TransformOperation.HEX_DECODE -> {
                    val clean = input.replace("\\s+".toRegex(), "")
                    require(clean.length % 2 == 0) { "Hex string must have an even number of characters" }
                    val bytes = ByteArray(clean.length / 2) { i ->
                        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                    }
                    String(bytes, Charsets.UTF_8)
                }

                TransformOperation.HTML_ESCAPE ->
                    input
                        .replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("\"", "&quot;")
                        .replace("'", "&#39;")

                TransformOperation.HTML_UNESCAPE ->
                    input
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace("&amp;", "&")

                TransformOperation.SHA_256 ->
                    hashBytes(input, "SHA-256")

                TransformOperation.SHA_512 ->
                    hashBytes(input, "SHA-512")

                TransformOperation.HMAC_SHA256 -> {
                    val key = hmacSecret.ifEmpty { "chameleon-default-key" }
                    val mac = Mac.getInstance("HmacSHA256")
                    mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                    mac.doFinal(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
                }
            }
        }.getOrElse { err -> "Error: ${err.message}" }
    }

    fun inspectJwt(rawToken: String): JwtAuditResult {
        val cleaned = rawToken.trim().removePrefix("Bearer ").trim()
        val parts = cleaned.split(".")
        if (parts.size != 3) {
            return JwtAuditResult(
                isValidStructure = false,
                errorMessage = "Expected 3 dot-separated JWT segments (header.payload.signature), found ${parts.size}."
            )
        }
        return runCatching {
            val headerStr = decodeBase64Url(parts[0])
            val payloadStr = decodeBase64Url(parts[1])
            val sigPart = parts[2]

            val headerMap = mapAdapter.fromJson(headerStr) ?: error("Empty JWT header JSON")
            val payloadMap = mapAdapter.fromJson(payloadStr) ?: error("Empty JWT payload JSON")

            val alg = (headerMap["alg"] as? String) ?: "MISSING"
            val warnings = mutableListOf<String>()

            if (alg.equals("none", ignoreCase = true) || sigPart.isBlank()) {
                warnings.add("CRITICAL: Unsigned token (alg='$alg' or empty signature). Vulnerable to token forgery if accepted.")
            } else if (alg.startsWith("HS", ignoreCase = true)) {
                warnings.add("INFO: Symmetric HMAC algorithm ($alg). Ensure signing secret has >= 256 bits of cryptographic entropy.")
            }

            if (headerMap.containsKey("jku") || headerMap.containsKey("x5u") || headerMap.containsKey("jwk")) {
                warnings.add("HIGH: Dynamic key header (jku/x5u/jwk) present. Verify server pins trusted key origins.")
            }
            if (headerMap.containsKey("kid")) {
                warnings.add("INFO: Key ID ('kid': '${headerMap["kid"]}') present. Verify server sanitizes 'kid' lookups.")
            }

            val nowEpoch = System.currentTimeMillis() / 1000L
            val iat = (payloadMap["iat"] as? Number)?.toLong() ?: -1L
            val exp = (payloadMap["exp"] as? Number)?.toLong() ?: -1L
            var expired = false

            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneId.of("UTC"))
            val iatText = if (iat > 0) fmt.format(Instant.ofEpochSecond(iat)) else "Missing 'iat'"
            val expText = if (exp > 0) {
                expired = exp < nowEpoch
                fmt.format(Instant.ofEpochSecond(exp))
            } else {
                warnings.add("MEDIUM: Missing 'exp' expiration claim. Token does not expire automatically.")
                "Missing 'exp' (Non-expiring)"
            }

            if (expired) {
                warnings.add("EXPIRED: Token expiration timestamp ($expText) is in the past.")
            }

            JwtAuditResult(
                isValidStructure = true,
                headerJson = prettyPrintMap(headerMap),
                payloadJson = prettyPrintMap(payloadMap),
                signatureB64 = sigPart,
                algorithm = alg,
                issuedAtText = iatText,
                expiresAtText = expText,
                isExpired = expired,
                securityWarnings = warnings
            )
        }.getOrElse { e ->
            JwtAuditResult(
                isValidStructure = false,
                errorMessage = "Malformed Base64URL or JSON in JWT: ${e.message}"
            )
        }
    }

    private fun prettyPrintMap(map: Map<String, Any?>): String {
        val buffer = Buffer()
        JsonWriter.of(buffer).use { writer ->
            writer.indent = "  "
            mapAdapter.toJson(writer, map)
        }
        return buffer.readUtf8()
    }

    private fun decodeBase64Url(segment: String): String {
        val padded = segment + "=".repeat((4 - segment.length % 4) % 4)
        return String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
    }

    private fun hashBytes(input: String, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
