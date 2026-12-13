package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import com.example.model.*
import com.example.security.*
import com.example.ui.theme.MonoFontFamily

@Composable
fun DevToolsPanel(
    isPickerActive: Boolean,
    selectedElement: DomElementSummary,
    consoleLogs: List<ConsoleLogEntry>,
    userscripts: List<UserscriptEntity>,
    networkLogs: List<NetworkLogEntry>,
    wsAndGraphQlFrames: List<WsFrameEntry>,
    tracerEvents: List<PostMessageEntry>,
    sourceScripts: List<SourceScriptEntry>,
    beautifiedCodePreview: String,
    unpackedSourceMap: SourceMapInspectionResult?,
    storageSnapshot: StorageSnapshot,
    activeTabUrl: String = "",
    reactReduxState: ReactReduxInspectorState = ReactReduxInspectorState(),
    wappalyzerReport: WappalyzerReport = WappalyzerReport(),
    octotreeState: OctotreeState = OctotreeState(),
    webDeveloperState: WebDeveloperAuditState = WebDeveloperAuditState(),
    jsonViewerRawText: String = "{\n  \"mirakest\": \"ready\",\n  \"extensions\": [\"React\", \"Redux\", \"Wappalyzer\", \"Octotree\", \"WebDeveloper\", \"JsonViewer\"]\n}",
    onTogglePicker: (Boolean) -> Unit,
    onUpdateDomStyle: (String, String, String, String) -> Unit,
    onEvalJs: (String) -> Unit,
    onClearConsole: () -> Unit,
    onToggleUserscript: (UserscriptEntity) -> Unit,
    onAddUserscript: (String, String) -> Unit,
    onClearNetwork: () -> Unit,
    onSendToRepeater: (NetworkLogEntry) -> Unit,
    onRefreshSources: () -> Unit,
    onDeMinifyScript: (SourceScriptEntry) -> Unit,
    onRefreshStorage: () -> Unit,
    onMutateStorage: (String, String, String, String) -> Unit,
    onScanReactAndRedux: () -> Unit = {},
    onHighlightDomSelector: (String) -> Unit = {},
    onReduxTimeTravelJump: (Int) -> Unit = {},
    onReduxDispatchAction: (String) -> Unit = {},
    onRunWappalyzer: () -> Unit = {},
    onLoadOctotreeRepo: (String, String) -> Unit = { _, _ -> },
    onPreviewOctotreeFile: (OctotreeEntry) -> Unit = {},
    onOpenUrlInTab: (String) -> Unit = {},
    onRunWebDeveloperTool: (WebDeveloperToolAction) -> Unit = {},
    onUpdateJsonViewerText: (String) -> Unit = {},
    onExtractPageJson: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableIntStateOf(0) }
    val tabLabels = listOf(
        "Elements",
        "Console (${consoleLogs.size})",
        "Network (${networkLogs.size})",
        "WS/GraphQL (${wsAndGraphQlFrames.size})",
        "Tracer (${tracerEvents.size})",
        "Sources/.map (${sourceScripts.size})",
        "Storage",
        "React & Redux",
        "Wappalyzer (${wappalyzerReport.technologies.size})",
        "Octotree",
        "Web Developer",
        "JSON Viewer"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("devtools_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabLabels.forEachIndexed { idx, title ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(title) },
                    modifier = Modifier.testTag("devtools_tab_$idx")
                )
            }
        }

        when (activeTab) {
            // 0. Touch-to-Pick DOM & CSS Box Inspector
            0 -> {
                var cssProp by remember { mutableStateOf("outline") }
                var cssVal by remember { mutableStateOf("2px solid #06B6D4") }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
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
                                Text("Touch-to-Select DOM Element Picker", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tap any element on the page above to inspect its box model & styles",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isPickerActive,
                                onCheckedChange = onTogglePicker,
                                modifier = Modifier.testTag("dom_picker_toggle")
                            )
                        }
                    }

                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "<${selectedElement.tagName.lowercase()}>  ${selectedElement.selector}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Size: ${selectedElement.dimensions}  •  ${selectedElement.boxModelSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (selectedElement.attributes.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Attributes: " + selectedElement.attributes.entries.joinToString(" ") { "${it.key}=\"${it.value}\"" },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                selectedElement.computedStyles.entries.take(8).forEach { (k, v) ->
                                    Text(
                                        text = "$k: $v;",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text("Live Inline CSS Mutation", style = MaterialTheme.typography.titleSmall)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = cssProp,
                                onValueChange = { cssProp = it },
                                label = { Text("Style Prop") },
                                singleLine = true,
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = cssVal,
                                onValueChange = { cssVal = it },
                                label = { Text("CSS Value") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { onUpdateDomStyle(cssProp, cssVal, "", "") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Apply Style to Selected Element")
                        }
                    }
                }
            }

            // 1. JS Console REPL & Userscripts
            1 -> {
                var replInput by remember { mutableStateOf("") }
                var showUserscripts by remember { mutableStateOf(false) }
                var newScriptName by remember { mutableStateOf("") }
                var newScriptCode by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showUserscripts,
                            onClick = { showUserscripts = !showUserscripts },
                            label = { Text(if (showUserscripts) "Back to Console" else "Userscripts (${userscripts.size})") }
                        )
                        TextButton(onClick = onClearConsole, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Clear")
                        }
                    }

                    if (showUserscripts) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(userscripts, key = { it.id }) { sc ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sc.name, style = MaterialTheme.typography.titleSmall)
                                            Text(sc.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(
                                            onClick = { onEvalJs(sc.code) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Run userscript now", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        Switch(checked = sc.enabled, onCheckedChange = { onToggleUserscript(sc) })
                                    }
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = newScriptName,
                                    onValueChange = { newScriptName = it },
                                    label = { Text("New Snippet Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = newScriptCode,
                                    onValueChange = { newScriptCode = it },
                                    label = { Text("JavaScript Code") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        onAddUserscript(newScriptName, newScriptCode)
                                        newScriptName = ""
                                        newScriptCode = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Save Userscript")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(consoleLogs, key = { it.id }) { log ->
                                val tint = when (log.level) {
                                    "ERROR" -> MaterialTheme.colorScheme.error
                                    "WARN" -> MaterialTheme.colorScheme.tertiary
                                    "REPL" -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "[${log.level}] ${log.message}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tint,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = replInput,
                                onValueChange = { replInput = it },
                                placeholder = { Text("Evaluate JS in page…") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("console_repl_input")
                            )
                            Button(
                                onClick = {
                                    onEvalJs(replInput)
                                    replInput = ""
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("console_repl_run")
                            ) {
                                Text("Run")
                            }
                        }
                    }
                }
            }

            // 2. Network Waterfall + cURL / fetch / HAR Exporter
            2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val har = NetworkLogEntry.exportHarJson(networkLogs)
                                clipboard.setText(AnnotatedString(har))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("export_har_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy HAR 1.2")
                        }
                        TextButton(onClick = onClearNetwork, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Clear")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(networkLogs, key = { it.id }) { item ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.method} [${item.statusCode}] • ${item.durationMs}ms",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (item.statusCode in 200..299) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (item.isGraphQl) "GRAPHQL" else item.resourceType.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            onClick = { clipboard.setText(AnnotatedString(item.toCurlCommand())) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Copy cURL")
                                        }
                                        TextButton(
                                            onClick = { clipboard.setText(AnnotatedString(item.toFetchSnippet())) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Copy fetch()")
                                        }
                                        TextButton(
                                            onClick = { onSendToRepeater(item) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("To Repeater")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. WebSocket, SSE & GraphQL Live Frame Debugger
            3 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (wsAndGraphQlFrames.isEmpty()) {
                        item {
                            Text(
                                "No WebSocket, SSE, or GraphQL frames captured yet. Try 'Send GraphQL Query' in Test Lab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 18.dp)
                            )
                        }
                    }
                    items(wsAndGraphQlFrames, key = { it.id }) { fr ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "[${fr.protocol}] ${fr.endpoint}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(text = fr.payload, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 4. Cross-Origin postMessage & DOM Mutation Tracer
            4 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (tracerEvents.isEmpty()) {
                        item {
                            Text(
                                "Waiting for window.postMessage or DOM MutationObserver events…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 18.dp)
                            )
                        }
                    }
                    items(tracerEvents, key = { it.id }) { ev ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${ev.eventType} • Origin: ${ev.origin}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(text = ev.payloadPreview, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 5. Mobile AST JS De-Minifier & Source-Map v3 Unpacker
            5 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Loaded Scripts & SourceMaps", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onRefreshSources, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Scan Page")
                            }
                        }
                    }

                    items(sourceScripts, key = { it.id }) { sc ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(sc.url, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (sc.sourceMapUrl.isNotBlank()) {
                                    Text(
                                        text = "SourceMap Detected: ${sc.sourceMapUrl}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TextButton(
                                    onClick = { onDeMinifyScript(sc) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (sc.sourceMapUrl.isNotBlank()) "De-Minify & Unpack .map" else "AST Pretty-Print JS")
                                }
                            }
                        }
                    }

                    if (unpackedSourceMap != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Unpacked SourceMap v${unpackedSourceMap.version}: ${unpackedSourceMap.file} (${unpackedSourceMap.unpackedFiles.size} original files)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    unpackedSourceMap.unpackedFiles.forEach { uf ->
                                        Spacer(Modifier.height(6.dp))
                                        Text(uf.path, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                        Text(uf.content, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    if (beautifiedCodePreview.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Beautified JS Output:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(beautifiedCodePreview.take(4000), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // 6. Storage & Application State Manager
            6 -> {
                var newKey by remember { mutableStateOf("") }
                var newVal by remember { mutableStateOf("") }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Origin: ${storageSnapshot.origin.ifBlank { "Current Page" }}", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onRefreshStorage, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Refresh")
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = newKey,
                                onValueChange = { newKey = it },
                                label = { Text("localStorage Key") },
                                singleLine = true,
                                modifier = Modifier.weight(0.45f)
                            )
                            OutlinedTextField(
                                value = newVal,
                                onValueChange = { newVal = it },
                                label = { Text("Value") },
                                singleLine = true,
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (newKey.isNotBlank()) {
                                        onMutateStorage("localStorage", "SET", newKey, newVal)
                                        newKey = ""
                                        newVal = ""
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Set Key")
                            }
                            OutlinedButton(
                                onClick = { onMutateStorage("localStorage", "CLEAR", "", "") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Clear localStorage")
                            }
                        }
                    }

                    item {
                        StorageMapCard("Cookies (${storageSnapshot.cookies.size})", storageSnapshot.cookies) { k ->
                            onMutateStorage("cookies", "DELETE", k, "")
                        }
                    }
                    item {
                        StorageMapCard("LocalStorage (${storageSnapshot.localStorage.size})", storageSnapshot.localStorage) { k ->
                            onMutateStorage("localStorage", "DELETE", k, "")
                        }
                    }
                    item {
                        StorageMapCard("SessionStorage (${storageSnapshot.sessionStorage.size})", storageSnapshot.sessionStorage) { k ->
                            onMutateStorage("sessionStorage", "DELETE", k, "")
                        }
                    }
                    item {
                        Text(
                            text = "IndexedDB: ${storageSnapshot.indexedDbDatabases.joinToString().ifBlank { "None" }}\nCache API: ${storageSnapshot.cacheKeys.joinToString().ifBlank { "None" }}\nServiceWorkers: ${storageSnapshot.serviceWorkers.joinToString().ifBlank { "None" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            7 -> DevToolsReactReduxTab(
                state = reactReduxState,
                onScanReactAndRedux = onScanReactAndRedux,
                onHighlightSelector = onHighlightDomSelector,
                onReduxTimeTravelJump = onReduxTimeTravelJump,
                onReduxDispatchAction = onReduxDispatchAction
            )

            8 -> DevToolsWappalyzerTab(
                report = wappalyzerReport,
                onRunWappalyzer = onRunWappalyzer
            )

            9 -> DevToolsOctotreeTab(
                activeTabUrl = activeTabUrl,
                octotreeState = octotreeState,
                onLoadRepository = onLoadOctotreeRepo,
                onPreviewRawFile = onPreviewOctotreeFile,
                onOpenInTab = onOpenUrlInTab
            )

            10 -> DevToolsWebDeveloperTab(
                auditState = webDeveloperState,
                onRunToolAction = onRunWebDeveloperTool
            )

            11 -> DevToolsJsonViewerTab(
                rawJsonInput = jsonViewerRawText,
                networkLogs = networkLogs,
                onUpdateJsonInput = onUpdateJsonViewerText,
                onExtractFromPage = onExtractPageJson
            )
        }
    }
}

@Composable
private fun StorageMapCard(
    title: String,
    entries: Map<String, String>,
    onDeleteKey: (String) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (entries.isEmpty()) {
                Text("Empty", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                entries.forEach { (k, v) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$k = $v",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { onDeleteKey(k) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Remove $k", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
