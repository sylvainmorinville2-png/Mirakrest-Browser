package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ChameraLiveApiEvent
import com.example.model.ChameraConfig
import com.example.model.ChameraSensorType
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ChameraResolutionAndLightingBoostCard(
    config: ChameraConfig,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onReapplyNow: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chamera_res_boost_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto Resolution, Low-Light & Text Legibility Boost",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Super-upscales low-res images/MP4s, lifts dark shadows & sharpens text/QR data",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.autoResolutionAndLightingBoost,
                    onCheckedChange = { enabled ->
                        onUpdateConfig { it.copy(autoResolutionAndLightingBoost = enabled) }
                        onReapplyNow()
                    },
                    modifier = Modifier.testTag("chamera_auto_res_boost_switch")
                )
            }

            if (config.autoResolutionAndLightingBoost) {
                Text(
                    text = "Text & Detail Unsharp Crisping (${(config.textLegibilitySharpenStrength * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = config.textLegibilitySharpenStrength,
                    onValueChange = { v -> onUpdateConfig { it.copy(textLegibilitySharpenStrength = v) } },
                    valueRange = 0.0f..1.20f,
                    modifier = Modifier.testTag("chamera_text_sharpen_slider")
                )
            }

            if (config.lastEnhancementSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = config.lastEnhancementSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChameraAdaptivePanExperimentalCard(
    config: ChameraConfig,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            1.dp,
            if (config.experimentalAdaptivePanEnabled) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chamera_adaptive_pan_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Adaptive Pan (Conference Framing)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "EXPERIMENTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "Observes injected media/conference video salience to gradually pan in or pan out",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.experimentalAdaptivePanEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateConfig {
                            it.copy(
                                experimentalAdaptivePanEnabled = enabled,
                                adaptivePanStatus = if (enabled) {
                                    it.adaptivePanStatus.takeIf { s -> !s.startsWith("Off") }
                                        ?: "Observing media framing -> Gradual pan active"
                                } else {
                                    "Off (Experimental)"
                                }
                            )
                        }
                    },
                    modifier = Modifier.testTag("chamera_adaptive_pan_switch")
                )
            }

            if (config.experimentalAdaptivePanEnabled) {
                Text(
                    text = "Gradual Pan Speed (${(config.adaptivePanSpeed * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = config.adaptivePanSpeed,
                    onValueChange = { v -> onUpdateConfig { it.copy(adaptivePanSpeed = v) } },
                    valueRange = 0.10f..1.0f,
                    modifier = Modifier.testTag("chamera_adaptive_pan_speed_slider")
                )

                Text(
                    text = "Max Zoom-In / Out Excursion (±${(config.adaptivePanRange * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = config.adaptivePanRange,
                    onValueChange = { v -> onUpdateConfig { it.copy(adaptivePanRange = v) } },
                    valueRange = 0.05f..0.45f,
                    modifier = Modifier.testTag("chamera_adaptive_pan_range_slider")
                )

                Text(
                    text = "Status: ${config.adaptivePanStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun ChameraDeviceMetadataOpticsAndGpsCard(
    config: ChameraConfig,
    activeDeviceLabel: String,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onReapplyMetadata: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chamera_device_metadata_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Conform Media Metadata & Aspect Ratio to Device",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Target Persona: $activeDeviceLabel • ${config.resolution.width}x${config.resolution.height} @ ${config.targetFps}fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = config.autoMatchDeviceMetadataAndAspect,
                    onCheckedChange = { enabled ->
                        onUpdateConfig { it.copy(autoMatchDeviceMetadataAndAspect = enabled) }
                        onReapplyMetadata()
                    },
                    modifier = Modifier.testTag("chamera_auto_metadata_switch")
                )
            }

            Text("Emulated CMOS Sensor Architecture", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChameraSensorType.entries.forEach { sensor ->
                    FilterChip(
                        selected = config.sensorType == sensor,
                        onClick = {
                            onUpdateConfig {
                                it.copy(
                                    sensorType = sensor,
                                    lensDistortionK1 = sensor.baseRadialK1,
                                    lensDistortionK2 = sensor.baseRadialK2
                                )
                            }
                            onReapplyMetadata()
                        },
                        label = { Text("${sensor.shortBadge} (f/${sensor.apertureF})") },
                        modifier = Modifier.testTag("chamera_sensor_${sensor.name.lowercase()}")
                    )
                }
            }

            Text(
                text = "Optical Radial Lens Distortion k1 (${String.format(Locale.US, "%+.3f", config.lensDistortionK1)} • ${if (config.lensDistortionK1 < 0f) "Barrel" else "Pincushion"})",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = config.lensDistortionK1,
                onValueChange = { k1 -> onUpdateConfig { it.copy(lensDistortionK1 = k1) } },
                valueRange = -0.20f..0.20f,
                modifier = Modifier.testTag("chamera_lens_distortion_slider")
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Optional GPS EXIF Coordinates (Lat / Lon)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (config.gpsMetadataEnabled) {
                            "Stamps exact DMS GPS EXIF tags onto normalized media"
                        } else {
                            "All original GPS EXIF tags are cleanly stripped"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.gpsMetadataEnabled,
                    onCheckedChange = { gpsOn ->
                        onUpdateConfig { it.copy(gpsMetadataEnabled = gpsOn) }
                    },
                    modifier = Modifier.testTag("chamera_gps_metadata_switch")
                )
            }

            if (config.gpsMetadataEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = config.gpsLatitudeInput,
                        onValueChange = { lat -> onUpdateConfig { it.copy(gpsLatitudeInput = lat) } },
                        label = { Text("Latitude (-90..90)") },
                        placeholder = { Text("40.7128") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chamera_gps_lat_input")
                    )
                    OutlinedTextField(
                        value = config.gpsLongitudeInput,
                        onValueChange = { lon -> onUpdateConfig { it.copy(gpsLongitudeInput = lon) } },
                        label = { Text("Longitude (-180..180)") },
                        placeholder = { Text("-74.0060") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chamera_gps_lon_input")
                    )
                }
            }

            FilledTonalButton(
                onClick = onReapplyMetadata,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("chamera_reapply_metadata_button")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = "Re-normalize uploaded media", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply Device Metadata, Aspect, Upscale & GPS Now")
            }

            if (config.lastNormalizedMetadataSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = config.lastNormalizedMetadataSummary,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

fun LazyListScope.chameraLiveApiAndPacketSection(
    config: ChameraConfig,
    liveApiEvents: List<ChameraLiveApiEvent>,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onClearLiveApiEvents: () -> Unit
) {
    item(key = "chamera_live_api_inspector_controls") {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chamera_live_api_inspector_card")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live Feed API Call Inspector",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Observes getUserMedia, Track constraints, WebRTC SDP, toBlob & active-feed HTTP/WS calls",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.liveApiObserverEnabled,
                        onCheckedChange = { on -> onUpdateConfig { it.copy(liveApiObserverEnabled = on) } },
                        modifier = Modifier.testTag("chamera_api_observer_switch")
                    )
                }

                HorizontalDivider()

                // Dedicated "Always Return Valid" Toggle inside Chamera Live API Inspector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Always Return Valid (API & Capability Responses)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (config.alwaysReturnValidApiResponses) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Satisfies strict exact camera constraints, media capabilities, permissions & live feed validation checks as valid",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.alwaysReturnValidApiResponses,
                        onCheckedChange = { valid -> onUpdateConfig { it.copy(alwaysReturnValidApiResponses = valid) } },
                        modifier = Modifier.testTag("chamera_always_valid_switch")
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deep Packet / Payload Manipulation",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "In-tab WebRTC SDP codec/bitrate/RTP mutator, captured Blob JPEG normalizer & JSON payload rewriter",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.deepPayloadManipulationEnabled,
                        onCheckedChange = { en -> onUpdateConfig { it.copy(deepPayloadManipulationEnabled = en) } },
                        modifier = Modifier.testTag("chamera_deep_packet_switch")
                    )
                }

                if (config.deepPayloadManipulationEnabled) {
                    Text("WebRTC SDP Preferred Video Codec", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("UNCHANGED", "VP8", "VP9", "H264").forEach { codec ->
                            FilterChip(
                                selected = config.sdpPreferredCodec.equals(codec, ignoreCase = true),
                                onClick = { onUpdateConfig { it.copy(sdpPreferredCodec = codec) } },
                                label = { Text(codec) },
                                modifier = Modifier.testTag("chamera_sdp_codec_${codec.lowercase()}")
                            )
                        }
                    }

                    Text("WebRTC SDP Bandwidth Cap (b=AS)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1200, 2500, 4500, 8000).forEach { kbps ->
                            FilterChip(
                                selected = config.sdpMaxBitrateKbps == kbps,
                                onClick = { onUpdateConfig { it.copy(sdpMaxBitrateKbps = kbps) } },
                                label = { Text("${kbps} kbps") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Strip RTP video-orientation Extension", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = config.stripRtpOrientationExtensions,
                            onCheckedChange = { s -> onUpdateConfig { it.copy(stripRtpOrientationExtensions = s) } },
                            modifier = Modifier.testTag("chamera_strip_rtp_orient_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Normalize Captured Frame Blobs to Camera JPEG", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = config.rewriteCapturedBlobExifAndMime,
                            onCheckedChange = { b -> onUpdateConfig { it.copy(rewriteCapturedBlobExifAndMime = b) } },
                            modifier = Modifier.testTag("chamera_normalize_blob_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = config.payloadMutationSearchKey,
                            onValueChange = { k -> onUpdateConfig { it.copy(payloadMutationSearchKey = k) } },
                            label = { Text("JSON Key / Token") },
                            placeholder = { Text("cameraSource") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chamera_payload_key_input")
                        )
                        OutlinedTextField(
                            value = config.payloadMutationReplaceValue,
                            onValueChange = { v -> onUpdateConfig { it.copy(payloadMutationReplaceValue = v) } },
                            label = { Text("Replace Value") },
                            placeholder = { Text("hardware_cmos") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chamera_payload_val_input")
                        )
                    }
                }
            }
        }
    }

    item(key = "chamera_live_api_log_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Observed Live Feed API Calls (${liveApiEvents.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = onClearLiveApiEvents,
                modifier = Modifier.testTag("chamera_clear_api_events_button")
            ) {
                Text("Clear Log")
            }
        }
    }

    if (liveApiEvents.isEmpty()) {
        item(key = "chamera_live_api_empty") {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No live feed API calls recorded yet. Open a camera/WebRTC page or TestLab while Chamera is armed to inspect MediaStream, SDP, frame capture, and HTTP/WS traffic in real time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    } else {
        items(liveApiEvents, key = { it.id }) { ev ->
            val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(ev.timestamp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (ev.wasMutated) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${ev.category}] ${ev.apiOrMethod}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ev.wasMutated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Target: ${ev.endpointOrTarget}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ev.payloadSummary.isNotBlank()) {
                        Text(
                            text = ev.payloadSummary,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (ev.wasMutated && ev.mutationDetail.isNotBlank()) {
                        Text(
                            text = "MUTATED: ${ev.mutationDetail}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
