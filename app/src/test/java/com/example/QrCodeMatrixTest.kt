/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Buktiin encoder QR buatan UI beneran ISO 18004 valid: BitMatrix URI tg://login di-upscale 4x lalu dibaca balik pake ZXing QRCodeReader.
 */

import com.example.ui.components.encodeQrBitMatrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeMatrixTest {
    private class BitMatrixLuminanceSource(
        private val matrix: BitMatrix,
        private val scale: Int = 4,
    ) : LuminanceSource(matrix.width * scale, matrix.height * scale) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row != null && row.size >= width) row else ByteArray(width)
            val sy = y / scale
            for (x in 0 until width) {
                val sx = x / scale
                out[x] = if (matrix.get(sx, sy)) 0.toByte() else 0xFF.toByte()
            }
            return out
        }

        override fun getMatrix(): ByteArray {
            val out = ByteArray(width * height)
            for (y in 0 until height) {
                val sy = y / scale
                for (x in 0 until width) {
                    val sx = x / scale
                    out[y * width + x] = if (matrix.get(sx, sy)) 0.toByte() else 0xFF.toByte()
                }
            }
            return out
        }
    }

    @Test
    fun `qr matrix encodes real ISO 18004 Telegram login URI decodable by ZXing`() {
        val uri = "tg://login?token=AQIDBAUGBwgJCgsMDQ4PEBESEw"
        val matrix = encodeQrBitMatrix(uri)
        assertTrue(matrix.width >= 29)
        assertEquals(matrix.width, matrix.height)

        val bitmap = BinaryBitmap(HybridBinarizer(BitMatrixLuminanceSource(matrix)))
        val decoded = QRCodeReader().decode(bitmap)
        assertEquals(uri, decoded.text)
    }
}
