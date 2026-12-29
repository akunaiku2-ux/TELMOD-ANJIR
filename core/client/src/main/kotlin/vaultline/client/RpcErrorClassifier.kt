/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Nerjemahin kode & string error RPC Telegram yang kadang absurd (FLOOD_WAIT, MIGRATE, FILE_REFERENCE, AUTH_KEY_DUPLICATED, dll.)
 * jadi sealed action yang gampang diproses di layer koneksi, anjay rapi banget.
 */

sealed interface RpcAction {
    data class MigrateDc(val dcId: Int, val kind: String) : RpcAction
    data class FloodWait(val seconds: Int, val isSlowmode: Boolean = false) : RpcAction
    data object SessionDead : RpcAction
    data object AuthKeyDuplicated : RpcAction
    data object RefreshFileReference : RpcAction
    data class RetryMissingPart(val partIndex: Int) : RpcAction
    data object ResetUploadPart : RpcAction
    data object BugInvalidRange : RpcAction
    data object ChannelPermissionOrResolve : RpcAction
    data object WorkerWriteForbidden : RpcAction
    data object PartMessageMissing : RpcAction
    data object PeerFlood : RpcAction
    data object AccountFrozen : RpcAction
    data object RetryTransient : RpcAction
    data class FatalUnhandled(val code: Int, val message: String) : RpcAction
}

object RpcErrorClassifier {
    private val floodRegex = Regex("""^(?:FLOOD_WAIT|FLOOD_PREMIUM_WAIT)_(\d+)$""")
    private val slowmodeRegex = Regex("""^SLOWMODE_WAIT_(\d+)$""")
    private val migrateRegex = Regex("""^(FILE|PHONE|USER|NETWORK|STATS)_MIGRATE_(\d+)$""")
    private val missingPartRegex = Regex("""^FILE_PART_(\d+)_MISSING$""")

    fun classify(code: Int, rawMessage: String): RpcAction {
        val msg = rawMessage.trim()
        floodRegex.matchEntire(msg)?.let {
            return RpcAction.FloodWait(it.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 30)
        }
        slowmodeRegex.matchEntire(msg)?.let {
            return RpcAction.FloodWait(it.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 30, isSlowmode = true)
        }
        migrateRegex.matchEntire(msg)?.let {
            return RpcAction.MigrateDc(it.groupValues[2].toInt(), it.groupValues[1])
        }
        missingPartRegex.matchEntire(msg)?.let {
            return RpcAction.RetryMissingPart(it.groupValues[1].toInt())
        }
        return when {
            msg in setOf("AUTH_KEY_UNREGISTERED", "SESSION_REVOKED", "SESSION_EXPIRED", "USER_DEACTIVATED") ->
                RpcAction.SessionDead
            msg == "AUTH_KEY_DUPLICATED" -> RpcAction.AuthKeyDuplicated
            msg.startsWith("FILE_REFERENCE_") -> RpcAction.RefreshFileReference
            msg == "FILE_PARTS_INVALID" || msg == "FILE_PART_SIZE_CHANGED" -> RpcAction.ResetUploadPart
            msg == "OFFSET_INVALID" || msg == "LIMIT_INVALID" -> RpcAction.BugInvalidRange
            msg == "CHANNEL_PRIVATE" || msg == "CHANNEL_INVALID" -> RpcAction.ChannelPermissionOrResolve
            msg == "CHAT_ADMIN_REQUIRED" || msg == "CHAT_WRITE_FORBIDDEN" || msg == "USER_BANNED_IN_CHANNEL" ->
                RpcAction.WorkerWriteForbidden
            msg == "MESSAGE_ID_INVALID" -> RpcAction.PartMessageMissing
            msg == "PEER_FLOOD" -> RpcAction.PeerFlood
            msg == "FROZEN_METHOD_INVALID" -> RpcAction.AccountFrozen
            code == -500 || code == -503 || code == 500 -> RpcAction.RetryTransient
            else -> RpcAction.FatalUnhandled(code, msg)
        }
    }
}
