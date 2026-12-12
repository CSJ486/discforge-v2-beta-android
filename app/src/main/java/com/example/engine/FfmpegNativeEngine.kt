package com.example.engine

import android.content.Context
import android.os.Build
import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.Level
import com.arthenica.ffmpegkit.ReturnCode
import com.example.model.AudioProConversionOptions
import com.example.model.AudioProConversionReport
import com.example.model.AudioProOutputFormat
import com.example.model.AudioProSourceMetadata
import com.example.model.FfmpegBackendType
import com.example.model.FfmpegNativeStatus
import com.example.model.FileContentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Built-in Native FFmpeg (.so) Audio Engine for Audio Converter Pro.
 *
 * Supports two native APK-bundled `.so` backends with zero external downloads:
 * 1. **Built-in FFmpegKit JNI (`.so`)**: Packaged directly in APK `lib/<abi>/`
 *    (`libffmpegkit.so`, `libavcodec.so`, `libavformat.so`, `libavfilter.so`,
 *    `libswresample.so`, `libavutil.so`, `libavdevice.so`).
 * 2. **Standalone `libffmpeg.so` Binary**: Automatically detected if an executable
 *    `libffmpeg.so` (and optional `libffprobe.so`) is bundled in `jniLibs/<abi>/`
 *    and extracted into `context.applicationInfo.nativeLibraryDir` on APK install.
 */
object FfmpegNativeEngine {

    private const val TAG = "FfmpegNativeEngine"
    private const val WAVEFORM_BARS = 44

    private val KNOWN_FFMPEG_SO_NAMES = listOf(
        "libffmpeg.so",
        "libffprobe.so",
        "libffmpegkit.so",
        "libffmpegkit_abidetect.so",
        "libavcodec.so",
        "libavformat.so",
        "libavfilter.so",
        "libswresample.so",
        "libavutil.so",
        "libswscale.so",
        "libavdevice.so"
    )

    private val AUDIO_ENCODERS_SUMMARY = listOf(
        "libmp3lame",
        "libvorbis",
        "libopus",
        "aac",
        "flac",
        "pcm_s16le",
        "pcm_s24le",
        "pcm_s16be",
        "soxr"
    )

    @Volatile
    private var cachedStatus: FfmpegNativeStatus? = null

