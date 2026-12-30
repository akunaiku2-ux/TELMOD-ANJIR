/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.platform

/**
 * Ngejembatani katalog Vaultline ke file manager bawaan Android lewat DocumentsProvider (browse, search, recent, rename, trash, create folder/note). Callback onRead pada ProxyFileDescriptorCallback sekarang langsung narik byte range dari DriveEngine.readFileRange di thread proxy khusus.
 */

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.system.ErrnoException
import android.system.OsConstants
import com.example.R
import com.example.VaultlineApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import vaultline.model.EngineError
import vaultline.model.FileItem
import java.io.FileNotFoundException

class VaultlineDocumentsProvider : DocumentsProvider() {
    private val proxyThread = HandlerThread("vaultline-doc-proxy").apply { start() }
    private val proxyHandler = Handler(proxyThread.looper)

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val app = context?.applicationContext as? VaultlineApp ?: return result
        val settings = app.engine.settings.value
        if (!settings.driveProviderEnabled || app.isAppLocked) {
            return result
        }
        val flags = Root.FLAG_SUPPORTS_SEARCH or Root.FLAG_SUPPORTS_RECENTS or
            (if (!settings.readOnlyMode) Root.FLAG_SUPPORTS_CREATE else 0)
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(Root.COLUMN_DOCUMENT_ID, ROOT_DOC_ID)
            add(Root.COLUMN_TITLE, context?.getString(R.string.app_name) ?: "Vaultline")
            add(Root.COLUMN_FLAGS, flags)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(Root.COLUMN_MIME_TYPES, "*/*")
        }
        return result
    }

    override fun queryDocument(documentId: String?, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val app = context?.applicationContext as? VaultlineApp ?: return result
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked) {
            throw FileNotFoundException("Vaultline drive provider disabled or locked")
        }
        if (documentId == null || documentId == ROOT_DOC_ID) {
            result.newRow().apply {
                add(Document.COLUMN_DOCUMENT_ID, ROOT_DOC_ID)
                add(Document.COLUMN_DISPLAY_NAME, context?.getString(R.string.app_name) ?: "Vaultline")
                add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR)
                add(Document.COLUMN_SIZE, 0L)
                add(Document.COLUMN_LAST_MODIFIED, System.currentTimeMillis())
                add(Document.COLUMN_FLAGS, if (app.engine.settings.value.readOnlyMode) 0 else Document.FLAG_DIR_SUPPORTS_CREATE)
            }
            return result
        }
        val item = runBlocking { app.engine.getDetail(documentId)?.item }
            ?: throw FileNotFoundException("Document not found")
        addItemRow(result, item, app.engine.settings.value.readOnlyMode)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String?,
        projection: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val app = context?.applicationContext as? VaultlineApp ?: return result
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked) return result
        val parent = if (parentDocumentId == null || parentDocumentId == ROOT_DOC_ID) null else parentDocumentId
        val page = runBlocking { app.engine.list(parent, limit = 500) }
        val readOnly = app.engine.settings.value.readOnlyMode
        for (item in page.items) addItemRow(result, item, readOnly)
        return result
    }

    override fun querySearchDocuments(
        rootId: String?,
        query: String?,
        projection: Array<out String>?,
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val app = context?.applicationContext as? VaultlineApp ?: return result
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked || query.isNullOrBlank()) return result
        val page = runBlocking { app.engine.search(query) }
        val readOnly = app.engine.settings.value.readOnlyMode
        for (item in page.items) addItemRow(result, item, readOnly)
        return result
    }

    override fun queryRecentDocuments(rootId: String?, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val app = context?.applicationContext as? VaultlineApp ?: return result
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked) return result
        val recent = runBlocking { app.engine.recent() }
        val readOnly = app.engine.settings.value.readOnlyMode
        for (item in recent) addItemRow(result, item, readOnly)
        return result
    }

    override fun isChildDocument(parentDocumentId: String?, documentId: String?): Boolean {
        if (parentDocumentId == null || documentId == null) return false
        if (parentDocumentId == ROOT_DOC_ID) return true
        val app = context?.applicationContext as? VaultlineApp ?: return false
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked) return false
        var currentId: String? = documentId
        var depth = 0
        while (currentId != null && depth < 64) {
            val item = runBlocking { app.engine.getDetail(currentId)?.item } ?: return false
            val nextParent = item.parentId ?: return false
            if (nextParent == parentDocumentId) return true
            currentId = nextParent
            depth++
        }
        return false
    }

    override fun createDocument(parentDocumentId: String?, mimeType: String?, displayName: String?): String {
        val app = context?.applicationContext as? VaultlineApp
            ?: throw FileNotFoundException("Engine unavailable")
        if (app.engine.settings.value.readOnlyMode || app.isAppLocked) {
            throw SecurityException("Read-only mode active")
        }
        val parent = if (parentDocumentId == ROOT_DOC_ID) null else parentDocumentId
        val name = displayName ?: "untitled"
        return if (mimeType == Document.MIME_TYPE_DIR) {
            runBlocking { app.engine.createFolder(parent, name).id }
        } else {
            runBlocking { app.engine.saveNote(parent, name, "").id }
        }
    }

    override fun renameDocument(documentId: String?, displayName: String?): String {
        val app = context?.applicationContext as? VaultlineApp
            ?: throw FileNotFoundException("Engine unavailable")
        if (app.engine.settings.value.readOnlyMode || app.isAppLocked) {
            throw SecurityException("Read-only mode active")
        }
        val id = documentId ?: throw FileNotFoundException()
        runBlocking { app.engine.rename(id, displayName ?: throw IllegalArgumentException("Empty name")) }
        return id
    }

    override fun deleteDocument(documentId: String?) {
        val app = context?.applicationContext as? VaultlineApp
            ?: throw FileNotFoundException("Engine unavailable")
        if (app.engine.settings.value.readOnlyMode || app.isAppLocked) {
            throw SecurityException("Read-only mode active")
        }
        val id = documentId ?: return
        runBlocking { app.engine.trash(listOf(id)) }
    }

    override fun openDocument(
        documentId: String?,
        mode: String?,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor {
        val app = context?.applicationContext as? VaultlineApp
            ?: throw FileNotFoundException("Engine unavailable")
        if (!app.engine.settings.value.driveProviderEnabled || app.isAppLocked) {
            throw FileNotFoundException("Provider disabled or locked")
        }
        if (mode != null && mode.contains('w', ignoreCase = true)) {
            if (app.engine.settings.value.readOnlyMode) {
                throw SecurityException("Read-only mode active")
            }
            throw UnsupportedOperationException("Write streaming not supported; upload or replace files inside Vaultline")
        }
        val id = documentId ?: throw FileNotFoundException()
        val detail = runBlocking { app.engine.getDetail(id) } ?: throw FileNotFoundException()
        val storageManager = context?.getSystemService(StorageManager::class.java)
            ?: throw FileNotFoundException("StorageManager unavailable")
        return storageManager.openProxyFileDescriptor(
            ParcelFileDescriptor.MODE_READ_ONLY,
            object : ProxyFileDescriptorCallback() {
                override fun onGetSize(): Long = detail.item.sizeBytes
                override fun onRead(offset: Long, size: Int, data: ByteArray?): Int {
                    if (data == null || size <= 0) return 0
                    if (detail.item.sizeBytes in 1L..offset) return 0
                    if (offset < 0L) throw ErrnoException("onRead", OsConstants.EINVAL)
                    val safeLen = minOf(size, data.size)
                    val bytes = try {
                        runBlocking { app.engine.readFileRange(id, offset, safeLen) }
                    } catch (e: CancellationException) {
                        throw ErrnoException("onRead", OsConstants.EINTR)
                    } catch (e: EngineError.AuthRequired) {
                        throw ErrnoException("onRead", OsConstants.ENOTCONN)
                    } catch (e: EngineError.NotFound) {
                        throw ErrnoException("onRead", OsConstants.ENOENT)
                    } catch (e: Exception) {
                        throw ErrnoException("onRead", OsConstants.EIO)
                    }
                    if (bytes.isEmpty()) return 0
                    val copied = minOf(bytes.size, safeLen)
                    System.arraycopy(bytes, 0, data, 0, copied)
                    return copied
                }
                override fun onRelease() = Unit
            },
            proxyHandler,
        )
    }

    override fun shutdown() {
        proxyThread.quitSafely()
        super.shutdown()
    }

    private fun addItemRow(cursor: MatrixCursor, item: FileItem, readOnly: Boolean) {
        val flags = when {
            readOnly -> 0
            item.isFolder -> Document.FLAG_DIR_SUPPORTS_CREATE or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
            else -> Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        }
        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, item.id)
            add(Document.COLUMN_DISPLAY_NAME, item.name)
            add(Document.COLUMN_MIME_TYPE, if (item.isFolder) Document.MIME_TYPE_DIR else item.mimeType)
            add(Document.COLUMN_SIZE, item.sizeBytes)
            add(Document.COLUMN_LAST_MODIFIED, item.modifiedMs)
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    companion object {
        const val ROOT_ID = "vaultline_root"
        const val ROOT_DOC_ID = "root"

        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_MIME_TYPES,
        )
        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
        )
    }
}
