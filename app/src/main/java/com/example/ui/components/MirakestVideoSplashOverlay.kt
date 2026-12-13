package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import kotlinx.coroutines.delay

/**
 * Full-screen Mirakest Browser launch video splash overlay.
 * Renders the bundled MP4 splash animation via hardware-accelerated TextureView + MediaPlayer
 * with seamless crest logo underlay (zero black startup flash), aspect-preserving transform,
 * automatic completion fade-out, and an accessible Skip control.
 */
@Composable
fun MirakestVideoSplashOverlay(
    isNativeVideoPlaybackSupported: Boolean,
    onFinished: () -> Unit
) {
    var videoStartedRendering by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    val latestOnFinished by rememberUpdatedState(onFinished)

    // Safety ceiling so the user is never blocked even if a device codec stalls
    LaunchedEffect(isNativeVideoPlaybackSupported) {
        if (isNativeVideoPlaybackSupported) {
            delay(13_500L)
            latestOnFinished()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
        }
    }

    val logoUnderlayAlpha by animateFloatAsState(
        targetValue = if (videoStartedRendering) 0f else 1f,
        animationSpec = tween(durationMillis = 320),
        label = "splashLogoUnderlayAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1B12),
                        Color(0xFF0C2216),
                        Color(0xFF07130D)
                    )
                )
            )
            .testTag("mirakest_video_splash")
    ) {
        if (isNativeVideoPlaybackSupported) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        val textureView = this
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var renderSurface: Surface? = null
                            private var player: MediaPlayer? = null

                            private fun applyAspectFitMatrix(viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
                                if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
                                val viewRatio = viewW.toFloat() / viewH.toFloat()
                                val videoRatio = videoW.toFloat() / videoH.toFloat()
                                var scaleX = 1f
                                var scaleY = 1f
                                if (videoRatio > viewRatio) {
                                    // Fit full width of widescreen phoenix wings without clipping
                                    scaleY = viewRatio / videoRatio
                                } else {
                                    scaleX = videoRatio / viewRatio
                                }
                                val matrix = Matrix()
                                matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
                                textureView.setTransform(matrix)
                            }

                            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                                val s = Surface(surface)
                                renderSurface = s
                                runCatching {
                                    val afd = ctx.resources.openRawResourceFd(R.raw.mirakest_splash_video)
                                    val mp = MediaPlayer().apply {
                                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                        afd.close()
                                        setSurface(s)
                                        isLooping = false
                                        setOnVideoSizeChangedListener { _, vw, vh ->
                                            textureView.post { applyAspectFitMatrix(textureView.width, textureView.height, vw, vh) }
                                        }
                                        setOnInfoListener { _, what, _ ->
                                            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                                textureView.post { videoStartedRendering = true }
                                            }
                                            false
                                        }
                                        setOnPreparedListener { preparedPlayer ->
                                            textureView.post {
                                                applyAspectFitMatrix(
                                                    textureView.width,
                                                    textureView.height,
                                                    preparedPlayer.videoWidth,
                                                    preparedPlayer.videoHeight
                                                )
                                            }
                                            preparedPlayer.start()
                                        }
                                        setOnCompletionListener {
                                            textureView.post { latestOnFinished() }
                                        }
                                        setOnErrorListener { _, _, _ ->
                                            textureView.post { latestOnFinished() }
                                            true
                                        }
                                        prepareAsync()
                                    }
                                    player = mp
                                    mediaPlayerRef = mp
                                }.onFailure {
                                    textureView.post { latestOnFinished() }
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                                val mp = player ?: return
                                applyAspectFitMatrix(width, height, mp.videoWidth, mp.videoHeight)
                            }

                            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                runCatching {
                                    player?.stop()
                                    player?.release()
                                }
                                player = null
                                mediaPlayerRef = null
                                renderSurface?.release()
                                renderSurface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Instant Mirakest crest logo underlay (prevents black frame before video decodes, and serves as crisp fallback)
        if (logoUnderlayAlpha > 0.01f) {
            Image(
                painter = painterResource(id = R.drawable.img_mirakest_logo),
                contentDescription = stringResource(R.string.cd_mirakest_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .alpha(logoUnderlayAlpha)
                    .testTag("mirakest_splash_logo")
            )
        }

        // Top-right Skip button
        Surface(
            onClick = { latestOnFinished() },
            shape = RoundedCornerShape(50),
            color = Color(0xAA0C2216),
            border = BorderStroke(1.dp, Color(0xFFE67E22).copy(alpha = 0.6f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = 16.dp)
                .heightIn(min = 48.dp)
                .testTag("splash_skip_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Skip intro video",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Bottom Brand Wordmark
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MIRAKEST BROWSER",
                style = MaterialTheme.typography.headlineMedium.copy(
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFFEF4444))
                        ),
                        shape = RoundedCornerShape(2.dp)
                    )
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Privacy • Antidetect • Security Engineering",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )
        }
    }
}
