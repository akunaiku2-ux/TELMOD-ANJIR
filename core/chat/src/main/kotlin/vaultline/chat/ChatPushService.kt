package vaultline.chat

import java.util.Base64

/**
 * Stage 4 (opsional): layanan push Firebase-Free via UnifiedPush.
 *
 * Alur jujur:
 * - Pengguna opt-in di Pengaturan &gt; Notifikasi.
 * - `account.registerDevice` dengan token_type=10 (WebPush); token adalah
 *   JSON `{"endpoint":..., "keys": {"p256dh":..., "auth":...}}`, secret kosong.
 * - Endpoint disimpan di `chat_meta_kv` (tidak pernah di-log mentah).
 * - Kegagalan `WEBPUSH_*` diteruskan apa adanya ke UI sebagai error code;
 *   UI menerjemahkannya dengan string lokal. Tidak ada fallback diam-diam.
 */
class ChatPushService(
    private val store: ChatStore,
) {
    companion object {
        const val TOKEN_TYPE_WEBPUSH: Int = 10
        const val KEY_ENDPOINT: String = "unifiedpush.endpoint"
        const val KEY_ENABLED: String = "unifiedpush.enabled"

        /** JSON WebPush token dari endpoint + kunci (urutan field tetap). */
        fun buildWebPushToken(endpoint: String, p256dh: String, auth: String): String =
            "{\"endpoint\":" + jsonQuote(endpoint) +
                ",\"keys\":{\"p256dh\":" + jsonQuote(p256dh) +
                ",\"auth\":" + jsonQuote(auth) + "}}"

        private fun jsonQuote(value: String): String {
            val sb = StringBuilder(value.length + 2)
            sb.append('"')
            for (ch in value) {
                when (ch) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> if (ch.code < 0x20) sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
                }
            }
            sb.append('"')
            return sb.toString()
        }

        /** B64-url tanpa padding (format kunci VAPID di dokumen UnifiedPush). */
        fun b64Url(bytes: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun isEnabled(accountId: String): Boolean =
        store.chatMetaKvGet(accountId, KEY_ENABLED) == "1"

    fun setEnabled(accountId: String, enabled: Boolean) {
        if (enabled) {
            store.chatMetaKvPut(accountId, KEY_ENABLED, "1")
        } else {
            store.chatMetaKvDelete(accountId, KEY_ENABLED)
        }
    }

    fun saveEndpoint(accountId: String, endpoint: String) {
        require(endpoint.isNotBlank()) { "endpoint kosong" }
        store.chatMetaKvPut(accountId, KEY_ENDPOINT, endpoint)
    }

    fun savedEndpoint(accountId: String): String? =
        store.chatMetaKvGet(accountId, KEY_ENDPOINT)

    fun clearEndpoint(accountId: String) {
        store.chatMetaKvDelete(accountId, KEY_ENDPOINT)
    }

    /**
     * Registrasi ke Telegram. [rpc] mengembalikan null bila sukses, atau
     * error_code (mis. `WEBPUSH_KEY_INVALID`) untuk diteruskan ke UI.
     */
    suspend fun registerWithTelegram(
        accountId: String,
        endpoint: String,
        p256dh: String,
        auth: String,
        rpc: suspend (token: String, secret: String) -> String?,
    ): String? {
        require(endpoint.isNotBlank()) { "endpoint kosong" }
        val token = buildWebPushToken(endpoint, p256dh, auth)
        val error = rpc(token, "")
        if (error == null) {
            saveEndpoint(accountId, endpoint)
            setEnabled(accountId, true)
        }
        return error
    }

    suspend fun unregisterFromTelegram(
        rpc: suspend () -> String?,
    ): String? = rpc()
}
