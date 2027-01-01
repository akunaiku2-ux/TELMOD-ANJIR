/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Gerbang keamanan read-only di level byte TL: buka bungkus InvokeWithLayer/InitConnection lalu klasifikasi constructor ke READ, AUTH, atau WRITE.
 * Prinsipnya fail-closed — constructor asing yang nggak dikenal otomatis dianggap WRITE dan langsung diblokir pas read-only aktif.
 */

import vaultline.tl.TL_ACCOUNT_GET_PASSWORD
import vaultline.tl.TL_AUTH_CHECK_PASSWORD
import vaultline.tl.TL_AUTH_EXPORT_AUTH
import vaultline.tl.TL_AUTH_EXPORT_LOGIN_TOKEN
import vaultline.tl.TL_AUTH_IMPORT_AUTH
import vaultline.tl.TL_AUTH_IMPORT_BOT_AUTH
import vaultline.tl.TL_AUTH_IMPORT_LOGIN_TOKEN
import vaultline.tl.TL_AUTH_LOG_OUT
import vaultline.tl.TL_AUTH_RESEND_CODE
import vaultline.tl.TL_AUTH_SEND_CODE
import vaultline.tl.TL_AUTH_SIGN_IN
import vaultline.tl.TL_CHANNELS_CREATE_CHANNEL
import vaultline.tl.TL_CHANNELS_DELETE_MESSAGES
import vaultline.tl.TL_CHANNELS_EDIT_ADMIN
import vaultline.tl.TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS
import vaultline.tl.TL_CHANNELS_GET_CHANNELS
import vaultline.tl.TL_CHANNELS_GET_MESSAGES
import vaultline.tl.TL_CHANNELS_GET_PARTICIPANT
import vaultline.tl.TL_CHANNELS_GET_PARTICIPANTS
import vaultline.tl.TL_CHANNELS_INVITE_TO_CHANNEL
import vaultline.tl.TL_GET_FUTURE_SALTS
import vaultline.tl.TL_HELP_GET_APP_CONFIG
import vaultline.tl.TL_HELP_GET_CONFIG
import vaultline.tl.TL_HELP_GET_NEAREST_DC
import vaultline.tl.TL_INIT_CONNECTION
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_MESSAGES_DELETE_MESSAGES
import vaultline.tl.TL_MESSAGES_FORWARD_MESSAGES
import vaultline.tl.TL_MESSAGES_GET_DIALOGS
import vaultline.tl.TL_MESSAGES_GET_HISTORY
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TL_PING
import vaultline.tl.TL_PING_DELAY_DISCONNECT
import vaultline.tl.TL_RPC_DROP_ANSWER
import vaultline.tl.TL_UPDATES_GET_CHANNEL_DIFFERENCE
import vaultline.tl.TL_UPLOAD_GET_FILE
import vaultline.tl.TL_UPLOAD_GET_FILE_HASHES
import vaultline.tl.TL_UPLOAD_SAVE_BIG_FILE_PART
import vaultline.tl.TL_UPLOAD_SAVE_FILE_PART
import vaultline.tl.TL_USERS_GET_USERS
import vaultline.tl.TlReader

enum class MethodClass {
    READ,
    AUTH,
    WRITE,
}

object WriteGate {
    private val readConstructors = setOf(
        TL_PING,
        TL_PING_DELAY_DISCONNECT,
        TL_RPC_DROP_ANSWER,
        TL_GET_FUTURE_SALTS,
        TL_HELP_GET_CONFIG,
        TL_HELP_GET_NEAREST_DC,
        TL_HELP_GET_APP_CONFIG,
        TL_CHANNELS_GET_CHANNELS,
        TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS,
        TL_CHANNELS_GET_PARTICIPANTS,
        TL_CHANNELS_GET_PARTICIPANT,
        TL_CHANNELS_GET_MESSAGES,
        TL_MESSAGES_GET_DIALOGS,
        TL_MESSAGES_GET_HISTORY,
        TL_UPDATES_GET_CHANNEL_DIFFERENCE,
        TL_UPLOAD_GET_FILE,
        TL_UPLOAD_GET_FILE_HASHES,
        TL_USERS_GET_USERS,
    )

