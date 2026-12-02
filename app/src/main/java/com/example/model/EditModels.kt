package com.example.model

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.UUID

sealed interface PhotoSource {
    data class Sample(
        @DrawableRes val resId: Int,
        val title: String,
        val subtitle: String,
        val aspectTag: String
    ) : PhotoSource

    data class GalleryUri(val uri: Uri, val title: String = "Photo") : PhotoSource
    data class LocalFile(val path: String, val title: String = "Creation") : PhotoSource
}

data class RecentCreation(
    val filePath: String,
    val title: String,
    val width: Int,
    val height: Int,
    val timestampMs: Long
)

enum class EditorTool(val label: String) {
    FILTERS("Filters"),
    ADJUST("Adjust"),
    CROP("Crop"),
    EFFECTS("Effects"),
    DRAW("Draw"),
    TEXT("Text"),
    STICKERS("Stickers"),
    FRAME("Frame")
}

enum class AdjustParam(
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float
) {
    BRIGHTNESS("Brightness", -100f, 100f, 0f),
    CONTRAST("Contrast", -100f, 100f, 0f),
    SATURATION("Saturation", -100f, 100f, 0f),
    EXPOSURE("Exposure", -100f, 100f, 0f),
    WARMTH("Warmth", -100f, 100f, 0f),
    TINT("Tint", -100f, 100f, 0f),
    VIBRANCE("Vibrance", -100f, 100f, 0f),
    FADE("Fade", 0f, 100f, 0f),
    HUE("Hue", -180f, 180f, 0f)
}

data class ColorAdjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val exposure: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val vibrance: Float = 0f,
    val fade: Float = 0f,
    val hue: Float = 0f
) {
    fun valueOf(param: AdjustParam): Float = when (param) {
        AdjustParam.BRIGHTNESS -> brightness
        AdjustParam.CONTRAST -> contrast
        AdjustParam.SATURATION -> saturation
        AdjustParam.EXPOSURE -> exposure
        AdjustParam.WARMTH -> warmth
        AdjustParam.TINT -> tint
        AdjustParam.VIBRANCE -> vibrance
        AdjustParam.FADE -> fade
        AdjustParam.HUE -> hue
    }

    fun withParam(param: AdjustParam, value: Float): ColorAdjustments = when (param) {
        AdjustParam.BRIGHTNESS -> copy(brightness = value)
        AdjustParam.CONTRAST -> copy(contrast = value)
        AdjustParam.SATURATION -> copy(saturation = value)
        AdjustParam.EXPOSURE -> copy(exposure = value)
        AdjustParam.WARMTH -> copy(warmth = value)
        AdjustParam.TINT -> copy(tint = value)
        AdjustParam.VIBRANCE -> copy(vibrance = value)
        AdjustParam.FADE -> copy(fade = value)
        AdjustParam.HUE -> copy(hue = value)
    }

    val isDefault: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f &&
            exposure == 0f && warmth == 0f && tint == 0f &&
            vibrance == 0f && fade == 0f && hue == 0f
}

enum class LightLeakType(val label: String, val colors: List<Color>) {
    NONE("None", emptyList()),
    AMBER_SUN("Amber Sun", listOf(Color(0xFFFF8C24), Color(0xFFFFD166), Color.Transparent)),
    RETRO_RED("Film Burn", listOf(Color(0xFFFF2E4C), Color(0xFFFF7A00), Color.Transparent)),
    PRISM("Prism", listOf(Color(0xFF00F0FF), Color(0xFFFF4FD8), Color(0xFFFFCA3A), Color.Transparent)),
    CYBER_BLUE("Neon Mist", listOf(Color(0xFF00B4D8), Color(0xFF7B2CBF), Color.Transparent))
}

data class EffectSettings(
    val vignette: Float = 0f,          // 0f..1f
    val blurRadius: Float = 0f,        // 0f..25f
    val grain: Float = 0f,             // 0f..1f
    val lightLeak: LightLeakType = LightLeakType.NONE,
    val lightLeakIntensity: Float = 0.55f,
    val duotoneColor: Int? = null,     // ARGB color tint
    val duotoneIntensity: Float = 0f   // 0f..0.65f
) {
    val isDefault: Boolean
        get() = vignette == 0f && blurRadius == 0f && grain == 0f &&
            lightLeak == LightLeakType.NONE && (duotoneColor == null || duotoneIntensity == 0f)
}

