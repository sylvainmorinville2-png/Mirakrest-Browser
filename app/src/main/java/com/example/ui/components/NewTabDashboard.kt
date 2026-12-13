package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BookmarkEntity
import com.example.model.ChameraConfig
import com.example.model.ContainerProfile
import com.example.model.FingerprintCoherenceValidator
import com.example.viewmodel.WorkbenchMode

@Composable
fun NewTabDashboard(
    activeProfile: ContainerProfile,
    chameraConfig: ChameraConfig,
    bookmarks: List<BookmarkEntity>,
    tripwireCount: Int,
    onOpenTestLab: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSelectWorkbench: (WorkbenchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val coherence = FingerprintCoherenceValidator.validate(activeProfile)
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val contentMaxWidth = if (maxWidth > 720.dp) 680.dp else maxWidth

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = contentMaxWidth),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Banner Card with Mirakest Browser crest emblem
                Card(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0C2216)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(206.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mirakest_logo),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            alpha = 0.28f,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x550C2216),
                                            Color(0xF008160E)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF0C2216),
                                    border = BorderStroke(1.dp, Color(0xFFE67E22).copy(alpha = 0.65f)),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_mirakest_logo),
                                        contentDescription = stringResource(R.string.cd_mirakest_logo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("mirakest_dashboard_logo")
                                    )
                                }
                                Column {
                                    Text(
                                        text = "MIRAKEST BROWSER",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "GECKO 135 • ISOLATED CONTAINER ENGINE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.newtab_headline),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFE2E8F0)
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onOpenTestLab,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("launch_test_lab_button")
                            ) {
                                Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.btn_open_test_lab), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Active Container Identity & Coherence Card
                val profileAccent = Color(activeProfile.badgeColorHex)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, profileAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "CONTAINER: ${activeProfile.name.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = profileAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeProfile.webglRenderer} • ${activeProfile.webrtcPolicy.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (coherence.score >= 85) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "${coherence.score}% Coherent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (coherence.score >= 85) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Chamera Feed: ${if (chameraConfig.isArmed) chameraConfig.sourceType.label else "Hardware Passthrough"} (${chameraConfig.resolution.width}x${chameraConfig.resolution.height} @ ${chameraConfig.targetFps}fps) • Tripwires Blocked: $tripwireCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // 4-Pillar Engineering Workbench Quick Cards
                Text(
                    text = "Engineering Workbenches",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkbenchLaunchTile(
                        title = "Antidetect",
                        subtitle = "Coherence & Tripwires",
                        icon = Icons.Default.Fingerprint,
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "tile_open_profiles",
                        onClick = { onSelectWorkbench(WorkbenchMode.PROFILES) },
                        modifier = Modifier.weight(1f)
                    )
                    WorkbenchLaunchTile(
                        title = "DevTools",
                        subtitle = "DOM, HAR, WS & .map",
                        icon = Icons.Default.Code,
                        accent = MaterialTheme.colorScheme.secondary,
                        tag = "tile_open_devtools",
                        onClick = { onSelectWorkbench(WorkbenchMode.DEVTOOLS) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkbenchLaunchTile(
                        title = "Pentest Suite",
                        subtitle = "Intercept, Sinks & JWT",
                        icon = Icons.Default.Security,
                        accent = MaterialTheme.colorScheme.tertiary,
                        tag = "tile_open_pentest",
                        onClick = { onSelectWorkbench(WorkbenchMode.PENTEST) },
                        modifier = Modifier.weight(1f)
                    )
                    WorkbenchLaunchTile(
                        title = "Chamera Studio",
                        subtitle = "MediaStream & PiP HUD",
                        icon = Icons.Default.Videocam,
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "tile_open_chamera",
                        onClick = { onSelectWorkbench(WorkbenchMode.CHAMERA) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Speed Dial Targets
                Text(
                    text = "Quick-Launch QA & Audit Targets",
                    style = MaterialTheme.typography.titleMedium
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bookmarks.forEach { bm ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (bm.url.contains("%d/testlab")) onOpenTestLab() else onOpenUrl(bm.url)
                                }
                                .testTag("speed_dial_${bm.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (bm.url.contains("%d/testlab")) "http://127.0.0.1/testlab (Built-in Secure Context)" else bm.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                AssistChip(
                                    onClick = {
                                        if (bm.url.contains("%d/testlab")) onOpenTestLab() else onOpenUrl(bm.url)
                                    },
                                    label = { Text(bm.category, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkbenchLaunchTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
