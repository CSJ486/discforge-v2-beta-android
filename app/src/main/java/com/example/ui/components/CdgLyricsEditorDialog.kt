package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.CdgLyricsEngine
import com.example.model.AudioTrackMetadata
import com.example.model.CdgPalettePreset
import com.example.ui.theme.ApplyWindowBackdropBlur
import kotlinx.coroutines.delay

@Composable
fun CdgLyricsEditorDialog(
    trackFilename: String,
    trackDurationMs: Long,
    initial: AudioTrackMetadata,
    importedLyricsEvent: Pair<String, String>?, // filename to raw text
    onConsumeImportedLyrics: () -> Unit,
    onRequestImportLrcOrTxt: () -> Unit,
    onExportCdgFile: (suggestedName: String, cdgBytes: ByteArray) -> Unit,
    onExportLrcFile: (suggestedName: String, lrcText: String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (AudioTrackMetadata) -> Unit
) {
    val safeDurationMs = trackDurationMs.coerceAtLeast(15_000L)
    var cdgEnabled by remember(initial) { mutableStateOf(initial.cdgEnabled || initial.cdgLyricsText.isNotBlank()) }
    var lyricsText by remember(initial) { mutableStateOf(initial.cdgLyricsText) }
    var lyricsFilename by remember(initial) { mutableStateOf(initial.cdgLyricsFilename) }
    var palette by remember(initial) { mutableStateOf(initial.cdgPalette) }

    LaunchedEffect(importedLyricsEvent) {
        if (importedLyricsEvent != null) {
            lyricsFilename = importedLyricsEvent.first
            lyricsText = importedLyricsEvent.second
            cdgEnabled = true
            onConsumeImportedLyrics()
        }
    }

    val trackTitle = initial.title.ifBlank { trackFilename.substringBeforeLast('.') }
    val trackArtist = initial.performer

    val parsed = remember(lyricsText, safeDurationMs) {
        CdgLyricsEngine.parseLyrics(lyricsText, safeDurationMs)
    }

    val cdgBytes = remember(lyricsText, trackTitle, trackArtist, safeDurationMs, palette) {
        CdgLyricsEngine.generateCdgFileBytes(
            rawLyricsText = lyricsText,
            trackTitle = trackTitle,
            artist = trackArtist,
            durationMs = safeDurationMs,
            palette = palette
        )
    }

    val previewMaxMs = remember(cdgBytes, safeDurationMs) {
        ((cdgBytes.size / CdgLyricsEngine.CDG_PACKET_SIZE) * 1000L / CdgLyricsEngine.CDG_PACKETS_PER_SECOND)
            .coerceAtLeast(safeDurationMs)
    }

    var previewTimeMs by remember { mutableLongStateOf(1_600L) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    LaunchedEffect(isPlayingPreview, previewMaxMs) {
        while (isPlayingPreview) {
            delay(120L)
            val next = previewTimeMs + 120L
            if (next >= previewMaxMs) {
                previewTimeMs = 0L
                isPlayingPreview = false
            } else {
                previewTimeMs = next
            }
        }
    }

    val backingBitmap = remember {
        Bitmap.createBitmap(
            CdgLyricsEngine.CDG_SCREEN_WIDTH,
            CdgLyricsEngine.CDG_SCREEN_HEIGHT,
            Bitmap.Config.ARGB_8888
        )
    }
    val previewImageBitmap = remember(cdgBytes, previewTimeMs) {
        val pixels = CdgLyricsEngine.renderCdgScreenAtTime(cdgBytes, previewTimeMs)
        backingBitmap.setPixels(
            pixels,
            0,
            CdgLyricsEngine.CDG_SCREEN_WIDTH,
            0,
            0,
            CdgLyricsEngine.CDG_SCREEN_WIDTH,
            CdgLyricsEngine.CDG_SCREEN_HEIGHT
        )
        backingBitmap.asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyWindowBackdropBlur()
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
                .testTag("cdg_lyrics_editor_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CD Graphics (CD+G) & Lyrics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$trackTitle • ${parsed.lines.size} lyric lines (${if (parsed.isSyncedLrc) "Synced .LRC" else "Timed .TXT"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Switch(
                        checked = cdgEnabled,
                        onCheckedChange = { cdgEnabled = it },
                        modifier = Modifier.testTag("cdg_enable_switch")
                    )
                }

                HorizontalDivider()

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Authentic 300x216 CD+G Live Display Canvas
                    Text("Live CD+G Display Preview (300×216 Subcode Frame)", style = MaterialTheme.typography.labelLarge)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(CdgLyricsEngine.CDG_SCREEN_WIDTH.toFloat() / CdgLyricsEngine.CDG_SCREEN_HEIGHT.toFloat())
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .testTag("cdg_preview_canvas")
                    ) {
                        Image(
                            bitmap = previewImageBitmap,
                            contentDescription = "CD+G karaoke frame preview",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Preview Playback & Scrub Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { isPlayingPreview = !isPlayingPreview },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cdg_preview_play_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingPreview) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlayingPreview) "Pause CD+G preview" else "Play CD+G preview"
                            )
                        }
                        Slider(
                            value = previewTimeMs.toFloat(),
                            onValueChange = { previewTimeMs = it.toLong().coerceIn(0L, previewMaxMs) },
                            valueRange = 0f..previewMaxMs.toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = CdgLyricsEngine.formatLrcTimestamp(previewTimeMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // CD+G Color Theme Presets
                    Text("CD+G Palette Theme", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CdgPalettePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = palette == preset,
                                onClick = { palette = preset },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("cdg_palette_${preset.name.lowercase()}")
                            )
                        }
                    }

                    // Import / Auto-Timestamp / Sample Tools
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onRequestImportLrcOrTxt,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cdg_import_lyrics_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .LRC / .TXT")
                        }
                        OutlinedButton(
                            onClick = {
                                lyricsText = CdgLyricsEngine.convertTxtToLrc(
                                    rawText = lyricsText,
                                    trackTitle = trackTitle,
                                    artist = trackArtist,
                                    durationMs = safeDurationMs
                                )
                            },
                            enabled = lyricsText.isNotBlank(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cdg_auto_timestamp_button")
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TXT → LRC")
                        }
                        OutlinedButton(
                            onClick = {
                                lyricsText = buildString {
                                    appendLine("[ti:$trackTitle]")
                                    if (trackArtist.isNotBlank()) appendLine("[ar:$trackArtist]")
                                    appendLine("[00:02.00] Music intro begins...")
                                    appendLine("[00:06.00] Sing along with CD+G graphics")
                                    appendLine("[00:11.50] Synced lyrics in .LRC format")
                                    appendLine("[00:17.00] Red Book R-W subchannel ready")
                                }
                                cdgEnabled = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Sample LRC")
                        }
                    }

                    if (lyricsFilename.isNotBlank()) {
                        Text(
                            text = "Imported file: $lyricsFilename",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = lyricsText,
                        onValueChange = {
                            lyricsText = it
                            if (it.isNotBlank() && !cdgEnabled) cdgEnabled = true
                        },
                        label = { Text("Lyrics Script (.lrc timestamps or plain .txt lines)") },
                        placeholder = { Text("[00:05.00] First lyric line\n[00:10.50] Second lyric line\nOr paste plain .txt lyrics...") },
                        minLines = 7,
                        maxLines = 12,
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cdg_lyrics_text_input")
                    )

                    // Direct Export Buttons (.CDG & .LRC)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val safeStem = trackTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "track" }
                        OutlinedButton(
                            onClick = { onExportCdgFile("$safeStem.cdg", cdgBytes) },
                            enabled = lyricsText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cdg_export_cdg_button")
                        ) {
                            Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .CDG")
                        }
                        OutlinedButton(
                            onClick = {
                                val lrcOut = CdgLyricsEngine.convertTxtToLrc(
                                    rawText = lyricsText,
                                    trackTitle = trackTitle,
                                    artist = trackArtist,
                                    durationMs = safeDurationMs
                                )
                                onExportLrcFile("$safeStem.lrc", lrcOut)
                            },
                            enabled = lyricsText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cdg_export_lrc_button")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .LRC")
                        }
                    }

                    Text(
                        text = "Tip: Tracks with CD+G enabled encode Red Book P-W (RW_RAW) subcode graphics in 2448-byte BIN/CUE/CHD/TOC sectors for emulators AND auto-sync .cdg/.lrc/.txt inside EXTRAS_DATA/CDG_LYRICS/.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    cdgLyricsText = lyricsText,
                                    cdgLyricsFilename = lyricsFilename,
                                    cdgEnabled = cdgEnabled && lyricsText.isNotBlank(),
                                    cdgPalette = palette
                                )
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cdg_save_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Lyrics & CD+G")
                    }
                }
            }
        }
    }
}
