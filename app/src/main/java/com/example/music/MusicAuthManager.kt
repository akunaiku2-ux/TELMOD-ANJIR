/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Pengelola sesi login YouTube Music lokal berbasis AndroidKeystoreSealer: nyimpen cookie, dataSyncId (Brand Account), dan visitorData secara terenkripsi di filesDir/music_auth.enc, bikin header Authorization SAPISIDHASH, plus bersihin cookie WebView pas keluar akun.
 */

import android.content.Context
import android.webkit.CookieManager
import com.example.platform.AndroidKeystoreSealer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class MusicAuthSession(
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

    private fun findCookieVal(name: String): String? {
        for (part in cookie.split(";")) {
            val idx = part.indexOf('=')
            if (idx > 0 && part.substring(0, idx).trim() == name) {
                return part.substring(idx + 1).trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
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
}

class MusicAuthManager(private val context: Context) {
    private val authFile = File(context.filesDir, "music_auth.enc")
    private val aad = "vaultline_music_auth_v1".toByteArray(Charsets.UTF_8)
    private val sealer by lazy { AndroidKeystoreSealer(context.applicationContext) }

    suspend fun loadSession(): MusicAuthSession? = withContext(Dispatchers.IO) {
        if (!authFile.exists()) return@withContext null
        runCatching {
            val sealed = authFile.readBytes()
            val plain = sealer.unseal(sealed, aad)
            val json = JSONObject(String(plain, Charsets.UTF_8))
            val cookie = json.optString("cookie")
            val sapisid = json.optString("sapisid")
            if (cookie.isBlank() || sapisid.isBlank()) return@runCatching null
            MusicAuthSession(
                cookie = cookie,
                sapisid = sapisid,
                authUser = json.optString("authUser", "0"),
                accountName = json.optString("accountName").takeIf { it.isNotBlank() && it != "null" },
                accountHandle = json.optString("accountHandle").takeIf { it.isNotBlank() && it != "null" },
                avatarUrl = json.optString("avatarUrl").takeIf { it.isNotBlank() && it != "null" },
                dataSyncId = json.optString("dataSyncId").takeIf { it.isNotBlank() && it != "null" },
                visitorData = json.optString("visitorData").takeIf { it.isNotBlank() && it != "null" },
            )
        }.getOrNull()
    }

    suspend fun saveSession(session: MusicAuthSession) = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject().apply {
                put("cookie", session.cookie)
                put("sapisid", session.sapisid)
                put("authUser", session.authUser)
                put("accountName", session.accountName ?: JSONObject.NULL)
                put("accountHandle", session.accountHandle ?: JSONObject.NULL)
                put("avatarUrl", session.avatarUrl ?: JSONObject.NULL)
                put("dataSyncId", session.dataSyncId ?: JSONObject.NULL)
                put("visitorData", session.visitorData ?: JSONObject.NULL)
            }
            val sealed = sealer.seal(json.toString().toByteArray(Charsets.UTF_8), aad)
            val tmp = File(context.filesDir, "music_auth.enc.tmp")
            tmp.writeBytes(sealed)
            if (authFile.exists()) authFile.delete()
            if (!tmp.renameTo(authFile)) {
                tmp.copyTo(authFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    suspend fun clearSession() = withContext(Dispatchers.IO) {
        runCatching { authFile.delete() }
        withContext(Dispatchers.Main) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
        }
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
        val rawUrl = url?.takeIf { it.contains("youtube.com", ignoreCase = true) }?.let { cm.getCookie(it) }.orEmpty()
        // Never leak accounts.google.com cookies (LSID/GAPS/SMSV) into YouTube InnerTube headers
        val merged = mergeCookies(rawYt, rawMobileYt, rawMusic, rawUrl)
        if (merged.isBlank()) return null
        val sapisid = findCookieValue(merged, "SAPISID")
            ?: findCookieValue(merged, "__Secure-3PAPISID")
            ?: findCookieValue(merged, "__Secure-1PAPISID")
            ?: return null
        val authUser = url
            ?.let { Regex("[?&]authuser=(\\d+)").find(it)?.groupValues?.getOrNull(1) }
            ?: "0"
        return MusicAuthSession(
            cookie = merged,
            sapisid = sapisid,
            authUser = authUser,
            dataSyncId = dataSyncId?.takeIf { it.isNotBlank() && it != "null" },
            visitorData = visitorData?.takeIf { it.isNotBlank() && it != "null" },
        )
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
