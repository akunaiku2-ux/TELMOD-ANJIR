/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Klien UDP SNTP simpel ke pool.ntp.org port 123 buat ngecek selisih jam HP vs waktu server,
 * soalnya MTProto sensi banget kalau jam perangkat melenceng jauh.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object SntpClock {
    private const val NTP_EPOCH_OFFSET_SECONDS = 2_208_988_800L

    suspend fun queryOffsetMs(host: String = "pool.ntp.org", timeoutMs: Int = 3_000): Long? =
        withContext(Dispatchers.IO) {
            try {
                val request = ByteArray(48)
                request[0] = 0x1B // LI=0, VN=3, Mode=3 (client)
                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs
                    val addr = InetAddress.getByName(host)
                    val out = DatagramPacket(request, request.size, addr, 123)
                    socket.send(out)
                    val response = ByteArray(48)
                    val incoming = DatagramPacket(response, response.size)
                    socket.receive(incoming)
                    val sec = ((response[40].toLong() and 0xFFL) shl 24) or
                        ((response[41].toLong() and 0xFFL) shl 16) or
                        ((response[42].toLong() and 0xFFL) shl 8) or
                        (response[43].toLong() and 0xFFL)
                    val serverMs = (sec - NTP_EPOCH_OFFSET_SECONDS) * 1000L
                    serverMs - System.currentTimeMillis()
                }
            } catch (_: Exception) {
                null
            }
        }
}
