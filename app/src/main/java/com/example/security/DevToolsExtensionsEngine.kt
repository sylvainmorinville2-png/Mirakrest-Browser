package com.example.security

import com.example.model.NetworkLogEntry
import com.example.model.SourceScriptEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ReactComponentNode(
    val id: String,
    val name: String,
    val depth: Int,
    val keyLabel: String = "",
    val propsSummary: String = "{}",
    val hooksOrStateSummary: String = "",
    val domTag: String = "",
    val domSelector: String = ""
)

data class ReduxActionEntry(
    val id: String,
    val index: Int,
    val actionType: String,
    val payloadPreview: String,
    val stateSnapshotJson: String,
    val timestampLabel: String
)

data class ReactReduxInspectorState(
    val reactDetected: Boolean = false,
    val reactVersion: String = "",
    val components: List<ReactComponentNode> = emptyList(),
    val reduxDetected: Boolean = false,
    val storeFlavor: String = "",
    val currentStateJson: String = "{}",
    val actions: List<ReduxActionEntry> = emptyList(),
    val activeActionIndex: Int = -1,
    val statusNote: String = "Tap Scan Page to inspect live React Fiber trees and Redux/State stores."
)

data class DetectedTechItem(
    val name: String,
    val category: String,
    val version: String = "",
    val confidence: Int = 100,
    val evidence: String
)

data class WappalyzerReport(
    val targetUrl: String = "",
    val technologies: List<DetectedTechItem> = emptyList(),
    val scannedAtMs: Long = 0L
)

data class OctotreeRepoCoords(
    val owner: String,
    val repo: String,
    val branch: String = ""
)

data class OctotreeEntry(
    val path: String,
    val name: String,
    val parentDir: String,
    val depth: Int,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val blobUrl: String,
    val rawUrl: String
)

data class OctotreeState(
    val owner: String = "",
    val repo: String = "",
    val branch: String = "main",
    val isLoading: Boolean = false,
    val entries: List<OctotreeEntry> = emptyList(),
    val previewPath: String = "",
    val previewContent: String = "",
    val truncated: Boolean = false,
    val statusMessage: String = "Open any github.com/owner/repo page or enter owner/repo to browse its code tree."
)

enum class WebDeveloperToolAction(val actionId: String, val label: String, val category: String, val isToggle: Boolean) {
    OUTLINE_BLOCKS("OUTLINE_BLOCKS", "Outline Block Elements", "CSS & Layout", true),
    OUTLINE_FLEX_GRID("OUTLINE_FLEX_GRID", "Highlight Flex & Grid", "CSS & Layout", true),
    OUTLINE_HEADINGS("OUTLINE_HEADINGS", "Outline Headings (H1-H6)", "CSS & Layout", true),
    TOGGLE_CSS("TOGGLE_CSS", "Disable All Stylesheets", "CSS & Layout", true),
    RELOAD_CSS("RELOAD_CSS", "Reload Linked CSS", "CSS & Layout", false),
    SHOW_IMAGE_ALT_DIMS("SHOW_IMAGE_ALT_DIMS", "Image Dimensions & Alt", "Images", true),
    TOGGLE_IMAGES("TOGGLE_IMAGES", "Hide Page Images", "Images", true),
    REVEAL_PASSWORDS("REVEAL_PASSWORDS", "Reveal Password Inputs", "Forms", true),
    ENABLE_FORM_FIELDS("ENABLE_FORM_FIELDS", "Unlock Disabled Inputs", "Forms", false),
    CLEAR_FORMS("CLEAR_FORMS", "Clear Form Fields", "Forms", false),
    INSPECT_DOCUMENT_META("INSPECT_DOCUMENT_META", "Audit SEO, Meta & Landmarks", "Info & SEO", false),
    RESET_ALL_OVERLAYS("RESET_ALL_OVERLAYS", "Reset All Overlays", "Reset", false)
}

data class WebDeveloperAuditState(
    val activeToggles: Set<String> = emptySet(),
    val metaSummaryLines: List<String> = emptyList(),
    val lastActionSummary: String = "Select any Web Developer tool below to inspect or mutate the live viewport."
)

data class JsonTreeNode(
    val path: String,
    val key: String,
    val typeLabel: String,
    val valuePreview: String,
    val childCount: Int = 0,
    val depth: Int = 0,
    val isExpandable: Boolean = false,
    val parentPath: String = "",
    val rawCopyValue: String = ""
)