    private val VERSION_REGEX = Regex("""ffmpeg\s+version\s+([^\s]+)""", RegexOption.IGNORE_CASE)
    private val MAX_VOLUME_REGEX = Regex("""max_volume:\s*(-?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
    private val DURATION_REGEX = Regex("""Duration:\s*(\d{2}):(\d{2}):(\d{2})\.(\d{1,3})""")
    private val AUDIO_STREAM_REGEX = Regex("""Stream\s+#\d+:\d+.*Audio:\s*([^,\s]+).*?,\s*(\d+)\s*Hz,\s*([^,]+)""")
    private val PROGRESS_TIME_REGEX = Regex("""time=(\d{2}):(\d{2}):(\d{2})\.(\d{1,3})""")

    /**
     * Inspects the installed APK's native library directory and probes whether
     * built-in FFmpeg `.so` libraries (`libffmpeg.so` binary or `libffmpegkit.so` + `libav*.so`)
     * are available on this device.
     */
    fun inspectNativeEnvironment(context: Context?, forceRefresh: Boolean = false): FfmpegNativeStatus {
        if (!forceRefresh) {
            cachedStatus?.let { return it }
        }

        if (context == null) {
            return FfmpegNativeStatus(
                isAvailable = false,
                backendType = FfmpegBackendType.UNAVAILABLE,
                backendLabel = "Kotlin DSP (Headless JVM)",
                abiName = System.getProperty("os.arch").orEmpty()
            )
        }

        val nativeLibDir = runCatching { context.applicationInfo?.nativeLibraryDir.orEmpty() }.getOrDefault("")
        val nativeDirFile = if (nativeLibDir.isNotBlank()) File(nativeLibDir) else null
        val presentSoFiles = if (nativeDirFile != null && nativeDirFile.isDirectory) {
            val existing = nativeDirFile.listFiles()?.map { it.name }?.toSet().orEmpty()
            KNOWN_FFMPEG_SO_NAMES.filter { it in existing }
        } else {
            emptyList()
        }

        val abiName = runCatching {
            Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        }.getOrDefault("")

        // 1. Check standalone executable `libffmpeg.so` in nativeLibraryDir (bundled via jniLibs/<abi>/libffmpeg.so)
        val libFfmpegBinary = if (nativeDirFile != null) File(nativeDirFile, "libffmpeg.so") else null
        val hasExecutableLibFfmpeg = libFfmpegBinary != null && libFfmpegBinary.isFile && libFfmpegBinary.canExecute()
        val standaloneVersion = if (hasExecutableLibFfmpeg && libFfmpegBinary != null) {
            probeStandaloneBinaryVersion(libFfmpegBinary)
        } else null

        // 2. Check built-in FFmpegKit JNI native .so suite (`libffmpegkit.so` + `libavcodec.so` + ...)
        val ffmpegKitVersion = probeFfmpegKitJniVersion()

        val status = when {
            standaloneVersion != null -> FfmpegNativeStatus(
                isAvailable = true,
                backendType = FfmpegBackendType.LIBFFMPEG_SO_BINARY,
                backendLabel = "FFmpeg $standaloneVersion (libffmpeg.so)",
                ffmpegVersion = standaloneVersion,
                abiName = abiName,
                nativeLibDir = nativeLibDir,
                hasLibFfmpegSoBinary = true,
                bundledSoLibraries = presentSoFiles.ifEmpty { listOf("libffmpeg.so") },
                supportedAudioEncoders = AUDIO_ENCODERS_SUMMARY
            )
            ffmpegKitVersion != null -> FfmpegNativeStatus(
                isAvailable = true,
                backendType = FfmpegBackendType.FFMPEG_KIT_JNI,
                backendLabel = "FFmpeg $ffmpegKitVersion Native (.so)",
                ffmpegVersion = ffmpegKitVersion,
                abiName = abiName,
                nativeLibDir = nativeLibDir,
                hasLibFfmpegSoBinary = hasExecutableLibFfmpeg,
                bundledSoLibraries = presentSoFiles.ifEmpty {
                    listOf("libffmpegkit.so", "libavcodec.so", "libavformat.so", "libavfilter.so", "libswresample.so", "libavutil.so")
                },
                supportedAudioEncoders = AUDIO_ENCODERS_SUMMARY
            )
            else -> FfmpegNativeStatus(
                isAvailable = false,
                backendType = FfmpegBackendType.UNAVAILABLE,
                backendLabel = "Built-in Kotlin / MediaCodec DSP",
                ffmpegVersion = "",
                abiName = abiName,
                nativeLibDir = nativeLibDir,
                hasLibFfmpegSoBinary = hasExecutableLibFfmpeg,
                bundledSoLibraries = presentSoFiles,
                supportedAudioEncoders = listOf("wav", "flac", "mp3", "aac", "ogg", "aiff", "pcm")
            )
        }

        cachedStatus = status
        return status
    }

    private fun probeStandaloneBinaryVersion(binary: File): String? {
        return runCatching {
            val pb = ProcessBuilder(binary.absolutePath, "-version")
            pb.redirectErrorStream(true)
            val proc = pb.start()
            val output = BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                reader.readLine().orEmpty()
            }
            val finished = proc.waitFor(3, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@runCatching null
            }
            if (proc.exitValue() != 0) return@runCatching null
            VERSION_REGEX.find(output)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "native"
        }.getOrNull()
    }

