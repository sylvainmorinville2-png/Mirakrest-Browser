package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.NetworkLogEntry
import com.example.security.*
import com.example.ui.theme.MonoFontFamily

@Composable
fun DevToolsReactReduxTab(
    state: ReactReduxInspectorState,
    onScanReactAndRedux: () -> Unit,
    onHighlightSelector: (String) -> Unit,
    onReduxTimeTravelJump: (Int) -> Unit,
    onReduxDispatchAction: (String) -> Unit
) {
    var actionJsonDraft by remember { mutableStateOf("""{"type":"INCREMENT","payload":1}""") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .testTag("devtools_react_redux_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "React Fiber & Redux Time-Travel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = state.statusNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onScanReactAndRedux,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("devtools_scan_react_redux_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan Page")
                        }
                    }
                }
            }
        }

        // React Component Hierarchy
        item {
            Text(
                text = "React Component Tree (${state.components.size})" +
                    if (state.reactVersion.isNotBlank()) " • v${state.reactVersion}" else "",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (state.components.isEmpty()) {
            item {
                Text(
                    text = "No React Fiber tree captured yet. Open a React application and tap Scan Page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.components, key = { it.id }) { comp ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (comp.depth * 8).coerceAtMost(48).dp)
                        .clickable(enabled = comp.domSelector.isNotBlank()) {
                            onHighlightSelector(comp.domSelector)
                        }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "<${comp.name}>" + if (comp.keyLabel.isNotBlank()) " key=\"${comp.keyLabel}\"" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            if (comp.domTag.isNotBlank()) {
                                Text(
                                    text = comp.domSelector.ifBlank { comp.domTag },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        if (comp.propsSummary.isNotBlank() && comp.propsSummary != "{}") {
                            Text(
                                text = "props: ${comp.propsSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (comp.hooksOrStateSummary.isNotBlank()) {
                            Text(
                                text = comp.hooksOrStateSummary,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Redux DevTools Time-Travel & Dispatcher
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Redux DevTools Time-Travel (${state.actions.size} snapshots)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = actionJsonDraft,
                    onValueChange = { actionJsonDraft = it },
                    label = { Text("Dispatch Action JSON") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devtools_redux_action_input")
                )
                Button(
                    onClick = { onReduxDispatchAction(actionJsonDraft) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("devtools_redux_dispatch_button")
                ) {
                    Text("Dispatch")
                }
            }
        }
        items(state.actions, key = { it.id }) { act ->
            val isCurrent = act.index == state.activeActionIndex
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${act.index} ${act.actionType} (${act.timestampLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { onReduxTimeTravelJump(act.index) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isCurrent) "Active" else "Jump Here")
                        }
                    }
                    Text(
                        text = "State: ${act.stateSnapshotJson}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun DevToolsWappalyzerTab(
    report: WappalyzerReport,
    onRunWappalyzer: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .testTag("devtools_wappalyzer_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wappalyzer Tech Stack (${report.technologies.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Identifies frameworks, SSR runtimes, CDNs, servers, CSS toolkits, analytics & databases",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onRunWappalyzer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("devtools_run_wappalyzer_button")
                ) {
                    Text("Analyze")
                }
            }
        }

        if (report.technologies.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        text = "Tap Analyze to fingerprint technologies on the current webpage from HTTP headers, asset bundles, and DOM globals.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else {
            items(report.technologies, key = { "${it.category}_${it.name}" }) { tech ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tech.name + if (tech.version.isNotBlank()) " v${tech.version}" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${tech.category} • ${tech.evidence}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${tech.confidence}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DevToolsOctotreeTab(
    activeTabUrl: String,
    octotreeState: OctotreeState,
    onLoadRepository: (String, String) -> Unit,
    onPreviewRawFile: (OctotreeEntry) -> Unit,
    onOpenInTab: (String) -> Unit
) {
    val autoCoords = remember(activeTabUrl) { DevToolsExtensionsEngine.parseGitHubRepoCoords(activeTabUrl) }
    var repoSlugDraft by remember(autoCoords, octotreeState.owner, octotreeState.repo) {
        mutableStateOf(
            when {
                autoCoords != null -> "${autoCoords.owner}/${autoCoords.repo}"
                octotreeState.owner.isNotBlank() -> "${octotreeState.owner}/${octotreeState.repo}"
                else -> "ovity/octotree"
            }
        )
    }
    var branchDraft by remember(autoCoords, octotreeState.branch) {
        mutableStateOf(autoCoords?.branch?.ifBlank { octotreeState.branch } ?: octotreeState.branch)
    }
    var fileFilter by remember { mutableStateOf("") }
    val collapsedDirs = remember { mutableStateMapOf<String, Boolean>() }

    val visibleEntries = remember(octotreeState.entries, fileFilter, collapsedDirs.toMap()) {
        octotreeState.entries.filter { entry ->
            if (fileFilter.isNotBlank()) {
                entry.path.contains(fileFilter.trim(), ignoreCase = true)
            } else {
                var p = entry.parentDir
                var hidden = false
                while (p.isNotEmpty()) {
                    if (collapsedDirs[p] == true) {
                        hidden = true
                        break
                    }
                    p = if (p.contains("/")) p.substringBeforeLast("/") else ""
                }
                !hidden
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .testTag("devtools_octotree_tab"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Text(
                text = "Octotree — GitHub Code Tree Browser",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = repoSlugDraft,
                    onValueChange = { repoSlugDraft = it },
                    label = { Text("owner/repo") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.55f)
                        .testTag("octotree_repo_input")
                )
                OutlinedTextField(
                    value = branchDraft,
                    onValueChange = { branchDraft = it },
                    label = { Text("Branch") },
                    singleLine = true,
                    modifier = Modifier.weight(0.25f)
                )
                Button(
                    onClick = { onLoadRepository(repoSlugDraft, branchDraft) },
                    enabled = !octotreeState.isLoading,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("octotree_load_button")
                ) {
                    Text(if (octotreeState.isLoading) "…" else "Load")
                }
            }
            Text(
                text = octotreeState.statusMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (octotreeState.entries.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = fileFilter,
                    onValueChange = { fileFilter = it },
                    label = { Text("Filter files & directories…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (octotreeState.previewContent.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Preview: ${octotreeState.previewPath}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = octotreeState.previewContent.take(3500),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }
        }

        items(visibleEntries, key = { it.path }) { entry ->
            val isCollapsed = collapsedDirs[entry.path] == true
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (entry.depth * 10).coerceAtMost(56).dp)
                    .clickable {
                        if (entry.isDirectory) {
                            collapsedDirs[entry.path] = !isCollapsed
                        } else {
                            onPreviewRawFile(entry)
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) {
                                if (isCollapsed) Icons.Default.Folder else Icons.Default.FolderOpen
                            } else Icons.Default.Description,
                            contentDescription = null,
                            tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (fileFilter.isNotBlank()) entry.path else entry.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { onOpenInTab(entry.blobUrl) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Open")
                    }
                }
            }
        }
    }
}

@Composable
fun DevToolsWebDeveloperTab(
    auditState: WebDeveloperAuditState,
    onRunToolAction: (WebDeveloperToolAction) -> Unit
) {
    val grouped = remember { WebDeveloperToolAction.entries.groupBy { it.category } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .testTag("devtools_web_developer_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Web Developer Live Page Toolkit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = auditState.lastActionSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        grouped.forEach { (category, actions) ->
            item(key = "webdev_cat_$category") {
                Text(category, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actions.forEach { act ->
                        val active = act.actionId in auditState.activeToggles
                        FilterChip(
                            selected = active,
                            onClick = { onRunToolAction(act) },
                            label = { Text(act.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("webdev_action_${act.actionId.lowercase()}")
                        )
                    }
                }
            }
        }

        if (auditState.metaSummaryLines.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Document SEO, Meta & Landmark Audit",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        auditState.metaSummaryLines.forEach { line ->
                            Text(line, style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DevToolsJsonViewerTab(
    rawJsonInput: String,
    networkLogs: List<NetworkLogEntry>,
    onUpdateJsonInput: (String) -> Unit,
    onExtractFromPage: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var showRawEditor by remember { mutableStateOf(false) }
    val collapsedPaths = remember { mutableStateMapOf<String, Boolean>() }

    val parseResult = remember(rawJsonInput) { DevToolsExtensionsEngine.parseJsonTree(rawJsonInput) }
    val allNodes = parseResult.getOrDefault(emptyList())
    val visibleNodes = remember(allNodes, searchQuery, collapsedPaths.toMap()) {
        allNodes.filter { node ->
            if (searchQuery.isNotBlank()) {
                node.path.contains(searchQuery, ignoreCase = true) ||
                    node.valuePreview.contains(searchQuery, ignoreCase = true)
            } else {
                var p = node.parentPath
                var hidden = false
                while (p.isNotEmpty()) {
                    if (collapsedPaths[p] == true) {
                        hidden = true
                        break
                    }
                    p = allNodes.firstOrNull { it.path == p }?.parentPath.orEmpty()
                }
                !hidden
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .testTag("devtools_json_viewer_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = onExtractFromPage,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("json_viewer_extract_page_button")
                ) {
                    Text("Capture Page JSON")
                }
                OutlinedButton(
                    onClick = {
                        DevToolsExtensionsEngine.prettifyJson(rawJsonInput).onSuccess(onUpdateJsonInput)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("json_viewer_prettify_button")
                ) {
                    Text("Prettify")
                }
                OutlinedButton(
                    onClick = {
                        DevToolsExtensionsEngine.minifyJson(rawJsonInput).onSuccess(onUpdateJsonInput)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("json_viewer_minify_button")
                ) {
                    Text("Minify")
                }
                FilterChip(
                    selected = showRawEditor,
                    onClick = { showRawEditor = !showRawEditor },
                    label = { Text(if (showRawEditor) "Tree View" else "Edit JSON") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(rawJsonInput)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Copy")
                }
            }
        }

        val jsonLogs = networkLogs.filter { it.mimeType.contains("json", true) || it.requestBody.trim().startsWith("{") }.take(5)
        if (jsonLogs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    jsonLogs.forEach { entry ->
                        AssistChip(
                            onClick = {
                                if (entry.requestBody.trim().startsWith("{") || entry.requestBody.trim().startsWith("[")) {
                                    onUpdateJsonInput(entry.requestBody)
                                }
                            },
                            label = { Text("${entry.method} ${entry.url.substringAfterLast('/').take(20)}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (showRawEditor) {
            item {
                OutlinedTextField(
                    value = rawJsonInput,
                    onValueChange = onUpdateJsonInput,
                    label = { Text("Raw JSON Document") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    minLines = 6,
                    maxLines = 14,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("json_viewer_raw_input")
                )
            }
        } else {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter JSONPath or value (e.g. $.data)…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (parseResult.isFailure) {
                item {
                    Text(
                        text = "Invalid JSON: ${parseResult.exceptionOrNull()?.message}. Switch to 'Edit JSON' or tap 'Capture Page JSON'.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                items(visibleNodes, key = { it.path }) { node ->
                    val collapsed = collapsedPaths[node.path] == true
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (node.depth * 10).coerceAtMost(60).dp)
                            .clickable {
                                if (node.isExpandable) {
                                    collapsedPaths[node.path] = !collapsed
                                } else {
                                    clipboard.setText(AnnotatedString(node.rawCopyValue))
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (node.isExpandable) (if (collapsed) "▶ " else "▼ ") else "• ") +
                                    "${node.key}: ${node.valuePreview}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(node.path)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(node.typeLabel, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