enum class CropAspectRatio(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    PORTRAIT_3_4("3:4", 3f / 4f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    WIDE_16_9("16:9", 16f / 9f),
    STORY_9_16("9:16", 9f / 16f)
}

data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)
    val isFull: Boolean get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

data class TransformState(
    val rotation90: Int = 0,              // 0, 90, 180, 270
    val straightenDegrees: Float = 0f,    // -45f..45f
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropRect: NormalizedRect = NormalizedRect(),
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE
) {
    val isDefault: Boolean
        get() = rotation90 == 0 && straightenDegrees == 0f &&
            !flipHorizontal && !flipVertical && cropRect.isFull
}

enum class BrushStyle(val label: String) {
    PEN("Pen"),
    NEON("Neon"),
    HIGHLIGHTER("Marker")
}

data class NormalizedPoint(val x: Float, val y: Float)

data class BrushStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val widthNormalized: Float, // relative to canvas min dimension (e.g. 0.005f..0.06f)
    val opacity: Float = 1f,
    val style: BrushStyle = BrushStyle.PEN
)

enum class OverlayFont(
    val label: String,
    @FontRes val fontRes: Int,
    val fontFamily: FontFamily
) {
    GROTESK("Grotesk", R.font.space_grotesk, SpaceGroteskFontFamily),
    JAKARTA("Modern", R.font.plus_jakarta_sans, PlusJakartaSansFontFamily),
    PLAYFAIR("Editorial", R.font.playfair_display, PlayfairDisplayFontFamily),
    PACIFICO("Script", R.font.pacifico, PacificoFontFamily),
    MONO("Typewriter", R.font.jetbrains_mono, JetBrainsMonoFontFamily)
}

data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val fontScale: Float = 1f, // 0.5f..2.6f
    val rotationDegrees: Float = 0f,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val backgroundColorArgb: Int? = null,
    val font: OverlayFont = OverlayFont.GROTESK,
    val opacity: Float = 1f,
    val hasShadow: Boolean = true
)

data class StickerItem(
    val symbol: String,
    val label: String,
    val category: String
)

data class StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val label: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f, // 0.4f..3.0f
    val rotationDegrees: Float = 0f
)

enum class FrameStyle(val label: String) {
    NONE("None"),
    CLEAN("Border"),
    POLAROID("Polaroid"),
    CINEMA("Cinema"),
    ROUNDED("Matte")
}

data class FrameSettings(
    val style: FrameStyle = FrameStyle.NONE,
    val thickness: Float = 0.045f, // 0.01f..0.14f of min dimension
    val cornerRadius: Float = 0f,  // 0f..0.15f of min dimension
    val colorArgb: Int = 0xFFF8F7F4.toInt()
) {
    val isDefault: Boolean get() = style == FrameStyle.NONE
}

data class EditState(
    val filterId: String = "original",
    val filterIntensity: Float = 1f,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val effects: EffectSettings = EffectSettings(),
    val transform: TransformState = TransformState(),
    val strokes: List<BrushStroke> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val stickerOverlays: List<StickerOverlay> = emptyList(),
    val frame: FrameSettings = FrameSettings()
) {
    val hasChanges: Boolean
        get() = filterId != "original" ||
            !adjustments.isDefault ||
            !effects.isDefault ||
            !transform.isDefault ||
            strokes.isNotEmpty() ||
            textOverlays.isNotEmpty() ||
            stickerOverlays.isNotEmpty() ||
            !frame.isDefault
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp")
}

enum class ExportResolution(val label: String, val maxDimension: Int) {
    ORIGINAL("Original", 4096),
    HIGH("High (2048px)", 2048),
    SOCIAL("Social (1080px)", 1080)
}

data class ExportConfig(
    val format: ExportFormat = ExportFormat.JPEG,
    val quality: Int = 92,
    val resolution: ExportResolution = ExportResolution.HIGH
)

// Collage Studio Models
enum class CollageLayout(val label: String, val slotCount: Int) {
    SPLIT_VERTICAL("2 Split V", 2),
    SPLIT_HORIZONTAL("2 Split H", 2),
    TRIPLE_FEATURE("3 Feature", 3),
    TRIPLE_COLUMNS("3 Strip", 3),
    GRID_2X2("4 Grid", 4),
    HERO_4("4 Mosaic", 4)
}