    private fun probeFfmpegKitJniVersion(): String? {
        return try {
            FFmpegKitConfig.setLogLevel(Level.AV_LOG_WARNING)
            val ver = FFmpegKitConfig.getFFmpegVersion()?.trim().orEmpty()
            ver.ifBlank { null }
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpegKit JNI unavailable on this runtime/ABI: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    /**
     * Resolves an Opus-compliant sample rate (Opus supports 8/12/16/24/48 kHz).
     */
    fun resolveNearestOpusSampleRate(requestedHz: Int): Int {
        val valid = intArrayOf(8_000, 12_000, 16_000, 24_000, 48_000)
        return valid.minByOrNull { abs(it - requestedHz) } ?: 48_000
    }

    /**
     * Probes any audio container (MP3, FLAC, OGG, OPUS, M4A, AAC, WMA, WAV, AIFF, AC3, DTS, APE, WEBM, etc.)
     * using built-in native FFmpeg/FFprobe and computes a fast 44-bar peak waveform envelope.
     */
    suspend fun probeAudioWithFfmpeg(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String
    ): AudioProSourceMetadata? = withContext(Dispatchers.IO) {
        val status = inspectNativeEnvironment(context)
        if (!status.isAvailable) return@withContext null

        val staged = stageInputToLocalFile(context, streamResolver, source, filename)
        try {
            val parsedFileTags = AudioCdEngine.parseTrackMetadataFromFilename(filename)
            val meta = when (status.backendType) {
                FfmpegBackendType.LIBFFMPEG_SO_BINARY -> probeViaLibFfmpegBinary(
                    context = context,
                    inputFile = staged.file,
                    filename = filename,
                    source = source,
                    fallbackTags = parsedFileTags
                )
                FfmpegBackendType.FFMPEG_KIT_JNI -> probeViaFfmpegKit(
                    inputFile = staged.file,
                    filename = filename,
                    source = source,
                    fallbackTags = parsedFileTags
                )
                FfmpegBackendType.UNAVAILABLE -> null
            } ?: return@withContext null

            val peaks = extractWaveformPeaksWithFfmpeg(context, status, staged.file)
            meta.copy(waveformPeaks = peaks)
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg probe fallback for '$filename': ${t.message}")
            null
        } finally {
            if (staged.isTemporary) staged.file.delete()
        }
    }

    private fun probeViaFfmpegKit(
        inputFile: File,
        filename: String,
        source: FileContentSource,
        fallbackTags: Pair<String, String>
    ): AudioProSourceMetadata? {
        val session = FFprobeKit.getMediaInformation(inputFile.absolutePath)
        val info = session.mediaInformation ?: return null
        val audioStream = info.streams?.firstOrNull { stream ->
            stream.type.equals("audio", ignoreCase = true)
        } ?: return null

        val codecRaw = audioStream.codec?.lowercase(Locale.ROOT).orEmpty()
        val codecLabel = formatCodecDisplayLabel(codecRaw, filename)
        val sampleRate = audioStream.sampleRate?.toIntOrNull()?.takeIf { it > 0 } ?: 44_100
        val channels = audioStream.allProperties?.optInt("channels", 2)?.takeIf { it > 0 } ?: 2
        val bitsPerSample = audioStream.allProperties?.optInt("bits_per_raw_sample", 0)?.takeIf { it > 0 }
            ?: audioStream.allProperties?.optInt("bits_per_sample", 0)?.takeIf { it > 0 }
            ?: if (codecRaw.contains("24")) 24 else if (codecRaw.contains("32") || codecRaw.contains("f32")) 32 else 16

        val durationSec = info.duration?.toDoubleOrNull()
            ?: audioStream.allProperties?.optString("duration")?.toDoubleOrNull()
            ?: 0.0
        val durationMs = (durationSec * 1000.0).toLong().coerceAtLeast(0L)

        val tags = info.tags
        val streamTags = audioStream.tags
        fun readTag(vararg keys: String): String {
            for (k in keys) {
                tags?.optString(k)?.takeIf { it.isNotBlank() }?.let { return it }
                tags?.optString(k.uppercase(Locale.ROOT))?.takeIf { it.isNotBlank() }?.let { return it }
                streamTags?.optString(k)?.takeIf { it.isNotBlank() }?.let { return it }
                streamTags?.optString(k.uppercase(Locale.ROOT))?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return ""
        }

        val title = readTag("title").ifBlank { fallbackTags.first }
        val artist = readTag("artist", "album_artist", "performer").ifBlank { fallbackTags.second }
        val album = readTag("album")

        return AudioProSourceMetadata(
            filename = filename,
            uriString = (source as? FileContentSource.SafUri)?.uriString ?: "",
            codecLabel = codecLabel,
            sampleRate = sampleRate,
            channels = channels,
            bitsPerSample = bitsPerSample,
            durationMs = durationMs,
            fileSizeBytes = source.sizeBytes,
            waveformPeaks = emptyList(),
            detectedTitle = title,
            detectedArtist = artist,
            detectedAlbum = album
        )
    }

    private fun probeViaLibFfmpegBinary(
        context: Context,
        inputFile: File,
        filename: String,
        source: FileContentSource,
        fallbackTags: Pair<String, String>
    ): AudioProSourceMetadata? {
        val binary = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (!binary.isFile || !binary.canExecute()) return null

        val pb = ProcessBuilder(binary.absolutePath, "-hide_banner", "-i", inputFile.absolutePath)
        pb.redirectErrorStream(true)
        val proc = pb.start()
        val output = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText() }
        proc.waitFor(8, TimeUnit.SECONDS)

        val streamMatch = AUDIO_STREAM_REGEX.find(output) ?: return null
        val codecRaw = streamMatch.groupValues[1].lowercase(Locale.ROOT)
        val sampleRate = streamMatch.groupValues[2].toIntOrNull() ?: 44_100
        val layout = streamMatch.groupValues[3].lowercase(Locale.ROOT)
        val channels = when {
            layout.contains("mono") || layout.contains("1 channels") -> 1
            layout.contains("5.1") -> 6
            layout.contains("7.1") -> 8
            else -> 2
        }
        val durationMs = parseDurationMsFromOutput(output)

        val title = Regex("""(?im)^\s*title\s*:\s*(.+)$""").find(output)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            .ifBlank { fallbackTags.first }
        val artist = Regex("""(?im)^\s*artist\s*:\s*(.+)$""").find(output)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            .ifBlank { fallbackTags.second }
        val album = Regex("""(?im)^\s*album\s*:\s*(.+)$""").find(output)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        return AudioProSourceMetadata(
            filename = filename,
            uriString = (source as? FileContentSource.SafUri)?.uriString ?: "",
            codecLabel = formatCodecDisplayLabel(codecRaw, filename),
            sampleRate = sampleRate,
            channels = channels,
            bitsPerSample = if (codecRaw.contains("24")) 24 else 16,
            durationMs = durationMs,
            fileSizeBytes = source.sizeBytes,
            waveformPeaks = emptyList(),
            detectedTitle = title,
            detectedArtist = artist,
            detectedAlbum = album
        )
    }

    private suspend fun extractWaveformPeaksWithFfmpeg(
        context: Context,
        status: FfmpegNativeStatus,
        inputFile: File
    ): List<Float> {
        val tempPcm = File(context.cacheDir, "ff_wave_${UUID.randomUUID()}.pcm")
        return try {
            val args = listOf(
                "-y",
                "-v", "error",
                "-i", inputFile.absolutePath,
                "-vn",
                "-ac", "1",
                "-ar", "200",
                "-f", "s16le",
                tempPcm.absolutePath
            )
            val result = executeFfmpegCommand(context, status, args, expectedDurationMs = 0L, onProgress = null)
            if (!result.success || !tempPcm.isFile || tempPcm.length() < 4L) {
                return List(WAVEFORM_BARS) { 0.35f }
            }
            val bytes = tempPcm.readBytes()
            val totalSamples = bytes.size / 2
            if (totalSamples <= 0) return List(WAVEFORM_BARS) { 0.35f }
            val samplesPerBar = (totalSamples / WAVEFORM_BARS).coerceAtLeast(1)
            val peaks = ArrayList<Float>(WAVEFORM_BARS)
            for (bar in 0 until WAVEFORM_BARS) {
                val start = bar * samplesPerBar
                val end = minOf(totalSamples, if (bar == WAVEFORM_BARS - 1) totalSamples else start + samplesPerBar)
                var maxAbs = 0f
                for (s in start until end) {
                    val idx = s * 2
                    val sample = ((bytes[idx].toInt() and 0xFF) or (bytes[idx + 1].toInt() shl 8)).toShort()
                    val norm = abs(sample.toInt()) / 32768f
                    if (norm > maxAbs) maxAbs = norm
                }
                peaks.add(maxAbs.coerceIn(0.08f, 1.0f))
            }
            peaks
        } catch (_: Throwable) {
            List(WAVEFORM_BARS) { 0.35f }
        } finally {
            tempPcm.delete()
        }
    }

    /**
     * Full native FFmpeg audio transcoding with DSP filter graph, 2-pass peak normalization,
     * trim, fade-in/out, DC offset removal, custom filter chain, and metadata tag embedding.
     */
    suspend fun transcodeAudioWithFfmpeg(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        sourceFilename: String,
        outputFilename: String,
        options: AudioProConversionOptions,
        outputStream: OutputStream,
        onProgress: ((Float, String) -> Unit)? = null
    ): AudioProConversionReport = withContext(Dispatchers.IO) {
        val status = inspectNativeEnvironment(context)
        if (!status.isAvailable) {
            throw IOException("Native FFmpeg (.so) engine is not available on this device.")
        }

        val startMs = System.currentTimeMillis()
        val effectiveRate = AudioConverterProEngine.resolveEffectiveSampleRate(options.targetSampleRate, options.outputFormat)
        val effectiveChannels = if (options.stereoChannels) 2 else 1
        val effectiveBitrateKbps = AudioConverterProEngine.resolveEffectiveBitrateKbps(
            options.bitrateKbps,
            options.outputFormat,
            effectiveRate
        )

        onProgress?.invoke(0.05f, "Staging source for ${status.backendLabel}...")
        val staged = stageInputToLocalFile(context, streamResolver, source, sourceFilename)
        val outExt = options.outputFormat.extension
        val tempOutFile = File(context.cacheDir, "ff_out_${UUID.randomUUID()}.$outExt")

        try {
            currentCoroutineContext().ensureActive()

            // Determine source duration for accurate progress & fade-out timing
            val sourceDurationMs = probeDurationMsQuick(context, status, staged.file)
            val trimStartMs = options.trimStartMs.coerceAtLeast(0L)
            val effectiveDurationMs = when {
                options.trimEndMs > trimStartMs && options.trimEndMs > 0L -> {
                    val clampedEnd = if (sourceDurationMs > 0L) minOf(sourceDurationMs, options.trimEndMs) else options.trimEndMs
                    (clampedEnd - trimStartMs).coerceAtLeast(0L)
                }
                sourceDurationMs > trimStartMs -> (sourceDurationMs - trimStartMs).coerceAtLeast(0L)
                else -> 0L
            }

            // Optional Pass 1: Measure exact peak dBFS for lossless -0.3 dBFS peak normalization
            var appliedTotalGainDb = options.preampGainDb.coerceIn(-12f, 12f)
            if (options.normalizePeak) {
                onProgress?.invoke(0.12f, "FFmpeg Pass 1: Analyzing peak loudness...")
                val detectedPeakDb = measurePeakVolumeDb(context, status, staged.file, trimStartMs, options.trimEndMs)
                if (detectedPeakDb != null && detectedPeakDb > -80f) {
                    val afterManualDb = detectedPeakDb + appliedTotalGainDb
                    val deltaDb = (-0.3f - afterManualDb).coerceIn(-24f, 24f)
                    appliedTotalGainDb += deltaDb
                }
            }

            val tagTitle = options.tagTitle.trim().ifBlank { sourceFilename.substringBeforeLast('.') }
            val tagArtist = options.tagArtist.trim()
            val tagAlbum = options.tagAlbum.trim()

            val args = buildTranscodeArguments(
                inputPath = staged.file.absolutePath,
                outputPath = tempOutFile.absolutePath,
                options = options,
                effectiveSampleRate = effectiveRate,
                effectiveChannels = effectiveChannels,
                effectiveBitrateKbps = effectiveBitrateKbps,
                totalGainDb = appliedTotalGainDb,
                effectiveDurationMs = effectiveDurationMs,
                tagTitle = tagTitle,
                tagArtist = tagArtist,
                tagAlbum = tagAlbum
            )

            val rateBitrateSummary = buildString {
                append("$effectiveRate Hz")
                if (effectiveBitrateKbps != null) append(" • $effectiveBitrateKbps kbps")
            }
            onProgress?.invoke(0.20f, "FFmpeg encoding ${options.outputFormat.label} ($rateBitrateSummary)...")

            val execResult = executeFfmpegCommand(
                context = context,
                status = status,
                args = args,
                expectedDurationMs = effectiveDurationMs
            ) { frac ->
                val scaled = (0.20f + frac * 0.72f).coerceIn(0.20f, 0.92f)
                onProgress?.invoke(scaled, "FFmpeg encoding ${options.outputFormat.label} (${(frac * 100).roundToInt()}%)...")
            }

            if (!execResult.success || !tempOutFile.isFile || tempOutFile.length() <= 0L) {
                val tailError = execResult.logs.lines()
                    .lastOrNull { it.contains("error", ignoreCase = true) || it.contains("invalid", ignoreCase = true) }
                    ?.trim()
                    ?: "Exit code ${execResult.returnCode}"
                throw IOException("FFmpeg transcode failed: $tailError")
            }

            onProgress?.invoke(0.94f, "Writing output audio file...")
            val bos = BufferedOutputStream(outputStream, 131_072)
            var bytesWritten = 0L
            FileInputStream(tempOutFile).use { fis ->
                val buf = ByteArray(65_536)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = fis.read(buf)
                    if (n <= 0) break
                    bos.write(buf, 0, n)
                    bytesWritten += n
                }
            }
            if (options.outputFormat == AudioProOutputFormat.RAW_PCM) {
                val rem = (bytesWritten % 2352L).toInt()
                if (rem != 0) {
                    val pad = 2352 - rem
                    bos.write(ByteArray(pad))
                    bytesWritten += pad
                }
            }
            bos.flush()

            val outDurationMs = probeDurationMsQuick(context, status, tempOutFile)
                .takeIf { it > 0L }
                ?: effectiveDurationMs

            onProgress?.invoke(1.0f, "Conversion completed (${status.backendLabel})")
            AudioProConversionReport(
                sourceFilename = sourceFilename,
                outputFilename = outputFilename,
                outputFormat = options.outputFormat,
                outputBytes = bytesWritten,
                targetSampleRate = effectiveRate,
                channels = effectiveChannels,
                bitrateKbps = effectiveBitrateKbps,
                durationMs = outDurationMs,
                peakNormalizedGainDb = if (abs(appliedTotalGainDb) > 0.05f) appliedTotalGainDb else 0f,
                elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                engineUsed = status.backendLabel
            )
        } finally {
            tempOutFile.delete()
            if (staged.isTemporary) staged.file.delete()
        }
    }

    /**
     * Decodes exotic audio formats (WMA, APE, AC3, DTS, MKA, etc.) to 44.1 kHz Stereo S16LE PCM
     * via built-in native FFmpeg for instant AudioTrack preview playback.
     */
    suspend fun streamDecodedPreviewPcm44k(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        trimStartMs: Long,
        trimEndMs: Long,
        gainDb: Float,
        onPcmChunk: (pcmBytes: ByteArray, length: Int, totalPlayedMs: Long) -> Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val status = inspectNativeEnvironment(context)
        if (!status.isAvailable) return@withContext false

        val staged = stageInputToLocalFile(context, streamResolver, source, filename)
        val tempPcm = File(context.cacheDir, "ff_prev_${UUID.randomUUID()}.pcm")
        try {
            val args = mutableListOf("-y", "-v", "error")
            if (trimStartMs > 0L) {
                args += listOf("-ss", formatSeconds(trimStartMs))
            }
            args += listOf("-i", staged.file.absolutePath)
            if (trimEndMs > trimStartMs && trimEndMs > 0L) {
                args += listOf("-t", formatSeconds(trimEndMs - trimStartMs))
            }
            if (abs(gainDb) > 0.05f) {
                args += listOf("-af", String.format(Locale.US, "volume=%.2fdB", gainDb.coerceIn(-12f, 12f)))
            }
            args += listOf("-vn", "-ac", "2", "-ar", "44100", "-f", "s16le", "-c:a", "pcm_s16le", tempPcm.absolutePath)

            val res = executeFfmpegCommand(context, status, args, expectedDurationMs = 0L, onProgress = null)
            if (!res.success || !tempPcm.isFile || tempPcm.length() <= 0L) return@withContext false

            val chunk = ByteArray(8192)
            var totalFrames = 0L
            FileInputStream(tempPcm).use { fis ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = fis.read(chunk)
                    if (n <= 0) break
                    totalFrames += (n / 4L)
                    val playedMs = trimStartMs + (totalFrames * 1000L) / 44_100L
                    if (!onPcmChunk(chunk, n, playedMs)) break
                }
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg preview decode failed: ${t.message}")
            false
        } finally {
            tempPcm.delete()
            if (staged.isTemporary) staged.file.delete()
        }
    }

    /**
     * Builds a sanitized, argument-array FFmpeg transcode command (no shell interpolation).
     */
    internal fun buildTranscodeArguments(
        inputPath: String,
        outputPath: String,
        options: AudioProConversionOptions,
        effectiveSampleRate: Int,
        effectiveChannels: Int,
        effectiveBitrateKbps: Int?,
        totalGainDb: Float,
        effectiveDurationMs: Long,
        tagTitle: String,
        tagArtist: String,
        tagAlbum: String
    ): List<String> {
        val args = mutableListOf(
            "-y",
            "-hide_banner",
            "-nostdin"
        )

        val trimStartMs = options.trimStartMs.coerceAtLeast(0L)
        if (trimStartMs > 0L) {
            args += listOf("-ss", formatSeconds(trimStartMs))
        }

        args += listOf("-i", inputPath)

        if (options.trimEndMs > trimStartMs && options.trimEndMs > 0L) {
            args += listOf("-t", formatSeconds(options.trimEndMs - trimStartMs))
        }

        // Audio-only mapping (strip album-art MJPEG/video streams that break pure audio muxers)
        args += listOf("-vn", "-map", "0:a:0")

        // Build DSP audio filter chain (-af)
        val filters = mutableListOf<String>()
        if (options.removeDcOffset) {
            filters += "highpass=f=5"
        }
        if (abs(totalGainDb) > 0.05f) {
            filters += String.format(Locale.US, "volume=%.2fdB", totalGainDb.coerceIn(-24f, 24f))
        }
        if (options.fadeInMs > 0) {
            val fadeInSec = (options.fadeInMs / 1000.0).coerceIn(0.05, 30.0)
            filters += String.format(Locale.US, "afade=t=in:st=0:d=%.3f", fadeInSec)
        }
        if (options.fadeOutMs > 0 && effectiveDurationMs > options.fadeOutMs) {
            val fadeOutSec = (options.fadeOutMs / 1000.0).coerceIn(0.05, 30.0)
            val startOutSec = ((effectiveDurationMs - options.fadeOutMs) / 1000.0).coerceAtLeast(0.0)
            filters += String.format(Locale.US, "afade=t=out:st=%.3f:d=%.3f", startOutSec, fadeOutSec)
        }
        val customAf = sanitizeCustomAudioFilter(options.customFfmpegFilter)
        if (customAf.isNotEmpty()) {
            filters += customAf
        }
        if (filters.isNotEmpty()) {
            args += listOf("-af", filters.joinToString(","))
        }

        // Sample rate & channels
        args += listOf("-ar", effectiveSampleRate.toString(), "-ac", effectiveChannels.toString())

        // Codec & container flags
        when (options.outputFormat) {
            AudioProOutputFormat.WAV_16 -> {
                args += listOf("-c:a", "pcm_s16le", "-f", "wav")
            }
            AudioProOutputFormat.WAV_24 -> {
                args += listOf("-c:a", "pcm_s24le", "-f", "wav")
            }
            AudioProOutputFormat.FLAC -> {
                args += listOf("-c:a", "flac", "-compression_level", "5", "-f", "flac")
            }
            AudioProOutputFormat.MP3 -> {
                val br = effectiveBitrateKbps ?: 192
                args += listOf("-c:a", "libmp3lame", "-b:a", "${br}k", "-id3v2_version", "3", "-f", "mp3")
            }
            AudioProOutputFormat.M4A_AAC -> {
                val br = effectiveBitrateKbps ?: 192
                args += listOf("-c:a", "aac", "-b:a", "${br}k", "-movflags", "+faststart", "-f", "ipod")
            }
            AudioProOutputFormat.OGG -> {
                val br = effectiveBitrateKbps ?: 160
                args += listOf("-c:a", "libvorbis", "-b:a", "${br}k", "-f", "ogg")
            }
            AudioProOutputFormat.OPUS -> {
                val br = effectiveBitrateKbps ?: 128
                args += listOf("-c:a", "libopus", "-b:a", "${br}k", "-vbr", "on", "-f", "opus")
            }
            AudioProOutputFormat.AIFF -> {
                args += listOf("-c:a", "pcm_s16be", "-f", "aiff")
            }
            AudioProOutputFormat.RAW_PCM -> {
                args += listOf("-c:a", "pcm_s16le", "-f", "s16le")
            }
        }

        // Embedded metadata tags (skipped for headerless RAW_PCM)
        if (options.outputFormat != AudioProOutputFormat.RAW_PCM) {
            if (tagTitle.isNotBlank()) args += listOf("-metadata", "title=$tagTitle")
            if (tagArtist.isNotBlank()) args += listOf("-metadata", "artist=$tagArtist")
            if (tagAlbum.isNotBlank()) args += listOf("-metadata", "album=$tagAlbum")
        }

        args += outputPath
        return args
    }

    internal fun sanitizeCustomAudioFilter(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("-af")
            .trim()
            .replace("\r", "")
            .replace("\n", "")
            .trim('"', '\'')
        // Reject shell/flag injection patterns
        if (cleaned.isEmpty() || cleaned.contains(" -") || cleaned.startsWith("-")) return ""
        return cleaned
    }

    private suspend fun measurePeakVolumeDb(
        context: Context,
        status: FfmpegNativeStatus,
        inputFile: File,
        trimStartMs: Long,
        trimEndMs: Long
    ): Float? {
        val args = mutableListOf("-hide_banner", "-nostdin")
        if (trimStartMs > 0L) args += listOf("-ss", formatSeconds(trimStartMs))
        args += listOf("-i", inputFile.absolutePath)
        if (trimEndMs > trimStartMs && trimEndMs > 0L) {
            args += listOf("-t", formatSeconds(trimEndMs - trimStartMs))
        }
        args += listOf("-vn", "-af", "volumedetect", "-f", "null", "-")
        val result = executeFfmpegCommand(context, status, args, expectedDurationMs = 0L, onProgress = null)
        val match = MAX_VOLUME_REGEX.find(result.logs) ?: return null
        return match.groupValues[1].toFloatOrNull()
    }

    private fun probeDurationMsQuick(context: Context, status: FfmpegNativeStatus, file: File): Long {
        return runCatching {
            when (status.backendType) {
                FfmpegBackendType.FFMPEG_KIT_JNI -> {
                    val info = FFprobeKit.getMediaInformation(file.absolutePath).mediaInformation
                    val sec = info?.duration?.toDoubleOrNull() ?: 0.0
                    (sec * 1000.0).toLong().coerceAtLeast(0L)
                }
                FfmpegBackendType.LIBFFMPEG_SO_BINARY -> {
                    val binary = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
                    val pb = ProcessBuilder(binary.absolutePath, "-hide_banner", "-i", file.absolutePath)
                    pb.redirectErrorStream(true)
                    val proc = pb.start()
                    val text = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText() }
                    proc.waitFor(5, TimeUnit.SECONDS)
                    parseDurationMsFromOutput(text)
                }
                FfmpegBackendType.UNAVAILABLE -> 0L
            }
        }.getOrDefault(0L)
    }

