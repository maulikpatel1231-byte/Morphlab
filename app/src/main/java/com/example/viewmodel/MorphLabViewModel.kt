package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FaceSwapAiService
import com.example.data.AiTaskState
import com.example.data.BitmapProcessor
import com.example.data.BlendPreset
import com.example.data.BlendSettings
import com.example.data.MatchAnalysis
import com.example.data.MorphLabDatabase
import com.example.data.StudioSample
import com.example.data.SwapFidelity
import com.example.data.SwapHistoryEntity
import com.example.data.SwapMediaType
import com.example.data.SwapRepository
import com.example.data.UserPrefsRepository
import com.example.data.VideoFrameProcessor
import com.example.data.VideoFrameSlot
import com.example.data.VideoMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MorphLabViewModel"

enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Video")
}

data class PhotoStudioState(
    val sourceBitmap: Bitmap? = null,
    val sourceLabel: String = "",
    val targetBitmap: Bitmap? = null,
    val targetLabel: String = "",
    val swappedBitmap: Bitmap? = null,
    val fidelity: SwapFidelity = SwapFidelity.BALANCED,
    val lightingMatch: Boolean = true,
    val expressionLock: Boolean = true,
    val blendSettings: BlendSettings = BlendSettings(),
    val analysisState: AiTaskState<MatchAnalysis> = AiTaskState.Idle,
    val swapState: AiTaskState<Bitmap> = AiTaskState.Idle,
    val isExporting: Boolean = false
)

data class VideoStudioState(
    val videoUri: Uri? = null,
    val metadata: VideoMetadata? = null,
    val frames: List<VideoFrameSlot> = emptyList(),
    val selectedFrameIndex: Int = 0,
    val isExtracting: Boolean = false,
    val isBatchSwapping: Boolean = false,
    val batchProgressLabel: String = "",
    val isPlayingPreview: Boolean = false,
    val fidelity: SwapFidelity = SwapFidelity.BALANCED,
    val lightingMatch: Boolean = true,
    val expressionLock: Boolean = true,
    val blendSettings: BlendSettings = BlendSettings(),
    val isExporting: Boolean = false
)

data class EditorOverlayState(
    val record: SwapHistoryEntity? = null,
    val originalBitmap: Bitmap? = null,
    val resultBitmap: Bitmap? = null,
    val blendSettings: BlendSettings = BlendSettings(),
    val isExporting: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class LaunchShare(val intent: Intent) : UiEvent
}

class MorphLabViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MorphLabDatabase.getInstance(application)
    private val swapRepository = SwapRepository(application, database.swapHistoryDao())
    private val prefsRepository = UserPrefsRepository(application)
    private val aiService = FaceSwapAiService()

    private val _photoState = MutableStateFlow(PhotoStudioState())
    val photoState: StateFlow<PhotoStudioState> = _photoState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoStudioState())
    val videoState: StateFlow<VideoStudioState> = _videoState.asStateFlow()

    private val _editorState = MutableStateFlow(EditorOverlayState())
    val editorState: StateFlow<EditorOverlayState> = _editorState.asStateFlow()

    private val _galleryFilter = MutableStateFlow(GalleryFilter.ALL)
    val galleryFilter: StateFlow<GalleryFilter> = _galleryFilter.asStateFlow()

    val allSwaps: StateFlow<List<SwapHistoryEntity>> = swapRepository.allSwaps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val aiWatermarkEnabled: StateFlow<Boolean> = prefsRepository.aiWatermarkEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val consentAccepted: StateFlow<Boolean> = prefsRepository.consentAccepted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    // --- Preferences ---

    fun setAiWatermarkEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAiWatermarkEnabled(enabled) }
    }

    fun acceptConsent() {
        viewModelScope.launch { prefsRepository.setConsentAccepted(true) }
    }

    // --- Photo Studio ---

    fun selectSourceFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = BitmapProcessor.decodeFromUri(getApplication(), uri, 1024)
            if (bitmap != null) {
                _photoState.update {
                    it.copy(
                        sourceBitmap = bitmap,
                        sourceLabel = "Gallery Face",
                        swappedBitmap = null,
                        swapState = AiTaskState.Idle,
                        analysisState = AiTaskState.Idle
                    )
                }
            } else {
                _events.emit(UiEvent.ShowMessage("Couldn't read source photo."))
            }
        }
    }

    fun selectTargetFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = BitmapProcessor.decodeFromUri(getApplication(), uri, 1280)
            if (bitmap != null) {
                _photoState.update {
                    it.copy(
                        targetBitmap = bitmap,
                        targetLabel = "Gallery Photo",
                        swappedBitmap = null,
                        swapState = AiTaskState.Idle,
                        analysisState = AiTaskState.Idle,
                        blendSettings = BlendSettings()
                    )
                }
            } else {
                _events.emit(UiEvent.ShowMessage("Couldn't read target photo."))
            }
        }
    }

    fun applySample(sample: StudioSample) {
        viewModelScope.launch {
            val bitmap = BitmapProcessor.decodeFromDrawable(getApplication(), sample.drawableRes, 1024)
            if (bitmap == null) {
                _events.emit(UiEvent.ShowMessage("Couldn't load sample image."))
                return@launch
            }
            if (sample.isSource) {
                _photoState.update {
                    it.copy(
                        sourceBitmap = bitmap,
                        sourceLabel = sample.label,
                        swappedBitmap = null,
                        swapState = AiTaskState.Idle,
                        analysisState = AiTaskState.Idle
                    )
                }
            } else {
                _photoState.update {
                    it.copy(
                        targetBitmap = bitmap,
                        targetLabel = sample.label,
                        swappedBitmap = null,
                        swapState = AiTaskState.Idle,
                        analysisState = AiTaskState.Idle,
                        blendSettings = BlendSettings()
                    )
                }
            }
        }
    }

    fun applyCapturedPhoto(bitmap: Bitmap, asSource: Boolean) {
        val scaled = BitmapProcessor.scaleDownIfNeeded(bitmap, 1280)
        if (asSource) {
            _photoState.update {
                it.copy(
                    sourceBitmap = scaled,
                    sourceLabel = "Live Capture",
                    swappedBitmap = null,
                    swapState = AiTaskState.Idle,
                    analysisState = AiTaskState.Idle
                )
            }
        } else {
            _photoState.update {
                it.copy(
                    targetBitmap = scaled,
                    targetLabel = "Live Capture",
                    swappedBitmap = null,
                    swapState = AiTaskState.Idle,
                    analysisState = AiTaskState.Idle,
                    blendSettings = BlendSettings()
                )
            }
        }
    }

    fun swapSourceAndTarget() {
        _photoState.update {
            it.copy(
                sourceBitmap = it.targetBitmap,
                sourceLabel = it.targetLabel,
                targetBitmap = it.sourceBitmap,
                targetLabel = it.sourceLabel,
                swappedBitmap = null,
                swapState = AiTaskState.Idle,
                analysisState = AiTaskState.Idle
            )
        }
    }

    fun setFidelity(fidelity: SwapFidelity) {
        _photoState.update { it.copy(fidelity = fidelity) }
    }

    fun setLightingMatch(enabled: Boolean) {
        _photoState.update { it.copy(lightingMatch = enabled) }
    }

    fun setExpressionLock(enabled: Boolean) {
        _photoState.update { it.copy(expressionLock = enabled) }
    }

    fun updateBlendSettings(settings: BlendSettings) {
        _photoState.update { it.copy(blendSettings = settings) }
    }

    fun applyBlendPreset(preset: BlendPreset) {
        _photoState.update {
            it.copy(
                blendSettings = it.blendSettings.copy(
                    warmth = preset.warmth,
                    exposure = preset.exposure,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    preset = preset
                )
            )
        }
    }

    fun resetPhotoResult() {
        _photoState.update {
            it.copy(
                swappedBitmap = null,
                swapState = AiTaskState.Idle,
                blendSettings = BlendSettings()
            )
        }
    }

    fun analyzeMatch() {
        val state = _photoState.value
        val source = state.sourceBitmap
        val target = state.targetBitmap
        if (source == null || target == null) {
            _events.tryEmit(UiEvent.ShowMessage("Select both Source Face and Target Photo first."))
            return
        }

        viewModelScope.launch {
            _photoState.update { it.copy(analysisState = AiTaskState.Loading("Analyzing pose & lighting…")) }
            try {
                val analysis = aiService.analyzeCompatibility(source, target)
                _photoState.update { current ->
                    current.copy(
                        analysisState = AiTaskState.Success(analysis),
                        blendSettings = current.blendSettings.copy(
                            warmth = analysis.recommendedWarmth,
                            exposure = analysis.recommendedExposure,
                            contrast = analysis.recommendedContrast
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Compatibility analysis timed out", e)
                _photoState.update {
                    it.copy(analysisState = AiTaskState.Error("Analysis timed out. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Compatibility analysis failed", e)
                _photoState.update {
                    it.copy(
                        analysisState = AiTaskState.Error(
                            e.localizedMessage ?: "Couldn't analyze photos right now."
                        )
                    )
                }
            }
        }
    }

    fun runPhotoFaceSwap() {
        val state = _photoState.value
        val source = state.sourceBitmap
        val target = state.targetBitmap
        if (source == null || target == null) {
            _events.tryEmit(UiEvent.ShowMessage("Pick both Source Face and Target Photo first."))
            return
        }

        viewModelScope.launch {
            _photoState.update {
                it.copy(swapState = AiTaskState.Loading("Blending facial identity & lighting…"))
            }
            try {
                val swapped = aiService.swapFace(
                    sourceBitmap = source,
                    targetBitmap = target,
                    fidelity = state.fidelity,
                    lightingMatch = state.lightingMatch,
                    expressionLock = state.expressionLock,
                    isVideoFrame = false
                )
                val analysisScore = (state.analysisState as? AiTaskState.Success)?.data?.compatibilityScore ?: 0
                _photoState.update {
                    it.copy(
                        swappedBitmap = swapped,
                        swapState = AiTaskState.Success(swapped)
                    )
                }
                // Persist locally in Room history
                swapRepository.saveSwapRecord(
                    title = if (state.targetLabel.isNotBlank()) state.targetLabel else "Portrait Swap",
                    mediaType = SwapMediaType.PHOTO,
                    sourceBitmap = source,
                    originalBitmap = target,
                    resultBitmap = swapped,
                    fidelity = state.fidelity,
                    blendPreset = state.blendSettings.preset,
                    compatibilityScore = analysisScore
                )
                _events.emit(UiEvent.ShowMessage("Face swap complete. Drag slider to compare!"))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Photo face swap timed out", e)
                _photoState.update {
                    it.copy(swapState = AiTaskState.Error("Generation timed out after 60s. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo face swap failed", e)
                _photoState.update {
                    it.copy(
                        swapState = AiTaskState.Error(
                            e.localizedMessage ?: "Face swap failed. Check network and retry."
                        )
                    )
                }
            }
        }
    }

    fun exportPhotoSwap(share: Boolean) {
        val state = _photoState.value
        val swapped = state.swappedBitmap ?: return
        viewModelScope.launch {
            _photoState.update { it.copy(isExporting = true) }
            try {
                val composited = withContext(Dispatchers.Default) {
                    BitmapProcessor.compositeBlendedBitmap(
                        original = state.targetBitmap,
                        swapped = swapped,
                        settings = state.blendSettings,
                        addAiWatermark = aiWatermarkEnabled.value
                    )
                }
                if (share) {
                    val intent = swapRepository.createShareIntent(composited, "MorphLab Face Swap")
                    if (intent != null) {
                        _events.emit(UiEvent.LaunchShare(intent))
                    } else {
                        _events.emit(UiEvent.ShowMessage("Couldn't prepare image for sharing."))
                    }
                } else {
                    val result = swapRepository.exportToDeviceGallery(composited, "MorphLab_Photo")
                    result.fold(
                        onSuccess = { _events.emit(UiEvent.ShowMessage("Saved to Pictures/MorphLab")) },
                        onFailure = { _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Save failed.")) }
                    )
                }
            } finally {
                _photoState.update { it.copy(isExporting = false) }
            }
        }
    }

    // --- Video Studio ---

    fun selectVideoUri(uri: Uri) {
        viewModelScope.launch {
            _videoState.update {
                it.copy(
                    videoUri = uri,
                    metadata = null,
                    frames = emptyList(),
                    selectedFrameIndex = 0,
                    isExtracting = true,
                    isPlayingPreview = false
                )
            }
            val meta = VideoFrameProcessor.inspectVideo(getApplication(), uri)
            val frames = VideoFrameProcessor.extractKeyframes(
                context = getApplication(),
                uri = uri,
                count = 4,
                maxDimension = 960
            )
            if (frames.isEmpty()) {
                _videoState.update { it.copy(isExtracting = false) }
                _events.emit(UiEvent.ShowMessage("Couldn't decode frames from this video."))
            } else {
                _videoState.update {
                    it.copy(
                        metadata = meta,
                        frames = frames,
                        selectedFrameIndex = 0,
                        isExtracting = false
                    )
                }
            }
        }
    }

    fun selectVideoFrame(index: Int) {
        _videoState.update { state ->
            state.copy(selectedFrameIndex = index.coerceIn(0, (state.frames.size - 1).coerceAtLeast(0)))
        }
    }

    fun setVideoPlayingPreview(playing: Boolean) {
        _videoState.update { it.copy(isPlayingPreview = playing) }
    }

    fun setVideoFidelity(fidelity: SwapFidelity) {
        _videoState.update { it.copy(fidelity = fidelity) }
    }

    fun setVideoLightingMatch(enabled: Boolean) {
        _videoState.update { it.copy(lightingMatch = enabled) }
    }

    fun setVideoExpressionLock(enabled: Boolean) {
        _videoState.update { it.copy(expressionLock = enabled) }
    }

    fun updateVideoBlendSettings(settings: BlendSettings) {
        _videoState.update { it.copy(blendSettings = settings) }
    }

    fun applyVideoBlendPreset(preset: BlendPreset) {
        _videoState.update {
            it.copy(
                blendSettings = it.blendSettings.copy(
                    warmth = preset.warmth,
                    exposure = preset.exposure,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    preset = preset
                )
            )
        }
    }

    fun swapSingleVideoFrame(frameIndex: Int) {
        val source = _photoState.value.sourceBitmap
        if (source == null) {
            _events.tryEmit(UiEvent.ShowMessage("Pick a Source Face photo first."))
            return
        }
        val state = _videoState.value
        val slot = state.frames.getOrNull(frameIndex) ?: return

        viewModelScope.launch {
            updateVideoFrameSlot(frameIndex) { it.copy(isSwapping = true, error = null) }
            try {
                val swapped = aiService.swapFace(
                    sourceBitmap = source,
                    targetBitmap = slot.originalBitmap,
                    fidelity = state.fidelity,
                    lightingMatch = state.lightingMatch,
                    expressionLock = state.expressionLock,
                    isVideoFrame = true
                )
                updateVideoFrameSlot(frameIndex) {
                    it.copy(swappedBitmap = swapped, isSwapping = false, error = null)
                }
                swapRepository.saveSwapRecord(
                    title = "Video Frame ${frameIndex + 1}",
                    mediaType = SwapMediaType.VIDEO_FRAME,
                    sourceBitmap = source,
                    originalBitmap = slot.originalBitmap,
                    resultBitmap = swapped,
                    fidelity = state.fidelity,
                    blendPreset = state.blendSettings.preset,
                    compatibilityScore = 0
                )
                _events.emit(UiEvent.ShowMessage("Frame ${frameIndex + 1} swapped and saved."))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video frame swap timed out", e)
                updateVideoFrameSlot(frameIndex) {
                    it.copy(isSwapping = false, error = "Timed out after 60s.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video frame swap failed", e)
                updateVideoFrameSlot(frameIndex) {
                    it.copy(isSwapping = false, error = e.localizedMessage ?: "Frame swap failed.")
                }
            }
        }
    }

    fun swapAllVideoKeyframes() {
        val source = _photoState.value.sourceBitmap
        if (source == null) {
            _events.tryEmit(UiEvent.ShowMessage("Pick a Source Face photo first."))
            return
        }
        val state = _videoState.value
        if (state.frames.isEmpty() || state.isBatchSwapping) return

        viewModelScope.launch {
            _videoState.update { it.copy(isBatchSwapping = true, isPlayingPreview = false) }
            var completed = 0
            try {
                for (i in state.frames.indices) {
                    val slot = _videoState.value.frames.getOrNull(i) ?: continue
                    _videoState.update {
                        it.copy(
                            selectedFrameIndex = i,
                            batchProgressLabel = "Swapping frame ${i + 1} of ${state.frames.size}…"
                        )
                    }
                    updateVideoFrameSlot(i) { it.copy(isSwapping = true, error = null) }
                    try {
                        val swapped = aiService.swapFace(
                            sourceBitmap = source,
                            targetBitmap = slot.originalBitmap,
                            fidelity = _videoState.value.fidelity,
                            lightingMatch = _videoState.value.lightingMatch,
                            expressionLock = _videoState.value.expressionLock,
                            isVideoFrame = true
                        )
                        updateVideoFrameSlot(i) {
                            it.copy(swappedBitmap = swapped, isSwapping = false, error = null)
                        }
                        completed++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Batch frame $i failed", e)
                        updateVideoFrameSlot(i) {
                            it.copy(isSwapping = false, error = e.localizedMessage ?: "Swap failed")
                        }
                    }
                }
                if (completed > 0) {
                    val firstSwapped = _videoState.value.frames.firstOrNull { it.swappedBitmap != null }
                    if (firstSwapped?.swappedBitmap != null) {
                        swapRepository.saveSwapRecord(
                            title = "Video Reel ($completed frames)",
                            mediaType = SwapMediaType.VIDEO_FRAME,
                            sourceBitmap = source,
                            originalBitmap = firstSwapped.originalBitmap,
                            resultBitmap = firstSwapped.swappedBitmap,
                            fidelity = _videoState.value.fidelity,
                            blendPreset = _videoState.value.blendSettings.preset,
                            compatibilityScore = 0
                        )
                    }
                    _events.emit(UiEvent.ShowMessage("Swapped $completed of ${state.frames.size} keyframes."))
                    if (completed >= 2) {
                        _videoState.update { it.copy(isPlayingPreview = true) }
                    }
                } else {
                    _events.emit(UiEvent.ShowMessage("Couldn't swap keyframes. Check error banners."))
                }
            } finally {
                _videoState.update { it.copy(isBatchSwapping = false, batchProgressLabel = "") }
            }
        }
    }

    fun exportVideoSelection(exportSheet: Boolean, share: Boolean) {
        val state = _videoState.value
        val activeSlot = state.frames.getOrNull(state.selectedFrameIndex)
        val swappedFrames = state.frames.filter { it.swappedBitmap != null }

        viewModelScope.launch {
            _videoState.update { it.copy(isExporting = true) }
            try {
                val bitmapToExport = withContext(Dispatchers.Default) {
                    if (exportSheet && swappedFrames.size >= 2) {
                        val compositedFrames = swappedFrames.mapNotNull { slot ->
                            slot.swappedBitmap?.let { swapped ->
                                BitmapProcessor.compositeBlendedBitmap(
                                    original = slot.originalBitmap,
                                    swapped = swapped,
                                    settings = state.blendSettings,
                                    addAiWatermark = false
                                )
                            }
                        }
                        BitmapProcessor.buildContactSheet(compositedFrames)
                    } else {
                        val swapped = activeSlot?.swappedBitmap ?: return@withContext null
                        BitmapProcessor.compositeBlendedBitmap(
                            original = activeSlot.originalBitmap,
                            swapped = swapped,
                            settings = state.blendSettings,
                            addAiWatermark = aiWatermarkEnabled.value
                        )
                    }
                }
                if (bitmapToExport == null) {
                    _events.emit(UiEvent.ShowMessage("Swap at least one frame first."))
                    return@launch
                }
                if (share) {
                    val intent = swapRepository.createShareIntent(bitmapToExport, "MorphLab Video Swap")
                    if (intent != null) {
                        _events.emit(UiEvent.LaunchShare(intent))
                    }
                } else {
                    val prefix = if (exportSheet) "MorphLab_VideoReel" else "MorphLab_VideoFrame"
                    swapRepository.exportToDeviceGallery(bitmapToExport, prefix).fold(
                        onSuccess = { _events.emit(UiEvent.ShowMessage("Saved to Pictures/MorphLab")) },
                        onFailure = { _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Export failed.")) }
                    )
                }
            } finally {
                _videoState.update { it.copy(isExporting = false) }
            }
        }
    }

    private fun updateVideoFrameSlot(index: Int, transform: (VideoFrameSlot) -> VideoFrameSlot) {
        _videoState.update { state ->
            val updated = state.frames.mapIndexed { i, slot ->
                if (i == index) transform(slot) else slot
            }
            state.copy(frames = updated)
        }
    }

    // --- Gallery & Full-Screen Editor ---

    fun setGalleryFilter(filter: GalleryFilter) {
        _galleryFilter.value = filter
    }

    fun openEditorForRecord(record: SwapHistoryEntity) {
        viewModelScope.launch {
            val orig = BitmapProcessor.decodeFromFile(record.originalPath, 1280)
            val res = BitmapProcessor.decodeFromFile(record.resultPath, 1280)
            if (res == null) {
                _events.emit(UiEvent.ShowMessage("Saved file is missing on device."))
                return@launch
            }
            val preset = BlendPreset.entries.firstOrNull { it.label == record.blendPreset } ?: BlendPreset.NATURAL
            _editorState.value = EditorOverlayState(
                record = record,
                originalBitmap = orig,
                resultBitmap = res,
                blendSettings = BlendSettings(
                    warmth = preset.warmth,
                    exposure = preset.exposure,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    preset = preset
                )
            )
        }
    }

    fun closeEditor() {
        _editorState.value = EditorOverlayState()
    }

    fun updateEditorBlend(settings: BlendSettings) {
        _editorState.update { it.copy(blendSettings = settings) }
    }

    fun applyEditorPreset(preset: BlendPreset) {
        _editorState.update {
            it.copy(
                blendSettings = it.blendSettings.copy(
                    warmth = preset.warmth,
                    exposure = preset.exposure,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    preset = preset
                )
            )
        }
    }

    fun exportEditorImage(share: Boolean) {
        val state = _editorState.value
        val swapped = state.resultBitmap ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isExporting = true) }
            try {
                val composited = withContext(Dispatchers.Default) {
                    BitmapProcessor.compositeBlendedBitmap(
                        original = state.originalBitmap,
                        swapped = swapped,
                        settings = state.blendSettings,
                        addAiWatermark = aiWatermarkEnabled.value
                    )
                }
                if (share) {
                    val intent = swapRepository.createShareIntent(composited, state.record?.title ?: "MorphLab Swap")
                    if (intent != null) _events.emit(UiEvent.LaunchShare(intent))
                } else {
                    swapRepository.exportToDeviceGallery(composited, "MorphLab_Edit").fold(
                        onSuccess = { _events.emit(UiEvent.ShowMessage("Saved to Pictures/MorphLab")) },
                        onFailure = { _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Export failed.")) }
                    )
                }
            } finally {
                _editorState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun deleteHistoryRecord(record: SwapHistoryEntity) {
        viewModelScope.launch {
            swapRepository.deleteSwap(record)
            if (_editorState.value.record?.id == record.id) {
                closeEditor()
            }
            _events.emit(UiEvent.ShowMessage("Deleted from history."))
        }
    }
}
