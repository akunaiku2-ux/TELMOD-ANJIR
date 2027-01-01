/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

/**
 * Payload kirim-media Stage 4 yang dipersist di `chat_media_transfers.payload_json`
 * agar dispatch outbox bertahan dari kematian proses (idempoten via `random_id`
 * outbox Stage 3 + `completed_parts` transfer). Encoding v1: field dipisah `|`,
 * field teks di-escape `%`→`%25`, `|`→`%7C`, `;`→`%3B`, newline→`%0A`.
 */
sealed interface ChatMediaPayload {

    fun encode(): String

    data class UploadSingle(
        val localPath: String,
        val displayName: String,
        val mimeType: String,
        val isPhoto: Boolean = false,
        val forceFile: Boolean = false,
        val spoiler: Boolean = false,
        val width: Int = 0,
        val height: Int = 0,
        val durationSec: Double = 0.0,
        val roundMessage: Boolean = false,
        val voice: Boolean = false,
        val waveformB64: String = "",
    ) : ChatMediaPayload {
        override fun encode(): String = listOf(
            "U1",
            escape(localPath),
            escape(displayName),
            escape(mimeType),
            bool(isPhoto),
            bool(forceFile),
            bool(spoiler),
            width.toString(),
            height.toString(),
            (durationSec * 1000.0).toLong().toString(),
            bool(roundMessage),
            bool(voice),
            escape(waveformB64),
        ).joinToString("|")
    }

    data class Existing(
        val isPhoto: Boolean,
        val id: Long,
        val accessHash: Long,
        val fileRefB64: String,
        val spoiler: Boolean = false,
        val sourcePeerKey: String = "",
        val sourceMsgId: Int = 0,
    ) : ChatMediaPayload {
        override fun encode(): String = listOf(
            "E1",
            bool(isPhoto),
            id.toString(),
            accessHash.toString(),
            escape(fileRefB64),
            bool(spoiler),
            escape(sourcePeerKey),
            sourceMsgId.toString(),
        ).joinToString("|")
    }

    companion object {
        fun decode(encoded: String): ChatMediaPayload? {
            if (encoded.isBlank()) return null
            val f = encoded.split("|")
            return runCatching {
                when (f[0]) {
                    "U1" -> UploadSingle(
                        localPath = unescape(f[1]),
                        displayName = unescape(f[2]),
                        mimeType = unescape(f[3]),
                        isPhoto = f[4] == "1",
                        forceFile = f[5] == "1",
                        spoiler = f[6] == "1",
                        width = f[7].toInt(),
                        height = f[8].toInt(),
                        durationSec = f[9].toLong() / 1000.0,
                        roundMessage = f[10] == "1",
                        voice = f[11] == "1",
                        waveformB64 = unescape(f[12]),
                    )
                    "E1" -> Existing(
                        isPhoto = f[1] == "1",
                        id = f[2].toLong(),
                        accessHash = f[3].toLong(),
                        fileRefB64 = unescape(f[4]),
                        spoiler = f[5] == "1",
                        sourcePeerKey = unescape(f[6]),
                        sourceMsgId = f[7].toInt(),
                    )
                    else -> null
                }
            }.getOrNull()
        }

        private fun bool(v: Boolean): String = if (v) "1" else "0"

        private fun escape(v: String): String = v
            .replace("%", "%25")
            .replace("|", "%7C")
            .replace(";", "%3B")
            .replace("\n", "%0A")
            .replace("\r", "%0D")

        private fun unescape(v: String): String = v
            .replace("%0D", "\r")
            .replace("%0A", "\n")
            .replace("%3B", ";")
            .replace("%7C", "|")
            .replace("%25", "%")
    }
}
