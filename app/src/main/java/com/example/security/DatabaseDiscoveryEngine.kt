package com.example.security

import com.example.model.JsReconInventory
import com.example.model.NetworkLogEntry
import com.example.model.ScopeRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.Locale

enum class DetectedDatabaseFamily(
    val displayName: String,
    val category: String,
    val badge: String
) {
    POSTGRESQL("PostgreSQL / PostgREST / Supabase", "Relational SQL", "PGSQL"),
    MONGODB("MongoDB / Document Store", "Document NoSQL", "MONGO"),
    MYSQL_MARIADB("MySQL / MariaDB", "Relational SQL", "MYSQL"),
    REDIS("Redis / Upstash Cache & Session Store", "In-Memory KV", "REDIS"),
    ELASTICSEARCH("Elasticsearch / OpenSearch", "Search & Analytics", "ELASTIC"),
    FIREBASE_FIRESTORE("Firebase Firestore / Realtime DB", "Cloud Document DB", "FIREBASE"),
    SQLITE_LIBSQL("SQLite / Turso LibSQL / Edge D1", "Embedded / Edge SQL", "SQLITE"),
    GRAPHQL_DATA_LAYER("GraphQL Data Engine (Hasura / Prisma / Apollo)", "Graph / ORM Gateway", "GRAPHQL"),
    COUCHDB("Apache CouchDB / PouchDB", "Document Sync DB", "COUCH"),
    DYNAMODB("AWS DynamoDB", "Cloud Key-Value / Document", "DYNAMO")
}

data class DiscoveredBackendEndpoint(
    val url: String,
    val method: String,
    val statusCode: Int,
    val contentType: String,
    val source: String, // "PASSIVE_TRAFFIC", "JS_RECON", "SILENT_PROBE"
    val dbHints: List<String>
)

data class DetectedDatabaseRecord(
    val family: DetectedDatabaseFamily,
    val confidencePercent: Int,
    val detectedViaEndpoints: List<String>,
    val evidenceSignals: List<String>,
    val idSchemaPattern: String,
    val securityNote: String
)

