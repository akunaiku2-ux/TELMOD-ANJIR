/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.downloader.bt

/**
 * Tes modul BitTorrent pure Kotlin: bencode strict (tolak bom kedalaman >64 & unsorted key), parser magnet hex/base32, metadata .torrent single/multi-file + anti-traversal, codec UDP BEP 15, sampai unduh 1 piece dari mock TCP peer di loopback.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.security.MessageDigest

class BitTorrentTest {
    @Test
    fun bencodeRejectsDepthBombAndUnsortedKeys() {
        val bomb = "l".repeat(70) + "e".repeat(70)
        var failedDepth = false
        try {
            Bencode.decode(bomb.toByteArray())
        } catch (_: BencodeException) {
            failedDepth = true
        }
        assertTrue(failedDepth)

        val unsorted = "d1:bi2e1:ai1ee".toByteArray()
        var failedSort = false
        try {
            Bencode.decode(unsorted, requireSortedKeys = true)
        } catch (_: BencodeException) {
            failedSort = true
        }
        assertTrue(failedSort)
    }

    @Test
    fun magnetHexAndBase32ParseCleanly() {
        val hex = "0123456789abcdef0123456789abcdef01234567"
        val mHex = MagnetParser.parse("magnet:?xt=urn:btih:$hex&dn=TestFile&tr=http%3A%2F%2Ftracker.example%2Fannounce")
        assertEquals(hex, mHex.infoHashHex)
        assertEquals("TestFile", mHex.displayName)
        assertEquals(1, mHex.trackers.size)

        val b32 = "AERUKZ7WUZ3Q6AJT4T5K7J2G2Q3X4Y5Z"
        val mB32 = MagnetParser.parse("magnet:?xt=urn:btih:$b32")
        assertEquals(20, mB32.infoHash.size)
    }

    @Test
    fun torrentRejectsTraversalPathAndAcceptsPrivateFlag() {
        val pieceHash = MessageDigest.getInstance("SHA-1").digest(ByteArray(10))
        val badTorrent = Bencode.encode(
            BencodeValue.DictVal(
                linkedMapOf(
                    "info" to BencodeValue.DictVal(
                        linkedMapOf(
                            "files" to BencodeValue.ListVal(
                                listOf(
                                    BencodeValue.DictVal(
                                        linkedMapOf(
                                            "length" to BencodeValue.IntVal(10),
                                            "path" to BencodeValue.ListVal(
                                                listOf(
                                                    BencodeValue.BytesVal("..".toByteArray()),
                                                    BencodeValue.BytesVal("evil.bin".toByteArray()),
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                            "name" to BencodeValue.BytesVal("pkg".toByteArray()),
                            "piece length" to BencodeValue.IntVal(16_384),
                            "pieces" to BencodeValue.BytesVal(pieceHash),
                            "private" to BencodeValue.IntVal(1),
                        ),
                    ),
                ),
            ),
        )
        var rejected = false
        try {
            TorrentMetadataParser.parseTorrentBytes(badTorrent)
        } catch (_: Exception) {
            rejected = true
        }
        assertTrue("Expected traversal path rejection", rejected)
    }

    @Test
    fun udpTrackerBep15CodecRoundTrip() {
        val connectReq = UdpTrackerCodec.encodeConnectRequest(transactionId = 42)
        assertEquals(16, connectReq.size)
        val connectResp = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
            .putInt(0).putInt(42).putLong(999_999L).array()
        assertEquals(999_999L, UdpTrackerCodec.decodeConnectResponse(connectResp, 42))

        val announceResp = ByteBuffer.allocate(26).order(ByteOrder.BIG_ENDIAN)
            .putInt(1).putInt(77).putInt(1800).putInt(1).putInt(2)
            .put(byteArrayOf(127, 0, 0, 1)).putShort(6881.toShort()).array()
        val parsed = UdpTrackerCodec.decodeAnnounceResponse(announceResp, 77)
        assertEquals(1, parsed.peers.size)
        assertEquals("127.0.0.1", parsed.peers[0].host)
        assertEquals(6881, parsed.peers[0].port)
    }

    @Test
    fun loopbackTcpPeerDownloadVerifiesSha1Piece() = runTest {
        val content = ByteArray(20_000) { (it * 13 + 3).toByte() }
        val pieceHash = MessageDigest.getInstance("SHA-1").digest(content)
        val torrentBytes = Bencode.encode(
            BencodeValue.DictVal(
                linkedMapOf(
                    "info" to BencodeValue.DictVal(
                        linkedMapOf(
                            "length" to BencodeValue.IntVal(content.size.toLong()),
                            "name" to BencodeValue.BytesVal("sample.bin".toByteArray()),
                            "piece length" to BencodeValue.IntVal(32_768),
                            "pieces" to BencodeValue.BytesVal(pieceHash),
                            "private" to BencodeValue.IntVal(1),
                        ),
                    ),
                ),
            ),
        )
        val parsed = TorrentMetadataParser.parseTorrentBytes(torrentBytes)
        assertTrue(parsed.isPrivate)

        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val dir = Files.createTempDirectory("vl_bt_peer_").toFile()
        try {
            val peerJob = launch(Dispatchers.IO) {
                server.accept().use { sock ->
                    val inp = DataInputStream(sock.getInputStream())
                    val out = DataOutputStream(sock.getOutputStream())
                    val (hash, _) = PeerWireProtocol.readHandshake(inp)
                    out.write(PeerWireProtocol.buildHandshake(hash, PeerWireProtocol.generatePeerId()))
                    // Send bitfield [0x80] (piece 0 present) + unchoke
                    out.writeInt(2); out.writeByte(5); out.writeByte(0x80)
                    out.writeInt(1); out.writeByte(1)
                    out.flush()
                    while (true) {
                        val len = try { inp.readInt() } catch (_: Exception) { break }
                        if (len == 0) continue
                        val id = inp.readUnsignedByte()
                        if (id == 6) { // REQUEST
                            val idx = inp.readInt()
                            val begin = inp.readInt()
                            val reqLen = inp.readInt()
                            val block = content.copyOfRange(begin, begin + reqLen)
                            out.writeInt(9 + block.size)
                            out.writeByte(7) // PIECE
                            out.writeInt(idx)
                            out.writeInt(begin)
                            out.write(block)
                            out.flush()
                        } else {
                            inp.skipBytes(len - 1)
                        }
                    }
                }
            }
            val mask = BitTorrentPeerDownloader().downloadFromPeer(
                peer = PeerEndpoint("127.0.0.1", server.localPort),
                torrent = parsed,
                saveDir = dir,
                existingBitmask = ByteArray(1),
            )
            assertEquals(0x80, mask[0].toInt() and 0xFF)
            assertArrayEquals(content, dir.resolve("sample.bin").readBytes())
            peerJob.cancel()
        } finally {
            server.close()
            dir.deleteRecursively()
        }
    }
}
