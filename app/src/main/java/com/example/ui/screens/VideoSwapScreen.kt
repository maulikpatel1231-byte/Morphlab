package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BurstMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BlendPreset
import com.example.data.BlendSettings
import com.example.ui.components.BeforeAfterCompareCanvas
import com.example.ui.components.RealTimeBlendPanel
import com.example.ui.components.ScanningOverlay
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.EmeraldMatch
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.VideoStudioState
import kotlinx.coroutines.delay

@Composable
fun VideoSwapScreen(
    sourceBitmap: Bitmap?,
    sourceLabel: String,
    state: VideoStudioState,
    aiWatermarkEnabled: Boolean,
    onPickSource: (android.net.Uri) -> Unit,
    onPickVideo: (android.net.Uri) -> Unit,
    onSelectFrame: (Int) -> Unit,
    onTogglePlayPreview: (Boolean) -> Unit,
    onSwapSingleFrame: (Int) -> Unit,
    onSwapAllKeyframes: () -> Unit,
    onBlendChange: (BlendSettings) -> Unit,
    onPresetSelect: (BlendPreset) -> Unit,
    onExportFrame: (Boolean) -> Unit,
    onExportReelSheet: (Boolean) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val sourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickSource) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickVideo) }

    // Animated playback cycling across extracted/swapped keyframes
    LaunchedEffect(state.isPlayingPreview, state.frames.size) {
        if (state.isPlayingPreview && state.frames.size >= 2) {
            while (true) {
                delay(650L)
                val next = (state.selectedFrameIndex + 1) % state.frames.size
                onSelectFrame(next)
            }
        }
    }

    val activeFrame = state.frames.getOrNull(state.selectedFrameIndex)
    val swappedCount = state.frames.count { it.swappedBitmap != null }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Source Face + Video Picker Compact Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactPickerPill(
                    title = sourceLabel.ifBlank { "Source Face" },
                    subtitle = if (sourceBitmap != null) "Ready" else "Tap to pick",
                    thumbnail = sourceBitmap,
                    icon = Icons.Rounded.PersonAdd,
                    accentColor = LuminousCyan,
                    onClick = {
                        sourcePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_source_picker")
                )
                CompactPickerPill(
                    title = if (state.videoUri != null) "Video Loaded" else "Pick Video",
                    subtitle = state.metadata?.let {
                        "${formatDuration(it.durationMs)} • ${it.width}×${it.height}"
                    } ?: "MP4 / clip",
                    thumbnail = activeFrame?.originalBitmap,
                    icon = Icons.Rounded.VideoLibrary,
                    accentColor = ElectricIris,
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_file_picker")
                )
            }

            if (state.isExtracting) {
                Surface(
                    color = GraphiteElevated,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = LuminousCyan)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Extracting keyframes from video…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else if (state.frames.isEmpty()) {
                // Friendly Empty State
                Surface(
                    color = GraphiteElevated,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                        .clickable {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = ElectricIris.copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = null,
                                    tint = LuminousCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Video Keyframe Swap",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Select any clip to extract real keyframes, swap faces with temporal lighting lock, preview playback, and export crisp reels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIris),
                            modifier = Modifier.testTag("video_empty_pick_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select Video", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else if (activeFrame != null) {
                // Metadata Chips
                state.metadata?.let { meta ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetaBadge("DURATION", formatDuration(meta.durationMs), Modifier.weight(1f))
                        MetaBadge("RES", "${meta.width}×${meta.height}", Modifier.weight(1f))
                        MetaBadge("SWAPPED", "$swappedCount/${state.frames.size}", Modifier.weight(1f))
                    }
                }

                // Active Video Frame Preview Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 4.6f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                ) {
                    if (activeFrame.swappedBitmap != null) {
                        BeforeAfterCompareCanvas(
                            originalBitmap = activeFrame.originalBitmap,
                            swappedBitmap = activeFrame.swappedBitmap,
                            blendSettings = state.blendSettings,
                            showWatermarkPreview = aiWatermarkEnabled,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            bitmap = activeFrame.originalBitmap.asImageBitmap(),
                            contentDescription = "Video frame ${activeFrame.index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "FRAME ${activeFrame.index + 1} • ${formatDuration(activeFrame.timestampMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (activeFrame.isSwapping) {
                        ScanningOverlay(
                            statusMessage = state.batchProgressLabel.ifBlank { "Swapping frame ${activeFrame.index + 1}…" },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Play/Pause Preview Floating Button
                    if (!activeFrame.isSwapping && state.frames.size >= 2) {
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.8f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                                .size(48.dp)
                                .border(1.dp, LuminousCyan.copy(alpha = 0.5f), CircleShape)
                                .clip(CircleShape)
                                .clickable { onTogglePlayPreview(!state.isPlayingPreview) }
                                .testTag("video_play_preview_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isPlayingPreview) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or pause keyframe preview",
                                    tint = LuminousCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                // Frame error banner if applicable
                activeFrame.error?.let { err ->
                    InlineErrorBanner(
                        message = "Frame ${activeFrame.index + 1}: $err",
                        onRetry = { onSwapSingleFrame(activeFrame.index) }
                    )
                }

                // Keyframe Timeline Strip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Keyframe Timeline",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.isBatchSwapping && state.batchProgressLabel.isNotBlank()) {
                            Text(
                                text = state.batchProgressLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousCyan
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.frames.forEach { slot ->
                            val selected = slot.index == state.selectedFrameIndex
                            val thumb = slot.swappedBitmap ?: slot.originalBitmap
                            Surface(
                                color = GraphiteElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .width(86.dp)
                                    .aspectRatio(3f / 3.8f)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = when {
                                            selected -> LuminousCyan
                                            slot.swappedBitmap != null -> EmeraldMatch.copy(alpha = 0.7f)
                                            else -> HairlineBorder
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onTogglePlayPreview(false)
                                        onSelectFrame(slot.index)
                                    }
                                    .testTag("video_frame_thumb_${slot.index}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Keyframe ${slot.index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (slot.swappedBitmap != null) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Swapped",
                                            tint = EmeraldMatch,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    Surface(
                                        color = ObsidianBg.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(slot.timestampMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Swap Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSwapSingleFrame(activeFrame.index) },
                        enabled = sourceBitmap != null && !activeFrame.isSwapping && !state.isBatchSwapping,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("video_swap_single_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LuminousCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Frame ${activeFrame.index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onSwapAllKeyframes,
                        enabled = sourceBitmap != null && !state.isBatchSwapping,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricIris),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("video_swap_all_button")
                    ) {
                        if (state.isBatchSwapping) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Swapping…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.BurstMode,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Swap All (${state.frames.size})", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Real-time Blend Controls & Export when at least 1 frame swapped
                if (swappedCount > 0) {
                    RealTimeBlendPanel(
                        blendSettings = state.blendSettings,
                        onSettingsChange = onBlendChange,
                        onPresetSelect = onPresetSelect
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportFrame(true) },
                            enabled = activeFrame.swappedBitmap != null && !state.isExporting,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Frame", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        Button(
                            onClick = { onExportFrame(false) },
                            enabled = activeFrame.swappedBitmap != null && !state.isExporting,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LuminousCyan,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Frame", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }

                    if (swappedCount >= 2) {
                        OutlinedButton(
                            onClick = { onExportReelSheet(false) },
                            enabled = !state.isExporting,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_reel_grid_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = LuminousCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Save Multi-Frame Reel Grid ($swappedCount)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CompactPickerPill(
    title: String,
    subtitle: String,
    thumbnail: Bitmap?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, if (thumbnail != null) accentColor.copy(alpha = 0.6f) else HairlineBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MetaBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = GraphiteHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return if (min > 0) "${min}:${sec.toString().padStart(2, '0')}" else "${sec}s"
}
