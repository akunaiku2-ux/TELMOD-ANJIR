/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Rumah baru tab Berkas terpadu Stage 1: satu segmented switcher [Folder | Galeri] di atas, dua pane lama yang tetap utuh di bawahnya. Tiap pane dibungkus SaveableStateHolder sendiri-sendiri, jadi pindah-pindah mode itu nggak bakal ngereset scroll, filter, atau posisi folder — santuy aja kayak pindah kamar.
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.BerkasMode
import com.example.ui.MainUiState
import com.example.ui.VaultlineViewModel
import com.example.ui.components.ConnectedOption
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.FluidSegmentedControl
import com.example.ui.components.isAppleFluid
import com.example.ui.motion.fluidPressFeedback
import vaultline.model.FileItem
import java.io.File

/**
 * Tab Berkas terpadu: segmented pill `[ Folder | Galeri ]` (visual 40dp,
 * sentuh 48dp) + pane aktif yang dibungkus `SaveableStateProvider` per mode.
 * Mode aktif disimpan di ViewModel (`MainUiState.berkasMode`) sehingga
 * meninggalkan tab dan kembali mempertahankan mode + seluruh state pane.
 */
@Composable
fun BerkasScreen(
    state: MainUiState,
    vm: VaultlineViewModel,
    thumbsDir: File?,
    onPickUpload: () -> Unit,
    onDownload: (FileItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val holder = rememberSaveableStateHolder()
    Column(modifier = modifier.fillMaxSize()) {
        if (isAppleFluid()) {
            // APPLE_FLUID: segmented klasik dengan thumb geser 1:1 + rubber-band.
            FluidSegmentedControl(
                labels = listOf(
                    stringResource(R.string.berkas_mode_folder),
                    stringResource(R.string.nav_gallery),
                ),
                selectedIndex = if (state.berkasMode == BerkasMode.FOLDER) 0 else 1,
                onSelect = { idx ->
                    vm.setBerkasMode(if (idx == 0) BerkasMode.FOLDER else BerkasMode.GALERI)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fluidPressFeedback(),
                testTag = "berkas_fluid_segmented",
            )
        } else {
        VaultlineConnectedButtonGroup(
            options = listOf(
                ConnectedOption(
                    value = BerkasMode.FOLDER,
                    label = stringResource(R.string.berkas_mode_folder),
                    testTag = "berkas_mode_folder",
                ),
                ConnectedOption(
                    value = BerkasMode.GALERI,
                    label = stringResource(R.string.nav_gallery),
                    testTag = "berkas_mode_gallery",
                ),
            ),
            selected = state.berkasMode,
            onSelect = vm::setBerkasMode,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            holder.SaveableStateProvider(key = state.berkasMode.name) {
                when (state.berkasMode) {
                    BerkasMode.FOLDER -> FilesScreen(
                        state = state,
                        onSearchChanged = vm::onSearchQueryChanged,
                        onQuickModeChanged = vm::onQuickModeChanged,
                        onFilterChanged = vm::onCategoryFilter,
                        onSortChanged = vm::onSortChanged,
                        onToggleView = vm::toggleGridView,
                        onOpenFolder = vm::openFolder,
                        onJumpCrumb = vm::jumpToCrumb,
                        onToggleSelect = vm::toggleSelection,
                        onClearSelection = vm::clearSelection,
                        onShowDetail = vm::showFileDetail,
                        onDismissDetail = vm::dismissFileDetail,
                        onCreateFolder = vm::createFolder,
                        onNewNote = vm::openNewNoteEditor,
                        onOpenNote = vm::openExistingNote,
                        onPickUpload = onPickUpload,
                        onDownload = onDownload,
                        onRename = vm::renameFile,
                        onMoveItems = vm::moveItems,
                        onCopyItems = vm::copyItems,
                        onTrashSelected = vm::trashSelected,
                        onTrashItem = vm::trashItem,
                        onToggleBookmark = vm::toggleBookmark,
                        onTogglePin = vm::toggleOfflinePin,
                        onStreamExternal = vm::openExternalStream,
                        onOpenInApp = { item -> vm.openFileSmart(item, state.files) },
                        onLoadPreview = vm::fetchPreview,
                        thumbsDir = thumbsDir,
                        isRefreshing = state.refreshingTab == com.example.ui.AppDestination.FILES,
                        onRefresh = vm::pullRefreshFiles,
                        showHeaderTitle = false,
                    )
                    BerkasMode.GALERI -> GalleryScreen(
                        state = state,
                        thumbsDir = thumbsDir,
                        onOpenFile = { item ->
                            vm.openFileSmart(item, state.galleryItems)
                        },
                        onLoadMore = vm::loadMoreGallery,
                        onFilterChange = vm::setGalleryFilter,
                        isRefreshing = state.refreshingTab == com.example.ui.AppDestination.GALLERY,
                        onRefresh = vm::pullRefreshGallery,
                        onOpenBackupHub = { vm.navigateTo(com.example.ui.AppDestination.BACKUP) },
                        showHeaderTitle = false,
                    )
                }
            }
        }
    }
}
