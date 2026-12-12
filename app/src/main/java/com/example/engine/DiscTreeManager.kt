package com.example.engine

import com.example.model.*
import java.util.UUID

object DiscTreeManager {

    fun findFolder(root: DiscFolder, folderId: String): DiscFolder? {
        if (root.id == folderId) return root
        for (child in root.children) {
            if (child is DiscFolder) {
                val found = findFolder(child, folderId)
                if (found != null) return found
            }
        }
        return null
    }

    fun getBreadcrumbs(root: DiscFolder, targetFolderId: String): List<DiscFolder> {
        fun search(cur: DiscFolder, path: List<DiscFolder>): List<DiscFolder>? {
            val nextPath = path + cur
            if (cur.id == targetFolderId) return nextPath
            for (child in cur.children) {
                if (child is DiscFolder) {
                    val found = search(child, nextPath)
                    if (found != null) return found
                }
            }
            return null
        }
        return search(root, emptyList()) ?: listOf(root)
    }

    fun getAllFolders(root: DiscFolder): List<Pair<DiscFolder, String>> {
        val result = mutableListOf<Pair<DiscFolder, String>>()
        fun walk(folder: DiscFolder, path: String) {
            result.add(folder to path)
            for (child in folder.children.filterIsInstance<DiscFolder>()) {
                val childPath = if (path == "/") "/${child.name}" else "$path/${child.name}"
                walk(child, childPath)
            }
        }
        walk(root, "/")
        return result
    }

    fun addEntriesToFolder(
        root: DiscFolder,
        targetFolderId: String,
        newEntries: List<DiscEntry>,
        conflictAction: FileConflictAction = FileConflictAction.OVERWRITE,
        perEntryActions: Map<String, FileConflictAction> = emptyMap()
    ): DiscFolder {
        if (root.id == targetFolderId) {
            val updated = newEntries.map { entry ->
                when (entry) {
                    is DiscFile -> entry.copy(parentId = targetFolderId)
                    is DiscFolder -> entry.copy(parentId = targetFolderId)
                }
            }
            return root.copy(
                children = mergeWithConflictResolution(
                    existing = root.children,
                    incoming = updated,
                    defaultAction = conflictAction,
                    perEntryActions = perEntryActions
                )
            )
        }
        return root.copy(
            children = root.children.map { child ->
                if (child is DiscFolder) {
                    addEntriesToFolder(child, targetFolderId, newEntries, conflictAction, perEntryActions)
                } else child
            }
        )
    }

    fun findConflictingNames(
        root: DiscFolder,
        targetFolderId: String,
        incoming: List<DiscEntry>
    ): List<String> {
        val folder = findFolder(root, targetFolderId) ?: return emptyList()
        val seenNames = folder.children.map { it.name.lowercase() }.toMutableSet()
        val conflicts = mutableListOf<String>()
        for (item in incoming) {
            val key = item.name.lowercase()
            if (!seenNames.add(key)) {
                conflicts.add(item.name)
            }
        }
        return conflicts
    }

