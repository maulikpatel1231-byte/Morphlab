package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.BitmapProcessor
import com.example.data.BlendPreset
import com.example.data.BlendSettings
import com.example.data.MatchAnalysis
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.EmeraldMatch
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.ObsidianBg
import kotlin.math.roundToInt

/**
 * Interactive GPU-accelerated Before/After comparison canvas with live real-time ColorMatrix blending.
 */
@Composable
fun BeforeAfterCompareCanvas(
    originalBitmap: Bitmap?,
    swappedBitmap: Bitmap,
    blendSettings: BlendSettings,
    showWatermarkPreview: Boolean,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var containerWidthPx by remember { mutableFloatStateOf(1f) }

    val colorFilter = remember(
        blendSettings.warmth,
        blendSettings.exposure,
        blendSettings.contrast,
        blendSettings.saturation
    ) {
        val nativeMatrix = BitmapProcessor.buildColorMatrix(blendSettings)
        ColorFilter.colorMatrix(ColorMatrix(nativeMatrix.array))
    }

    val swappedImageBitmap = remember(swappedBitmap) { swappedBitmap.asImageBitmap() }
    val originalImageBitmap = remember(originalBitmap) { originalBitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
            .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    splitFraction = (change.position.x / containerWidthPx).coerceIn(0.04f, 0.96f)
                }
            }
            .testTag("before_after_canvas")
            .semantics { contentDescription = "Drag horizontally to compare original and swapped face" }
    ) {
        // Base original photo (also visible beneath semi-transparent blend opacity)
        if (originalImageBitmap != null) {
            Image(
                bitmap = originalImageBitmap,
                contentDescription = "Original portrait",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Swapped photo clipped to right side of divider (or full if no original)
        val clipStart = if (originalImageBitmap != null) splitFraction else 0f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(left = size.width * clipStart) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            Image(
                bitmap = swappedImageBitmap,
                contentDescription = "Swapped blended portrait",
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(blendSettings.blendOpacity.coerceIn(0f, 1f))
            )
        }

        // Subtle labels
        if (originalImageBitmap != null) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "BEFORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Surface(
            color = ElectricIris.copy(alpha = 0.85f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Text(
                text = "AFTER • ${(blendSettings.blendOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        if (showWatermarkPreview) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.65f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Text(
                    text = "MorphLab AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        // Interactive vertical handle
        if (originalImageBitmap != null) {
            val handleOffsetPx = (containerWidthPx * splitFraction).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(handleOffsetPx - 1, 0) }
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(LuminousCyan, Color.White, ElectricIris)
                        )
                    )
            )
            Surface(
                color = GraphiteHigh,
                shape = CircleShape,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(handleOffsetPx - 20.dp.roundToPx(), 0) }
                    .size(40.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = "Drag divider",
                        tint = LuminousCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Animated scanning overlay displayed while AI synthesizes a photorealistic face swap.
 */
@Composable
fun ScanningOverlay(
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Box(
        modifier = modifier
            .background(ObsidianBg.copy(alpha = 0.78f))
            .semantics { contentDescription = statusMessage },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height * scanProgress
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        LuminousCyan.copy(alpha = glowAlpha * 0.45f),
                        ElectricIris.copy(alpha = glowAlpha * 0.65f),
                        Color.Transparent
                    ),
                    startY = y - 80f,
                    endY = y + 80f
                )
            )
            drawLine(
                color = LuminousCyan,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 4f
            )
        }

        Surface(
            color = GraphiteElevated.copy(alpha = 0.94f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .border(1.dp, ElectricIris.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .padding(horizontal = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = LuminousCyan,
                    trackColor = HairlineBorder,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "AI synthesis typically takes 20–60s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Real-time GPU blending & lighting adjustment panel with preset chips and precision sliders.
 */
@Composable
fun RealTimeBlendPanel(
    blendSettings: BlendSettings,
    onSettingsChange: (BlendSettings) -> Unit,
    onPresetSelect: (BlendPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = LuminousCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Real-Time Blending",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!blendSettings.isDefault()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSettingsChange(BlendSettings()) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("blend_reset_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset blending",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Preset chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BlendPreset.entries.forEach { preset ->
                    val selected = blendSettings.preset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onPresetSelect(preset) },
                        label = {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricIris.copy(alpha = 0.24f),
                            selectedLabelColor = LuminousCyan,
                            containerColor = GraphiteHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = LuminousCyan.copy(alpha = 0.65f),
                            borderColor = HairlineBorder
                        ),
                        modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                    )
                }
            }

            BlendSliderRow(
                label = "Blend",
                value = blendSettings.blendOpacity,
                valueRange = 0f..1f,
                displayValue = "${(blendSettings.blendOpacity * 100).roundToInt()}%",
                accentColor = ElectricIris,
                onValueChange = { onSettingsChange(blendSettings.copy(blendOpacity = it)) }
            )
            BlendSliderRow(
                label = "Warmth",
                value = blendSettings.warmth,
                valueRange = -50f..50f,
                displayValue = "${if (blendSettings.warmth > 0) "+" else ""}${blendSettings.warmth.roundToInt()}",
                accentColor = AmberWarn,
                onValueChange = { onSettingsChange(blendSettings.copy(warmth = it, preset = BlendPreset.NATURAL)) }
            )
            BlendSliderRow(
                label = "Light",
                value = blendSettings.exposure,
                valueRange = -30f..30f,
                displayValue = "${if (blendSettings.exposure > 0) "+" else ""}${blendSettings.exposure.roundToInt()}",
                accentColor = LuminousCyan,
                onValueChange = { onSettingsChange(blendSettings.copy(exposure = it, preset = BlendPreset.NATURAL)) }
            )
            BlendSliderRow(
                label = "Contrast",
                value = blendSettings.contrast,
                valueRange = -30f..30f,
                displayValue = "${if (blendSettings.contrast > 0) "+" else ""}${blendSettings.contrast.roundToInt()}",
                accentColor = ElectricIris,
                onValueChange = { onSettingsChange(blendSettings.copy(contrast = it, preset = BlendPreset.NATURAL)) }
            )
            BlendSliderRow(
                label = "Color",
                value = blendSettings.saturation,
                valueRange = 0f..2f,
                displayValue = "${(blendSettings.saturation * 100).roundToInt()}%",
                accentColor = EmeraldMatch,
                onValueChange = { onSettingsChange(blendSettings.copy(saturation = it, preset = BlendPreset.NATURAL)) }
            )
        }
    }
}

@Composable
private fun BlendSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = HairlineBorder
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Displays AI-computed pose & lighting compatibility feedback from gemini-4-hydrogen.
 */
@Composable
fun CompatibilityResultCard(
    analysis: MatchAnalysis,
    modifier: Modifier = Modifier
) {
    val scoreColor = when {
        analysis.compatibilityScore >= 80 -> EmeraldMatch
        analysis.compatibilityScore >= 60 -> AmberWarn
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, scoreColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = scoreColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "AI Blend Match",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = scoreColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${analysis.compatibilityScore}% MATCH",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = scoreColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill("POSE", analysis.poseMatch, Modifier.weight(1f))
                MetricPill("LIGHT", analysis.lightingMatch, Modifier.weight(1f))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LuminousCyan,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Text(
                    text = analysis.tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = GraphiteHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
