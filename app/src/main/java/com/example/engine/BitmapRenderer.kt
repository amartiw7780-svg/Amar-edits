package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.model.BrushStyle
import com.example.model.CollageLayout
import com.example.model.CollageState
import com.example.model.EditState
import com.example.model.ExportConfig
import com.example.model.ExportFormat
import com.example.model.FrameStyle
import com.example.model.LightLeakType
import com.example.model.PhotoSource
import com.example.model.RecentCreation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object BitmapRenderer {

    suspend fun loadBitmap(
        context: Context,
        source: PhotoSource,
        maxDimension: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            when (source) {
                is PhotoSource.Sample -> decodeSampledResource(context, source.resId, maxDimension)
                is PhotoSource.GalleryUri -> decodeSampledUri(context, source.uri, maxDimension)
                is PhotoSource.LocalFile -> decodeSampledFile(source.path, maxDimension)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledResource(context: Context, resId: Int, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)
        val sampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeResource(context.resources, resId, decodeOpts) ?: return null
        return scaleDownIfNeeded(raw, maxDim)
    }

    private fun decodeSampledUri(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val oriented = applyExifOrientation(decoded, orientation)
        return scaleDownIfNeeded(oriented, maxDim)
    }

    private fun decodeSampledFile(path: String, maxDim: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
        val orientation = try {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val oriented = applyExifOrientation(decoded, orientation)
        return scaleDownIfNeeded(oriented, maxDim)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while (largest / (inSampleSize * 2) >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Renders the complete editing pipeline onto a fresh high-resolution Bitmap.
     */
    suspend fun renderEditedBitmap(
        context: Context,
        source: Bitmap,
        editState: EditState,
        maxDimension: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        val working = scaleDownIfNeeded(source, maxDimension)

        // 1. Rotation 90 + Flip + Straighten
        val transformed = applyGeometryTransform(working, editState)

        // 2. Crop
        val crop = editState.transform.cropRect
        val cropX = (crop.left * transformed.width).roundToInt().coerceIn(0, transformed.width - 1)
        val cropY = (crop.top * transformed.height).roundToInt().coerceIn(0, transformed.height - 1)
        val cropW = (crop.width * transformed.width).roundToInt().coerceIn(1, transformed.width - cropX)
        val cropH = (crop.height * transformed.height).roundToInt().coerceIn(1, transformed.height - cropY)
        val cropped = if (!crop.isFull) {
            Bitmap.createBitmap(transformed, cropX, cropY, cropW, cropH)
        } else {
            transformed
        }

        // 3. Color Matrix (Filter + Adjustments + Duotone)
        val colorProcessed = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(colorProcessed)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrixEngine.buildAndroidColorMatrix(editState))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)

        // 4. Optional Soft Blur (pure Kotlin fast box blur)
        val blurredBitmap = if (editState.effects.blurRadius > 0.5f) {
            val scaledRadius = ((editState.effects.blurRadius / 25f) * (min(colorProcessed.width, colorProcessed.height) / 36f))
                .roundToInt().coerceIn(1, 24)
            fastBoxBlur(colorProcessed, scaledRadius)
        } else {
            colorProcessed
        }

        val finalCanvas = Canvas(blurredBitmap)
        val w = blurredBitmap.width.toFloat()
        val h = blurredBitmap.height.toFloat()
        val minDim = min(w, h)

        // 5. Vignette
        if (editState.effects.vignette > 0.01f) {
            val v = editState.effects.vignette.coerceIn(0f, 1f)
            val radius = max(w, h) * 0.78f
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, h / 2f, radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((v * 80).roundToInt(), 0, 0, 0),
                        Color.argb((v * 225).roundToInt(), 0, 0, 0)
                    ),
                    floatArrayOf(0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            finalCanvas.drawRect(0f, 0f, w, h, vignettePaint)
        }

        // 6. Light Leak
        if (editState.effects.lightLeak != LightLeakType.NONE && editState.effects.lightLeakIntensity > 0.01f) {
            val colors = editState.effects.lightLeak.colors.map { c ->
                val argb = c.toArgb()
                val alpha = (Color.alpha(argb) * editState.effects.lightLeakIntensity * 0.65f).roundToInt()
                Color.argb(alpha, Color.red(argb), Color.green(argb), Color.blue(argb))
            }.toIntArray()
            val leakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, w * 0.85f, h * 0.85f, colors, null, Shader.TileMode.CLAMP)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            finalCanvas.drawRect(0f, 0f, w, h, leakPaint)
        }

        // 7. Film Grain
        if (editState.effects.grain > 0.01f) {
            drawFilmGrain(finalCanvas, blurredBitmap.width, blurredBitmap.height, editState.effects.grain)
        }

        // 8. Freehand Brush Strokes
        editState.strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val path = Path().apply {
                    moveTo(stroke.points[0].x * w, stroke.points[0].y * h)
                    for (i in 1 until stroke.points.size) {
                        val prev = stroke.points[i - 1]
                        val curr = stroke.points[i]
                        val midX = ((prev.x + curr.x) / 2f) * w
                        val midY = ((prev.y + curr.y) / 2f) * h
                        quadTo(prev.x * w, prev.y * h, midX, midY)
                    }
                    val last = stroke.points.last()
                    lineTo(last.x * w, last.y * h)
                }
                val strokeWidthPx = (stroke.widthNormalized * minDim).coerceAtLeast(2f)
                val baseAlpha = (stroke.opacity * if (stroke.style == BrushStyle.HIGHLIGHTER) 0.45f else 1f)
                    .coerceIn(0f, 1f)

                if (stroke.style == BrushStyle.NEON) {
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeWidthPx * 2.1f
                        color = stroke.colorArgb
                        alpha = (baseAlpha * 165).roundToInt()
                        maskFilter = BlurMaskFilter(strokeWidthPx * 0.9f, BlurMaskFilter.Blur.NORMAL)
                    }
                    finalCanvas.drawPath(path, glowPaint)

                    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeWidthPx * 0.65f
                        color = Color.WHITE
                        alpha = (baseAlpha * 240).roundToInt()
                    }
                    finalCanvas.drawPath(path, corePaint)
                } else {
                    val brushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = if (stroke.style == BrushStyle.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeWidthPx
                        color = stroke.colorArgb
                        alpha = (baseAlpha * 255).roundToInt()
                    }
                    finalCanvas.drawPath(path, brushPaint)
                }
            }
        }

        // 9. Stickers
        editState.stickerOverlays.forEach { sticker ->
            finalCanvas.save()
            finalCanvas.translate(sticker.x * w, sticker.y * h)
            finalCanvas.rotate(sticker.rotationDegrees)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = minDim * 0.13f * sticker.scale
                textAlign = Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val baselineOffset = -(fm.ascent + fm.descent) / 2f
            finalCanvas.drawText(sticker.symbol, 0f, baselineOffset, textPaint)
            finalCanvas.restore()
        }

        // 10. Text Overlays
        editState.textOverlays.forEach { overlay ->
            if (overlay.text.isNotBlank()) {
                finalCanvas.save()
                finalCanvas.translate(overlay.x * w, overlay.y * h)
                finalCanvas.rotate(overlay.rotationDegrees)

                val typeface = try {
                    ResourcesCompat.getFont(context, overlay.font.fontRes) ?: Typeface.DEFAULT_BOLD
                } catch (_: Exception) {
                    Typeface.DEFAULT_BOLD
                }

                val textSizePx = minDim * 0.072f * overlay.fontScale
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.typeface = typeface
                    textSize = textSizePx
                    color = overlay.textColorArgb
                    alpha = (overlay.opacity * 255).roundToInt().coerceIn(0, 255)
                    textAlign = Paint.Align.CENTER
                    if (overlay.hasShadow && overlay.backgroundColorArgb == null) {
                        setShadowLayer(textSizePx * 0.16f, 0f, textSizePx * 0.06f, Color.argb(180, 0, 0, 0))
                    }
                }

                val lines = overlay.text.split("\n")
                val lineHeight = textSizePx * 1.24f
                val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
                val totalHeight = lineHeight * lines.size

                overlay.backgroundColorArgb?.let { bgColor ->
                    val padH = textSizePx * 0.48f
                    val padV = textSizePx * 0.28f
                    val bgRect = RectF(
                        -maxWidth / 2f - padH,
                        -totalHeight / 2f - padV,
                        maxWidth / 2f + padH,
                        totalHeight / 2f + padV
                    )
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = bgColor
                        alpha = (overlay.opacity * 235).roundToInt().coerceIn(0, 255)
                    }
                    finalCanvas.drawRoundRect(bgRect, textSizePx * 0.28f, textSizePx * 0.28f, bgPaint)
                }

                val fm = textPaint.fontMetrics
                val startY = -totalHeight / 2f + (lineHeight / 2f) - (fm.ascent + fm.descent) / 2f
                lines.forEachIndexed { idx, line ->
                    finalCanvas.drawText(line, 0f, startY + idx * lineHeight, textPaint)
                }
                finalCanvas.restore()
            }
        }

        // 11. Frame / Border
        applyFrame(blurredBitmap, editState)
    }

    private fun applyGeometryTransform(bitmap: Bitmap, editState: EditState): Bitmap {
        val t = editState.transform
        if (t.rotation90 == 0 && t.straightenDegrees == 0f && !t.flipHorizontal && !t.flipVertical) {
            return bitmap
        }

        // First apply 90-deg rotation and flips
        val matrix = Matrix()
        val sx = if (t.flipHorizontal) -1f else 1f
        val sy = if (t.flipVertical) -1f else 1f
        matrix.postScale(sx, sy, bitmap.width / 2f, bitmap.height / 2f)
        if (t.rotation90 != 0) {
            matrix.postRotate(t.rotation90.toFloat())
        }
        val base = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)

        if (abs(t.straightenDegrees) < 0.05f) return base

        // Apply straighten rotation with auto-zoom so no black corners appear
        val rad = Math.toRadians(abs(t.straightenDegrees).toDouble())
        val w = base.width.toFloat()
        val h = base.height.toFloat()
        val scale = (cos(rad) + sin(rad) * max(w / h, h / w)).toFloat()
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val straightMatrix = Matrix().apply {
            postTranslate(-w / 2f, -h / 2f)
            postScale(scale, scale)
            postRotate(t.straightenDegrees)
            postTranslate(w / 2f, h / 2f)
        }
        c.drawBitmap(base, straightMatrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun applyFrame(photo: Bitmap, editState: EditState): Bitmap {
        val frame = editState.frame
        if (frame.style == FrameStyle.NONE) return photo

        val minDim = min(photo.width, photo.height).toFloat()
        val pad = (minDim * frame.thickness).roundToInt().coerceAtLeast(8)

        val (padLeft, padTop, padRight, padBottom) = when (frame.style) {
            FrameStyle.CLEAN -> arrayOf(pad, pad, pad, pad)
            FrameStyle.POLAROID -> arrayOf(pad, pad, pad, (pad * 3.4f).roundToInt())
            FrameStyle.CINEMA -> arrayOf(0, (photo.height * (0.08f + frame.thickness * 0.6f)).roundToInt(), 0, (photo.height * (0.08f + frame.thickness * 0.6f)).roundToInt())
            FrameStyle.ROUNDED -> arrayOf(pad, pad, pad, pad)
            FrameStyle.NONE -> arrayOf(0, 0, 0, 0)
        }

        val outW = photo.width + padLeft + padRight
        val outH = photo.height + padTop + padBottom
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(if (frame.style == FrameStyle.CINEMA) Color.BLACK else frame.colorArgb)

        val radiusPx = if (frame.style == FrameStyle.ROUNDED) {
            minDim * max(0.04f, frame.cornerRadius)
        } else {
            minDim * frame.cornerRadius
        }

        if (radiusPx > 1f) {
            val clipPath = Path().apply {
                addRoundRect(
                    RectF(
                        padLeft.toFloat(),
                        padTop.toFloat(),
                        (padLeft + photo.width).toFloat(),
                        (padTop + photo.height).toFloat()
                    ),
                    radiusPx,
                    radiusPx,
                    Path.Direction.CW
                )
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(photo, padLeft.toFloat(), padTop.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawBitmap(photo, padLeft.toFloat(), padTop.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }

    private fun drawFilmGrain(canvas: Canvas, width: Int, height: Int, amount: Float) {
        val step = max(2, min(width, height) / 260)
        val rnd = Random(4242)
        val paint = Paint().apply { isAntiAlias = false }
        val maxAlpha = (amount * 95f).roundToInt().coerceIn(5, 110)
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val bright = rnd.nextBoolean()
                val alpha = rnd.nextInt(maxAlpha)
                paint.color = if (bright) Color.argb(alpha, 255, 255, 255) else Color.argb(alpha, 0, 0, 0)
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), paint)
                x += step * 2
            }
            y += step * 2
        }
    }

    /**
     * Fast two-pass separable box blur (2 iterations approximates Gaussian smoothly).
     */
    fun fastBoxBlur(source: Bitmap, radius: Int): Bitmap {
        if (radius < 1) return source
        // Downscale for large blur radii for speed & smoothness
        val scaleDown = if (max(source.width, source.height) > 720) 0.5f else 1f
        val work = if (scaleDown < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scaleDown).roundToInt().coerceAtLeast(1),
                (source.height * scaleDown).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val w = work.width
        val h = work.height
        val pix = IntArray(w * h)
        work.getPixels(pix, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val r = (radius * scaleDown).roundToInt().coerceIn(1, 20)

        repeat(2) {
            boxBlurHorizontal(pix, temp, w, h, r)
            boxBlurVertical(temp, pix, w, h, r)
        }

        work.setPixels(pix, 0, w, 0, 0, w, h)
        return if (scaleDown < 1f) {
            Bitmap.createScaledBitmap(work, source.width, source.height, true)
        } else {
            work
        }
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val div = radius * 2 + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val c = src[rowOffset + i.coerceIn(0, w - 1)]
                rSum += (c shr 16) and 0xFF
                gSum += (c shr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (x in 0 until w) {
                dst[rowOffset + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outIdx = (x - radius).coerceIn(0, w - 1)
                val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                val cOut = src[rowOffset + outIdx]
                val cIn = src[rowOffset + inIdx]
                rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                bSum += (cIn and 0xFF) - (cOut and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val div = radius * 2 + 1
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val c = src[i.coerceIn(0, h - 1) * w + x]
                rSum += (c shr 16) and 0xFF
                gSum += (c shr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outY = (y - radius).coerceIn(0, h - 1)
                val inY = (y + radius + 1).coerceIn(0, h - 1)
                val cOut = src[outY * w + x]
                val cIn = src[inY * w + x]
                rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                bSum += (cIn and 0xFF) - (cOut and 0xFF)
            }
        }
    }

    /**
     * Renders a multi-photo collage into a single crisp high-resolution Bitmap.
     */
    suspend fun renderCollageBitmap(
        context: Context,
        state: CollageState,
        maxDimension: Int = 1800
    ): Bitmap = withContext(Dispatchers.Default) {
        val ratio = state.aspectRatio.ratio ?: 1f
        val (outW, outH) = if (ratio >= 1f) {
            maxDimension to (maxDimension / ratio).roundToInt()
        } else {
            (maxDimension * ratio).roundToInt() to maxDimension
        }

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(state.backgroundColorArgb)

        val scale = min(outW, outH) / 360f
        val gap = state.spacingDp * scale
        val radius = state.cornerRadiusDp * scale

        val rects = computeCollageRects(state.layout, outW.toFloat(), outH.toFloat(), gap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        rects.forEachIndexed { index, rect ->
            val src = state.slots.getOrNull(index)
            val bmp = src?.let { loadBitmap(context, it, maxDimension / 2 + 300) }
            val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            if (bmp != null) {
                drawCenterCrop(canvas, bmp, rect, paint)
            } else {
                canvas.drawColor(0xFF232734.toInt())
            }
            canvas.restore()
        }
        out
    }

    fun computeCollageRects(layout: CollageLayout, w: Float, h: Float, gap: Float): List<RectF> {
        val halfGap = gap / 2f
        val innerL = gap
        val innerT = gap
        val innerR = w - gap
        val innerB = h - gap
        val midX = w / 2f
        val midY = h / 2f

        return when (layout) {
            CollageLayout.SPLIT_VERTICAL -> listOf(
                RectF(innerL, innerT, midX - halfGap, innerB),
                RectF(midX + halfGap, innerT, innerR, innerB)
            )
            CollageLayout.SPLIT_HORIZONTAL -> listOf(
                RectF(innerL, innerT, innerR, midY - halfGap),
                RectF(innerL, midY + halfGap, innerR, innerB)
            )
            CollageLayout.TRIPLE_FEATURE -> {
                val splitY = innerT + (innerB - innerT) * 0.56f
                listOf(
                    RectF(innerL, innerT, innerR, splitY - halfGap),
                    RectF(innerL, splitY + halfGap, midX - halfGap, innerB),
                    RectF(midX + halfGap, splitY + halfGap, innerR, innerB)
                )
            }
            CollageLayout.TRIPLE_COLUMNS -> {
                val cellW = (innerR - innerL - gap * 2f) / 3f
                listOf(
                    RectF(innerL, innerT, innerL + cellW, innerB),
                    RectF(innerL + cellW + gap, innerT, innerL + cellW * 2f + gap, innerB),
                    RectF(innerL + cellW * 2f + gap * 2f, innerT, innerR, innerB)
                )
            }
            CollageLayout.GRID_2X2 -> listOf(
                RectF(innerL, innerT, midX - halfGap, midY - halfGap),
                RectF(midX + halfGap, innerT, innerR, midY - halfGap),
                RectF(innerL, midY + halfGap, midX - halfGap, innerB),
                RectF(midX + halfGap, midY + halfGap, innerR, innerB)
            )
            CollageLayout.HERO_4 -> {
                val splitX = innerL + (innerR - innerL) * 0.58f
                val cellH = (innerB - innerT - gap * 2f) / 3f
                listOf(
                    RectF(innerL, innerT, splitX - halfGap, innerB),
                    RectF(splitX + halfGap, innerT, innerR, innerT + cellH),
                    RectF(splitX + halfGap, innerT + cellH + gap, innerR, innerT + cellH * 2f + gap),
                    RectF(splitX + halfGap, innerT + cellH * 2f + gap * 2f, innerR, innerB)
                )
            }
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, dst: RectF, paint: Paint) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val dstRatio = dst.width() / dst.height()
        val srcRatio = srcW / srcH

        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (srcH * dstRatio).roundToInt()
            val left = ((srcW - cropW) / 2f).roundToInt()
            Rect(left, 0, left + cropW, bitmap.height)
        } else {
            val cropH = (srcW / dstRatio).roundToInt()
            val top = ((srcH - cropH) / 2f).roundToInt()
            Rect(0, top, bitmap.width, top + cropH)
        }
        canvas.drawBitmap(bitmap, srcRect, dst, paint)
    }

    suspend fun saveToGalleryAndRecent(
        context: Context,
        bitmap: Bitmap,
        config: ExportConfig
    ): RecentCreation? = withContext(Dispatchers.IO) {
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "AmarEdits_${timestamp}.${config.format.extension}"
            val compressFormat = bitmapCompressFormat(config.format)

            // 1. Save to device MediaStore Gallery (zero storage permissions needed on Android 10+)
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, config.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AmarEdits")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(compressFormat, config.quality, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
            }

            // 2. Save a local copy in app filesDir/recent so Recent Creations works cleanly & reliably
            val recentDir = File(context.filesDir, "recent").apply { mkdirs() }
            val localFile = File(recentDir, fileName)
            FileOutputStream(localFile).use { fos ->
                bitmap.compress(compressFormat, config.quality, fos)
            }

            RecentCreation(
                filePath = localFile.absolutePath,
                title = "Amar Edits $timestamp",
                width = bitmap.width,
                height = bitmap.height,
                timestampMs = System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveTempBitmapForEditing(context: Context, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, "collage_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                file.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun createShareUri(
        context: Context,
        bitmap: Bitmap,
        config: ExportConfig
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val shareDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(shareDir, "lumina_share_${System.currentTimeMillis()}.${config.format.extension}")
            FileOutputStream(file).use { out ->
                bitmap.compress(bitmapCompressFormat(config.format), config.quality, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun loadRecentCreations(context: Context): List<RecentCreation> {
        val dir = File(context.filesDir, "recent")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && (it.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                RecentCreation(
                    filePath = file.absolutePath,
                    title = file.nameWithoutExtension.replace("AmarEdits_", "Edit ").replace("Lumina_", "Edit "),
                    width = opts.outWidth.coerceAtLeast(1),
                    height = opts.outHeight.coerceAtLeast(1),
                    timestampMs = file.lastModified()
                )
            } ?: emptyList()
    }

    fun deleteRecentCreation(filePath: String) {
        runCatching { File(filePath).delete() }
    }

    @Suppress("DEPRECATION")
    private fun bitmapCompressFormat(format: ExportFormat): Bitmap.CompressFormat = when (format) {
        ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
        ExportFormat.PNG -> Bitmap.CompressFormat.PNG
        ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
}