data class CollageState(
    val layout: CollageLayout = CollageLayout.GRID_2X2,
    val slots: List<PhotoSource?> = listOf(
        PhotoSource.Sample(R.drawable.img_sample_landscape, "Himalayan Dusk", "Landscape", "4:3"),
        PhotoSource.Sample(R.drawable.img_sample_urban, "Tokyo Rain", "Street", "4:3"),
        PhotoSource.Sample(R.drawable.img_sample_portrait, "Golden Bokeh", "Portrait", "3:4"),
        PhotoSource.Sample(R.drawable.img_sample_botanical, "Morning Dew", "Macro", "1:1")
    ),
    val spacingDp: Float = 8f,
    val cornerRadiusDp: Float = 10f,
    val backgroundColorArgb: Int = 0xFF12141B.toInt(),
    val aspectRatio: CropAspectRatio = CropAspectRatio.SQUARE
)

object StudioCatalog {
    val samplePhotos: List<PhotoSource.Sample> = listOf(
        PhotoSource.Sample(
            resId = R.drawable.img_sample_landscape,
            title = "Himalayan Dusk",
            subtitle = "Golden Hour • Landscape",
            aspectTag = "4:3"
        ),
        PhotoSource.Sample(
            resId = R.drawable.img_sample_portrait,
            title = "Cafe Nocturne",
            subtitle = "85mm • Street Portrait",
            aspectTag = "3:4"
        ),
        PhotoSource.Sample(
            resId = R.drawable.img_sample_urban,
            title = "Tokyo After Rain",
            subtitle = "Neon • Night Street",
            aspectTag = "4:3"
        ),
        PhotoSource.Sample(
            resId = R.drawable.img_sample_botanical,
            title = "Monstera Dew",
            subtitle = "Macro • Botanical",
            aspectTag = "1:1"
        )
    )

    val stickers: List<StickerItem> = listOf(
        StickerItem("✨", "Sparkles", "Glow"),
        StickerItem("☀️", "Sun", "Glow"),
        StickerItem("🌙", "Crescent", "Glow"),
        StickerItem("⚡", "Bolt", "Glow"),
        StickerItem("🔥", "Flame", "Glow"),
        StickerItem("💫", "Orbit", "Glow"),
        StickerItem("📷", "Camera", "Studio"),
        StickerItem("🎞️", "Film", "Studio"),
        StickerItem("🎨", "Palette", "Studio"),
        StickerItem("🎬", "Clapper", "Studio"),
        StickerItem("📍", "Pin", "Travel"),
        StickerItem("✈️", "Flight", "Travel"),
        StickerItem("🏔️", "Peak", "Travel"),
        StickerItem("🌊", "Wave", "Travel"),
        StickerItem("🌴", "Palm", "Travel"),
        StickerItem("🧭", "Compass", "Travel"),
        StickerItem("❤️", "Heart", "Mood"),
        StickerItem("🌿", "Leaf", "Mood"),
        StickerItem("🦋", "Butterfly", "Mood"),
        StickerItem("☕", "Coffee", "Mood"),
        StickerItem("🎵", "Music", "Mood"),
        StickerItem("👑", "Crown", "Mood"),
        StickerItem("⭐", "Star", "Shapes"),
        StickerItem("💎", "Gem", "Shapes")
    )

    val colorSwatches: List<Int> = listOf(
        0xFFFFFFFF.toInt(),
        0xFF0E0F13.toInt(),
        0xFFF5A623.toInt(),
        0xFFFF6B6B.toInt(),
        0xFFFF4FD8.toInt(),
        0xFF9C89FF.toInt(),
        0xFF38BDF8.toInt(),
        0xFF38D9A9.toInt(),
        0xFFA3E635.toInt(),
        0xFFFFD166.toInt(),
        0xFFF97316.toInt(),
        0xFFF4E4D1.toInt()
    )

    val frameColors: List<Int> = listOf(
        0xFFF8F7F4.toInt(), // Gallery White
        0xFF0E0F13.toInt(), // Darkroom Black
        0xFFEDE6D6.toInt(), // Archival Cream
        0xFF1F2430.toInt(), // Slate Navy
        0xFFF5A623.toInt(), // Studio Amber
        0xFFD9C5B2.toInt(), // Warm Sand
        0xFFCDE0D5.toInt(), // Soft Sage
        0xFFE8CDD0.toInt()  // Dusty Rose
    )
}
