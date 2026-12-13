package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChameraConfig

/**
 * Dedicated full-screen Chamera Virtual Camera submenu.
 * Renders the exact same ChameraStudioPanel and ChameraLiveViewerCard so media uploads,
 * multi-file back-to-back chaining, Auto Resolution Boost, Live API "Always Return Valid",
 * and intelligent Front/Rear lens switching remain 100% unified and interactive during live sessions.
 */
@Composable
fun ChameraSubmenuOverlay(
    config: ChameraConfig,
    previewBitmap: ImageBitmap?,
    isNativePlaybackSupported: Boolean,
    onUpdateConfig: ((ChameraConfig) -> ChameraConfig) -> Unit,
    onOpenLocalFileManager: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onRequestPhysicalCameraPermission: () -> Unit,
    onDismiss: () -> Unit,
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
    onSetDefaultImageHoldSeconds: (Int) -> Unit = {},
    onDockSplitScreenOverLivePage: () -> Unit = {}
) {
    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chamera_submenu_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Dedicated Submenu Header with Back, Live Lens Status, Split-Screen Dock, Multi-Chain & Upload
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_chamera_submenu_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close Chamera Virtual Camera submenu"
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chamera Virtual Camera",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val hostLabel = config.activeHostCamera().hardwareLabel
                        val liveTag = if (config.activeStreamCount > 0) "LIVE (${config.activeStreamCount})"
                        else if (config.isExclusiveVirtualCameraActive()) "Exclusive Lock"
                        else "Passthrough"
                        Text(
                            text = "${config.lensDisplayLabel()} • $hostLabel • $liveTag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onDockSplitScreenOverLivePage,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chamera_submenu_dock_split_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Splitscreen,
                            contentDescription = "Dock split-screen below live camera webpage"
                        )
                    }

                    IconButton(
                        onClick = onChainMultipleFiles,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chamera_submenu_chain_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Chain multiple MP4 and image files"
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenLocalFileManager,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chamera_submenu_upload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Upload JPG, PNG, or MP4 media",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Upload")
                    }
                }
            }

            // Shared single ChameraStudioPanel & ChameraLiveViewerCard
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                ChameraStudioPanel(
                    config = config,
                    previewBitmap = previewBitmap,
                    isNativePlaybackSupported = isNativePlaybackSupported,
                    onUpdateConfig = onUpdateConfig,
                    onOpenLocalFileManager = onOpenLocalFileManager,
                    onPlay = onPlay,
                    onPause = onPause,
                    onStop = onStop,
                    onRequestPhysicalCameraPermission = onRequestPhysicalCameraPermission,
                    activeDeviceLabel = activeDeviceLabel,
                    liveApiEvents = liveApiEvents,
                    onReapplyDeviceMetadata = onReapplyDeviceMetadata,
                    onClearLiveApiEvents = onClearLiveApiEvents,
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
        }
    }
}
