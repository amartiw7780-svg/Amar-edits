package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.ColorMatrixEngine
import com.example.model.BrushStroke
import com.example.model.BrushStyle
import com.example.model.EditState
import com.example.model.EditorTool
import com.example.model.FrameStyle
import com.example.model.LightLeakType
import com.example.model.NormalizedPoint
import com.example.model.NormalizedRect
import com.example.model.StickerOverlay
import com.example.model.TextOverlay
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ObsidianCanvas
import com.example.viewmodel.BrushToolConfig
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE
}

@Composable
fun EditorCanvas(
    previewBitmap: Bitmap?,
    blurredBitmap: Bitmap?,
    isLoading: Boolean,
    editState: EditState,
    activeTool: EditorTool,
    brushConfig: BrushToolConfig,
    selectedTextId: String?,
    selectedStickerId: String?,
    isComparingOriginal: Boolean,
    onAddStroke: (BrushStroke) -> Unit,
    onSelectText: (String?) -> Unit,
    onMoveText: (String, Float, Float) -> Unit,
    onDeleteText: () -> Unit,
    onSelectSticker: (String?) -> Unit,
    onMoveSticker: (String, Float, Float) -> Unit,
    onDeleteSticker: () -> Unit,
    onUpdateCropRect: (NormalizedRect) -> Unit,
    onBeginContinuousEdit: () -> Unit,
    onEndContinuousEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val activeDrawPoints = remember { mutableStateListOf<NormalizedPoint>() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .clipToBounds()
            .pointerInput(activeTool) {
                if (activeTool != EditorTool.DRAW && activeTool != EditorTool.CROP) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        onTap = {
                            onSelectText(null)
                            onSelectSticker(null)
                        }
                    )
                }
            }
            .pointerInput(activeTool) {
                if (activeTool != EditorTool.DRAW && activeTool != EditorTool.CROP) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                        zoomScale = nextScale
                        panOffset = if (nextScale > 1.01f) {
                            Offset(
                                (panOffset.x + pan.x).coerceIn(-size.width * 0.6f, size.width * 0.6f),
                                (panOffset.y + pan.y).coerceIn(-size.height * 0.6f, size.height * 0.6f)
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading || previewBitmap == null) {
            CircularProgressIndicator(color = AmberPrimary)
            return@BoxWithConstraints
        }

        val displayBitmap = remember(previewBitmap, blurredBitmap, editState.effects.blurRadius, isComparingOriginal) {
            if (!isComparingOriginal && editState.effects.blurRadius > 0.5f && blurredBitmap != null) {
                blurredBitmap
            } else {
                previewBitmap
            }
        }
        val imageBitmap = remember(displayBitmap) { displayBitmap.asImageBitmap() }

        val rot90 = editState.transform.rotation90
        val rotatedBaseAspect = if (rot90 % 180 == 0) {
            previewBitmap.width.toFloat() / previewBitmap.height.toFloat()
        } else {
            previewBitmap.height.toFloat() / previewBitmap.width.toFloat()
        }

        val showCropOverlay = activeTool == EditorTool.CROP && !isComparingOriginal
        val cropRect = editState.transform.cropRect
        val effectiveAspect = if (!showCropOverlay && !cropRect.isFull && !isComparingOriginal) {
            rotatedBaseAspect * (cropRect.width / cropRect.height)
        } else {
            rotatedBaseAspect
        }

        // Frame padding calculation
        val frame = editState.frame
        val applyFrame = !isComparingOriginal && !showCropOverlay && frame.style != FrameStyle.NONE
        val density = LocalDensity.current
        val availW = with(density) { (maxWidth - 28.dp).toPx().coerceAtLeast(100f) }
        val availH = with(density) { (maxHeight - 24.dp).toPx().coerceAtLeast(100f) }

        val (photoW, photoH) = fitAspect(availW, availH, effectiveAspect)
        val photoMinDim = min(photoW, photoH)

        val framePadPx = if (applyFrame) photoMinDim * frame.thickness else 0f
        val padLeft = if (applyFrame && frame.style != FrameStyle.CINEMA) framePadPx else 0f
        val padRight = if (applyFrame && frame.style != FrameStyle.CINEMA) framePadPx else 0f
        val padTop = when {
            !applyFrame -> 0f
            frame.style == FrameStyle.CINEMA -> photoH * (0.08f + frame.thickness * 0.45f)
            else -> framePadPx
        }
        val padBottom = when {
            !applyFrame -> 0f
            frame.style == FrameStyle.POLAROID -> framePadPx * 3.1f
            frame.style == FrameStyle.CINEMA -> photoH * (0.08f + frame.thickness * 0.45f)
            else -> framePadPx
        }

        val totalW = photoW + padLeft + padRight
        val totalH = photoH + padTop + padBottom
        val fitScale = min(availW / totalW, availH / totalH).coerceAtMost(1f)
        val finalPhotoW = photoW * fitScale
        val finalPhotoH = photoH * fitScale
        val finalPadL = padLeft * fitScale
        val finalPadR = padRight * fitScale
        val finalPadT = padTop * fitScale
        val finalPadB = padBottom * fitScale

        val colorMatrixFilter = remember(editState.filterId, editState.filterIntensity, editState.adjustments, editState.effects.duotoneColor, editState.effects.duotoneIntensity) {
            ColorFilter.colorMatrix(ColorMatrixEngine.buildComposeColorMatrix(editState))
        }

        val cornerRadiusDp = with(density) {
            val r = if (applyFrame && frame.style == FrameStyle.ROUNDED) {
                min(finalPhotoW, finalPhotoH) * max(0.04f, frame.cornerRadius)
            } else if (applyFrame) {
                min(finalPhotoW, finalPhotoH) * frame.cornerRadius
            } else 0f
            r.toDp()
        }

        // Outer Framed Stage
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = if (showCropOverlay || activeTool == EditorTool.DRAW) 1f else zoomScale
                    scaleY = if (showCropOverlay || activeTool == EditorTool.DRAW) 1f else zoomScale
                    translationX = if (showCropOverlay || activeTool == EditorTool.DRAW) 0f else panOffset.x
                    translationY = if (showCropOverlay || activeTool == EditorTool.DRAW) 0f else panOffset.y
                }
                .size(
                    width = with(density) { (finalPhotoW + finalPadL + finalPadR).toDp() },
                    height = with(density) { (finalPhotoH + finalPadT + finalPadB).toDp() }
                )
                .background(
                    if (applyFrame) {
                        if (frame.style == FrameStyle.CINEMA) Color.Black else Color(frame.colorArgb)
                    } else Color.Transparent
                )
                .padding(
                    start = with(density) { finalPadL.toDp() },
                    end = with(density) { finalPadR.toDp() },
                    top = with(density) { finalPadT.toDp() },
                    bottom = with(density) { finalPadB.toDp() }
                )
        ) {
            // Photo Viewport
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadiusDp))
                    .clipToBounds()
            ) {
                // Base Photo Layer with geometry & crop
                val straightenDeg = if (isComparingOriginal) 0f else editState.transform.straightenDegrees
                val rad = Math.toRadians(abs(straightenDeg).toDouble())
                val autoZoom = if (abs(straightenDeg) > 0.05f) {
                    (cos(rad) + sin(rad) * max(rotatedBaseAspect, 1f / rotatedBaseAspect)).toFloat()
                } else 1f

                val cropZoomX = if (!showCropOverlay && !cropRect.isFull && !isComparingOriginal) 1f / cropRect.width else 1f
                val cropZoomY = if (!showCropOverlay && !cropRect.isFull && !isComparingOriginal) 1f / cropRect.height else 1f
                val cropShiftX = if (!showCropOverlay && !cropRect.isFull && !isComparingOriginal) {
                    (0.5f - (cropRect.left + cropRect.width / 2f)) * finalPhotoW * cropZoomX
                } else 0f
                val cropShiftY = if (!showCropOverlay && !cropRect.isFull && !isComparingOriginal) {
                    (0.5f - (cropRect.top + cropRect.height / 2f)) * finalPhotoH * cropZoomY
                } else 0f

                val swapScale = if (rot90 % 180 != 0) {
                    val natAspect = previewBitmap.width.toFloat() / previewBitmap.height.toFloat()
                    if (natAspect >= 1f) natAspect else 1f / natAspect
                } else 1f

                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    colorFilter = if (isComparingOriginal) null else colorMatrixFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (!isComparingOriginal) {
                                val fx = if (editState.transform.flipHorizontal) -1f else 1f
                                val fy = if (editState.transform.flipVertical) -1f else 1f
                                scaleX = fx * autoZoom * cropZoomX * swapScale
                                scaleY = fy * autoZoom * cropZoomY * swapScale
                                rotationZ = rot90.toFloat() + straightenDeg
                                translationX = cropShiftX
                                translationY = cropShiftY
                            }
                        }
                )

                // Visual Effects + Freehand Drawing Layer
                if (!isComparingOriginal) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeTool, brushConfig) {
                                if (activeTool == EditorTool.DRAW) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            activeDrawPoints.clear()
                                            activeDrawPoints.add(
                                                NormalizedPoint(
                                                    (start.x / size.width).coerceIn(0f, 1f),
                                                    (start.y / size.height).coerceIn(0f, 1f)
                                                )
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val pt = NormalizedPoint(
                                                (change.position.x / size.width).coerceIn(0f, 1f),
                                                (change.position.y / size.height).coerceIn(0f, 1f)
                                            )
                                            val last = activeDrawPoints.lastOrNull()
                                            if (last == null || hypot(pt.x - last.x, pt.y - last.y) > 0.004f) {
                                                activeDrawPoints.add(pt)
                                            }
                                        },
                                        onDragEnd = {
                                            if (activeDrawPoints.size >= 2) {
                                                onAddStroke(
                                                    BrushStroke(
                                                        points = activeDrawPoints.toList(),
                                                        colorArgb = brushConfig.colorArgb,
                                                        widthNormalized = brushConfig.widthNormalized,
                                                        opacity = brushConfig.opacity,
                                                        style = brushConfig.style
                                                    )
                                                )
                                            }
                                            activeDrawPoints.clear()
                                        },
                                        onDragCancel = { activeDrawPoints.clear() }
                                    )
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val minDim = min(w, h)

                        // Vignette
                        if (editState.effects.vignette > 0.01f) {
                            val v = editState.effects.vignette
                            drawRect(
                                brush = Brush.radialGradient(
                                    0.35f to Color.Transparent,
                                    0.72f to Color.Black.copy(alpha = v * 0.32f),
                                    1.0f to Color.Black.copy(alpha = v * 0.88f),
                                    center = Offset(w / 2f, h / 2f),
                                    radius = max(w, h) * 0.78f
                                )
                            )
                        }

                        // Light Leak
                        if (editState.effects.lightLeak != LightLeakType.NONE && editState.effects.lightLeakIntensity > 0.01f) {
                            val colors = editState.effects.lightLeak.colors.map { c ->
                                c.copy(alpha = c.alpha * editState.effects.lightLeakIntensity * 0.58f)
                            }
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = colors,
                                    start = Offset.Zero,
                                    end = Offset(w * 0.85f, h * 0.85f)
                                )
                            )
                        }

                        // Film Grain Preview
                        if (editState.effects.grain > 0.01f) {
                            val rnd = Random(4242)
                            val dotStep = max(5f, minDim / 75f)
                            val maxAlpha = editState.effects.grain * 0.32f
                            var gy = 0f
                            while (gy < h) {
                                var gx = 0f
                                while (gx < w) {
                                    val c = if (rnd.nextBoolean()) Color.White else Color.Black
                                    drawRect(
                                        color = c.copy(alpha = rnd.nextFloat() * maxAlpha),
                                        topLeft = Offset(gx, gy),
                                        size = Size(dotStep * 0.6f, dotStep * 0.6f)
                                    )
                                    gx += dotStep * 2.1f
                                }
                                gy += dotStep * 2.1f
                            }
                        }

                        // Committed Strokes
                        editState.strokes.forEach { stroke ->
                            drawStrokeOnComposeCanvas(stroke, w, h, minDim)
                        }

                        // Live Active Stroke
                        if (activeDrawPoints.size >= 2) {
                            val liveStroke = BrushStroke(
                                points = activeDrawPoints.toList(),
                                colorArgb = brushConfig.colorArgb,
                                widthNormalized = brushConfig.widthNormalized,
                                opacity = brushConfig.opacity,
                                style = brushConfig.style
                            )
                            drawStrokeOnComposeCanvas(liveStroke, w, h, minDim)
                        }
                    }

                    // Sticker Overlays
                    editState.stickerOverlays.forEach { sticker ->
                        DraggableStickerOverlay(
                            sticker = sticker,
                            canvasWidthPx = finalPhotoW,
                            canvasHeightPx = finalPhotoH,
                            isSelected = selectedStickerId == sticker.id && activeTool != EditorTool.DRAW,
                            enabled = activeTool != EditorTool.DRAW && activeTool != EditorTool.CROP,
                            onSelect = { onSelectSticker(sticker.id) },
                            onDragStart = onBeginContinuousEdit,
                            onDrag = { dx, dy -> onMoveSticker(sticker.id, dx, dy) },
                            onDragEnd = onEndContinuousEdit,
                            onDelete = onDeleteSticker
                        )
                    }

                    // Text Overlays
                    editState.textOverlays.forEach { overlay ->
                        DraggableTextOverlay(
                            overlay = overlay,
                            canvasWidthPx = finalPhotoW,
                            canvasHeightPx = finalPhotoH,
                            isSelected = selectedTextId == overlay.id && activeTool != EditorTool.DRAW,
                            enabled = activeTool != EditorTool.DRAW && activeTool != EditorTool.CROP,
                            onSelect = { onSelectText(overlay.id) },
                            onDragStart = onBeginContinuousEdit,
                            onDrag = { dx, dy -> onMoveText(overlay.id, dx, dy) },
                            onDragEnd = onEndContinuousEdit,
                            onDelete = onDeleteText
                        )
                    }

                    // Interactive Crop Overlay
                    if (showCropOverlay) {
                        CropOverlayLayer(
                            cropRect = cropRect,
                            aspectRatio = editState.transform.aspectRatio.ratio,
                            canvasAspect = rotatedBaseAspect,
                            onCropStart = onBeginContinuousEdit,
                            onCropChange = onUpdateCropRect,
                            onCropEnd = onEndContinuousEdit
                        )
                    }
                }
            }
        }

        // "ORIGINAL" indicator badge during comparison hold
        if (isComparingOriginal) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .border(1.dp, AmberPrimary, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = stringResource(R.string.editor_original_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokeOnComposeCanvas(
    stroke: BrushStroke,
    w: Float,
    h: Float,
    minDim: Float
) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        moveTo(stroke.points[0].x * w, stroke.points[0].y * h)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val curr = stroke.points[i]
            val midX = ((prev.x + curr.x) / 2f) * w
            val midY = ((prev.y + curr.y) / 2f) * h
            quadraticTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = stroke.points.last()
        lineTo(last.x * w, last.y * h)
    }
    val strokePx = (stroke.widthNormalized * minDim).coerceAtLeast(2f)
    val baseColor = Color(stroke.colorArgb)
    val alpha = stroke.opacity * if (stroke.style == BrushStyle.HIGHLIGHTER) 0.45f else 1f

    if (stroke.style == BrushStyle.NEON) {
        drawPath(
            path = path,
            color = baseColor.copy(alpha = alpha * 0.42f),
            style = Stroke(width = strokePx * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = baseColor.copy(alpha = alpha * 0.72f),
            style = Stroke(width = strokePx * 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = alpha * 0.95f),
            style = Stroke(width = strokePx * 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    } else {
        drawPath(
            path = path,
            color = baseColor.copy(alpha = alpha),
            style = Stroke(
                width = strokePx,
                cap = if (stroke.style == BrushStyle.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun DraggableTextOverlay(
    overlay: TextOverlay,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isSelected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onDelete: () -> Unit
) {
    val minDim = min(canvasWidthPx, canvasHeightPx)
    val density = LocalDensity.current
    val fontSizeSp = with(density) { (minDim * 0.068f * overlay.fontScale).toSp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = (overlay.x * canvasWidthPx).roundToInt(),
                        y = (overlay.y * canvasHeightPx).roundToInt()
                    )
                }
                .graphicsLayer {
                    translationX = -size.width / 2f
                    translationY = -size.height / 2f
                    rotationZ = overlay.rotationDegrees
                }
                .then(
                    if (enabled) {
                        Modifier
                            .pointerInput(overlay.id, canvasWidthPx, canvasHeightPx) {
                                detectTapGestures(onTap = { onSelect() })
                            }
                            .pointerInput(overlay.id, canvasWidthPx, canvasHeightPx) {
                                detectDragGestures(
                                    onDragStart = {
                                        onSelect()
                                        onDragStart()
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDrag(dragAmount.x / canvasWidthPx, dragAmount.y / canvasHeightPx)
                                    },
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragEnd
                                )
                            }
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .then(
                        if (isSelected) {
                            Modifier.border(1.5.dp, AmberPrimary, RoundedCornerShape(10.dp))
                        } else Modifier
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (overlay.backgroundColorArgb != null) {
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(overlay.backgroundColorArgb).copy(alpha = overlay.opacity * 0.92f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            } else Modifier
                        )
                ) {
                    Text(
                        text = overlay.text,
                        color = Color(overlay.textColorArgb).copy(alpha = overlay.opacity),
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            fontFamily = overlay.font.fontFamily,
                            fontSize = fontSizeSp,
                            shadow = if (overlay.hasShadow && overlay.backgroundColorArgb == null) {
                                Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 3f), 8f)
                            } else null
                        )
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-8).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AmberPrimary)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove text",
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DraggableStickerOverlay(
    sticker: StickerOverlay,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isSelected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onDelete: () -> Unit
) {
    val minDim = min(canvasWidthPx, canvasHeightPx)
    val density = LocalDensity.current
    val emojiSp = with(density) { (minDim * 0.125f * sticker.scale).toSp() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = (sticker.x * canvasWidthPx).roundToInt(),
                        y = (sticker.y * canvasHeightPx).roundToInt()
                    )
                }
                .graphicsLayer {
                    translationX = -size.width / 2f
                    translationY = -size.height / 2f
                    rotationZ = sticker.rotationDegrees
                }
                .then(
                    if (enabled) {
                        Modifier
                            .pointerInput(sticker.id, canvasWidthPx, canvasHeightPx) {
                                detectTapGestures(onTap = { onSelect() })
                            }
                            .pointerInput(sticker.id, canvasWidthPx, canvasHeightPx) {
                                detectDragGestures(
                                    onDragStart = {
                                        onSelect()
                                        onDragStart()
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDrag(dragAmount.x / canvasWidthPx, dragAmount.y / canvasHeightPx)
                                    },
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragEnd
                                )
                            }
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .then(
                        if (isSelected) {
                            Modifier.border(1.5.dp, AmberPrimary, RoundedCornerShape(12.dp))
                        } else Modifier
                    )
                    .padding(6.dp)
            ) {
                Text(
                    text = sticker.symbol,
                    fontSize = emojiSp
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-8).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AmberPrimary)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove sticker",
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CropOverlayLayer(
    cropRect: NormalizedRect,
    aspectRatio: Float?,
    canvasAspect: Float,
    onCropStart: () -> Unit,
    onCropChange: (NormalizedRect) -> Unit,
    onCropEnd: () -> Unit
) {
    var activeHandle by remember { mutableStateOf<CropHandle?>(null) }
    var currentRect by remember(cropRect) { mutableStateOf(cropRect) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(aspectRatio, canvasAspect) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val nx = offset.x / size.width
                        val ny = offset.y / size.height
                        val r = currentRect
                        val thresh = 0.12f
                        activeHandle = when {
                            hypot(nx - r.left, ny - r.top) < thresh -> CropHandle.TOP_LEFT
                            hypot(nx - r.right, ny - r.top) < thresh -> CropHandle.TOP_RIGHT
                            hypot(nx - r.left, ny - r.bottom) < thresh -> CropHandle.BOTTOM_LEFT
                            hypot(nx - r.right, ny - r.bottom) < thresh -> CropHandle.BOTTOM_RIGHT
                            nx in r.left..r.right && ny in r.top..r.bottom -> CropHandle.MOVE
                            else -> null
                        }
                        if (activeHandle != null) onCropStart()
                    },
                    onDrag = { change, dragAmount ->
                        val handle = activeHandle ?: return@detectDragGestures
                        change.consume()
                        val dx = dragAmount.x / size.width
                        val dy = dragAmount.y / size.height
                        val minSize = 0.16f
                        var l = currentRect.left
                        var t = currentRect.top
                        var r = currentRect.right
                        var b = currentRect.bottom

                        when (handle) {
                            CropHandle.MOVE -> {
                                val w = r - l
                                val h = b - t
                                l = (l + dx).coerceIn(0f, 1f - w)
                                t = (t + dy).coerceIn(0f, 1f - h)
                                r = l + w
                                b = t + h
                            }
                            CropHandle.TOP_LEFT -> {
                                l = (l + dx).coerceIn(0f, r - minSize)
                                t = (t + dy).coerceIn(0f, b - minSize)
                                if (aspectRatio != null) {
                                    val targetNormRatio = aspectRatio / canvasAspect
                                    val newH = ((r - l) / targetNormRatio).coerceIn(minSize, b)
                                    t = (b - newH).coerceAtLeast(0f)
                                    l = (r - (b - t) * targetNormRatio).coerceAtLeast(0f)
                                }
                            }
                            CropHandle.TOP_RIGHT -> {
                                r = (r + dx).coerceIn(l + minSize, 1f)
                                t = (t + dy).coerceIn(0f, b - minSize)
                                if (aspectRatio != null) {
                                    val targetNormRatio = aspectRatio / canvasAspect
                                    val newH = ((r - l) / targetNormRatio).coerceIn(minSize, b)
                                    t = (b - newH).coerceAtLeast(0f)
                                    r = (l + (b - t) * targetNormRatio).coerceAtMost(1f)
                                }
                            }
                            CropHandle.BOTTOM_LEFT -> {
                                l = (l + dx).coerceIn(0f, r - minSize)
                                b = (b + dy).coerceIn(t + minSize, 1f)
                                if (aspectRatio != null) {
                                    val targetNormRatio = aspectRatio / canvasAspect
                                    val newH = ((r - l) / targetNormRatio).coerceIn(minSize, 1f - t)
                                    b = (t + newH).coerceAtMost(1f)
                                    l = (r - (b - t) * targetNormRatio).coerceAtLeast(0f)
                                }
                            }
                            CropHandle.BOTTOM_RIGHT -> {
                                r = (r + dx).coerceIn(l + minSize, 1f)
                                b = (b + dy).coerceIn(t + minSize, 1f)
                                if (aspectRatio != null) {
                                    val targetNormRatio = aspectRatio / canvasAspect
                                    val newH = ((r - l) / targetNormRatio).coerceIn(minSize, 1f - t)
                                    b = (t + newH).coerceAtMost(1f)
                                    r = (l + (b - t) * targetNormRatio).coerceAtMost(1f)
                                }
                            }
                        }
                        val next = NormalizedRect(l, t, r, b)
                        currentRect = next
                        onCropChange(next)
                    },
                    onDragEnd = {
                        activeHandle = null
                        onCropEnd()
                    },
                    onDragCancel = {
                        activeHandle = null
                        onCropEnd()
                    }
                )
            }
    ) {
        val l = cropRect.left * size.width
        val t = cropRect.top * size.height
        val r = cropRect.right * size.width
        val b = cropRect.bottom * size.height
        val cw = r - l
        val ch = b - t

        // Dimmed outside regions
        val scrim = Color.Black.copy(alpha = 0.62f)
        drawRect(scrim, Offset(0f, 0f), Size(size.width, t))
        drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(scrim, Offset(0f, t), Size(l, ch))
        drawRect(scrim, Offset(r, t), Size(size.width - r, ch))

        // Rule of thirds grid
        val gridColor = Color.White.copy(alpha = 0.42f)
        drawLine(gridColor, Offset(l + cw / 3f, t), Offset(l + cw / 3f, b), strokeWidth = 1f)
        drawLine(gridColor, Offset(l + cw * 2f / 3f, t), Offset(l + cw * 2f / 3f, b), strokeWidth = 1f)
        drawLine(gridColor, Offset(l, t + ch / 3f), Offset(r, t + ch / 3f), strokeWidth = 1f)
        drawLine(gridColor, Offset(l, t + ch * 2f / 3f), Offset(r, t + ch * 2f / 3f), strokeWidth = 1f)

        // Outer border
        drawRect(
            color = Color.White.copy(alpha = 0.9f),
            topLeft = Offset(l, t),
            size = Size(cw, ch),
            style = Stroke(width = 2.dp.toPx())
        )

        // Crisp amber corner brackets
        val bracketLen = 20.dp.toPx()
        val bracketStroke = 3.5.dp.toPx()
        // Top-Left
        drawLine(AmberPrimary, Offset(l, t), Offset(l + bracketLen, t), bracketStroke)
        drawLine(AmberPrimary, Offset(l, t), Offset(l, t + bracketLen), bracketStroke)
        // Top-Right
        drawLine(AmberPrimary, Offset(r, t), Offset(r - bracketLen, t), bracketStroke)
        drawLine(AmberPrimary, Offset(r, t), Offset(r, t + bracketLen), bracketStroke)
        // Bottom-Left
        drawLine(AmberPrimary, Offset(l, b), Offset(l + bracketLen, b), bracketStroke)
        drawLine(AmberPrimary, Offset(l, b), Offset(l, b - bracketLen), bracketStroke)
        // Bottom-Right
        drawLine(AmberPrimary, Offset(r, b), Offset(r - bracketLen, b), bracketStroke)
        drawLine(AmberPrimary, Offset(r, b), Offset(r, b - bracketLen), bracketStroke)
    }
}

private fun fitAspect(maxW: Float, maxH: Float, aspect: Float): Pair<Float, Float> {
    val safeAspect = aspect.coerceIn(0.2f, 5f)
    val boxAspect = maxW / maxH
    return if (safeAspect > boxAspect) {
        maxW to (maxW / safeAspect)
    } else {
        (maxH * safeAspect) to maxH
    }
}
