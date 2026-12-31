/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Pengelola multi-akun YouTube Music terenkripsi berbasis AndroidKeystoreSealer: simpan banyak sesi Google dalam filesDir/music_accounts.enc (auto-migrasi dari music_auth.enc lama), validasi pasangan cookie ketat anti-bocor accounts.google.com, dukung switch/hapus akun satu per satu maupun tambah akun baru tanpa ngehapus sesi lama, plus restore & bersihin CookieManager/WebStorage Chromium dengan aman.
 */

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.platform.AndroidKeystoreSealer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume

data class MusicAuthSession(
    val id: String = "",
    val cookie: String,
    val sapisid: String,
    val authUser: String = "0",
    val accountName: String? = null,
    val accountHandle: String? = null,
    val avatarUrl: String? = null,
    val dataSyncId: String? = null,
    val visitorData: String? = null,
) {
    private fun sha1Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun resolvedId(): String {
        if (id.isNotBlank()) return id
        val identity = dataSyncId?.takeIf { it.isNotBlank() }
            ?: accountHandle?.takeIf { it.isNotBlank() }
            ?: accountName?.takeIf { it.isNotBlank() }
            ?: sapisid.takeIf { it.isNotBlank() }
            ?: "authuser_$authUser"
        return sha1Hex(identity).take(16)
    }

    /**
     * Returns a stable identity key once profile/dataSyncId is known, used to deduplicate
     * accounts when refreshing or re-adding the same Google account.
     */
    fun canonicalIdentityKey(): String? {
        val raw = dataSyncId?.takeIf { it.isNotBlank() && it != "null" }
            ?: accountHandle?.takeIf { it.isNotBlank() && it != "null" }?.lowercase()
        return raw?.let { sha1Hex(it).take(16) }
    }

    private fun findCookieVal(name: String): String? {
        for (part in cookie.split(";")) {
            val idx = part.indexOf('=')
            if (idx > 0 && part.substring(0, idx).trim() == name) {
                return part.substring(idx + 1).trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    fun hasCoreAuthCookies(): Boolean {
        val hasSap = sapisid.isNotBlank() ||
            findCookieVal("SAPISID") != null ||
            findCookieVal("__Secure-3PAPISID") != null ||
            findCookieVal("__Secure-1PAPISID") != null
        val hasSid = findCookieVal("SID") != null ||
            findCookieVal("__Secure-3PSID") != null ||
            findCookieVal("__Secure-1PSID") != null ||
            findCookieVal("HSID") != null ||
            findCookieVal("SSID") != null
        return hasSap && hasSid && cookie.isNotBlank()
    }

    fun buildSapisidHash(origin: String = "https://music.youtube.com"): String {
        val ts = System.currentTimeMillis() / 1000L
        val parts = mutableListOf<String>()
        val mainSap = findCookieVal("SAPISID")
        val oneP = findCookieVal("__Secure-1PAPISID")
        val threeP = findCookieVal("__Secure-3PAPISID")
        if (mainSap != null) {
            parts.add("SAPISIDHASH ${ts}_${sha1Hex("$ts $mainSap $origin")}")
        }
        if (oneP != null) {
            parts.add("SAPISID1PHASH ${ts}_${sha1Hex("$ts $oneP $origin")}")
        }
        if (threeP != null) {
            parts.add("SAPISID3PHASH ${ts}_${sha1Hex("$ts $threeP $origin")}")
        }
        if (parts.isEmpty() && sapisid.isNotBlank()) {
            parts.add("SAPISIDHASH ${ts}_${sha1Hex("$ts $sapisid $origin")}")
        }
        return parts.joinToString(" ")
    }

    fun toAuthHeaders(origin: String = "https://music.youtube.com"): Map<String, String> = buildMap {
        put("Cookie", cookie)
        put("Authorization", buildSapisidHash(origin))
        put("X-Origin", origin)
        put("X-Goog-AuthUser", authUser)
        put("X-Goog-Api-Format-Version", "2")
        if (!dataSyncId.isNullOrBlank()) {
            val parts = dataSyncId.split("||")
            // Only send X-Goog-PageId for a real delegated Brand Account ("DELEGATED_ID||PRIMARY_ID")
            if (parts.size >= 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                put("X-Goog-PageId", parts[0].trim())
            }
        }
        if (!visitorData.isNullOrBlank()) {
            put("X-Goog-Visitor-Id", visitorData)
        }
    }

    fun toSavedAccountSummary(isActive: Boolean): MusicSavedAccount = MusicSavedAccount(
        id = resolvedId(),
        displayName = accountName?.takeIf { it.isNotBlank() }
            ?: accountHandle?.takeIf { it.isNotBlank() }
            ?: "YouTube Music",
        handle = accountHandle?.takeIf { it.isNotBlank() },
        avatarUrl = avatarUrl?.takeIf { it.isNotBlank() },
        isActive = isActive,
    )
}

data class MusicAccountStoreState(
    val accounts: List<MusicAuthSession> = emptyList(),
    val activeAccountId: String? = null,
) {
    val activeSession: MusicAuthSession?
        get() = accounts.firstOrNull { it.resolvedId() == activeAccountId } ?: accounts.firstOrNull()

    fun toSavedSummaries(): List<MusicSavedAccount> {
        val activeId = activeSession?.resolvedId()
        return accounts.map { it.toSavedAccountSummary(isActive = it.resolvedId() == activeId) }
    }
}

class MusicAuthManager(private val context: Context) {
    private val legacyAuthFile = File(context.filesDir, "music_auth.enc")
    private val legacyAad = "vaultline_music_auth_v1".toByteArray(Charsets.UTF_8)
    private val accountsFile = File(context.filesDir, "music_accounts.enc")
    private val accountsAad = "vaultline_music_accounts_v2".toByteArray(Charsets.UTF_8)
    private val sealer by lazy { AndroidKeystoreSealer(context.applicationContext) }
    private val storeLock = Any()

    suspend fun loadAccountStore(): MusicAccountStoreState = withContext(Dispatchers.IO) {
        synchronized(storeLock) {
            loadAccountStoreLocked()
        }
    }

    private fun loadAccountStoreLocked(): MusicAccountStoreState {
        if (accountsFile.exists()) {
            val loaded = runCatching {
                val sealed = accountsFile.readBytes()
                val plain = sealer.unseal(sealed, accountsAad)
                val root = JSONObject(String(plain, Charsets.UTF_8))
                val activeId = root.optString("activeAccountId").takeIf { it.isNotBlank() && it != "null" }
                val arr = root.optJSONArray("accounts") ?: JSONArray()
                val list = mutableListOf<MusicAuthSession>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseSessionJson(obj)?.let { sess ->
                        if (sess.hasCoreAuthCookies()) list.add(sess)
                    }
                }
                val deduped = list.distinctBy { it.resolvedId() }
                val resolvedActive = deduped.firstOrNull { it.resolvedId() == activeId }?.resolvedId()
                    ?: deduped.firstOrNull()?.resolvedId()
                MusicAccountStoreState(accounts = deduped, activeAccountId = resolvedActive)
            }.getOrNull()
            if (loaded != null) return loaded
            // Blob korup/keystore mati: arsipkan sebagai .corrupt buat diagnosis alih-alih
            // menghapus senyap — akun user tidak hilang tanpa jejak.
            runCatching {
                val corrupt = File(context.filesDir, "music_accounts.enc.corrupt")
                if (accountsFile.exists() && !corrupt.exists()) accountsFile.renameTo(corrupt)
                else if (accountsFile.exists()) accountsFile.delete()
            }
        }

        // Auto-migrate legacy single-account encrypted session if present
        if (legacyAuthFile.exists()) {
            val migrated = runCatching {
                val sealed = legacyAuthFile.readBytes()
                val plain = sealer.unseal(sealed, legacyAad)
                val json = JSONObject(String(plain, Charsets.UTF_8))
                parseSessionJson(json)?.takeIf { it.hasCoreAuthCookies() }
            }.getOrNull()
            if (migrated != null) {
                val normalized = migrated.copy(id = migrated.resolvedId())
                val store = MusicAccountStoreState(
                    accounts = listOf(normalized),
                    activeAccountId = normalized.resolvedId(),
                )
                if (writeAccountStoreLocked(store)) {
                    runCatching { legacyAuthFile.delete() }
                }
                return store
            } else {
                runCatching { legacyAuthFile.delete() }
            }
        }
        return MusicAccountStoreState()
    }

    private fun writeAccountStoreLocked(store: MusicAccountStoreState): Boolean {
        return runCatching {
            if (store.accounts.isEmpty()) {
                runCatching { accountsFile.delete() }
                runCatching { legacyAuthFile.delete() }
                return@runCatching true
            }
            val arr = JSONArray()
            store.accounts.forEach { sess ->
                arr.put(sessionToJson(sess))
            }
            val root = JSONObject().apply {
                put("activeAccountId", store.activeAccountId ?: store.accounts.first().resolvedId())
                put("accounts", arr)
            }
            val sealed = sealer.seal(root.toString().toByteArray(Charsets.UTF_8), accountsAad)
            val tmp = File(context.filesDir, "music_accounts.enc.tmp")
            val backup = File(context.filesDir, "music_accounts.enc.bak")
            tmp.writeBytes(sealed)
            if (tmp.length() != sealed.size.toLong()) {
                tmp.delete()
                error("Failed to write complete accounts file")
            }
            if (!tmp.renameTo(accountsFile)) {
                if (accountsFile.exists()) {
                    accountsFile.copyTo(backup, overwrite = true)
                }
                runCatching {
                    tmp.copyTo(accountsFile, overwrite = true)
                    tmp.delete()
                    backup.delete()
                }.onFailure { err ->
                    if (backup.exists()) {
                        runCatching { backup.copyTo(accountsFile, overwrite = true) }
                        backup.delete()
                    }
                    tmp.delete()
                    throw err
                }
            }
            accountsFile.exists() && accountsFile.length() == sealed.size.toLong()
        }.getOrDefault(false)
    }

    private fun parseSessionJson(json: JSONObject): MusicAuthSession? {
        val cookie = json.optString("cookie")
        val sapisid = json.optString("sapisid")
        if (cookie.isBlank() || sapisid.isBlank()) return null
        val sess = MusicAuthSession(
            id = json.optString("id").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
            cookie = cookie,
            sapisid = sapisid,
            authUser = json.optString("authUser", "0"),
            accountName = json.optString("accountName").takeIf { it.isNotBlank() && it != "null" },
            accountHandle = json.optString("accountHandle").takeIf { it.isNotBlank() && it != "null" },
            avatarUrl = json.optString("avatarUrl").takeIf { it.isNotBlank() && it != "null" },
            dataSyncId = json.optString("dataSyncId").takeIf { it.isNotBlank() && it != "null" },
            visitorData = json.optString("visitorData").takeIf { it.isNotBlank() && it != "null" },
        )
        return sess.copy(id = sess.resolvedId())
    }

    private fun sessionToJson(session: MusicAuthSession): JSONObject = JSONObject().apply {
        put("id", session.resolvedId())
        put("cookie", session.cookie)
        put("sapisid", session.sapisid)
        put("authUser", session.authUser)
        put("accountName", session.accountName ?: JSONObject.NULL)
        put("accountHandle", session.accountHandle ?: JSONObject.NULL)
        put("avatarUrl", session.avatarUrl ?: JSONObject.NULL)
        put("dataSyncId", session.dataSyncId ?: JSONObject.NULL)
        put("visitorData", session.visitorData ?: JSONObject.NULL)
    }

    suspend fun loadSession(): MusicAuthSession? = loadAccountStore().activeSession

    suspend fun saveSession(session: MusicAuthSession): Boolean = withContext(Dispatchers.IO) {
        synchronized(storeLock) {
            val current = loadAccountStoreLocked()
            val normalized = session.copy(id = session.canonicalIdentityKey() ?: session.resolvedId())
            val updatedList = mergeSessionIntoList(current.accounts, normalized, replaceId = null)
            val next = MusicAccountStoreState(
                accounts = updatedList,
                activeAccountId = normalized.resolvedId(),
            )
            writeAccountStoreLocked(next)
        }
    }

    suspend fun upsertSession(
        session: MusicAuthSession,
        setActive: Boolean = true,
        replaceAccountId: String? = null,
    ): Pair<Boolean, MusicAccountStoreState> = withContext(Dispatchers.IO) {
        synchronized(storeLock) {
            val current = loadAccountStoreLocked()
            val normalizedId = session.canonicalIdentityKey() ?: session.resolvedId()
            val normalized = session.copy(id = normalizedId)
            val updatedList = mergeSessionIntoList(current.accounts, normalized, replaceId = replaceAccountId)
            val nextActive = if (setActive) {
                normalizedId
            } else {
                val prevActive = current.activeAccountId
                if (prevActive == replaceAccountId) normalizedId else prevActive
            }
            val next = MusicAccountStoreState(
                accounts = updatedList,
                activeAccountId = updatedList.firstOrNull { it.resolvedId() == nextActive }?.resolvedId()
                    ?: updatedList.firstOrNull()?.resolvedId(),
            )
            val ok = writeAccountStoreLocked(next)
            ok to next
        }
    }

    private fun mergeSessionIntoList(
        existing: List<MusicAuthSession>,
        incoming: MusicAuthSession,
        replaceId: String?,
    ): List<MusicAuthSession> {
        val incomingId = incoming.resolvedId()
        val incomingCanonical = incoming.canonicalIdentityKey()
        val filtered = existing.filterNot { item ->
            val itemId = item.resolvedId()
            itemId == incomingId ||
                (replaceId != null && itemId == replaceId) ||
                (incomingCanonical != null && item.canonicalIdentityKey() == incomingCanonical)
        }
        return listOf(incoming) + filtered
    }

    suspend fun switchToAccount(accountId: String): MusicAccountStoreState = withContext(Dispatchers.IO) {
        synchronized(storeLock) {
            val current = loadAccountStoreLocked()
            val target = current.accounts.firstOrNull { it.resolvedId() == accountId } ?: return@withContext current
            val next = current.copy(activeAccountId = target.resolvedId())
            writeAccountStoreLocked(next)
            next
        }
    }

    suspend fun removeAccount(accountId: String): MusicAccountStoreState = withContext(Dispatchers.IO) {
        val next = synchronized(storeLock) {
            val current = loadAccountStoreLocked()
            val remaining = current.accounts.filterNot { it.resolvedId() == accountId }
            val nextActive = if (current.activeAccountId == accountId) {
                remaining.firstOrNull()?.resolvedId()
            } else {
                remaining.firstOrNull { it.resolvedId() == current.activeAccountId }?.resolvedId()
                    ?: remaining.firstOrNull()?.resolvedId()
            }
            val updated = MusicAccountStoreState(accounts = remaining, activeAccountId = nextActive)
            writeAccountStoreLocked(updated)
            updated
        }
        if (next.accounts.isEmpty()) {
            clearWebViewCookiesOnly()
        } else {
            next.activeSession?.let { restoreCookiesToWebViewForce(it) }
        }
        next
    }

    suspend fun clearSession() = withContext(Dispatchers.IO) {
        synchronized(storeLock) {
            runCatching { accountsFile.delete() }
            runCatching { File(context.filesDir, "music_accounts.enc.tmp").delete() }
            runCatching { File(context.filesDir, "music_accounts.enc.bak").delete() }
            runCatching { legacyAuthFile.delete() }
            runCatching { File(context.filesDir, "music_auth.enc.tmp").delete() }
            runCatching { File(context.filesDir, "music_auth.enc.bak").delete() }
        }
        clearWebViewCookiesOnly()
    }

    /**
     * Clears Chromium WebView cookies/storage without deleting encrypted saved accounts.
     * Used when launching "Add another account" so Google presents a clean login prompt.
     */
    suspend fun clearWebViewCookiesOnly() = withContext(Dispatchers.Main) {
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            val cm = CookieManager.getInstance()
            suspendCancellableCoroutine<Unit> { cont ->
                cm.removeAllCookies {
                    runCatching { cm.flush() }
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
    }

    private fun isYoutubeHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com")
    }

    suspend fun restoreCookiesToWebViewIfMissing(session: MusicAuthSession) = withContext(Dispatchers.Main) {
        runCatching {
            val cm = CookieManager.getInstance()
            val existing = cm.getCookie("https://music.youtube.com").orEmpty()
            val hasExistingSap = existing.contains("SAPISID=") || existing.contains("__Secure-3PAPISID=") || existing.contains("__Secure-1PAPISID=")
            val hasExistingSid = existing.contains("SID=") || existing.contains("__Secure-3PSID=") || existing.contains("__Secure-1PSID=") ||
                existing.contains("HSID=") || existing.contains("SSID=")
            if (hasExistingSap && hasExistingSid) return@runCatching
            writeSessionCookiesToWebView(cm, session)
        }
    }

    suspend fun restoreCookiesToWebViewForce(session: MusicAuthSession) {
        clearWebViewCookiesOnly()
        withContext(Dispatchers.Main) {
            runCatching {
                val cm = CookieManager.getInstance()
                writeSessionCookiesToWebView(cm, session)
            }
        }
    }

    private fun writeSessionCookiesToWebView(cm: CookieManager, session: MusicAuthSession) {
        cm.setAcceptCookie(true)
        val domains = listOf("https://music.youtube.com", "https://www.youtube.com", "https://m.youtube.com")
        for (part in session.cookie.split(";")) {
            val trimmed = part.trim()
            if (trimmed.contains('\r') || trimmed.contains('\n')) continue
            val idx = trimmed.indexOf('=')
            if (idx <= 0) continue
            val key = trimmed.substring(0, idx).trim()
            if (key.isEmpty()) continue
            // Buang atribut lama (Expires/Max-Age/Domain/Path/SameSite) supaya cookie
            // kadaluarsa tidak ikut terbawa dan atribut ganda tidak bikin Chromium bingung.
            val basePair = trimmed.split(";").firstOrNull()?.trim().orEmpty()
            if (basePair.indexOf('=') <= 0) continue
            val domainAttr = if (key.startsWith("__Host-")) "" else "; Domain=.youtube.com"
            // Chromium requires Secure whenever SameSite=None is specified
            val cookieLine = "$basePair; Path=/$domainAttr; Secure; SameSite=None"
            domains.forEach { domain -> cm.setCookie(domain, cookieLine) }
        }
        cm.flush()
    }

    fun extractSessionFromWebView(
        url: String? = "https://music.youtube.com",
        dataSyncId: String? = null,
        visitorData: String? = null,
    ): MusicAuthSession? {
        val cm = CookieManager.getInstance()
        val rawMusic = cm.getCookie("https://music.youtube.com").orEmpty()
        val rawYt = cm.getCookie("https://www.youtube.com").orEmpty()
        val rawMobileYt = cm.getCookie("https://m.youtube.com").orEmpty()
        // Strict host check: never pull accounts.google.com cookies via ?continue=https://music.youtube.com/
        val rawUrl = url?.takeIf(::isYoutubeHttpsUrl)?.let { cm.getCookie(it) }.orEmpty()
        // Never leak accounts.google.com cookies (LSID/GAPS/SMSV) into YouTube InnerTube headers
        val merged = mergeCookies(rawYt, rawMobileYt, rawMusic, rawUrl)
        if (merged.isBlank()) return null
        val sapisid = findCookieValue(merged, "SAPISID")
            ?: findCookieValue(merged, "__Secure-3PAPISID")
            ?: findCookieValue(merged, "__Secure-1PAPISID")
            ?: return null
        val hasSid = findCookieValue(merged, "SID") != null ||
            findCookieValue(merged, "__Secure-3PSID") != null ||
            findCookieValue(merged, "__Secure-1PSID") != null ||
            findCookieValue(merged, "HSID") != null ||
            findCookieValue(merged, "SSID") != null
        if (!hasSid) return null
        val authUser = url
            ?.let { Regex("[?&]authuser=(\\d+)").find(it)?.groupValues?.getOrNull(1) }
            ?: "0"
        val session = MusicAuthSession(
            cookie = merged,
            sapisid = sapisid,
            authUser = authUser,
            dataSyncId = dataSyncId?.takeIf { it.isNotBlank() && it != "null" },
            visitorData = visitorData?.takeIf { it.isNotBlank() && it != "null" },
        )
        return session.copy(id = session.canonicalIdentityKey() ?: session.resolvedId())
    }

    private fun mergeCookies(vararg headers: String): String {
        val map = linkedMapOf<String, String>()
        for (h in headers) {
            h.split(";").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val k = part.substring(0, idx).trim()
                    val v = part.substring(idx + 1).trim()
                    if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
                }
            }
        }
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun findCookieValue(cookieHeader: String, name: String): String? {
        for (part in cookieHeader.split(";")) {
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = part.substring(0, idx).trim()
                if (k == name) {
                    return part.substring(idx + 1).trim().takeIf { it.isNotEmpty() }
                }
            }
        }
        return null
    }
}
