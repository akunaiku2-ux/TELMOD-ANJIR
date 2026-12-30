/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Klien UDP SNTP ke pool.ntp.org port 123 lengkap sama validasi LI/stratum (nolak Kiss-o'-Death),
 * fraksi detik, dan koreksi RTT midpoint biar selisih jam HP vs server Telegram akurat.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object SntpClock {
    private const val NTP_EPOCH_OFFSET_SECONDS = 2_208_988_800L

    internal fun parseOffsetMs(response: ByteArray, length: Int, t1Ms: Long, t4Ms: Long): Long? {
        if (length < 48 || response.size < 48) return null
        val liMode = response[0].toInt() and 0xFF
        val leapIndicator = (liMode ushr 6) and 0x03
        val mode = liMode and 0x07
        val stratum = response[1].toInt() and 0xFF
        // Reject unsynchronized clock (LI == 3), Kiss-o'-Death (stratum == 0), invalid stratum (>15), or non-server mode.
        if (leapIndicator == 3 || stratum == 0 || stratum > 15 || (mode != 4 && mode != 5)) {
            return null
        }
        val sec = ((response[40].toLong() and 0xFFL) shl 24) or
            ((response[41].toLong() and 0xFFL) shl 16) or
            ((response[42].toLong() and 0xFFL) shl 8) or
            (response[43].toLong() and 0xFFL)
        if (sec < NTP_EPOCH_OFFSET_SECONDS) return null
        val frac = ((response[44].toLong() and 0xFFL) shl 24) or
            ((response[45].toLong() and 0xFFL) shl 16) or
            ((response[46].toLong() and 0xFFL) shl 8) or
            (response[47].toLong() and 0xFFL)
        val serverMs = (sec - NTP_EPOCH_OFFSET_SECONDS) * 1000L + ((frac * 1000L) ushr 32)
        val localMidpointMs = t1Ms + ((t4Ms - t1Ms) / 2L)
        return serverMs - localMidpointMs
    }

    suspend fun queryOffsetMs(host: String = "pool.ntp.org", timeoutMs: Int = 3_000): Long? =
        withContext(Dispatchers.IO) {
            try {
                val request = ByteArray(48)
                request[0] = 0x1B // LI=0, VN=3, Mode=3 (client)
                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs
                    val addr = InetAddress.getByName(host)
                    val out = DatagramPacket(request, request.size, addr, 123)
                    val t1 = System.currentTimeMillis()
                    socket.send(out)
                    val response = ByteArray(48)
                    val incoming = DatagramPacket(response, response.size)
                    socket.receive(incoming)
                    val t4 = System.currentTimeMillis()
                    parseOffsetMs(response, incoming.length, t1, t4)
                }
            } catch (_: Exception) {
                null
            }
        }
}
