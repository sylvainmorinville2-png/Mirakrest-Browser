package com.example.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.util.Range
import android.util.Size
import com.example.model.ChameraResolution
import com.example.model.HostCameraProfile
import java.security.MessageDigest

/**
 * Zero-permission Android Camera2 metadata prober.
 * Inspects CameraManager.getCameraIdList() and CameraCharacteristics (which require NO runtime
 * CAMERA permission) so Chamera matches the exact host Android camera hardware label, resolution
 * envelope, FPS range, sensor orientation, focal length, and opaque deviceId/groupId format.
 */
object HostCameraSpecProber {

    data class HostCameraProbeResult(
        val frontCamera: HostCameraProfile,
        val backCamera: HostCameraProfile,
        val hardwareProbed: Boolean,
        val detectedPhysicalCameraCount: Int
    )

    fun probe(context: Context): HostCameraProbeResult {
        val fallbackFront = defaultHostCameraProfile(facingMode = "user", cameraId = "1", probed = false)
        val fallbackBack = defaultHostCameraProfile(facingMode = "environment", cameraId = "0", probed = false)

        return runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return HostCameraProbeResult(fallbackFront, fallbackBack, hardwareProbed = false, detectedPhysicalCameraCount = 0)

            val ids = manager.cameraIdList
            if (ids.isEmpty()) {
                return HostCameraProbeResult(fallbackFront, fallbackBack, hardwareProbed = false, detectedPhysicalCameraCount = 0)
            }

            var front: HostCameraProfile? = null
            var back: HostCameraProfile? = null

            for (camId in ids) {
                val chars = runCatching { manager.getCameraCharacteristics(camId) }.getOrNull() ?: continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: continue
                val facingMode = when (facing) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "user"
                    CameraCharacteristics.LENS_FACING_BACK -> "environment"
                    else -> continue
                }
                val profile = buildProfileFromCharacteristics(camId, facingMode, chars)
                if (facingMode == "user" && front == null) front = profile
                if (facingMode == "environment" && back == null) back = profile
            }

            HostCameraProbeResult(
                frontCamera = front ?: fallbackFront,
                backCamera = back ?: fallbackBack,
                hardwareProbed = (front != null || back != null),
                detectedPhysicalCameraCount = ids.size
            )
        }.getOrElse {
            HostCameraProbeResult(fallbackFront, fallbackBack, hardwareProbed = false, detectedPhysicalCameraCount = 0)
        }
    }

    private fun buildProfileFromCharacteristics(
        cameraId: String,
        facingMode: String,
        chars: CameraCharacteristics
    ): HostCameraProfile {
        val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSizes: List<Size> = buildList {
            streamMap?.getOutputSizes(SurfaceTexture::class.java)?.let { addAll(it) }
            if (isEmpty()) {
                streamMap?.getOutputSizes(MediaRecorder::class.java)?.let { addAll(it) }
            }
        }.filter { it.width in 160..3840 && it.height in 120..2160 }

        val minW = previewSizes.minOfOrNull { it.width } ?: 320
        val maxW = previewSizes.maxOfOrNull { it.width }?.coerceAtMost(1920) ?: 1920
        val minH = previewSizes.minOfOrNull { it.height } ?: 240
        val maxH = previewSizes.maxOfOrNull { it.height }?.coerceAtMost(1080) ?: 1080

        val preferredSize = pickBestStandardResolution(previewSizes)
        val fpsRanges: Array<Range<Int>> =
            chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) ?: emptyArray()

        val minFps = fpsRanges.minOfOrNull { it.lower }?.coerceIn(1, 30) ?: 15
        val maxFps = fpsRanges.maxOfOrNull { it.upper }?.coerceIn(24, 60) ?: 30
        val defaultFps = if (maxFps >= 30) 30 else maxFps

        val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION)
            ?: if (facingMode == "user") 270 else 90
        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: (facingMode == "environment")
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val focalMm = focalLengths?.firstOrNull() ?: if (facingMode == "user") 3.2f else 5.4f

        val facingWord = if (facingMode == "user") "front" else "back"
        val androidCamera2Label = "camera2 $cameraId, facing $facingWord"

        return HostCameraProfile(
            cameraId = cameraId,
            facingMode = facingMode,
            hardwareLabel = androidCamera2Label,
            opaqueDeviceId = generateOpaqueMediaId("android_cam_${cameraId}_$facingMode"),
            opaqueGroupId = generateOpaqueMediaId("android_grp_${cameraId}_$facingMode"),
            minWidth = minW,
            maxWidth = maxW,
            minHeight = minH,
            maxHeight = maxH,
            defaultWidth = preferredSize.width,
            defaultHeight = preferredSize.height,
            minFps = minFps,
            maxFps = maxFps,
            defaultFps = defaultFps,
            sensorOrientation = sensorOrientation,
            hasFlash = hasFlash,
            focalLengthMm = focalMm,
            isHardwareProbed = true
        )
    }

    private fun pickBestStandardResolution(sizes: List<Size>): Size {
        if (sizes.isEmpty()) return Size(1280, 720)
        val targets = listOf(Size(1280, 720), Size(1920, 1080), Size(640, 480))
        for (target in targets) {
            val exact = sizes.firstOrNull { it.width == target.width && it.height == target.height }
            if (exact != null) return exact
        }
        return sizes.minByOrNull { kotlin.math.abs(it.width * it.height - 1280 * 720) } ?: Size(1280, 720)
    }

    fun defaultHostCameraProfile(
        facingMode: String = "user",
        cameraId: String = if (facingMode == "user") "1" else "0",
        probed: Boolean = false
    ): HostCameraProfile {
        val facingWord = if (facingMode == "user") "front" else "back"
        return HostCameraProfile(
            cameraId = cameraId,
            facingMode = facingMode,
            hardwareLabel = "camera2 $cameraId, facing $facingWord",
            opaqueDeviceId = generateOpaqueMediaId("android_cam_${cameraId}_$facingMode"),
            opaqueGroupId = generateOpaqueMediaId("android_grp_${cameraId}_$facingMode"),
            minWidth = 176,
            maxWidth = 1920,
            minHeight = 144,
            maxHeight = 1080,
            defaultWidth = 1280,
            defaultHeight = 720,
            minFps = 15,
            maxFps = 30,
            defaultFps = 30,
            sensorOrientation = if (facingMode == "user") 270 else 90,
            hasFlash = facingMode == "environment",
            focalLengthMm = if (facingMode == "user") 3.2f else 5.4f,
            isHardwareProbed = probed
        )
    }

    fun nearestChameraResolution(width: Int, height: Int): ChameraResolution {
        return ChameraResolution.entries.minByOrNull { res ->
            kotlin.math.abs(res.width * res.height - width * height)
        } ?: ChameraResolution.HD_720P
    }

    /**
     * Generates a 44-character lowercase hex/alphanumeric opaque media device identifier
     * matching the shape and entropy of real browser MediaDeviceInfo.deviceId / groupId
     * with zero telltale virtual-camera strings.
     */
    fun generateOpaqueMediaId(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("mirakest_cam_id_v2:$seed".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(44)
    }
}
