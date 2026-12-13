package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.ChameraConfig
import com.example.model.ChameraFitMode
import com.example.model.ChameraSensorType
import com.example.model.ContainerProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Represents a live Media, WebRTC, Frame-Capture, or Network API call observed
 * (and optionally payload-mutated) while Chamera is streaming an active feed.
 */
data class ChameraLiveApiEvent(
    val id: String = UUID.randomUUID().toString(),
    val category: String, // "MEDIA_API", "TRACK_SPEC", "FRAME_CAPTURE", "WEBRTC_SDP", "LIVE_NETWORK", "PAYLOAD_MUTATION"
    val apiOrMethod: String,
    val endpointOrTarget: String,
    val payloadSummary: String,
    val wasMutated: Boolean = false,
    val mutationDetail: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class ChameraNormalizedMediaResult(
    val bitmap: Bitmap?,
    val outputFile: File?,
    val effectiveMimeType: String,
    val targetWidth: Int,
    val targetHeight: Int,
    val targetFps: Int,
    val deviceMake: String,
    val deviceModel: String,
    val sensorBadge: String,
    val gpsSummary: String,
    val metadataSummary: String
)

/**
 * Normalizes any uploaded image (.jpg/.jpeg/.png) or video (.mp4) to match the exact
 * aspect ratio, optical distortion (k1/k2), sensor characteristics, frame rate, and
 * EXIF/container specs of the active host or spoofed device persona, with optional
 * end-user GPS latitude/longitude tagging, plus in-tab WebRTC SDP & payload manipulation.
 */
object ChameraMetadataAndPacketEngine {

    /**
     * Resolves the effective camera Make & Model from the active spoofed ContainerProfile
     * (when present) or host device persona so uploaded media never leaks foreign camera EXIF.
     */
    fun resolveEffectiveCameraIdentity(profile: ContainerProfile): Pair<String, String> {
        val make = profile.deviceBrand.trim().ifBlank { "Google" }
        val model = profile.deviceModelCode.trim().ifBlank {
            profile.mobileDevicePreset.modelCode.ifBlank { "Pixel 8 Pro" }
        }
        return make to model
    }

    /**
     * Resolves target aspect-ratio dimensions matching the host/spoofed camera spec.
     */
    fun resolveTargetDimensions(config: ChameraConfig): Pair<Int, Int> {
        val host = config.activeHostCamera()
        return if (config.autoMatchDeviceMetadataAndAspect && config.matchHostCamera) {
            val w = host.defaultWidth.coerceIn(320, 1920)
            val h = host.defaultHeight.coerceIn(240, 1920)
            w to h
        } else {
            config.resolution.width to config.resolution.height
        }
    }

    data class AdaptivePanDecision(
        val targetZoomMultiplier: Float,
        val targetPanX: Float,
        val targetPanY: Float,
        val occupancyRatio: Float,
        val actionLabel: String
    )

    /**
     * Observes an injected media / conference frame's edge-gradient & mid-tone salience distribution
     * to determine whether Chamera should gradually pan IN (distant speaker / small subject / detail)
     * or gradually pan OUT (close-up subject / wide edge-to-edge scene), plus smooth subject centering.
     */
    fun analyzeAdaptivePanTarget(
        bitmap: Bitmap,
        maxZoomExcursion: Float = 0.20f
    ): AdaptivePanDecision {
        val w = bitmap.width.coerceAtLeast(2)
        val h = bitmap.height.coerceAtLeast(2)
        val cols = 24
        val rows = 16
        val stepX = (w / cols).coerceAtLeast(1)
        val stepY = (h / rows).coerceAtLeast(1)
        val range = maxZoomExcursion.coerceIn(0.05f, 0.45f)

        var weightedX = 0.0
        var weightedY = 0.0
        var totalWeight = 0.0
        var salientCells = 0
        var totalCells = 0

        for (r in 1 until rows - 1) {
            val py = (r * stepY).coerceAtMost(h - 2)
            for (c in 1 until cols - 1) {
                val px = (c * stepX).coerceAtMost(w - 2)
                val c0 = bitmap.getPixel(px, py)
                val cxNext = bitmap.getPixel((px + stepX).coerceAtMost(w - 1), py)
                val cyNext = bitmap.getPixel(px, (py + stepY).coerceAtMost(h - 1))

                val l0 = (((c0 shr 16) and 0xFF) * 77 + ((c0 shr 8) and 0xFF) * 150 + (c0 and 0xFF) * 29) shr 8
                val lx = (((cxNext shr 16) and 0xFF) * 77 + ((cxNext shr 8) and 0xFF) * 150 + (cxNext and 0xFF) * 29) shr 8
                val ly = (((cyNext shr 16) and 0xFF) * 77 + ((cyNext shr 8) and 0xFF) * 150 + (cyNext and 0xFF) * 29) shr 8

                val grad = abs(l0 - lx) + abs(l0 - ly)
                // Favor non-border active visual detail & natural subject luminance
                val midToneWeight = if (l0 in 35..225) 1.15 else 0.75
                val wCell = grad * midToneWeight
                totalCells++
                if (grad >= 18) {
                    salientCells++
                }
                val normX = (px.toDouble() / w.toDouble()) * 2.0 - 1.0 // -1..1
                val normY = (py.toDouble() / h.toDouble()) * 2.0 - 1.0 // -1..1
                weightedX += normX * wCell
                weightedY += normY * wCell
                totalWeight += wCell
            }
        }

        val occupancy = (salientCells.toFloat() / totalCells.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val cxNorm = if (totalWeight > 1.0) (weightedX / totalWeight).toFloat().coerceIn(-0.45f, 0.45f) else 0f
        val cyNorm = if (totalWeight > 1.0) (weightedY / totalWeight).toFloat().coerceIn(-0.45f, 0.45f) else 0f

        // Translate camera opposite to subject offset so subject drifts smoothly toward center
        val panX = (-cxNorm * 0.42f).coerceIn(-0.35f, 0.35f)
        val panY = (-cyNorm * 0.42f).coerceIn(-0.35f, 0.35f)

        return when {
            occupancy < 0.26f -> {
                val zoomIn = (1.0f + range).coerceIn(1.04f, 1.45f)
                AdaptivePanDecision(
                    targetZoomMultiplier = zoomIn,
                    targetPanX = panX,
                    targetPanY = panY,
                    occupancyRatio = occupancy,
                    actionLabel = "Compact subject (${(occupancy * 100).roundToInt()}% frame) -> Gradual Pan-In ${String.format(Locale.US, "%.2fx", zoomIn)}"
                )
            }
            occupancy > 0.56f -> {
                val zoomOut = (1.0f - (range * 0.28f)).coerceIn(0.88f, 1.0f)
                AdaptivePanDecision(
                    targetZoomMultiplier = zoomOut,
                    targetPanX = panX * 0.35f,
                    targetPanY = panY * 0.35f,
                    occupancyRatio = occupancy,
                    actionLabel = "Wide/close scene (${(occupancy * 100).roundToInt()}% frame) -> Gradual Pan-Out ${String.format(Locale.US, "%.2fx", zoomOut)}"
                )
            }
            else -> {
                val gentleZoom = 1.0f + (range * 0.42f)
                AdaptivePanDecision(
                    targetZoomMultiplier = gentleZoom,
                    targetPanX = panX * 0.65f,
                    targetPanY = panY * 0.65f,
                    occupancyRatio = occupancy,
                    actionLabel = "Balanced conference framing (${(occupancy * 100).roundToInt()}% frame) -> Gentle Drift ${String.format(Locale.US, "%.2fx", gentleZoom)}"
                )
            }
        }
    }

    data class LightingAndQualityDiagnostics(
        val meanLuma: Double,
        val p5Luma: Int,
        val p95Luma: Int,
        val isLowResolution: Boolean,
        val isPoorLighting: Boolean,
        val isLowContrast: Boolean
    )

    /**
     * Analyzes source frame luminance histogram & dimensions to detect poor lighting,
     * under-exposure, washed-out contrast, or sub-HD resolution.
     */
    fun analyzeLightingAndQuality(
        bitmap: Bitmap,
        targetWidth: Int,
        targetHeight: Int
    ): LightingAndQualityDiagnostics {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val stepX = (w / 48).coerceAtLeast(1)
        val stepY = (h / 48).coerceAtLeast(1)
        val hist = IntArray(256)
        var sumLuma = 0L
        var samples = 0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val luma = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
                hist[luma]++
                sumLuma += luma
                samples++
                x += stepX
            }
            y += stepY
        }

        val total = samples.coerceAtLeast(1)
        val mean = sumLuma.toDouble() / total.toDouble()
        val p5Target = (total * 0.05).roundToInt().coerceAtLeast(1)
        val p95Target = (total * 0.95).roundToInt().coerceAtLeast(1)
        var acc = 0
        var p5 = 0
        var p95 = 255
        var p5Found = false
        for (i in 0..255) {
            acc += hist[i]
            if (!p5Found && acc >= p5Target) {
                p5 = i
                p5Found = true
            }
            if (acc >= p95Target) {
                p95 = i
                break
            }
        }

        val isLowRes = w < (targetWidth * 0.85f).roundToInt() || h < (targetHeight * 0.85f).roundToInt()
        val isPoorLight = mean < 98.0
        val isLowContr = (p95 - p5) < 120
        return LightingAndQualityDiagnostics(
            meanLuma = mean,
            p5Luma = p5,
            p95Luma = p95,
            isLowResolution = isLowRes,
            isPoorLighting = isPoorLight,
            isLowContrast = isLowContr
        )
    }

    /**
     * Automatic Resolution Boost, Low-Light Shadow Recovery & Text/Detail Legibility Enhancer:
     * 1. Recovers dark/under-exposed lighting via adaptive gamma shadow lift + dynamic-range auto-levels.
     * 2. Progressively upscales low-resolution uploads in 2x filtered octaves up to target HD/FHD specs.
     * 3. Applies an edge-aware 3x3 unsharp mask with a low-light noise gate so text, numbers,
     *    barcodes, QR modules, and fine details become crisp and visually legible.
     */
    fun enhanceAndUpscaleBitmapForLegibility(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        sharpenStrength: Float = 0.65f
    ): Pair<Bitmap, String> {
        val outTargetW = targetWidth.coerceIn(64, 1920)
        val outTargetH = targetHeight.coerceIn(64, 1920)
        val origW = source.width.coerceAtLeast(1)
        val origH = source.height.coerceAtLeast(1)
        val diag = analyzeLightingAndQuality(source, outTargetW, outTargetH)
        val actions = mutableListOf<String>()

        var working = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            source
        }

        // Step 1: Adaptive Low-Light Gamma Lift & Dynamic Range Contrast Recovery
        if (diag.isPoorLighting || diag.isLowContrast) {
            val gamma = when {
                diag.meanLuma < 45.0 -> 0.56
                diag.meanLuma < 72.0 -> 0.68
                diag.isPoorLighting -> 0.78
                else -> 0.94
            }
            val lo = if (diag.isLowContrast) diag.p5Luma.coerceIn(0, 90) else 0
            val hi = if (diag.isLowContrast) diag.p95Luma.coerceIn((lo + 40).coerceAtMost(255), 255) else 255
            val span = (hi - lo).coerceAtLeast(1).toDouble()

            val lut = IntArray(256) { v ->
                val stretched = ((v - lo).coerceAtLeast(0).toDouble() / span).coerceIn(0.0, 1.0)
                val lifted = Math.pow(stretched, gamma)
                (lifted * 247.0 + 5.0).roundToInt().coerceIn(0, 255)
            }

            val w = working.width
            val h = working.height
            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val px = pixels[i]
                val a = px and -0x1000000
                val r = lut[(px shr 16) and 0xFF]
                val g = lut[(px shr 8) and 0xFF]
                val b = lut[px and 0xFF]
                pixels[i] = a or (r shl 16) or (g shl 8) or b
            }
            val litBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            litBmp.setPixels(pixels, 0, w, 0, 0, w, h)
            working = litBmp

            if (diag.isPoorLighting) {
                actions.add("Low-Light Lift (γ=${String.format(Locale.US, "%.2f", gamma)}, luma ${diag.meanLuma.roundToInt()}->bright)")
            } else {
                actions.add("Auto-Contrast Stretch (${diag.p5Luma}..${diag.p95Luma})")
            }
        }

        // Step 2: Progressive Multi-Octave 2x Super-Sampling Upscale for Low-Res Sources
        val scaleNeeded = max(outTargetW.toFloat() / origW.toFloat(), outTargetH.toFloat() / origH.toFloat())
        if (scaleNeeded > 1.08f) {
            var curW = working.width
            var curH = working.height
            val goalW = (origW * scaleNeeded).roundToInt().coerceIn(64, 1920)
            val goalH = (origH * scaleNeeded).roundToInt().coerceIn(64, 1920)
            while (curW * 2 <= goalW && curH * 2 <= goalH) {
                curW *= 2
                curH *= 2
                working = Bitmap.createScaledBitmap(working, curW, curH, true)
            }
            if (curW != goalW || curH != goalH) {
                working = Bitmap.createScaledBitmap(working, goalW, goalH, true)
            }
            actions.add("Super-Upscaled ${origW}x${origH} -> ${goalW}x${goalH} (${String.format(Locale.US, "%.1fx", scaleNeeded)})")
        }

        // Step 3: Edge-Aware Text & Data Legibility Unsharp-Mask Crisping
        val effectiveSharpness = when {
            scaleNeeded > 1.35f -> (sharpenStrength + 0.18f).coerceIn(0f, 1.25f)
            diag.isPoorLighting || diag.isLowContrast -> (sharpenStrength + 0.10f).coerceIn(0f, 1.25f)
            else -> sharpenStrength.coerceIn(0f, 1.25f)
        }
        if (effectiveSharpness >= 0.08f && working.width >= 4 && working.height >= 4) {
            working = applyEdgeAwareTextSharpen(working, effectiveSharpness)
            actions.add("Text/Detail Crisp ${(effectiveSharpness * 100f).roundToInt()}%")
        }

        val summary = if (actions.isEmpty()) {
            "Native HD quality verified (${origW}x${origH})"
        } else {
            actions.joinToString(" • ")
        }
        return working to summary
    }

    /**
     * Fast integer 3x3 unsharp-mask sharpener with a 4-level noise gate so fine text strokes,
     * labels, barcodes, and QR edges gain crisp contrast without amplifying flat-area grain.
     */
    fun applyEdgeAwareTextSharpen(input: Bitmap, strength: Float): Bitmap {
        val w = input.width
        val h = input.height
        val src = IntArray(w * h)
        val dst = IntArray(w * h)
        input.getPixels(src, 0, w, 0, 0, w, h)
        System.arraycopy(src, 0, dst, 0, src.size)

        // Fixed-point 8-bit weight (256 = 1.0)
        val amtFp = (strength.coerceIn(0f, 1.3f) * 256f).roundToInt()
        val noiseGate = 4

        for (y in 1 until h - 1) {
            val rowOffset = y * w
            val upOffset = (y - 1) * w
            val dnOffset = (y + 1) * w
            for (x in 1 until w - 1) {
                val idx = rowOffset + x
                val c = src[idx]
                val u = src[upOffset + x]
                val d = src[dnOffset + x]
                val l = src[idx - 1]
                val r = src[idx + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) shr 2
                val avgG = (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) shr 2
                val avgB = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) shr 2

                val diffR = cr - avgR
                val diffG = cg - avgG
                val diffB = cb - avgB

                val nr = if (abs(diffR) > noiseGate) (cr + ((diffR * amtFp) shr 7)).coerceIn(0, 255) else cr
                val ng = if (abs(diffG) > noiseGate) (cg + ((diffG * amtFp) shr 7)).coerceIn(0, 255) else cg
                val nb = if (abs(diffB) > noiseGate) (cb + ((diffB * amtFp) shr 7)).coerceIn(0, 255) else cb

                dst[idx] = (c and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(dst, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Conforms a source Bitmap to the exact target aspect ratio (`targetWidth x targetHeight`),
     * applies Brown-Conrady radial optical lens distortion (`r_src = r_dst * (1 + k1*r^2 + k2*r^4)`),
     * and applies subtle CMOS micro-vignetting when enabled.
     */
    fun conformBitmapToTargetAspectAndDistortion(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        fitMode: ChameraFitMode,
        k1: Float,
        k2: Float,
        applyMicroVignette: Boolean = true
    ): Bitmap {
        val outW = targetWidth.coerceIn(64, 1920)
        val outH = targetHeight.coerceIn(64, 1920)
        val conformed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(conformed)
        canvas.drawColor(Color.rgb(8, 14, 24))

        val sw = source.width.coerceAtLeast(1)
        val sh = source.height.coerceAtLeast(1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (fitMode) {
            ChameraFitMode.STRETCH -> {
                canvas.drawBitmap(source, null, Rect(0, 0, outW, outH), paint)
            }
            ChameraFitMode.CONTAIN -> {
                val scale = min(outW.toFloat() / sw.toFloat(), outH.toFloat() / sh.toFloat())
                val dw = sw * scale
                val dh = sh * scale
                val left = (outW - dw) * 0.5f
                val top = (outH - dh) * 0.5f
                canvas.drawBitmap(source, null, RectF(left, top, left + dw, top + dh), paint)
            }
            ChameraFitMode.COVER -> {
                val scale = max(outW.toFloat() / sw.toFloat(), outH.toFloat() / sh.toFloat())
                val dw = sw * scale
                val dh = sh * scale
                val left = (outW - dw) * 0.5f
                val top = (outH - dh) * 0.5f
                canvas.drawBitmap(source, null, RectF(left, top, left + dw, top + dh), paint)
            }
        }

        val distorted = if (abs(k1) > 0.002f || abs(k2) > 0.002f) {
            applyRadialLensDistortion(conformed, k1, k2)
        } else {
            conformed
        }

        if (applyMicroVignette) {
            val vigCanvas = Canvas(distorted)
            val radius = max(outW, outH) * 0.72f
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    outW * 0.5f,
                    outH * 0.5f,
                    radius.coerceAtLeast(1f),
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        Color.argb(34, 4, 8, 16)
                    ),
                    floatArrayOf(0f, 0.74f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            vigCanvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), vigPaint)
        }

        return distorted
    }

    /**
     * Mesh-based radial barrel / pincushion optical distortion warp using Android Canvas
     * `drawBitmapMesh` for fast native execution across HD/FHD frames.
     */
    fun applyRadialLensDistortion(input: Bitmap, k1: Float, k2: Float): Bitmap {
        val w = input.width
        val h = input.height
        val meshCols = 24
        val meshRows = 24
        val verts = FloatArray((meshCols + 1) * (meshRows + 1) * 2)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = hypot(cx.toDouble(), cy.toDouble()).toFloat().coerceAtLeast(1f)

        var idx = 0
        for (row in 0..meshRows) {
            val y = (row.toFloat() / meshRows.toFloat()) * h
            val dy = (y - cy) / maxR
            for (col in 0..meshCols) {
                val x = (col.toFloat() / meshCols.toFloat()) * w
                val dx = (x - cx) / maxR
                val r2 = dx * dx + dy * dy
                val factor = (1f + k1 * r2 + k2 * r2 * r2).coerceIn(0.65f, 1.35f)
                verts[idx++] = cx + (x - cx) * factor
                verts[idx++] = cy + (y - cy) * factor
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(6, 10, 18))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmapMesh(input, meshCols, meshRows, verts, 0, null, 0, paint)
        return out
    }

    /**
     * Writes fresh JPEG image bytes (stripping all original source EXIF/XMP/IPTC chunks) and
     * stamps exact host/spoofed device EXIF metadata (`Make`, `Model`, `Software`, `FocalLength`,
     * `FNumber`, `ISOSpeedRatings`, `ExposureTime`, `PixelXDimension`, `PixelYDimension`,
     * `Orientation`) plus optional user-entered GPS Latitude & Longitude DMS rational tags.
     */
    fun writeNormalizedJpegWithDeviceExif(
        conformedBitmap: Bitmap,
        destJpegFile: File,
        config: ChameraConfig,
        profile: ContainerProfile
    ): String {
        // Re-encoding from Bitmap guarantees 100% of original file EXIF/GPS provenance is wiped first
        FileOutputStream(destJpegFile).use { fos ->
            conformedBitmap.compress(Bitmap.CompressFormat.JPEG, 93, fos)
        }

        val (make, model) = resolveEffectiveCameraIdentity(profile)
        val hostCam = config.activeHostCamera()
        val sensor = config.sensorType
        val focalMm = hostCam.focalLengthMm.coerceIn(1.8f, 12.0f)
        val focalNum = (focalMm * 100f).roundToInt()
        val fNumStr = String.format(Locale.US, "%.2f", sensor.apertureF)
        val exposureSec = String.format(Locale.US, "%.6f", 1.0 / config.targetFps.coerceIn(15, 60).toDouble())
        val now = Date()
        val exifDateFmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
            timeZone = runCatching { TimeZone.getTimeZone(profile.timezoneId) }.getOrDefault(TimeZone.getDefault())
        }
        val dateStampStr = exifDateFmt.format(now)

        val exif = ExifInterface(destJpegFile.absolutePath)
        exif.setAttribute(ExifInterface.TAG_MAKE, make)
        exif.setAttribute(ExifInterface.TAG_MODEL, model)
        exif.setAttribute(
            ExifInterface.TAG_SOFTWARE,
            "$make Camera HAL • ${sensor.shortBadge}"
        )
        exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "Sensor=${sensor.shortBadge};FPS=${config.targetFps};k1=${String.format(Locale.US, "%.3f", config.lensDistortionK1)}")
        exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH, "$focalNum/100")
        exif.setAttribute(ExifInterface.TAG_F_NUMBER, fNumStr)
        exif.setAttribute(ExifInterface.TAG_APERTURE_VALUE, fNumStr)
        exif.setAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS, sensor.defaultIso.toString())
        exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME, exposureSec)
        exif.setAttribute(ExifInterface.TAG_DATETIME, dateStampStr)
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateStampStr)
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, dateStampStr)
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        exif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, conformedBitmap.width.toString())
        exif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, conformedBitmap.height.toString())
        exif.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, conformedBitmap.width.toString())
        exif.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, conformedBitmap.height.toString())
        exif.setAttribute(ExifInterface.TAG_WHITE_BALANCE, "0")
        exif.setAttribute(
            ExifInterface.TAG_FLASH,
            if (hostCam.hasFlash && config.facingMode == "environment") "16" else "0"
        )

        val gpsCoords = config.parsedGpsCoordinates()
        val gpsSummary: String
        if (gpsCoords != null) {
            val (lat, lon) = gpsCoords
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, decimalToExifDmsRational(lat))
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (lat >= 0.0) "N" else "S")
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, decimalToExifDmsRational(lon))
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (lon >= 0.0) "E" else "W")
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, "32/1")
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, "0")
            exif.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, "GPS")
            val utcDateFmt = SimpleDateFormat("yyyy:MM:dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val utcTimeFmt = SimpleDateFormat("HH/1,mm/1,ss/1", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, utcDateFmt.format(now))
            exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, utcTimeFmt.format(now))
            gpsSummary = String.format(Locale.US, "GPS %.5f, %.5f", lat, lon)
        } else {
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, null)
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, null)
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
            exif.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, null)
            gpsSummary = "GPS Stripped"
        }

        exif.saveAttributes()

        val aspectStr = formatAspectRatio(conformedBitmap.width, conformedBitmap.height)
        return "$make $model • ${conformedBitmap.width}x${conformedBitmap.height} ($aspectStr) • ${sensor.shortBadge} • f/$fNumStr ${String.format(Locale.US, "%.1f", focalMm)}mm • k1=${String.format(Locale.US, "%.3f", config.lensDistortionK1)} • ${config.targetFps}fps • $gpsSummary"
    }

    /**
     * Probes an uploaded MP4 video and computes the exact normalized metadata summary
     * applied to the Chamera virtual stream (`MediaStreamTrack` specs, frame pacing,
     * conformed aspect ratio, optical distortion k1/k2, sensor model, and optional GPS tag).
     */
    fun buildNormalizedVideoMetadataSummary(
        context: Context,
        videoUri: Uri,
        config: ChameraConfig,
        profile: ContainerProfile
    ): String {
        var srcW = 0
        var srcH = 0
        var durationMs = 0L
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (videoUri.scheme == "file" && !videoUri.path.isNullOrBlank()) {
                    retriever.setDataSource(videoUri.path)
                } else {
                    retriever.setDataSource(context, videoUri)
                }
                srcW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                srcH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }
        val (targetW, targetH) = resolveTargetDimensions(config)
        val (make, model) = resolveEffectiveCameraIdentity(profile)
        val gpsCoords = config.parsedGpsCoordinates()
        val gpsSummary = if (gpsCoords != null) {
            String.format(Locale.US, "GPS %.5f, %.5f", gpsCoords.first, gpsCoords.second)
        } else {
            "GPS Stripped"
        }
        val srcTag = if (srcW > 0 && srcH > 0) "${srcW}x${srcH} -> " else ""
        val durTag = if (durationMs > 0L) " (${String.format(Locale.US, "%.1fs", durationMs / 1000.0)})" else ""
        val aspectStr = formatAspectRatio(targetW, targetH)
        return "MP4$durTag ${srcTag}${targetW}x${targetH} ($aspectStr) • $make $model • ${config.sensorType.shortBadge} • k1=${String.format(Locale.US, "%.3f", config.lensDistortionK1)} • Paced @ ${config.targetFps}fps • $gpsSummary"
    }

    /**
     * Converts decimal latitude/longitude degrees into EXIF DMS rational string `"deg/1,min/1,secMs/10000"`.
     */
    fun decimalToExifDmsRational(decimalDegrees: Double): String {
        val absVal = abs(decimalDegrees).coerceIn(0.0, 180.0)
        val degrees = floor(absVal).toInt()
        val minFloat = (absVal - degrees) * 60.0
        val minutes = floor(minFloat).toInt()
        val secTenThousandths = ((minFloat - minutes) * 60.0 * 10000.0).roundToInt()
        return "$degrees/1,$minutes/1,$secTenThousandths/10000"
    }

    fun formatAspectRatio(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "16:9"
        val g = gcd(width, height)
        return "${width / g}:${height / g}"
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /**
     * Deep Packet / Payload Manipulation for WebRTC SDP offers & answers during a live Chamera feed:
     * - Reorders video codec payload IDs on `m=video` to prioritize `preferredCodec` (`VP8`, `VP9`, `H264`)
     * - Injects bandwidth caps `b=AS:<kbps>` and `b=TIAS:<bps>` under the video media section
     * - Optionally strips `urn:3gpp:video-orientation` RTP header extensions so remote peers
     *   cannot detect virtual canvas vs physical gyro-tagged RTP orientation packets.
     */
    fun mutateSdpPayload(
        rawSdp: String,
        preferredCodec: String,
        maxBitrateKbps: Int,
        stripOrientationExtension: Boolean
    ): Pair<String, List<String>> {
        if (rawSdp.isBlank()) return rawSdp to emptyList()
        val mutations = mutableListOf<String>()
        val normalizedLineEnd = if (rawSdp.contains("\r\n")) "\r\n" else "\n"
        val lines = rawSdp.replace("\r\n", "\n").split("\n").filter { it.isNotEmpty() }.toMutableList()

        // 1. Strip RTP video-orientation extension if enabled
        if (stripOrientationExtension) {
            val before = lines.size
            lines.removeAll { line ->
                line.startsWith("a=extmap:") && line.contains("urn:3gpp:video-orientation", ignoreCase = true)
            }
            if (lines.size < before) {
                mutations.add("Stripped RTP video-orientation header extension")
            }
        }

        // 2. Discover payload types matching preferredCodec (e.g. VP8, VP9, H264)
        val codecTarget = preferredCodec.trim().uppercase()
        if (codecTarget.isNotBlank() && codecTarget != "UNCHANGED") {
            val matchingPts = mutableListOf<String>()
            val rtpmapRegex = Regex("""^a=rtpmap:(\d+)\s+([A-Za-z0-9\-]+)/""", RegexOption.IGNORE_CASE)
            lines.forEach { line ->
                val m = rtpmapRegex.find(line)
                if (m != null && m.groupValues[2].equals(codecTarget, ignoreCase = true)) {
                    matchingPts.add(m.groupValues[1])
                }
            }
            if (matchingPts.isNotEmpty()) {
                for (i in lines.indices) {
                    val line = lines[i]
                    if (line.startsWith("m=video ")) {
                        val tokens = line.split(" ")
                        if (tokens.size > 3) {
                            val header = tokens.take(3)
                            val pts = tokens.drop(3)
                            val prioritized = pts.filter { it in matchingPts } + pts.filterNot { it in matchingPts }
                            if (prioritized != pts) {
                                lines[i] = (header + prioritized).joinToString(" ")
                                mutations.add("Prioritized $codecTarget payload (${matchingPts.joinToString(",")}) on m=video")
                            }
                        }
                    }
                }
            }
        }

        // 3. Inject video bitrate ceiling b=AS:<kbps> right after m=video (or c=IN line inside video section)
        val clampedKbps = maxBitrateKbps.coerceIn(150, 20000)
        val mVideoIndex = lines.indexOfFirst { it.startsWith("m=video ") }
        if (mVideoIndex >= 0) {
            // Remove existing b=AS / b=TIAS inside video section
            var insertIdx = mVideoIndex + 1
            var cursor = mVideoIndex + 1
            while (cursor < lines.size && !lines[cursor].startsWith("m=")) {
                if (lines[cursor].startsWith("c=")) {
                    insertIdx = cursor + 1
                }
                if (lines[cursor].startsWith("b=AS:") || lines[cursor].startsWith("b=TIAS:")) {
                    lines.removeAt(cursor)
                    continue
                }
                cursor++
            }
            lines.add(insertIdx.coerceAtMost(lines.size), "b=TIAS:${clampedKbps * 1000}")
            lines.add(insertIdx.coerceAtMost(lines.size), "b=AS:$clampedKbps")
            mutations.add("Set SDP video bandwidth cap b=AS:${clampedKbps}kbps")
        }

        val rebuilt = lines.joinToString(normalizedLineEnd) + normalizedLineEnd
        return rebuilt to mutations
    }

    /**
     * Deep payload key/pattern mutator for JSON or URL-encoded API requests fired during a live feed.
     */
    fun mutateStringPayload(
        rawPayload: String,
        searchKeyOrPattern: String,
        replacementValue: String
    ): Pair<String, Boolean> {
        val needle = searchKeyOrPattern.trim()
        if (rawPayload.isBlank() || needle.isBlank()) return rawPayload to false

        // Try JSON key replacement first: "needle"\s*:\s*("[^"]*"|true|false|[0-9.]+)
        val escapedKey = Regex.escape(needle)
        val jsonFieldRegex = Regex(""""$escapedKey"\s*:\s*("[^"]*"|true|false|-?\d+(?:\.\d+)?)""")
        if (jsonFieldRegex.containsMatchIn(rawPayload)) {
            val formattedVal = if (
                replacementValue.equals("true", true) ||
                replacementValue.equals("false", true) ||
                replacementValue.toDoubleOrNull() != null
            ) {
                replacementValue
            } else {
                "\"${replacementValue.replace("\"", "\\\"")}\""
            }
            val updated = jsonFieldRegex.replace(rawPayload) { "\"$needle\":$formattedVal" }
            return updated to (updated != rawPayload)
        }

        // Fallback direct substring replacement
        if (rawPayload.contains(needle)) {
            val updated = rawPayload.replace(needle, replacementValue)
            return updated to (updated != rawPayload)
        }
        return rawPayload to false
    }
}