data class DatabaseDiscoveryReport(
    val targetOrigin: String,
    val authorizedScopeVerified: Boolean,
    val probedPathCount: Int,
    val discoveredEndpoints: List<DiscoveredBackendEndpoint>,
    val detectedDatabases: List<DetectedDatabaseRecord>,
    val summary: String,
    val scannedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Authorized-Scope-locked, non-destructive Backend API & Database Discovery Engine.
 * Combines passive session network telemetry + JS Recon endpoints with silent, zero-exploit
 * GET/HEAD metadata checks on standard API discovery paths to identify backend databases.
 * Never transmits SQLi, NoSQLi, or destructive payloads.
 */
object DatabaseDiscoveryEngine {

    private val standardDiscoveryPaths = listOf(
        "/api/health",
        "/health",
        "/actuator/health",
        "/rest/v1/",
        "/rest/v1/meta",
        "/graphql",
        "/api/graphql",
        "/api/v1",
        "/openapi.json",
        "/swagger.json",
        "/_db",
        "/api/collections"
    )

    private val mongoObjectIdRegex = Regex("""(?i)"(?:_id|id|objectId)"\s*:\s*"[0-9a-f]{24}"""")
    private val uuidPkRegex = Regex("""(?i)"(?:id|uuid|user_id|account_id)"\s*:\s*"[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"""")

    suspend fun runAuthorizedDiscovery(
        targetUrl: String,
        scopeRules: List<ScopeRuleEntity>,
        passiveNetworkLogs: List<NetworkLogEntry> = emptyList(),
        jsRecon: JsReconInventory = JsReconInventory(),
        performSilentNetworkProbes: Boolean = true
    ): Result<DatabaseDiscoveryReport> = withContext(Dispatchers.IO) {
        val normalizedTarget = normalizeBaseOrigin(targetUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// target URL"))

        if (!HttpRepeaterEngine.isUrlInAuthorizedScope(normalizedTarget, scopeRules)) {
            return@withContext Result.failure(
                SecurityException("Target '$normalizedTarget' is outside Authorized Scope. Add its host under Scope & Probes first.")
            )
        }

        val endpoints = linkedMapOf<String, DiscoveredBackendEndpoint>()
        val evidenceByDb = mutableMapOf<DetectedDatabaseFamily, MutableSet<String>>()
        val endpointsByDb = mutableMapOf<DetectedDatabaseFamily, MutableSet<String>>()
        val confidenceByDb = mutableMapOf<DetectedDatabaseFamily, Int>()

        fun recordDbSignal(
            family: DetectedDatabaseFamily,
            weight: Int,
            evidence: String,
            endpointUrl: String
        ) {
            val prev = confidenceByDb[family] ?: 0
            confidenceByDb[family] = (prev + weight).coerceAtMost(99)
            evidenceByDb.getOrPut(family) { linkedSetOf() }.add(evidence)
            if (endpointUrl.isNotBlank()) {
                endpointsByDb.getOrPut(family) { linkedSetOf() }.add(endpointUrl)
            }
        }

        // 1. Analyze Passive Network Traffic belonging to target host
        val targetHost = runCatching { URI(normalizedTarget).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
        passiveNetworkLogs.forEach { log ->
            val logHost = runCatching { URI(log.url).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
            val isRelated = logHost == targetHost || logHost.endsWith(".$targetHost") ||
                log.url.contains("supabase.co", ignoreCase = true) ||
                log.url.contains("firebaseio.com", ignoreCase = true) ||
                log.url.contains("firestore.googleapis.com", ignoreCase = true)
            if (!isRelated) return@forEach

            val hints = inspectResponseForDbSignals(
                url = log.url,
                statusCode = log.statusCode,
                headers = log.responseHeaders,
                bodySnippet = log.requestBody,
                onSignal = ::recordDbSignal
            )
            if (isLikelyApiUrl(log.url) || hints.isNotEmpty()) {
                endpoints[log.url] = DiscoveredBackendEndpoint(
                    url = log.url,
                    method = log.method,
                    statusCode = log.statusCode,
                    contentType = log.mimeType.ifBlank { log.responseHeaders["content-type"].orEmpty() },
                    source = "PASSIVE_TRAFFIC",
                    dbHints = hints
                )
            }
        }

        // 2. Analyze JS Recon API Endpoints & GraphQL Operations
        jsRecon.apiEndpoints.forEach { ep ->
            val resolved = resolveAgainstOrigin(normalizedTarget, ep)
            val hints = inspectUrlPatternOnly(resolved, ::recordDbSignal)
            if (resolved !in endpoints) {
                endpoints[resolved] = DiscoveredBackendEndpoint(
                    url = resolved,
                    method = "GET",
                    statusCode = 0,
                    contentType = "discovered-in-js",
                    source = "JS_RECON",
                    dbHints = hints
                )
            }
        }

        // 3. Silent Non-Destructive Metadata Probes (GET only, zero injection payloads)
        var probedCount = 0
        if (performSilentNetworkProbes) {
            for (path in standardDiscoveryPaths) {
                val probeUrl = normalizedTarget.trimEnd('/') + path
                if (!HttpRepeaterEngine.isUrlInAuthorizedScope(probeUrl, scopeRules)) continue
                probedCount++
                val res = HttpRepeaterEngine.executeRequest(
                    method = "GET",
                    url = probeUrl,
                    headersBlock = "Accept: application/json, text/plain;q=0.8",
                    bodyText = ""
                ).getOrNull() ?: continue

                // Ignore generic 404 HTML pages unless headers themselves leak DB backend metadata
                val headerMap = res.headers
                val ct = headerMap.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value.orEmpty()
                val hints = inspectResponseForDbSignals(
                    url = probeUrl,
                    statusCode = res.statusCode,
                    headers = headerMap,
                    bodySnippet = res.body.take(4096),
                    onSignal = ::recordDbSignal
                )

                val isInformativeEndpoint = (res.statusCode in 200..299 && (ct.contains("json", true) || hints.isNotEmpty())) ||
                    res.statusCode == 401 || res.statusCode == 403 ||
                    (res.statusCode == 400 && path.contains("graphql") && res.body.contains("query", ignoreCase = true)) ||
                    hints.isNotEmpty()

                if (isInformativeEndpoint) {
                    endpoints[probeUrl] = DiscoveredBackendEndpoint(
                        url = probeUrl,
                        method = "GET",
                        statusCode = res.statusCode,
                        contentType = ct.ifBlank { "unknown" },
                        source = "SILENT_PROBE",
                        dbHints = hints
                    )
                }
            }
        }

        val detectedList = confidenceByDb.entries
            .filter { it.value >= 35 }
            .sortedByDescending { it.value }
            .map { (family, conf) ->
                DetectedDatabaseRecord(
                    family = family,
                    confidencePercent = conf,
                    detectedViaEndpoints = endpointsByDb[family]?.take(6).orEmpty(),
                    evidenceSignals = evidenceByDb[family]?.take(6).orEmpty(),
                    idSchemaPattern = defaultIdPatternFor(family),
                    securityNote = securityRecommendationFor(family)
                )
            }

        val summary = if (detectedList.isEmpty()) {
            "Probed $probedCount authorized API paths (${endpoints.size} endpoints mapped). No explicit database engine signatures leaked in public headers or metadata."
        } else {
            "Identified ${detectedList.size} backend data layer(s): " +
                detectedList.joinToString(", ") { "${it.family.badge} (${it.confidencePercent}%)" } +
                " across ${endpoints.size} API endpoint(s)."
        }

        Result.success(
            DatabaseDiscoveryReport(
                targetOrigin = normalizedTarget,
                authorizedScopeVerified = true,
                probedPathCount = probedCount,
                discoveredEndpoints = endpoints.values.toList(),
                detectedDatabases = detectedList,
                summary = summary
            )
        )
    }

    internal fun inspectResponseForDbSignals(
        url: String,
        statusCode: Int,
        headers: Map<String, String>,
        bodySnippet: String,
        onSignal: (DetectedDatabaseFamily, Int, String, String) -> Unit
    ): List<String> {
        val hints = mutableListOf<String>()
        hints.addAll(inspectUrlPatternOnly(url, onSignal))

        val flatHeaders = headers.entries.joinToString("\n") { "${it.key.lowercase(Locale.US)}: ${it.value}" }
        val bodyLower = bodySnippet.lowercase(Locale.US)

        // PostgreSQL / PostgREST / Supabase
        if (flatHeaders.contains("postgrest") || flatHeaders.contains("content-profile:") || flatHeaders.contains("x-supabase") ||
            bodyLower.contains("\"postgres") || bodyLower.contains("postgresql") || bodyLower.contains("postgrest") ||
            bodyLower.contains("timestamptz")
        ) {
            onSignal(DetectedDatabaseFamily.POSTGRESQL, 65, "PostgREST / PostgreSQL header or metadata signature", url)
            hints.add("PostgreSQL")
        }
        if (uuidPkRegex.containsMatchIn(bodySnippet)) {
            onSignal(DetectedDatabaseFamily.POSTGRESQL, 28, "UUIDv4 primary key schema in JSON payload", url)
            if ("PostgreSQL" !in hints) hints.add("UUID Schema")
        }

        // MongoDB
        if (mongoObjectIdRegex.containsMatchIn(bodySnippet) || bodyLower.contains("mongodb") || flatHeaders.contains("x-mongo")) {
            onSignal(DetectedDatabaseFamily.MONGODB, 70, "24-hex BSON ObjectId / MongoDB metadata signature", url)
            hints.add("MongoDB")
        }

        // MySQL / MariaDB
        if (bodyLower.contains("mysql") || bodyLower.contains("mariadb") || flatHeaders.contains("x-mysql")) {
            onSignal(DetectedDatabaseFamily.MYSQL_MARIADB, 68, "MySQL / MariaDB engine identifier in API metadata", url)
            hints.add("MySQL/MariaDB")
        }

        // Redis / Upstash
        if (flatHeaders.contains("x-redis") || flatHeaders.contains("x-cache-engine: redis") || flatHeaders.contains("upstash") ||
            bodyLower.contains("\"redis\"") || bodyLower.contains("\"redis-") || bodyLower.contains("redis_version") || bodyLower.contains("\"cache\":\"redis")
        ) {
            onSignal(DetectedDatabaseFamily.REDIS, 66, "Redis cache/session engine indicator in response", url)
            hints.add("Redis")
        }

        // Elasticsearch / OpenSearch
        if ((bodyLower.contains("\"_shards\"") && bodyLower.contains("\"timed_out\"")) ||
            bodyLower.contains("elasticsearch") || bodyLower.contains("opensearch")
        ) {
            onSignal(DetectedDatabaseFamily.ELASTICSEARCH, 78, "Elasticsearch / OpenSearch _shards & query metadata", url)
            hints.add("Elasticsearch")
        }

        // GraphQL / Hasura / Prisma / Apollo
        if (flatHeaders.contains("x-hasura") || bodyLower.contains("__schema") || bodyLower.contains("\"errors\":[{\"message\":\"must provide query") ||
            (url.contains("graphql", true) && statusCode in listOf(200, 400))
        ) {
            val engineDetail = when {
                flatHeaders.contains("x-hasura") -> "Hasura GraphQL Engine (PostgreSQL-backed)"
                bodyLower.contains("prisma") -> "Prisma ORM GraphQL Gateway"
                else -> "GraphQL API Data Layer"
            }
            onSignal(DetectedDatabaseFamily.GRAPHQL_DATA_LAYER, 64, engineDetail, url)
            if (flatHeaders.contains("x-hasura")) {
                onSignal(DetectedDatabaseFamily.POSTGRESQL, 55, "Hasura x-hasura-* header implies PostgreSQL backend", url)
            }
            hints.add("GraphQL")
        }

        // Firebase / Firestore
        if (flatHeaders.contains("x-firebase") || bodyLower.contains("firestore") || bodyLower.contains("firebaseio")) {
            onSignal(DetectedDatabaseFamily.FIREBASE_FIRESTORE, 75, "Firebase / Firestore BaaS signature", url)
            hints.add("Firestore")
        }

        // SQLite / LibSQL / D1
        if (bodyLower.contains("sqlite") || bodyLower.contains("libsql") || bodyLower.contains("turso") || flatHeaders.contains("cf-d1")) {
            onSignal(DetectedDatabaseFamily.SQLITE_LIBSQL, 68, "SQLite / LibSQL / Edge D1 metadata signature", url)
            hints.add("SQLite/LibSQL")
        }

        // CouchDB
        if (flatHeaders.contains("couchdb") || bodyLower.contains("\"couchdb\":\"welcome\"")) {
            onSignal(DetectedDatabaseFamily.COUCHDB, 82, "Apache CouchDB server banner / root welcome JSON", url)
            hints.add("CouchDB")
        }

        // DynamoDB
        if (flatHeaders.contains("x-amzn-requestid") && (bodyLower.contains("dynamodb") || flatHeaders.contains("x-amz-crc32"))) {
            onSignal(DetectedDatabaseFamily.DYNAMODB, 76, "AWS DynamoDB CRC32 / request header signature", url)
            hints.add("DynamoDB")
        }

        return hints.distinct()
    }

    private fun inspectUrlPatternOnly(
        url: String,
        onSignal: (DetectedDatabaseFamily, Int, String, String) -> Unit
    ): List<String> {
        val lower = url.lowercase(Locale.US)
        val hints = mutableListOf<String>()
        if (lower.contains("supabase.co") || lower.contains("/rest/v1")) {
            onSignal(DetectedDatabaseFamily.POSTGRESQL, 45, "PostgREST / Supabase /rest/v1 endpoint topology", url)
            hints.add("PostgREST")
        }
        if (lower.contains("firebaseio.com") || lower.contains("firestore.googleapis.com")) {
            onSignal(DetectedDatabaseFamily.FIREBASE_FIRESTORE, 80, "Firebase / Firestore endpoint host", url)
            hints.add("Firebase")
        }
        if (lower.contains("/graphql")) {
            onSignal(DetectedDatabaseFamily.GRAPHQL_DATA_LAYER, 40, "GraphQL endpoint route discovered", url)
            hints.add("GraphQL")
        }
        if (lower.contains("/_search") || lower.contains(":9200")) {
            onSignal(DetectedDatabaseFamily.ELASTICSEARCH, 50, "Elasticsearch /_search route pattern", url)
            hints.add("Elasticsearch")
        }
        return hints
    }

    private fun isLikelyApiUrl(url: String): Boolean {
        val l = url.lowercase(Locale.US)
        return l.contains("/api/") || l.contains("/graphql") || l.contains("/rest/") ||
            l.contains("/v1/") || l.contains("/v2/") || l.contains(".json") || l.contains("/health")
    }

    private fun normalizeBaseOrigin(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return runCatching {
            val u = URI(trimmed)
            val host = u.host ?: return null
            val portPart = if (u.port > 0) ":${u.port}" else ""
            "${u.scheme}://$host$portPart"
        }.getOrNull()
    }

    private fun resolveAgainstOrigin(origin: String, endpoint: String): String {
        val clean = endpoint.trim()
        return when {
            clean.startsWith("http://") || clean.startsWith("https://") -> clean
            clean.startsWith("/") -> origin.trimEnd('/') + clean
            else -> origin.trimEnd('/') + "/" + clean
        }
    }

    private fun defaultIdPatternFor(family: DetectedDatabaseFamily): String = when (family) {
        DetectedDatabaseFamily.POSTGRESQL -> "UUIDv4 / BIGSERIAL + timestamptz"
        DetectedDatabaseFamily.MONGODB -> "24-char Hex BSON ObjectId (_id)"
        DetectedDatabaseFamily.MYSQL_MARIADB -> "AUTO_INCREMENT INT/BIGINT / CHAR(36)"
        DetectedDatabaseFamily.REDIS -> "Namespaced Key-Value / TTL Session Tokens"
        DetectedDatabaseFamily.ELASTICSEARCH -> "Document _index / _id + _shards JSON"
        DetectedDatabaseFamily.FIREBASE_FIRESTORE -> "20-char Alphanumeric Push/Doc ID"
        DetectedDatabaseFamily.SQLITE_LIBSQL -> "INTEGER PRIMARY KEY / ROWID"
        DetectedDatabaseFamily.GRAPHQL_DATA_LAYER -> "Typed GraphQL ID / Relay Global Node"
        DetectedDatabaseFamily.COUCHDB -> "Document _id + _rev MVCC revision token"
        DetectedDatabaseFamily.DYNAMODB -> "Partition Key (PK) + Sort Key (SK)"
    }

    private fun securityRecommendationFor(family: DetectedDatabaseFamily): String = when (family) {
        DetectedDatabaseFamily.POSTGRESQL -> "Verify Row-Level Security (RLS) policies on exposed PostgREST /rest/v1 schemas and suppress verbose health banners."
        DetectedDatabaseFamily.MONGODB -> "Ensure field-level projection hides internal _id/tenant metadata where unneeded and restrict unauthenticated collection listings."
        DetectedDatabaseFamily.MYSQL_MARIADB -> "Audit sequential ID endpoints for BOLA/IDOR authorization checks and hide database driver versions from /health."
        DetectedDatabaseFamily.REDIS -> "Keep health/cache diagnostics authenticated so internal Redis topology and memory stats are not public."
        DetectedDatabaseFamily.ELASTICSEARCH -> "Never expose /_search or cluster metadata directly to browsers; proxy queries behind strict schema validation."
        DetectedDatabaseFamily.FIREBASE_FIRESTORE -> "Audit Firestore / Realtime DB Security Rules to ensure zero wildcard (.read: true) collection exposure."
        DetectedDatabaseFamily.SQLITE_LIBSQL -> "Ensure edge/embedded database debug endpoints and file backups (.db/.sqlite) are inaccessible from web roots."
        DetectedDatabaseFamily.GRAPHQL_DATA_LAYER -> "Disable unauthenticated GraphQL introspection in production and enforce query depth/cost limits."
        DetectedDatabaseFamily.COUCHDB -> "Disable _all_dbs anonymous access and restrict administrative endpoints."
        DetectedDatabaseFamily.DYNAMODB -> "Enforce least-privilege IAM conditions and avoid echoing raw AWS SDK headers to untrusted clients."
    }
}
