package com.example.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.model.DiscEntry
import com.example.model.DiscFile
import com.example.model.DiscFolder
import com.example.model.FileContentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

object SafDocumentHelper {

    fun tryTakePersistableReadPermission(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Transient grant is still valid for the current session
        }
    }

    fun resolveDocumentFile(context: Context, uri: Uri, parentId: String): DiscFile {
        tryTakePersistableReadPermission(context, uri)
        var displayName = queryDisplayName(context, uri) ?: "imported_file"
        var size = -1L

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        val queried = cursor.getString(nameIdx)?.trim()
                        if (!queried.isNullOrBlank()) displayName = queried
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (size < 0L) {
            size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length
            } ?: 0L
        }
        if (size < 0L) size = 0L

        return DiscFile(
            id = "file_${UUID.randomUUID()}",
            name = displayName,
            parentId = parentId,
            source = FileContentSource.SafUri(
                uriString = uri.toString(),
                sizeBytes = size,
                displayName = displayName
            )
        )
    }

    suspend fun importDocumentTree(
        context: Context,
        treeUri: Uri,
        targetParentId: String
    ): DiscFolder = withContext(Dispatchers.IO) {
        tryTakePersistableReadPermission(context, treeUri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val rootName = queryDisplayName(context, rootDocUri) ?: "ImportedFolder"

        suspend fun readDir(docId: String, name: String, parentId: String): DiscFolder {
            currentCoroutineContext().ensureActive()
            val folderId = "dir_${UUID.randomUUID()}"
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val entries = mutableListOf<DiscEntry>()

            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val childDocId = cursor.getString(idCol)
                    val childName = cursor.getString(nameCol) ?: "untitled"
                    val mime = cursor.getString(mimeCol) ?: ""
                    val childSize = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        entries.add(readDir(childDocId, childName, folderId))
                    } else {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                        entries.add(
                            DiscFile(
                                id = "file_${UUID.randomUUID()}",
                                name = childName,
                                parentId = folderId,
                                source = FileContentSource.SafUri(
                                    uriString = fileUri.toString(),
                                    sizeBytes = childSize.coerceAtLeast(0L),
                                    displayName = childName
                                )
                            )
                        )
                    }
                }
            }
            return DiscFolder(
                id = folderId,
                name = name,
                parentId = parentId,
                children = entries
            )
        }

        readDir(rootDocId, rootName, targetParentId)
    }

    suspend fun listFilesInTree(
        context: Context,
        treeUri: Uri
    ): List<Pair<String, Uri>> = withContext(Dispatchers.IO) {
        tryTakePersistableReadPermission(context, treeUri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        val files = mutableListOf<Pair<String, Uri>>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val mime = cursor.getString(mimeCol) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val childName = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                val childDocId = cursor.getString(idCol) ?: continue
                val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                files.add(childName to fileUri)
            }
        }
        files
    }

    fun ensureSubfolderInTree(
        context: Context,
        treeUri: Uri,
        relativeDirPath: String
    ): Uri {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        var currentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val segments = relativeDirPath.split('/').filter { it.isNotBlank() }

        for (seg in segments) {
            val existing = findChildDocument(context, treeUri, currentUri, seg)
            currentUri = existing ?: DocumentsContract.createDocument(
                context.contentResolver,
                currentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                seg
            ) ?: throw IOException("Unable to create destination directory: $seg")
        }
        return currentUri
    }

    fun createFileInDirectory(
        context: Context,
        dirUri: Uri,
        filename: String,
        mimeType: String = "application/octet-stream"
    ): Uri {
        return DocumentsContract.createDocument(
            context.contentResolver,
            dirUri,
            mimeType,
            filename
        ) ?: throw IOException("Unable to create destination file: $filename")
    }

    fun deleteDocumentSilently(context: Context, uri: Uri) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Exception) {
        }
    }

    fun findChildDocument(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri,
        targetName: String,
        ignoreCase: Boolean = true
    ): Uri? {
        val parentDocId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val display = cursor.getString(nameCol) ?: continue
                if (display.equals(targetName, ignoreCase = ignoreCase)) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idCol))
                }
            }
        }
        return null
    }

    fun listChildNamesLower(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri
    ): Set<String> {
        val names = mutableSetOf<String>()
        val parentDocId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val display = cursor.getString(nameCol)?.trim()
                    if (!display.isNullOrBlank()) names.add(display.lowercase())
                }
            }
        }
        return names
    }

    fun makeUniqueCopyFilenameInDirectory(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri,
        desiredName: String
    ): String {
        val existing = listChildNamesLower(context, treeUri, parentDocUri)
        if (desiredName.lowercase() !in existing) return desiredName
        val hasExt = desiredName.contains('.') && !desiredName.startsWith('.')
        val stem = if (hasExt) desiredName.substringBeforeLast('.') else desiredName
        val dotExt = if (hasExt) "." + desiredName.substringAfterLast('.') else ""
        var counter = 1
        while (true) {
            val candidate = "$stem ($counter)$dotExt"
            if (candidate.lowercase() !in existing) return candidate
            counter++
        }
    }

    fun openOverwriteOutputStream(
        context: Context,
        treeUri: Uri,
        parentDocUri: Uri,
        existingUri: Uri,
        filename: String,
        mimeType: String = "application/octet-stream"
    ): java.io.OutputStream {
        // Prefer truncating existing document; if provider disallows "wt", delete & recreate cleanly
        runCatching {
            context.contentResolver.openOutputStream(existingUri, "wt")
        }.getOrNull()?.let { return it }

        deleteDocumentSilently(context, existingUri)
        val recreated = createFileInDirectory(context, parentDocUri, filename, mimeType)
        return context.contentResolver.openOutputStream(recreated, "wt")
            ?: context.contentResolver.openOutputStream(recreated, "w")
            ?: throw IOException("Unable to overwrite destination file: $filename")
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? = queryDisplayName(context, uri)

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    OpenableColumns.DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val openableIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (openableIdx >= 0 && !cursor.isNull(openableIdx)) {
                        val v = cursor.getString(openableIdx)?.trim()
                        if (!v.isNullOrBlank()) return@use v
                    }
                    val docIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (docIdx >= 0 && !cursor.isNull(docIdx)) {
                        val v = cursor.getString(docIdx)?.trim()
                        if (!v.isNullOrBlank()) return@use v
                    }
                }
                null
            }
        }.getOrNull()
        if (!queried.isNullOrBlank()) return queried

        val rawCandidate = runCatching {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.getDocumentId(uri)
            } else {
                uri.lastPathSegment
            }
        }.getOrNull() ?: uri.lastPathSegment ?: return null

        val cleaned = Uri.decode(rawCandidate)
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringAfterLast(':')
            .trim()
        return cleaned.takeIf { it.isNotBlank() }
    }
}
