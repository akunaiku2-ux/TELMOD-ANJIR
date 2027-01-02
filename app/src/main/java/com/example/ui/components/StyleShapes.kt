/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Resolver bentuk Vaultline tunggal (Material 3 Expressive): kartu, kontrol,
 * grup, sheet, dan tag membaca token radius kanonis dari satu tempat supaya
 * tidak ada sudut yang lolos dari skala konsentris expressive.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.theme.VaultlineExpressiveShapes

fun vaultCardShape(): RoundedCornerShape = RoundedCornerShape(ExpressiveRadii.md)

fun vaultControlShape(): RoundedCornerShape = RoundedCornerShape(ExpressiveRadii.sm)

fun vaultGroupedShape(): RoundedCornerShape = RoundedCornerShape(ExpressiveRadii.groupedOuter)

fun vaultSheetShape(): RoundedCornerShape = RoundedCornerShape(ExpressiveRadii.lg)

fun vaultTagShape(): RoundedCornerShape = ExpressiveRadii.tag

fun vaultSheetTopRadius(): Dp = VaultlineExpressiveShapes.sheetTop

fun vaultDialogRadius(): Dp = VaultlineExpressiveShapes.dialog

fun vaultExpressiveRadius(token: Dp): Dp = token
