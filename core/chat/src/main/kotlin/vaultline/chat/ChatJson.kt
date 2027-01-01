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
import vaultline.tl.ChatPollInfo
import vaultline.tl.ChatPollOption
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
data class ChatButtonJson(
    val text: String,
    val kind: String,
    val url: String? = null,
    val dataB64: String? = null,
)

@[Serializable]
data class ChatPollOptionJson(
    val text: String,
    val optionB64: String,
    val voters: Int = 0,
    val chosen: Boolean = false,
    val correct: Boolean = false,
)

@[Serializable]
data class ChatPollJson(
    val id: Long = 0L,
    val closed: Boolean = false,
    val multipleChoice: Boolean = false,
    val quiz: Boolean = false,
    val question: String = "",
    val options: List<ChatPollOptionJson> = emptyList(),
    val totalVoters: Int = 0,
    val hash: Long = 0L,
)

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
        json.encodeToString(rows.map { row -> row.map { ChatButtonJson(it.text, it.kind, it.url, it.dataB64) } })

    fun encodeStringList(values: List<String>): String = json.encodeToString(values)

    fun pollToJson(poll: ChatPollInfo?): String {
        if (poll == null) return ""
        return json.encodeToString(
            ChatPollJson(
                id = poll.id,
                closed = poll.closed,
                multipleChoice = poll.multipleChoice,
                quiz = poll.quiz,
                question = poll.question,
                options = poll.options.map {
                    ChatPollOptionJson(it.text, it.optionB64, it.voters, it.chosen, it.correct)
                },
                totalVoters = poll.totalVoters,
                hash = poll.hash,
            ),
        )
    }

    fun pollFromJson(raw: String): ChatPollInfo? {
        if (raw.isBlank()) return null
        return runCatching {
            val dto = json.decodeFromString<ChatPollJson>(raw)
            ChatPollInfo(
                id = dto.id,
                closed = dto.closed,
                multipleChoice = dto.multipleChoice,
                quiz = dto.quiz,
                question = dto.question,
                options = dto.options.map {
                    ChatPollOption(it.text, it.optionB64, it.voters, it.chosen, it.correct)
                },
                totalVoters = dto.totalVoters,
                hash = dto.hash,
            )
        }.getOrNull()
    }

    fun keyboardFromJson(raw: String): List<List<ChatKeyboardButton>> = runCatching {
        json.decodeFromString<List<List<ChatButtonJson>>>(raw)
            .map { row -> row.map { ChatKeyboardButton(it.text, it.kind, it.url, it.dataB64) } }
    }.getOrDefault(emptyList())
}
