/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vaultline.tl.ChatEntityInfo
import vaultline.tl.ChatKeyboardButton
import vaultline.tl.ChatReactionCount

@[Serializable]
data class ChatEntityJson(
    val type: String,
    val offset: Int,
    val length: Int,
    val extra: String? = null,
)

@[Serializable]
data class ChatReactionJson(val label: String, val count: Int, val chosen: Boolean)

@[Serializable]
data class ChatButtonJson(val text: String, val kind: String, val url: String? = null)

/** JSON codec lokal buat entities/reactions/keyboard tersimpan. */
object ChatJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun entitiesToJson(entities: List<ChatEntityInfo>): String =
        json.encodeToString(entities.map { ChatEntityJson(it.type, it.offset, it.length, it.extra) })

    fun entitiesFromJson(raw: String): List<ChatEntityInfo> = runCatching {
        json.decodeFromString<List<ChatEntityJson>>(raw)
            .map { ChatEntityInfo(it.type, it.offset, it.length, it.extra) }
    }.getOrDefault(emptyList())

    fun reactionsToJson(reactions: List<ChatReactionCount>): String =
        json.encodeToString(reactions.map { ChatReactionJson(it.label, it.count, it.chosen) })

    fun reactionsFromJson(raw: String): List<ChatReactionCount> = runCatching {
        json.decodeFromString<List<ChatReactionJson>>(raw)
            .map { ChatReactionCount(it.label, it.count, it.chosen) }
    }.getOrDefault(emptyList())

    fun keyboardToJson(rows: List<List<ChatKeyboardButton>>): String =
        json.encodeToString(rows.map { row -> row.map { ChatButtonJson(it.text, it.kind, it.url) } })

    fun encodeStringList(values: List<String>): String = json.encodeToString(values)

    fun keyboardFromJson(raw: String): List<List<ChatKeyboardButton>> = runCatching {
        json.decodeFromString<List<List<ChatButtonJson>>>(raw)
            .map { row -> row.map { ChatKeyboardButton(it.text, it.kind, it.url) } }
    }.getOrDefault(emptyList())
}