object DevToolsExtensionsEngine {

    // =========================================================================
    // 1. REACT & REDUX DEVTOOLS PARSER
    // =========================================================================
    fun parseReactReduxTelemetry(msg: JSONObject): ReactReduxInspectorState {
        val comps = mutableListOf<ReactComponentNode>()
        val compArr = msg.optJSONArray("components") ?: JSONArray()
        for (i in 0 until compArr.length()) {
            val c = compArr.optJSONObject(i) ?: continue
            comps += ReactComponentNode(
                id = c.optString("id", "node_$i"),
                name = c.optString("name", "Anonymous"),
                depth = c.optInt("depth", 0).coerceIn(0, 24),
                keyLabel = c.optString("key", ""),
                propsSummary = c.optString("props", "{}"),
                hooksOrStateSummary = c.optString("state", ""),
                domTag = c.optString("domTag", ""),
                domSelector = c.optString("domSelector", "")
            )
        }

        val acts = mutableListOf<ReduxActionEntry>()
        val actArr = msg.optJSONArray("actions") ?: JSONArray()
        for (i in 0 until actArr.length()) {
            val a = actArr.optJSONObject(i) ?: continue
            acts += ReduxActionEntry(
                id = a.optString("id", "act_$i"),
                index = a.optInt("index", i),
                actionType = a.optString("actionType", "@@INIT"),
                payloadPreview = a.optString("payload", "{}"),
                stateSnapshotJson = a.optString("stateSnapshot", "{}"),
                timestampLabel = a.optString("time", "")
            )
        }

        val reactDetected = msg.optBoolean("reactDetected", comps.isNotEmpty())
        val reduxDetected = msg.optBoolean("reduxDetected", acts.isNotEmpty())
        return ReactReduxInspectorState(
            reactDetected = reactDetected,
            reactVersion = msg.optString("reactVersion", ""),
            components = comps,
            reduxDetected = reduxDetected,
            storeFlavor = msg.optString("storeFlavor", if (reduxDetected) "Redux Store" else ""),
            currentStateJson = msg.optString("currentState", "{}"),
            actions = acts,
            activeActionIndex = msg.optInt("activeActionIndex", acts.lastIndex),
            statusNote = msg.optString(
                "statusNote",
                buildString {
                    append(if (reactDetected) "React (${comps.size} components)" else "No React root detected")
                    append(" • ")
                    append(if (reduxDetected) "Store (${acts.size} actions)" else "No Redux store hooked")
                }
            )
        )
    }

