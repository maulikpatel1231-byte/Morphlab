package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AiTaskState
import com.example.data.BlendPreset
import com.example.data.BlendSettings
import com.example.data.StudioSample
import com.example.data.StudioSamples
import com.example.data.SwapFidelity
import com.example.ui.components.BeforeAfterCompareCanvas
import com.example.ui.components.CompatibilityResultCard
import com.example.ui.components.RealTimeBlendPanel
import com.example.ui.components.ScanningOverlay
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.PhotoStudioState

@Composable
fun PhotoSwapScreen(
    state: PhotoStudioState,
    aiWatermarkEnabled: Boolean,
    onPickSource: (android.net.Uri) -> Unit,
    onPickTarget: (android.net.Uri) -> Unit,
    onSelectSample: (StudioSample) -> Unit,
    onSwapSlots: () -> Unit,
    onFidelityChange: (SwapFidelity) -> Unit,
    onLightingMatchChange: (Boolean) -> Unit,
    onExpressionLockChange: (Boolean) -> Unit,
    onWatermarkToggle: (Boolean) -> Unit,
    onAnalyzeMatch: () -> Unit,
    onRunSwap: () -> Unit,
    onBlendChange: (BlendSettings) -> Unit,
    onPresetSelect: (BlendPreset) -> Unit,
    onResetResult: () -> Unit,
    onSaveExport: () -> Unit,
    onShareExport: () -> Unit,
    onOpenLiveCamera: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val sourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickSource) }

    val targetPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickTarget) }

    val isSwapping = state.swapState is AiTaskState.Loading
    val isAnalyzing = state.analysisState is AiTaskState.Loading
    val canRun = state.sourceBitmap != null && state.targetBitmap != null && !isSwapping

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
            // Hero Banner (shown prominently before a result is displayed)
            if (state.swappedBitmap == null && !isSwapping) {
                StudioHeroBanner(
                    onPickPhotos = {
                        sourcePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenLive = onOpenLiveCamera
                )
            }

            // Dual Face Slot Selector (Source -> Target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MediaSlotCard(
                    label = stringResource(R.string.slot_source_label),
                    hint = stringResource(R.string.slot_source_hint),
                    bitmap = state.sourceBitmap,
                    badge = state.sourceLabel.ifBlank { null },
                    accentColor = LuminousCyan,
                    onClick = {
                        sourcePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("source_slot_card")
                )

                Surface(
                    color = GraphiteHigh,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, HairlineBorder, CircleShape)
                        .clip(CircleShape)
                        .clickable(enabled = state.sourceBitmap != null || state.targetBitmap != null) {
                            onSwapSlots()
                        }
                        .testTag("swap_slots_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap source and target photos",
                            tint = LuminousCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                MediaSlotCard(
                    label = stringResource(R.string.slot_target_label),
                    hint = stringResource(R.string.slot_target_hint),
                    bitmap = state.targetBitmap,
                    badge = state.targetLabel.ifBlank { null },
                    accentColor = ElectricIris,
                    onClick = {
                        targetPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_slot_card")
                )
            }

            // Quick Studio Samples Strip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.quick_samples_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SampleChipCard(
                        sample = StudioSamples.sourceHeadshot,
                        badge = "SOURCE",
                        accentColor = LuminousCyan,
                        onClick = { onSelectSample(StudioSamples.sourceHeadshot) }
                    )
                    StudioSamples.targets.forEach { target ->
                        SampleChipCard(
                            sample = target,
                            badge = "TARGET",
                            accentColor = ElectricIris,
                            onClick = { onSelectSample(target) }
                        )
                    }
                }
            }

            // Fidelity & Natural Blending Options
            Surface(
                color = GraphiteElevated,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Blend Fidelity",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwapFidelity.entries.forEach { mode ->
                            val selected = state.fidelity == mode
                            Surface(
                                color = if (selected) ElectricIris.copy(alpha = 0.25f) else GraphiteHigh,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        1.dp,
                                        if (selected) LuminousCyan.copy(alpha = 0.7f) else HairlineBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onFidelityChange(mode) }
                                    .testTag("fidelity_${mode.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) LuminousCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = LuminousCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.toggle_lighting_match),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = state.lightingMatch,
                            onCheckedChange = onLightingMatchChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = LuminousCyan
                            ),
                            modifier = Modifier.testTag("lighting_match_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FaceRetouchingNatural,
                                contentDescription = null,
                                tint = ElectricIris,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.toggle_expression_lock),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = state.expressionLock,
                            onCheckedChange = onExpressionLockChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = ElectricIris
                            ),
                            modifier = Modifier.testTag("expression_lock_switch")
                        )
                    }
                }
            }

            // Primary Action Row: Analyze Match + Swap Face (HD)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onAnalyzeMatch,
                    enabled = canRun && !isAnalyzing,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .weight(0.42f)
                        .testTag("analyze_match_button")
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = LuminousCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = LuminousCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Analyze",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onRunSwap,
                    enabled = canRun,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricIris,
                        contentColor = Color.White,
                        disabledContainerColor = GraphiteHigh,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .weight(0.58f)
                        .testTag("swap_face_hd_button")
                ) {
                    if (isSwapping) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Swapping…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_swap_hd),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }

            // AI Compatibility Analysis Output
            when (val analysis = state.analysisState) {
                is AiTaskState.Success -> {
                    CompatibilityResultCard(analysis = analysis.data)
                }
                is AiTaskState.Error -> {
                    InlineErrorBanner(message = analysis.message, onRetry = onAnalyzeMatch)
                }
                else -> Unit
            }

            // Swap Error Banner
            if (state.swapState is AiTaskState.Error) {
                InlineErrorBanner(message = state.swapState.message, onRetry = onRunSwap)
            }

            // Live Result Preview & Scanning Overlay
            AnimatedVisibility(
                visible = isSwapping || state.swappedBitmap != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSwapping) "Synthesizing Result" else "Compare Result",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.swappedBitmap != null && !isSwapping) {
                            IconButton(
                                onClick = onResetResult,
                                modifier = Modifier.testTag("clear_result_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear result",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        val previewBase = state.swappedBitmap ?: state.targetBitmap
                        if (state.swappedBitmap != null) {
                            BeforeAfterCompareCanvas(
                                originalBitmap = state.targetBitmap,
                                swappedBitmap = state.swappedBitmap,
                                blendSettings = state.blendSettings,
                                showWatermarkPreview = aiWatermarkEnabled,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (previewBase != null) {
                            Image(
                                bitmap = previewBase.asImageBitmap(),
                                contentDescription = "Target photo being swapped",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (state.swapState is AiTaskState.Loading) {
                            ScanningOverlay(
                                statusMessage = state.swapState.statusMessage,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    if (state.swappedBitmap != null && !isSwapping) {
                        // Real-time GPU blending controls
                        RealTimeBlendPanel(
                            blendSettings = state.blendSettings,
                            onSettingsChange = onBlendChange,
                            onPresetSelect = onPresetSelect
                        )

                        // Watermark toggle + Save/Share actions
                        Surface(
                            color = GraphiteElevated,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.toggle_ai_watermark),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = aiWatermarkEnabled,
                                    onCheckedChange = onWatermarkToggle,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianBg,
                                        checkedTrackColor = LuminousCyan
                                    ),
                                    modifier = Modifier.testTag("watermark_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onShareExport,
                                enabled = !state.isExporting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("share_swap_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share", style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = onSaveExport,
                                enabled = !state.isExporting,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LuminousCyan,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("save_swap_button")
                            ) {
                                if (state.isExporting) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = ObsidianBg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Save HD", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StudioHeroBanner(
    onPickPhotos: () -> Unit,
    onOpenLive: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_studio)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_hero_studio,
            contentDescription = "MorphLab studio banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = 0.94f),
                            ObsidianBg.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.72f)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = LuminousCyan.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(1.dp, LuminousCyan.copy(alpha = 0.45f), RoundedCornerShape(50))
            ) {
                Text(
                    text = stringResource(R.string.brand_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = LuminousCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.hero_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 2
            )
            Text(
                text = stringResource(R.string.hero_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ElectricIris,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onPickPhotos)
                        .testTag("hero_pick_button")
                ) {
                    Text(
                        text = stringResource(R.string.hero_cta_photo),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
                Surface(
                    color = GraphiteHigh.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenLive)
                        .testTag("hero_live_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = LuminousCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Live",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaSlotCard(
    label: String,
    hint: String,
    bitmap: android.graphics.Bitmap?,
    badge: String?,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .aspectRatio(3f / 3.8f)
            .border(
                width = if (bitmap != null) 1.5.dp else 1.dp,
                color = if (bitmap != null) accentColor.copy(alpha = 0.7f) else HairlineBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.88f))
                            )
                        )
                        .padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = badge ?: label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = label,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SampleChipCard(
    sample: StudioSample,
    badge: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(sample.drawableRes)
    } else {
        null
    }

    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(116.dp)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("sample_${sample.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            ) {
                AsyncImage(
                    model = sample.drawableRes,
                    contentDescription = sample.label,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = ObsidianBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = sample.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun InlineErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CoralContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CoralError.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = CoralError,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                Surface(
                    color = CoralError.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onRetry)
                ) {
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralError,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
