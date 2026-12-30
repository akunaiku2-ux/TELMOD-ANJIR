/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.downloader.bt

/**
 * Klien Mainline DHT (BEP 5) murni Kotlin lewat UDP + KRPC bencode buat nyari peer magnet/torrent tanpa tracker: bootstrap ke router publik BitTorrent, iterative `get_peers` pakai XOR distance, decode compact nodes (26 byte) dan peers (6 byte), plus langsung batal begitu job dipause atau dibatalkan.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class DhtNode(val id: ByteArray, val host: String, val port: Int)

object MainlineDhtClient {
    val BOOTSTRAP_ROUTERS = listOf(
        "router.bittorrent.com" to 6881,
        "dht.transmissionbt.com" to 6881,
        "router.utorrent.com" to 6881,
        "dht.libtorrent.org" to 25401,
        "dht.aelitis.com" to 6881,
    )

    private val txSeq = AtomicInteger(1)

    suspend fun findPeers(
        infoHash: ByteArray,
        maxPeers: Int = 64,
        maxRounds: Int = 5,
        timeoutMs: Long = 18_000L,
        onSocketCreated: ((DatagramSocket) -> Unit)? = null,
        onPeersFound: ((Set<PeerEndpoint>) -> Unit)? = null,
        isStopped: () -> Boolean = { false },
    ): Set<PeerEndpoint> = withContext(Dispatchers.IO) {
        require(infoHash.size == 20) { "infoHash must be 20 bytes" }
        val nodeId = ByteArray(20).also { SecureRandom().nextBytes(it) }
        val discoveredPeers = ConcurrentHashMap.newKeySet<PeerEndpoint>()
        val visitedNodes = HashSet<String>()
        val frontier = ArrayDeque<Pair<String, Int>>()
        val deadline = System.currentTimeMillis() + timeoutMs

        for ((host, port) in BOOTSTRAP_ROUTERS) {
            if (isStopped()) break
            val addr = runCatching {
                InetAddress.getAllByName(host).firstOrNull { it is Inet4Address } ?: InetAddress.getByName(host)
            }.getOrNull() ?: continue
            val ip = addr.hostAddress ?: continue
            val key = "$ip:$port"
            if (visitedNodes.add(key)) {
                frontier.addLast(ip to port)
            }
        }

        if (frontier.isEmpty()) return@withContext emptySet()

        DatagramSocket().use { socket ->
            onSocketCreated?.invoke(socket)
            socket.soTimeout = 900

            var round = 0
            while (round < maxRounds && !isStopped() && System.currentTimeMillis() < deadline && discoveredPeers.size < maxPeers) {
                round++
                val batch = ArrayList<Pair<String, Int>>(24)
                while (frontier.isNotEmpty() && batch.size < 24) {
                    batch.add(frontier.removeFirst())
                }
                if (batch.isEmpty()) break

                for ((ip, port) in batch) {
                    if (isStopped()) break
                    val pkt = buildGetPeersQuery(nodeId, infoHash, nextTxId())
                    runCatching {
                        val dest = InetSocketAddress(InetAddress.getByName(ip), port)
                        socket.send(DatagramPacket(pkt, pkt.size, dest))
                    }
                }

                val receiveDeadline = minOf(deadline, System.currentTimeMillis() + 2_600L)
                val buf = ByteArray(4096)
                val nextCandidates = ArrayList<DhtNode>()
                var addedThisRound = 0

                while (!isStopped() && System.currentTimeMillis() < receiveDeadline && discoveredPeers.size < maxPeers) {
                    val dp = DatagramPacket(buf, buf.size)
                    val got = runCatching {
                        socket.receive(dp)
                        true
                    }.getOrDefault(false)
                    if (!got) break
                    val data = buf.copyOf(dp.length)
                    val decoded = runCatching {
                        Bencode.decode(data, enforceTorrentSizeLimit = false, requireSortedKeys = false) as? BencodeValue.DictVal
                    }.getOrNull() ?: continue
                    val r = decoded.getDict("r") ?: continue

                    // Direct peer values
                    val valuesList = r.getList("values")
                    if (valuesList != null) {
                        for (entry in valuesList) {
                            val bytes = (entry as? BencodeValue.BytesVal)?.value ?: continue
                            for (peer in CompactPeersDecoder.decodeV4(bytes)) {
                                if (peer.port in 1..65535 && discoveredPeers.add(peer)) {
                                    addedThisRound++
                                }
                            }
                        }
                    }

                    // Closer DHT nodes (26 bytes each: 20-byte id + 4-byte IPv4 + 2-byte port)
                    val nodesBytes = r.getBytes("nodes")
                    if (nodesBytes != null) {
                        nextCandidates.addAll(decodeCompactNodes(nodesBytes))
                    }
                }

                if (addedThisRound > 0) {
                    onPeersFound?.invoke(LinkedHashSet(discoveredPeers))
                }

                // Prioritize closest nodes by XOR distance to infoHash
                nextCandidates.sortWith { a, b -> compareXorDistance(infoHash, a.id, b.id) }
                var queued = 0
                for (node in nextCandidates) {
                    val key = "${node.host}:${node.port}"
                    if (node.port in 1..65535 && visitedNodes.add(key)) {
                        frontier.addLast(node.host to node.port)
                        queued++
                        if (queued >= 40) break
                    }
                }
            }
        }
        LinkedHashSet(discoveredPeers)
    }

    private fun buildGetPeersQuery(nodeId: ByteArray, infoHash: ByteArray, txId: ByteArray): ByteArray {
        val dict = BencodeValue.DictVal(
            linkedMapOf(
                "a" to BencodeValue.DictVal(
                    linkedMapOf(
                        "id" to BencodeValue.BytesVal(nodeId),
                        "info_hash" to BencodeValue.BytesVal(infoHash),
                    ),
                ),
                "q" to BencodeValue.BytesVal("get_peers".toByteArray(Charsets.US_ASCII)),
                "t" to BencodeValue.BytesVal(txId),
                "y" to BencodeValue.BytesVal("q".toByteArray(Charsets.US_ASCII)),
            ),
        )
        return Bencode.encode(dict)
    }

    private fun nextTxId(): ByteArray {
        val v = txSeq.getAndIncrement() and 0xFFFF
        return byteArrayOf(((v ushr 8) and 0xFF).toByte(), (v and 0xFF).toByte())
    }

    internal fun decodeCompactNodes(raw: ByteArray): List<DhtNode> {
        if (raw.size < 26) return emptyList()
        val count = raw.size / 26
        val out = ArrayList<DhtNode>(count)
        var off = 0
        for (i in 0 until count) {
            val id = raw.copyOfRange(off, off + 20)
            val ip = "${raw[off + 20].toInt() and 0xFF}.${raw[off + 21].toInt() and 0xFF}.${raw[off + 22].toInt() and 0xFF}.${raw[off + 23].toInt() and 0xFF}"
            val port = ((raw[off + 24].toInt() and 0xFF) shl 8) or (raw[off + 25].toInt() and 0xFF)
            if (port in 1..65535 && ip != "0.0.0.0") {
                out.add(DhtNode(id, ip, port))
            }
            off += 26
        }
        return out
    }

    private fun compareXorDistance(target: ByteArray, a: ByteArray, b: ByteArray): Int {
        for (i in 0 until minOf(target.size, a.size, b.size)) {
            val da = (target[i].toInt() xor a[i].toInt()) and 0xFF
            val db = (target[i].toInt() xor b[i].toInt()) and 0xFF
            if (da != db) return da - db
        }
        return 0
    }
}
