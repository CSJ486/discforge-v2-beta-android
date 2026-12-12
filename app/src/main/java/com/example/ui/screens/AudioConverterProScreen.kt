package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AudioConverterProEngine
import com.example.engine.CapacityCalculator
import com.example.i18n.LocalAppStrings
import com.example.model.AudioProConversionOptions
import com.example.model.AudioProConversionReport
import com.example.model.AudioProEngineMode
import com.example.model.AudioProOutputFormat
import com.example.model.AudioProSourceMetadata
import com.example.model.FfmpegBackendType
import com.example.model.FfmpegNativeStatus
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LocalContentBarPadding
import kotlin.math.roundToInt

private val SAMPLE_RATE_PRESETS = listOf(8_000, 16_000, 22_050, 32_000, 44_100, 48_000, 88_200, 96_000, 192_000)
private val BITRATE_PRESETS = listOf(64, 96, 128, 160, 192, 256, 320)

@Composable
fun AudioConverterProScreen(
    sourceMeta: AudioProSourceMetadata?,
    options: AudioProConversionOptions,
    ffmpegStatus: FfmpegNativeStatus = FfmpegNativeStatus(),
    isProbing: Boolean,
    isConverting: Boolean,
    conversionProgress: Float,
    conversionStage: String,
    isPlayingPreview: Boolean,
    previewProgress: Float,
    previewPositionMs: Long,
    lastReport: AudioProConversionReport?,
    statusMessage: String?,
    onRefreshFfmpegStatus: () -> Unit = {},
    onPickSourceAudio: () -> Unit,
    onClearSource: () -> Unit,
    onTogglePreviewPlay: () -> Unit,
    onSeekPreview: (Float) -> Unit,
    onUpdateOptions: ((AudioProConversionOptions) -> AudioProConversionOptions) -> Unit,
    onConvertAndSave: (AudioProOutputFormat) -> Unit,
    onAddSourceOrOutputToAudioCd: () -> Unit
) {
    val strings = LocalAppStrings.current
    val barPadding = LocalContentBarPadding.current

    val effectiveRate = remember(options.targetSampleRate, options.outputFormat) {
        AudioConverterProEngine.resolveEffectiveSampleRate(options.targetSampleRate, options.outputFormat)
    }
    val effectiveBitrate = remember(options.bitrateKbps, options.outputFormat, effectiveRate) {
        AudioConverterProEngine.resolveEffectiveBitrateKbps(options.bitrateKbps, options.outputFormat, effectiveRate)
    }
    val estimatedOutputBytes = remember(sourceMeta?.durationMs, options) {
        AudioConverterProEngine.estimateOutputSizeBytes(sourceMeta?.durationMs ?: 0L, options)
    }

    var customRateOpen by remember { mutableStateOf(options.targetSampleRate !in SAMPLE_RATE_PRESETS) }
    var customRateText by remember(options.targetSampleRate) {
        mutableStateOf(options.targetSampleRate.toString())
    }
    var customBitrateOpen by remember { mutableStateOf(options.bitrateKbps !in BITRATE_PRESETS) }
    var customBitrateText by remember(options.bitrateKbps) {
        mutableStateOf(options.bitrateKbps.toString())
    }
    var tagsExpanded by remember { mutableStateOf(false) }
    var ffmpegDetailsExpanded by remember { mutableStateOf(false) }
    var customFilterExpanded by remember { mutableStateOf(options.customFfmpegFilter.isNotBlank()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = strings.titleAudioConverterPro,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.titleAudioConverterPro,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Built-in native FFmpeg (.so) studio transcoding for MP3, OGG, Opus, M4A, FLAC, WAV 16/24-bit, AIFF & Raw PCM with DSP filters and tags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Built-in Native FFmpeg (.so) Engine Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audio_pro_ffmpeg_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (ffmpegStatus.isAvailable) Icons.Filled.Memory else Icons.Filled.Build,
                            contentDescription = "FFmpeg Native Engine",
                            tint = if (ffmpegStatus.isAvailable) LaserSuccess else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Built-in FFmpeg Engine (.so)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(ffmpegStatus.backendLabel)
                                    if (ffmpegStatus.abiName.isNotBlank()) {
                                        append(" • ")
                                        append(ffmpegStatus.abiName)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ffmpegStatus.isAvailable) LaserSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefreshFfmpegStatus,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("audio_pro_ffmpeg_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh FFmpeg native library status"
                            )
                        }
                    }

                    // Engine Mode Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = options.engineMode == AudioProEngineMode.AUTO_FFMPEG,
                            onClick = { onUpdateOptions { it.copy(engineMode = AudioProEngineMode.AUTO_FFMPEG) } },
                            leadingIcon = {
                                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    if (ffmpegStatus.backendType == FfmpegBackendType.LIBFFMPEG_SO_BINARY) {
                                        "FFmpeg (libffmpeg.so)"
                                    } else {
                                        "FFmpeg Native (.so)"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("audio_pro_engine_ffmpeg_chip")
                        )
                        FilterChip(
                            selected = options.engineMode == AudioProEngineMode.BUILTIN_KOTLIN_DSP,
                            onClick = { onUpdateOptions { it.copy(engineMode = AudioProEngineMode.BUILTIN_KOTLIN_DSP) } },
                            leadingIcon = {
                                Icon(Icons.Filled.SettingsInputComponent, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Kotlin / MediaCodec DSP") },
                            modifier = Modifier.testTag("audio_pro_engine_kotlin_chip")
                        )
                    }

                    // Collapsible APK .so inspection & codec list
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ffmpegDetailsExpanded = !ffmpegDetailsExpanded }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (ffmpegStatus.bundledSoLibraries.isNotEmpty()) {
                                "APK Native Libraries (${ffmpegStatus.bundledSoLibraries.size} .so installed)"
                            } else {
                                "Native Library Details"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (ffmpegDetailsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle native FFmpeg library details"
                        )
                    }

                    AnimatedVisibility(visible = ffmpegDetailsExpanded) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Bundled .so: ${ffmpegStatus.bundledSoLibraries.joinToString(", ").ifBlank { "None detected on this ABI" }}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "Audio Encoders: ${ffmpegStatus.supportedAudioEncoders.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (ffmpegStatus.nativeLibDir.isNotBlank()) {
                                    Text(
                                        text = "Install Dir: ${ffmpegStatus.nativeLibDir}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (ffmpegStatus.hasLibFfmpegSoBinary) {
                                        "Standalone libffmpeg.so binary detected in APK nativeLibraryDir."
                                    } else {
                                        "Built-in FFmpegKit .so modules (libffmpegkit.so + libavcodec.so + libavformat.so + libavfilter.so + libswresample.so) are bundled inside this APK."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Optional FFmpeg Custom Audio Filter (-af)
                    AnimatedVisibility(visible = options.engineMode == AudioProEngineMode.AUTO_FFMPEG && ffmpegStatus.isAvailable) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { customFilterExpanded = !customFilterExpanded }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "FFmpeg Audio Filter Graph (-af)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                Icon(
                                    imageVector = if (customFilterExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Toggle custom FFmpeg audio filter"
                                )
                            }
                            AnimatedVisibility(visible = customFilterExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AssistChip(
                                            onClick = { onUpdateOptions { it.copy(customFfmpegFilter = "bass=g=4:f=110:w=0.6") } },
                                            label = { Text("Bass Boost") }
                                        )
                                        AssistChip(
                                            onClick = { onUpdateOptions { it.copy(customFfmpegFilter = "equalizer=f=3000:width_type=o:width=1.5:g=3") } },
                                            label = { Text("Vocal Clarity") }
                                        )
                                        AssistChip(
                                            onClick = { onUpdateOptions { it.copy(customFfmpegFilter = "alimiter=limit=0.95:attack=5:release=50") } },
                                            label = { Text("Soft Limiter") }
                                        )
                                        AssistChip(
                                            onClick = { onUpdateOptions { it.copy(customFfmpegFilter = "atempo=1.25") } },
                                            label = { Text("1.25x Tempo") }
                                        )
                                        if (options.customFfmpegFilter.isNotBlank()) {
                                            AssistChip(
                                                onClick = { onUpdateOptions { it.copy(customFfmpegFilter = "") } },
                                                label = { Text("Clear") }
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = options.customFfmpegFilter,
                                        onValueChange = { f -> onUpdateOptions { it.copy(customFfmpegFilter = f) } },
                                        label = { Text("Custom FFmpeg -af filter (optional)") },
                                        placeholder = { Text("e.g. bass=g=3,treble=g=2") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("audio_pro_custom_ffmpeg_filter_input")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Source Audio & Interactive Waveform Inspector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. Source Audio Track",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (sourceMeta != null) {
                            TextButton(
                                onClick = onClearSource,
                                modifier = Modifier.testTag("audio_pro_clear_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.clearButton)
                            }
                        }
                    }

                    Button(
                        onClick = onPickSourceAudio,
                        enabled = !isConverting && !isProbing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("audio_pro_pick_button")
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (sourceMeta == null) "Select Audio File (.mp3, .ogg, .opus, .m4a, .flac, .wav, .wma, .aiff)" else "Change Source Audio")
                    }

                    if (isProbing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (sourceMeta != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FilledIconButton(
                                        onClick = onTogglePreviewPlay,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("audio_pro_play_preview_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlayingPreview) "Pause preview" else "Play preview"
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sourceMeta.filename,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${sourceMeta.codecLabel} • ${sourceMeta.sampleRate} Hz • ${if (sourceMeta.channels == 1) "Mono" else "${sourceMeta.channels}ch"} • ${CapacityCalculator.formatBytes(sourceMeta.fileSizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        val clockText = if (isPlayingPreview || previewPositionMs > 0L) {
                                            "${formatMillisClock(previewPositionMs)} / ${formatMillisClock(sourceMeta.durationMs)} • Tap waveform to seek"
                                        } else {
                                            "Duration: ${formatMillisClock(sourceMeta.durationMs)} • ${sourceMeta.bitsPerSample}-bit"
                                        }
                                        Text(
                                            text = clockText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Interactive Seekable Waveform Bar Visualizer
                                val activeColor = MaterialTheme.colorScheme.primary
                                val inactiveColor = MaterialTheme.colorScheme.outlineVariant
                                val peaks = sourceMeta.waveformPeaks.ifEmpty { List(40) { 0.35f } }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .pointerInput(sourceMeta.filename) {
                                            detectTapGestures { offset ->
                                                if (size.width > 0) {
                                                    onSeekPreview((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                                                }
                                            }
                                        }
                                        .testTag("audio_pro_waveform")
                                ) {
                                    val count = peaks.size.coerceAtLeast(1)
                                    val barGap = 3.dp.toPx()
                                    val barWidth = ((size.width - barGap * (count - 1)) / count).coerceAtLeast(2f)
                                    val centerY = size.height / 2f
                                    peaks.forEachIndexed { idx, amp ->
                                        val frac = idx.toFloat() / count.toFloat()
                                        val isPlayed = frac <= previewProgress && (isPlayingPreview || previewProgress > 0f)
                                        val barColor = if (isPlayed) activeColor else activeColor.copy(alpha = 0.42f)
                                        val barH = (amp.coerceIn(0.08f, 1f) * size.height * 0.88f).coerceAtLeast(4f)
                                        drawRoundRect(
                                            color = if (peaks.isEmpty()) inactiveColor else barColor,
                                            topLeft = Offset(idx * (barWidth + barGap), centerY - barH / 2f),
                                            size = Size(barWidth, barH),
                                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = onAddSourceOrOutputToAudioCd,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("audio_pro_send_to_cd_button")
                                ) {
                                    Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Send Track to Audio CD Workspace")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Studio Presets
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Quick Mastering Presets",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.MP3,
                                        targetSampleRate = 44_100,
                                        bitrateKbps = 320,
                                        stereoChannels = true
                                    )
                                }
                            },
                            leadingIcon = { Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("MP3 320 kbps") },
                            modifier = Modifier.testTag("audio_pro_preset_mp3")
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.OGG,
                                        targetSampleRate = 48_000,
                                        bitrateKbps = 160,
                                        stereoChannels = true
                                    )
                                }
                            },
                            label = { Text("OGG 160 kbps") },
                            modifier = Modifier.testTag("audio_pro_preset_ogg")
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.OPUS,
                                        targetSampleRate = 48_000,
                                        bitrateKbps = 128,
                                        stereoChannels = true
                                    )
                                }
                            },
                            label = { Text("Opus 128 kbps") },
                            modifier = Modifier.testTag("audio_pro_preset_opus")
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.M4A_AAC,
                                        targetSampleRate = 44_100,
                                        bitrateKbps = 256,
                                        stereoChannels = true
                                    )
                                }
                            },
                            label = { Text("M4A 256 kbps") }
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.WAV_16,
                                        targetSampleRate = 44_100,
                                        stereoChannels = true
                                    )
                                }
                            },
                            label = { Text("CD Master (44.1kHz)") }
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.WAV_24,
                                        targetSampleRate = 96_000,
                                        stereoChannels = true,
                                        normalizePeak = true
                                    )
                                }
                            },
                            label = { Text("Hi-Res 24-bit/96kHz") }
                        )
                        AssistChip(
                            onClick = {
                                onUpdateOptions {
                                    it.copy(
                                        outputFormat = AudioProOutputFormat.FLAC,
                                        targetSampleRate = 48_000,
                                        stereoChannels = true
                                    )
                                }
                            },
                            label = { Text("FLAC Archival") }
                        )
                    }
                }
            }
        }

        // 2. Output Format Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "2. Output Format",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    AudioProOutputFormat.entries.forEach { fmt ->
                        val selected = options.outputFormat == fmt
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateOptions { cur -> cur.copy(outputFormat = fmt) }
                                }
                                .testTag("audio_pro_format_${fmt.name.lowercase()}"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onUpdateOptions { cur -> cur.copy(outputFormat = fmt) } }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fmt.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        fmt.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssistChip(
                                    onClick = {},
                                    label = { Text(".${fmt.extension.uppercase()}") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Sample Rate (All Formats), Custom Bitrate (.MP3 / .M4A / .OGG only) & Mastering DSP
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "3. Sample Rate, Bitrate & DSP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    // Sample Rate available for ALL output formats
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sample Rate (All Formats)", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${options.targetSampleRate} Hz",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SAMPLE_RATE_PRESETS.forEach { rate ->
                            val isSelected = !customRateOpen && options.targetSampleRate == rate
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    customRateOpen = false
                                    onUpdateOptions { it.copy(targetSampleRate = rate) }
                                },
                                label = {
                                    val label = when (rate) {
                                        8_000 -> "8 kHz"
                                        16_000 -> "16 kHz"
                                        22_050 -> "22.05 kHz"
                                        32_000 -> "32 kHz"
                                        44_100 -> "44.1 kHz (CD)"
                                        48_000 -> "48 kHz (DVD)"
                                        88_200 -> "88.2 kHz"
                                        96_000 -> "96 kHz (Hi-Res)"
                                        192_000 -> "192 kHz (Studio)"
                                        else -> "${rate} Hz"
                                    }
                                    Text(label)
                                },
                                modifier = Modifier.testTag("audio_pro_rate_$rate")
                            )
                        }
                        FilterChip(
                            selected = customRateOpen,
                            onClick = { customRateOpen = !customRateOpen },
                            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Custom Hz") },
                            modifier = Modifier.testTag("audio_pro_rate_custom_chip")
                        )
                    }

                    AnimatedVisibility(visible = customRateOpen) {
                        OutlinedTextField(
                            value = customRateText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                customRateText = digits
                                digits.toIntOrNull()?.let { hz ->
                                    if (hz >= 8_000) {
                                        onUpdateOptions { it.copy(targetSampleRate = hz.coerceIn(8_000, 192_000)) }
                                    }
                                }
                            },
                            label = { Text("Custom Sample Rate (8000 – 192000 Hz)") },
                            suffix = { Text("Hz") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audio_pro_custom_rate_input")
                        )
                    }

                    if (effectiveRate != options.targetSampleRate) {
                        Text(
                            text = "Note: ${options.outputFormat.label} uses nearest compliant codec rate $effectiveRate Hz.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bitrate ONLY for MP3, M4A, & OGG
                    if (options.outputFormat.supportsBitrate) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${options.outputFormat.extension.uppercase()} Bitrate",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "${effectiveBitrate ?: options.bitrateKbps} kbps",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BITRATE_PRESETS.forEach { kbps ->
                                val isSelected = !customBitrateOpen && options.bitrateKbps == kbps
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        customBitrateOpen = false
                                        onUpdateOptions { it.copy(bitrateKbps = kbps) }
                                    },
                                    label = { Text("$kbps kbps") },
                                    modifier = Modifier.testTag("audio_pro_bitrate_$kbps")
                                )
                            }
                            FilterChip(
                                selected = customBitrateOpen,
                                onClick = { customBitrateOpen = !customBitrateOpen },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Custom kbps") },
                                modifier = Modifier.testTag("audio_pro_bitrate_custom_chip")
                            )
                        }

                        AnimatedVisibility(visible = customBitrateOpen) {
                            val maxKbps = if (options.outputFormat == AudioProOutputFormat.MP3) 320 else 510
                            OutlinedTextField(
                                value = customBitrateText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    customBitrateText = digits
                                    digits.toIntOrNull()?.let { kbps ->
                                        if (kbps >= 16) {
                                            onUpdateOptions { it.copy(bitrateKbps = kbps.coerceIn(16, maxKbps)) }
                                        }
                                    }
                                },
                                label = { Text("Custom Bitrate (16 – $maxKbps kbps)") },
                                suffix = { Text("kbps") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audio_pro_custom_bitrate_input")
                            )
                        }
                    }

                    // Channels (Stereo / Mono)
                    Text("Channels", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = options.stereoChannels,
                            onClick = { onUpdateOptions { it.copy(stereoChannels = true) } },
                            label = { Text("Stereo (2 ch)") },
                            modifier = Modifier.testTag("audio_pro_ch_stereo")
                        )
                        FilterChip(
                            selected = !options.stereoChannels,
                            onClick = { onUpdateOptions { it.copy(stereoChannels = false) } },
                            label = { Text("Mono (1 ch)") },
                            modifier = Modifier.testTag("audio_pro_ch_mono")
                        )
                    }

                    HorizontalDivider()

                    // Manual Preamp Gain (-12 dB .. +12 dB)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sign = if (options.preampGainDb > 0.05f) "+" else ""
                        Text(
                            text = "Preamp Gain: $sign${"%.1f".format(options.preampGainDb)} dB",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (kotlin.math.abs(options.preampGainDb) > 0.1f) {
                            TextButton(onClick = { onUpdateOptions { it.copy(preampGainDb = 0f) } }) {
                                Text("Reset 0 dB")
                            }
                        }
                    }
                    Slider(
                        value = options.preampGainDb,
                        onValueChange = { v ->
                            val snapped = ((v * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)
                            onUpdateOptions { it.copy(preampGainDb = snapped) }
                        },
                        valueRange = -12f..12f,
                        modifier = Modifier.testTag("audio_pro_gain_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Peak Normalize (-0.3 dBFS)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Maximizes track loudness cleanly without clipping distortion.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = options.normalizePeak,
                            onCheckedChange = { on -> onUpdateOptions { it.copy(normalizePeak = on) } },
                            modifier = Modifier.testTag("audio_pro_normalize_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remove DC Offset", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Centers waveform at 0V to eliminate start/end clicks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = options.removeDcOffset,
                            onCheckedChange = { on -> onUpdateOptions { it.copy(removeDcOffset = on) } },
                            modifier = Modifier.testTag("audio_pro_dcoffset_switch")
                        )
                    }

                    // Fade In / Out sliders
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Fade In: ${"%.1f".format(options.fadeInMs / 1000f)} s • Fade Out: ${"%.1f".format(options.fadeOutMs / 1000f)} s",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Slider(
                                value = options.fadeInMs.toFloat(),
                                onValueChange = { v ->
                                    val ms = ((v / 250f).roundToInt() * 250).coerceIn(0, 5000)
                                    onUpdateOptions { it.copy(fadeInMs = ms) }
                                },
                                valueRange = 0f..5000f,
                                modifier = Modifier.weight(1f)
                            )
                            Slider(
                                value = options.fadeOutMs.toFloat(),
                                onValueChange = { v ->
                                    val ms = ((v / 250f).roundToInt() * 250).coerceIn(0, 5000)
                                    onUpdateOptions { it.copy(fadeOutMs = ms) }
                                },
                                valueRange = 0f..5000f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Optional Trim Start / End in seconds
                    var trimStartSec by remember(options.trimStartMs) {
                        mutableStateOf(if (options.trimStartMs > 0L) (options.trimStartMs / 1000L).toString() else "")
                    }
                    var trimEndSec by remember(options.trimEndMs) {
                        mutableStateOf(if (options.trimEndMs > 0L) (options.trimEndMs / 1000L).toString() else "")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = trimStartSec,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(5)
                                trimStartSec = digits
                                val ms = (digits.toLongOrNull() ?: 0L) * 1000L
                                onUpdateOptions { it.copy(trimStartMs = ms) }
                            },
                            label = { Text("Trim Start (sec)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = trimEndSec,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(5)
                                trimEndSec = digits
                                val ms = (digits.toLongOrNull() ?: 0L) * 1000L
                                onUpdateOptions { it.copy(trimEndMs = ms) }
                            },
                            label = { Text("Trim End (sec)") },
                            placeholder = { Text("Full") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Collapsible Embedded Audio Metadata Tags (ID3v2 / VorbisComment / RIFF INFO)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { tagsExpanded = !tagsExpanded }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Embedded Track Metadata (ID3 / Vorbis)", style = MaterialTheme.typography.labelLarge)
                        }
                        Icon(
                            imageVector = if (tagsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle metadata tags"
                        )
                    }
                    AnimatedVisibility(visible = tagsExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = options.tagTitle,
                                onValueChange = { v -> onUpdateOptions { it.copy(tagTitle = v) } },
                                label = { Text("Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = options.tagArtist,
                                    onValueChange = { v -> onUpdateOptions { it.copy(tagArtist = v) } },
                                    label = { Text("Artist") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = options.tagAlbum,
                                    onValueChange = { v -> onUpdateOptions { it.copy(tagAlbum = v) } },
                                    label = { Text("Album") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Progress & Status
        item {
            AnimatedVisibility(visible = isConverting) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = conversionStage.ifBlank { "Converting audio..." },
                            style = MaterialTheme.typography.titleSmall
                        )
                        LinearProgressIndicator(
                            progress = { conversionProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${(conversionProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.contains("fail", true) || msg.contains("error", true)) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        lastReport?.let { rep ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LaserSuccess.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_pro_report_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Conversion Complete • ${rep.outputFilename}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LaserSuccess
                        )
                        val brNote = rep.bitrateKbps?.let { " • $it kbps" }.orEmpty()
                        Text(
                            text = "${rep.outputFormat.label} • ${rep.targetSampleRate} Hz$brNote • ${if (rep.channels == 1) "Mono" else "Stereo"} • ${CapacityCalculator.formatBytes(rep.outputBytes)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        val gainNote = if (kotlin.math.abs(rep.peakNormalizedGainDb) > 0.05f) {
                            val sign = if (rep.peakNormalizedGainDb > 0f) "+" else ""
                            " • Gain $sign${"%.1f".format(rep.peakNormalizedGainDb)} dB"
                        } else ""
                        Text(
                            text = "Duration: ${formatMillisClock(rep.durationMs)} • Elapsed: ${rep.elapsedMs} ms$gainNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Engine: ${rep.engineUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Convert & Save CTA + Estimated Size readout
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sourceMeta != null && estimatedOutputBytes > 0L) {
                    val estRateNote = "$effectiveRate Hz" + (effectiveBitrate?.let { " • $it kbps" } ?: "")
                    Text(
                        text = "Estimated Output: ~${CapacityCalculator.formatBytes(estimatedOutputBytes)} ($estRateNote • ${if (options.stereoChannels) "Stereo" else "Mono"})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                Button(
                    onClick = { onConvertAndSave(options.outputFormat) },
                    enabled = sourceMeta != null && !isConverting && !isProbing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("audio_pro_convert_button")
                ) {
                    Icon(Icons.Filled.Transform, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Convert & Save as ${options.outputFormat.label}")
                }
            }
        }
    }
}

private fun formatMillisClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
