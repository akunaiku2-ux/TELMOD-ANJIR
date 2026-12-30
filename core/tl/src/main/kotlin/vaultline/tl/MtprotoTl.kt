/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Definisi TL level transport MTProto: resPQ, DH params, msg_container, ACK, ping, bad_server_salt, future_salts, msgs_state_req/info, sampe GzipCodec yang ngebatasin ukuran ekstrak biar aman dari gzip bomb.
 */

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

const val TL_MSG_CONTAINER: Int = 0x73f1f8dc
const val TL_GZIP_PACKED: Int = 0x3072cfa1
const val TL_RPC_RESULT: Int = 0xf35c6d01L.toInt()
const val TL_RPC_ERROR: Int = 0x2144ca19
const val TL_MSGS_ACK: Int = 0x62d6b459
const val TL_BAD_MSG_NOTIFICATION: Int = 0xa7eff811L.toInt()
const val TL_BAD_SERVER_SALT: Int = 0xedab447bL.toInt()
const val TL_NEW_SESSION_CREATED: Int = 0x9ec20908L.toInt()
const val TL_PONG: Int = 0x347773c5
const val TL_REQ_PQ_MULTI: Int = 0xbe7e8ef1L.toInt()
const val TL_RES_PQ: Int = 0x05162463
const val TL_PQ_INNER_DATA: Int = 0x83c95aecL.toInt()
const val TL_PQ_INNER_DATA_DC: Int = 0xa9f55f95L.toInt()
const val TL_REQ_DH_PARAMS: Int = 0xd712e4beL.toInt()
const val TL_SERVER_DH_PARAMS_OK: Int = 0xd0e8075cL.toInt()
const val TL_SERVER_DH_PARAMS_FAIL: Int = 0x79cb045d
const val TL_SERVER_DH_INNER_DATA: Int = 0xb5890dbaL.toInt()
const val TL_SET_CLIENT_DH_PARAMS: Int = 0xf5045f1fL.toInt()
const val TL_CLIENT_DH_INNER_DATA: Int = 0x6643b654
const val TL_DH_GEN_OK: Int = 0x3bcbf734
const val TL_DH_GEN_RETRY: Int = 0x46dc1fb9
const val TL_DH_GEN_FAIL: Int = 0xa69dae02L.toInt()
const val TL_PING: Int = 0x7abe77ec
const val TL_PING_DELAY_DISCONNECT: Int = 0xf3427b8cL.toInt()
const val TL_RPC_DROP_ANSWER: Int = 0x58e4a740
const val TL_GET_FUTURE_SALTS: Int = 0xb921bd04L.toInt()
const val TL_DESTROY_SESSION: Int = 0xe7512126L.toInt()
const val TL_DESTROY_SESSION_OK: Int = 0xe22045fcL.toInt()
const val TL_DESTROY_SESSION_NONE: Int = 0x62d350c9
const val TL_FUTURE_SALTS: Int = 0xae500895L.toInt()
const val TL_MSG_DETAILED_INFO: Int = 0x276d3ec6
const val TL_MSG_NEW_DETAILED_INFO: Int = 0x809db6dfL.toInt()
const val TL_RPC_ANSWER_UNKNOWN: Int = 0x5e2ad36e
const val TL_RPC_ANSWER_DROPPED_RUNNING: Int = 0xcd78e586L.toInt()
const val TL_RPC_ANSWER_DROPPED: Int = 0xa43ad8b7L.toInt()
const val TL_MSG_RESEND_REQ: Int = 0x7d861a08
const val TL_MSG_RESEND_ANS_REQ: Int = 0x8610baebL.toInt()
const val TL_MSGS_STATE_REQ: Int = 0xda69fb52L.toInt()
const val TL_MSGS_STATE_INFO: Int = 0x04deb57d
const val TL_MSGS_ALL_INFO: Int = 0x8cc0d131L.toInt()
const val TL_FUTURE_SALT: Int = 0x0949d9dc

object GzipCodec {
    const val MAX_DECOMPRESSED_BYTES: Int = 32 * 1024 * 1024

