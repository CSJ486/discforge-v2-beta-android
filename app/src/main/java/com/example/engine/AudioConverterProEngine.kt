package com.example.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.model.AudioProConversionOptions
import com.example.model.AudioProConversionReport
import com.example.model.AudioProEngineMode
import com.example.model.AudioProOutputFormat
import com.example.model.AudioProSourceMetadata
import com.example.model.FileContentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

object AudioConverterProEngine {

    private const val WAVEFORM_BARS = 44

    private val FLAC_CRC8_TABLE = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i
            for (bit in 0 until 8) {
                crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF
            }
            this[i] = crc
        }
    }

    private val FLAC_CRC16_TABLE = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i shl 8
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x8005) and 0xFFFF else (crc shl 1) and 0xFFFF
            }
            this[i] = crc
        }
    }

    suspend fun probeSourceAudio(
        context: Context?,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String
    ): AudioProSourceMetadata = withContext(Dispatchers.IO) {
        val ext = filename.substringAfterLast('.', "").uppercase()
        val parsedFileTags = AudioCdEngine.parseTrackMetadataFromFilename(filename)
        // 1. Try pure-Kotlin WAV / AIFF inspection first
        probeWavOrAiff(streamResolver, source, filename)?.let { wavMeta ->
            return@withContext wavMeta.copy(
                detectedTitle = parsedFileTags.first,
                detectedArtist = parsedFileTags.second
            )
        }

        // 2. Prefer built-in native FFmpeg (.so) probing for full multi-codec support & accurate waveform
        if (context != null && FfmpegNativeEngine.inspectNativeEnvironment(context).isAvailable) {
            FfmpegNativeEngine.probeAudioWithFfmpeg(context, streamResolver, source, filename)?.let { ffMeta ->
                return@withContext ffMeta
            }
        }

        // 3. Fallback to Android MediaExtractor for MP3 / FLAC / M4A / OGG / OPUS / WMA / AAC
        if (context == null) {
            return@withContext AudioProSourceMetadata(
                filename = filename,
                codecLabel = ext.ifBlank { "PCM" },
                sampleRate = 44_100,
                channels = 2,
                bitsPerSample = 16,
                durationMs = 0L,
                fileSizeBytes = source.sizeBytes,
                waveformPeaks = emptyList(),
                detectedTitle = parsedFileTags.first,
                detectedArtist = parsedFileTags.second
            )
        }

        val extractor = MediaExtractor()
        var tempFile: File? = null
        var detectedTitle = parsedFileTags.first
        var detectedArtist = parsedFileTags.second
        var detectedAlbum = ""
        try {
            when (source) {
                is FileContentSource.SafUri -> {
                    extractor.setDataSource(context, source.uri, null)
                    runCatching {
                        val mmr = android.media.MediaMetadataRetriever()
                        mmr.setDataSource(context, source.uri)
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { detectedTitle = it }
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { detectedArtist = it }
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { detectedAlbum = it }
                        mmr.release()
                    }
                }
                is FileContentSource.LocalFile -> {
                    extractor.setDataSource(source.path)
                    runCatching {
                        val mmr = android.media.MediaMetadataRetriever()
                        mmr.setDataSource(source.path)
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { detectedTitle = it }
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { detectedArtist = it }
                        mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { detectedAlbum = it }
                        mmr.release()
                    }
                }
                else -> {
                    val temp = File(context.cacheDir, "pro_probe_${UUID.randomUUID()}.${ext.lowercase().ifBlank { "tmp" }}")
                    tempFile = temp
                    streamResolver.openStream(source).use { ins ->
                        FileOutputStream(temp).use { fos -> ins.copyTo(fos) }
                    }
                    extractor.setDataSource(temp.absolutePath)
                }
            }
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioFormat = fmt
                    break
                }
            }
            if (audioFormat == null) throw IOException("No audio track found in '$filename'")
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: "audio/unknown"
            val sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            val channels = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) audioFormat.getLong(MediaFormat.KEY_DURATION) else 0L
            val bits = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                audioFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
            ) {
                when (audioFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                    AudioFormat.ENCODING_PCM_FLOAT -> 32
                    AudioFormat.ENCODING_PCM_8BIT -> 8
                    else -> 16
                }
            } else 16

            // Approximate waveform envelope from packet size distribution across track (fast, zero-lag)
            val peaks = sampleEnvelopeFromExtractor(extractor, durationUs)
            val codecLabel = when {
                mime.contains("mpeg", true) -> "MP3"
                mime.contains("flac", true) -> "FLAC"
                mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC / M4A"
                mime.contains("vorbis", true) -> "OGG Vorbis"
                mime.contains("opus", true) -> "Opus"
                mime.contains("raw", true) -> "PCM"
                else -> ext.ifBlank { mime.substringAfter('/') }
            }
            AudioProSourceMetadata(
                filename = filename,
                uriString = (source as? FileContentSource.SafUri)?.uriString ?: "",
                codecLabel = codecLabel,
                sampleRate = sampleRate,
                channels = channels,
                bitsPerSample = bits,
                durationMs = (durationUs / 1000L).coerceAtLeast(0L),
                fileSizeBytes = source.sizeBytes,
                waveformPeaks = peaks,
                detectedTitle = detectedTitle,
                detectedArtist = detectedArtist,
                detectedAlbum = detectedAlbum
            )
        } finally {
            try { extractor.release() } catch (_: Exception) {}
            tempFile?.delete()
        }
    }

    fun resolveEffectiveSampleRate(requestedHz: Int, format: AudioProOutputFormat): Int {
        val clamped = requestedHz.coerceIn(8_000, 192_000)
        return when (format) {
            AudioProOutputFormat.MP3 -> Mp3PureEncoder.resolveNearestMpegSampleRate(clamped)
            AudioProOutputFormat.M4A_AAC -> Mp3PureEncoder.resolveNearestMpegSampleRate(clamped)
            AudioProOutputFormat.OPUS -> FfmpegNativeEngine.resolveNearestOpusSampleRate(clamped)
            else -> clamped
        }
    }

    fun resolveEffectiveBitrateKbps(requestedKbps: Int, format: AudioProOutputFormat, sampleRateHz: Int): Int? {
        if (!format.supportsBitrate) return null
        return when (format) {
            AudioProOutputFormat.MP3 -> Mp3PureEncoder.resolveNearestMpegBitrate(requestedKbps.coerceIn(8, 320), sampleRateHz)
            AudioProOutputFormat.M4A_AAC -> requestedKbps.coerceIn(32, 512)
            AudioProOutputFormat.OGG -> requestedKbps.coerceIn(16, 510)
            AudioProOutputFormat.OPUS -> requestedKbps.coerceIn(16, 510)
            else -> null
        }
    }

    fun estimateOutputSizeBytes(durationMs: Long, options: AudioProConversionOptions): Long {
        if (durationMs <= 0L) return 0L
        val trimStart = options.trimStartMs.coerceAtLeast(0L)
        val effectiveDurMs = if (options.trimEndMs > trimStart && options.trimEndMs > 0L) {
            (minOf(durationMs, options.trimEndMs) - trimStart).coerceAtLeast(0L)
        } else {
            (durationMs - trimStart).coerceAtLeast(0L)
        }
        val sec = effectiveDurMs / 1000.0
        val ch = if (options.stereoChannels) 2 else 1
        val rate = resolveEffectiveSampleRate(options.targetSampleRate, options.outputFormat)
        return when (options.outputFormat) {
            AudioProOutputFormat.WAV_16, AudioProOutputFormat.AIFF -> (sec * rate * ch * 2.0 + 64.0).toLong()
            AudioProOutputFormat.WAV_24 -> (sec * rate * ch * 3.0 + 64.0).toLong()
            AudioProOutputFormat.RAW_PCM -> (sec * rate * ch * 2.0).toLong()
            AudioProOutputFormat.FLAC -> ((sec * rate * ch * 2.0) * 0.58).toLong()
            AudioProOutputFormat.MP3, AudioProOutputFormat.M4A_AAC, AudioProOutputFormat.OGG, AudioProOutputFormat.OPUS -> {
                val kbps = resolveEffectiveBitrateKbps(options.bitrateKbps, options.outputFormat, rate) ?: 192
                ((sec * kbps * 1000.0) / 8.0 + 2048.0).toLong()
            }
        }
    }

    suspend fun convertAudioPro(
        context: Context?,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        sourceFilename: String,
        outputFilename: String,
        options: AudioProConversionOptions,
        outputStream: OutputStream,
        onProgress: ((Float, String) -> Unit)? = null
    ): AudioProConversionReport = withContext(Dispatchers.IO) {
        // Primary native path: Built-in FFmpeg (.so) engine when enabled & installed in APK
        if (context != null &&
            options.engineMode == AudioProEngineMode.AUTO_FFMPEG &&
            FfmpegNativeEngine.inspectNativeEnvironment(context).isAvailable
        ) {
            return@withContext FfmpegNativeEngine.transcodeAudioWithFfmpeg(
                context = context,
                streamResolver = streamResolver,
                source = source,
                sourceFilename = sourceFilename,
                outputFilename = outputFilename,
                options = options,
                outputStream = outputStream,
                onProgress = onProgress
            )
        }

        val startMs = System.currentTimeMillis()
        val effectiveRate = resolveEffectiveSampleRate(options.targetSampleRate, options.outputFormat)
        val effectiveChannels = if (options.stereoChannels) 2 else 1
        val effectiveBitrateKbps = resolveEffectiveBitrateKbps(options.bitrateKbps, options.outputFormat, effectiveRate)
        val tagTitle = options.tagTitle.trim().ifBlank { sourceFilename.substringBeforeLast('.') }
        val tagArtist = options.tagArtist.trim()
        val tagAlbum = options.tagAlbum.trim()

        onProgress?.invoke(0.05f, "Decoding source audio stream...")

        // Work with temp files when available, or in-memory stream fallback on headless JVM tests
        val workDir = context?.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".")
        val decodedPcmFile = File(workDir, "discforge_pro_pcm_${UUID.randomUUID()}.f32")
        val processedPcmFile = File(workDir, "discforge_pro_proc_${UUID.randomUUID()}.s16")
        try {
            // Decode to 32-bit float interleaved stereo/mono at target sample rate
            val decodeStats = decodeToFloatPcmFile(
                context = context,
                streamResolver = streamResolver,
                source = source,
                filename = sourceFilename,
                targetSampleRate = effectiveRate,
                targetChannels = effectiveChannels,
                trimStartMs = options.trimStartMs,
                trimEndMs = options.trimEndMs,
                destFloatFile = decodedPcmFile,
                onProgress = { frac -> onProgress?.invoke(0.05f + frac * 0.45f, "Decoding & resampling to $effectiveRate Hz...") }
            )

            val totalFrames = decodeStats.totalFrames
            if (totalFrames <= 0L) {
                throw IOException("Decoded audio contains 0 samples (check trim range or source audio).")
            }

            // Compute combined DC offset, manual preamp gain, and peak normalization (-0.3 dBFS)
            val dcL = if (options.removeDcOffset) decodeStats.meanL else 0f
            val dcR = if (options.removeDcOffset) decodeStats.meanR else 0f
            val manualGain = if (abs(options.preampGainDb) > 0.05f) {
                10.0.pow((options.preampGainDb.coerceIn(-12f, 12f) / 20.0)).toFloat()
            } else 1.0f
            val adjustedPeak = (decodeStats.peakAbs * manualGain).coerceAtLeast(0.0001f)
            val normGain = if (options.normalizePeak && adjustedPeak > 0.0001f && adjustedPeak < 0.966f) {
                0.966f / adjustedPeak
            } else if (options.normalizePeak && adjustedPeak > 0.966f) {
                0.966f / adjustedPeak
            } else 1.0f
            val totalGain = manualGain * normGain
            val gainDb = if (abs(totalGain - 1.0f) > 0.005f) (20.0 * log10(totalGain.toDouble())).toFloat() else 0f

            val fadeInFrames = ((options.fadeInMs.toLong() * effectiveRate) / 1000L).coerceIn(0L, totalFrames / 2L)
            val fadeOutFrames = ((options.fadeOutMs.toLong() * effectiveRate) / 1000L).coerceIn(0L, totalFrames / 2L)

            onProgress?.invoke(0.55f, "Applying DSP & encoding ${options.outputFormat.label}...")

            val countingOut = CountingOutputStream(BufferedOutputStream(outputStream, 131_072))
            when (options.outputFormat) {
                AudioProOutputFormat.WAV_16 -> {
                    val infoChunk = buildWavRiffInfoChunk(tagTitle, tagArtist, tagAlbum)
                    val dataBytes = totalFrames * effectiveChannels * 2L
                    countingOut.write(buildWavHeader44(dataBytes, effectiveRate, effectiveChannels, 16, extraChunkBytes = infoChunk.size.toLong()))
                    streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, countingOut) { f ->
                        onProgress?.invoke(0.55f + f * 0.43f, "Writing WAV 16-bit PCM...")
                    }
                    if (infoChunk.isNotEmpty()) countingOut.write(infoChunk)
                }
                AudioProOutputFormat.WAV_24 -> {
                    val infoChunk = buildWavRiffInfoChunk(tagTitle, tagArtist, tagAlbum)
                    val dataBytes = totalFrames * effectiveChannels * 3L
                    countingOut.write(buildWavHeader44(dataBytes, effectiveRate, effectiveChannels, 24, extraChunkBytes = infoChunk.size.toLong()))
                    streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 24, bigEndian = false, countingOut) { f ->
                        onProgress?.invoke(0.55f + f * 0.43f, "Writing WAV 24-bit Hi-Res PCM...")
                    }
                    if (infoChunk.isNotEmpty()) countingOut.write(infoChunk)
                }
                AudioProOutputFormat.AIFF -> {
                    val dataBytes = totalFrames * effectiveChannels * 2L
                    countingOut.write(buildAiffHeader54(totalFrames, effectiveRate, effectiveChannels, 16))
                    streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = true, countingOut) { f ->
                        onProgress?.invoke(0.55f + f * 0.43f, "Writing AIFF Big-Endian PCM...")
                    }
                    if ((dataBytes and 1L) != 0L) countingOut.write(0)
                }
                AudioProOutputFormat.RAW_PCM -> {
                    streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, countingOut) { f ->
                        onProgress?.invoke(0.55f + f * 0.43f, "Writing Raw PCM ($effectiveRate Hz)...")
                    }
                    // Pad cleanly to 2352-byte CD-DA sector boundary
                    val rem = (countingOut.bytesWritten % 2352L).toInt()
                    if (rem != 0) countingOut.write(ByteArray(2352 - rem))
                }
                AudioProOutputFormat.FLAC -> {
                    FileOutputStream(processedPcmFile).use { fos ->
                        streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, fos) { f ->
                            onProgress?.invoke(0.55f + f * 0.15f, "Preparing PCM for FLAC...")
                        }
                    }
                    encodeS16FileAsFlacInternal(
                        pcmFile = processedPcmFile,
                        totalFrames = totalFrames,
                        sampleRate = effectiveRate,
                        channels = effectiveChannels,
                        title = tagTitle,
                        artist = tagArtist,
                        album = tagAlbum,
                        out = countingOut
                    ) { f ->
                        onProgress?.invoke(0.70f + f * 0.28f, "Compressing FLAC lossless frames...")
                    }
                }
                AudioProOutputFormat.MP3 -> {
                    val mp3Bitrate = effectiveBitrateKbps ?: 192
                    FileOutputStream(processedPcmFile).use { fos ->
                        streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, fos) { f ->
                            onProgress?.invoke(0.55f + f * 0.12f, "Preparing PCM for MP3 encoder...")
                        }
                    }
                    Mp3PureEncoder.encodeS16FileAsMp3(
                        pcmFile = processedPcmFile,
                        totalFrames = totalFrames,
                        sampleRate = effectiveRate,
                        channels = effectiveChannels,
                        bitrateKbps = mp3Bitrate,
                        title = tagTitle,
                        artist = tagArtist,
                        album = tagAlbum,
                        out = countingOut
                    ) { f ->
                        onProgress?.invoke(0.67f + f * 0.31f, "Encoding MP3 ($mp3Bitrate kbps • $effectiveRate Hz)...")
                    }
                }
                AudioProOutputFormat.M4A_AAC -> {
                    val aacBitrate = effectiveBitrateKbps ?: 192
                    val tempM4a = File(workDir, "discforge_aac_${UUID.randomUUID()}.m4a")
                    try {
                        FileOutputStream(processedPcmFile).use { fos ->
                            streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, fos) { f ->
                                onProgress?.invoke(0.55f + f * 0.15f, "Preparing PCM for AAC encoder...")
                            }
                        }
                        encodeS16FileAsM4a(
                            pcmFile = processedPcmFile,
                            totalFrames = totalFrames,
                            sampleRate = effectiveRate,
                            channels = effectiveChannels,
                            bitrateKbps = aacBitrate,
                            destM4aFile = tempM4a
                        ) { f ->
                            onProgress?.invoke(0.70f + f * 0.25f, "Encoding AAC ($aacBitrate kbps • $effectiveRate Hz)...")
                        }
                        FileInputStream(tempM4a).use { ins -> ins.copyTo(countingOut) }
                    } finally {
                        tempM4a.delete()
                    }
                }
                AudioProOutputFormat.OGG, AudioProOutputFormat.OPUS -> {
                    val oggBitrate = effectiveBitrateKbps ?: 160
                    FileOutputStream(processedPcmFile).use { fos ->
                        streamProcessedPcm(decodedPcmFile, totalFrames, effectiveChannels, totalGain, dcL, dcR, fadeInFrames, fadeOutFrames, bitsPerSample = 16, bigEndian = false, fos) { f ->
                            onProgress?.invoke(0.55f + f * 0.15f, "Preparing PCM for ${options.outputFormat.extension.uppercase()} encoder...")
                        }
                    }
                    OggEncoder.encodeS16FileAsOgg(
                        pcmFile = processedPcmFile,
                        totalFrames = totalFrames,
                        sampleRate = effectiveRate,
                        channels = effectiveChannels,
                        bitrateKbps = oggBitrate,
                        title = tagTitle,
                        artist = tagArtist,
                        album = tagAlbum,
                        canTryMediaCodec = context != null,
                        out = countingOut
                    ) { f ->
                        onProgress?.invoke(0.70f + f * 0.28f, "Encoding ${options.outputFormat.extension.uppercase()} ($oggBitrate kbps • $effectiveRate Hz)...")
                    }
                }
            }

            countingOut.flush()
            onProgress?.invoke(1.0f, "Conversion completed")
            val durMs = (totalFrames * 1000L) / effectiveRate.toLong()
            AudioProConversionReport(
                sourceFilename = sourceFilename,
                outputFilename = outputFilename,
                outputFormat = options.outputFormat,
                outputBytes = countingOut.bytesWritten,
                targetSampleRate = effectiveRate,
                channels = effectiveChannels,
                bitrateKbps = effectiveBitrateKbps,
                durationMs = durMs,
                peakNormalizedGainDb = gainDb,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                engineUsed = "Built-in Kotlin / MediaCodec DSP"
            )
        } finally {
            decodedPcmFile.delete()
            processedPcmFile.delete()
        }
    }

    /**
     * Builds an 80-bit IEEE 754 extended float header (54 bytes) for AIFF PCM streams.
     */
    fun buildAiffHeader54(totalFrames: Long, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val sampleBytes = bitsPerSample / 8
        val ssndPayload = totalFrames * channels * sampleBytes
        val paddedPayload = ssndPayload + (ssndPayload and 1L)
        val formSize = 4L + 26L + 16L + paddedPayload // AIFF + COMM(8+18) + SSND(8+8+data)
        val hdr = ByteArray(54)
        "FORM".toByteArray(StandardCharsets.US_ASCII).copyInto(hdr, 0)
        putU32BE(hdr, 4, formSize)
        "AIFF".toByteArray(StandardCharsets.US_ASCII).copyInto(hdr, 8)
        "COMM".toByteArray(StandardCharsets.US_ASCII).copyInto(hdr, 12)
        putU32BE(hdr, 16, 18L)
        putU16BE(hdr, 20, channels)
        putU32BE(hdr, 22, totalFrames)
        putU16BE(hdr, 26, bitsPerSample)
        encodeIeee80Extended(sampleRate.toDouble(), hdr, 28)
        "SSND".toByteArray(StandardCharsets.US_ASCII).copyInto(hdr, 38)
        putU32BE(hdr, 42, ssndPayload + 8L)
        putU32BE(hdr, 46, 0L) // offset
        putU32BE(hdr, 50, 0L) // blockSize
        return hdr
    }

    fun buildWavHeader44(
        pcmDataBytes: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
        extraChunkBytes: Long = 0L
    ): ByteArray {
        val header = ByteArray(44)
        val byteRate = sampleRate.toLong() * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val riffSize = (36L + pcmDataBytes + extraChunkBytes).coerceAtMost(0xFFFFFFFFL)
        val dataSize = pcmDataBytes.coerceAtMost(0xFFFFFFFFL)
        "RIFF".toByteArray(StandardCharsets.US_ASCII).copyInto(header, 0)
        BinaryPrimitives.putU32LE(header, 4, riffSize)
        "WAVEfmt ".toByteArray(StandardCharsets.US_ASCII).copyInto(header, 8)
        BinaryPrimitives.putU32LE(header, 16, 16L)
        BinaryPrimitives.putU16LE(header, 20, 1) // PCM
        BinaryPrimitives.putU16LE(header, 22, channels)
        BinaryPrimitives.putU32LE(header, 24, sampleRate.toLong())
        BinaryPrimitives.putU32LE(header, 28, byteRate)
        BinaryPrimitives.putU16LE(header, 32, blockAlign)
        BinaryPrimitives.putU16LE(header, 34, bitsPerSample)
        "data".toByteArray(StandardCharsets.US_ASCII).copyInto(header, 36)
        BinaryPrimitives.putU32LE(header, 40, dataSize)
        return header
    }

    private fun buildWavRiffInfoChunk(title: String, artist: String, album: String): ByteArray {
        val fields = listOfNotNull(
            title.takeIf { it.isNotBlank() }?.let { "INAM" to it },
            artist.takeIf { it.isNotBlank() }?.let { "IART" to it },
            album.takeIf { it.isNotBlank() }?.let { "IPRD" to it }
        )
        if (fields.isEmpty()) return ByteArray(0)
        val sub = ByteArrayOutputStream()
        sub.write("INFO".toByteArray(StandardCharsets.US_ASCII))
        for ((tag, value) in fields) {
            val raw = (value + "\u0000").toByteArray(StandardCharsets.UTF_8)
            sub.write(tag.toByteArray(StandardCharsets.US_ASCII), 0, 4)
            val lenArr = ByteArray(4)
            BinaryPrimitives.putU32LE(lenArr, 0, raw.size.toLong())
            sub.write(lenArr)
            sub.write(raw)
            if ((raw.size and 1) != 0) sub.write(0)
        }
        val payload = sub.toByteArray()
        val out = ByteArrayOutputStream()
        out.write("LIST".toByteArray(StandardCharsets.US_ASCII))
        val hdrLen = ByteArray(4)
        BinaryPrimitives.putU32LE(hdrLen, 0, payload.size.toLong())
        out.write(hdrLen)
        out.write(payload)
        return out.toByteArray()
    }

    private data class FloatDecodeStats(
        val totalFrames: Long,
        val peakAbs: Float,
        val meanL: Float,
        val meanR: Float
    )

    private suspend fun decodeToFloatPcmFile(
        context: Context?,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        targetSampleRate: Int,
        targetChannels: Int,
        trimStartMs: Long,
        trimEndMs: Long,
        destFloatFile: File,
        onProgress: (Float) -> Unit
    ): FloatDecodeStats {
        FileOutputStream(destFloatFile).use { rawFos ->
            BufferedOutputStream(rawFos, 131_072).use { bos ->
                val writer = FloatChannelResamplingWriter(
                    dstRate = targetSampleRate,
                    dstChannels = targetChannels,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    out = bos
                )

                val decodedPure = tryDecodeWavOrAiffToWriter(streamResolver, source, writer)
                if (!decodedPure) {
                    if (context == null) {
                        throw IOException("Unsupported audio codec in offline JVM test: $filename")
                    }
                    decodeViaMediaCodecToWriter(context, streamResolver, source, filename, writer, onProgress)
                }
                writer.finish()
                bos.flush()
                onProgress(1.0f)
                return FloatDecodeStats(writer.emittedFrames, writer.peakAbs, writer.meanL, writer.meanR)
            }
        }
    }

    /**
     * Real-time streaming PCM decoder at 44.1 kHz Stereo S16LE for instant AudioTrack preview
     * (starts emitting PCM chunks immediately with zero full-file temp buffering).
     */
    suspend fun streamPreviewPcm44kS16LE(
        context: Context?,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        trimStartMs: Long,
        trimEndMs: Long,
        gainLinear: Float,
        onPcmChunk: (pcmBytes: ByteArray, length: Int, totalPlayedMs: Long) -> Boolean
    ) = withContext(Dispatchers.IO) {
        var totalFramesEmitted = 0L
        val sinkStream = object : OutputStream() {
            private val fBuf = ByteArray(4)
            private var fPos = 0
            private val pcmChunk = ByteArray(8192)
            private var pcmPos = 0
            private var stopped = false

            override fun write(b: Int) {
                if (stopped) return
                fBuf[fPos++] = b.toByte()
                if (fPos == 4) {
                    val bits = (fBuf[0].toInt() and 0xFF) or
                        ((fBuf[1].toInt() and 0xFF) shl 8) or
                        ((fBuf[2].toInt() and 0xFF) shl 16) or
                        ((fBuf[3].toInt() and 0xFF) shl 24)
                    val s = (java.lang.Float.intBitsToFloat(bits) * gainLinear).coerceIn(-1f, 1f)
                    val s16 = (s * 32767.0f).roundToInt().coerceIn(-32768, 32767)
                    pcmChunk[pcmPos++] = (s16 and 0xFF).toByte()
                    pcmChunk[pcmPos++] = ((s16 ushr 8) and 0xFF).toByte()
                    fPos = 0
                    if (pcmPos >= pcmChunk.size) flushPcm()
                }
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                if (stopped) return
                var i = off
                val end = off + len
                while (i < end && !stopped) {
                    if (fPos == 0 && i + 4 <= end) {
                        val bits = (b[i].toInt() and 0xFF) or
                            ((b[i + 1].toInt() and 0xFF) shl 8) or
                            ((b[i + 2].toInt() and 0xFF) shl 16) or
                            ((b[i + 3].toInt() and 0xFF) shl 24)
                        val s = (java.lang.Float.intBitsToFloat(bits) * gainLinear).coerceIn(-1f, 1f)
                        val s16 = (s * 32767.0f).roundToInt().coerceIn(-32768, 32767)
                        pcmChunk[pcmPos++] = (s16 and 0xFF).toByte()
                        pcmChunk[pcmPos++] = ((s16 ushr 8) and 0xFF).toByte()
                        if (pcmPos >= pcmChunk.size) flushPcm()
                        i += 4
                    } else {
                        write(b[i].toInt())
                        i++
                    }
                }
            }

            private fun flushPcm() {
                if (pcmPos <= 0 || stopped) return
                totalFramesEmitted += (pcmPos / 4L)
                val ms = trimStartMs + (totalFramesEmitted * 1000L) / 44_100L
                val keepGoing = onPcmChunk(pcmChunk, pcmPos, ms)
                pcmPos = 0
                if (!keepGoing) stopped = true
            }

            override fun flush() {
                flushPcm()
            }
        }

        val writer = FloatChannelResamplingWriter(
            dstRate = 44_100,
            dstChannels = 2,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            out = sinkStream
        )
        val pure = tryDecodeWavOrAiffToWriter(streamResolver, source, writer)
        if (!pure && context != null) {
            val mediaCodecOk = runCatching {
                decodeViaMediaCodecToWriter(context, streamResolver, source, filename, writer) {}
                true
            }.getOrDefault(false)
            if (!mediaCodecOk && FfmpegNativeEngine.inspectNativeEnvironment(context).isAvailable) {
                val gainDb = if (gainLinear > 0.0001f) (20.0 * log10(gainLinear.toDouble())).toFloat() else 0f
                FfmpegNativeEngine.streamDecodedPreviewPcm44k(
                    context = context,
                    streamResolver = streamResolver,
                    source = source,
                    filename = filename,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    gainDb = gainDb,
                    onPcmChunk = onPcmChunk
                )
                return@withContext
            }
        }
        writer.finish()
        sinkStream.flush()
    }

    private suspend fun tryDecodeWavOrAiffToWriter(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        writer: FloatChannelResamplingWriter
    ): Boolean {
        val head = streamResolver.openStream(source).use { ins -> readExactOrNull(ins, 12) } ?: return false
        val magic = String(head, 0, 4, StandardCharsets.US_ASCII)
        val type = String(head, 8, 4, StandardCharsets.US_ASCII)
        if (magic == "RIFF" && type == "WAVE") {
            return decodeRiffWave(streamResolver, source, writer)
        }
        if (magic == "FORM" && (type == "AIFF" || type == "AIFC")) {
            return decodeFormAiff(streamResolver, source, type == "AIFC", writer)
        }
        return false
    }

    private suspend fun decodeRiffWave(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        writer: FloatChannelResamplingWriter
    ): Boolean {
        streamResolver.openStream(source).use { ins ->
            val hdr = readExactOrNull(ins, 12) ?: return false
            if (String(hdr, 0, 4, StandardCharsets.US_ASCII) != "RIFF") return false
            var audioFormat = 0
            var channels = 0
            var sampleRate = 0
            var bits = 0
            var fmtFound = false
            while (true) {
                currentCoroutineContext().ensureActive()
                val cHdr = readExactOrNull(ins, 8) ?: return false
                val id = String(cHdr, 0, 4, StandardCharsets.US_ASCII)
                val size = BinaryPrimitives.getU32LE(cHdr, 4)
                when (id) {
                    "fmt " -> {
                        val fmt = readExactOrNull(ins, size.toInt().coerceIn(16, 4096)) ?: return false
                        audioFormat = BinaryPrimitives.getU16LE(fmt, 0)
                        channels = BinaryPrimitives.getU16LE(fmt, 2)
                        sampleRate = BinaryPrimitives.getU32LE(fmt, 4).toInt()
                        bits = BinaryPrimitives.getU16LE(fmt, 14)
                        if (audioFormat == 0xFFFE && fmt.size >= 26) {
                            audioFormat = BinaryPrimitives.getU16LE(fmt, 24)
                        }
                        if ((size and 1L) != 0L) skipExact(ins, 1L)
                        fmtFound = true
                    }
                    "data" -> {
                        if (!fmtFound) return false
                        val isPcm = audioFormat == 1 && bits in setOf(8, 16, 24, 32)
                        val isFloat = audioFormat == 3 && bits == 32
                        if ((!isPcm && !isFloat) || channels <= 0 || sampleRate <= 0) return false
                        writer.configureSource(sampleRate, channels)
                        pumpPcmStreamToWriter(ins, sampleRate, channels, bits, isBigEndian = false, isFloat = isFloat, lengthBytes = size, writer = writer)
                        return true
                    }
                    else -> skipExact(ins, size + (size and 1L))
                }
            }
        }
    }

    private suspend fun decodeFormAiff(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        isAifc: Boolean,
        writer: FloatChannelResamplingWriter
    ): Boolean {
        streamResolver.openStream(source).use { ins ->
            val hdr = readExactOrNull(ins, 12) ?: return false
            if (String(hdr, 0, 4, StandardCharsets.US_ASCII) != "FORM") return false
            var channels = 0
            var sampleRate = 0
            var bits = 0
            var bigEndian = true
            var isFloat = false
            var commFound = false
            while (true) {
                currentCoroutineContext().ensureActive()
                val cHdr = readExactOrNull(ins, 8) ?: return false
                val id = String(cHdr, 0, 4, StandardCharsets.US_ASCII)
                val size = getU32BE(cHdr, 4)
                when (id) {
                    "COMM" -> {
                        val comm = readExactOrNull(ins, size.toInt().coerceIn(18, 4096)) ?: return false
                        channels = getU16BE(comm, 0)
                        bits = getU16BE(comm, 6)
                        sampleRate = decodeIeee80Extended(comm, 8).roundToInt()
                        if (isAifc && comm.size >= 22) {
                            val comp = String(comm, 18, 4, StandardCharsets.US_ASCII)
                            when (comp) {
                                "NONE" -> { bigEndian = true; isFloat = false }
                                "sowt" -> { bigEndian = false; isFloat = false }
                                "fl32", "FL32" -> { bigEndian = true; isFloat = true }
                                else -> return false
                            }
                        }
                        if ((size and 1L) != 0L) skipExact(ins, 1L)
                        commFound = true
                    }
                    "SSND" -> {
                        if (!commFound || channels <= 0 || sampleRate <= 0 || bits !in setOf(8, 16, 24, 32)) return false
                        val ssnd = readExactOrNull(ins, 8) ?: return false
                        val offset = getU32BE(ssnd, 0)
                        if (offset > 0L) skipExact(ins, offset)
                        val payload = (size - 8L - offset).coerceAtLeast(0L)
                        writer.configureSource(sampleRate, channels)
                        pumpPcmStreamToWriter(ins, sampleRate, channels, bits, isBigEndian = bigEndian, isFloat = isFloat, lengthBytes = payload, writer = writer)
                        return true
                    }
                    else -> skipExact(ins, size + (size and 1L))
                }
            }
        }
    }

    private suspend fun pumpPcmStreamToWriter(
        ins: InputStream,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
        isBigEndian: Boolean,
        isFloat: Boolean,
        lengthBytes: Long,
        writer: FloatChannelResamplingWriter
    ) {
        val bps = bitsPerSample / 8
        val frameSize = bps * channels
        if (frameSize <= 0) return
        val buf = ByteArray(frameSize * 2048)
        var rem = lengthBytes
        while (rem > 0L) {
            currentCoroutineContext().ensureActive()
            val maxBytes = minOf(buf.size.toLong(), rem).toInt()
            val n = readUpToFrameMultiple(ins, buf, maxBytes, frameSize)
            if (n < frameSize) break
            rem -= n
            val frames = n / frameSize
            for (f in 0 until frames) {
                val base = f * frameSize
                val l = readSampleFloat(buf, base, bitsPerSample, isBigEndian, isFloat)
                val r = if (channels > 1) readSampleFloat(buf, base + bps, bitsPerSample, isBigEndian, isFloat) else l
                writer.pushInputFrame(l, r)
            }
        }
    }

    private suspend fun decodeViaMediaCodecToWriter(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        writer: FloatChannelResamplingWriter,
        onProgress: (Float) -> Unit
    ) {
        var tempFile: File? = null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when (source) {
                is FileContentSource.SafUri -> extractor.setDataSource(context, source.uri, null)
                is FileContentSource.LocalFile -> extractor.setDataSource(source.path)
                else -> {
                    val ext = filename.substringAfterLast('.', "tmp")
                    val temp = File(context.cacheDir, "pro_dec_${UUID.randomUUID()}.$ext")
                    tempFile = temp
                    streamResolver.openStream(source).use { ins ->
                        FileOutputStream(temp).use { fos -> ins.copyTo(fos) }
                    }
                    extractor.setDataSource(temp.absolutePath)
                }
            }
            var trackIdx = -1
            var trackFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIdx = i
                    trackFmt = fmt
                    break
                }
            }
            if (trackIdx < 0 || trackFmt == null) throw IOException("No audio track in '$filename'")
            extractor.selectTrack(trackIdx)
            val mime = trackFmt.getString(MediaFormat.KEY_MIME) ?: throw IOException("Missing MIME")
            val durationUs = if (trackFmt.containsKey(MediaFormat.KEY_DURATION)) trackFmt.getLong(MediaFormat.KEY_DURATION) else 0L

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFmt, null, null, 0)
            codec.start()

            var sampleRate = if (trackFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) trackFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            var channels = if (trackFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) trackFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            var isFloatPcm = false
            writer.configureSource(sampleRate, channels)

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastEmit = 0L

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val st = extractor.sampleTime
                                codec.queueInputBuffer(inIdx, 0, size, st, 0)
                                extractor.advance()
                                val now = System.currentTimeMillis()
                                if (durationUs > 0L && now - lastEmit > 120L) {
                                    lastEmit = now
                                    onProgress((st.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        sampleRate = if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else sampleRate
                        channels = if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else channels
                        val pcmEnc = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                            outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else AudioFormat.ENCODING_PCM_16BIT
                        isFloatPcm = pcmEnc == AudioFormat.ENCODING_PCM_FLOAT
                        writer.configureSource(sampleRate, channels)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val le = outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val ch = channels.coerceAtLeast(1)
                            if (isFloatPcm) {
                                val floats = le.asFloatBuffer()
                                val count = floats.remaining() / ch
                                for (f in 0 until count) {
                                    val l = floats.get(f * ch).coerceIn(-1f, 1f)
                                    val r = if (ch > 1) floats.get(f * ch + 1).coerceIn(-1f, 1f) else l
                                    writer.pushInputFrame(l, r)
                                }
                            } else {
                                val shorts = le.asShortBuffer()
                                val count = shorts.remaining() / ch
                                for (f in 0 until count) {
                                    val l = shorts.get(f * ch) / 32768.0f
                                    val r = if (ch > 1) shorts.get(f * ch + 1) / 32768.0f else l
                                    writer.pushInputFrame(l, r)
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
            tempFile?.delete()
        }
    }

    private suspend fun streamProcessedPcm(
        floatFile: File,
        totalFrames: Long,
        channels: Int,
        gain: Float,
        dcOffsetL: Float,
        dcOffsetR: Float,
        fadeInFrames: Long,
        fadeOutFrames: Long,
        bitsPerSample: Int,
        bigEndian: Boolean,
        out: OutputStream,
        onProgress: (Float) -> Unit
    ) {
        val sampleFloats = 4096 * channels
        val inBuf = ByteArray(sampleFloats * 4)
        val bytesOutPerFrame = channels * (bitsPerSample / 8)
        val outBuf = ByteArray(4096 * bytesOutPerFrame)

        FileInputStream(floatFile).use { fis ->
            val bbIn = ByteBuffer.wrap(inBuf).order(ByteOrder.LITTLE_ENDIAN)
            var frameIdx = 0L
            var lastEmit = 0L

            while (frameIdx < totalFrames) {
                currentCoroutineContext().ensureActive()
                val framesWant = minOf(4096L, totalFrames - frameIdx).toInt()
                val bytesWant = framesWant * channels * 4
                var got = 0
                while (got < bytesWant) {
                    val n = fis.read(inBuf, got, bytesWant - got)
                    if (n <= 0) break
                    got += n
                }
                val gotFrames = got / (channels * 4)
                if (gotFrames <= 0) break

                bbIn.position(0)
                var outPos = 0
                for (f in 0 until gotFrames) {
                    val curFrame = frameIdx + f
                    var fadeMult = 1.0f
                    if (fadeInFrames > 0L && curFrame < fadeInFrames) {
                        fadeMult *= (curFrame.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f)
                    }
                    if (fadeOutFrames > 0L && curFrame >= totalFrames - fadeOutFrames) {
                        val rem = (totalFrames - curFrame).coerceAtLeast(0L)
                        fadeMult *= (rem.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f)
                    }
                    val effGain = gain * fadeMult
                    for (c in 0 until channels) {
                        val dc = if (c == 0) dcOffsetL else dcOffsetR
                        val s = ((bbIn.getFloat((f * channels + c) * 4) - dc) * effGain).coerceIn(-1f, 1f)
                        when (bitsPerSample) {
                            16 -> {
                                val v = (s * 32767.0f).roundToInt().coerceIn(-32768, 32767)
                                if (bigEndian) {
                                    outBuf[outPos++] = ((v ushr 8) and 0xFF).toByte()
                                    outBuf[outPos++] = (v and 0xFF).toByte()
                                } else {
                                    outBuf[outPos++] = (v and 0xFF).toByte()
                                    outBuf[outPos++] = ((v ushr 8) and 0xFF).toByte()
                                }
                            }
                            24 -> {
                                val v = (s * 8388607.0f).roundToInt().coerceIn(-8388608, 8388607)
                                outBuf[outPos++] = (v and 0xFF).toByte()
                                outBuf[outPos++] = ((v ushr 8) and 0xFF).toByte()
                                outBuf[outPos++] = ((v ushr 16) and 0xFF).toByte()
                            }
                        }
                    }
                }
                out.write(outBuf, 0, outPos)
                frameIdx += gotFrames
                val now = System.currentTimeMillis()
                if (frameIdx >= totalFrames || now - lastEmit > 100L) {
                    lastEmit = now
                    onProgress((frameIdx.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                    yield()
                }
            }
        }
    }

    internal suspend fun encodeS16FileAsFlacInternal(
        pcmFile: File,
        totalFrames: Long,
        sampleRate: Int,
        channels: Int,
        title: String,
        artist: String = "",
        album: String = "",
        out: OutputStream,
        onProgress: (Float) -> Unit
    ) {
        val sampleRateCode = when (sampleRate) {
            88_200 -> 1
            176_400 -> 2
            192_000 -> 3
            8_000 -> 4
            16_000 -> 5
            22_050 -> 6
            24_000 -> 7
            32_000 -> 8
            44_100 -> 9
            48_000 -> 10
            96_000 -> 11
            else -> 0 // Read from STREAMINFO
        }

        // Compute MD5 of interleaved PCM stream
        val md5 = MessageDigest.getInstance("MD5")
        val md5Buf = ByteArray(64 * 1024)
        FileInputStream(pcmFile).use { fis ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = fis.read(md5Buf)
                if (n <= 0) break
                md5.update(md5Buf, 0, n)
            }
        }
        val md5Digest = md5.digest()

        // Stream signature + STREAMINFO
        out.write(byteArrayOf(0x66, 0x4C, 0x61, 0x43)) // "fLaC"
        val vorbisComment = buildVorbisComment(title, artist, album)
        val hasComment = vorbisComment.isNotEmpty()
        out.write(if (hasComment) 0x00 else 0x80) // METADATA_BLOCK_STREAMINFO
        out.write(0x00)
        out.write(0x00)
        out.write(34)

        val blockSize = 4096
        val streamInfo = ByteArray(34)
        streamInfo[0] = ((blockSize ushr 8) and 0xFF).toByte()
        streamInfo[1] = (blockSize and 0xFF).toByte()
        streamInfo[2] = streamInfo[0]
        streamInfo[3] = streamInfo[1]
        // Min/Max frame size unknown (0)
        val chBits = (channels - 1) and 0x07
        val bpsBits = 15 // 16 - 1
        streamInfo[10] = ((sampleRate ushr 12) and 0xFF).toByte()
        streamInfo[11] = ((sampleRate ushr 4) and 0xFF).toByte()
        streamInfo[12] = (((sampleRate and 0x0F) shl 4) or (chBits shl 1) or ((bpsBits ushr 4) and 0x01)).toByte()
        streamInfo[13] = (((bpsBits and 0x0F) shl 4) or ((totalFrames ushr 32) and 0x0FL).toInt()).toByte()
        streamInfo[14] = ((totalFrames ushr 24) and 0xFFL).toByte()
        streamInfo[15] = ((totalFrames ushr 16) and 0xFFL).toByte()
        streamInfo[16] = ((totalFrames ushr 8) and 0xFFL).toByte()
        streamInfo[17] = (totalFrames and 0xFFL).toByte()
        System.arraycopy(md5Digest, 0, streamInfo, 18, 16)
        out.write(streamInfo)

        if (hasComment) {
            out.write(0x84) // Last block + VORBIS_COMMENT
            val len = vorbisComment.size
            out.write((len ushr 16) and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(vorbisComment)
        }

        val bytesPerFrame = channels * 2
        val pcmChunk = ByteArray(blockSize * bytesPerFrame)
        val frameOut = ByteArrayOutputStream(pcmChunk.size + 128)
        var framesDone = 0L
        var frameIndex = 0L
        var lastEmit = 0L

        FileInputStream(pcmFile).use { fis ->
            while (framesDone < totalFrames) {
                currentCoroutineContext().ensureActive()
                var got = 0
                while (got < pcmChunk.size) {
                    val n = fis.read(pcmChunk, got, pcmChunk.size - got)
                    if (n <= 0) break
                    got += n
                }
                val sampleCount = got / bytesPerFrame
                if (sampleCount <= 0) break
                encodeFlacFrame(
                    pcmLe = pcmChunk,
                    sampleCount = sampleCount,
                    sampleRateCode = sampleRateCode,
                    channels = channels,
                    frameIdx = frameIndex++,
                    bufOut = frameOut
                )
                out.write(frameOut.toByteArray())
                framesDone += sampleCount
                val now = System.currentTimeMillis()
                if (framesDone >= totalFrames || now - lastEmit > 100L) {
                    lastEmit = now
                    onProgress((framesDone.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                    yield()
                }
            }
        }
    }

    private fun encodeFlacFrame(
        pcmLe: ByteArray,
        sampleCount: Int,
        sampleRateCode: Int,
        channels: Int,
        frameIdx: Long,
        bufOut: ByteArrayOutputStream
    ) {
        bufOut.reset()
        bufOut.write(0xFF)
        bufOut.write(0xF8)
        val blockCode = when (sampleCount) {
            4096 -> 0xC
            2048 -> 0xB
            1024 -> 0xA
            512 -> 0x9
            256 -> 0x8
            else -> 0x7
        }
        bufOut.write((blockCode shl 4) or (sampleRateCode and 0x0F))
        val chAssign = if (channels == 1) 0 else 1
        bufOut.write((chAssign shl 4) or (4 shl 1))
        writeFlacUtf8Number(bufOut, frameIdx)
        if (blockCode == 0x7) {
            val v = sampleCount - 1
            bufOut.write((v ushr 8) and 0xFF)
            bufOut.write(v and 0xFF)
        }
        val hdrBytes = bufOut.toByteArray()
        var crc8 = 0
        for (b in hdrBytes) crc8 = FLAC_CRC8_TABLE[(crc8 xor (b.toInt() and 0xFF)) and 0xFF]
        bufOut.write(crc8)

        val frameStride = channels * 2
        for (ch in 0 until channels) {
            val firstLo = pcmLe[ch * 2].toInt() and 0xFF
            val firstHi = pcmLe[ch * 2 + 1].toInt() and 0xFF
            var constant = true
            for (s in 1 until sampleCount) {
                val base = s * frameStride + ch * 2
                if ((pcmLe[base].toInt() and 0xFF) != firstLo || (pcmLe[base + 1].toInt() and 0xFF) != firstHi) {
                    constant = false
                    break
                }
            }
            if (constant) {
                bufOut.write(0x00)
                bufOut.write(firstHi)
                bufOut.write(firstLo)
            } else {
                bufOut.write(0x02)
                for (s in 0 until sampleCount) {
                    val base = s * frameStride + ch * 2
                    bufOut.write(pcmLe[base + 1].toInt() and 0xFF)
                    bufOut.write(pcmLe[base].toInt() and 0xFF)
                }
            }
        }
        val full = bufOut.toByteArray()
        var crc16 = 0
        for (b in full) crc16 = ((crc16 shl 8) xor FLAC_CRC16_TABLE[((crc16 ushr 8) xor (b.toInt() and 0xFF)) and 0xFF]) and 0xFFFF
        bufOut.write((crc16 ushr 8) and 0xFF)
        bufOut.write(crc16 and 0xFF)
    }

    private suspend fun encodeS16FileAsM4a(
        pcmFile: File,
        totalFrames: Long,
        sampleRate: Int,
        channels: Int,
        bitrateKbps: Int,
        destM4aFile: File,
        onProgress: (Float) -> Unit
    ) {
        val safeRate = if (sampleRate > 48_000) 48_000 else sampleRate // Android AAC encoder max standard 48 kHz
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, safeRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = MediaMuxer(destM4aFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            var muxTrackIdx = -1
            var muxStarted = false
            val info = MediaCodec.BufferInfo()
            val bytesPerFrame = channels * 2
            val readBuf = ByteArray(4096 * bytesPerFrame)
            var framesFed = 0L
            var inputDone = false
            var outputDone = false
            var lastEmit = 0L

            FileInputStream(pcmFile).use { fis ->
                while (!outputDone) {
                    currentCoroutineContext().ensureActive()
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val want = minOf(readBuf.size, inBuf.remaining())
                                val alignedWant = want - (want % bytesPerFrame)
                                val n = if (alignedWant > 0) fis.read(readBuf, 0, alignedWant) else -1
                                if (n <= 0) {
                                    val ptsUs = (framesFed * 1_000_000L) / safeRate.toLong()
                                    codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    inBuf.put(readBuf, 0, n)
                                    val ptsUs = (framesFed * 1_000_000L) / safeRate.toLong()
                                    codec.queueInputBuffer(inIdx, 0, n, ptsUs, 0)
                                    framesFed += (n / bytesPerFrame)
                                    val now = System.currentTimeMillis()
                                    if (totalFrames > 0L && now - lastEmit > 120L) {
                                        lastEmit = now
                                        onProgress((framesFed.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            muxTrackIdx = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxStarted = true
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxStarted) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                muxer.writeSampleData(muxTrackIdx, outBuf, info)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }
            if (muxStarted) {
                try { muxer.stop() } catch (_: Exception) {}
            }
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun probeWavOrAiff(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String
    ): AudioProSourceMetadata? {
        return runCatching {
            streamResolver.openStream(source).use { ins ->
                val hdr = readExactOrNull(ins, 12) ?: return@use null
                val magic = String(hdr, 0, 4, StandardCharsets.US_ASCII)
                val type = String(hdr, 8, 4, StandardCharsets.US_ASCII)
                if (magic == "RIFF" && type == "WAVE") {
                    var channels = 2
                    var rate = 44_100
                    var bits = 16
                    var fmtFound = false
                    var audioFmt = 1
                    while (true) {
                        val cHdr = readExactOrNull(ins, 8) ?: break
                        val id = String(cHdr, 0, 4, StandardCharsets.US_ASCII)
                        val size = BinaryPrimitives.getU32LE(cHdr, 4)
                        if (id == "fmt ") {
                            val fmt = readExactOrNull(ins, size.toInt().coerceIn(16, 4096)) ?: break
                            audioFmt = BinaryPrimitives.getU16LE(fmt, 0)
                            channels = BinaryPrimitives.getU16LE(fmt, 2)
                            rate = BinaryPrimitives.getU32LE(fmt, 4).toInt()
                            bits = BinaryPrimitives.getU16LE(fmt, 14)
                            if ((size and 1L) != 0L) skipExact(ins, 1L)
                            fmtFound = true
                        } else if (id == "data" && fmtFound && (audioFmt == 1 || audioFmt == 3) && rate > 0 && channels > 0) {
                            val frameBytes = (bits / 8).coerceAtLeast(1) * channels
                            val totalFrames = size / frameBytes
                            val durMs = (totalFrames * 1000L) / rate.toLong()
                            val peaks = sampleWaveformFromPcmStream(ins, size, frameBytes, bits, bigEndian = false, isFloat = audioFmt == 3)
                            return@use AudioProSourceMetadata(
                                filename = filename,
                                uriString = (source as? FileContentSource.SafUri)?.uriString ?: "",
                                codecLabel = if (audioFmt == 3) "WAV Float" else "WAV PCM",
                                sampleRate = rate,
                                channels = channels,
                                bitsPerSample = bits,
                                durationMs = durMs,
                                fileSizeBytes = source.sizeBytes,
                                waveformPeaks = peaks
                            )
                        } else {
                            skipExact(ins, size + (size and 1L))
                        }
                    }
                    null
                } else if (magic == "FORM" && (type == "AIFF" || type == "AIFC")) {
                    var channels = 2
                    var rate = 44_100
                    var bits = 16
                    var commFound = false
                    while (true) {
                        val cHdr = readExactOrNull(ins, 8) ?: break
                        val id = String(cHdr, 0, 4, StandardCharsets.US_ASCII)
                        val size = getU32BE(cHdr, 4)
                        if (id == "COMM") {
                            val comm = readExactOrNull(ins, size.toInt().coerceIn(18, 4096)) ?: break
                            channels = getU16BE(comm, 0)
                            bits = getU16BE(comm, 6)
                            rate = decodeIeee80Extended(comm, 8).roundToInt()
                            if ((size and 1L) != 0L) skipExact(ins, 1L)
                            commFound = true
                        } else if (id == "SSND" && commFound && rate > 0 && channels > 0) {
                            val ssnd = readExactOrNull(ins, 8) ?: break
                            val off = getU32BE(ssnd, 0)
                            if (off > 0L) skipExact(ins, off)
                            val dataLen = (size - 8L - off).coerceAtLeast(0L)
                            val frameBytes = (bits / 8).coerceAtLeast(1) * channels
                            val totalFrames = dataLen / frameBytes
                            val durMs = (totalFrames * 1000L) / rate.toLong()
                            val peaks = sampleWaveformFromPcmStream(ins, dataLen, frameBytes, bits, bigEndian = true, isFloat = false)
                            return@use AudioProSourceMetadata(
                                filename = filename,
                                uriString = (source as? FileContentSource.SafUri)?.uriString ?: "",
                                codecLabel = "AIFF PCM",
                                sampleRate = rate,
                                channels = channels,
                                bitsPerSample = bits,
                                durationMs = durMs,
                                fileSizeBytes = source.sizeBytes,
                                waveformPeaks = peaks
                            )
                        } else {
                            skipExact(ins, size + (size and 1L))
                        }
                    }
                    null
                } else null
            }
        }.getOrNull()
    }

    private fun sampleWaveformFromPcmStream(
        ins: InputStream,
        dataLen: Long,
        frameBytes: Int,
        bitsPerSample: Int,
        bigEndian: Boolean,
        isFloat: Boolean
    ): List<Float> {
        if (dataLen <= 0L || frameBytes <= 0) return List(WAVEFORM_BARS) { 0.25f }
        val maxRead = minOf(dataLen, 4_000_000L)
        val strideBytes = (maxRead / WAVEFORM_BARS).coerceAtLeast(frameBytes.toLong())
        val window = ByteArray(minOf(strideBytes.toInt(), 4096).coerceAtLeast(frameBytes))
        val peaks = mutableListOf<Float>()
        var remaining = maxRead
        while (peaks.size < WAVEFORM_BARS && remaining >= frameBytes) {
            val want = minOf(window.size.toLong(), remaining).toInt()
            var got = 0
            while (got < want) {
                val n = ins.read(window, got, want - got)
                if (n <= 0) break
                got += n
            }
            if (got < frameBytes) break
            remaining -= got
            var maxPeak = 0.05f
            val frames = got / frameBytes
            val step = (frames / 16).coerceAtLeast(1)
            for (f in 0 until frames step step) {
                val s = abs(readSampleFloat(window, f * frameBytes, bitsPerSample, bigEndian, isFloat))
                if (s > maxPeak) maxPeak = s
            }
            peaks.add(maxPeak.coerceIn(0.08f, 1.0f))
            val skipRest = strideBytes - got
            if (skipRest > 0L && remaining > skipRest) {
                skipExact(ins, skipRest)
                remaining -= skipRest
            }
        }
        while (peaks.size < WAVEFORM_BARS) peaks.add(peaks.lastOrNull() ?: 0.25f)
        return peaks
    }

    private fun sampleEnvelopeFromExtractor(extractor: MediaExtractor, durationUs: Long): List<Float> {
        if (durationUs <= 0L) return List(WAVEFORM_BARS) { 0.35f }
        return runCatching {
            val trackIdx = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return@runCatching List(WAVEFORM_BARS) { 0.35f }
            extractor.selectTrack(trackIdx)
            val peaks = mutableListOf<Float>()
            val stepUs = (durationUs / WAVEFORM_BARS).coerceAtLeast(10_000L)
            var maxSize = 1
            val rawSizes = mutableListOf<Int>()
            for (i in 0 until WAVEFORM_BARS) {
                extractor.seekTo(i * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val sz = extractor.sampleSize.toInt().coerceAtLeast(1)
                rawSizes.add(sz)
                if (sz > maxSize) maxSize = sz
            }
            rawSizes.mapTo(peaks) { ((it.toFloat() / maxSize.toFloat()) * 0.85f + 0.15f).coerceIn(0.15f, 1.0f) }
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            peaks
        }.getOrElse { List(WAVEFORM_BARS) { 0.35f } }
    }

    private class FloatChannelResamplingWriter(
        private val dstRate: Int,
        private val dstChannels: Int,
        trimStartMs: Long,
        trimEndMs: Long,
        private val out: OutputStream
    ) {
        private var srcRate = dstRate
        private var step = 1.0
        private var srcPos = 0.0
        private var havePrev = false
        private var prevL = 0f
        private var prevR = 0f
        private var inputFrames = 0L

        private val trimStartFrame = (trimStartMs.coerceAtLeast(0L) * dstRate) / 1000L
        private val trimEndFrame = if (trimEndMs > trimStartMs && trimEndMs > 0L) (trimEndMs * dstRate) / 1000L else Long.MAX_VALUE
        private var generatedFramesBeforeTrim = 0L

        var emittedFrames: Long = 0L
            private set
        var peakAbs: Float = 0f
            private set
        private var sumL: Double = 0.0
        private var sumR: Double = 0.0
        val meanL: Float
            get() = if (emittedFrames > 0L) (sumL / emittedFrames.toDouble()).toFloat() else 0f
        val meanR: Float
            get() = if (emittedFrames > 0L) (sumR / emittedFrames.toDouble()).toFloat() else 0f

        private val chunkBuf = ByteArray(8192)
        private val bb = ByteBuffer.wrap(chunkBuf).order(ByteOrder.LITTLE_ENDIAN)
        private var chunkPos = 0

        fun configureSource(newSrcRate: Int, @Suppress("UNUSED_PARAMETER") newChannels: Int) {
            if (newSrcRate > 0 && newSrcRate != srcRate) {
                srcRate = newSrcRate
                step = newSrcRate.toDouble() / dstRate.toDouble()
            }
        }

        fun pushInputFrame(l: Float, r: Float) {
            if (generatedFramesBeforeTrim >= trimEndFrame) return
            if (!havePrev) {
                prevL = l
                prevR = r
                havePrev = true
                emitResampled(l, r)
                srcPos += step
                inputFrames = 1L
                return
            }
            if (srcRate == dstRate) {
                emitResampled(l, r)
                prevL = l
                prevR = r
                inputFrames++
                return
            }
            val curIdx = inputFrames.toDouble()
            while (srcPos <= curIdx) {
                val frac = (srcPos - (curIdx - 1.0)).coerceIn(0.0, 1.0).toFloat()
                val outL = prevL + (l - prevL) * frac
                val outR = prevR + (r - prevR) * frac
                emitResampled(outL, outR)
                srcPos += step
            }
            prevL = l
            prevR = r
            inputFrames++
        }

        private fun emitResampled(l: Float, r: Float) {
            val frameIdx = generatedFramesBeforeTrim++
            if (frameIdx < trimStartFrame || frameIdx >= trimEndFrame) return
            if (dstChannels == 1) {
                val mono = ((l + r) * 0.5f).coerceIn(-1f, 1f)
                val absV = abs(mono)
                if (absV > peakAbs) peakAbs = absV
                sumL += mono.toDouble()
                sumR += mono.toDouble()
                writeFloatLE(mono)
            } else {
                val cl = l.coerceIn(-1f, 1f)
                val cr = r.coerceIn(-1f, 1f)
                val absMax = maxOf(abs(cl), abs(cr))
                if (absMax > peakAbs) peakAbs = absMax
                sumL += cl.toDouble()
                sumR += cr.toDouble()
                writeFloatLE(cl)
                writeFloatLE(cr)
            }
            emittedFrames++
        }

        private fun writeFloatLE(v: Float) {
            if (chunkPos + 4 > chunkBuf.size) flushChunk()
            bb.putFloat(chunkPos, v)
            chunkPos += 4
        }

        fun finish() {
            flushChunk()
        }

        private fun flushChunk() {
            if (chunkPos > 0) {
                out.write(chunkBuf, 0, chunkPos)
                chunkPos = 0
            }
        }
    }

    private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            delegate.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            bytesWritten += len
        }

        override fun flush() {
            delegate.flush()
        }
    }

    private fun buildVorbisComment(title: String, artist: String = "", album: String = ""): ByteArray {
        val baos = ByteArrayOutputStream()
        fun writeU32LE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
            baos.write((v ushr 16) and 0xFF)
            baos.write((v ushr 24) and 0xFF)
        }
        val vendor = "DiscForge Audio Converter Pro".toByteArray(StandardCharsets.UTF_8)
        writeU32LE(vendor.size)
        baos.write(vendor)
        val comments = buildList {
            if (title.isNotBlank()) add("TITLE=$title")
            if (artist.isNotBlank()) add("ARTIST=$artist")
            if (album.isNotBlank()) add("ALBUM=$album")
        }
        writeU32LE(comments.size)
        comments.forEach { c ->
            val cb = c.toByteArray(StandardCharsets.UTF_8)
            writeU32LE(cb.size)
            baos.write(cb)
        }
        return baos.toByteArray()
    }

    private fun writeFlacUtf8Number(out: ByteArrayOutputStream, value: Long) {
        when {
            value < 0x80L -> out.write(value.toInt())
            value < 0x800L -> {
                out.write((0xC0 or (value ushr 6).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
            value < 0x10000L -> {
                out.write((0xE0 or (value ushr 12).toInt()))
                out.write((0x80 or ((value ushr 6) and 0x3FL).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
            else -> {
                out.write((0xF0 or (value ushr 18).toInt()))
                out.write((0x80 or ((value ushr 12) and 0x3FL).toInt()))
                out.write((0x80 or ((value ushr 6) and 0x3FL).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
        }
    }

    private fun readSampleFloat(buf: ByteArray, offset: Int, bits: Int, bigEndian: Boolean, isFloat: Boolean): Float {
        if (isFloat && bits == 32) {
            val rawBits = if (bigEndian) getU32BE(buf, offset).toInt() else BinaryPrimitives.getU32LE(buf, offset).toInt()
            return java.lang.Float.intBitsToFloat(rawBits).coerceIn(-1f, 1f)
        }
        return when (bits) {
            8 -> ((buf[offset].toInt() and 0xFF) - 128) / 128.0f
            16 -> {
                val v = if (bigEndian) ((buf[offset].toInt() shl 8) or (buf[offset + 1].toInt() and 0xFF)).toShort().toInt()
                else ((buf[offset + 1].toInt() shl 8) or (buf[offset].toInt() and 0xFF)).toShort().toInt()
                v / 32768.0f
            }
            24 -> {
                val raw = if (bigEndian) {
                    (buf[offset].toInt() shl 16) or ((buf[offset + 1].toInt() and 0xFF) shl 8) or (buf[offset + 2].toInt() and 0xFF)
                } else {
                    (buf[offset + 2].toInt() shl 16) or ((buf[offset + 1].toInt() and 0xFF) shl 8) or (buf[offset].toInt() and 0xFF)
                }
                raw / 8388608.0f
            }
            32 -> {
                val raw = if (bigEndian) getU32BE(buf, offset).toInt() else BinaryPrimitives.getU32LE(buf, offset).toInt()
                raw / 2147483648.0f
            }
            else -> 0f
        }
    }

    private fun readExactOrNull(ins: InputStream, count: Int): ByteArray? {
        if (count <= 0) return ByteArray(0)
        val buf = ByteArray(count)
        var pos = 0
        while (pos < count) {
            val n = ins.read(buf, pos, count - pos)
            if (n < 0) return null
            pos += n
        }
        return buf
    }

    private fun readUpToFrameMultiple(ins: InputStream, buf: ByteArray, maxBytes: Int, frameSize: Int): Int {
        val target = maxBytes - (maxBytes % frameSize)
        if (target <= 0) return 0
        var pos = 0
        while (pos < target) {
            val n = ins.read(buf, pos, target - pos)
            if (n < 0) break
            pos += n
        }
        return pos - (pos % frameSize)
    }

    private fun skipExact(ins: InputStream, bytes: Long) {
        var rem = bytes
        val trash = ByteArray(4096)
        while (rem > 0L) {
            val n = ins.read(trash, 0, minOf(trash.size.toLong(), rem).toInt())
            if (n <= 0) break
            rem -= n
        }
    }

    private fun getU16BE(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun getU32BE(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)

    private fun putU16BE(buf: ByteArray, offset: Int, v: Int) {
        buf[offset] = ((v ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (v and 0xFF).toByte()
    }

    private fun putU32BE(buf: ByteArray, offset: Int, v: Long) {
        buf[offset] = ((v ushr 24) and 0xFFL).toByte()
        buf[offset + 1] = ((v ushr 16) and 0xFFL).toByte()
        buf[offset + 2] = ((v ushr 8) and 0xFFL).toByte()
        buf[offset + 3] = (v and 0xFFL).toByte()
    }

    private fun decodeIeee80Extended(buf: ByteArray, offset: Int): Double {
        val expon = ((buf[offset].toInt() and 0x7F) shl 8) or (buf[offset + 1].toInt() and 0xFF)
        var hiMant = 0L
        for (i in 0 until 4) hiMant = (hiMant shl 8) or (buf[offset + 2 + i].toLong() and 0xFF)
        var loMant = 0L
        for (i in 0 until 4) loMant = (loMant shl 8) or (buf[offset + 6 + i].toLong() and 0xFF)
        if (expon == 0 && hiMant == 0L && loMant == 0L) return 0.0
        val e = expon - 16383
        val value = hiMant.toDouble() * 2.0.pow(e - 31) + loMant.toDouble() * 2.0.pow(e - 63)
        return if ((buf[offset].toInt() and 0x80) != 0) -value else value
    }

    private fun encodeIeee80Extended(value: Double, buf: ByteArray, offset: Int) {
        if (value <= 0.0) {
            for (i in 0 until 10) buf[offset + i] = 0
            return
        }
        val bits = java.lang.Double.doubleToRawLongBits(value)
        val exp = (((bits ushr 52) and 0x7FFL).toInt() - 1023) + 16383
        val mant = ((bits and 0x000FFFFFFFFFFFFFL) or 0x0010000000000000L) shl 11
        buf[offset] = ((exp ushr 8) and 0x7F).toByte()
        buf[offset + 1] = (exp and 0xFF).toByte()
        for (i in 0 until 8) {
            buf[offset + 2 + i] = ((mant ushr (56 - i * 8)) and 0xFFL).toByte()
        }
    }
}
