package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.BitmapRenderer
import com.example.model.AdjustParam
import com.example.model.BrushStroke
import com.example.model.BrushStyle
import com.example.model.CollageLayout
import com.example.model.CollageState
import com.example.model.CropAspectRatio
import com.example.model.EditState
import com.example.model.EditorTool
import com.example.model.ExportConfig
import com.example.model.FrameStyle
import com.example.model.LightLeakType
import com.example.model.NormalizedRect
import com.example.model.OverlayFont
import com.example.model.PhotoSource
import com.example.model.RecentCreation
import com.example.model.StickerItem
import com.example.model.StickerOverlay
import com.example.model.StudioCatalog
import com.example.model.TextOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

sealed interface AppScreen {
    data object Home : AppScreen
    data object Editor : AppScreen
    data object Collage : AppScreen
}

data class BrushToolConfig(
    val colorArgb: Int = 0xFFF5A623.toInt(),
    val widthNormalized: Float = 0.014f,
    val opacity: Float = 1f,
    val style: BrushStyle = BrushStyle.PEN
)

data class StudioUiState(
    val screen: AppScreen = AppScreen.Home,
    val recentCreations: List<RecentCreation> = emptyList(),
    // Editor state
    val currentSource: PhotoSource? = null,
    val previewBitmap: Bitmap? = null,
    val blurredPreviewBitmap: Bitmap? = null,
    val isLoadingPhoto: Boolean = false,
    val editState: EditState = EditState(),
    val undoStack: List<EditState> = emptyList(),
    val redoStack: List<EditState> = emptyList(),
    val activeTool: EditorTool = EditorTool.FILTERS,
    val activeAdjustParam: AdjustParam = AdjustParam.BRIGHTNESS,
    val brushConfig: BrushToolConfig = BrushToolConfig(),
    val selectedTextId: String? = null,
    val selectedStickerId: String? = null,
    val isComparingOriginal: Boolean = false,
    val exportConfig: ExportConfig = ExportConfig(),
    val isExporting: Boolean = false,
    val showExportSheet: Boolean = false,
    // Collage state
    val collageState: CollageState = CollageState(),
    val pendingCollageSlotIndex: Int? = null,
    // One-shot feedback
    val snackbarMessage: String? = null,
    val shareUriEvent: Pair<Uri, String>? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var blurJob: Job? = null
    private var lastBlurRadiusRendered: Float = -1f
    private var snapshotBeforeDrag: EditState? = null

    init {
        refreshRecentCreations()
    }

    fun refreshRecentCreations() {
        viewModelScope.launch(Dispatchers.IO) {
            val recent = BitmapRenderer.loadRecentCreations(getApplication())
            _uiState.update { it.copy(recentCreations = recent) }
        }
    }

    fun deleteRecentCreation(creation: RecentCreation) {
        viewModelScope.launch(Dispatchers.IO) {
            BitmapRenderer.deleteRecentCreation(creation.filePath)
            val recent = BitmapRenderer.loadRecentCreations(getApplication())
            _uiState.update { it.copy(recentCreations = recent, snackbarMessage = "Removed from recent creations") }
        }
    }

    fun openPhotoInEditor(source: PhotoSource) {
        _uiState.update {
            it.copy(
                screen = AppScreen.Editor,
                currentSource = source,
                previewBitmap = null,
                blurredPreviewBitmap = null,
                isLoadingPhoto = true,
                editState = EditState(),
                undoStack = emptyList(),
                redoStack = emptyList(),
                activeTool = EditorTool.FILTERS,
                selectedTextId = null,
                selectedStickerId = null,
                isComparingOriginal = false,
                showExportSheet = false
            )
        }
        lastBlurRadiusRendered = -1f

        viewModelScope.launch {
            val bitmap = BitmapRenderer.loadBitmap(getApplication(), source, maxDimension = 1400)
            if (bitmap != null) {
                _uiState.update { it.copy(previewBitmap = bitmap, isLoadingPhoto = false) }
            } else {
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        screen = AppScreen.Home,
                        snackbarMessage = "Could not load selected photo"
                    )
                }
            }
        }
    }

    fun openCollageStudio() {
        _uiState.update { it.copy(screen = AppScreen.Collage, pendingCollageSlotIndex = null) }
    }

    fun navigateHome() {
        _uiState.update {
            it.copy(
                screen = AppScreen.Home,
                showExportSheet = false,
                isComparingOriginal = false
            )
        }
        refreshRecentCreations()
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { state ->
            state.copy(
                activeTool = tool,
                selectedTextId = if (tool == EditorTool.TEXT) state.selectedTextId else null,
                selectedStickerId = if (tool == EditorTool.STICKERS) state.selectedStickerId else null
            )
        }
    }

    fun selectAdjustParam(param: AdjustParam) {
        _uiState.update { it.copy(activeAdjustParam = param) }
    }

    // ---- Undo / Redo Snapshot Helpers ----

    private fun commitChange(transform: (EditState) -> EditState) {
        _uiState.update { state ->
            val next = transform(state.editState)
            if (next == state.editState) return@update state
            val updatedUndo = (state.undoStack + state.editState).takeLast(30)
            state.copy(
                editState = next,
                undoStack = updatedUndo,
                redoStack = emptyList()
            )
        }
        scheduleBlurPreviewIfNeeded()
    }

    fun beginContinuousEdit() {
        if (snapshotBeforeDrag == null) {
            snapshotBeforeDrag = _uiState.value.editState
        }
    }

    fun updateContinuousEdit(transform: (EditState) -> EditState) {
        if (snapshotBeforeDrag == null) {
            snapshotBeforeDrag = _uiState.value.editState
        }
        _uiState.update { state ->
            state.copy(editState = transform(state.editState))
        }
        scheduleBlurPreviewIfNeeded()
    }

    fun endContinuousEdit() {
        val before = snapshotBeforeDrag ?: return
        snapshotBeforeDrag = null
        _uiState.update { state ->
            if (state.editState == before) return@update state
            state.copy(
                undoStack = (state.undoStack + before).takeLast(30),
                redoStack = emptyList()
            )
        }
    }

    fun undo() {
        _uiState.update { state ->
            if (state.undoStack.isEmpty()) return@update state
            val previous = state.undoStack.last()
            state.copy(
                editState = previous,
                undoStack = state.undoStack.dropLast(1),
                redoStack = (state.redoStack + state.editState).takeLast(30)
            )
        }
        scheduleBlurPreviewIfNeeded()
    }

    fun redo() {
        _uiState.update { state ->
            if (state.redoStack.isEmpty()) return@update state
            val next = state.redoStack.last()
            state.copy(
                editState = next,
                redoStack = state.redoStack.dropLast(1),
                undoStack = (state.undoStack + state.editState).takeLast(30)
            )
        }
        scheduleBlurPreviewIfNeeded()
    }

    fun resetAllEdits() {
        commitChange { EditState() }
        _uiState.update {
            it.copy(
                selectedTextId = null,
                selectedStickerId = null,
                blurredPreviewBitmap = null,
                snackbarMessage = "All edits reset"
            )
        }
        lastBlurRadiusRendered = -1f
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    // ---- Filters & Adjustments ----

    fun selectFilter(filterId: String) {
        commitChange { it.copy(filterId = filterId, filterIntensity = if (filterId == "original") 1f else it.filterIntensity) }
    }

    fun setFilterIntensity(intensity: Float) {
        updateContinuousEdit { it.copy(filterIntensity = intensity.coerceIn(0f, 1f)) }
    }

    fun setAdjustment(param: AdjustParam, value: Float) {
        updateContinuousEdit { state ->
            state.copy(adjustments = state.adjustments.withParam(param, value.coerceIn(param.min, param.max)))
        }
    }

    fun resetSingleAdjustment(param: AdjustParam) {
        commitChange { state ->
            state.copy(adjustments = state.adjustments.withParam(param, param.default))
        }
    }

    // ---- Crop & Transform ----

    fun rotate90(clockwise: Boolean) {
        commitChange { state ->
            val delta = if (clockwise) 90 else 270
            val nextRot = (state.transform.rotation90 + delta) % 360
            state.copy(transform = state.transform.copy(rotation90 = nextRot))
        }
    }

    fun toggleFlipHorizontal() {
        commitChange { state ->
            state.copy(transform = state.transform.copy(flipHorizontal = !state.transform.flipHorizontal))
        }
    }

    fun toggleFlipVertical() {
        commitChange { state ->
            state.copy(transform = state.transform.copy(flipVertical = !state.transform.flipVertical))
        }
    }

    fun setStraighten(degrees: Float) {
        updateContinuousEdit { state ->
            state.copy(transform = state.transform.copy(straightenDegrees = degrees.coerceIn(-45f, 45f)))
        }
    }

    fun setCropAspectRatio(ratio: CropAspectRatio) {
        val bmp = _uiState.value.previewBitmap
        val rot = _uiState.value.editState.transform.rotation90
        val imgAspect = if (bmp != null) {
            if (rot % 180 == 0) bmp.width.toFloat() / bmp.height.toFloat()
            else bmp.height.toFloat() / bmp.width.toFloat()
        } else 1f

        val nextRect = if (ratio.ratio == null) {
            NormalizedRect(0f, 0f, 1f, 1f)
        } else {
            val targetRatio = ratio.ratio
            if (targetRatio > imgAspect) {
                val h = (imgAspect / targetRatio).coerceIn(0.15f, 1f)
                val top = (1f - h) / 2f
                NormalizedRect(0f, top, 1f, top + h)
            } else {
                val w = (targetRatio / imgAspect).coerceIn(0.15f, 1f)
                val left = (1f - w) / 2f
                NormalizedRect(left, 0f, left + w, 1f)
            }
        }
        commitChange { state ->
            state.copy(transform = state.transform.copy(aspectRatio = ratio, cropRect = nextRect))
        }
    }

    fun updateCropRect(rect: NormalizedRect) {
        updateContinuousEdit { state ->
            state.copy(transform = state.transform.copy(cropRect = rect))
        }
    }

    fun resetCropAndTransform() {
        commitChange { state ->
            state.copy(
                transform = state.transform.copy(
                    rotation90 = 0,
                    straightenDegrees = 0f,
                    flipHorizontal = false,
                    flipVertical = false,
                    cropRect = NormalizedRect(),
                    aspectRatio = CropAspectRatio.FREE
                )
            )
        }
    }

    // ---- Effects ----

    fun setVignette(value: Float) {
        updateContinuousEdit { it.copy(effects = it.effects.copy(vignette = value.coerceIn(0f, 1f))) }
    }

    fun setBlurRadius(value: Float) {
        updateContinuousEdit { it.copy(effects = it.effects.copy(blurRadius = value.coerceIn(0f, 25f))) }
    }

    fun setGrain(value: Float) {
        updateContinuousEdit { it.copy(effects = it.effects.copy(grain = value.coerceIn(0f, 1f))) }
    }

    fun setLightLeak(type: LightLeakType) {
        commitChange { it.copy(effects = it.effects.copy(lightLeak = type)) }
    }

    fun setLightLeakIntensity(value: Float) {
        updateContinuousEdit { it.copy(effects = it.effects.copy(lightLeakIntensity = value.coerceIn(0f, 1f))) }
    }

    fun setDuotoneColor(colorArgb: Int?) {
        commitChange {
            it.copy(
                effects = it.effects.copy(
                    duotoneColor = colorArgb,
                    duotoneIntensity = if (colorArgb == null) 0f else if (it.effects.duotoneIntensity < 0.1f) 0.42f else it.effects.duotoneIntensity
                )
            )
        }
    }

    fun setDuotoneIntensity(value: Float) {
        updateContinuousEdit { it.copy(effects = it.effects.copy(duotoneIntensity = value.coerceIn(0f, 0.65f))) }
    }

    private fun scheduleBlurPreviewIfNeeded() {
        val radius = _uiState.value.editState.effects.blurRadius
        val source = _uiState.value.previewBitmap ?: return
        if (radius < 0.5f) {
            blurJob?.cancel()
            lastBlurRadiusRendered = 0f
            if (_uiState.value.blurredPreviewBitmap != null) {
                _uiState.update { it.copy(blurredPreviewBitmap = null) }
            }
            return
        }
        if (kotlin.math.abs(radius - lastBlurRadiusRendered) < 0.8f) return
        blurJob?.cancel()
        blurJob = viewModelScope.launch {
            delay(40)
            val scaledRadius = ((radius / 25f) * (min(source.width, source.height) / 42f)).toInt().coerceIn(1, 20)
            val blurred = withContext(Dispatchers.Default) {
                BitmapRenderer.fastBoxBlur(source, scaledRadius)
            }
            lastBlurRadiusRendered = radius
            _uiState.update { it.copy(blurredPreviewBitmap = blurred) }
        }
    }

    // ---- Draw / Brush ----

    fun updateBrushConfig(transform: (BrushToolConfig) -> BrushToolConfig) {
        _uiState.update { it.copy(brushConfig = transform(it.brushConfig)) }
    }

    fun addBrushStroke(stroke: BrushStroke) {
        if (stroke.points.size < 2) return
        commitChange { it.copy(strokes = it.strokes + stroke) }
    }

    fun undoLastStroke() {
        if (_uiState.value.editState.strokes.isEmpty()) return
        commitChange { it.copy(strokes = it.strokes.dropLast(1)) }
    }

    fun clearAllStrokes() {
        if (_uiState.value.editState.strokes.isEmpty()) return
        commitChange { it.copy(strokes = emptyList()) }
    }

    // ---- Text Overlays ----

    fun addTextOverlay(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val newOverlay = TextOverlay(
            text = clean,
            x = 0.5f,
            y = 0.5f,
            font = OverlayFont.GROTESK
        )
        commitChange { it.copy(textOverlays = it.textOverlays + newOverlay) }
        _uiState.update { it.copy(selectedTextId = newOverlay.id, activeTool = EditorTool.TEXT) }
    }

    fun selectTextOverlay(id: String?) {
        _uiState.update { it.copy(selectedTextId = id, selectedStickerId = null) }
    }

    fun updateSelectedText(commit: Boolean = true, transform: (TextOverlay) -> TextOverlay) {
        val id = _uiState.value.selectedTextId ?: return
        val updater: (EditState) -> EditState = { state ->
            state.copy(
                textOverlays = state.textOverlays.map { if (it.id == id) transform(it) else it }
            )
        }
        if (commit) commitChange(updater) else updateContinuousEdit(updater)
    }

    fun moveTextOverlay(id: String, dx: Float, dy: Float) {
        updateContinuousEdit { state ->
            state.copy(
                textOverlays = state.textOverlays.map { item ->
                    if (item.id == id) {
                        item.copy(
                            x = (item.x + dx).coerceIn(0.05f, 0.95f),
                            y = (item.y + dy).coerceIn(0.05f, 0.95f)
                        )
                    } else item
                }
            )
        }
    }

    fun deleteSelectedText() {
        val id = _uiState.value.selectedTextId ?: return
        commitChange { state ->
            state.copy(textOverlays = state.textOverlays.filterNot { it.id == id })
        }
        _uiState.update { it.copy(selectedTextId = null) }
    }

    // ---- Stickers ----

    fun addSticker(item: StickerItem) {
        val overlay = StickerOverlay(
            symbol = item.symbol,
            label = item.label,
            x = 0.5f,
            y = 0.5f
        )
        commitChange { it.copy(stickerOverlays = it.stickerOverlays + overlay) }
        _uiState.update { it.copy(selectedStickerId = overlay.id, selectedTextId = null, activeTool = EditorTool.STICKERS) }
    }

    fun selectSticker(id: String?) {
        _uiState.update { it.copy(selectedStickerId = id, selectedTextId = null) }
    }

    fun updateSelectedSticker(commit: Boolean = true, transform: (StickerOverlay) -> StickerOverlay) {
        val id = _uiState.value.selectedStickerId ?: return
        val updater: (EditState) -> EditState = { state ->
            state.copy(
                stickerOverlays = state.stickerOverlays.map { if (it.id == id) transform(it) else it }
            )
        }
        if (commit) commitChange(updater) else updateContinuousEdit(updater)
    }

    fun moveSticker(id: String, dx: Float, dy: Float) {
        updateContinuousEdit { state ->
            state.copy(
                stickerOverlays = state.stickerOverlays.map { item ->
                    if (item.id == id) {
                        item.copy(
                            x = (item.x + dx).coerceIn(0.05f, 0.95f),
                            y = (item.y + dy).coerceIn(0.05f, 0.95f)
                        )
                    } else item
                }
            )
        }
    }

    fun deleteSelectedSticker() {
        val id = _uiState.value.selectedStickerId ?: return
        commitChange { state ->
            state.copy(stickerOverlays = state.stickerOverlays.filterNot { it.id == id })
        }
        _uiState.update { it.copy(selectedStickerId = null) }
    }

    // ---- Frames ----

    fun setFrameStyle(style: FrameStyle) {
        commitChange { it.copy(frame = it.frame.copy(style = style)) }
    }

    fun setFrameThickness(thickness: Float) {
        updateContinuousEdit { it.copy(frame = it.frame.copy(thickness = thickness.coerceIn(0.012f, 0.14f))) }
    }

    fun setFrameCornerRadius(radius: Float) {
        updateContinuousEdit { it.copy(frame = it.frame.copy(cornerRadius = radius.coerceIn(0f, 0.14f))) }
    }

    fun setFrameColor(colorArgb: Int) {
        commitChange { it.copy(frame = it.frame.copy(colorArgb = colorArgb)) }
    }

    // ---- Export & Share ----

    fun setShowExportSheet(show: Boolean) {
        _uiState.update { it.copy(showExportSheet = show) }
    }

    fun updateExportConfig(transform: (ExportConfig) -> ExportConfig) {
        _uiState.update { it.copy(exportConfig = transform(it.exportConfig)) }
    }

    fun exportToGallery() {
        val source = _uiState.value.currentSource ?: return
        val edit = _uiState.value.editState
        val config = _uiState.value.exportConfig
        _uiState.update { it.copy(isExporting = true) }

        viewModelScope.launch {
            val fullRes = BitmapRenderer.loadBitmap(getApplication(), source, config.resolution.maxDimension)
                ?: _uiState.value.previewBitmap
            if (fullRes == null) {
                _uiState.update { it.copy(isExporting = false, snackbarMessage = "Could not load photo for export") }
                return@launch
            }
            val rendered = BitmapRenderer.renderEditedBitmap(getApplication(), fullRes, edit, config.resolution.maxDimension)
            val saved = BitmapRenderer.saveToGalleryAndRecent(getApplication(), rendered, config)
            if (saved != null) {
                val recent = withContext(Dispatchers.IO) { BitmapRenderer.loadRecentCreations(getApplication()) }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showExportSheet = false,
                        recentCreations = recent,
                        snackbarMessage = "Saved (${saved.width}×${saved.height}) to Pictures/AmarEdits"
                    )
                }
            } else {
                _uiState.update { it.copy(isExporting = false, snackbarMessage = "Export failed. Please try again.") }
            }
        }
    }

    fun shareCurrentEdit() {
        val source = _uiState.value.currentSource ?: return
        val edit = _uiState.value.editState
        val config = _uiState.value.exportConfig
        _uiState.update { it.copy(isExporting = true) }

        viewModelScope.launch {
            val fullRes = BitmapRenderer.loadBitmap(getApplication(), source, config.resolution.maxDimension)
                ?: _uiState.value.previewBitmap
            if (fullRes == null) {
                _uiState.update { it.copy(isExporting = false, snackbarMessage = "Could not prepare photo for sharing") }
                return@launch
            }
            val rendered = BitmapRenderer.renderEditedBitmap(getApplication(), fullRes, edit, config.resolution.maxDimension)
            val uri = BitmapRenderer.createShareUri(getApplication(), rendered, config)
            if (uri != null) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showExportSheet = false,
                        shareUriEvent = uri to config.format.mimeType
                    )
                }
            } else {
                _uiState.update { it.copy(isExporting = false, snackbarMessage = "Unable to share image") }
            }
        }
    }

    fun shareRecentCreation(creation: RecentCreation) {
        viewModelScope.launch {
            val bmp = BitmapRenderer.loadBitmap(getApplication(), PhotoSource.LocalFile(creation.filePath), 2048)
            if (bmp != null) {
                val uri = BitmapRenderer.createShareUri(getApplication(), bmp, ExportConfig())
                if (uri != null) {
                    _uiState.update { it.copy(shareUriEvent = uri to "image/jpeg") }
                }
            }
        }
    }

    // ---- Collage Studio ----

    fun setCollageLayout(layout: CollageLayout) {
        _uiState.update { state ->
            val current = state.collageState.slots
            val padded = List(layout.slotCount) { idx ->
                current.getOrNull(idx) ?: StudioCatalog.samplePhotos[idx % StudioCatalog.samplePhotos.size]
            }
            state.copy(collageState = state.collageState.copy(layout = layout, slots = padded))
        }
    }

    fun setPendingCollageSlot(index: Int?) {
        _uiState.update { it.copy(pendingCollageSlotIndex = index) }
    }

    fun setCollageSlotPhoto(index: Int, source: PhotoSource) {
        _uiState.update { state ->
            val mutable = state.collageState.slots.toMutableList()
            while (mutable.size <= index) mutable.add(null)
            mutable[index] = source
            state.copy(
                collageState = state.collageState.copy(slots = mutable),
                pendingCollageSlotIndex = null
            )
        }
    }

    fun updateCollageStyle(transform: (CollageState) -> CollageState) {
        _uiState.update { it.copy(collageState = transform(it.collageState)) }
    }

    fun saveCollageToGallery() {
        val collage = _uiState.value.collageState
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val rendered = BitmapRenderer.renderCollageBitmap(getApplication(), collage, 1800)
            val saved = BitmapRenderer.saveToGalleryAndRecent(getApplication(), rendered, ExportConfig())
            if (saved != null) {
                val recent = withContext(Dispatchers.IO) { BitmapRenderer.loadRecentCreations(getApplication()) }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        recentCreations = recent,
                        snackbarMessage = "Collage saved to Pictures/AmarEdits"
                    )
                }
            } else {
                _uiState.update { it.copy(isExporting = false, snackbarMessage = "Could not save collage") }
            }
        }
    }

    fun openCollageInEditor() {
        val collage = _uiState.value.collageState
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val rendered = BitmapRenderer.renderCollageBitmap(getApplication(), collage, 1800)
            val tempPath = BitmapRenderer.saveTempBitmapForEditing(getApplication(), rendered)
            _uiState.update { it.copy(isExporting = false) }
            if (tempPath != null) {
                openPhotoInEditor(PhotoSource.LocalFile(tempPath, "Collage"))
            } else {
                _uiState.update { it.copy(snackbarMessage = "Could not open collage in editor") }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun consumeShareEvent() {
        _uiState.update { it.copy(shareUriEvent = null) }
    }
}
