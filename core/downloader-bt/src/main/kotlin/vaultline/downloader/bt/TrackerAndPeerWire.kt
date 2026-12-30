/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.downloader.bt

/**
 * Klien tracker HTTP/HTTPS (BEP 3/23 + redirect 30x) dan UDP tracker (BEP 15 + retry), plus mesin TCP Peer Wire Protocol (BEP 3 + BEP 9/10 ut_metadata) dengan daftar tracker publik cadangan, cancel socket instan, pipelining 8 blok (128 KiB), seleksi prioritas file live, klaim piece paralel, dan mode sekuensial/acak.
 */

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vaultline.model.TorrentFilePriority
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import kotlin.random.Random

data class PeerEndpoint(val host: String, val port: Int)

data class TrackerAnnounceResponse(
    val intervalSec: Int,
    val peers: List<PeerEndpoint>,
)

object CompactPeersDecoder {
    fun decodeV4(compact: ByteArray): List<PeerEndpoint> {
        if (compact.size % 6 != 0) return emptyList()
        val out = ArrayList<PeerEndpoint>(compact.size / 6)
        var i = 0
        while (i + 6 <= compact.size) {
            val ip = "${compact[i].toInt() and 0xFF}.${compact[i + 1].toInt() and 0xFF}.${compact[i + 2].toInt() and 0xFF}.${compact[i + 3].toInt() and 0xFF}"
            val port = ((compact[i + 4].toInt() and 0xFF) shl 8) or (compact[i + 5].toInt() and 0xFF)
            if (port > 0) out.add(PeerEndpoint(ip, port))
            i += 6
        }
        return out
    }
}

object UdpTrackerCodec {
    const val MAGIC_CONNECTION_ID: Long = 0x41727101980L
    const val ACTION_CONNECT: Int = 0
    const val ACTION_ANNOUNCE: Int = 1

    fun encodeConnectRequest(transactionId: Int): ByteArray =
        ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
            .putLong(MAGIC_CONNECTION_ID)
            .putInt(ACTION_CONNECT)
            .putInt(transactionId)
            .array()

    fun decodeConnectResponse(packet: ByteArray, expectedTxId: Int): Long {
        require(packet.size >= 16) { "UDP connect response too short" }
        val bb = ByteBuffer.wrap(packet).order(ByteOrder.BIG_ENDIAN)
        val action = bb.int
        val txId = bb.int
        val connId = bb.long
        require(action == ACTION_CONNECT) { "Unexpected UDP tracker action: $action" }
        require(txId == expectedTxId) { "UDP tracker transaction id mismatch" }
        return connId
    }

    fun encodeAnnounceRequest(
        connectionId: Long,
        transactionId: Int,
        infoHash: ByteArray,
        peerId: ByteArray,
        downloaded: Long,
        left: Long,
        uploaded: Long,
        event: Int = 2, // 2 = started
        port: Int = 6881,
    ): ByteArray {
        require(infoHash.size == 20 && peerId.size == 20)
        return ByteBuffer.allocate(98).order(ByteOrder.BIG_ENDIAN)
            .putLong(connectionId)
            .putInt(ACTION_ANNOUNCE)
            .putInt(transactionId)
            .put(infoHash)
            .put(peerId)
            .putLong(downloaded)
            .putLong(left)
            .putLong(uploaded)
            .putInt(event)
            .putInt(0) // IP address default
            .putInt(Random.nextInt())
            .putInt(-1) // num_want default
            .putShort(port.toShort())
            .array()
    }

    fun decodeAnnounceResponse(packet: ByteArray, expectedTxId: Int): TrackerAnnounceResponse {
        require(packet.size >= 20) { "UDP announce response too short" }
        val bb = ByteBuffer.wrap(packet).order(ByteOrder.BIG_ENDIAN)
        val action = bb.int
        val txId = bb.int
        require(action == ACTION_ANNOUNCE) { "Unexpected UDP announce action: $action" }
        require(txId == expectedTxId) { "UDP announce txId mismatch" }
        val interval = bb.int
        bb.int // leechers
        bb.int // seeders
        val peersBytes = packet.copyOfRange(20, packet.size)
        return TrackerAnnounceResponse(intervalSec = interval.coerceAtLeast(30), peers = CompactPeersDecoder.decodeV4(peersBytes))
    }
}