    private val authConstructors = setOf(
        TL_AUTH_SEND_CODE,
        TL_AUTH_RESEND_CODE,
        TL_AUTH_SIGN_IN,
        TL_AUTH_CHECK_PASSWORD,
        TL_AUTH_EXPORT_LOGIN_TOKEN,
        TL_AUTH_IMPORT_LOGIN_TOKEN,
        TL_AUTH_IMPORT_BOT_AUTH,
        TL_AUTH_EXPORT_AUTH,
        TL_AUTH_IMPORT_AUTH,
        TL_AUTH_LOG_OUT,
        TL_ACCOUNT_GET_PASSWORD,
    )

    private val writeConstructors = setOf(
        TL_UPLOAD_SAVE_FILE_PART,
        TL_UPLOAD_SAVE_BIG_FILE_PART,
        TL_CHANNELS_CREATE_CHANNEL,
        TL_CHANNELS_EDIT_ADMIN,
        TL_CHANNELS_DELETE_MESSAGES,
        TL_CHANNELS_INVITE_TO_CHANNEL,
        TL_MESSAGES_SEND_MEDIA,
        TL_MESSAGES_FORWARD_MESSAGES,
        TL_MESSAGES_DELETE_MESSAGES,
    )

    fun classify(serializedBody: ByteArray): MethodClass {
        if (serializedBody.size < 4) return MethodClass.WRITE
        val innerCtor = unwrapTopConstructor(serializedBody)
        return when (innerCtor) {
            in readConstructors -> MethodClass.READ
            in authConstructors -> MethodClass.AUTH
            in writeConstructors -> MethodClass.WRITE
            else -> MethodClass.WRITE
        }
    }

    fun isAllowed(serializedBody: ByteArray, readOnlyMode: Boolean): Boolean {
        if (!readOnlyMode) return true
        return classify(serializedBody) != MethodClass.WRITE
    }

    /**
     * Constructor tulis milik famili pesan percakapan (Stage 1 chat):
     * pengirimannya masa depan diatur `WriteScope.CHAT`, bukan DRIVE.
     */
    private val chatWriteConstructors = setOf(
        TL_MESSAGES_SEND_MEDIA,
        TL_MESSAGES_FORWARD_MESSAGES,
        TL_MESSAGES_DELETE_MESSAGES,
    )

    /**
     * Scope kewenangan untuk satu body ter-serialize: constructor tulis chat
     * → [WriteScope.CHAT]; selebihnya (termasuk body tak dikenal <4 byte)
     * → [WriteScope.DRIVE] sebagai fallback paling ketat karena semua
     * penulisan penyimpanan hidup adalah penulisan Drive.
     */
    fun writeScopeOf(serializedBody: ByteArray): WriteScope {
        if (serializedBody.size < 4) return WriteScope.DRIVE
        return if (unwrapTopConstructor(serializedBody) in chatWriteConstructors) {
            WriteScope.CHAT
        } else {
            WriteScope.DRIVE
        }
    }

    private fun unwrapTopConstructor(body: ByteArray): Int = runCatching {
        val reader = TlReader(body)
        var guard = 0
        while (reader.remaining >= 4 && guard < 8) {
            guard++
            val ctor = reader.readInt()
            when (ctor) {
                TL_INVOKE_WITH_LAYER -> {
                    if (reader.remaining < 4) return@runCatching ctor
                    reader.readInt() // layer
                }
                TL_INIT_CONNECTION -> {
                    if (reader.remaining < 8) return@runCatching ctor
                    val flags = reader.readInt()
                    reader.readInt() // api_id
                    repeat(6) { reader.readBytes() } // device_model, system_version, app_version, system_lang_code, lang_pack, lang_code
                    if ((flags and 1) != 0) return@runCatching ctor
                    if ((flags and 2) != 0) return@runCatching ctor
                }
                else -> return@runCatching ctor
            }
        }
        TL_MESSAGES_SEND_MEDIA
    }.getOrDefault(TL_MESSAGES_SEND_MEDIA)
}