    fun gunzipBounded(compressed: ByteArray, maxBytes: Int = MAX_DECOMPRESSED_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gis ->
            var total = 0
            while (true) {
                val read = gis.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) throw TlException.LengthOutOfRange(total.toLong())
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }

    fun gzip(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw) }
        return out.toByteArray()
    }
}

class ReqPqMulti(val nonce: ByteArray) : TlObject {
    override val constructorId: Int = TL_REQ_PQ_MULTI
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt128(nonce)
    }
}

class ResPq(
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val pq: ByteArray,
    val serverPublicKeyFingerprints: List<Long>,
) : TlObject {
    override val constructorId: Int = TL_RES_PQ
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt128(nonce)
        writer.writeInt128(serverNonce)
        writer.writeBytes(pq)
        writer.writeVector(serverPublicKeyFingerprints) { w, v -> w.writeLong(v) }
    }

    companion object {
        fun decode(reader: TlReader): ResPq {
            val id = reader.readInt()
            if (id != TL_RES_PQ) throw TlException.UnknownConstructor(id, "ResPQ")
            return ResPq(
                nonce = reader.readInt128(),
                serverNonce = reader.readInt128(),
                pq = reader.readBytes(),
                serverPublicKeyFingerprints = reader.readVector { it.readLong() },
            )
        }
    }
}

class PqInnerDataDc(
    val pq: ByteArray,
    val p: ByteArray,
    val q: ByteArray,
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val newNonce: ByteArray,
    val dc: Int,
) : TlObject {
    override val constructorId: Int = TL_PQ_INNER_DATA_DC
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeBytes(pq)
        writer.writeBytes(p)
        writer.writeBytes(q)
        writer.writeInt128(nonce)
        writer.writeInt128(serverNonce)
        writer.writeInt256(newNonce)
        writer.writeInt(dc)
    }
}

class ReqDhParams(
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val p: ByteArray,
    val q: ByteArray,
    val publicKeyFingerprint: Long,
    val encryptedData: ByteArray,
) : TlObject {
    override val constructorId: Int = TL_REQ_DH_PARAMS
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt128(nonce)
        writer.writeInt128(serverNonce)
        writer.writeBytes(p)
        writer.writeBytes(q)
        writer.writeLong(publicKeyFingerprint)
        writer.writeBytes(encryptedData)
    }
}

sealed interface ServerDhParams {
    class Ok(
        val nonce: ByteArray,
        val serverNonce: ByteArray,
        val encryptedAnswer: ByteArray,
    ) : ServerDhParams

    class Fail(
        val nonce: ByteArray,
        val serverNonce: ByteArray,
        val newNonceHash: ByteArray,
    ) : ServerDhParams

    companion object {
        fun decode(reader: TlReader): ServerDhParams = when (val id = reader.readInt()) {
            TL_SERVER_DH_PARAMS_OK -> Ok(reader.readInt128(), reader.readInt128(), reader.readBytes())
            TL_SERVER_DH_PARAMS_FAIL -> Fail(reader.readInt128(), reader.readInt128(), reader.readInt128())
            else -> throw TlException.UnknownConstructor(id, "Server_DH_Params")
        }
    }
}

class ServerDhInnerData(
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val g: Int,
    val dhPrime: ByteArray,
    val gA: ByteArray,
    val serverTime: Int,
) {
    companion object {
        fun decode(reader: TlReader): ServerDhInnerData {
            val id = reader.readInt()
            if (id != TL_SERVER_DH_INNER_DATA) {
                throw TlException.UnknownConstructor(id, "Server_DH_inner_data")
            }
            return ServerDhInnerData(
                nonce = reader.readInt128(),
                serverNonce = reader.readInt128(),
                g = reader.readInt(),
                dhPrime = reader.readBytes(),
                gA = reader.readBytes(),
                serverTime = reader.readInt(),
            )
        }
    }
}

class ClientDhInnerData(
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val retryId: Long,
    val gB: ByteArray,
) : TlObject {
    override val constructorId: Int = TL_CLIENT_DH_INNER_DATA
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt128(nonce)
        writer.writeInt128(serverNonce)
        writer.writeLong(retryId)
        writer.writeBytes(gB)
    }
}