class TrackerClient {
    companion object {
        val DEFAULT_PUBLIC_TRACKERS = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://tracker.torrent.eu.org:451/announce",
            "udp://exodus.desync.com:6969/announce",
            "udp://open.demonii.com:1337/announce",
            "udp://explodie.org:6969/announce",
            "udp://tracker.dler.org:6969/announce",
            "udp://tracker.ololosh.space:6969/announce",
            "http://tracker.opentrackr.org:1337/announce",
            "https://tracker.tamersunion.org:443/announce",
            "https://tracker.bt4g.com:443/announce",
        )
    }

    suspend fun announce(
        trackerUrl: String,
        infoHash: ByteArray,
        peerId: ByteArray,
        downloaded: Long,
        left: Long,
        uploaded: Long,
        port: Int = 6881,
    ): TrackerAnnounceResponse = withContext(Dispatchers.IO) {
        val uri = URI(trackerUrl)
        when (uri.scheme?.lowercase(Locale.ROOT)) {
            "http", "https" -> announceHttp(trackerUrl, infoHash, peerId, downloaded, left, uploaded, port)
            "udp" -> announceUdp(uri, infoHash, peerId, downloaded, left, uploaded, port)
            else -> throw IllegalArgumentException("Unsupported tracker scheme: ${uri.scheme}")
        }
    }

    private fun announceHttp(
        trackerUrl: String,
        infoHash: ByteArray,
        peerId: ByteArray,
        downloaded: Long,
        left: Long,
        uploaded: Long,
        port: Int,
    ): TrackerAnnounceResponse {
        val sep = if (trackerUrl.contains('?')) '&' else '?'
        val encodedHash = percentEncodeRaw(infoHash)
        val encodedPeerId = percentEncodeRaw(peerId)
        var currentUrl = "$trackerUrl${sep}info_hash=$encodedHash&peer_id=$encodedPeerId&port=$port&uploaded=$uploaded&downloaded=$downloaded&left=$left&compact=1&numwant=100"
        var redirects = 0
        while (redirects < 4) {
            val conn = URL(currentUrl).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 7_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", "Vaultline/1.0")
            try {
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")?.trim()
                    if (!loc.isNullOrBlank()) {
                        currentUrl = URI(currentUrl).resolve(loc).toString()
                        redirects++
                        continue
                    }
                }
                if (code !in 200..299) error("Tracker HTTP $code")
                val body = conn.inputStream.use { it.readBytes() }
                val dict = Bencode.decode(body, enforceTorrentSizeLimit = false, requireSortedKeys = false) as? BencodeValue.DictVal
                    ?: error("Invalid tracker response")
                dict.getString("failure reason")?.let { error("Tracker error: $it") }
                val interval = (dict.getLong("interval") ?: 1800L).toInt().coerceAtLeast(30)
                val peersVal = dict["peers"]
                val peers = when (peersVal) {
                    is BencodeValue.BytesVal -> CompactPeersDecoder.decodeV4(peersVal.value)
                    is BencodeValue.ListVal -> peersVal.items.mapNotNull { entry ->
                        val d = entry as? BencodeValue.DictVal ?: return@mapNotNull null
                        val ip = d.getString("ip") ?: return@mapNotNull null
                        val p = d.getLong("port")?.toInt() ?: return@mapNotNull null
                        PeerEndpoint(ip, p)
                    }
                    else -> emptyList()
                }
                return TrackerAnnounceResponse(interval, peers)
            } finally {
                conn.disconnect()
            }
        }
        error("Too many tracker redirects")
    }

    private fun announceUdp(
        uri: URI,
        infoHash: ByteArray,
        peerId: ByteArray,
        downloaded: Long,
        left: Long,
        uploaded: Long,
        port: Int,
    ): TrackerAnnounceResponse {
        val host = uri.host ?: error("UDP tracker missing host")
        val trackerPort = if (uri.port > 0) uri.port else 80
        val addr = InetAddress.getAllByName(host).firstOrNull { it is Inet4Address } ?: InetAddress.getByName(host)
        val socketAddr = InetSocketAddress(addr, trackerPort)
        var lastErr: Throwable? = null
        repeat(2) { attempt ->
            try {
                DatagramSocket().use { sock ->
                    sock.soTimeout = if (attempt == 0) 3_500 else 5_000
                    val tx1 = Random.nextInt()
                    val req1 = UdpTrackerCodec.encodeConnectRequest(tx1)
                    sock.send(DatagramPacket(req1, req1.size, socketAddr))
                    val buf1 = ByteArray(128)
                    val pkt1 = DatagramPacket(buf1, buf1.size)
                    sock.receive(pkt1)
                    val connId = UdpTrackerCodec.decodeConnectResponse(buf1.copyOf(pkt1.length), tx1)

                    val tx2 = Random.nextInt()
                    val req2 = UdpTrackerCodec.encodeAnnounceRequest(connId, tx2, infoHash, peerId, downloaded, left, uploaded, port = port)
                    sock.send(DatagramPacket(req2, req2.size, socketAddr))
                    val buf2 = ByteArray(4096)
                    val pkt2 = DatagramPacket(buf2, buf2.size)
                    sock.receive(pkt2)
                    return UdpTrackerCodec.decodeAnnounceResponse(buf2.copyOf(pkt2.length), tx2)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("UDP tracker failed")
    }

    private fun percentEncodeRaw(bytes: ByteArray): String = buildString(bytes.size * 3) {
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val isUnreserved = (v in 'A'.code..'Z'.code) || (v in 'a'.code..'z'.code) ||
                (v in '0'.code..'9'.code) || v == '-'.code || v == '_'.code || v == '.'.code || v == '~'.code
            if (isUnreserved) append(v.toChar()) else append("%%%02X".format(v))
        }
    }
}

object PeerWireProtocol {
    const val PROTOCOL_NAME: String = "BitTorrent protocol"
    const val BLOCK_SIZE: Int = 16 * 1024
    const val MSG_CHOKE: Int = 0
    const val MSG_UNCHOKE: Int = 1
    const val MSG_INTERESTED: Int = 2
    const val MSG_NOT_INTERESTED: Int = 3
    const val MSG_HAVE: Int = 4
    const val MSG_BITFIELD: Int = 5
    const val MSG_REQUEST: Int = 6
    const val MSG_PIECE: Int = 7
    const val MSG_CANCEL: Int = 8
    const val MSG_EXTENDED: Int = 20

    fun buildHandshake(infoHash: ByteArray, peerId: ByteArray, supportExtensions: Boolean = true): ByteArray {
        require(infoHash.size == 20 && peerId.size == 20)
        val out = ByteArray(68)
        out[0] = 19
        PROTOCOL_NAME.toByteArray(StandardCharsets.US_ASCII).copyInto(out, 1)
        if (supportExtensions) {
            // BEP 10 extension protocol bit (byte 25, bit 0x10)
            out[25] = 0x10
        }
        infoHash.copyInto(out, 28)
        peerId.copyInto(out, 48)
        return out
    }

    fun readHandshake(input: DataInputStream): Pair<ByteArray, ByteArray> {
        val pstrlen = input.readUnsignedByte()
        if (pstrlen != 19) error("Invalid peer handshake pstrlen: $pstrlen")
        val pstr = ByteArray(19)
        input.readFully(pstr)
        if (String(pstr, StandardCharsets.US_ASCII) != PROTOCOL_NAME) error("Invalid peer handshake protocol")
        val reserved = ByteArray(8)
        input.readFully(reserved)
        val infoHash = ByteArray(20)
        input.readFully(infoHash)
        val peerId = ByteArray(20)
        input.readFully(peerId)
        return infoHash to peerId
    }

    fun writeRequest(out: DataOutputStream, pieceIndex: Int, blockOffset: Int, blockLength: Int) {
        out.writeInt(13)
        out.writeByte(MSG_REQUEST)
        out.writeInt(pieceIndex)
        out.writeInt(blockOffset)
        out.writeInt(blockLength)
        out.flush()
    }

    fun writeInterested(out: DataOutputStream) {
        out.writeInt(1)
        out.writeByte(MSG_INTERESTED)
        out.flush()
    }

    fun writeUnchoke(out: DataOutputStream) {
        out.writeInt(1)
        out.writeByte(MSG_UNCHOKE)
        out.flush()
    }

    fun writePiece(out: DataOutputStream, pieceIndex: Int, blockOffset: Int, data: ByteArray) {
        out.writeInt(9 + data.size)
        out.writeByte(MSG_PIECE)
        out.writeInt(pieceIndex)
        out.writeInt(blockOffset)
        out.write(data)
        out.flush()
    }

    fun writeBitfield(out: DataOutputStream, bitfield: ByteArray) {
        out.writeInt(1 + bitfield.size)
        out.writeByte(MSG_BITFIELD)
        out.write(bitfield)
        out.flush()
    }

    fun writeExtendedHandshake(out: DataOutputStream) {
        val payloadDict = BencodeValue.DictVal(
            linkedMapOf(
                "m" to BencodeValue.DictVal(linkedMapOf("ut_metadata" to BencodeValue.IntVal(1L))),
                "v" to BencodeValue.BytesVal("Vaultline 1.0".toByteArray(StandardCharsets.UTF_8)),
            ),
        )
        val encoded = Bencode.encode(payloadDict)
        out.writeInt(2 + encoded.size)
        out.writeByte(MSG_EXTENDED)
        out.writeByte(0) // extended handshake id = 0
        out.write(encoded)
        out.flush()
    }

    fun writeUtMetadataRequest(out: DataOutputStream, peerUtMetadataId: Int, pieceIndex: Int) {
        val payloadDict = BencodeValue.DictVal(
            linkedMapOf(
                "msg_type" to BencodeValue.IntVal(0L),
                "piece" to BencodeValue.IntVal(pieceIndex.toLong()),
            ),
        )
        val encoded = Bencode.encode(payloadDict)
        out.writeInt(2 + encoded.size)
        out.writeByte(MSG_EXTENDED)
        out.writeByte(peerUtMetadataId)
        out.write(encoded)
        out.flush()
    }

    fun generatePeerId(): ByteArray {
        val out = ByteArray(20)
        "-VL1000-".toByteArray(StandardCharsets.US_ASCII).copyInto(out, 0)
        val tail = ByteArray(12)
        SecureRandom().nextBytes(tail)
        tail.copyInto(out, 8)
        return out
    }
}

class BitTorrentPeerDownloader {
    /**
     * Fetches the raw bencoded 'info' dictionary from a BEP 9/10 peer for magnet links,
     * verifies SHA-1 against [infoHash], and returns the raw info bytes.
     */
    suspend fun fetchMetadataFromPeer(
        peer: PeerEndpoint,
        infoHash: ByteArray,
        onSocketCreated: ((Socket) -> Unit)? = null,
        isPaused: () -> Boolean = { false },
    ): ByteArray = withContext(Dispatchers.IO) {
        require(infoHash.size == 20) { "infoHash must be 20 bytes" }
        val myPeerId = PeerWireProtocol.generatePeerId()
        val metadataBlockSize = 16 * 1024
        val maxMetadataSize = 12 * 1024 * 1024

        Socket().use { socket ->
            onSocketCreated?.invoke(socket)
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(peer.host, peer.port), 4_500)
            socket.soTimeout = 7_000
            val input = DataInputStream(socket.getInputStream())
            val out = DataOutputStream(socket.getOutputStream())
            out.write(PeerWireProtocol.buildHandshake(infoHash, myPeerId, supportExtensions = true))
            out.flush()
            val (remoteHash, _) = PeerWireProtocol.readHandshake(input)
            if (!remoteHash.contentEquals(infoHash)) {
                error("Peer info_hash mismatch")
            }
            PeerWireProtocol.writeExtendedHandshake(out)

            var peerUtMetadataId: Int? = null
            var metadataSize = 0
            var totalPieces = 0
            val pieces = LinkedHashMap<Int, ByteArray>()
            var requestsSent = false
            var messagesSeen = 0

            while (!isPaused() && messagesSeen < 128) {
                val msgLen = input.readInt()
                messagesSeen++
                if (msgLen == 0) continue
                if (msgLen < 0 || msgLen > 4 * 1024 * 1024) error("Invalid peer message length: $msgLen")
                val msgId = input.readUnsignedByte()
                val bodyLen = msgLen - 1
                if (msgId != PeerWireProtocol.MSG_EXTENDED) {
                    if (bodyLen > 0) input.skipBytes(bodyLen)
                    continue
                }
                if (bodyLen < 1) continue
                val extId = input.readUnsignedByte()
                val payload = ByteArray(bodyLen - 1)
                input.readFully(payload)
                if (extId == 0) {
                    val decoded = runCatching {
                        Bencode.decode(payload, enforceTorrentSizeLimit = false, requireSortedKeys = false) as? BencodeValue.DictVal
                    }.getOrNull() ?: error("Invalid BEP 10 extended handshake")
                    val mDict = decoded.getDict("m")
                    val utMetaId = mDict?.getLong("ut_metadata")?.toInt()
                    val mSize = decoded.getLong("metadata_size")?.toInt()
                    if (utMetaId == null || utMetaId <= 0) {
                        error("Peer does not support ut_metadata")
                    }
                    if (mSize == null || mSize <= 0 || mSize > maxMetadataSize) {
                        error("Peer reported invalid metadata_size: $mSize")
                    }
                    peerUtMetadataId = utMetaId
                    metadataSize = mSize
                    totalPieces = (mSize + metadataBlockSize - 1) / metadataBlockSize
                    if (!requestsSent) {
                        requestsSent = true
                        for (p in 0 until totalPieces) {
                            PeerWireProtocol.writeUtMetadataRequest(out, utMetaId, p)
                        }
                    }
                } else if (extId == 1 && peerUtMetadataId != null && metadataSize > 0) {
                    val headerEnd = findBencodeDictEnd(payload)
                        ?: error("Invalid BEP 9 ut_metadata payload header")
                    val headerBytes = payload.copyOfRange(0, headerEnd)
                    val header = runCatching {
                        Bencode.decode(headerBytes, enforceTorrentSizeLimit = false, requireSortedKeys = false) as? BencodeValue.DictVal
                    }.getOrNull() ?: error("Corrupt BEP 9 header dict")
                    val msgType = header.getLong("msg_type")?.toInt() ?: continue
                    if (msgType == 2) error("Peer rejected ut_metadata request")
                    if (msgType != 1) continue
                    val pieceIdx = header.getLong("piece")?.toInt() ?: continue
                    val pieceData = payload.copyOfRange(headerEnd, payload.size)
                    if (pieceIdx in 0 until totalPieces) {
                        pieces[pieceIdx] = pieceData
                    }
                    if (pieces.size >= totalPieces) {
                        val assembled = ByteArray(metadataSize)
                        var cursor = 0
                        for (p in 0 until totalPieces) {
                            val chunk = pieces[p] ?: error("Missing metadata piece $p")
                            val copyLen = minOf(chunk.size, assembled.size - cursor)
                            if (copyLen > 0) {
                                chunk.copyInto(assembled, cursor, 0, copyLen)
                                cursor += copyLen
                            }
                        }
                        if (cursor != metadataSize) error("Incomplete metadata size: $cursor != $metadataSize")
                        val digest = MessageDigest.getInstance("SHA-1").digest(assembled)
                        if (!MessageDigest.isEqual(digest, infoHash)) {
                            error("Fetched metadata SHA-1 mismatch")
                        }
                        return@withContext assembled
                    }
                }
            }
            error("Timed out waiting for ut_metadata from peer")
        }
    }

    private fun findBencodeDictEnd(data: ByteArray): Int? {
        if (data.isEmpty() || data[0] != 'd'.code.toByte()) return null
        var i = 0
        var depth = 0
        while (i < data.size) {
            when (val b = data[i].toInt() and 0xFF) {
                'd'.code, 'l'.code -> {
                    depth++
                    i++
                }
                'i'.code -> {
                    i++
                    while (i < data.size && data[i] != 'e'.code.toByte()) i++
                    if (i >= data.size) return null
                    i++
                }
                'e'.code -> {
                    depth--
                    i++
                    if (depth == 0) return i
                }
                in '0'.code..'9'.code -> {
                    var len = 0
                    while (i < data.size && data[i] != ':'.code.toByte()) {
                        val d = (data[i].toInt() and 0xFF) - '0'.code
                        if (d !in 0..9) return null
                        len = len * 10 + d
                        i++
                    }
                    if (i >= data.size) return null
                    i++ // skip ':'
                    i += len
                    if (i > data.size) return null
                }
                else -> return null
            }
        }
        return null
    }

    /**
     * Downloads pieces from a TCP peer speaking BEP 3 (handshake, bitfield, interested/unchoke,
     * pipelined 16 KiB block requests, SHA-1 verification per piece).
     * Respects selective file priorities and sequential order.
     */
    suspend fun downloadFromPeer(
        peer: PeerEndpoint,
        torrent: ParsedTorrent,
        saveDir: File,
        existingBitmask: ByteArray,
        filePrioritiesProvider: () -> Map<Int, TorrentFilePriority> = { emptyMap() },
        sequential: Boolean = false,
        claimedPieces: MutableSet<Int>? = null,
        onSocketCreated: ((Socket) -> Unit)? = null,
        onPieceCompleted: suspend (pieceIndex: Int, updatedMask: ByteArray, doneBytes: Long) -> Unit = { _, _, _ -> },
        isPaused: () -> Boolean = { false },
    ): ByteArray = withContext(Dispatchers.IO) {
        val maskSize = (torrent.pieceHashes.size + 7) / 8
        val bitmask = if (existingBitmask.size == maskSize) existingBitmask.copyOf() else ByteArray(maskSize)
        val myPeerId = PeerWireProtocol.generatePeerId()
        if (computeWantedPieces(torrent, filePrioritiesProvider(), bitmask, sequential).isEmpty()) {
            return@withContext bitmask
        }

        Socket().use { socket ->
            onSocketCreated?.invoke(socket)
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(peer.host, peer.port), 4_500)
            socket.soTimeout = 12_000
            val input = DataInputStream(socket.getInputStream())
            val out = DataOutputStream(socket.getOutputStream())
            out.write(PeerWireProtocol.buildHandshake(torrent.infoHash, myPeerId))
            out.flush()
            val (remoteHash, _) = PeerWireProtocol.readHandshake(input)
            if (!remoteHash.contentEquals(torrent.infoHash)) {
                error("Peer info_hash mismatch")
            }
            PeerWireProtocol.writeInterested(out)

            var peerChoked = true
            val peerHas = BooleanArray(torrent.pieceHashes.size)
            var currentPieceIdx: Int? = null
            var pieceBuffer = ByteArray(0)
            var receivedBlockOffsets = HashSet<Int>()
            var requestedBlockOffsets = HashSet<Int>()
            var activeRequests = 0
            val pipelineDepth = 8
            var lastPriorityCheck = System.currentTimeMillis()
            var queue = ArrayDeque(computeWantedPieces(torrent, filePrioritiesProvider(), bitmask, sequential))

            try {
                while (!isPaused()) {
                    val now = System.currentTimeMillis()
                    if (now - lastPriorityCheck > 1_500L) {
                        lastPriorityCheck = now
                        queue = ArrayDeque(computeWantedPieces(torrent, filePrioritiesProvider(), bitmask, sequential))
                        if (queue.isEmpty() && currentPieceIdx == null) break
                    }
                    if (!peerChoked && currentPieceIdx == null) {
                        var next: Int? = null
                        for (candidate in queue) {
                            if (peerHas.getOrNull(candidate) == true && (claimedPieces == null || claimedPieces.add(candidate))) {
                                next = candidate
                                break
                            }
                        }
                        if (next != null) {
                            queue.remove(next)
                            currentPieceIdx = next
                            val pLen = pieceLengthAt(torrent, next)
                            pieceBuffer = ByteArray(pLen)
                            receivedBlockOffsets = HashSet()
                            requestedBlockOffsets = HashSet()
                            activeRequests = 0
                            var off = 0
                            while (off < pLen && activeRequests < pipelineDepth) {
                                val bLen = minOf(PeerWireProtocol.BLOCK_SIZE, pLen - off)
                                PeerWireProtocol.writeRequest(out, next, off, bLen)
                                requestedBlockOffsets.add(off)
                                off += bLen
                                activeRequests++
                            }
                        }
                    }
                    val msgLen = try {
                        input.readInt()
                    } catch (e: CancellationException) {
                        throw e
                    }
                    if (msgLen == 0) continue // keep-alive
                    if (msgLen < 0 || msgLen > 4 * 1024 * 1024) error("Invalid peer message length: $msgLen")
                    val msgId = input.readUnsignedByte()
                    val bodyLen = msgLen - 1
                    when (msgId) {
                        PeerWireProtocol.MSG_CHOKE -> peerChoked = true
                        PeerWireProtocol.MSG_UNCHOKE -> peerChoked = false
                        PeerWireProtocol.MSG_HAVE -> {
                            if (bodyLen == 4) {
                                val idx = input.readInt()
                                if (idx in peerHas.indices) peerHas[idx] = true
                            } else if (bodyLen > 0) {
                                input.skipBytes(bodyLen)
                            }
                        }
                        PeerWireProtocol.MSG_BITFIELD -> {
                            val bf = ByteArray(bodyLen)
                            input.readFully(bf)
                            for (i in peerHas.indices) {
                                val byteIdx = i / 8
                                val bitIdx = 7 - (i % 8)
                                if (byteIdx < bf.size) {
                                    peerHas[i] = ((bf[byteIdx].toInt() and 0xFF) and (1 shl bitIdx)) != 0
                                }
                            }
                        }
                        PeerWireProtocol.MSG_PIECE -> {
                            if (bodyLen < 8) {
                                if (bodyLen > 0) input.skipBytes(bodyLen)
                                continue
                            }
                            val pIdx = input.readInt()
                            val begin = input.readInt()
                            val block = ByteArray(bodyLen - 8)
                            input.readFully(block)
                            if (pIdx == currentPieceIdx && begin >= 0 && begin + block.size <= pieceBuffer.size) {
                                block.copyInto(pieceBuffer, begin)
                                receivedBlockOffsets.add(begin)
                                activeRequests = (activeRequests - 1).coerceAtLeast(0)
                                val pLen = pieceBuffer.size
                                val totalBlocks = (pLen + PeerWireProtocol.BLOCK_SIZE - 1) / PeerWireProtocol.BLOCK_SIZE
                                if (receivedBlockOffsets.size >= totalBlocks) {
                                    if (!torrent.verifyPiece(pIdx, pieceBuffer)) {
                                        claimedPieces?.remove(pIdx)
                                        queue.addLast(pIdx)
                                    } else {
                                        writePieceToFiles(torrent, saveDir, pIdx, pieceBuffer)
                                        setBit(bitmask, pIdx)
                                        claimedPieces?.remove(pIdx)
                                        val doneBytes = computeDoneBytes(torrent, bitmask)
                                        onPieceCompleted(pIdx, bitmask.copyOf(), doneBytes)
                                    }
                                    currentPieceIdx = null
                                } else {
                                    var off = 0
                                    while (off < pLen && activeRequests < pipelineDepth) {
                                        if (off !in requestedBlockOffsets) {
                                            val bLen = minOf(PeerWireProtocol.BLOCK_SIZE, pLen - off)
                                            PeerWireProtocol.writeRequest(out, pIdx, off, bLen)
                                            requestedBlockOffsets.add(off)
                                            activeRequests++
                                        }
                                        off += PeerWireProtocol.BLOCK_SIZE
                                    }
                                }
                            }
                        }
                        else -> {
                            if (bodyLen > 0) input.skipBytes(bodyLen)
                        }
                    }
                }
            } finally {
                currentPieceIdx?.let { claimedPieces?.remove(it) }
            }
        }
        bitmask
    }

    private fun computeWantedPieces(
        torrent: ParsedTorrent,
        priorities: Map<Int, TorrentFilePriority>,
        bitmask: ByteArray,
        sequential: Boolean,
    ): List<Int> {
        val high = ArrayList<Int>()
        val normal = ArrayList<Int>()
        val totalPieces = torrent.pieceHashes.size
        for (p in 0 until totalPieces) {
            if (hasBit(bitmask, p)) continue
            val pStart = p.toLong() * torrent.pieceLength
            val pEnd = minOf(pStart + torrent.pieceLength, torrent.totalBytes)
            var bestPriority = TorrentFilePriority.SKIP
            for (f in torrent.files) {
                val fEnd = f.offsetInTorrent + f.sizeBytes
                if (f.offsetInTorrent < pEnd && fEnd > pStart) {
                    val prio = priorities[f.index] ?: TorrentFilePriority.NORMAL
                    if (prio.ordinal > bestPriority.ordinal) bestPriority = prio
                }
            }
            when (bestPriority) {
                TorrentFilePriority.HIGH -> high.add(p)
                TorrentFilePriority.NORMAL -> normal.add(p)
                TorrentFilePriority.SKIP -> Unit
            }
        }
        return if (sequential) {
            high + normal
        } else {
            high.shuffled() + normal.shuffled()
        }
    }

    private fun pieceLengthAt(torrent: ParsedTorrent, pieceIndex: Int): Int {
        val start = pieceIndex.toLong() * torrent.pieceLength
        return minOf(torrent.pieceLength, torrent.totalBytes - start).toInt()
    }

    private fun writePieceToFiles(torrent: ParsedTorrent, saveDir: File, pieceIndex: Int, data: ByteArray) {
        val pStart = pieceIndex.toLong() * torrent.pieceLength
        val pEnd = pStart + data.size
        for (f in torrent.files) {
            val fStart = f.offsetInTorrent
            val fEnd = fStart + f.sizeBytes
            if (fEnd <= pStart || fStart >= pEnd) continue
            val overlapStart = maxOf(pStart, fStart)
            val overlapEnd = minOf(pEnd, fEnd)
            val len = (overlapEnd - overlapStart).toInt()
            val srcOff = (overlapStart - pStart).toInt()
            val dstOff = overlapStart - fStart
            val target = File(saveDir, f.pathSegments.joinToString(File.separator))
            // Confine output path strictly inside saveDir.
            val canonicalBase = saveDir.canonicalPath + File.separator
            val canonicalTarget = target.canonicalPath
            if (!canonicalTarget.startsWith(canonicalBase)) {
                error("Rejected path traversal outside saveDir: ${f.relativePath}")
            }
            target.parentFile?.mkdirs()
            RandomAccessFile(target, "rw").use { raf ->
                raf.seek(dstOff)
                raf.write(data, srcOff, len)
            }
        }
    }

    private fun computeDoneBytes(torrent: ParsedTorrent, bitmask: ByteArray): Long {
        var total = 0L
        for (p in torrent.pieceHashes.indices) {
            if (hasBit(bitmask, p)) {
                total += pieceLengthAt(torrent, p)
            }
        }
        return total
    }

    private fun hasBit(mask: ByteArray, index: Int): Boolean {
        val byteIdx = index / 8
        val bitIdx = 7 - (index % 8)
        return byteIdx < mask.size && ((mask[byteIdx].toInt() and 0xFF) and (1 shl bitIdx)) != 0
    }

    private fun setBit(mask: ByteArray, index: Int) {
        val byteIdx = index / 8
        val bitIdx = 7 - (index % 8)
        if (byteIdx < mask.size) {
            mask[byteIdx] = (mask[byteIdx].toInt() or (1 shl bitIdx)).toByte()
        }
    }
}
