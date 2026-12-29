/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * State machine sans-IO MTProto 2.0 dari handshake PQ-DH sampe enkripsi paket, batching ACK, proteksi replay/gzip-bomb, plus kalibrasi ulang offset jam sekali pas session lama kebangun lagi.
 */

import vaultline.tl.ClientDhInnerData
import vaultline.tl.GzipCodec
import vaultline.tl.MtBadMsgNotification
import vaultline.tl.MtBadServerSalt
import vaultline.tl.MtContainer
import vaultline.tl.MtMsgsAck
import vaultline.tl.MtNewSessionCreated
import vaultline.tl.MtRpcError
import vaultline.tl.PqInnerDataDc
import vaultline.tl.ReqDhParams
import vaultline.tl.ReqPqMulti
import vaultline.tl.ResPq
import vaultline.tl.ServerDhInnerData
import vaultline.tl.ServerDhParams
import vaultline.tl.SetClientDhParams
import vaultline.tl.SetClientDhParamsAnswer
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_BAD_SERVER_SALT
import vaultline.tl.TL_DESTROY_SESSION_NONE
import vaultline.tl.TL_DESTROY_SESSION_OK
import vaultline.tl.TL_FUTURE_SALTS
import vaultline.tl.TL_GZIP_PACKED
import vaultline.tl.TL_MSGS_ACK
import vaultline.tl.TL_MSG_CONTAINER
import vaultline.tl.TL_MSG_DETAILED_INFO
import vaultline.tl.TL_MSG_NEW_DETAILED_INFO
import vaultline.tl.TL_MSG_RESEND_REQ
import vaultline.tl.TL_NEW_SESSION_CREATED
import vaultline.tl.TL_PONG
import vaultline.tl.TL_RPC_ANSWER_DROPPED
import vaultline.tl.TL_RPC_ANSWER_DROPPED_RUNNING
import vaultline.tl.TL_RPC_ANSWER_UNKNOWN
import vaultline.tl.TL_RPC_DROP_ANSWER
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.MtRpcDropAnswer
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.math.BigInteger
import java.security.SecureRandom

data class AuthKeyRecord(
    val authKey: ByteArray,
    val authKeyId: ByteArray,
    val serverSalt: Long,
    val timeOffsetMs: Long,
) {
    override fun toString(): String = "[REDACTED]"
}

data class OutgoingRequest(
    val requestId: Long,
    val body: ByteArray,
    val contentRelated: Boolean = true,
)

enum class ProtocolErrorCode {
    HANDSHAKE_FAILED,
    HANDSHAKE_TIMEOUT,
    INVALID_RECORD,
    REPLAY_OR_TIME_WINDOW,
    GZIP_LIMIT,
    UNKNOWN_ERROR,
}

data class ProtocolError(val code: ProtocolErrorCode, val detail: String)

sealed interface Input {
    data class Bytes(val data: ByteArray) : Input
    data class Send(val request: OutgoingRequest) : Input
    data class DropRequest(val requestId: Long) : Input
    data class Tick(val nowMs: Long) : Input
    data object TransportClosed : Input
}

sealed interface Output {
    data class Write(val data: ByteArray) : Output
    data class Response(val requestId: Long, val body: ByteArray) : Output
    data class RpcFailure(val requestId: Long, val code: Int, val message: String) : Output
    data class Update(val body: ByteArray) : Output
    data class AuthKeyCreated(val record: AuthKeyRecord) : Output
    data class SaltChanged(val salt: Long) : Output
    data class TimeOffsetChanged(val timeOffsetMs: Long) : Output
    data class BadMsgNotification(val errorCode: Int, val badMsgId: Long, val retrying: Boolean) : Output
    data class Fatal(val error: ProtocolError) : Output
}

interface Session {
    fun handle(input: Input): List<Output>
}

enum class HandshakeState {
    IDLE,
    WAIT_RES_PQ,
    WAIT_DH_PARAMS,
    WAIT_DH_GEN,
    READY,
    FAILED,
}

