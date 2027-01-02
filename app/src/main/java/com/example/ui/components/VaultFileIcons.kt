/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Gambar vektor garis minimalis bikinan tangan buat ikon Video, Audio, Dokumen, Arsip, file umum, panah balik, Upload, dan tombol Plus, stroke seragam biar konsisten di tiap sudut layar.
 */

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object VaultFileIcons {
    private val Ink = SolidColor(Color.Black)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    val Video: ImageVector by lazy {
        icon("VaultFileVideo") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.2f, 4.6f)
                horizontalLineTo(18.8f)
                quadTo(20.6f, 4.6f, 20.6f, 6.4f)
                verticalLineTo(17.6f)
                quadTo(20.6f, 19.4f, 18.8f, 19.4f)
                horizontalLineTo(5.2f)
                quadTo(3.4f, 19.4f, 3.4f, 17.6f)
                verticalLineTo(6.4f)
                quadTo(3.4f, 4.6f, 5.2f, 4.6f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.2f, 9.4f)
                lineTo(15f, 12f)
                lineTo(10.2f, 14.6f)
                close()
            }
        }
    }

    val Audio: ImageVector by lazy {
        icon("VaultFileAudio") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 10.6f)
                verticalLineTo(13.4f)
                moveTo(9.6f, 7.2f)
                verticalLineTo(16.8f)
                moveTo(13f, 9.2f)
                verticalLineTo(14.8f)
                moveTo(16.4f, 5.6f)
                verticalLineTo(18.4f)
                moveTo(19.6f, 10.4f)
                verticalLineTo(13.6f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(3.6f, 11.4f)
                verticalLineTo(12.6f)
            }
        }
    }

    val Document: ImageVector by lazy {
        icon("VaultFileDocument") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 3.6f)
                horizontalLineTo(13.8f)
                lineTo(18.2f, 8f)
                verticalLineTo(18.4f)
                quadTo(18.2f, 20.4f, 16.2f, 20.4f)
                horizontalLineTo(6.6f)
                quadTo(4.8f, 20.4f, 4.8f, 18.4f)
                verticalLineTo(5.6f)
                quadTo(4.8f, 3.6f, 6.6f, 3.6f)
                close()
                moveTo(13.6f, 3.8f)
                verticalLineTo(8.2f)
                horizontalLineTo(18f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.4f, 12.6f)
                horizontalLineTo(14.6f)
                moveTo(8.4f, 16f)
                horizontalLineTo(12.8f)
            }
        }
    }

    val Archive: ImageVector by lazy {
        icon("VaultFileArchive") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.8f, 5f)
                horizontalLineTo(19.2f)
                quadTo(20.6f, 5f, 20.6f, 6.4f)
                verticalLineTo(8.2f)
                quadTo(20.6f, 9.2f, 19.6f, 9.2f)
                horizontalLineTo(4.4f)
                quadTo(3.4f, 9.2f, 3.4f, 8.2f)
                verticalLineTo(6.4f)
                quadTo(3.4f, 5f, 4.8f, 5f)
                close()
                moveTo(5.2f, 9.2f)
                verticalLineTo(17.6f)
                quadTo(5.2f, 19.4f, 7f, 19.4f)
                horizontalLineTo(17f)
                quadTo(18.8f, 19.4f, 18.8f, 17.6f)
                verticalLineTo(9.2f)
                moveTo(9.6f, 13.4f)
                horizontalLineTo(14.4f)
            }
        }
    }

    val Generic: ImageVector by lazy {
        icon("VaultFileGeneric") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 3.6f)
                horizontalLineTo(13.8f)
                lineTo(18.2f, 8f)
                verticalLineTo(18.4f)
                quadTo(18.2f, 20.4f, 16.2f, 20.4f)
                horizontalLineTo(6.6f)
                quadTo(4.8f, 20.4f, 4.8f, 18.4f)
                verticalLineTo(5.6f)
                quadTo(4.8f, 3.6f, 6.6f, 3.6f)
                close()
                moveTo(13.6f, 3.8f)
                verticalLineTo(8.2f)
                horizontalLineTo(18f)
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("VaultBack") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5.4f)
                moveTo(10.8f, 6.4f)
                lineTo(5.2f, 12f)
                lineTo(10.8f, 17.6f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        icon("VaultUpload") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 15.6f)
                verticalLineTo(4.8f)
                moveTo(7.4f, 9.4f)
                lineTo(12f, 4.8f)
                lineTo(16.6f, 9.4f)
                moveTo(4.8f, 16.4f)
                verticalLineTo(17.8f)
                quadTo(4.8f, 19.6f, 6.6f, 19.6f)
                horizontalLineTo(17.4f)
                quadTo(19.2f, 19.6f, 19.2f, 17.8f)
                verticalLineTo(16.4f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("VaultPlus") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 5.2f)
                verticalLineTo(18.8f)
                moveTo(5.2f, 12f)
                horizontalLineTo(18.8f)
            }
        }
    }
}
