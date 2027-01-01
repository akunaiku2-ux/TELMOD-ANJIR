/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Decoder khusus alur login Layer 237: baca auth.SentCode (app/SMS/email/fragment), login token QR, account.Password SRP, info user, sama detektor updateLoginToken di dalam batch updates.
 */

import java.util.Base64

object QrLoginUri {
    fun encodeToken(token: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(token)

    fun encode(token: ByteArray): String =
        "tg://login?token=${encodeToken(token)}"
}

const val TL_AUTH_RESEND_CODE: Int = 0xcae47523L.toInt()
const val TL_AUTH_IMPORT_LOGIN_TOKEN: Int = 0x95ac5ce4L.toInt()
const val TL_AUTH_SENT_CODE_SUCCESS: Int = 0x2390fe44
const val TL_AUTH_SENT_CODE_PAYMENT_REQUIRED: Int = 0xf8827ebfL.toInt()
const val TL_AUTH_AUTHORIZATION_SIGN_UP_REQUIRED: Int = 0x44747e9a
const val TL_AUTH_LOGIN_TOKEN_MIGRATE_TO: Int = 0x068e9916
const val TL_AUTH_LOGIN_TOKEN_SUCCESS: Int = 0x390d5c5e

const val TL_AUTH_SENT_CODE_TYPE_APP: Int = 0x3dbb5986
const val TL_AUTH_SENT_CODE_TYPE_SMS: Int = 0xc000bba2L.toInt()
const val TL_AUTH_SENT_CODE_TYPE_CALL: Int = 0x5353e5a7
const val TL_AUTH_SENT_CODE_TYPE_FLASH_CALL: Int = 0xab03c6d9L.toInt()
const val TL_AUTH_SENT_CODE_TYPE_MISSED_CALL: Int = 0x82006484L.toInt()
const val TL_AUTH_SENT_CODE_TYPE_EMAIL_CODE: Int = 0xf450f59bL.toInt()
const val TL_AUTH_SENT_CODE_TYPE_SETUP_EMAIL: Int = 0xa5491deaL.toInt()
const val TL_AUTH_SENT_CODE_TYPE_FRAGMENT_SMS: Int = 0xd9565c39L.toInt()
const val TL_AUTH_SENT_CODE_TYPE_FIREBASE_SMS: Int = 0x009fd736
const val TL_AUTH_SENT_CODE_TYPE_SMS_WORD: Int = 0xa416ac81L.toInt()
const val TL_AUTH_SENT_CODE_TYPE_SMS_PHRASE: Int = 0xb37794afL.toInt()

const val TL_AUTH_CODE_TYPE_SMS: Int = 0x72a3158c
const val TL_AUTH_CODE_TYPE_CALL: Int = 0x741cd3e3
const val TL_AUTH_CODE_TYPE_FLASH_CALL: Int = 0x226ccefb
const val TL_AUTH_CODE_TYPE_MISSED_CALL: Int = 0xd61ad6eeL.toInt()
const val TL_AUTH_CODE_TYPE_FRAGMENT_SMS: Int = 0x06ed998c

const val TL_PASSWORD_KDF_ALGO_UNKNOWN: Int = 0xd45ab096L.toInt()
const val TL_PASSWORD_KDF_ALGO_MODPOW: Int = 0x3a912d4a

const val TL_USER_EMPTY: Int = 0xd3bc4b7aL.toInt()
const val TL_USER: Int = 0xb1b8cc83L.toInt()

const val TL_UPDATE_LOGIN_TOKEN: Int = 0x564fe691
const val TL_UPDATE_SHORT: Int = 0x78d4dec1
const val TL_UPDATES: Int = 0x74ae4240
const val TL_UPDATES_COMBINED: Int = 0x725b04c3

data class TgUserInfo(
    val id: Long,
    val firstName: String? = null,
    val lastName: String? = null,
    val username: String? = null,
    val phone: String? = null,
    val isPremium: Boolean = false,
    val accessHash: Long? = null,
) {
    val displayName: String
        get() = listOfNotNull(firstName?.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .ifBlank { username?.let { "@$it" } ?: "User $id" }

    companion object {
        fun decode(reader: TlReader): TgUserInfo {
            val ctor = reader.readInt()
            if (ctor == TL_USER_EMPTY) {
                return TgUserInfo(id = reader.readLong())
            }
            if (ctor != TL_USER) {
                throw TlException.UnknownConstructor(ctor, "User")
            }
            // Modern Telegram `user` constructor (Layer 237):
            // flags:# flags2:# id:long access_hash:flags.0?long first_name:flags.1?string
            // last_name:flags.2?string username:flags.3?string phone:flags.4?string ...
            val flags = reader.readInt()
            reader.readInt() // flags2
            val id = reader.readLong()
            val accessHash = if ((flags and (1 shl 0)) != 0) reader.readLong() else null
            val firstName = if ((flags and (1 shl 1)) != 0) reader.readString() else null
            val lastName = if ((flags and (1 shl 2)) != 0) reader.readString() else null
            val username = if ((flags and (1 shl 3)) != 0) reader.readString() else null
            val phone = if ((flags and (1 shl 4)) != 0) reader.readString() else null
            val isPremium = (flags and (1 shl 28)) != 0
            return TgUserInfo(
                id = id,
                firstName = firstName,
                lastName = lastName,
                username = username,
                phone = phone,
                isPremium = isPremium,
                accessHash = accessHash,
            )
        }
    }
}

sealed interface AuthAuthorizationResult {
    data class Authorized(
        val user: TgUserInfo,
        val setupPasswordRequired: Boolean = false,
        val tmpSessions: Int? = null,
    ) : AuthAuthorizationResult

    data object SignUpRequired : AuthAuthorizationResult

    companion object {
        fun decode(bytes: ByteArray): AuthAuthorizationResult = decode(TlReader(bytes))

        fun decode(reader: TlReader): AuthAuthorizationResult {
            return when (val ctor = reader.readInt()) {
                TL_AUTH_AUTHORIZATION -> {
                    val flags = reader.readInt()
                    val setupPasswordRequired = (flags and (1 shl 1)) != 0
                    if ((flags and (1 shl 1)) != 0) reader.readInt() // otherwise_relogin_days
                    val tmpSessions = if ((flags and (1 shl 0)) != 0) reader.readInt() else null
                    if ((flags and (1 shl 2)) != 0) reader.readBytes() // future_auth_token
                    val user = TgUserInfo.decode(reader)
                    Authorized(
                        user = user,
                        setupPasswordRequired = setupPasswordRequired,
                        tmpSessions = tmpSessions,
                    )
                }
                TL_AUTH_AUTHORIZATION_SIGN_UP_REQUIRED -> SignUpRequired
                else -> throw TlException.UnknownConstructor(ctor, "auth.Authorization")
            }
        }
    }
}

sealed interface AuthSentCodeResult {
    data class Sent(
        val typeName: String,
        val codeLength: Int?,
        val phoneCodeHash: String,
        val nextTypeName: String?,
        val timeoutSeconds: Int?,
        val emailPattern: String? = null,
        val fragmentUrl: String? = null,
    ) : AuthSentCodeResult

    data class Success(val authorization: AuthAuthorizationResult) : AuthSentCodeResult

    data class PaymentRequired(
        val storeProduct: String,
        val phoneCodeHash: String,
        val supportEmailAddress: String,
        val supportEmailSubject: String,
        val premiumDays: Int,
        val currency: String,
        val amount: Long,
    ) : AuthSentCodeResult

    companion object {
        fun decode(bytes: ByteArray): AuthSentCodeResult = decode(TlReader(bytes))

        fun decode(reader: TlReader): AuthSentCodeResult {
            return when (val ctor = reader.readInt()) {
                TL_AUTH_SENT_CODE -> {
                    val flags = reader.readInt()
                    val typeInfo = decodeSentCodeType(reader)
                    // phone_code_hash dikirim balik ke server (signIn/resend) -> strict UTF-8.
                    val phoneCodeHash = reader.readStringStrict()
                    val nextTypeName = if ((flags and (1 shl 1)) != 0) decodeCodeType(reader) else null
                    val timeout = if ((flags and (1 shl 2)) != 0) reader.readInt() else null
                    Sent(
                        typeName = typeInfo.typeName,
                        codeLength = typeInfo.length,
                        phoneCodeHash = phoneCodeHash,
                        nextTypeName = nextTypeName,
                        timeoutSeconds = timeout,
                        emailPattern = typeInfo.emailPattern,
                        fragmentUrl = typeInfo.fragmentUrl,
                    )
                }
                TL_AUTH_SENT_CODE_SUCCESS -> Success(AuthAuthorizationResult.decode(reader))
                TL_AUTH_SENT_CODE_PAYMENT_REQUIRED -> PaymentRequired(
                    storeProduct = reader.readString(),
                    phoneCodeHash = reader.readStringStrict(),
                    supportEmailAddress = reader.readString(),
                    supportEmailSubject = reader.readString(),
                    premiumDays = reader.readInt(),
                    currency = reader.readString(),
                    amount = reader.readLong(),
                )
                else -> throw TlException.UnknownConstructor(ctor, "auth.SentCode")
            }
        }

        private data class ParsedSentCodeType(
            val typeName: String,
            val length: Int? = null,
            val emailPattern: String? = null,
            val fragmentUrl: String? = null,
        )

        private fun decodeSentCodeType(r: TlReader): ParsedSentCodeType {
            return when (val ctor = r.readInt()) {
                TL_AUTH_SENT_CODE_TYPE_APP -> ParsedSentCodeType("APP", length = r.readInt())
                TL_AUTH_SENT_CODE_TYPE_SMS -> ParsedSentCodeType("SMS", length = r.readInt())
                TL_AUTH_SENT_CODE_TYPE_CALL -> ParsedSentCodeType("CALL", length = r.readInt())
                TL_AUTH_SENT_CODE_TYPE_FLASH_CALL -> {
                    r.readString() // pattern
                    ParsedSentCodeType("FLASH_CALL")
                }
                TL_AUTH_SENT_CODE_TYPE_MISSED_CALL -> {
                    r.readString() // prefix
                    ParsedSentCodeType("MISSED_CALL", length = r.readInt())
                }
                TL_AUTH_SENT_CODE_TYPE_EMAIL_CODE -> {
                    val flags = r.readInt()
                    val emailPattern = r.readString()
                    val length = r.readInt()
                    if ((flags and (1 shl 3)) != 0) r.readInt() // reset_available_period
                    if ((flags and (1 shl 4)) != 0) r.readInt() // reset_pending_date
                    ParsedSentCodeType("EMAIL", length = length, emailPattern = emailPattern)
                }
                TL_AUTH_SENT_CODE_TYPE_SETUP_EMAIL -> {
                    r.readInt() // flags
                    ParsedSentCodeType("SETUP_EMAIL_REQUIRED")
                }
                TL_AUTH_SENT_CODE_TYPE_FRAGMENT_SMS -> {
                    val url = r.readString()
                    val length = r.readInt()
                    ParsedSentCodeType("FRAGMENT_SMS", length = length, fragmentUrl = url)
                }
                TL_AUTH_SENT_CODE_TYPE_FIREBASE_SMS -> {
                    val flags = r.readInt()
                    if ((flags and (1 shl 0)) != 0) r.readBytes() // nonce
                    if ((flags and (1 shl 2)) != 0) {
                        r.readLong() // play_integrity_project_id
                        r.readBytes() // play_integrity_nonce
                    }
                    if ((flags and (1 shl 1)) != 0) {
                        r.readString() // receipt
                        r.readInt() // push_timeout
                    }
                    ParsedSentCodeType("FIREBASE_SMS", length = r.readInt())
                }
                TL_AUTH_SENT_CODE_TYPE_SMS_WORD -> {
                    val flags = r.readInt()
                    if ((flags and (1 shl 0)) != 0) r.readString()
                    ParsedSentCodeType("SMS_WORD")
                }
                TL_AUTH_SENT_CODE_TYPE_SMS_PHRASE -> {
                    val flags = r.readInt()
                    if ((flags and (1 shl 0)) != 0) r.readString()
                    ParsedSentCodeType("SMS_PHRASE")
                }
                else -> throw TlException.UnknownConstructor(ctor, "auth.SentCodeType")
            }
        }

        private fun decodeCodeType(r: TlReader): String = when (r.readInt()) {
            TL_AUTH_CODE_TYPE_SMS -> "SMS"
            TL_AUTH_CODE_TYPE_CALL -> "CALL"
            TL_AUTH_CODE_TYPE_FLASH_CALL -> "FLASH_CALL"
            TL_AUTH_CODE_TYPE_MISSED_CALL -> "MISSED_CALL"
            TL_AUTH_CODE_TYPE_FRAGMENT_SMS -> "FRAGMENT_SMS"
            else -> "UNKNOWN"
        }
    }
}

sealed interface AuthLoginTokenResult {
    data class Token(val expiresUnixSec: Int, val token: ByteArray) : AuthLoginTokenResult {
        override fun equals(other: Any?): Boolean =
            other is Token && expiresUnixSec == other.expiresUnixSec && token.contentEquals(other.token)

        override fun hashCode(): Int = 31 * expiresUnixSec + token.contentHashCode()
    }

    data class MigrateTo(val dcId: Int, val token: ByteArray) : AuthLoginTokenResult {
        override fun equals(other: Any?): Boolean =
            other is MigrateTo && dcId == other.dcId && token.contentEquals(other.token)

        override fun hashCode(): Int = 31 * dcId + token.contentHashCode()
    }

    data class Success(val authorization: AuthAuthorizationResult) : AuthLoginTokenResult

    companion object {
        fun decode(bytes: ByteArray): AuthLoginTokenResult = decode(TlReader(bytes))

        fun decode(reader: TlReader): AuthLoginTokenResult {
            return when (val ctor = reader.readInt()) {
                TL_AUTH_LOGIN_TOKEN -> Token(
                    expiresUnixSec = reader.readInt(),
                    token = reader.readBytes(),
                )
                TL_AUTH_LOGIN_TOKEN_MIGRATE_TO -> MigrateTo(
                    dcId = reader.readInt(),
                    token = reader.readBytes(),
                )
                TL_AUTH_LOGIN_TOKEN_SUCCESS -> Success(AuthAuthorizationResult.decode(reader))
                else -> throw TlException.UnknownConstructor(ctor, "auth.LoginToken")
            }
        }
    }
}

data class PasswordKdfModPow(
    val salt1: ByteArray,
    val salt2: ByteArray,
    val g: Int,
    val p: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is PasswordKdfModPow &&
            g == other.g &&
            salt1.contentEquals(other.salt1) &&
            salt2.contentEquals(other.salt2) &&
            p.contentEquals(other.p)

    override fun hashCode(): Int {
        var result = salt1.contentHashCode()
        result = 31 * result + salt2.contentHashCode()
        result = 31 * result + g
        result = 31 * result + p.contentHashCode()
        return result
    }
}

data class AccountPasswordInfo(
    val hasPassword: Boolean,
    val hasRecovery: Boolean,
    val currentAlgo: PasswordKdfModPow?,
    val srpB: ByteArray?,
    val srpId: Long?,
    val hint: String?,
) {
    companion object {
        fun decode(bytes: ByteArray): AccountPasswordInfo = decode(TlReader(bytes))

        fun decode(reader: TlReader): AccountPasswordInfo {
            val ctor = reader.readInt()
            if (ctor != TL_ACCOUNT_PASSWORD) throw TlException.UnknownConstructor(ctor, "account.Password")
            val flags = reader.readInt()
            val hasRecovery = (flags and (1 shl 0)) != 0
            val hasPassword = (flags and (1 shl 2)) != 0
            var currentAlgo: PasswordKdfModPow? = null
            var srpB: ByteArray? = null
            var srpId: Long? = null
            if (hasPassword) {
                currentAlgo = when (val algoCtor = reader.readInt()) {
                    TL_PASSWORD_KDF_ALGO_MODPOW -> PasswordKdfModPow(
                        salt1 = reader.readBytes(),
                        salt2 = reader.readBytes(),
                        g = reader.readInt(),
                        p = reader.readBytes(),
                    )
                    TL_PASSWORD_KDF_ALGO_UNKNOWN -> null
                    else -> throw TlException.UnknownConstructor(algoCtor, "PasswordKdfAlgo")
                }
                srpB = reader.readBytes()
                srpId = reader.readLong()
            }
            val hint = if ((flags and (1 shl 3)) != 0) reader.readString() else null
            return AccountPasswordInfo(
                hasPassword = hasPassword,
                hasRecovery = hasRecovery,
                currentAlgo = currentAlgo,
                srpB = srpB,
                srpId = srpId,
                hint = hint,
            )
        }
    }
}

object TlUpdateInspector {
    private val updateLoginTokenBytes = byteArrayOf(
        (TL_UPDATE_LOGIN_TOKEN and 0xFF).toByte(),
        ((TL_UPDATE_LOGIN_TOKEN ushr 8) and 0xFF).toByte(),
        ((TL_UPDATE_LOGIN_TOKEN ushr 16) and 0xFF).toByte(),
        ((TL_UPDATE_LOGIN_TOKEN ushr 24) and 0xFF).toByte(),
    )

    fun containsLoginToken(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val reader = TlReader(bytes)
        val ctor = reader.readInt()
        return when (ctor) {
            TL_UPDATE_LOGIN_TOKEN -> true
            TL_UPDATE_SHORT -> reader.remaining >= 4 && reader.readInt() == TL_UPDATE_LOGIN_TOKEN
            TL_UPDATES, TL_UPDATES_COMBINED -> {
                if (reader.remaining < 8) return false
                val vecCtor = reader.readInt()
                if (vecCtor != TL_VECTOR) return false
                val count = reader.readInt()
                if (count <= 0) return false
                if (reader.remaining >= 4 && reader.peekInt() == TL_UPDATE_LOGIN_TOKEN) return true
                // Fallback scan at 4-byte TL word boundaries inside the update batch.
                // False positives are completely harmless because auth.exportLoginToken is idempotent.
                var idx = reader.position
                while (idx + 4 <= bytes.size) {
                    if (bytes[idx] == updateLoginTokenBytes[0] &&
                        bytes[idx + 1] == updateLoginTokenBytes[1] &&
                        bytes[idx + 2] == updateLoginTokenBytes[2] &&
                        bytes[idx + 3] == updateLoginTokenBytes[3]
                    ) {
                        return true
                    }
                    idx += 4
                }
                false
            }
            else -> false
        }
    }

    /**
     * True when the payload is a standalone updatesTooLong result (the server cannot
     * replay the update gap; the caller should resync via updates.getState +
     * updates.getDifference, see TelegramDriveOps.recoverUpdates).
     */
    fun containsUpdatesTooLong(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        return TlReader(bytes).peekInt() == TL_UPDATES_TOO_LONG
    }
}