class MtprotoSession(
    private val dcId: Int,
    private val rsaKeys: List<MtprotoRsaPublicKey>,
    private val existingAuthKey: AuthKeyRecord? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val rng: SecureRandom = SecureRandom(),
) : Session {
    private var handshakeState: HandshakeState =
        if (existingAuthKey != null) HandshakeState.READY else HandshakeState.IDLE
    private var handshakeStartedMs: Long = 0L
    private var authKey: ByteArray? = existingAuthKey?.authKey?.copyOf()
    private var authKeyId: ByteArray? = existingAuthKey?.authKeyId?.copyOf()
    private var serverSalt: Long = existingAuthKey?.serverSalt ?: 0L
    private var timeOffsetMs: Long = existingAuthKey?.timeOffsetMs ?: 0L
    private var sessionId: Long = rng.nextLong()
    private var contentSeq: Int = 0
    private var lastOutgoingMsgId: Long = 0L

    private var nonce: ByteArray = ByteArray(16)
    private var serverNonce: ByteArray = ByteArray(16)
    private var newNonce: ByteArray = ByteArray(32)
    private var dhPrime: BigInteger = BigInteger.ZERO
    private var dhG: Int = 0
    private var dhGA: BigInteger = BigInteger.ZERO
    private var dhBBytes: ByteArray = ByteArray(0)
    private var dhRetryCount: Int = 0
    private var candidateAuthKey: ByteArray? = null
    private var candidateAuxHash: ByteArray? = null

    private val pendingAckIds = ArrayList<Long>()
    private var oldestAckMs: Long = 0L
    private val recentIncomingMsgIds = ArrayDeque<Long>()
    private val incomingMsgIdSet = HashSet<Long>()
    private val inflightByMsgId = LinkedHashMap<Long, OutgoingRequest>()
    private val msgIdByRequestId = HashMap<Long, Long>()
    private val badMsgRetriesByRequestId = HashMap<Long, Int>()
    private var resumedClockResyncAllowed: Boolean = existingAuthKey != null

    override fun handle(input: Input): List<Output> {
        val out = ArrayList<Output>()
        when (input) {
            is Input.Bytes -> handleIncoming(input.data, out)
            is Input.Send -> handleSend(input.request, out)
            is Input.DropRequest -> handleDropRequest(input.requestId, out)
            is Input.Tick -> handleTick(input.nowMs, out)
            Input.TransportClosed -> {
                inflightByMsgId.clear()
                msgIdByRequestId.clear()
                badMsgRetriesByRequestId.clear()
            }
        }
        return out
    }

    private fun handleDropRequest(requestId: Long, out: MutableList<Output>) {
        val msgId = msgIdByRequestId.remove(requestId) ?: return
        inflightByMsgId.remove(msgId)
        badMsgRetriesByRequestId.remove(requestId)
        if (handshakeState != HandshakeState.READY) return
        val dropBody = TlWriter(16).apply { MtRpcDropAnswer(msgId).serialize(this) }.toByteArray()
        val dropMsgId = nextOutgoingMsgId()
        val dropSeqNo = nextSeqNo(contentRelated = false)
        out.add(Output.Write(encryptMessage(dropMsgId, dropSeqNo, dropBody)))
    }

    fun startHandshake(nowMs: Long = clockMs()): List<Output> {
        if (handshakeState == HandshakeState.READY) return emptyList()
        handshakeStartedMs = nowMs
        rng.nextBytes(nonce)
        handshakeState = HandshakeState.WAIT_RES_PQ
        val writer = TlWriter(32)
        ReqPqMulti(nonce).serialize(writer)
        return listOf(Output.Write(wrapUnencrypted(writer.toByteArray())))
    }

    fun isReady(): Boolean = handshakeState == HandshakeState.READY

    private fun handleTick(nowMs: Long, out: MutableList<Output>) {
        if (handshakeState != HandshakeState.READY && handshakeState != HandshakeState.IDLE &&
            handshakeState != HandshakeState.FAILED && (nowMs - handshakeStartedMs) > HANDSHAKE_TIMEOUT_MS
        ) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_TIMEOUT, "Handshake timed out after 30s", out)
            return
        }
        if (handshakeState == HandshakeState.READY && pendingAckIds.isNotEmpty()) {
            val age = nowMs - oldestAckMs
            if (pendingAckIds.size >= ACK_BATCH_SIZE || age >= ACK_MAX_AGE_MS) {
                flushAcks(out)
            }
        }
    }

    private fun handleSend(request: OutgoingRequest, out: MutableList<Output>) {
        if (handshakeState != HandshakeState.READY) {
            out.add(Output.RpcFailure(request.requestId, -503, "MTPROTO_NOT_READY"))
            return
        }
        if (pendingAckIds.size >= ACK_BATCH_SIZE) {
            flushAcks(out)
        }
        val msgId = nextOutgoingMsgId()
        val seqNo = nextSeqNo(request.contentRelated)
        if (request.contentRelated) {
            inflightByMsgId[msgId] = request
            msgIdByRequestId[request.requestId] = msgId
        }
        out.add(Output.Write(encryptMessage(msgId, seqNo, request.body)))
    }

    private fun flushAcks(out: MutableList<Output>) {
        if (pendingAckIds.isEmpty()) return
        val ids = pendingAckIds.toList()
        pendingAckIds.clear()
        oldestAckMs = 0L
        val w = TlWriter(64)
        MtMsgsAck(ids).serialize(w)
        val msgId = nextOutgoingMsgId()
        val seqNo = nextSeqNo(contentRelated = false)
        out.add(Output.Write(encryptMessage(msgId, seqNo, w.toByteArray())))
    }

    private fun handleIncoming(packet: ByteArray, out: MutableList<Output>) {
        if (handshakeState == HandshakeState.FAILED) return
        if (packet.size < 20) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Packet too short")))
            return
        }
        val reader = TlReader(packet)
        val incomingKeyId = reader.readRaw(8)
        if (incomingKeyId.all { it == 0.toByte() }) {
            if (handshakeState == HandshakeState.READY) {
                out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Unexpected unencrypted packet in READY state")))
                return
            }
            val msgId = reader.readLong()
            val len = reader.readInt()
            if (len < 0 || len > reader.remaining) {
                failHandshake(ProtocolErrorCode.INVALID_RECORD, "Invalid unencrypted payload length", out)
                return
            }
            val body = reader.readRaw(len)
            updateClockFromServerMsgId(msgId)
            handleHandshakeBody(body, out)
        } else {
            decryptAndDispatch(packet, out)
        }
    }

    private fun handleHandshakeBody(body: ByteArray, out: MutableList<Output>) {
        try {
            when (handshakeState) {
                HandshakeState.WAIT_RES_PQ -> onResPq(body, out)
                HandshakeState.WAIT_DH_PARAMS -> onServerDhParams(body, out)
                HandshakeState.WAIT_DH_GEN -> onSetClientDhParamsAnswer(body, out)
                else -> failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Unexpected handshake state $handshakeState", out)
            }
        } catch (t: Exception) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, t.message ?: "Handshake error", out)
        }
    }

    private fun onResPq(body: ByteArray, out: MutableList<Output>) {
        val res = ResPq.decode(TlReader(body))
        if (!MtprotoCrypto.constantTimeEquals(res.nonce, nonce)) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "resPQ nonce mismatch", out)
            return
        }
        val matchedKey = rsaKeys.firstOrNull { key -> key.fingerprint in res.serverPublicKeyFingerprints }
        if (matchedKey == null) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "No trusted RSA key fingerprint matched", out)
            return
        }
        serverNonce = res.serverNonce
        rng.nextBytes(newNonce)
        val pq = MtprotoCrypto.fromUnsignedBytes(res.pq)
        if (pq <= BigInteger.ONE || pq > MAX_PQ) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Server provided out-of-range pq", out)
            return
        }
        val (p, q) = PrimeAndFactor.factorizePq(pq)
        val pBytes = MtprotoCrypto.toMinimalUnsignedBytes(p)
        val qBytes = MtprotoCrypto.toMinimalUnsignedBytes(q)

        val inner = TlWriter(160)
        PqInnerDataDc(res.pq, pBytes, qBytes, nonce, serverNonce, newNonce, dcId).serialize(inner)
        val encrypted = matchedKey.encryptRsaPad(inner.toByteArray(), rng)

        val req = TlWriter(384)
        ReqDhParams(nonce, serverNonce, pBytes, qBytes, matchedKey.fingerprint, encrypted).serialize(req)
        handshakeState = HandshakeState.WAIT_DH_PARAMS
        out.add(Output.Write(wrapUnencrypted(req.toByteArray())))
    }

    private fun onServerDhParams(body: ByteArray, out: MutableList<Output>) {
        val params = ServerDhParams.decode(TlReader(body))
        if (params !is ServerDhParams.Ok) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "server_DH_params_fail received", out)
            return
        }
        if (!MtprotoCrypto.constantTimeEquals(params.nonce, nonce) ||
            !MtprotoCrypto.constantTimeEquals(params.serverNonce, serverNonce)
        ) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "DH params nonce mismatch", out)
            return
        }
        val tmp = MtprotoCrypto.computeTempDhKeyIv(newNonce, serverNonce)
        val decrypted = MtprotoCrypto.aes256IgeDecrypt(tmp.key, tmp.iv, params.encryptedAnswer)
        MtprotoCrypto.zeroize(tmp.key, tmp.iv)
        if (decrypted.size < 20) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Decrypted DH answer too short", out)
            return
        }
        val answerHash = decrypted.copyOfRange(0, 20)
        val answerPayload = decrypted.copyOfRange(20, decrypted.size)
        val reader = TlReader(answerPayload)
        val inner = ServerDhInnerData.decode(reader)
        val actualAnswer = answerPayload.copyOfRange(0, reader.position)
        if (!MtprotoCrypto.constantTimeEquals(answerHash, MtprotoCrypto.sha1(actualAnswer))) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "DH answer hash mismatch", out)
            return
        }
        if (!MtprotoCrypto.constantTimeEquals(inner.nonce, nonce) ||
            !MtprotoCrypto.constantTimeEquals(inner.serverNonce, serverNonce)
        ) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "DH inner nonce mismatch", out)
            return
        }
        val p = MtprotoCrypto.fromUnsignedBytes(inner.dhPrime)
        val gA = MtprotoCrypto.fromUnsignedBytes(inner.gA)
        if (!PrimeAndFactor.validateDhParams(inner.g, p, rng) ||
            !PrimeAndFactor.validateDhPublicValue(gA, p)
        ) {
            failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "DH prime or g_a failed safety checks", out)
            return
        }
        dhPrime = p
        dhG = inner.g
        dhGA = gA
        timeOffsetMs = (inner.serverTime.toLong() * 1000L) - clockMs()
        sendClientDhParams(retryId = 0L, out = out)
    }

    private fun sendClientDhParams(retryId: Long, out: MutableList<Output>) {
        val gBig = BigInteger.valueOf(dhG.toLong())
        var gB: BigInteger
        do {
            if (dhBBytes.isNotEmpty()) MtprotoCrypto.zeroize(dhBBytes)
            dhBBytes = ByteArray(256)
            rng.nextBytes(dhBBytes)
            gB = gBig.modPow(MtprotoCrypto.fromUnsignedBytes(dhBBytes), dhPrime)
        } while (!PrimeAndFactor.validateDhPublicValue(gB, dhPrime))

        val bBig = MtprotoCrypto.fromUnsignedBytes(dhBBytes)
        val shared = dhGA.modPow(bBig, dhPrime)
        val keyBytes = MtprotoCrypto.toUnsignedBytes(shared, 256)
        val keyHash = MtprotoCrypto.sha1(keyBytes)
        candidateAuthKey = keyBytes
        candidateAuxHash = keyHash.copyOfRange(0, 8)

        val gBBytes = MtprotoCrypto.toUnsignedBytes(gB, 256)
        val inner = TlWriter(320)
        ClientDhInnerData(nonce, serverNonce, retryId, gBBytes).serialize(inner)
        val data = inner.toByteArray()
        val withHash = MtprotoCrypto.sha1(data) + data
        val padLen = (16 - (withHash.size % 16)) % 16
        val padded = if (padLen == 0) withHash else withHash + ByteArray(padLen).also { rng.nextBytes(it) }
        val tmp = MtprotoCrypto.computeTempDhKeyIv(newNonce, serverNonce)
        val encrypted = MtprotoCrypto.aes256IgeEncrypt(tmp.key, tmp.iv, padded)
        MtprotoCrypto.zeroize(tmp.key, tmp.iv)

        val req = TlWriter(384)
        SetClientDhParams(nonce, serverNonce, encrypted).serialize(req)
        handshakeState = HandshakeState.WAIT_DH_GEN
        out.add(Output.Write(wrapUnencrypted(req.toByteArray())))
    }

    private fun onSetClientDhParamsAnswer(body: ByteArray, out: MutableList<Output>) {
        val answer = SetClientDhParamsAnswer.decode(TlReader(body))
        val aux = candidateAuxHash ?: return failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Missing aux hash", out)
        val key = candidateAuthKey ?: return failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Missing auth key", out)
        when (answer) {
            is SetClientDhParamsAnswer.Ok -> {
                if (!MtprotoCrypto.constantTimeEquals(answer.nonce, nonce) ||
                    !MtprotoCrypto.constantTimeEquals(answer.serverNonce, serverNonce)
                ) {
                    failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "dh_gen_ok nonce mismatch", out)
                    return
                }
                val expected = MtprotoCrypto.sha1(newNonce, byteArrayOf(0x01), aux).copyOfRange(4, 20)
                if (!MtprotoCrypto.constantTimeEquals(answer.newNonceHash1, expected)) {
                    failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "new_nonce_hash1 mismatch", out)
                    return
                }
                val id = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
                val saltBytes = MtprotoCrypto.xor(newNonce.copyOfRange(0, 8), serverNonce.copyOfRange(0, 8))
                val initialSalt = readLeLong(saltBytes, 0)
                authKey = key
                authKeyId = id
                serverSalt = initialSalt
                handshakeState = HandshakeState.READY
                MtprotoCrypto.zeroize(dhBBytes, newNonce)
                candidateAuthKey = null
                candidateAuxHash = null
                out.add(Output.AuthKeyCreated(AuthKeyRecord(key.copyOf(), id.copyOf(), initialSalt, timeOffsetMs)))
            }
            is SetClientDhParamsAnswer.Retry -> {
                if (!MtprotoCrypto.constantTimeEquals(answer.nonce, nonce) ||
                    !MtprotoCrypto.constantTimeEquals(answer.serverNonce, serverNonce)
                ) {
                    failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "dh_gen_retry nonce mismatch", out)
                    return
                }
                val expected2 = MtprotoCrypto.sha1(newNonce, byteArrayOf(0x02), aux).copyOfRange(4, 20)
                if (!MtprotoCrypto.constantTimeEquals(answer.newNonceHash2, expected2)) {
                    failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "new_nonce_hash2 mismatch", out)
                    return
                }
                if (dhRetryCount >= MAX_DH_RETRIES) {
                    failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, "Exceeded DH retries", out)
                    return
                }
                dhRetryCount++
                val retryId = readLeLong(aux, 0)
                sendClientDhParams(retryId, out)
            }
            is SetClientDhParamsAnswer.Fail -> {
                val nonceOk = MtprotoCrypto.constantTimeEquals(answer.nonce, nonce) &&
                    MtprotoCrypto.constantTimeEquals(answer.serverNonce, serverNonce)
                val expected3 = MtprotoCrypto.sha1(newNonce, byteArrayOf(0x03), aux).copyOfRange(4, 20)
                val hashOk = MtprotoCrypto.constantTimeEquals(answer.newNonceHash3, expected3)
                val detail = when {
                    !nonceOk -> "dh_gen_fail received (nonce mismatch)"
                    !hashOk -> "dh_gen_fail received (new_nonce_hash3 mismatch)"
                    else -> "dh_gen_fail received"
                }
                failHandshake(ProtocolErrorCode.HANDSHAKE_FAILED, detail, out)
            }
        }
    }

    private fun failHandshake(code: ProtocolErrorCode, detail: String, out: MutableList<Output>) {
        handshakeState = HandshakeState.FAILED
        MtprotoCrypto.zeroize(dhBBytes, newNonce)
        candidateAuthKey?.let { MtprotoCrypto.zeroize(it) }
        candidateAuthKey = null
        candidateAuxHash = null
        out.add(Output.Fatal(ProtocolError(code, detail)))
    }

    private fun encryptMessage(msgId: Long, seqNo: Int, body: ByteArray): ByteArray {
        val key = checkNotNull(authKey)
        val keyId = checkNotNull(authKeyId)
        val inner = TlWriter(32 + body.size + 16)
        inner.writeLong(serverSalt)
        inner.writeLong(sessionId)
        inner.writeLong(msgId)
        inner.writeInt(seqNo)
        inner.writeInt(body.size)
        inner.writeRaw(body)
        val minPad = 12
        val rem = (inner.size + minPad) % 16
        val basePad = minPad + (if (rem == 0) 0 else (16 - rem))
        val maxExtraBlocks = ((1024 - basePad) / 16).coerceAtLeast(0)
        val extraBlocks = if (maxExtraBlocks > 0) rng.nextInt(minOf(maxExtraBlocks, MAX_RANDOM_PAD_BLOCKS) + 1) else 0
        val padLen = basePad + (extraBlocks * 16)
        val pad = ByteArray(padLen)
        rng.nextBytes(pad)
        inner.writeRaw(pad)
        val plain = inner.toByteArray()
        val msgKey = MtprotoCrypto.computeMsgKey2(key, plain, fromServer = false)
        val keyIv = MtprotoCrypto.deriveKdf2(key, msgKey, fromServer = false)
        val encrypted = MtprotoCrypto.aes256IgeEncrypt(keyIv.key, keyIv.iv, plain)
        MtprotoCrypto.zeroize(keyIv.key, keyIv.iv, plain, pad)
        return keyId + msgKey + encrypted
    }

    private fun decryptAndDispatch(packet: ByteArray, out: MutableList<Output>) {
        val key = authKey ?: return
        val keyId = authKeyId ?: return
        if (packet.size < 24 || (packet.size - 24) % 16 != 0) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Malformed record length")))
            return
        }
        val pktKeyId = packet.copyOfRange(0, 8)
        if (!MtprotoCrypto.constantTimeEquals(pktKeyId, keyId)) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "auth_key_id mismatch")))
            return
        }
        val msgKey = packet.copyOfRange(8, 24)
        val keyIv = MtprotoCrypto.deriveKdf2(key, msgKey, fromServer = true)
        val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, packet.copyOfRange(24, packet.size))
        MtprotoCrypto.zeroize(keyIv.key, keyIv.iv)
        val expectedMsgKey = MtprotoCrypto.computeMsgKey2(key, plain, fromServer = true)
        if (!MtprotoCrypto.constantTimeEquals(msgKey, expectedMsgKey)) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "msg_key verification failed")))
            return
        }
        if (plain.size < 32) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Inner payload truncated")))
            return
        }
        val r = TlReader(plain)
        r.readLong() // server salt
        val pktSessionId = r.readLong()
        if (pktSessionId != sessionId) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "session_id mismatch")))
            return
        }
        val msgId = r.readLong()
        val seqNo = r.readInt()
        val msgLen = r.readInt()
        val padLen = r.remaining - msgLen
        if (msgLen < 0 || msgLen % 4 != 0 || padLen < 12 || padLen > 1024) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Invalid padding or message length")))
            return
        }
        if ((msgId and 3L) != 1L && (msgId and 3L) != 3L) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.REPLAY_OR_TIME_WINDOW, "Invalid server msg_id parity")))
            return
        }
        val body = r.readRaw(msgLen)
        MtprotoCrypto.zeroize(plain)
        val allowClockWindowBypass = isClockSkewBadMsgForInflight(body)
        if (!recordIncomingMsgId(msgId, out, allowClockWindowBypass = allowClockWindowBypass)) {
            out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.REPLAY_OR_TIME_WINDOW, "Replay or out-of-window msg_id")))
            return
        }
        if ((seqNo and 1) == 1) {
            enqueueAck(msgId)
        }
        dispatchBody(msgId, body, out)
    }

    private fun isClockSkewBadMsgForInflight(body: ByteArray, gzipDepth: Int = 0): Boolean {
        if (body.size < 4) return false
        return runCatching {
            val br = TlReader(body)
            when (br.readInt()) {
                TL_BAD_MSG_NOTIFICATION -> {
                    if (body.size < 20) return@runCatching false
                    val bad = MtBadMsgNotification.decodeBody(br)
                    (bad.errorCode == 16 || bad.errorCode == 17) && inflightByMsgId.containsKey(bad.badMsgId)
                }
                TL_GZIP_PACKED -> {
                    if (gzipDepth >= MAX_GZIP_DEPTH) return@runCatching false
                    val unpacked = GzipCodec.gunzipBounded(br.readBytes())
                    isClockSkewBadMsgForInflight(unpacked, gzipDepth + 1)
                }
                TL_MSG_CONTAINER -> {
                    val entries = MtContainer.decodeBody(br)
                    entries.any { entry -> isClockSkewBadMsgForInflight(entry.body, gzipDepth) }
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun dispatchBody(msgId: Long, body: ByteArray, out: MutableList<Output>, gzipDepth: Int = 0) {
        if (body.size < 4) return
        val reader = TlReader(body)
        val ctor = reader.readInt()
        when (ctor) {
            TL_GZIP_PACKED -> {
                if (gzipDepth >= MAX_GZIP_DEPTH) {
                    out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.GZIP_LIMIT, "Nested gzip payload rejected")))
                    return
                }
                val packed = reader.readBytes()
                val unpacked = try {
                    GzipCodec.gunzipBounded(packed)
                } catch (_: Exception) {
                    out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.GZIP_LIMIT, "gzip payload rejected")))
                    return
                }
                dispatchBody(msgId, unpacked, out, gzipDepth + 1)
            }
            TL_MSG_CONTAINER -> {
                val entries = MtContainer.decodeBody(reader)
                for (entry in entries) {
                    if (entry.body.size >= 4 && TlReader(entry.body).peekInt() == TL_MSG_CONTAINER) {
                        out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Nested container rejected")))
                        return
                    }
                    if ((entry.msgId and 3L) != 1L && (entry.msgId and 3L) != 3L) {
                        out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.REPLAY_OR_TIME_WINDOW, "Invalid inner server msg_id parity")))
                        return
                    }
                    if (entry.msgId >= msgId) {
                        out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "Container inner msg_id must be lower than container msg_id")))
                        return
                    }
                    val allowBypass = isClockSkewBadMsgForInflight(entry.body, gzipDepth)
                    val accepted = recordIncomingMsgId(entry.msgId, out, allowClockWindowBypass = allowBypass)
                    if (accepted) {
                        dispatchBody(entry.msgId, entry.body, out, gzipDepth)
                    }
                    if ((entry.seqNo and 1) == 1) {
                        enqueueAck(entry.msgId)
                    }
                }
            }
            TL_RPC_RESULT -> {
                val reqMsgId = reader.readLong()
                val req = inflightByMsgId.remove(reqMsgId)
                if (req != null) {
                    msgIdByRequestId.remove(req.requestId)
                    badMsgRetriesByRequestId.remove(req.requestId)
                }
                if (reader.remaining >= 4 && reader.peekInt() == TL_RPC_ERROR) {
                    reader.readInt()
                    val err = MtRpcError.decodeBody(reader)
                    if (req != null) out.add(Output.RpcFailure(req.requestId, err.errorCode, err.errorMessage))
                } else if (reader.remaining >= 4 && reader.peekInt() == TL_GZIP_PACKED) {
                    reader.readInt()
                    val packed = reader.readBytes()
                    val unpacked = try {
                        GzipCodec.gunzipBounded(packed)
                    } catch (_: Exception) {
                        out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.GZIP_LIMIT, "gzip RPC result rejected")))
                        return
                    }
                    if (req != null) out.add(Output.Response(req.requestId, unpacked))
                } else {
                    val resultBody = reader.readRemainingBytes()
                    if (req != null) out.add(Output.Response(req.requestId, resultBody))
                }
            }
            TL_BAD_SERVER_SALT -> {
                val saltMsg = MtBadServerSalt.decodeBody(reader)
                serverSalt = saltMsg.newServerSalt
                out.add(Output.SaltChanged(serverSalt))
                resendInflight(saltMsg.badMsgId, out)
            }
            TL_BAD_MSG_NOTIFICATION -> {
                val bad = MtBadMsgNotification.decodeBody(reader)
                handleBadMsgNotification(bad, msgId, out)
            }
            TL_NEW_SESSION_CREATED -> {
                val created = MtNewSessionCreated.decodeBody(reader)
                serverSalt = created.serverSalt
                out.add(Output.SaltChanged(serverSalt))
                if (!pendingAckIds.contains(msgId)) {
                    enqueueAck(msgId)
                }
                val staleIds = inflightByMsgId.keys.filter { it < created.firstMsgId }
                for (oldMsgId in staleIds) {
                    resendInflight(oldMsgId, out)
                }
            }
            TL_MSG_RESEND_REQ -> {
                val requestedIds = reader.readVector { it.readLong() }
                for (oldMsgId in requestedIds) {
                    if (inflightByMsgId.containsKey(oldMsgId)) {
                        resendInflight(oldMsgId, out)
                    }
                }
            }
            TL_PONG -> {
                val pongMsgId = reader.readLong()
                val pingId = reader.readLong()
                val req = inflightByMsgId.remove(pongMsgId)
                if (req != null) {
                    msgIdByRequestId.remove(req.requestId)
                    badMsgRetriesByRequestId.remove(req.requestId)
                    out.add(Output.Response(req.requestId, body))
                }
                if (pingId == Long.MIN_VALUE) return
            }
            TL_MSGS_ACK,
            TL_FUTURE_SALTS,
            TL_MSG_DETAILED_INFO,
            TL_MSG_NEW_DETAILED_INFO,
            TL_RPC_ANSWER_UNKNOWN,
            TL_RPC_ANSWER_DROPPED_RUNNING,
            TL_RPC_ANSWER_DROPPED,
            TL_DESTROY_SESSION_OK,
            TL_DESTROY_SESSION_NONE,
            -> Unit
            else -> out.add(Output.Update(body))
        }
    }

    private fun handleBadMsgNotification(
        bad: MtBadMsgNotification,
        serverMsgId: Long,
        out: MutableList<Output>,
    ) {
        when (bad.errorCode) {
            16 -> {
                updateClockFromServerMsgId(serverMsgId)
                out.add(Output.TimeOffsetChanged(timeOffsetMs))
                val retrying = resendInflight(bad.badMsgId, out, bad.errorCode)
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying))
            }
            17 -> {
                // Reset monotonic high-water mark so recalibrated offset is not shadowed by a stale future msg_id.
                updateClockFromServerMsgId(serverMsgId)
                lastOutgoingMsgId = 0L
                out.add(Output.TimeOffsetChanged(timeOffsetMs))
                val retrying = resendInflight(bad.badMsgId, out, bad.errorCode)
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying))
            }
            20, 48, 64 -> {
                val retrying = resendInflight(bad.badMsgId, out, bad.errorCode)
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying))
            }
            32, 33 -> {
                sessionId = rng.nextLong()
                contentSeq = 0
                val retrying = resendAllInflight(out, bad.errorCode)
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying))
            }
            18, 19, 34, 35 -> {
                inflightByMsgId.remove(bad.badMsgId)?.let { removed ->
                    msgIdByRequestId.remove(removed.requestId)
                    badMsgRetriesByRequestId.remove(removed.requestId)
                }
                if (bad.errorCode == 18 || bad.errorCode == 19) {
                    sessionId = rng.nextLong()
                    contentSeq = 0
                }
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying = false))
                out.add(Output.Fatal(ProtocolError(ProtocolErrorCode.INVALID_RECORD, "bad_msg_notification code=${bad.errorCode}")))
            }
            else -> {
                val retrying = resendInflight(bad.badMsgId, out, bad.errorCode)
                out.add(Output.BadMsgNotification(bad.errorCode, bad.badMsgId, retrying))
            }
        }
    }

    private fun resendAllInflight(out: MutableList<Output>, badMsgCode: Int? = null): Boolean {
        val pending = inflightByMsgId.values.toList()
        inflightByMsgId.clear()
        msgIdByRequestId.clear()
        var anyRetried = false
        for (req in pending) {
            if (badMsgCode != null && !consumeBadMsgRetry(req.requestId, badMsgCode, out)) {
                return false
            }
            val newMsgId = nextOutgoingMsgId()
            val newSeq = nextSeqNo(req.contentRelated)
            inflightByMsgId[newMsgId] = req
            msgIdByRequestId[req.requestId] = newMsgId
            out.add(Output.Write(encryptMessage(newMsgId, newSeq, req.body)))
            anyRetried = true
        }
        return anyRetried
    }

    private fun resendInflight(oldMsgId: Long, out: MutableList<Output>, badMsgCode: Int? = null): Boolean {
        val req = inflightByMsgId.remove(oldMsgId) ?: return false
        msgIdByRequestId.remove(req.requestId)
        if (badMsgCode != null && !consumeBadMsgRetry(req.requestId, badMsgCode, out)) {
            return false
        }
        val newMsgId = nextOutgoingMsgId()
        val newSeq = nextSeqNo(req.contentRelated)
        inflightByMsgId[newMsgId] = req
        msgIdByRequestId[req.requestId] = newMsgId
        out.add(Output.Write(encryptMessage(newMsgId, newSeq, req.body)))
        return true
    }

    private fun consumeBadMsgRetry(requestId: Long, badMsgCode: Int, out: MutableList<Output>): Boolean {
        val nextAttempt = (badMsgRetriesByRequestId[requestId] ?: 0) + 1
        if (nextAttempt > MAX_BAD_MSG_RETRIES) {
            badMsgRetriesByRequestId.remove(requestId)
            out.add(
                Output.Fatal(
                    ProtocolError(
                        ProtocolErrorCode.REPLAY_OR_TIME_WINDOW,
                        "bad_msg_notification code=$badMsgCode persisted after $MAX_BAD_MSG_RETRIES retries",
                    ),
                ),
            )
            return false
        }
        badMsgRetriesByRequestId[requestId] = nextAttempt
        return true
    }

    private fun enqueueAck(msgId: Long) {
        if (pendingAckIds.isEmpty()) oldestAckMs = clockMs()
        if (pendingAckIds.size < MAX_PENDING_ACKS) pendingAckIds.add(msgId)
    }

    private fun recordIncomingMsgId(
        msgId: Long,
        out: MutableList<Output>,
        allowClockWindowBypass: Boolean = false,
    ): Boolean {
        val nowSec = (clockMs() + timeOffsetMs) / 1000L
        val msgSec = msgId ushr 32
        if (!allowClockWindowBypass && (msgSec < nowSec - 300L || msgSec > nowSec + 30L)) {
            // If this is the very first authenticated server packet on a resumed session
            // (already verified via msg_key + session_id + server msg_id parity), recalibrate
            // the persisted clock offset once instead of looping forever after device clock drift.
            if (resumedClockResyncAllowed && recentIncomingMsgIds.isEmpty()) {
                resumedClockResyncAllowed = false
                updateClockFromServerMsgId(msgId)
                out.add(Output.TimeOffsetChanged(timeOffsetMs))
            } else {
                return false
            }
        }
        resumedClockResyncAllowed = false
        if (incomingMsgIdSet.contains(msgId)) return false
        if (recentIncomingMsgIds.size >= MAX_REPLAY_IDS) {
            val minSeen = recentIncomingMsgIds.minOrNull() ?: Long.MIN_VALUE
            if (msgId < minSeen) return false
        }
        recentIncomingMsgIds.addLast(msgId)
        incomingMsgIdSet.add(msgId)
        while (recentIncomingMsgIds.size > MAX_REPLAY_IDS) {
            incomingMsgIdSet.remove(recentIncomingMsgIds.removeFirst())
        }
        return true
    }

    private fun updateClockFromServerMsgId(serverMsgId: Long) {
        val serverSec = serverMsgId ushr 32
        timeOffsetMs = (serverSec * 1000L) - clockMs()
    }

    private fun nextOutgoingMsgId(): Long {
        val nowMs = clockMs() + timeOffsetMs
        val sec = nowMs / 1000L
        val frac = ((nowMs % 1000L) * 4_294_967L) / 1000L
        var msgId = (sec shl 32) or (frac and 0xFFFFFFFCL)
        if (msgId <= lastOutgoingMsgId) msgId = lastOutgoingMsgId + 4L
        lastOutgoingMsgId = msgId
        return msgId
    }

    private fun nextSeqNo(contentRelated: Boolean): Int {
        val base = contentSeq * 2
        if (contentRelated) {
            contentSeq++
            return base + 1
        }
        return base
    }

    private fun wrapUnencrypted(body: ByteArray): ByteArray {
        val w = TlWriter(20 + body.size)
        w.writeLong(0L)
        w.writeLong(nextOutgoingMsgId())
        w.writeInt(body.size)
        w.writeRaw(body)
        return w.toByteArray()
    }

    private fun readLeLong(buf: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0..7) v = v or ((buf[off + i].toLong() and 0xFFL) shl (i * 8))
        return v
    }

    companion object {
        const val HANDSHAKE_TIMEOUT_MS: Long = 30_000L
        const val MAX_DH_RETRIES: Int = 5
        const val ACK_BATCH_SIZE: Int = 16
        const val ACK_MAX_AGE_MS: Long = 2_000L
        const val MAX_REPLAY_IDS: Int = 512
        const val MAX_PENDING_ACKS: Int = 256
        const val MAX_GZIP_DEPTH: Int = 2
        const val MAX_BAD_MSG_RETRIES: Int = 3
        const val MAX_RANDOM_PAD_BLOCKS: Int = 8
        private val MAX_PQ: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)
    }
}