    // =========================================================================
    // 2. WAPPALYZER TECHNOLOGY FINGERPRINTER (HEADERS + SCRIPTS + DOM SIGNALS)
    // =========================================================================
    fun analyzeWappalyzerStack(
        targetUrl: String,
        mainFrameHeaders: Map<String, String>,
        networkLogs: List<NetworkLogEntry>,
        sourceScripts: List<SourceScriptEntry>,
        domTechSignals: List<DetectedTechItem> = emptyList()
    ): WappalyzerReport {
        val found = linkedMapOf<String, DetectedTechItem>()
        fun register(name: String, category: String, version: String = "", confidence: Int = 95, evidence: String) {
            val existing = found[name]
            if (existing == null || (existing.version.isBlank() && version.isNotBlank()) || confidence > existing.confidence) {
                found[name] = DetectedTechItem(
                    name = name,
                    category = category,
                    version = version,
                    confidence = confidence.coerceIn(50, 100),
                    evidence = evidence
                )
            }
        }

        domTechSignals.forEach { sig ->
            register(sig.name, sig.category, sig.version, sig.confidence, sig.evidence)
        }

        val mergedHeaders = linkedMapOf<String, String>()
        mainFrameHeaders.forEach { (k, v) -> mergedHeaders[k.lowercase(Locale.US)] = v }
        networkLogs.take(40).forEach { entry ->
            entry.responseHeaders.forEach { (k, v) ->
                val lk = k.lowercase(Locale.US)
                if (lk !in mergedHeaders) mergedHeaders[lk] = v
            }
        }

        val serverHdr = mergedHeaders["server"].orEmpty()
        val poweredBy = mergedHeaders["x-powered-by"].orEmpty()
        val setCookie = mergedHeaders["set-cookie"].orEmpty()

        if (serverHdr.contains("cloudflare", ignoreCase = true) || "cf-ray" in mergedHeaders) {
            register("Cloudflare", "CDN / WAF", confidence = 100, evidence = "Header: CF-Ray / Server: cloudflare")
        }
        if (serverHdr.contains("Akamai", ignoreCase = true) || mergedHeaders.keys.any { it.startsWith("x-akamai") }) {
            register("Akamai", "CDN / Edge", confidence = 100, evidence = "Header: Akamai Edge")
        }
        if ("x-vercel-id" in mergedHeaders || serverHdr.equals("Vercel", ignoreCase = true)) {
            register("Vercel", "PaaS / Edge Hosting", confidence = 100, evidence = "Header: x-vercel-id")
        }
        if ("x-amz-cf-id" in mergedHeaders || mergedHeaders["via"].orEmpty().contains("cloudfront", ignoreCase = true)) {
            register("Amazon CloudFront", "CDN", confidence = 100, evidence = "Header: CloudFront")
        }
        if ("x-served-by" in mergedHeaders && mergedHeaders["x-timer"] != null) {
            register("Fastly", "CDN", confidence = 95, evidence = "Header: x-served-by + x-timer")
        }
        Regex("nginx(?:/([0-9.]+))?", RegexOption.IGNORE_CASE).find(serverHdr)?.let { m ->
            register("Nginx", "Web Server", version = m.groupValues.getOrElse(1) { "" }, confidence = 100, evidence = "Server: $serverHdr")
        }
        Regex("apache(?:/([0-9.]+))?", RegexOption.IGNORE_CASE).find(serverHdr)?.let { m ->
            register("Apache HTTP Server", "Web Server", version = m.groupValues.getOrElse(1) { "" }, confidence = 100, evidence = "Server: $serverHdr")
        }
        if (serverHdr.contains("PostgREST", ignoreCase = true) || "content-profile" in mergedHeaders) {
            val ver = Regex("PostgREST/([0-9.]+)", RegexOption.IGNORE_CASE).find(serverHdr)?.groupValues?.getOrElse(1) { "" }.orEmpty()
            register("PostgREST", "Backend / Database API", version = ver, confidence = 100, evidence = "Header: PostgREST / Content-Profile")
            register("PostgreSQL", "Database", confidence = 95, evidence = "Backed by PostgREST API")
        }
        if (mergedHeaders["x-cache-engine"].orEmpty().contains("redis", ignoreCase = true)) {
            register("Redis", "Cache / In-Memory DB", confidence = 98, evidence = "Header: X-Cache-Engine: redis")
        }
        if (poweredBy.contains("Express", ignoreCase = true)) {
            register("Express", "Backend Framework", confidence = 100, evidence = "X-Powered-By: Express")
            register("Node.js", "Runtime", confidence = 95, evidence = "Implied by Express")
        }
        if (poweredBy.contains("Next.js", ignoreCase = true)) {
            register("Next.js", "SSR Web Framework", confidence = 100, evidence = "X-Powered-By: Next.js")
            register("React", "JavaScript UI Library", confidence = 98, evidence = "Implied by Next.js")
        }
        Regex("PHP/([0-9.]+)", RegexOption.IGNORE_CASE).find(poweredBy)?.let { m ->
            register("PHP", "Programming Language", version = m.groupValues[1], confidence = 100, evidence = "X-Powered-By: $poweredBy")
        }
        if (setCookie.contains("PHPSESSID", ignoreCase = true)) {
            register("PHP", "Programming Language", confidence = 95, evidence = "Cookie: PHPSESSID")
        }
        if (setCookie.contains("laravel_session", ignoreCase = true)) {
            register("Laravel", "Web Framework", confidence = 100, evidence = "Cookie: laravel_session")
        }
        if (setCookie.contains("csrftoken", ignoreCase = true) && setCookie.contains("sessionid", ignoreCase = true)) {
            register("Django", "Web Framework", confidence = 90, evidence = "Cookies: csrftoken + sessionid")
        }

        val allUrls = (sourceScripts.map { it.url } + networkLogs.map { it.url }).distinct()
        allUrls.forEach { u ->
            val lu = u.lowercase(Locale.US)
            when {
                "/_next/static/" in lu -> {
                    register("Next.js", "SSR Web Framework", confidence = 100, evidence = "Asset path: /_next/static/")
                    register("React", "JavaScript UI Library", confidence = 98, evidence = "Next.js bundle")
                }
                "/_nuxt/" in lu -> {
                    register("Nuxt.js", "SSR Web Framework", confidence = 100, evidence = "Asset path: /_nuxt/")
                    register("Vue.js", "JavaScript UI Framework", confidence = 98, evidence = "Nuxt bundle")
                }
                "react" in lu && (lu.endsWith(".js") || "react-dom" in lu) ->
                    register("React", "JavaScript UI Library", confidence = 95, evidence = "Script URL: ${u.takeLast(48)}")
                "redux" in lu && lu.endsWith(".js") ->
                    register("Redux", "State Management", confidence = 95, evidence = "Script URL: ${u.takeLast(48)}")
                "vue" in lu && (lu.contains("vue.") || lu.contains("/vue@")) ->
                    register("Vue.js", "JavaScript UI Framework", confidence = 95, evidence = "Script URL: ${u.takeLast(48)}")
                "jquery" in lu -> {
                    val v = Regex("jquery[-.]([0-9.]+)").find(lu)?.groupValues?.getOrElse(1) { "" }.orEmpty()
                    register("jQuery", "JavaScript Library", version = v, confidence = 98, evidence = "Script URL: ${u.takeLast(48)}")
                }
                "tailwind" in lu ->
                    register("Tailwind CSS", "CSS Framework", confidence = 95, evidence = "Asset URL: tailwind")
                "bootstrap" in lu -> {
                    val v = Regex("bootstrap[@/-]([0-9.]+)").find(lu)?.groupValues?.getOrElse(1) { "" }.orEmpty()
                    register("Bootstrap", "CSS Framework", version = v, confidence = 95, evidence = "Asset URL: bootstrap")
                }
                "/wp-content/" in lu || "/wp-includes/" in lu ->
                    register("WordPress", "CMS", confidence = 100, evidence = "Asset path: /wp-content/")
                "cdn.shopify.com" in lu ->
                    register("Shopify", "Ecommerce", confidence = 100, evidence = "CDN: cdn.shopify.com")
                "googletagmanager.com" in lu || "google-analytics.com" in lu ->
                    register("Google Tag Manager / Analytics", "Analytics", confidence = 100, evidence = "Script: googletagmanager")
                "js.stripe.com" in lu ->
                    register("Stripe", "Payment Processor", confidence = 100, evidence = "Script: js.stripe.com")
                "sentry.io" in lu || "browser.sentry-cdn.com" in lu ->
                    register("Sentry", "Error Tracking", confidence = 100, evidence = "Sentry SDK / ingest")
                "/graphql" in lu ->
                    register("GraphQL", "Query Language / API", confidence = 96, evidence = "Endpoint: /graphql")
                ".map" in lu || sourceScripts.any { it.sourceMapUrl.isNotBlank() } ->
                    register("SourceMap v3 Bundle", "Build Tooling", confidence = 92, evidence = "Detected JS SourceMap metadata")
            }
        }

        if (networkLogs.any { it.isGraphQl }) {
            register("GraphQL", "Query Language / API", confidence = 100, evidence = "Captured GraphQL operation traffic")
        }

        return WappalyzerReport(
            targetUrl = targetUrl,
            technologies = found.values.sortedWith(compareBy({ it.category }, { it.name })),
            scannedAtMs = System.currentTimeMillis()
        )
    }

