package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.BitmapProcessor
import com.example.data.MatchAnalysis
import com.example.data.SwapFidelity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FaceSwapAiService"
private const val PRIMARY_ANALYSIS_TIMEOUT_MS = 25_000L
private const val FALLBACK_ANALYSIS_TIMEOUT_MS = 35_000L
private const val IMAGE_SWAP_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Firebase AI Logic service powering photorealistic face swaps via gemini-nano-banana-2.1
 * and pose/lighting compatibility analysis via gemini-4-hydrogen (with gemini-3.5-flash-lite failover).
 */
class FaceSwapAiService {

    private val matchSchema = Schema.obj(
        properties = mapOf(
            "compatibilityScore" to Schema.integer(description = "Overall blend realism score from 0 to 100"),
            "poseMatch" to Schema.string(description = "Short 1-2 word pose assessment e.g. Excellent, Slight Tilt, Side Angle"),
            "lightingMatch" to Schema.string(description = "Short 1-2 word lighting match e.g. Balanced, Warm Shift, High Contrast"),
            "recommendedWarmth" to Schema.double(description = "Suggested warmth adjustment between -30 and 30"),
            "recommendedExposure" to Schema.double(description = "Suggested exposure adjustment between -20 and 20"),
            "recommendedContrast" to Schema.double(description = "Suggested contrast adjustment between -20 and 20"),
            "tip" to Schema.string(description = "One short practical tip to make the blended face swap look photorealistic")
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = matchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageSwapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun analyzeCompatibility(
        sourceBitmap: Bitmap,
        targetBitmap: Bitmap
    ): MatchAnalysis {
        val safeSource = BitmapProcessor.scaleDownIfNeeded(sourceBitmap, 768)
        val safeTarget = BitmapProcessor.scaleDownIfNeeded(targetBitmap, 768)

        val prompt = content {
            text(
                "You are a VFX compositing and portrait lighting specialist. " +
                    "Image 1 is the SOURCE face. Image 2 is the TARGET photo/frame. " +
                    "Evaluate how cleanly the source face can be swapped onto the main person in the target image. " +
                    "Return JSON with compatibilityScore (0-100), poseMatch, lightingMatch, " +
                    "recommendedWarmth (-30 to 30), recommendedExposure (-20 to 20), " +
                    "recommendedContrast (-20 to 20), and one concise blending tip."
            )
            image(safeSource)
            image(safeTarget)
        }

        val rawJson = runAnalysisWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Compatibility analysis returned an empty response.")
        }

        val json = JSONObject(rawJson)
        return MatchAnalysis(
            compatibilityScore = json.optInt("compatibilityScore", 78).coerceIn(0, 100),
            poseMatch = json.optString("poseMatch", "Aligned"),
            lightingMatch = json.optString("lightingMatch", "Balanced"),
            recommendedWarmth = json.optDouble("recommendedWarmth", 0.0).toFloat().coerceIn(-30f, 30f),
            recommendedExposure = json.optDouble("recommendedExposure", 0.0).toFloat().coerceIn(-20f, 20f),
            recommendedContrast = json.optDouble("recommendedContrast", 0.0).toFloat().coerceIn(-20f, 20f),
            tip = json.optString("tip", "Enable Lighting Match for smoother cheek and jawline transitions.")
        )
    }

    suspend fun swapFace(
        sourceBitmap: Bitmap,
        targetBitmap: Bitmap,
        fidelity: SwapFidelity,
        lightingMatch: Boolean,
        expressionLock: Boolean,
        isVideoFrame: Boolean = false
    ): Bitmap {
        val safeSource = BitmapProcessor.scaleDownIfNeeded(sourceBitmap, 1024)
        val safeTarget = BitmapProcessor.scaleDownIfNeeded(targetBitmap, 1024)

        val lightingInstruction = if (lightingMatch) {
            "Carefully match the target photo's exact key light direction, ambient fill, specular highlights on nose and cheeks, shadow falloff, skin undertone, and film grain so the face looks genuinely photographed in that scene."
        } else {
            "Keep clean balanced studio skin lighting while still avoiding harsh cutout edges around the jawline and forehead."
        }

        val expressionInstruction = if (expressionLock) {
            "Preserve the target person's exact facial expression, gaze direction, mouth openness, head tilt, and emotion."
        } else {
            "Allow a subtle natural expression inherited gracefully from the source face while staying aligned to the target head angle."
        }

        val videoNote = if (isVideoFrame) {
            "This target is a video frame: keep motion blur, compression grain, background pixels, hair strands, collar, and framing strictly identical to the target so consecutive frames stay temporally stable."
        } else {
            "Keep hair, ears, neck, clothing, accessories, background, hands, and framing 100% faithful to the target photo."
        }

        val prompt = content {
            text(
                "Perform a seamless, photorealistic face swap. " +
                    "Image 1 is the SOURCE identity face. Image 2 is the TARGET image. " +
                    "Replace ONLY the inner face of the main subject in Image 2 with the facial identity from Image 1. " +
                    "${fidelity.promptDirective} " +
                    "$lightingInstruction " +
                    "$expressionInstruction " +
                    "$videoNote " +
                    "Output only the final edited photorealistic image with zero artifacts, zero double eyebrows, zero halos, and natural skin pores."
            )
            image(safeSource)
            image(safeTarget)
        }

        return withTimeout(IMAGE_SWAP_TIMEOUT_MS) {
            val response = imageSwapModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("AI model did not return a swapped image. Try a clearer front-facing portrait.")
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runAnalysisWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_ANALYSIS_TIMEOUT_MS) { block(primaryAnalysisModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary analysis model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary analysis model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_ANALYSIS_TIMEOUT_MS) { block(fallbackAnalysisModel) }
    }
}
