/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Pengambil konfigurasi player live YouTube Music & dekripsi signatureCipher/parameter `n` adaptasi Aeri × BitChord: parsing Kotlin murni dulu, validasi ketat HTTPS + allowlist host youtube.com/ytimg sebelum unduh `base.js`, lalu fallback eval snippet JS di sandbox WebView bawaan tanpa akses jaringan/file.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

data class YtPlayerConfig(
    val signatureTimestamp: Int? = null,
    val playerJsUrl: String? = null,
    val webRemixVersion: String? = null,
    val apiKey: String? = null,
    val browseVisitorData: String? = null,
    val fetchedAtMs: Long = System.currentTimeMillis(),
) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs - fetchedAtMs < 4L * 3600_000L && signatureTimestamp != null && !playerJsUrl.isNullOrBlank()
}

private sealed class CipherOp {
    data object Reverse : CipherOp()
    data class Splice(val index: Int) : CipherOp()
    data class Swap(val index: Int) : CipherOp()
}

private data class ParsedCipherPlan(
    val playerJsUrl: String,
    val ops: List<CipherOp>,
)

private data class ExtractedJsSnippet(
    val playerJsUrl: String,
    val scriptSetup: String,
    val fnName: String,
)

class YtPlayerCipher(
    private val webUserAgent: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
) {
    @Volatile var jsEvaluator: (suspend (String) -> String?)? = null
    @Volatile private var cachedConfig: YtPlayerConfig? = null
    @Volatile private var cachedPlan: ParsedCipherPlan? = null
    @Volatile private var cachedSigJsSnippet: ExtractedJsSnippet? = null
    @Volatile private var cachedNJsSnippet: ExtractedJsSnippet? = null
    @Volatile private var cachedBaseJsUrl: String? = null
    @Volatile private var cachedBaseJsBody: String? = null

    fun updateLiveConfig(
        signatureTimestamp: Int? = null,
        webRemixVersion: String? = null,
        apiKey: String? = null,
        visitorData: String? = null,
    ) {
        val cur = cachedConfig ?: YtPlayerConfig()
        cachedConfig = cur.copy(
            signatureTimestamp = signatureTimestamp ?: cur.signatureTimestamp,
            webRemixVersion = webRemixVersion?.takeIf { it.isNotBlank() } ?: cur.webRemixVersion,
            apiKey = apiKey?.takeIf { it.isNotBlank() } ?: cur.apiKey,
            browseVisitorData = visitorData?.takeIf { it.isNotBlank() } ?: cur.browseVisitorData,
            fetchedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun ensurePlayerConfig(forceRefresh: Boolean = false): YtPlayerConfig = withContext(Dispatchers.IO) {
        val current = cachedConfig
        if (!forceRefresh && current != null && current.isFresh()) {
            return@withContext current
        }

        val sources = listOf(
            "https://music.youtube.com/",
            "https://www.youtube.com/embed/jNQXAC9IVRw",
            "https://www.youtube.com/watch?v=jNQXAC9IVRw",
            "https://www.youtube.com/",
        )
        var bestJsUrl: String? = current?.playerJsUrl
        var bestSts: Int? = current?.signatureTimestamp
        var bestWebRemixVer: String? = current?.webRemixVersion
        var bestApiKey: String? = current?.apiKey
        var bestVisitorData: String? = current?.browseVisitorData

        for (src in sources) {
            val html = runCatching { httpGetText(src) }.getOrNull() ?: continue
            if (bestJsUrl.isNullOrBlank()) {
                bestJsUrl = extractPlayerJsUrl(html)
            }
            if (bestSts == null) {
                bestSts = Regex(""""signatureTimestamp"\s*:\s*(\d{5})""")
                    .find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: Regex(""""(?:signatureTimestamp|sts)"\s*:\s*(\d{4,6})""")
                        .find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            if (bestWebRemixVer.isNullOrBlank() && src.contains("music.youtube.com")) {
                bestWebRemixVer = Regex(""""INNERTUBE_CLIENT_VERSION"\s*:\s*"([^"]+)"""")
                    .find(html)?.groupValues?.getOrNull(1)
            }
            if (bestApiKey.isNullOrBlank()) {
                bestApiKey = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""")
                    .find(html)?.groupValues?.getOrNull(1)
            }
            if (bestVisitorData.isNullOrBlank() && src.contains("music.youtube.com")) {
                bestVisitorData = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""")
                    .find(html)?.groupValues?.getOrNull(1)
            }
            if (bestSts != null && !bestJsUrl.isNullOrBlank() && !bestApiKey.isNullOrBlank()) break
        }

        if (bestJsUrl.isNullOrBlank()) {
            val iframeApi = runCatching { httpGetText("https://www.youtube.com/iframe_api") }.getOrNull()
            if (!iframeApi.isNullOrBlank()) {
                val playerVer = Regex("""\\/s\\/player\\/([a-zA-Z0-9_-]+)\\/""")
                    .find(iframeApi)?.groupValues?.getOrNull(1)
                    ?: Regex("""/s/player/([a-zA-Z0-9_-]+)/""").find(iframeApi)?.groupValues?.getOrNull(1)
                if (!playerVer.isNullOrBlank()) {
                    bestJsUrl = "https://www.youtube.com/s/player/$playerVer/player_ias.vflset/en_US/base.js"
                }
            }
        }

        if (bestSts == null && !bestJsUrl.isNullOrBlank()) {
            val js = loadBaseJs(bestJsUrl)
            if (!js.isNullOrBlank()) {
                bestSts = Regex("""signatureTimestamp\s*[:=]\s*(\d{5})""")
                    .find(js)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: Regex("""\bsts\s*[:=]\s*(\d{5})\b""")
                        .find(js)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
        }

        val resolved = YtPlayerConfig(
            signatureTimestamp = bestSts,
            playerJsUrl = bestJsUrl,
            webRemixVersion = bestWebRemixVer,
            apiKey = bestApiKey,
            browseVisitorData = bestVisitorData,
            fetchedAtMs = System.currentTimeMillis(),
        )
        cachedConfig = resolved
        resolved
    }

    suspend fun decipherSignatureCipher(signatureCipher: String): String? = withContext(Dispatchers.IO) {
        val params = parseQueryParams(signatureCipher)
        val rawUrl = params["url"]?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: return@withContext null
        val encryptedSig = params["s"]?.takeIf { it.isNotBlank() } ?: return@withContext transformNParamIfNeeded(rawUrl)
        val sigParamName = params["sp"]?.takeIf { it.isNotBlank() } ?: "signature"

        val deciphered = resolveCipherValue(encryptedSig) ?: return@withContext null
        val sep = if (rawUrl.contains("?")) "&" else "?"
        val signedUrl = "$rawUrl$sep$sigParamName=${URLEncoder.encode(deciphered, "UTF-8")}"
        transformNParamIfNeeded(signedUrl)
    }

    suspend fun resolveFormatUrl(
        directUrl: String?,
        signatureCipher: String?,
    ): String? {
        if (!directUrl.isNullOrBlank() && directUrl.startsWith("https://", ignoreCase = true)) {
            return transformNParamIfNeeded(directUrl)
        }
        if (!signatureCipher.isNullOrBlank()) {
            return decipherSignatureCipher(signatureCipher)
        }
        return null
    }

    private suspend fun resolveCipherValue(encryptedSig: String): String? {
        // Tier 1: pure Kotlin op replay (0 ms overhead)
        ensureCipherOps()?.let { ops ->
            return executeCipherOps(encryptedSig, ops)
        }
        // Tier 2: native Android WebView JS evaluation of extracted base.js decipher snippet
        val evaluator = jsEvaluator ?: return null
        val snippet = ensureSigJsSnippet() ?: return null
        val quotedSig = JSONObject.quote(encryptedSig)
        val callScript = "(function(){try{${snippet.scriptSetup};return String(${snippet.fnName}($quotedSig));}catch(e){return null;}})();"
        return runCatching { evaluator(callScript) }.getOrNull()?.takeIf { it.isNotBlank() && it != encryptedSig }
    }

    private suspend fun transformNParamIfNeeded(url: String): String {
        val evaluator = jsEvaluator ?: return url
        val nMatch = Regex("""([?&]n=)([^&#]+)""").find(url) ?: return url
        val rawN = runCatching { URLDecoder.decode(nMatch.groupValues[2], "UTF-8") }.getOrDefault(nMatch.groupValues[2])
        if (rawN.isBlank()) return url
        val snippet = ensureNJsSnippet() ?: return url
        val quotedN = JSONObject.quote(rawN)
        val callScript = "(function(){try{${snippet.scriptSetup};return String(${snippet.fnName}($quotedN));}catch(e){return null;}})();"
        val solved = runCatching { evaluator(callScript) }.getOrNull()
        if (solved.isNullOrBlank() || solved == rawN || solved.contains("enhanced_except")) {
            return url
        }
        val encoded = URLEncoder.encode(solved, "UTF-8")
        return url.replaceRange(nMatch.range, "${nMatch.groupValues[1]}$encoded")
    }

    private suspend fun ensureCipherOps(): List<CipherOp>? {
        val cfg = ensurePlayerConfig()
        val jsUrl = cfg.playerJsUrl ?: return null
        cachedPlan?.takeIf { it.playerJsUrl == jsUrl }?.let { return it.ops }

        val js = loadBaseJs(jsUrl) ?: return null
        val parsed = parseCipherPlanFromJs(js) ?: return null
        cachedPlan = ParsedCipherPlan(playerJsUrl = jsUrl, ops = parsed)
        return parsed
    }

    private suspend fun ensureSigJsSnippet(): ExtractedJsSnippet? {
        val cfg = ensurePlayerConfig()
        val jsUrl = cfg.playerJsUrl ?: return null
        cachedSigJsSnippet?.takeIf { it.playerJsUrl == jsUrl }?.let { return it }

        val js = loadBaseJs(jsUrl) ?: return null
        val fnName = findDecipherFunctionName(js) ?: return null
        val fnFull = findFunctionDeclaration(js, fnName) ?: return null
        val helperName = Regex("""([a-zA-Z0-9_$]+)(?:\.[a-zA-Z0-9_$]+|\[["'][a-zA-Z0-9_$]+["']\])\([^,]+,\s*\d+\)""")
            .find(fnFull)?.groupValues?.getOrNull(1)
        val helperDecl = helperName?.let { findHelperObjectDeclaration(js, it) }.orEmpty()
        // Capture optional global string table array referenced inside newer 2025/2026 base.js players
        val arrMatch = Regex("""(?:var|let|const)\s+([a-zA-Z0-9_$]+)\s*=\s*"[^"]{12,}"\.split\("[^"]+"\)""")
            .find(js)?.value?.plus(";") ?: ""
        val snippet = ExtractedJsSnippet(
            playerJsUrl = jsUrl,
            scriptSetup = "$arrMatch\n$helperDecl\n$fnFull",
            fnName = fnName,
        )
        cachedSigJsSnippet = snippet
        return snippet
    }

    private suspend fun ensureNJsSnippet(): ExtractedJsSnippet? {
        val cfg = ensurePlayerConfig()
        val jsUrl = cfg.playerJsUrl ?: return null
        cachedNJsSnippet?.takeIf { it.playerJsUrl == jsUrl }?.let { return it }

        val js = loadBaseJs(jsUrl) ?: return null
        val fnName = findNTransformFunctionName(js) ?: return null
        val fnFull = findBalancedFunctionDeclaration(js, fnName) ?: return null
        val snippet = ExtractedJsSnippet(
            playerJsUrl = jsUrl,
            scriptSetup = fnFull,
            fnName = fnName,
        )
        cachedNJsSnippet = snippet
        return snippet
    }

    private fun loadBaseJs(url: String): String? {
        if (cachedBaseJsUrl == url && !cachedBaseJsBody.isNullOrBlank()) {
            return cachedBaseJsBody
        }
        val body = runCatching { httpGetText(url, readTimeoutMs = 15_000) }.getOrNull() ?: return null
        cachedBaseJsUrl = url
        cachedBaseJsBody = body
        return body
    }

    private fun isAllowedPlayerAssetUrl(rawUrl: String): Boolean {
        val uri = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!uri.protocol.equals("https", ignoreCase = true)) return false
        val host = uri.host.lowercase()
        val hostAllowed = host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "s.ytimg.com"
        return hostAllowed
    }

    private fun extractPlayerJsUrl(html: String): String? {
        val patterns = listOf(
            Regex("""(?:jsUrl|PLAYER_JS_URL)"\s*:\s*"((?:\\/|/)s(?:\\/|/)player[^"]+?\.js)""""),
            Regex("""src="(/s/player/[^"]+?base\.js)""""),
            Regex("""(/s/player/[a-zA-Z0-9_\-/]+/base\.js)"""),
        )
        for (p in patterns) {
            val raw = p.find(html)?.groupValues?.getOrNull(1) ?: continue
            val normalized = raw.replace("\\/", "/")
            val candidate = if (normalized.startsWith("https://", ignoreCase = true)) {
                normalized
            } else if (normalized.startsWith("/s/player/")) {
                "https://www.youtube.com$normalized"
            } else {
                continue
            }
            if (isAllowedPlayerAssetUrl(candidate) && candidate.contains("/s/player/")) {
                return candidate
            }
        }
        return null
    }

    private fun parseCipherPlanFromJs(js: String): List<CipherOp>? {
        val fnName = findDecipherFunctionName(js) ?: return null
        val fnBody = findFunctionBody(js, fnName) ?: findBalancedFunctionBody(js, fnName) ?: return null

        val callRegex = Regex("""([a-zA-Z0-9_$]+)\.(["']?)([a-zA-Z0-9_$]+)\2\([^,]+,\s*(\d+)\)""")
        val bracketCallRegex = Regex("""([a-zA-Z0-9_$]+)\[["']([a-zA-Z0-9_$]+)["']\]\([^,]+,\s*(\d+)\)""")
        val indexedSteps = mutableListOf<Pair<Int, Triple<String, String, Int>>>()
        for (m in callRegex.findAll(fnBody)) {
            indexedSteps.add(m.range.first to Triple(m.groupValues[1], m.groupValues[3], m.groupValues[4].toIntOrNull() ?: 0))
        }
        for (m in bracketCallRegex.findAll(fnBody)) {
            indexedSteps.add(m.range.first to Triple(m.groupValues[1], m.groupValues[2], m.groupValues[3].toIntOrNull() ?: 0))
        }
        val steps = indexedSteps.sortedBy { it.first }.map { it.second }
        if (steps.isEmpty()) return null

        val helperObjName = steps.first().first
        val helperBody = findHelperObjectBody(js, helperObjName) ?: return null
        val methodTypes = parseHelperMethods(helperBody)
        if (methodTypes.isEmpty()) return null

        val ops = mutableListOf<CipherOp>()
        for ((_, methodName, arg) in steps) {
            when (methodTypes[methodName]) {
                "reverse" -> ops.add(CipherOp.Reverse)
                "splice" -> ops.add(CipherOp.Splice(arg))
                "swap" -> ops.add(CipherOp.Swap(arg))
                else -> return null
            }
        }
        return ops.takeIf { it.isNotEmpty() }
    }

    private fun findDecipherFunctionName(js: String): String? {
        val patterns = listOf(
            Regex("""\b[cs]\s*&&\s*[adf]\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9_$]+)\("""),
            Regex("""\b[a-zA-Z0-9_$]+\s*&&\s*[a-zA-Z0-9_$]+\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9_$]+)\("""),
            Regex("""\b[a-zA-Z0-9_$]+\.set\(\s*(?:"signature"|'signature'|[^,]+)\s*,\s*(?:encodeURIComponent\s*\()?\s*([a-zA-Z0-9_$]+)\("""),
            Regex("""\b([a-zA-Z0-9_$]{2,})\s*=\s*function\(\s*a\s*\)\s*\{\s*a\s*=\s*a\.split\(\s*(?:""|\w+\[\d+\])\s*\)"""),
            Regex("""function\s+([a-zA-Z0-9_$]{2,})\(\s*a\s*\)\s*\{\s*a\s*=\s*a\.split\(\s*(?:""|\w+\[\d+\])\s*\)"""),
            Regex("""\bm=([a-zA-Z0-9_$]{2,})\(decodeURIComponent\(h\.s\)\)"""),
            Regex("""\bc\s*&&\s*d\.set\([^,]+,\s*(?:encodeURIComponent\s*\()?\s*([a-zA-Z0-9_$]+)\("""),
        )
        for (p in patterns) {
            for (m in p.findAll(js)) {
                val match = m.groupValues.getOrNull(1) ?: continue
                if (match == "encodeURIComponent" || match == "decodeURIComponent") continue
                if (findFunctionBody(js, match) != null) return match
            }
        }
        return null
    }

    private fun findNTransformFunctionName(js: String): String? {
        val patterns = listOf(
            Regex("""\b([a-zA-Z0-9_$]+)\s*=\s*function\([a-zA-Z0-9_$]+\)\s*\{var\s+[a-zA-Z0-9_$]+=[a-zA-Z0-9_$]+\.split\(""\),[^}]*enhanced_except"""),
            Regex("""\b[a-zA-Z0-9_$]+\s*=\s*\[([a-zA-Z0-9_$]+)\];"""),
            Regex("""\.get\("n"\)\)&&\([a-zA-Z0-9_$]+=([a-zA-Z0-9_$]+)(?:\[(\d+)\])?\([a-zA-Z0-9_$]+\)"""),
        )
        for (p in patterns) {
            val match = p.find(js)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) {
                val decl = findBalancedFunctionDeclaration(js, match)
                if (decl != null && (decl.contains("enhanced_except") || decl.contains("splice("))) {
                    return match
                }
            }
        }
        return null
    }

    private fun findFunctionBody(js: String, name: String): String? {
        val escaped = Regex.escape(name)
        val patterns = listOf(
            Regex("""(?:var\s+|let\s+|const\s+)?$escaped\s*=\s*function\s*\([a-zA-Z0-9_$,\s]*\)\s*\{([^}]+)\}"""),
            Regex("""function\s+$escaped\s*\([a-zA-Z0-9_$,\s]*\)\s*\{([^}]+)\}"""),
        )
        for (p in patterns) {
            val body = p.find(js)?.groupValues?.getOrNull(1)
            if (!body.isNullOrBlank() && body.contains("split(") && body.contains("join(")) {
                return body
            }
        }
        return null
    }

    private fun findFunctionDeclaration(js: String, name: String): String? {
        // Utamakan ekstraksi seimbang kurung: regex [^}]+ terpotong di kurung tutup
        // pertama pada player yang fungsinya berisi closure/helper di dalam.
        findBalancedFunctionDeclaration(js, name)?.let { return it }
        val body = findFunctionBody(js, name) ?: return null
        return "var $name = function(a){$body};"
    }

    private fun findBalancedFunctionBody(js: String, name: String): String? {
        val decl = findBalancedFunctionDeclaration(js, name) ?: return null
        val start = decl.indexOf('{')
        val end = decl.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return decl.substring(start + 1, end)
    }

    private fun findBalancedFunctionDeclaration(js: String, name: String): String? {
        val escaped = Regex.escape(name)
        val markers = listOf(
            Regex("""(?:var|let|const)\s+$escaped\s*=\s*function\s*\([^)]*\)\s*\{"""),
            Regex("""[;,\s]$escaped\s*=\s*function\s*\([^)]*\)\s*\{"""),
            Regex("""function\s+$escaped\s*\([^)]*\)\s*\{"""),
        )
        for (marker in markers) {
            val m = marker.find(js) ?: continue
            val braceStart = m.range.last
            val end = findMatchingBrace(js, braceStart) ?: continue
            val decl = js.substring(m.range.first, end + 1).trimStart(';', ',', ' ', '\n', '\r')
            if (decl.startsWith("function ")) return decl
            return if (decl.startsWith("var ") || decl.startsWith("let ") || decl.startsWith("const ")) "$decl;" else "var $decl;"
        }
        return null
    }

    private fun findHelperObjectDeclaration(js: String, objName: String): String? {
        val body = findHelperObjectBody(js, objName) ?: return null
        return "var $objName = {$body};"
    }

    private fun findHelperObjectBody(js: String, objName: String): String? {
        val escaped = Regex.escape(objName)
        val markerPatterns = listOf(
            Regex("""(?:var|let|const)\s+$escaped\s*=\s*\{"""),
            Regex("""[;,\s]$escaped\s*=\s*\{"""),
            Regex("""\.$escaped\s*=\s*\{"""),
        )
        for (markerRegex in markerPatterns) {
            val m = markerRegex.find(js) ?: continue
            val start = m.range.last
            val end = findMatchingBrace(js, start) ?: continue
            val body = js.substring(start + 1, end)
            if (body.contains("function(") || body.contains("function (") || body.contains("=>")) {
                return body
            }
        }
        return null
    }

    private fun findMatchingBrace(src: String, openIdx: Int): Int? {
        var depth = 0
        var inStr: Char? = null
        var escaped = false
        for (i in openIdx until src.length) {
            val c = src[i]
            if (inStr != null) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == inStr) {
                    inStr = null
                }
            } else {
                when (c) {
                    '"', '\'', '`' -> inStr = c
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return null
    }

    private fun parseHelperMethods(objBody: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val methodRegex = Regex("""(["']?[a-zA-Z0-9_$]+["']?)\s*:\s*function\s*\([^)]*\)\s*\{([^}]*)\}""")
        for (m in methodRegex.findAll(objBody)) {
            val name = m.groupValues[1].trim('"', '\'')
            val body = m.groupValues[2]
            when {
                body.contains("reverse()") -> result[name] = "reverse"
                body.contains("splice(") -> result[name] = "splice"
                body.contains("%") && body.contains("length") -> result[name] = "swap"
            }
        }
        return result
    }

    private fun executeCipherOps(sig: String, ops: List<CipherOp>): String {
        val chars = sig.toMutableList()
        for (op in ops) {
            when (op) {
                CipherOp.Reverse -> chars.reverse()
                is CipherOp.Splice -> {
                    val count = op.index.coerceIn(0, chars.size)
                    repeat(count) { if (chars.isNotEmpty()) chars.removeAt(0) }
                }
                is CipherOp.Swap -> {
                    if (chars.isNotEmpty()) {
                        val pos = ((op.index % chars.size) + chars.size) % chars.size
                        val tmp = chars[0]
                        chars[0] = chars[pos]
                        chars[pos] = tmp
                    }
                }
            }
        }
        return chars.joinToString("")
    }

    private fun parseQueryParams(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        for (part in raw.split("&")) {
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = part.substring(0, idx)
                val v = runCatching { URLDecoder.decode(part.substring(idx + 1), "UTF-8") }.getOrDefault(part.substring(idx + 1))
                map[k] = v
            }
        }
        return map
    }

    private fun httpGetText(url: String, readTimeoutMs: Int = 10_000): String? {
        if (!isAllowedPlayerAssetUrl(url)) return null
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", webUserAgent)
            setRequestProperty("Accept", "text/html,application/javascript,*/*;q=0.8")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > 32L * 1024L * 1024L) return null
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
                bytes?.let { String(it, Charsets.UTF_8) }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