    private data class FfmpegExecResult(
        val success: Boolean,
        val returnCode: Int,
        val logs: String
    )

    private suspend fun executeFfmpegCommand(
        context: Context,
        status: FfmpegNativeStatus,
        args: List<String>,
        expectedDurationMs: Long,
        onProgress: ((Float) -> Unit)?
    ): FfmpegExecResult {
        return when (status.backendType) {
            FfmpegBackendType.LIBFFMPEG_SO_BINARY -> executeViaLibFfmpegBinary(context, args, expectedDurationMs, onProgress)
            FfmpegBackendType.FFMPEG_KIT_JNI -> executeViaFfmpegKitJni(args, expectedDurationMs, onProgress)
            FfmpegBackendType.UNAVAILABLE -> FfmpegExecResult(false, -1, "FFmpeg unavailable")
        }
    }

    private suspend fun executeViaFfmpegKitJni(
        args: List<String>,
        expectedDurationMs: Long,
        onProgress: ((Float) -> Unit)?
    ): FfmpegExecResult = suspendCancellableCoroutine { cont ->
        val logBuffer = StringBuilder()
        val session = FFmpegKit.executeWithArgumentsAsync(
            args.toTypedArray(),
            { completed ->
                val rc = completed.returnCode
                val ok = ReturnCode.isSuccess(rc)
                val fullLogs = completed.allLogsAsString.orEmpty().ifBlank { logBuffer.toString() }
                if (cont.isActive) {
                    cont.resume(FfmpegExecResult(ok, rc?.value ?: -1, fullLogs))
                }
            },
            { log ->
                log?.message?.let { msg ->
                    if (logBuffer.length < 32_768) {
                        logBuffer.append(msg)
                    }
                }
            },
            { stats ->
                if (onProgress != null && expectedDurationMs > 0L && stats != null) {
                    val timeMs = stats.time.toDouble()
                    if (timeMs > 0.0) {
                        val frac = (timeMs / expectedDurationMs.toDouble()).toFloat().coerceIn(0f, 0.99f)
                        onProgress(frac)
                    }
                }
            }
        )
        cont.invokeOnCancellation {
            runCatching { FFmpegKit.cancel(session.sessionId) }
        }
    }