class SetClientDhParams(
    val nonce: ByteArray,
    val serverNonce: ByteArray,
    val encryptedData: ByteArray,
) : TlObject {
    override val constructorId: Int = TL_SET_CLIENT_DH_PARAMS
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt128(nonce)
        writer.writeInt128(serverNonce)
        writer.writeBytes(encryptedData)
    }
}

sealed interface SetClientDhParamsAnswer {
    class Ok(val nonce: ByteArray, val serverNonce: ByteArray, val newNonceHash1: ByteArray) :
        SetClientDhParamsAnswer

    class Retry(val nonce: ByteArray, val serverNonce: ByteArray, val newNonceHash2: ByteArray) :
        SetClientDhParamsAnswer

    class Fail(val nonce: ByteArray, val serverNonce: ByteArray, val newNonceHash3: ByteArray) :
        SetClientDhParamsAnswer

    companion object {
        fun decode(reader: TlReader): SetClientDhParamsAnswer = when (val id = reader.readInt()) {
            TL_DH_GEN_OK -> Ok(reader.readInt128(), reader.readInt128(), reader.readInt128())
            TL_DH_GEN_RETRY -> Retry(reader.readInt128(), reader.readInt128(), reader.readInt128())
            TL_DH_GEN_FAIL -> Fail(reader.readInt128(), reader.readInt128(), reader.readInt128())
            else -> throw TlException.UnknownConstructor(id, "Set_client_DH_params_answer")
        }
    }
}

class MtMsgsAck(val msgIds: List<Long>) : TlObject {
    override val constructorId: Int = TL_MSGS_ACK
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeVector(msgIds) { w, v -> w.writeLong(v) }
    }
}

class MtPing(val pingId: Long) : TlObject {
    override val constructorId: Int = TL_PING
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(pingId)
    }
}

class MtPingDelayDisconnect(val pingId: Long, val disconnectDelay: Int) : TlObject {
    override val constructorId: Int = TL_PING_DELAY_DISCONNECT
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(pingId)
        writer.writeInt(disconnectDelay)
    }
}

class MtRpcDropAnswer(val reqMsgId: Long) : TlObject {
    override val constructorId: Int = TL_RPC_DROP_ANSWER
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(reqMsgId)
    }
}

class MtDestroySession(val sessionId: Long) : TlObject {
    override val constructorId: Int = TL_DESTROY_SESSION
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(sessionId)
    }
}

class MtRpcError(val errorCode: Int, val errorMessage: String) {
    companion object {
        fun decodeBody(reader: TlReader): MtRpcError = MtRpcError(
            errorCode = reader.readInt(),
            errorMessage = reader.readString(),
        )
    }
}

class MtBadMsgNotification(val badMsgId: Long, val badMsgSeqno: Int, val errorCode: Int) {
    companion object {
        fun decodeBody(reader: TlReader): MtBadMsgNotification = MtBadMsgNotification(
            badMsgId = reader.readLong(),
            badMsgSeqno = reader.readInt(),
            errorCode = reader.readInt(),
        )
    }
}

class MtBadServerSalt(
    val badMsgId: Long,
    val badMsgSeqno: Int,
    val errorCode: Int,
    val newServerSalt: Long,
) {
    companion object {
        fun decodeBody(reader: TlReader): MtBadServerSalt = MtBadServerSalt(
            badMsgId = reader.readLong(),
            badMsgSeqno = reader.readInt(),
            errorCode = reader.readInt(),
            newServerSalt = reader.readLong(),
        )
    }
}

class MtNewSessionCreated(
    val firstMsgId: Long,
    val uniqueId: Long,
    val serverSalt: Long,
) {
    companion object {
        fun decodeBody(reader: TlReader): MtNewSessionCreated = MtNewSessionCreated(
            firstMsgId = reader.readLong(),
            uniqueId = reader.readLong(),
            serverSalt = reader.readLong(),
        )
    }
}

class MtGetFutureSalts(val num: Int) : TlObject {
    override val constructorId: Int = TL_GET_FUTURE_SALTS
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt(num.coerceIn(1, 64))
    }
}