    fun findEntryInFolderByName(root: DiscFolder, folderId: String, name: String): DiscEntry? {
        val folder = findFolder(root, folderId) ?: return null
        return folder.children.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    fun makeUniqueCopyName(
        existingNamesLower: Set<String>,
        desiredName: String,
        isDirectory: Boolean
    ): String {
        if (desiredName.lowercase() !in existingNamesLower) return desiredName
        val stem: String
        val dotExt: String
        if (!isDirectory && desiredName.contains('.') && !desiredName.startsWith('.')) {
            stem = desiredName.substringBeforeLast('.')
            dotExt = "." + desiredName.substringAfterLast('.')
        } else {
            stem = desiredName
            dotExt = ""
        }
        var counter = 1
        while (true) {
            val candidate = "$stem ($counter)$dotExt"
            if (candidate.lowercase() !in existingNamesLower) return candidate
            counter++
        }
    }

    fun createSubfolder(root: DiscFolder, parentId: String, name: String): DiscFolder {
        val cleanName = name.trim().ifEmpty { "New Folder" }
        val newFolder = DiscFolder(
            id = "dir_${UUID.randomUUID()}",
            name = cleanName,
            parentId = parentId
        )
        return addEntriesToFolder(root, parentId, listOf(newFolder))
    }

    fun removeEntry(root: DiscFolder, entryId: String): DiscFolder {
        return root.copy(
            children = root.children.filterNot { it.id == entryId }.map { child ->
                if (child is DiscFolder) removeEntry(child, entryId) else child
            }
        )
    }

    fun renameEntry(root: DiscFolder, entryId: String, newName: String): DiscFolder {
        val clean = newName.trim()
        if (clean.isEmpty()) return root
        return root.copy(
            children = root.children.map { child ->
                when {
                    child.id == entryId && child is DiscFile ->
                        child.copy(name = clean, extension = clean.substringAfterLast('.', "").uppercase())
                    child.id == entryId && child is DiscFolder ->
                        child.copy(name = clean)
                    child is DiscFolder -> renameEntry(child, entryId, clean)
                    else -> child
                }
            }
        )
    }

    fun moveEntry(root: DiscFolder, entryId: String, destinationFolderId: String): DiscFolder {
        if (entryId == root.id || entryId == destinationFolderId) return root
        val entry = findEntry(root, entryId) ?: return root
        val currentParentId = findParentFolder(root, entryId)?.id ?: entry.parentId
        if (currentParentId == destinationFolderId) return root
        if (entry is DiscFolder && isDescendant(entry, destinationFolderId)) {
            return root // Cannot move folder into itself/descendant
        }
        val withoutEntry = removeEntry(root, entryId)
        return addEntriesToFolder(withoutEntry, destinationFolderId, listOf(entry))
    }

    fun moveEntryOrder(root: DiscFolder, parentFolderId: String, entryId: String, delta: Int): DiscFolder {
        if (delta == 0) return root
        if (root.id == parentFolderId) {
            val list = root.children.toMutableList()
            val idx = list.indexOfFirst { it.id == entryId }
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex.coerceAtLeast(0))
            if (idx >= 0 && idx != targetIdx) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
                return root.copy(children = list)
            }
            return root
        }
        return root.copy(
            children = root.children.map { child ->
                if (child is DiscFolder) moveEntryOrder(child, parentFolderId, entryId, delta) else child
            }
        )
    }

    fun searchEntries(root: DiscFolder, query: String): List<Pair<DiscEntry, String>> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val matches = mutableListOf<Pair<DiscEntry, String>>()
        fun walk(folder: DiscFolder, path: String) {
            for (child in folder.children) {
                val childPath = if (path == "/") "/${child.name}" else "$path/${child.name}"
                if (child.name.lowercase().contains(q)) {
                    matches.add(child to childPath)
                }
                if (child is DiscFolder) {
                    walk(child, childPath)
                }
            }
        }
        walk(root, "/")
        return matches
    }

    fun sortEntries(entries: List<DiscEntry>, sortField: DiscSortField, ascending: Boolean): List<DiscEntry> {
        val folders = entries.filterIsInstance<DiscFolder>()
        val files = entries.filterIsInstance<DiscFile>()

        val sortedFolders = when (sortField) {
            DiscSortField.NAME, DiscSortField.TYPE ->
                if (ascending) folders.sortedBy { it.name.lowercase() } else folders.sortedByDescending { it.name.lowercase() }
            DiscSortField.SIZE ->
                if (ascending) folders.sortedBy { computeFolderSize(it) } else folders.sortedByDescending { computeFolderSize(it) }
        }
        val sortedFiles = when (sortField) {
            DiscSortField.NAME ->
                if (ascending) files.sortedBy { it.name.lowercase() } else files.sortedByDescending { it.name.lowercase() }
            DiscSortField.SIZE ->
                if (ascending) files.sortedBy { it.source.sizeBytes } else files.sortedByDescending { it.source.sizeBytes }
            DiscSortField.TYPE ->
                if (ascending) files.sortedBy { it.extension } else files.sortedByDescending { it.extension }
        }
        return sortedFolders + sortedFiles
    }

    fun computeFolderSize(folder: DiscFolder): Long {
        var total = 0L
        for (child in folder.children) {
            total += when (child) {
                is DiscFile -> child.source.sizeBytes
                is DiscFolder -> computeFolderSize(child)
            }
        }
        return total
    }

    fun findEntry(root: DiscFolder, entryId: String): DiscEntry? {
        for (child in root.children) {
            if (child.id == entryId) return child
            if (child is DiscFolder) {
                val found = findEntry(child, entryId)
                if (found != null) return found
            }
        }
        return null
    }

    fun findParentFolder(root: DiscFolder, entryId: String): DiscFolder? {
        for (child in root.children) {
            if (child.id == entryId) return root
            if (child is DiscFolder) {
                val found = findParentFolder(child, entryId)
                if (found != null) return found
            }
        }
        return null
    }

    fun isDescendant(folder: DiscFolder, candidateId: String): Boolean {
        if (folder.id == candidateId) return true
        return folder.children.filterIsInstance<DiscFolder>().any { isDescendant(it, candidateId) }
    }

    private fun mergeWithConflictResolution(
        existing: List<DiscEntry>,
        incoming: List<DiscEntry>,
        defaultAction: FileConflictAction,
        perEntryActions: Map<String, FileConflictAction>
    ): List<DiscEntry> {
        val result = existing.toMutableList()
        for (item in incoming) {
            val idx = result.indexOfFirst { it.name.equals(item.name, ignoreCase = true) }
            if (idx >= 0) {
                val action = perEntryActions[item.name] ?: perEntryActions[item.name.lowercase()] ?: defaultAction
                when (action) {
                    FileConflictAction.OVERWRITE -> {
                        result[idx] = item
                    }
                    FileConflictAction.COPY -> {
                        val existingNames = result.map { it.name.lowercase() }.toSet()
                        val uniqueName = makeUniqueCopyName(
                            existingNamesLower = existingNames,
                            desiredName = item.name,
                            isDirectory = item is DiscFolder
                        )
                        val renamed = when (item) {
                            is DiscFile -> item.copy(
                                name = uniqueName,
                                extension = uniqueName.substringAfterLast('.', "").uppercase()
                            )
                            is DiscFolder -> item.copy(name = uniqueName)
                        }
                        result.add(renamed)
                    }
                    FileConflictAction.CANCEL -> {
                        // Keep existing entry unchanged
                    }
                }
            } else {
                result.add(item)
            }
        }
        return result
    }
}