    private suspend fun executeViaLibFfmpegBinary(
        context: Context,
        args: List<String>,
        expectedDurationMs: Long,
        onProgress: ((Float) -> Unit)?
    ): FfmpegExecResult = withContext(Dispatchers.IO) {
        val binary = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (!binary.isFile || !binary.canExecute()) {
            return@withContext FfmpegExecResult(false, -1, "libffmpeg.so not found or not executable")
        }

        val cmd = ArrayList<String>(args.size + 1)
        cmd.add(binary.absolutePath)
        cmd.addAll(args)

        val pb = ProcessBuilder(cmd)
        pb.redirectErrorStream(true)
        val env = pb.environment()
        val libDir = context.applicationInfo.nativeLibraryDir
        val existingLd = env["LD_LIBRARY_PATH"].orEmpty()
        env["LD_LIBRARY_PATH"] = if (existingLd.isBlank()) libDir else "$libDir:$existingLd"

        val proc = pb.start()
        val logs = StringBuilder()
        try {
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    currentCoroutineContext().ensureActive()
                    val text = line ?: continue
                    if (logs.length < 32_768) {
                        logs.append(text).append('\n')
                    }
                    if (onProgress != null && expectedDurationMs > 0L) {
                        PROGRESS_TIME_REGEX.find(text)?.let { m ->
                            val ms = hmsMatchToMs(m)
                            val frac = (ms.toFloat() / expectedDurationMs.toFloat()).coerceIn(0f, 0.99f)
                            onProgress(frac)
                        }
                    }
                }
            }
            val code = proc.waitFor()
            FfmpegExecResult(code == 0, code, logs.toString())
        } catch (t: Throwable) {
            runCatching { proc.destroyForcibly() }
            throw t
        }
    }

    private data class StagedInput(
        val file: File,
        val isTemporary: Boolean
    )

    private fun stageInputToLocalFile(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String
    ): StagedInput {
        if (source is FileContentSource.LocalFile) {
            val existing = File(source.path)
            if (existing.isFile && existing.canRead()) {
                return StagedInput(existing, isTemporary = false)
            }
        }
        val ext = filename.substringAfterLast('.', "tmp")
            .replace(Regex("[^a-zA-Z0-9]"), "")
            .lowercase(Locale.ROOT)
            .ifBlank { "tmp" }
        val temp = File(context.cacheDir, "ff_src_${UUID.randomUUID()}.$ext")
        streamResolver.openStream(source).use { ins ->
            FileOutputStream(temp).use { fos ->
                ins.copyTo(fos, 65_536)
            }
        }
        return StagedInput(temp, isTemporary = true)
    }

    private fun formatSeconds(ms: Long): String {
        val sec = (ms.coerceAtLeast(0L) / 1000.0)
        return String.format(Locale.US, "%.3f", sec)
    }

    internal fun parseDurationMsFromOutput(text: String): Long {
        val m = DURATION_REGEX.find(text) ?: return 0L
        return hmsMatchToMs(m)
    }

    private fun hmsMatchToMs(m: MatchResult): Long {
        val h = m.groupValues[1].toLongOrNull() ?: 0L
        val min = m.groupValues[2].toLongOrNull() ?: 0L
        val sec = m.groupValues[3].toLongOrNull() ?: 0L
        val fracRaw = m.groupValues[4].padEnd(3, '0').take(3)
        val ms = fracRaw.toLongOrNull() ?: 0L
        return ((h * 3600L + min * 60L + sec) * 1000L) + ms
    }

    private fun formatCodecDisplayLabel(codecRaw: String, filename: String): String {
        val base = when {
            codecRaw.contains("mp3") -> "MP3"
            codecRaw.contains("flac") -> "FLAC"
            codecRaw.contains("aac") -> "AAC / M4A"
            codecRaw.contains("vorbis") -> "OGG Vorbis"
            codecRaw.contains("opus") -> "Opus"
            codecRaw.contains("alac") -> "ALAC"
            codecRaw.contains("wma") -> "WMA"
            codecRaw.contains("ac3") -> "AC-3"
            codecRaw.contains("dts") -> "DTS"
            codecRaw.contains("ape") -> "Monkey's Audio (APE)"
            codecRaw.contains("pcm_f32") -> "PCM Float"
            codecRaw.contains("pcm") -> "PCM"
            codecRaw.isNotBlank() -> codecRaw.uppercase(Locale.ROOT)
            else -> filename.substringAfterLast('.', "AUDIO").uppercase(Locale.ROOT)
        }
        return "$base • FFmpeg"
    }
}
