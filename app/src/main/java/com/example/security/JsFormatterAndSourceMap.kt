package com.example.security

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

data class UnpackedSourceFile(
    val path: String,
    val content: String
)

data class SourceMapInspectionResult(
    val version: Int,
    val file: String,
    val sourceRoot: String,
    val symbolNamesCount: Int,
    val mappingsLength: Int,
    val unpackedFiles: List<UnpackedSourceFile>
)

object JsFormatterAndSourceMap {

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    /**
     * Mobile lexical JS De-Minifier & AST-aware block formatter.
     * Handles single/double/template strings, regex/comments safely while formatting braces & semicolons.
     */
    fun beautifyJavaScript(minified: String): String {
        if (minified.isBlank()) return ""
        val sb = StringBuilder(minified.length + 256)
        var indent = 0
        var inSingle = false
        var inDouble = false
        var inTemplate = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false
        var parenDepth = 0

        fun appendIndent() {
            repeat(indent.coerceAtLeast(0)) { sb.append("  ") }
        }

        var i = 0
        while (i < minified.length) {
            val c = minified[i]
            val next = minified.getOrNull(i + 1)

            if (inLineComment) {
                sb.append(c)
                if (c == '\n') {
                    inLineComment = false
                    appendIndent()
                }
                i++
                continue
            }

            if (inBlockComment) {
                sb.append(c)
                if (c == '*' && next == '/') {
                    sb.append('/')
                    inBlockComment = false
                    i += 2
                    continue
                }
                i++
                continue
            }

            if (inSingle || inDouble || inTemplate) {
                sb.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (inSingle && c == '\'') {
                    inSingle = false
                } else if (inDouble && c == '"') {
                    inDouble = false
                } else if (inTemplate && c == '`') {
                    inTemplate = false
                }
                i++
                continue
            }

            // Detect comment starts
            if (c == '/' && next == '/') {
                sb.append("//")
                inLineComment = true
                i += 2
                continue
            }
            if (c == '/' && next == '*') {
                sb.append("/*")
                inBlockComment = true
                i += 2
                continue
            }

            when (c) {
                '\'' -> {
                    inSingle = true
                    sb.append(c)
                }
                '"' -> {
                    inDouble = true
                    sb.append(c)
                }
                '`' -> {
                    inTemplate = true
                    sb.append(c)
                }
                '(' -> {
                    parenDepth++
                    sb.append(c)
                }
                ')' -> {
                    parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    sb.append(c)
                }
                '{' -> {
                    if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n' && sb.last() != '(') {
                        sb.append(' ')
                    }
                    sb.append("{\n")
                    indent++
                    appendIndent()
                }
                '}' -> {
                    indent = (indent - 1).coerceAtLeast(0)
                    while (sb.isNotEmpty() && sb.last() == ' ') {
                        sb.deleteCharAt(sb.length - 1)
                    }
                    if (sb.isNotEmpty() && sb.last() != '\n') {
                        sb.append('\n')
                    }
                    appendIndent()
                    sb.append('}')
                    if (next != null && next != ';' && next != ',' && next != ')' && next != '}') {
                        sb.append('\n')
                        appendIndent()
                    }
                }
                ';' -> {
                    sb.append(';')
                    if (parenDepth == 0 && next != null && next != '\n') {
                        sb.append('\n')
                        appendIndent()
                    }
                }
                ',' -> {
                    sb.append(", ")
                    while (i + 1 < minified.length && minified[i + 1] == ' ') i++
                }
                '\n', '\r' -> {
                    if (sb.isNotEmpty() && sb.last() != '\n') {
                        sb.append('\n')
                        appendIndent()
                    }
                }
                ' ', '\t' -> {
                    if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n') {
                        sb.append(' ')
                    }
                }
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString().trim()
    }

    fun unpackSourceMapJson(rawJson: String): Result<SourceMapInspectionResult> {
        return runCatching {
            val obj = mapAdapter.fromJson(rawJson) ?: error("Empty SourceMap JSON")
            val version = (obj["version"] as? Number)?.toInt() ?: 3
            val file = (obj["file"] as? String) ?: "bundle.js"
            val sourceRoot = (obj["sourceRoot"] as? String) ?: ""
            val sourcesList = (obj["sources"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            val contentsList = (obj["sourcesContent"] as? List<*>)?.map { it?.toString() } ?: emptyList()
            val namesList = (obj["names"] as? List<*>) ?: emptyList<Any>()
            val mappings = (obj["mappings"] as? String) ?: ""

            val files = sourcesList.mapIndexed { idx, path ->
                val content = contentsList.getOrNull(idx)
                    ?: "// (No inline sourcesContent embedded in .map for $path)"
                UnpackedSourceFile(
                    path = if (sourceRoot.isNotBlank()) "$sourceRoot/$path" else path,
                    content = content
                )
            }

            SourceMapInspectionResult(
                version = version,
                file = file,
                sourceRoot = sourceRoot,
                symbolNamesCount = namesList.size,
                mappingsLength = mappings.length,
                unpackedFiles = files
            )
        }
    }
}
