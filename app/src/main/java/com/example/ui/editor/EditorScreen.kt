package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.FilterFrames
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EditorTool
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

@Composable
fun EditorScreen(
    uiState: StudioUiState,
    viewModel: StudioViewModel
) {
    var showDiscardDialog by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        if (uiState.editState.hasChanges) {
            showDiscardDialog = true
        } else {
            viewModel.navigateHome()
        }
    }

    BackHandler(onBack = handleBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        // Top Darkroom Action Bar
        EditorTopBar(
            canUndo = uiState.undoStack.isNotEmpty(),
            canRedo = uiState.redoStack.isNotEmpty(),
            hasChanges = uiState.editState.hasChanges,
            onBack = handleBack,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onCompareChanged = viewModel::setComparingOriginal,
            onResetAll = viewModel::resetAllEdits,
            onExportClick = { viewModel.setShowExportSheet(true) }
        )

        // Central Interactive Canvas
        EditorCanvas(
            previewBitmap = uiState.previewBitmap,
            blurredBitmap = uiState.blurredPreviewBitmap,
            isLoading = uiState.isLoadingPhoto,
            editState = uiState.editState,
            activeTool = uiState.activeTool,
            brushConfig = uiState.brushConfig,
            selectedTextId = uiState.selectedTextId,
            selectedStickerId = uiState.selectedStickerId,
            isComparingOriginal = uiState.isComparingOriginal,
            onAddStroke = viewModel::addBrushStroke,
            onSelectText = viewModel::selectTextOverlay,
            onMoveText = viewModel::moveTextOverlay,
            onDeleteText = viewModel::deleteSelectedText,
            onSelectSticker = viewModel::selectSticker,
            onMoveSticker = viewModel::moveSticker,
            onDeleteSticker = viewModel::deleteSelectedSticker,
            onUpdateCropRect = viewModel::updateCropRect,
            onBeginContinuousEdit = viewModel::beginContinuousEdit,
            onEndContinuousEdit = viewModel::endContinuousEdit,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Bottom Controls Dock (Contextual Tool Panel + Tool Category Bar)
        Surface(
            color = StudioSurface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = StudioBorder.copy(alpha = 0.65f))

                // Contextual Panel
                AnimatedContent(
                    targetState = uiState.activeTool,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "editor_tool_panel"
                ) { tool ->
                    when (tool) {
                        EditorTool.FILTERS -> FiltersPanel(
                            previewBitmap = uiState.previewBitmap,
                            editState = uiState.editState,
                            onSelectFilter = viewModel::selectFilter,
                            onIntensityChange = viewModel::setFilterIntensity,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.ADJUST -> AdjustPanel(
                            editState = uiState.editState,
                            activeParam = uiState.activeAdjustParam,
                            onSelectParam = viewModel::selectAdjustParam,
                            onValueChange = viewModel::setAdjustment,
                            onResetParam = viewModel::resetSingleAdjustment,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.CROP -> CropTransformPanel(
                            editState = uiState.editState,
                            onRotate90 = viewModel::rotate90,
                            onFlipH = viewModel::toggleFlipHorizontal,
                            onFlipV = viewModel::toggleFlipVertical,
                            onStraighten = viewModel::setStraighten,
                            onSelectAspect = viewModel::setCropAspectRatio,
                            onResetCrop = viewModel::resetCropAndTransform,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.EFFECTS -> EffectsPanel(
                            editState = uiState.editState,
                            onVignetteChange = viewModel::setVignette,
                            onBlurChange = viewModel::setBlurRadius,
                            onGrainChange = viewModel::setGrain,
                            onLightLeakSelect = viewModel::setLightLeak,
                            onLightLeakIntensity = viewModel::setLightLeakIntensity,
                            onDuotoneSelect = viewModel::setDuotoneColor,
                            onDuotoneIntensity = viewModel::setDuotoneIntensity,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.DRAW -> DrawPanel(
                            brushConfig = uiState.brushConfig,
                            strokeCount = uiState.editState.strokes.size,
                            onUpdateBrush = viewModel::updateBrushConfig,
                            onUndoStroke = viewModel::undoLastStroke,
                            onClearStrokes = viewModel::clearAllStrokes
                        )
                        EditorTool.TEXT -> TextPanel(
                            editState = uiState.editState,
                            selectedTextId = uiState.selectedTextId,
                            onAddText = viewModel::addTextOverlay,
                            onSelectText = viewModel::selectTextOverlay,
                            onUpdateSelectedText = viewModel::updateSelectedText,
                            onDeleteSelectedText = viewModel::deleteSelectedText,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.STICKERS -> StickersPanel(
                            editState = uiState.editState,
                            selectedStickerId = uiState.selectedStickerId,
                            onAddSticker = viewModel::addSticker,
                            onUpdateSelectedSticker = viewModel::updateSelectedSticker,
                            onDeleteSelectedSticker = viewModel::deleteSelectedSticker,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                        EditorTool.FRAME -> FramePanel(
                            editState = uiState.editState,
                            onSelectStyle = viewModel::setFrameStyle,
                            onThicknessChange = viewModel::setFrameThickness,
                            onCornerRadiusChange = viewModel::setFrameCornerRadius,
                            onSelectColor = viewModel::setFrameColor,
                            onDragEnd = viewModel::endContinuousEdit
                        )
                    }
                }

                HorizontalDivider(color = StudioBorder.copy(alpha = 0.45f))

                // Bottom Tool Selector Strip
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(EditorTool.entries, key = { it.name }) { tool ->
                        val selected = uiState.activeTool == tool
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) AmberPrimary.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.7f)) else null,
                            modifier = Modifier
                                .testTag("tool_${tool.name.lowercase()}")
                                .clickable { viewModel.selectTool(tool) }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = toolIcon(tool),
                                    contentDescription = tool.label,
                                    tint = if (selected) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = tool.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showExportSheet) {
        ExportBottomSheet(
            config = uiState.exportConfig,
            isExporting = uiState.isExporting,
            onUpdateConfig = viewModel::updateExportConfig,
            onSaveToGallery = viewModel::exportToGallery,
            onShare = viewModel::shareCurrentEdit,
            onDismiss = { viewModel.setShowExportSheet(false) }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = StudioSurface,
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.navigateHome()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCoral, contentColor = Color.White)
                ) {
                    Text(stringResource(R.string.discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    hasChanges: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onResetAll: () -> Unit,
    onExportClick: () -> Unit
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.editor_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // Undo & Redo
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("editor_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.editor_undo),
                    tint = if (canUndo) MaterialTheme.colorScheme.onSurface else StudioBorder
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("editor_redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = stringResource(R.string.editor_redo),
                    tint = if (canRedo) MaterialTheme.colorScheme.onSurface else StudioBorder
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Hold-to-Compare Original button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitFirstDown(requireUnconsumed = false)
                                onCompareChanged(true)
                                waitForUpOrCancellation()
                                onCompareChanged(false)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Compare,
                    contentDescription = stringResource(R.string.editor_compare),
                    tint = if (hasChanges) MaterialTheme.colorScheme.onSurface else StudioBorder,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onResetAll,
                enabled = hasChanges,
                modifier = Modifier.testTag("editor_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = stringResource(R.string.editor_reset),
                    tint = if (hasChanges) MaterialTheme.colorScheme.onSurface else StudioBorder
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Button(
                onClick = onExportClick,
                modifier = Modifier
                    .height(38.dp)
                    .padding(end = 6.dp)
                    .testTag("editor_export_button"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = Color(0xFF1A1102)
                )
            ) {
                Text(
                    text = stringResource(R.string.editor_export),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

private fun toolIcon(tool: EditorTool): ImageVector = when (tool) {
    EditorTool.FILTERS -> Icons.Outlined.PhotoFilter
    EditorTool.ADJUST -> Icons.Outlined.Tune
    EditorTool.CROP -> Icons.Outlined.Crop
    EditorTool.EFFECTS -> Icons.Outlined.AutoFixHigh
    EditorTool.DRAW -> Icons.Outlined.Brush
    EditorTool.TEXT -> Icons.Outlined.TextFields
    EditorTool.STICKERS -> Icons.Outlined.EmojiEmotions
    EditorTool.FRAME -> Icons.Outlined.FilterFrames
}
