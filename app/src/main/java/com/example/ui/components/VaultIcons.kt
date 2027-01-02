/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Set ikon navigasi kustom versi outline dan filled (Home, Files, Gallery, Chat, Transfers, Tools) plus ikon utilitas Refresh, Chevron, Lock/Unlock. Koordinatnya disetel manual satu-satu sampai presisi, lumayan capek mata juga sih awokawok.
 */

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object VaultIcons {
    private val Ink = SolidColor(Color.Black)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    // Home: minimalist architectural roofline
    val Home: ImageVector by lazy {
        icon("VaultHome") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 10.6f)
                lineTo(12f, 3.8f)
                lineTo(20.5f, 10.6f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.8f, 9.2f)
                verticalLineTo(18.2f)
                quadTo(5.8f, 20f, 7.6f, 20f)
                horizontalLineTo(16.4f)
                quadTo(18.2f, 20f, 18.2f, 18.2f)
                verticalLineTo(9.2f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10f, 20f)
                verticalLineTo(14.8f)
                quadTo(10f, 13.6f, 12f, 13.6f)
                quadTo(14f, 13.6f, 14f, 14.8f)
                verticalLineTo(20f)
            }
        }
    }

    val HomeActive: ImageVector by lazy {
        icon("VaultHomeActive") {
            path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
                moveTo(11.1f, 3.4f)
                quadTo(12f, 2.7f, 12.9f, 3.4f)
                lineTo(20.4f, 9.6f)
                quadTo(21f, 10.1f, 20.6f, 10.8f)
                quadTo(20.2f, 11.4f, 19.5f, 11.1f)
                lineTo(18.8f, 10.6f)
                verticalLineTo(18.2f)
                quadTo(18.8f, 20.5f, 16.5f, 20.5f)
                horizontalLineTo(7.5f)
                quadTo(5.2f, 20.5f, 5.2f, 18.2f)
                verticalLineTo(10.6f)
                lineTo(4.5f, 11.1f)
                quadTo(3.8f, 11.4f, 3.4f, 10.8f)
                quadTo(3f, 10.1f, 3.6f, 9.6f)
                close()
                // Door cutout
                moveTo(10.1f, 15.2f)
                quadTo(10.1f, 13.4f, 12f, 13.4f)
                quadTo(13.9f, 13.4f, 13.9f, 15.2f)
                verticalLineTo(18.4f)
                quadTo(13.9f, 18.9f, 13.4f, 18.9f)
                horizontalLineTo(10.6f)
                quadTo(10.1f, 18.9f, 10.1f, 18.4f)
                close()
            }
        }
    }

    // Files: sleek geometric folder with subtle inner seam
    val Files: ImageVector by lazy {
        icon("VaultFiles") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.2f, 7.6f)
                quadTo(3.2f, 5.6f, 5.2f, 5.6f)
                horizontalLineTo(9.1f)
                quadTo(9.9f, 5.6f, 10.4f, 6.3f)
                lineTo(11.3f, 7.5f)
                quadTo(11.8f, 8.1f, 12.6f, 8.1f)
                horizontalLineTo(18.8f)
                quadTo(20.8f, 8.1f, 20.8f, 10.1f)
                verticalLineTo(16.8f)
                quadTo(20.8f, 18.8f, 18.8f, 18.8f)
                horizontalLineTo(5.2f)
                quadTo(3.2f, 18.8f, 3.2f, 16.8f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.45f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.5f, 13.2f)
                horizontalLineTo(16.5f)
            }
        }
    }

    val FilesActive: ImageVector by lazy {
        icon("VaultFilesActive") {
            path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
                moveTo(2.8f, 7.6f)
                quadTo(2.8f, 5.2f, 5.2f, 5.2f)
                horizontalLineTo(9.1f)
                quadTo(10.1f, 5.2f, 10.8f, 6f)
                lineTo(11.7f, 7.1f)
                quadTo(12.1f, 7.6f, 12.8f, 7.6f)
                horizontalLineTo(18.8f)
                quadTo(21.2f, 7.6f, 21.2f, 10f)
                verticalLineTo(16.8f)
                quadTo(21.2f, 19.2f, 18.8f, 19.2f)
                horizontalLineTo(5.2f)
                quadTo(2.8f, 19.2f, 2.8f, 16.8f)
                close()
                // Crisp inner line cutout
                moveTo(7.6f, 12.6f)
                horizontalLineTo(16.4f)
                quadTo(17.1f, 12.6f, 17.1f, 13.3f)
                quadTo(17.1f, 14f, 16.4f, 14f)
                horizontalLineTo(7.6f)
                quadTo(6.9f, 14f, 6.9f, 13.3f)
                quadTo(6.9f, 12.6f, 7.6f, 12.6f)
                close()
            }
        }
    }

    // Gallery: minimal rounded frame + horizon curve + sun dot
    val Gallery: ImageVector by lazy {
        icon("VaultGallery") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.8f, 3.8f)
                horizontalLineTo(18.2f)
                quadTo(20.2f, 3.8f, 20.2f, 5.8f)
                verticalLineTo(18.2f)
                quadTo(20.2f, 20.2f, 18.2f, 20.2f)
                horizontalLineTo(5.8f)
                quadTo(3.8f, 20.2f, 3.8f, 18.2f)
                verticalLineTo(5.8f)
                quadTo(3.8f, 3.8f, 5.8f, 3.8f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.2f, 16.2f)
                lineTo(8.8f, 11.8f)
                quadTo(9.8f, 10.9f, 10.8f, 11.8f)
                lineTo(13.6f, 14.5f)
                lineTo(15.6f, 12.8f)
                quadTo(16.4f, 12.1f, 17.2f, 12.8f)
                lineTo(20f, 15.6f)
            }
            // Sun dot centered at (15.4, 8.2), radius 1.35
            path(fill = Ink) {
                moveTo(14.05f, 8.2f)
                arcTo(1.35f, 1.35f, 0f, true, true, 16.75f, 8.2f)
                arcTo(1.35f, 1.35f, 0f, true, true, 14.05f, 8.2f)
                close()
            }
        }
    }

    val GalleryActive: ImageVector by lazy {
        icon("VaultGalleryActive") {
            path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
                moveTo(5.8f, 3.4f)
                horizontalLineTo(18.2f)
                quadTo(20.6f, 3.4f, 20.6f, 5.8f)
                verticalLineTo(18.2f)
                quadTo(20.6f, 20.6f, 18.2f, 20.6f)
                horizontalLineTo(5.8f)
                quadTo(3.4f, 20.6f, 3.4f, 18.2f)
                verticalLineTo(5.8f)
                quadTo(3.4f, 3.4f, 5.8f, 3.4f)
                close()
                // Cutout ridge
                moveTo(5.4f, 16.8f)
                lineTo(9.2f, 12.8f)
                quadTo(9.9f, 12.1f, 10.6f, 12.8f)
                lineTo(13.6f, 15.6f)
                lineTo(15.7f, 13.7f)
                quadTo(16.3f, 13.2f, 16.9f, 13.7f)
                lineTo(18.9f, 15.8f)
                verticalLineTo(17.8f)
                quadTo(18.9f, 18.6f, 18.1f, 18.6f)
                horizontalLineTo(6.1f)
                quadTo(5.4f, 18.6f, 5.4f, 17.8f)
                close()
                // Sun dot cutout centered at (15.4, 8.2), radius 1.45
                moveTo(13.95f, 8.2f)
                arcTo(1.45f, 1.45f, 0f, true, false, 16.85f, 8.2f)
                arcTo(1.45f, 1.45f, 0f, true, false, 13.95f, 8.2f)
                close()
            }
        }
    }

    // Chat: gelembung pesan membulat dengan ekor kecil + dua garis isi.
    val Chat: ImageVector by lazy {
        icon("VaultChat") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 4.6f)
                lineTo(17.4f, 4.6f)
                quadTo(20.4f, 4.6f, 20.4f, 7.6f)
                lineTo(20.4f, 12.4f)
                quadTo(20.4f, 15.4f, 17.4f, 15.4f)
                lineTo(11.2f, 15.4f)
                lineTo(7.6f, 19.6f)
                lineTo(7.9f, 15.4f)
                lineTo(6.6f, 15.4f)
                quadTo(3.6f, 15.4f, 3.6f, 12.4f)
                lineTo(3.6f, 7.6f)
                quadTo(3.6f, 4.6f, 6.6f, 4.6f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.4f, 9.0f)
                lineTo(16.6f, 9.0f)
                moveTo(7.4f, 12.0f)
                lineTo(13.8f, 12.0f)
            }
        }
    }

    val ChatActive: ImageVector by lazy {
        icon("VaultChatActive") {
            path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
                moveTo(6.6f, 4.6f)
                lineTo(17.4f, 4.6f)
                quadTo(20.4f, 4.6f, 20.4f, 7.6f)
                lineTo(20.4f, 12.4f)
                quadTo(20.4f, 15.4f, 17.4f, 15.4f)
                lineTo(11.2f, 15.4f)
                lineTo(7.6f, 19.6f)
                lineTo(7.9f, 15.4f)
                lineTo(6.6f, 15.4f)
                quadTo(3.6f, 15.4f, 3.6f, 12.4f)
                lineTo(3.6f, 7.6f)
                quadTo(3.6f, 4.6f, 6.6f, 4.6f)
                close()
                // Cutout garis percakapan
                moveTo(7.4f, 8.45f)
                lineTo(16.6f, 8.45f)
                lineTo(16.6f, 9.55f)
                lineTo(7.4f, 9.55f)
                close()
                moveTo(7.4f, 11.45f)
                lineTo(13.8f, 11.45f)
                lineTo(13.8f, 12.55f)
                lineTo(7.4f, 12.55f)
                close()
            }
        }
    }

    // Transfers: ultra-clean twin symmetrical opposing vertical arrows
    val Transfers: ImageVector by lazy {
        icon("VaultTransfers") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.2f, 19.2f)
                verticalLineTo(5.2f)
                moveTo(4.6f, 8.8f)
                lineTo(8.2f, 5.2f)
                lineTo(11.8f, 8.8f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.8f, 4.8f)
                verticalLineTo(18.8f)
                moveTo(12.2f, 15.2f)
                lineTo(15.8f, 18.8f)
                lineTo(19.4f, 15.2f)
            }
        }
    }

    val TransfersActive: ImageVector by lazy {
        icon("VaultTransfersActive") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.2f, 19.2f)
                verticalLineTo(5.2f)
                moveTo(4.6f, 8.8f)
                lineTo(8.2f, 5.2f)
                lineTo(11.8f, 8.8f)
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 2.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.8f, 4.8f)
                verticalLineTo(18.8f)
                moveTo(12.2f, 15.2f)
                lineTo(15.8f, 18.8f)
                lineTo(19.4f, 15.2f)
            }
        }
    }

    // Music: minimalist beamed note / disc silhouette
    val Music: ImageVector by lazy {
        icon("VaultMusic") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.4f, 17.6f)
                verticalLineTo(6.2f)
                lineTo(19f, 4.4f)
                verticalLineTo(15.6f)
                moveTo(9.4f, 9.6f)
                lineTo(19f, 7.8f)
            }
            path(fill = null, stroke = Ink, strokeLineWidth = 1.65f) {
                moveTo(4.8f, 17.6f)
                arcTo(2.3f, 2.3f, 0f, true, true, 9.4f, 17.6f)
                arcTo(2.3f, 2.3f, 0f, true, true, 4.8f, 17.6f)
                close()
                moveTo(14.4f, 15.6f)
                arcTo(2.3f, 2.3f, 0f, true, true, 19f, 15.6f)
                arcTo(2.3f, 2.3f, 0f, true, true, 14.4f, 15.6f)
                close()
            }
        }
    }

    val MusicActive: ImageVector by lazy {
        icon("VaultMusicActive") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.4f, 17.6f)
                verticalLineTo(6.0f)
                lineTo(19f, 4.2f)
                verticalLineTo(15.6f)
                moveTo(9.4f, 9.4f)
                lineTo(19f, 7.6f)
            }
            path(fill = Ink) {
                moveTo(4.4f, 17.6f)
                arcTo(2.7f, 2.7f, 0f, true, true, 9.8f, 17.6f)
                arcTo(2.7f, 2.7f, 0f, true, true, 4.4f, 17.6f)
                close()
                moveTo(14f, 15.6f)
                arcTo(2.7f, 2.7f, 0f, true, true, 19.4f, 15.6f)
                arcTo(2.7f, 2.7f, 0f, true, true, 14f, 15.6f)
                close()
            }
        }
    }

    // Tools: Swiss 2x2 minimalist rounded-square grid
    val Tools: ImageVector by lazy {
        icon("VaultTools") {
            val s = 6.2f
            val r = 1.8f
            fun roundedSquare(x: Float, y: Float) {
                path(fill = null, stroke = Ink, strokeLineWidth = 1.65f) {
                    moveTo(x + r, y)
                    horizontalLineTo(x + s - r)
                    quadTo(x + s, y, x + s, y + r)
                    verticalLineTo(y + s - r)
                    quadTo(x + s, y + s, x + s - r, y + s)
                    horizontalLineTo(x + r)
                    quadTo(x, y + s, x, y + s - r)
                    verticalLineTo(y + r)
                    quadTo(x, y, x + r, y)
                    close()
                }
            }
            roundedSquare(4f, 4f)
            roundedSquare(13.8f, 4f)
            roundedSquare(4f, 13.8f)
            roundedSquare(13.8f, 13.8f)
        }
    }

    val ToolsActive: ImageVector by lazy {
        icon("VaultToolsActive") {
            val s = 6.4f
            val r = 2f
            fun filledSquare(x: Float, y: Float) {
                path(fill = Ink) {
                    moveTo(x + r, y)
                    horizontalLineTo(x + s - r)
                    quadTo(x + s, y, x + s, y + r)
                    verticalLineTo(y + s - r)
                    quadTo(x + s, y + s, x + s - r, y + s)
                    horizontalLineTo(x + r)
                    quadTo(x, y + s, x, y + s - r)
                    verticalLineTo(y + r)
                    quadTo(x, y, x + r, y)
                    close()
                }
            }
            filledSquare(3.8f, 3.8f)
            filledSquare(13.8f, 3.8f)
            filledSquare(3.8f, 13.8f)
            filledSquare(13.8f, 13.8f)
        }
    }

    // Minimal utility icons
    val Refresh: ImageVector by lazy {
        icon("VaultRefresh") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.2f, 12f)
                arcTo(7.2f, 7.2f, 0f, true, true, 16.9f, 6.7f)
                moveTo(19.4f, 4.6f)
                verticalLineTo(8.2f)
                horizontalLineTo(15.8f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("VaultChevronRight") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.4f, 6.6f)
                lineTo(14.8f, 12f)
                lineTo(9.4f, 17.4f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("VaultLock") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 10.6f)
                horizontalLineTo(17.4f)
                quadTo(19f, 10.6f, 19f, 12.2f)
                verticalLineTo(18.2f)
                quadTo(19f, 19.8f, 17.4f, 19.8f)
                horizontalLineTo(6.6f)
                quadTo(5f, 19.8f, 5f, 18.2f)
                verticalLineTo(12.2f)
                quadTo(5f, 10.6f, 6.6f, 10.6f)
                close()
                moveTo(8.4f, 10.6f)
                verticalLineTo(7.8f)
                arcTo(3.6f, 3.6f, 0f, true, true, 15.6f, 7.8f)
                verticalLineTo(10.6f)
            }
        }
    }

    val Unlock: ImageVector by lazy {
        icon("VaultUnlock") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 10.6f)
                horizontalLineTo(17.4f)
                quadTo(19f, 10.6f, 19f, 12.2f)
                verticalLineTo(18.2f)
                quadTo(19f, 19.8f, 17.4f, 19.8f)
                horizontalLineTo(6.6f)
                quadTo(5f, 19.8f, 5f, 18.2f)
                verticalLineTo(12.2f)
                quadTo(5f, 10.6f, 6.6f, 10.6f)
                close()
                moveTo(8.4f, 10.6f)
                verticalLineTo(7.0f)
                arcTo(3.6f, 3.6f, 0f, false, true, 15.2f, 5.2f)
            }
        }
    }

    // YouTube Music sub-tab icons matching Vaultline 1.65f outline / EvenOdd filled language
    val MusicExplore: ImageVector by lazy {
        icon("VaultMusicExplore") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                arcTo(8.8f, 8.8f, 0f, true, true, 11.99f, 3.2f)
                close()
                moveTo(15.6f, 8.4f)
                lineTo(13.5f, 13.5f)
                lineTo(8.4f, 15.6f)
                lineTo(10.5f, 10.5f)
                close()
            }
        }
    }

    val MusicExploreActive: ImageVector by lazy {
        icon("VaultMusicExploreActive") {
            path(
                fill = Ink,
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                close()
                moveTo(15.8f, 8.2f)
                lineTo(10.3f, 10.3f)
                lineTo(8.2f, 15.8f)
                lineTo(13.7f, 13.7f)
                close()
            }
        }
    }

    val MusicSearch: ImageVector by lazy {
        icon("VaultMusicSearch") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.8f, 4f)
                arcTo(6.8f, 6.8f, 0f, true, true, 10.79f, 4f)
                close()
                moveTo(15.8f, 15.8f)
                lineTo(20f, 20f)
            }
        }
    }

    val MusicSearchActive: ImageVector by lazy {
        icon("VaultMusicSearchActive") {
            path(
                fill = Ink,
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(10.8f, 3.6f)
                arcTo(7.2f, 7.2f, 0f, true, true, 10.79f, 3.6f)
                close()
                moveTo(10.8f, 7.2f)
                arcTo(3.6f, 3.6f, 0f, true, false, 10.81f, 7.2f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.8f, 15.8f)
                lineTo(20.1f, 20.1f)
            }
        }
    }

    val MusicLibrary: ImageVector by lazy {
        icon("VaultMusicLibrary") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.8f, 4.4f)
                horizontalLineTo(17.8f)
                quadTo(19.6f, 4.4f, 19.6f, 6.2f)
                verticalLineTo(14.8f)
                quadTo(19.6f, 16.6f, 17.8f, 16.6f)
                horizontalLineTo(7.8f)
                quadTo(6f, 16.6f, 6f, 14.8f)
                verticalLineTo(6.2f)
                quadTo(6f, 4.4f, 7.8f, 4.4f)
                close()
                moveTo(3.4f, 8.2f)
                verticalLineTo(17.6f)
                quadTo(3.4f, 19.8f, 5.6f, 19.8f)
                horizontalLineTo(15.6f)
                moveTo(11.4f, 12.6f)
                arcTo(1.5f, 1.5f, 0f, true, true, 11.39f, 12.6f)
                moveTo(12.9f, 12.6f)
                verticalLineTo(7.6f)
                lineTo(15.8f, 6.9f)
            }
        }
    }

    val MusicLibraryActive: ImageVector by lazy {
        icon("VaultMusicLibraryActive") {
            path(
                fill = Ink,
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(7.8f, 4f)
                horizontalLineTo(17.8f)
                quadTo(20f, 4f, 20f, 6.2f)
                verticalLineTo(14.8f)
                quadTo(20f, 17f, 17.8f, 17f)
                horizontalLineTo(7.8f)
                quadTo(5.6f, 17f, 5.6f, 14.8f)
                verticalLineTo(6.2f)
                quadTo(5.6f, 4f, 7.8f, 4f)
                close()
                // Cutout note head + stem + flag
                moveTo(12.2f, 6.8f)
                lineTo(16.0f, 5.9f)
                verticalLineTo(7.4f)
                lineTo(13.6f, 7.95f)
                verticalLineTo(12.2f)
                arcTo(1.8f, 1.8f, 0f, true, true, 12.2f, 10.45f)
                close()
            }
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.4f, 8.2f)
                verticalLineTo(17.6f)
                quadTo(3.4f, 19.8f, 5.6f, 19.8f)
                horizontalLineTo(15.6f)
            }
        }
    }

    val MusicSettings: ImageVector by lazy {
        icon("VaultMusicSettings") {
            path(
                fill = null,
                stroke = Ink,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(8.5f)
                moveTo(13.5f, 7f)
                horizontalLineTo(20f)
                moveTo(11f, 4.6f)
                arcTo(2.4f, 2.4f, 0f, true, true, 10.99f, 4.6f)
                close()
                moveTo(4f, 12f)
                horizontalLineTo(13.5f)
                moveTo(18.5f, 12f)
                horizontalLineTo(20f)
                moveTo(16f, 9.6f)
                arcTo(2.4f, 2.4f, 0f, true, true, 15.99f, 9.6f)
                close()
                moveTo(4f, 17f)
                horizontalLineTo(6.5f)
                moveTo(11.5f, 17f)
                horizontalLineTo(20f)
                moveTo(9f, 14.6f)
                arcTo(2.4f, 2.4f, 0f, true, true, 8.99f, 14.6f)
                close()
            }
        }
    }
}

