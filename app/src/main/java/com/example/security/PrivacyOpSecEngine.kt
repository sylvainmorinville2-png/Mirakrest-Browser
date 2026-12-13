package com.example.security

import com.example.model.ContainerProfile
import com.example.model.DomainShieldRuleEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import java.net.URI
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class GeoCityPreset(
    val label: String,
    val countryIso: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneId: String,
    val localeTag: String
)

data class ChameleonBundlePayload(
    val profile: ContainerProfile,
    val domainShieldRules: List<DomainShieldRuleEntity> = emptyList(),
    val exportedAtEpochMs: Long = System.currentTimeMillis()
)

data class EncryptedBundleEnvelope(
    val format: String = "chameleon-bundle-v1",
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 100_000,
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String
)

/**
 * Operational security & privacy utilities:
 * 1. URL tracking parameter stripping (fbclid, gclid, utm_*, igshid, etc.)
 * 2. Carrier-matched Virtual Geolocation city presets
 * 3. AES-256-GCM + PBKDF2 locally encrypted `.chameleon` profile bundle export & import
 */
object PrivacyOpSecEngine {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val payloadAdapter = moshi.adapter(ChameleonBundlePayload::class.java)
    private val envelopeAdapter = moshi.adapter(EncryptedBundleEnvelope::class.java)
    private val rng = SecureRandom()

    val cityPresets: List<GeoCityPreset> = listOf(
        GeoCityPreset("New York, US", "us", 40.7128, -74.0060, "America/New_York", "en-US"),
        GeoCityPreset("Los Angeles, US", "us", 34.0522, -118.2437, "America/Los_Angeles", "en-US"),
        GeoCityPreset("Denver, US", "us", 39.7392, -104.9903, "America/Denver", "en-US"),
        GeoCityPreset("Toronto, CA", "ca", 43.6532, -79.3832, "America/Toronto", "en-CA"),
        GeoCityPreset("Vancouver, CA", "ca", 49.2827, -123.1207, "America/Vancouver", "en-CA"),
        GeoCityPreset("Regina, CA", "ca", 50.4452, -104.6189, "America/Regina", "en-CA"),
        GeoCityPreset("London, UK", "gb", 51.5074, -0.1278, "Europe/London", "en-GB"),
        GeoCityPreset("Manchester, UK", "gb", 53.4808, -2.2426, "Europe/London", "en-GB")
    )

    private val exactTrackingParams = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "mc_eid", "mc_cid", "igshid", "igsh", "si", "ref_src", "ref_url",
        "_hsenc", "_hsmi", "mkt_tok", "vero_id", "oly_anon_id", "oly_enc_id",
        "twclid", "ttclid", "sclid", "wickedid", "rb_clickid", "spm"
    )

    /**
     * Strips cross-site tracking query parameters while leaving functional application parameters intact.
     */
    fun stripTrackingParams(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.contains("?")) return trimmed
        return runCatching {
            val uri = URI(trimmed)
            val rawQuery = uri.rawQuery ?: return trimmed
            val kept = rawQuery.split("&")
                .filter { pair ->
                    val key = pair.substringBefore("=").lowercase()
                    key.isNotEmpty() && !key.startsWith("utm_") && key !in exactTrackingParams
                }
            val base = trimmed.substringBefore("?")
            val frag = if (uri.rawFragment != null) "#${uri.rawFragment}" else ""
            if (kept.isEmpty()) "$base$frag" else "$base?${kept.joinToString("&")}$frag"
        }.getOrDefault(trimmed)
    }

    /**
     * Encrypts a ContainerProfile and its Per-Domain Shield Rules into a portable
     * AES-256-GCM `.chameleon` JSON bundle using a local passphrase.
     */
    fun exportEncryptedBundle(
        profile: ContainerProfile,
        domainShieldRules: List<DomainShieldRuleEntity>,
        passphrase: String
    ): Result<String> {
        if (passphrase.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Passphrase must be at least 4 characters"))
        }
        return runCatching {
            val plaintext = payloadAdapter.toJson(
                ChameleonBundlePayload(profile = profile, domainShieldRules = domainShieldRules)
            ).toByteArray(Charsets.UTF_8)

            val salt = ByteArray(16).also { rng.nextBytes(it) }
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val key = deriveAes256Key(passphrase.trim(), salt, 100_000)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext)

            val envelope = EncryptedBundleEnvelope(
                saltB64 = salt.toByteString().base64(),
                ivB64 = iv.toByteString().base64(),
                ciphertextB64 = encrypted.toByteString().base64()
            )
            envelopeAdapter.toJson(envelope)
        }
    }

    /**
     * Decrypts a `.chameleon` JSON bundle using the user's local passphrase.
     */
    fun importEncryptedBundle(
        rawBundleJson: String,
        passphrase: String
    ): Result<ChameleonBundlePayload> {
        if (passphrase.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter bundle passphrase to decrypt"))
        }
        return runCatching {
            val env = envelopeAdapter.fromJson(rawBundleJson.trim())
                ?: throw IllegalArgumentException("Invalid .chameleon bundle format")
            if (env.format != "chameleon-bundle-v1") {
                throw IllegalArgumentException("Unsupported bundle version: ${env.format}")
            }
            val salt = env.saltB64.decodeBase64()?.toByteArray() ?: throw IllegalArgumentException("Invalid bundle salt")
            val iv = env.ivB64.decodeBase64()?.toByteArray() ?: throw IllegalArgumentException("Invalid bundle IV")
            val ct = env.ciphertextB64.decodeBase64()?.toByteArray() ?: throw IllegalArgumentException("Invalid bundle ciphertext")
            val key = deriveAes256Key(passphrase.trim(), salt, env.iterations.coerceIn(10_000, 250_000))

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decrypted = cipher.doFinal(ct)
            payloadAdapter.fromJson(String(decrypted, Charsets.UTF_8))
                ?: throw IllegalStateException("Corrupted profile payload inside bundle")
        }
    }

    private fun deriveAes256Key(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
