package com.example.engine

import android.content.Context
import com.example.model.FileContentSource
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

open class ContentStreamResolver(val context: Context?) {

    open fun openStream(source: FileContentSource): InputStream {
        return when (source) {
            is FileContentSource.InMemoryBytes -> ByteArrayInputStream(source.bytes)
            is FileContentSource.LocalFile -> {
                val file = File(source.path)
                if (!file.exists() || !file.canRead()) {
                    throw IOException("Source file missing or unreadable: ${source.path}")
                }
                FileInputStream(file)
            }
            is FileContentSource.SafUri -> {
                val ctx = context ?: throw IllegalStateException("Android Context required for SAF URI")
                ctx.contentResolver.openInputStream(source.uri)
                    ?: throw IOException("Unable to open SAF URI: ${source.displayName}")
            }
            is FileContentSource.AssetZipEntry -> {
                val ctx = context ?: throw IllegalStateException("Android Context required for Asset ZIP")
                val rawAsset = ctx.assets.open(source.zipAssetPath)
                val zis = ZipInputStream(rawAsset)
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == source.entryPath) {
                        return object : InputStream() {
                            override fun read(): Int = zis.read()
                            override fun read(b: ByteArray, off: Int, len: Int): Int = zis.read(b, off, len)
                            override fun close() {
                                zis.close()
                            }
                        }
                    }
                    entry = zis.nextEntry
                }
                zis.close()
                throw IOException("Entry ${source.entryPath} not found in ${source.zipAssetPath}")
            }
            is FileContentSource.IsoExtentSlice -> {
                val ctx = context ?: throw IllegalStateException("Android Context required for ISO extent URI")
                val reader = IsoImageReader()
                val sectorSource = reader.openOpticalSafUri(ctx, source.uri)
                reader.openExtentStream(sectorSource, source.extentLba, source.sizeBytes)
            }
            is FileContentSource.LocalIsoExtentSlice -> {
                val reader = IsoImageReader()
                val sectorSource = reader.openOpticalLocalFile(File(source.filePath))
                reader.openExtentStream(sectorSource, source.extentLba, source.sizeBytes)
            }
        }
    }
}
