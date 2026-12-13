package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.*
import kotlin.math.roundToInt

@Composable
fun ChameraStudioPanel(
    config: ChameraConfig,
    previewBitmap: ImageBitmap?,
    isNativePlaybackSupported: Boolean,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onOpenLocalFileManager: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onRequestPhysicalCameraPermission: () -> Unit,
    activeDeviceLabel: String = "Host Android Camera",
    liveApiEvents: List<com.example.engine.ChameraLiveApiEvent> = emptyList(),
    onReapplyDeviceMetadata: () -> Unit = {},
    onClearLiveApiEvents: () -> Unit = {},
    onChainMultipleFiles: () -> Unit = {},
    onSelectChainItem: (Int) -> Unit = {},
    onNextChainItem: () -> Unit = {},
    onPrevChainItem: () -> Unit = {},
    onMoveChainItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveChainItem: (String) -> Unit = {},
    onClearChain: () -> Unit = {},
    onSetDefaultImageHoldSeconds: (Int) -> Unit = {}
) {
    var subTab by remember { mutableIntStateOf(0) } // 0=Source & Chain, 1=Framing & Adaptive Pan, 2=Metadata/Optics/GPS, 3=Live API & Packets

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chamera_studio_panel")
    ) {
        val viewerHeight = (maxHeight * 0.34f).coerceIn(108.dp, 184.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Live Camera Session Real-Time Interactivity Banner
            if (config.activeStreamCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .testTag("chamera_live_session_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sensors,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "LIVE CAMERA SESSION (${config.activeStreamCount} stream) • All Chamera tools, upscaler, queue & API inspector apply hot without dropping stream",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 1. PINNED CHAMERA LIVE VIEWER SCREEN (renders .jpg, .jpeg, .png, .mp4, and synthetic feeds accurately)
            ChameraLiveViewerCard(
                config = config,
                previewBitmap = previewBitmap,
                isNativePlaybackSupported = isNativePlaybackSupported,
                viewerHeight = viewerHeight,
                onNativeChainVideoCompleted = {
                    if (config.activeStreamCount == 0 && config.isMultiItemChainActive()) {
                        onNextChainItem()
                    }
                },
                onFlipLens = {
                    onUpdateConfig { old ->
                        val nextFacing = if (old.facingMode == "environment") "user" else "environment"
                        old.switchLensPreservingViewer(
                            targetFacingMode = nextFacing,
                            reason = "Manual viewer flip",
                            autoSwitched = false
                        )
                    }
                }
            )

            Spacer(Modifier.height(6.dp))

            // 2. DIRECT MEDIA & TRANSPORT BAR DIRECTLY BENEATH THE VIEWER (+, Chain+, Play, Pause, Stop)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chamera_transport_controls")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // '+' Button for direct media selection from local file manager (.jpg, .jpeg, .png, .mp4)
                    FilledIconButton(
                        onClick = onOpenLocalFileManager,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chamera_add_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Select JPG, JPEG, PNG, or MP4 from local file manager"
                        )
                    }

                    // Multi-File Chain Queue '+' Button (select multiple MP4s & Images back-to-back)
                    FilledTonalIconButton(
                        onClick = onChainMultipleFiles,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chamera_chain_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Chain multiple MP4 and image files back-to-back"
                        )
                    }

                    // Play Button
                    val isPlaying = config.playbackState == ChameraPlaybackState.PLAYING
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPlaying) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isPlaying) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chamera_play_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play feed", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Play", maxLines = 1)
                    }

                    // Pause Button
                    val isPaused = config.playbackState == ChameraPlaybackState.PAUSED
                    Button(
                        onClick = onPause,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPaused) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isPaused) MaterialTheme.colorScheme.onTertiary
                            else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chamera_pause_button")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause feed", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Pause", maxLines = 1)
                    }

                    // Stop Button
                    val isStopped = config.playbackState == ChameraPlaybackState.STOPPED
                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isStopped) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isStopped) MaterialTheme.colorScheme.onError
                            else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chamera_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop feed", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Stop", maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            val chainSuffix = if (config.chainedItems.size > 1) {
                " • Chain ${config.activeChainIndex + 1}/${config.chainedItems.size}"
            } else ""
            Text(
                text = "File: ${config.mediaDisplayName} ${if (config.mediaMimeType.isNotBlank()) "[${config.mediaMimeType}]" else ""}$chainSuffix",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))

            // 3. SCROLLABLE STUDIO SETTINGS BENEATH THE PINNED VIEWER & TRANSPORT BAR
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sub-Tab Switcher
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = subTab == 0,
                            onClick = { subTab = 0 },
                            label = {
                                Text(
                                    if (config.chainedItems.size > 1) "Sources & Queue (${config.chainedItems.size})"
                                    else "Sources & Status"
                                )
                            },
                            modifier = Modifier.testTag("chamera_tab_source")
                        )
                        FilterChip(
                            selected = subTab == 1,
                            onClick = { subTab = 1 },
                            label = { Text("Framing & Color") },
                            modifier = Modifier.testTag("chamera_tab_framing")
                        )
                        FilterChip(
                            selected = subTab == 2,
                            onClick = { subTab = 2 },
                            label = { Text("Metadata, Optics & GPS") },
                            modifier = Modifier.testTag("chamera_tab_realism")
                        )
                        FilterChip(
                            selected = subTab == 3,
                            onClick = { subTab = 3 },
                            label = { Text("Live API & Packets (${liveApiEvents.size})") },
                            modifier = Modifier.testTag("chamera_tab_packets")
                        )
                    }
                }

                when (subTab) {
                    0 -> {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Arm Chamera (Exclusive Single Camera)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (config.isExclusiveVirtualCameraActive()) {
                                                    "LOCKED: Only Chamera active • ${config.activeHostCamera().hardwareLabel} • Streams: ${config.activeStreamCount}"
                                                } else {
                                                    "Disarmed / Passthrough • ${config.resolution.label}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (config.isExclusiveVirtualCameraActive()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        Switch(
                                            checked = config.isArmed,
                                            onCheckedChange = { armed ->
                                                onUpdateConfig { old ->
                                                    val safeSrc = if (armed && old.sourceType == ChameraSourceType.PHYSICAL_PASS) {
                                                        when {
                                                            old.mediaMimeType == "video/mp4" && old.mediaUriString.isNotBlank() -> ChameraSourceType.VIDEO_LOOP
                                                            old.mediaMimeType.startsWith("image/") && old.mediaUriString.isNotBlank() -> ChameraSourceType.STATIC_IMAGE
                                                            else -> ChameraSourceType.SYNTH_SMPTE
                                                        }
                                                    } else old.sourceType
                                                    old.copy(
                                                        isArmed = armed,
                                                        sourceType = safeSrc,
                                                        exclusiveCameraLock = if (armed) true else old.exclusiveCameraLock
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("chamera_arm_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Exclusive Lock (Block Physical Camera)", style = MaterialTheme.typography.bodySmall)
                                        Switch(
                                            checked = config.exclusiveCameraLock,
                                            onCheckedChange = { lock -> onUpdateConfig { it.copy(exclusiveCameraLock = lock) } },
                                            modifier = Modifier.testTag("chamera_exclusive_lock_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Smart Auto-Switch Front / Rear Lens", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (config.autoSwitchLensOnSiteRequest) {
                                                    "Auto-adapts to Selfie (Front) vs QR/ID Scan (Rear) in same viewer"
                                                } else {
                                                    "Locked to ${config.lensDisplayLabel()} lens until manually flipped"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = config.autoSwitchLensOnSiteRequest,
                                            onCheckedChange = { auto -> onUpdateConfig { it.copy(autoSwitchLensOnSiteRequest = auto) } },
                                            modifier = Modifier.testTag("chamera_auto_lens_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Virtual Stream & Preview Audio", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (!config.muteVirtualAudio) "Audio ON (injects live MediaStream audio & preview sound)"
                                                else "Audio Muted (silent video-only stream)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = !config.muteVirtualAudio,
                                            onCheckedChange = { audioEnabled ->
                                                onUpdateConfig { it.copy(muteVirtualAudio = !audioEnabled) }
                                            },
                                            modifier = Modifier.testTag("chamera_audio_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Auto-Open Panel & Viewer on Camera Request", style = MaterialTheme.typography.bodySmall)
                                        Switch(
                                            checked = config.autoOpenStudioOnCameraRequest,
                                            onCheckedChange = { autoOpen ->
                                                onUpdateConfig { it.copy(autoOpenStudioOnCameraRequest = autoOpen) }
                                            },
                                            modifier = Modifier.testTag("chamera_auto_open_studio_switch")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Show Floating PiP Director Overlay", style = MaterialTheme.typography.bodySmall)
                                        Switch(
                                            checked = config.showFloatingPipHud,
                                            onCheckedChange = { show -> onUpdateConfig { it.copy(showFloatingPipHud = show) } },
                                            modifier = Modifier.testTag("chamera_pip_switch")
                                        )
                                    }
                                }
                            }
                        }

                        // Multi-File MP4 & Image Back-to-Back Chaining Queue Card
                        item {
                            ChameraChainedPlaylistCard(
                                config = config,
                                onUpdateConfig = onUpdateConfig,
                                onChainMultipleFiles = onChainMultipleFiles,
                                onSelectChainItem = onSelectChainItem,
                                onNextChainItem = onNextChainItem,
                                onPrevChainItem = onPrevChainItem,
                                onMoveChainItem = onMoveChainItem,
                                onRemoveChainItem = onRemoveChainItem,
                                onClearChain = onClearChain,
                                onSetDefaultImageHoldSeconds = onSetDefaultImageHoldSeconds
                            )
                        }

                        // Auto Resolution / Video Resolution Boost, Low-Light & Text Legibility Boost directly accessible on Sources tab
                        item {
                            ChameraResolutionAndLightingBoostCard(
                                config = config,
                                onUpdateConfig = onUpdateConfig,
                                onReapplyNow = onReapplyDeviceMetadata
                            )
                        }

                        item {
                            Text("Feed Source Mode", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ChameraSourceType.entries.forEach { src ->
                                    val selected = config.sourceType == src
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (src == ChameraSourceType.PHYSICAL_PASS) {
                                                    onRequestPhysicalCameraPermission()
                                                    onUpdateConfig {
                                                        it.copy(isArmed = false, sourceType = src, playbackState = ChameraPlaybackState.PLAYING, isFrozen = false)
                                                    }
                                                } else {
                                                    onUpdateConfig {
                                                        it.copy(isArmed = true, sourceType = src, playbackState = ChameraPlaybackState.PLAYING, isFrozen = false)
                                                    }
                                                }
                                            }
                                            .testTag("chamera_src_${src.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(src.label, style = MaterialTheme.typography.titleSmall)
                                                Text(src.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            RadioButton(
                                                selected = selected,
                                                onClick = {
                                                    if (src == ChameraSourceType.PHYSICAL_PASS) {
                                                        onRequestPhysicalCameraPermission()
                                                        onUpdateConfig {
                                                            it.copy(isArmed = false, sourceType = src, playbackState = ChameraPlaybackState.PLAYING, isFrozen = false)
                                                        }
                                                    } else {
                                                        onUpdateConfig {
                                                            it.copy(isArmed = true, sourceType = src, playbackState = ChameraPlaybackState.PLAYING, isFrozen = false)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (config.sourceType == ChameraSourceType.SYNTH_QR_MATRIX) {
                            item {
                                OutlinedTextField(
                                    value = config.syntheticQrPayload,
                                    onValueChange = { txt -> onUpdateConfig { it.copy(syntheticQrPayload = txt) } },
                                    label = { Text("Live QR / Scanner Payload") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    1 -> {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = config.mirrorHorizontal,
                                    onClick = { onUpdateConfig { it.copy(mirrorHorizontal = !it.mirrorHorizontal) } },
                                    label = { Text("Mirror Horizontal") }
                                )
                                AssistChip(
                                    onClick = {
                                        onUpdateConfig { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
                                    },
                                    label = { Text("Rotate (${config.rotationDegrees}°)") }
                                )
                                AssistChip(
                                    onClick = {
                                        onUpdateConfig {
                                            it.copy(zoom = 1f, panX = 0f, panY = 0f, rotationDegrees = 0, brightness = 1f, contrast = 1f)
                                        }
                                    },
                                    label = { Text("Reset Transform") }
                                )
                            }
                        }

                        item {
                            Text("Aspect Fit Mode", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChameraFitMode.entries.forEach { fm ->
                                    FilterChip(
                                        selected = config.fitMode == fm,
                                        onClick = { onUpdateConfig { it.copy(fitMode = fm) } },
                                        label = { Text(fm.label) }
                                    )
                                }
                            }
                        }

                        if (config.sourceType == ChameraSourceType.VIDEO_LOOP) {
                            item {
                                Text("MP4 Timeline Scrub", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = config.videoSeekPercent.coerceIn(0f, 100f),
                                    onValueChange = { pct -> onUpdateConfig { it.copy(videoSeekPercent = pct) } },
                                    valueRange = 0f..100f
                                )
                            }
                        }

                        item {
                            ChameraAdaptivePanExperimentalCard(
                                config = config,
                                onUpdateConfig = onUpdateConfig
                            )
                        }

                        item {
                            ChameraResolutionAndLightingBoostCard(
                                config = config,
                                onUpdateConfig = onUpdateConfig,
                                onReapplyNow = onReapplyDeviceMetadata
                            )
                        }

                        item {
                            LabeledSlider(
                                label = "Zoom (${"%.2f".format(config.zoom)}x)",
                                value = config.zoom,
                                range = 0.5f..3.0f,
                                onChange = { v -> onUpdateConfig { it.copy(zoom = v) } }
                            )
                            LabeledSlider(
                                label = "Pan X (${"%.2f".format(config.panX)})",
                                value = config.panX,
                                range = -1f..1f,
                                onChange = { v -> onUpdateConfig { it.copy(panX = v) } }
                            )
                            LabeledSlider(
                                label = "Pan Y (${"%.2f".format(config.panY)})",
                                value = config.panY,
                                range = -1f..1f,
                                onChange = { v -> onUpdateConfig { it.copy(panY = v) } }
                            )
                            LabeledSlider(
                                label = "Brightness (${(config.brightness * 100).roundToInt()}%)",
                                value = config.brightness,
                                range = 0.5f..1.5f,
                                onChange = { v -> onUpdateConfig { it.copy(brightness = v) } }
                            )
                            LabeledSlider(
                                label = "Contrast (${(config.contrast * 100).roundToInt()}%)",
                                value = config.contrast,
                                range = 0.5f..1.5f,
                                onChange = { v -> onUpdateConfig { it.copy(contrast = v) } }
                            )
                        }
                    }

                    2 -> {
                        item {
                            val hostCam = config.activeHostCamera()
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Match Host Android Camera2 Specs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${hostCam.hardwareLabel} • ${hostCam.minWidth}..${hostCam.maxWidth}x${hostCam.minHeight}..${hostCam.maxHeight} • ${hostCam.minFps}-${hostCam.maxFps}fps • Orient ${hostCam.sensorOrientation}°",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Switch(
                                            checked = config.matchHostCamera,
                                            onCheckedChange = { match ->
                                                onUpdateConfig { old ->
                                                    if (match) old.withHostCameraMatched(old.facingMode)
                                                    else old.copy(matchHostCamera = false)
                                                }
                                            },
                                            modifier = Modifier.testTag("chamera_match_host_switch")
                                        )
                                    }
                                    Text(
                                        text = "Opaque ID: ${hostCam.opaqueDeviceId.take(18)}… (${if (config.hostCameraProbed) "Hardware Camera2 Probed" else "Android Camera2 Profile"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Text("Emulated Resolution & FrameRate", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChameraResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = config.resolution == res,
                                        onClick = { onUpdateConfig { it.copy(resolution = res) } },
                                        label = { Text(res.label) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15, 30, 60).forEach { fps ->
                                    FilterChip(
                                        selected = config.targetFps == fps,
                                        onClick = { onUpdateConfig { it.copy(targetFps = fps) } },
                                        label = { Text("$fps FPS") }
                                    )
                                }
                                FilterChip(
                                    selected = config.facingMode == "user",
                                    onClick = {
                                        onUpdateConfig {
                                            val next = if (it.facingMode == "user") "environment" else "user"
                                            it.switchLensPreservingViewer(next, reason = "Manual metadata toggle", autoSwitched = false)
                                        }
                                    },
                                    label = { Text("Lens: ${config.lensDisplayLabel()} (${config.facingMode})") },
                                    modifier = Modifier.testTag("chamera_facing_toggle")
                                )
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = config.emulatedDeviceLabel,
                                onValueChange = { lbl -> onUpdateConfig { it.copy(emulatedDeviceLabel = lbl, matchHostCamera = false) } },
                                label = { Text("Emulated MediaDeviceInfo.label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item {
                            HorizontalDivider()
                            Spacer(Modifier.height(6.dp))
                            Text("Synthetic Sensor Realism (WebRTC & CV QA)", style = MaterialTheme.typography.titleSmall)
                            LabeledSlider(
                                label = "ISO Sensor Noise Grain (${(config.sensorGrainIntensity * 100).roundToInt()}%)",
                                value = config.sensorGrainIntensity,
                                range = 0f..0.30f,
                                onChange = { v -> onUpdateConfig { it.copy(sensorGrainIntensity = v) } }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Auto-Exposure Sinusoidal Breathing", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = config.autoExposureBreathing,
                                    onCheckedChange = { b -> onUpdateConfig { it.copy(autoExposureBreathing = b) } }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Handheld Micro-Motion Stabilization Drift", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = config.microJitterStabilization,
                                    onCheckedChange = { m -> onUpdateConfig { it.copy(microJitterStabilization = m) } }
                                )
                            }
                        }

                        item {
                            ChameraDeviceMetadataOpticsAndGpsCard(
                                config = config,
                                activeDeviceLabel = activeDeviceLabel,
                                onUpdateConfig = onUpdateConfig,
                                onReapplyMetadata = onReapplyDeviceMetadata
                            )
                        }
                    }

                    3 -> {
                        chameraLiveApiAndPacketSection(
                            config = config,
                            liveApiEvents = liveApiEvents,
                            onUpdateConfig = onUpdateConfig,
                            onClearLiveApiEvents = onClearLiveApiEvents
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChameraChainedPlaylistCard(
    config: ChameraConfig,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onChainMultipleFiles: () -> Unit,
    onSelectChainItem: (Int) -> Unit,
    onNextChainItem: () -> Unit,
    onPrevChainItem: () -> Unit,
    onMoveChainItem: (Int, Int) -> Unit,
    onRemoveChainItem: (String) -> Unit,
    onClearChain: () -> Unit,
    onSetDefaultImageHoldSeconds: (Int) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            1.dp,
            if (config.isMultiItemChainActive()) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chamera_chained_playlist_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Chained MP4 & Image Queue (${config.chainedItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Chain multiple .mp4 videos and .jpg/.png images back-to-back seamlessly during live feeds",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onChainMultipleFiles,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("chamera_chain_append_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+ Chain")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Image Hold:", style = MaterialTheme.typography.labelSmall)
                listOf(3, 5, 10, 15).forEach { sec ->
                    FilterChip(
                        selected = config.defaultImageHoldSeconds == sec,
                        onClick = { onSetDefaultImageHoldSeconds(sec) },
                        label = { Text("${sec}s") },
                        modifier = Modifier.testTag("chamera_hold_${sec}s_chip")
                    )
                }
                FilterChip(
                    selected = config.loopChainSequence,
                    onClick = { onUpdateConfig { it.copy(loopChainSequence = !it.loopChainSequence) } },
                    label = { Text(if (config.loopChainSequence) "Loop Queue: ON" else "Loop Queue: OFF") },
                    modifier = Modifier.testTag("chamera_chain_loop_switch")
                )
            }

            if (config.chainedItems.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPrevChainItem,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chamera_chain_prev_button")
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous chained item", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }
                    OutlinedButton(
                        onClick = onNextChainItem,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chamera_chain_next_button")
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.SkipNext, contentDescription = "Next chained item", modifier = Modifier.size(18.dp))
                    }
                    TextButton(
                        onClick = onClearChain,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chamera_chain_clear_button")
                    ) {
                        Text("Clear")
                    }
                }
            }

            if (config.chainedItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    config.chainedItems.forEachIndexed { idx, item ->
                        val isActive = idx == config.activeChainIndex
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChainItem(idx) }
                                .testTag("chamera_chain_item_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (item.isVideo) MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = if (item.isVideo) "MP4" else "IMG ${item.imageDurationSec}s",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isVideo) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${idx + 1}. ${item.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (idx > 0) {
                                        IconButton(
                                            onClick = { onMoveChainItem(idx, idx - 1) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Move item up",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (idx < config.chainedItems.lastIndex) {
                                        IconButton(
                                            onClick = { onMoveChainItem(idx, idx + 1) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Move item down",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveChainItem(item.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove chained item",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChameraLiveViewerCard(
    config: ChameraConfig,
    previewBitmap: ImageBitmap?,
    isNativePlaybackSupported: Boolean,
    viewerHeight: androidx.compose.ui.unit.Dp = 184.dp,
    onNativeChainVideoCompleted: () -> Unit = {},
    onFlipLens: () -> Unit = {}
) {
    val contentScale = when (config.fitMode) {
        ChameraFitMode.COVER -> ContentScale.Crop
        ChameraFitMode.CONTAIN -> ContentScale.Fit
        ChameraFitMode.STRETCH -> ContentScale.FillBounds
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.5.dp,
            when (config.playbackState) {
                ChameraPlaybackState.PLAYING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                ChameraPlaybackState.PAUSED -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
                ChameraPlaybackState.STOPPED -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(viewerHeight)
            .testTag("chamera_viewer_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060B13))
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            if (config.playbackState == ChameraPlaybackState.STOPPED) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.VideocamOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "CHAMERA FEED STOPPED",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap + to load .jpg/.jpeg/.png/.mp4 or Chain multiple files",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val adaptiveZoomMul by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (config.experimentalAdaptivePanEnabled) config.adaptivePanTargetZoom else 1.0f,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = (2600 / config.adaptivePanSpeed.coerceIn(0.1f, 1.0f)).roundToInt().coerceIn(1200, 9000)
                    ),
                    label = "adaptive_pan_zoom"
                )
                val adaptiveOffsetX by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (config.experimentalAdaptivePanEnabled) config.adaptivePanTargetX else 0f,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 2800),
                    label = "adaptive_pan_x"
                )
                val adaptiveOffsetY by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (config.experimentalAdaptivePanEnabled) config.adaptivePanTargetY else 0f,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 2800),
                    label = "adaptive_pan_y"
                )
                val transformMod = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val z = (config.zoom * adaptiveZoomMul).coerceAtLeast(0.25f)
                        scaleX = if (config.mirrorHorizontal) -z else z
                        scaleY = z
                        rotationZ = config.rotationDegrees.toFloat()
                        translationX = (config.panX + adaptiveOffsetX) * (size.width * 0.25f)
                        translationY = (config.panY + adaptiveOffsetY) * (size.height * 0.25f)
                    }

                when (config.sourceType) {
                    ChameraSourceType.STATIC_IMAGE -> {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Chamera uploaded image preview",
                                contentScale = contentScale,
                                modifier = transformMod
                            )
                        } else {
                            Text(
                                text = "Tap + below to select a .jpg, .jpeg, or .png image",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ChameraSourceType.VIDEO_LOOP -> {
                        if (config.mediaUriString.isNotBlank() && isNativePlaybackSupported) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (previewBitmap != null) {
                                    Image(
                                        bitmap = previewBitmap,
                                        contentDescription = "Chamera MP4 frame preview",
                                        contentScale = contentScale,
                                        modifier = transformMod
                                    )
                                }
                                ChameraMp4TexturePlayer(
                                    uriString = config.mediaUriString,
                                    playbackState = config.playbackState,
                                    stopEpoch = config.stopEpoch,
                                    seekPercent = config.videoSeekPercent,
                                    muteAudio = config.muteVirtualAudio,
                                    isMultiItemChainActive = config.isMultiItemChainActive(),
                                    onVideoCompleted = onNativeChainVideoCompleted,
                                    modifier = transformMod
                                )
                            }
                        } else if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Chamera MP4 frame preview",
                                contentScale = contentScale,
                                modifier = transformMod
                            )
                        } else {
                            Text(
                                text = if (config.mediaUriString.isBlank()) "Tap + below to select an .mp4 video file"
                                else "MP4 Stream Ready: ${config.mediaDisplayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ChameraSourceType.SYNTH_SMPTE -> {
                        Canvas(modifier = transformMod) {
                            val barColors = listOf(
                                Color(0xFFE2E8F0),
                                Color(0xFFFACC15),
                                Color(0xFF06B6D4),
                                Color(0xFF10B981),
                                Color(0xFFEC4899),
                                Color(0xFFEF4444),
                                Color(0xFF3B82F6)
                            )
                            val w = size.width / barColors.size
                            barColors.forEachIndexed { idx, col ->
                                drawRect(
                                    color = col,
                                    topLeft = Offset(idx * w, 0f),
                                    size = Size(w + 1f, size.height * 0.74f)
                                )
                            }
                            drawRect(
                                color = Color(0xFF0F172A),
                                topLeft = Offset(0f, size.height * 0.74f),
                                size = Size(size.width, size.height * 0.26f)
                            )
                        }
                    }

                    ChameraSourceType.SYNTH_QR_MATRIX -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(92.dp)
                            )
                            Text(
                                text = config.syntheticQrPayload,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    ChameraSourceType.PRIVACY_SLATE -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("CAMERA SHIELD ACTIVE", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    ChameraSourceType.PHYSICAL_PASS -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("Physical Hardware Camera Passthrough", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Top Status Overlay Badges inside Viewer Screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC09101B)
                ) {
                    val chainBadge = if (config.chainedItems.size > 1) {
                        " • [${config.activeChainIndex + 1}/${config.chainedItems.size}]"
                    } else ""
                    Text(
                        text = "${config.playbackState.label} • ${config.sourceType.label}$chainBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = when (config.playbackState) {
                            ChameraPlaybackState.PLAYING -> MaterialTheme.colorScheme.primary
                            ChameraPlaybackState.PAUSED -> MaterialTheme.colorScheme.tertiary
                            ChameraPlaybackState.STOPPED -> MaterialTheme.colorScheme.error
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC09101B)
                ) {
                    val boostTag = if (config.autoResolutionAndLightingBoost) " • HD+" else ""
                    Text(
                        text = "${config.resolution.width}x${config.resolution.height} @ ${config.targetFps}fps$boostTag",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Bottom Smart Front/Rear Lens HUD & 1-Tap Flip inside the SAME Chamera Viewer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xD909101B),
                    border = BorderStroke(
                        1.dp,
                        if (config.facingMode == "environment") MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics(mergeDescendants = true) {}
                        .testTag("chamera_viewer_lens_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (config.facingMode == "environment") Icons.Default.CameraRear else Icons.Default.CameraFront,
                            contentDescription = "Active virtual lens",
                            tint = if (config.facingMode == "environment") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        val autoTag = if (config.autoSwitchLensOnSiteRequest) {
                            if (config.isAutoSwitchedLens) " • AUTO-SWITCHED" else " • AUTO"
                        } else ""
                        val reasonSuffix = if (config.lastAutoSwitchReason.isNotBlank() && config.isAutoSwitchedLens) {
                            " (${config.lastAutoSwitchReason})"
                        } else {
                            " • ${config.activeHostCamera().hardwareLabel}"
                        }
                        Text(
                            text = "${config.lensDisplayLabel()}$autoTag$reasonSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                Surface(
                    onClick = onFlipLens,
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xE613283C),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("chamera_viewer_flip_lens_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch between Front and Rear Chamera lens",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Flip",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChameraMp4TexturePlayer(
    uriString: String,
    playbackState: ChameraPlaybackState,
    stopEpoch: Int,
    seekPercent: Float,
    muteAudio: Boolean,
    isMultiItemChainActive: Boolean,
    onVideoCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(uriString) { mutableStateOf(false) }
    val latestChainFlag by rememberUpdatedState(isMultiItemChainActive)
    val latestMuteFlag by rememberUpdatedState(muteAudio)
    val latestOnCompleted by rememberUpdatedState(onVideoCompleted)
    val latestPlaybackState by rememberUpdatedState(playbackState)

    DisposableEffect(uriString) {
        onDispose {
            runCatching {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
            isPrepared = false
        }
    }

    // Mobile lifecycle hygiene: pause native preview when app is backgrounded so mobile battery & media codecs stay clean
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayerRef ?: return@LifecycleEventObserver
            if (!isPrepared) return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> if (mp.isPlaying) mp.pause()
                    Lifecycle.Event.ON_RESUME -> if (latestPlaybackState == ChameraPlaybackState.PLAYING && !mp.isPlaying) mp.start()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(muteAudio, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = if (muteAudio) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(isMultiItemChainActive, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            mp.isLooping = !isMultiItemChainActive
        }
    }

    LaunchedEffect(playbackState, stopEpoch, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            when (playbackState) {
                ChameraPlaybackState.PLAYING -> {
                    if (!mp.isPlaying) mp.start()
                }
                ChameraPlaybackState.PAUSED -> {
                    if (mp.isPlaying) mp.pause()
                }
                ChameraPlaybackState.STOPPED -> {
                    if (mp.isPlaying) mp.pause()
                    mp.seekTo(0)
                }
            }
        }
    }

    LaunchedEffect(seekPercent, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared || seekPercent < 0f) return@LaunchedEffect
        runCatching {
            val dur = mp.duration
            if (dur > 0) {
                mp.seekTo(((seekPercent / 100f) * dur).roundToInt())
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        prepareMp4Player(
                            context = ctx,
                            uriString = uriString,
                            surface = Surface(st),
                            initialState = playbackState,
                            muteAudio = latestMuteFlag,
                            shouldLoopSingle = !latestChainFlag,
                            onCompleted = { if (latestChainFlag) latestOnCompleted() }
                        ) { mp ->
                            mediaPlayerRef = mp
                            isPrepared = true
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching {
                            mediaPlayerRef?.release()
                        }
                        mediaPlayerRef = null
                        isPrepared = false
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
        update = { tv ->
            val currentTag = tv.tag as? String
            if (currentTag != uriString && tv.isAvailable) {
                tv.tag = uriString
                runCatching { mediaPlayerRef?.release() }
                mediaPlayerRef = null
                isPrepared = false
                tv.surfaceTexture?.let { st ->
                    prepareMp4Player(
                        context = tv.context,
                        uriString = uriString,
                        surface = Surface(st),
                        initialState = playbackState,
                        muteAudio = latestMuteFlag,
                        shouldLoopSingle = !latestChainFlag,
                        onCompleted = { if (latestChainFlag) latestOnCompleted() }
                    ) { mp ->
                        mediaPlayerRef = mp
                        isPrepared = true
                    }
                }
            }
        },
        modifier = modifier
    )
}

private fun prepareMp4Player(
    context: android.content.Context,
    uriString: String,
    surface: Surface,
    initialState: ChameraPlaybackState,
    muteAudio: Boolean,
    shouldLoopSingle: Boolean,
    onCompleted: () -> Unit,
    onReady: (MediaPlayer) -> Unit
) {
    runCatching {
        val mp = MediaPlayer()
        mp.setSurface(surface)
        mp.setDataSource(context, Uri.parse(uriString))
        mp.isLooping = shouldLoopSingle
        val vol = if (muteAudio) 0f else 1f
        mp.setVolume(vol, vol)
        mp.setOnCompletionListener {
            onCompleted()
        }
        mp.setOnPreparedListener { player ->
            onReady(player)
            if (initialState == ChameraPlaybackState.PLAYING) {
                player.start()
            }
        }
        mp.prepareAsync()
    }
}

@Composable
fun ChameraFloatingPipHud(
    config: ChameraConfig,
    previewBitmap: ImageBitmap?,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onFlipLens: () -> Unit = {},
    onOpenLocalFileManager: () -> Unit,
    onOpenStudio: () -> Unit,
    onNextChainItem: () -> Unit = {},
    onPrevChainItem: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var isMinimized by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(if (isMinimized) 50.dp else 16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .then(if (isMinimized) Modifier.wrapContentWidth() else Modifier.width(210.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    // Clamp within mobile-safe bounds away from Android system edge back-gesture zones
                    offsetX = (offsetX + dragAmount.x).coerceIn(-320f, 12f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-560f, 24f)
                }
            }
            .testTag("chamera_floating_pip_hud")
    ) {
        if (isMinimized) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (config.activeStreamCount > 0) "LIVE (${config.activeStreamCount})" else "CHAMERA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onOpenStudio() }
                )
                Icon(
                    imageVector = Icons.Default.UnfoldMore,
                    contentDescription = "Expand Chamera PiP HUD",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { isMinimized = false }
                        .testTag("chamera_pip_minimize_button")
                )
            }
        } else {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHAMERA • ${config.lensDisplayLabel()} • ${config.playbackState.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = when (config.playbackState) {
                            ChameraPlaybackState.PLAYING -> MaterialTheme.colorScheme.primary
                            ChameraPlaybackState.PAUSED -> MaterialTheme.colorScheme.tertiary
                            ChameraPlaybackState.STOPPED -> MaterialTheme.colorScheme.error
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Flip Front/Rear Lens",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onFlipLens() }
                                .testTag("chamera_pip_flip_lens_button")
                        )
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Open Chamera Virtual Camera tools",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onOpenStudio() }
                        )
                        Icon(
                            imageVector = Icons.Default.Minimize,
                            contentDescription = "Minimize Chamera PiP HUD",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { isMinimized = true }
                                .testTag("chamera_pip_minimize_button")
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Mini Visual Monitor Preview inside Floating PiP
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF070C15))
                        .clickable { onOpenStudio() },
                    contentAlignment = Alignment.Center
                ) {
                    if (config.playbackState != ChameraPlaybackState.STOPPED &&
                        (config.sourceType == ChameraSourceType.STATIC_IMAGE || config.sourceType == ChameraSourceType.VIDEO_LOOP) &&
                        previewBitmap != null
                    ) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (config.playbackState != ChameraPlaybackState.STOPPED &&
                        config.sourceType == ChameraSourceType.SYNTH_SMPTE
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barColors = listOf(
                                Color(0xFFE2E8F0),
                                Color(0xFFFACC15),
                                Color(0xFF06B6D4),
                                Color(0xFF10B981),
                                Color(0xFFEC4899),
                                Color(0xFFEF4444),
                                Color(0xFF3B82F6)
                            )
                            val w = size.width / barColors.size
                            barColors.forEachIndexed { idx, col ->
                                drawRect(
                                    color = col,
                                    topLeft = Offset(idx * w, 0f),
                                    size = Size(w + 1f, size.height * 0.72f)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xCC09101B)
                    ) {
                        val chainLbl = if (config.chainedItems.size > 1) {
                            " (${config.activeChainIndex + 1}/${config.chainedItems.size})"
                        } else ""
                        Text(
                            text = (if (config.playbackState == ChameraPlaybackState.STOPPED) "STOPPED" else config.sourceType.label) + chainLbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Mini +, Play, Pause, Stop (+ Prev/Next when Chained Queue active) quick controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = onOpenLocalFileManager,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add media file", modifier = Modifier.size(16.dp))
                    }
                    if (config.chainedItems.size > 1) {
                        FilledTonalIconButton(
                            onClick = onPrevChainItem,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("chamera_pip_prev_chain_button")
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous chained media", modifier = Modifier.size(16.dp))
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onPlay,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play Chamera", modifier = Modifier.size(16.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onPause,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause Chamera", modifier = Modifier.size(16.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onStop,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop Chamera", modifier = Modifier.size(16.dp))
                    }
                    if (config.chainedItems.size > 1) {
                        FilledTonalIconButton(
                            onClick = onNextChainItem,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("chamera_pip_next_chain_button")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next chained media", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
