package com.example.engine

import com.example.model.*

object FilenameValidator {

    private val ISO_D_CHARS = Regex("^[A-Z0-9_]+$")

    fun validateTree(root: DiscFolder, fsConfig: FileSystemConfig): List<FilenameValidationIssue> {
        val issues = mutableListOf<FilenameValidationIssue>()

        fun visitFolder(folder: DiscFolder, depth: Int) {
            val normalizedNames = mutableMapOf<String, Int>()

            if (fsConfig.usesIso9660 && fsConfig.isoLevel == Iso9660Level.LEVEL_1 && depth > 8) {
                issues.add(
                    FilenameValidationIssue(
                        entryId = folder.id,
                        originalName = folder.name,
                        suggestedName = folder.name,
                        reason = "Directory depth $depth exceeds ISO 9660 Level 1 limit (8 levels).",
                        severity = ValidationSeverity.WARNING
                    )
                )
            }

            for (child in folder.children) {
                val isDir = child is DiscFolder
                val normalized = normalizeForPrimaryFs(child.name, isDir, fsConfig)

                // Check 4GB file limit on ISO9660 Level 1/2 without UDF
                if (child is DiscFile && !fsConfig.usesUdf &&
                    fsConfig.usesIso9660 && !fsConfig.isoLevel.allowsMultiExtent &&
                    child.source.sizeBytes >= 0xFFFFFFFFL
                ) {
                    issues.add(
                        FilenameValidationIssue(
                            entryId = child.id,
                            originalName = child.name,
                            suggestedName = child.name,
                            reason = "File exceeds 4 GiB limit for ISO 9660 ${fsConfig.isoLevel.label}. Switch to Level 3 or UDF.",
                            severity = ValidationSeverity.ERROR
                        )
                    )
                }

                if (fsConfig.usesIso9660 && !fsConfig.usesJoliet && !fsConfig.usesUdf && !fsConfig.includeRockRidge) {
                    if (normalized != child.name) {
                        issues.add(
                            FilenameValidationIssue(
                                entryId = child.id,
                                originalName = child.name,
                                suggestedName = normalized,
                                reason = "Filename will be converted to '$normalized' for strict ${fsConfig.isoLevel.label}.",
                                severity = ValidationSeverity.WARNING
                            )
                        )
                    }
                } else if (fsConfig.usesJoliet && child.name.length > 64) {
                    val shortened = truncatePreservingExt(child.name, 64)
                    issues.add(
                        FilenameValidationIssue(
                            entryId = child.id,
                            originalName = child.name,
                            suggestedName = shortened,
                            reason = "Filename exceeds Joliet 64-character limit and will be truncated.",
                            severity = ValidationSeverity.WARNING
                        )
                    )
                }

                if (child.name.contains('/') || child.name.contains('\\') || child.name.contains('\u0000')) {
                    issues.add(
                        FilenameValidationIssue(
                            entryId = child.id,
                            originalName = child.name,
                            suggestedName = child.name.replace('/', '_').replace('\\', '_'),
                            reason = "Filename contains illegal path separator characters.",
                            severity = ValidationSeverity.ERROR
                        )
                    )
                }

                val key = normalized.uppercase()
                val count = normalizedNames.getOrDefault(key, 0) + 1
                normalizedNames[key] = count
                if (count > 1) {
                    issues.add(
                        FilenameValidationIssue(
                            entryId = child.id,
                            originalName = child.name,
                            suggestedName = "${normalized}_$count",
                            reason = "Name collision detected in '${folder.name}' after filesystem normalization.",
                            severity = ValidationSeverity.ERROR
                        )
                    )
                }

                if (child is DiscFolder) {
                    visitFolder(child, depth + 1)
                }
            }
        }

        visitFolder(root, 1)
        return issues
    }

    fun normalizeForPrimaryFs(name: String, isDir: Boolean, fsConfig: FileSystemConfig): String {
        if (!fsConfig.usesIso9660) {
            return name.take(255)
        }
        return when (fsConfig.isoLevel) {
            Iso9660Level.LEVEL_1 -> toIsoLevel1Name(name, isDir)
            Iso9660Level.LEVEL_2, Iso9660Level.LEVEL_3 -> toIsoLevel2Name(name, isDir)
        }
    }

    fun toIsoLevel1Name(name: String, isDir: Boolean): String {
        val clean = { s: String ->
            s.uppercase().map { c ->
                if (c in 'A'..'Z' || c in '0'..'9' || c == '_') c else '_'
            }.joinToString("")
        }
        if (isDir) {
            return clean(name).take(8).ifEmpty { "DIR" }
        }
        val dotIdx = name.lastIndexOf('.')
        return if (dotIdx > 0 && dotIdx < name.length - 1) {
            val base = clean(name.substring(0, dotIdx)).take(8).ifEmpty { "FILE" }
            val ext = clean(name.substring(dotIdx + 1)).take(3)
            if (ext.isNotEmpty()) "$base.$ext" else base
        } else {
            clean(name).take(8).ifEmpty { "FILE" }
        }
    }

    fun toIsoLevel2Name(name: String, isDir: Boolean): String {
        val clean = { s: String ->
            s.uppercase().map { c ->
                if (c in 'A'..'Z' || c in '0'..'9' || c == '_') c else '_'
            }.joinToString("")
        }
        if (isDir) {
            return clean(name).take(31).ifEmpty { "DIR" }
        }
        val dotIdx = name.lastIndexOf('.')
        return if (dotIdx > 0 && dotIdx < name.length - 1) {
            val ext = clean(name.substring(dotIdx + 1)).take(8)
            val maxBase = (30 - ext.length).coerceAtLeast(1)
            val base = clean(name.substring(0, dotIdx)).take(maxBase).ifEmpty { "FILE" }
            "$base.$ext"
        } else {
            clean(name).take(31).ifEmpty { "FILE" }
        }
    }

    fun toJolietName(name: String): String {
        val sanitized = name.map { c ->
            when (c) {
                '*', '/', ':', ';', '?', '\\' -> '_'
                else -> c
            }
        }.joinToString("")
        return truncatePreservingExt(sanitized, 64).ifEmpty { "ITEM" }
    }

    private fun truncatePreservingExt(name: String, maxLen: Int): String {
        if (name.length <= maxLen) return name
        val dotIdx = name.lastIndexOf('.')
        return if (dotIdx > 0 && name.length - dotIdx <= 10) {
            val ext = name.substring(dotIdx)
            val baseLen = (maxLen - ext.length).coerceAtLeast(1)
            name.substring(0, baseLen) + ext
        } else {
            name.take(maxLen)
        }
    }
}