    fun parseDomWappalyzerSignals(arr: JSONArray?): List<DetectedTechItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DetectedTechItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isBlank()) continue
            list += DetectedTechItem(
                name = name,
                category = o.optString("category", "Web Technology"),
                version = o.optString("version", ""),
                confidence = o.optInt("confidence", 100),
                evidence = o.optString("evidence", "DOM signature")
            )
        }
        return list
    }

    // =========================================================================
    // 3. OCTOTREE — GITHUB REPOSITORY CODE TREE EXPLORER
    // =========================================================================
    fun parseGitHubRepoCoords(rawUrlOrSlug: String): OctotreeRepoCoords? {
        val trimmed = rawUrlOrSlug.trim()
        if (trimmed.isBlank()) return null

        // Direct "owner/repo" or "owner/repo@branch" shorthand
        if (!trimmed.contains("://") && !trimmed.startsWith("github.com", ignoreCase = true)) {
            val branchPart = trimmed.substringAfter("@", "")
            val slug = trimmed.substringBefore("@").trim('/')
            val segs = slug.split("/").filter { it.isNotBlank() }
            if (segs.size >= 2) {
                return OctotreeRepoCoords(
                    owner = segs[0],
                    repo = segs[1].removeSuffix(".git"),
                    branch = branchPart
                )
            }
            return null
        }

        return runCatching {
            val normalized = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            val u = URL(normalized)
            val host = u.host.lowercase(Locale.US)
            if (host != "github.com" && host != "www.github.com") return null
            val segs = u.path.split("/").filter { it.isNotBlank() }
            if (segs.size < 2) return null
            val reserved = setOf("features", "marketplace", "explore", "topics", "Trending", "collections", "events", "sponsors", "login", "signup", "settings", "orgs", "users", "search")
            if (segs[0] in reserved) return null
            val owner = segs[0]
            val repo = segs[1].removeSuffix(".git")
            val branch = if (segs.size >= 4 && (segs[2] == "tree" || segs[2] == "blob")) segs[3] else ""
            OctotreeRepoCoords(owner = owner, repo = repo, branch = branch)
        }.getOrNull()
    }

    suspend fun fetchOctotreeRepository(
        owner: String,
        repo: String,
        branchOverride: String = ""
    ): OctotreeState = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().trim('/')
        val cleanRepo = repo.trim().trim('/').removeSuffix(".git")
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext OctotreeState(
                statusMessage = "Enter a valid GitHub repository in owner/repo format."
            )
        }

        try {
            var resolvedBranch = branchOverride.trim()
            if (resolvedBranch.isBlank()) {
                val metaConn = (URL("https://api.github.com/repos/$cleanOwner/$cleanRepo").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Mirakest-Octotree-Inspector/1.0")
                }
                val metaCode = metaConn.responseCode
                if (metaCode in 200..299) {
                    val metaJson = JSONObject(metaConn.inputStream.bufferedReader().use { it.readText() })
                    resolvedBranch = metaJson.optString("default_branch", "main")
                } else {
                    resolvedBranch = "main"
                }
                metaConn.disconnect()
            }

            val treeUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/git/trees/$resolvedBranch?recursive=1"
            val conn = (URL(treeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 9000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Mirakest-Octotree-Inspector/1.0")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty() }.getOrDefault("")
                conn.disconnect()
                return@withContext OctotreeState(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    branch = resolvedBranch,
                    statusMessage = "GitHub API returned HTTP $code for $cleanOwner/$cleanRepo ($resolvedBranch). ${errBody.take(120)}"
                )
            }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            parseGitHubTreeJson(cleanOwner, cleanRepo, resolvedBranch, raw)
        } catch (e: Exception) {
            OctotreeState(
                owner = cleanOwner,
                repo = cleanRepo,
                branch = branchOverride.ifBlank { "main" },
                statusMessage = "Octotree network error: ${e.message ?: "Unable to reach api.github.com"}"
            )
        }
    }

    fun parseGitHubTreeJson(
        owner: String,
        repo: String,
        branch: String,
        rawTreeJson: String
    ): OctotreeState {
        val root = JSONObject(rawTreeJson)
        val treeArr = root.optJSONArray("tree") ?: JSONArray()
        val truncated = root.optBoolean("truncated", false)
        val parsed = mutableListOf<OctotreeEntry>()

        for (i in 0 until treeArr.length().coerceAtMost(2500)) {
            val item = treeArr.optJSONObject(i) ?: continue
            val path = item.optString("path").trim()
            if (path.isBlank()) continue
            val type = item.optString("type")
            val isDir = type == "tree"
            val segments = path.split("/")
            val name = segments.last()
            val parent = if (segments.size > 1) segments.dropLast(1).joinToString("/") else ""
            val blobUrl = if (isDir) {
                "https://github.com/$owner/$repo/tree/$branch/$path"
            } else {
                "https://github.com/$owner/$repo/blob/$branch/$path"
            }
            val rawUrl = if (isDir) "" else "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
            parsed += OctotreeEntry(
                path = path,
                name = name,
                parentDir = parent,
                depth = (segments.size - 1).coerceAtLeast(0),
                isDirectory = isDir,
                sizeBytes = item.optLong("size", 0L),
                blobUrl = blobUrl,
                rawUrl = rawUrl
            )
        }

        // Sort hierarchically so directories appear before files within each parent directory
        val sorted = buildHierarchicalOrder(parsed)
        return OctotreeState(
            owner = owner,
            repo = repo,
            branch = branch,
            isLoading = false,
            entries = sorted,
            truncated = truncated,
            statusMessage = "Loaded ${sorted.count { it.isDirectory }} folders and ${sorted.count { !it.isDirectory }} files from $owner/$repo@$branch"
        )
    }

    private fun buildHierarchicalOrder(entries: List<OctotreeEntry>): List<OctotreeEntry> {
        val byParent = entries.groupBy { it.parentDir }
        val ordered = mutableListOf<OctotreeEntry>()
        fun visit(parent: String) {
            val children = byParent[parent].orEmpty()
                .sortedWith(compareBy<OctotreeEntry> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
            for (child in children) {
                ordered += child
                if (child.isDirectory) {
                    visit(child.path)
                }
            }
        }
        visit("")
        return ordered
    }

    suspend fun fetchRawGitHubFilePreview(rawUrl: String): String = withContext(Dispatchers.IO) {
        if (rawUrl.isBlank()) return@withContext ""
        runCatching {
            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mirakest-Octotree-Inspector/1.0")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            if (text.length > 12_000) text.take(12_000) + "\n\n/* … truncated (${text.length} chars total) … */" else text
        }.getOrElse { err ->
            "// Failed to load raw preview: ${err.message}"
        }
    }

    // =========================================================================
    // 4. JSON VIEWER — FORMATTER, MINIFIER & COLLAPSIBLE JSONPATH TREE
    // =========================================================================
    fun prettifyJson(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty" }
        val parsed = JSONTokener(trimmed).nextValue()
        when (parsed) {
            is JSONObject -> parsed.toString(2)
            is JSONArray -> parsed.toString(2)
            else -> parsed.toString()
        }
    }

    fun minifyJson(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty" }
        val parsed = JSONTokener(trimmed).nextValue()
        when (parsed) {
            is JSONObject -> parsed.toString()
            is JSONArray -> parsed.toString()
            else -> JSONObject.quote(parsed.toString())
        }
    }

    fun parseJsonTree(raw: String, maxNodes: Int = 800): Result<List<JsonTreeNode>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Enter or capture JSON to view tree" }
        val rootVal = JSONTokener(trimmed).nextValue()
        val nodes = mutableListOf<JsonTreeNode>()

        fun walk(value: Any?, key: String, path: String, parentPath: String, depth: Int) {
            if (nodes.size >= maxNodes) return
            when (value) {
                is JSONObject -> {
                    val names = value.keys().asSequence().toList()
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "OBJECT",
                        valuePreview = "{${names.size} keys}",
                        childCount = names.size,
                        depth = depth,
                        isExpandable = names.isNotEmpty(),
                        parentPath = parentPath,
                        rawCopyValue = value.toString(2)
                    )
                    for (childKey in names) {
                        val childPath = if (childKey.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*"))) {
                            "$path.$childKey"
                        } else {
                            "$path[\"${childKey.replace("\"", "\\\"")}\"]"
                        }
                        walk(value.opt(childKey), childKey, childPath, path, depth + 1)
                    }
                }

                is JSONArray -> {
                    val len = value.length()
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "ARRAY",
                        valuePreview = "[$len items]",
                        childCount = len,
                        depth = depth,
                        isExpandable = len > 0,
                        parentPath = parentPath,
                        rawCopyValue = value.toString(2)
                    )
                    for (idx in 0 until len) {
                        val childPath = "$path[$idx]"
                        walk(value.opt(idx), "[$idx]", childPath, path, depth + 1)
                    }
                }

                null, JSONObject.NULL -> {
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "NULL",
                        valuePreview = "null",
                        depth = depth,
                        parentPath = parentPath,
                        rawCopyValue = "null"
                    )
                }

                is Boolean -> {
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "BOOL",
                        valuePreview = value.toString(),
                        depth = depth,
                        parentPath = parentPath,
                        rawCopyValue = value.toString()
                    )
                }

                is Number -> {
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "NUM",
                        valuePreview = value.toString(),
                        depth = depth,
                        parentPath = parentPath,
                        rawCopyValue = value.toString()
                    )
                }

                else -> {
                    val str = value.toString()
                    val preview = if (str.length > 140) "\"${str.take(140)}…\"" else "\"$str\""
                    nodes += JsonTreeNode(
                        path = path,
                        key = key,
                        typeLabel = "STR",
                        valuePreview = preview,
                        depth = depth,
                        parentPath = parentPath,
                        rawCopyValue = str
                    )
                }
            }
        }

        walk(rootVal, "$", "$", "", 0)
        nodes
    }
}
