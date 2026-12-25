package com.example.data

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import com.example.R

enum class SwapMediaType {
    PHOTO,
    VIDEO_FRAME
}

enum class SwapFidelity(val label: String, val promptDirective: String) {
    NATURAL(
        label = "Natural",
        promptDirective = "Blend facial features softly and organically with the target face structure so bone structure, skin texture, and natural expression transition seamlessly."
    ),
    BALANCED(
        label = "Balanced",
        promptDirective = "Accurately transfer the identity, eyes, eyebrows, nose, lips, and jawline proportions from the source face while matching the target's exact lighting, shadows, angle, and micro-texture."
    ),
    STRONG(
        label = "Strong ID",
        promptDirective = "Prioritize unmistakable facial identity fidelity from the source person (eyes, brows, nose bridge, mouth, facial contours) while rigorously re-lighting and color-grading the face to sit naturally inside the target scene."
    )
}

enum class BlendPreset(
    val label: String,
    val warmth: Float,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float
) {
    NATURAL("Natural", 0f, 0f, 0f, 1f),
    CINEMA("Cinema", -10f, -4f, 14f, 0.88f),
    GOLDEN("Golden", 22f, 6f, 6f, 1.12f),
    CRISP("Crisp", -4f, 4f, 20f, 1.06f),
    MONO("Mono", 0f, 2f, 22f, 0f)
}

data class BlendSettings(
    val blendOpacity: Float = 1f,
    val warmth: Float = 0f,       // -50..50
    val exposure: Float = 0f,     // -30..30
    val contrast: Float = 0f,     // -30..30
    val saturation: Float = 1f,   // 0..2
    val preset: BlendPreset = BlendPreset.NATURAL
) {
    fun isDefault(): Boolean =
        blendOpacity >= 0.99f &&
            warmth == 0f &&
            exposure == 0f &&
            contrast == 0f &&
            kotlin.math.abs(saturation - 1f) < 0.01f &&
            preset == BlendPreset.NATURAL
}

data class MatchAnalysis(
    val compatibilityScore: Int,
    val poseMatch: String,
    val lightingMatch: String,
    val recommendedWarmth: Float,
    val recommendedExposure: Float,
    val recommendedContrast: Float,
    val tip: String
)

data class StudioSample(
    val id: String,
    val label: String,
    @param:DrawableRes val drawableRes: Int,
    val isSource: Boolean
)

object StudioSamples {
    val sourceHeadshot = StudioSample(
        id = "sample_source",
        label = "Neutral Face",
        drawableRes = R.drawable.img_source_sample,
        isSource = true
    )

    val editorialTarget = StudioSample(
        id = "sample_editorial",
        label = "Studio Blazer",
        drawableRes = R.drawable.img_template_editorial,
        isSource = false
    )

    val neonTarget = StudioSample(
        id = "sample_neon",
        label = "Neon Night",
        drawableRes = R.drawable.img_template_neon,
        isSource = false
    )

    val targets = listOf(editorialTarget, neonTarget)
}

data class VideoMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRateFps: Float
)

data class VideoFrameSlot(
    val index: Int,
    val timestampMs: Long,
    val originalBitmap: Bitmap,
    val swappedBitmap: Bitmap? = null,
    val isSwapping: Boolean = false,
    val error: String? = null
)

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data class Loading(val statusMessage: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}