data class MtFutureSalt(
    val validSince: Int,
    val validUntil: Int,
    val salt: Long,
) {
    companion object {
        /** Decodes bare `future_salt` element inside `future_salts.salts:vector<future_salt>`. */
        fun decodeBare(reader: TlReader): MtFutureSalt = MtFutureSalt(
            validSince = reader.readInt(),
            validUntil = reader.readInt(),
            salt = reader.readLong(),
        )
    }
}

data class MtFutureSalts(
    val reqMsgId: Long,
    val now: Int,
    val salts: List<MtFutureSalt>,
) {
    companion object {
        const val MAX_SALTS: Int = 64

        fun decodeBody(reader: TlReader): MtFutureSalts {
            val reqMsgId = reader.readLong()
            val now = reader.readInt()
            // Per schemas/mtproto.tl: salts is a BARE vector<future_salt> (no Vector/FutureSalt ctor IDs).
            val count = reader.readInt()
            if (count < 0 || count > MAX_SALTS) throw TlException.LengthOutOfRange(count.toLong())
            val out = ArrayList<MtFutureSalt>(count)
            repeat(count) {
                out.add(MtFutureSalt.decodeBare(reader))
            }
            return MtFutureSalts(reqMsgId = reqMsgId, now = now, salts = out)
        }
    }
}

class MtMsgsStateReq(val msgIds: List<Long>) : TlObject {
    override val constructorId: Int = TL_MSGS_STATE_REQ
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeVector(msgIds) { w, v -> w.writeLong(v) }
    }

    companion object {
        const val MAX_IDS: Int = 8192

        fun decodeBody(reader: TlReader): MtMsgsStateReq {
            val ids = reader.readVector { it.readLong() }
            if (ids.size > MAX_IDS) throw TlException.LengthOutOfRange(ids.size.toLong())
            return MtMsgsStateReq(ids)
        }
    }
}

class MtMsgsStateInfo(val reqMsgId: Long, val info: ByteArray) : TlObject {
    override val constructorId: Int = TL_MSGS_STATE_INFO
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(reqMsgId)
        writer.writeBytes(info)
    }

    companion object {
        fun decodeBody(reader: TlReader): MtMsgsStateInfo = MtMsgsStateInfo(
            reqMsgId = reader.readLong(),
            info = reader.readBytes(),
        )
    }
}

class MtMsgsAllInfo(val msgIds: List<Long>, val info: ByteArray) {
    companion object {
        fun decodeBody(reader: TlReader): MtMsgsAllInfo = MtMsgsAllInfo(
            msgIds = reader.readVector { it.readLong() },
            info = reader.readBytes(),
        )
    }
}

data class MtContainerEntry(val msgId: Long, val seqNo: Int, val body: ByteArray)

object MtContainer {
    const val MAX_MESSAGES: Int = 1020
    const val MAX_BYTES: Int = 1024 * 1024

    fun serialize(entries: List<MtContainerEntry>): ByteArray {
        require(entries.size <= MAX_MESSAGES) { "Container exceeds $MAX_MESSAGES messages" }
        val w = TlWriter(256)
        w.writeInt(TL_MSG_CONTAINER)
        w.writeInt(entries.size)
        for (e in entries) {
            w.writeLong(e.msgId)
            w.writeInt(e.seqNo)
            w.writeInt(e.body.size)
            w.writeRaw(e.body)
        }
        return w.toByteArray()
    }

    fun decodeBody(reader: TlReader): List<MtContainerEntry> {
        val count = reader.readInt()
        if (count < 0 || count > MAX_MESSAGES) throw TlException.LengthOutOfRange(count.toLong())
        val out = ArrayList<MtContainerEntry>(count.coerceAtMost(64))
        var totalBytes = 0L
        repeat(count) {
            val msgId = reader.readLong()
            val seqNo = reader.readInt()
            val len = reader.readInt()
            if (len < 4 || len % 4 != 0 || len > reader.remaining || len > MAX_BYTES) {
                throw TlException.LengthOutOfRange(len.toLong())
            }
            totalBytes += len.toLong()
            if (totalBytes > MAX_BYTES) throw TlException.LengthOutOfRange(totalBytes)
            out.add(MtContainerEntry(msgId, seqNo, reader.readRaw(len)))
        }
        return out
    }
}
