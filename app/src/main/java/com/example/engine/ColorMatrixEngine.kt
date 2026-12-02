package com.example.engine

import android.graphics.Color
import android.graphics.ColorMatrix
import com.example.model.ColorAdjustments
import com.example.model.EditState
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class FilterPreset(
    val id: String,
    val name: String,
    val badgeColor: Long,
    val matrix: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FilterPreset) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

object ColorMatrixEngine {

    private val identityArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    val presets: List<FilterPreset> = listOf(
        FilterPreset("original", "Original", 0xFF8E95A9, identityArray.copyOf()),
        FilterPreset(
            "vivid", "Vivid", 0xFFF5A623,
            composeMatrix(saturation = 1.38f, contrast = 1.12f, brightness = 6f)
        ),
        FilterPreset(
            "golden", "Golden", 0xFFFFB84D,
            floatArrayOf(
                1.18f, 0.05f, 0f, 0f, 10f,
                0.02f, 1.06f, 0f, 0f, 4f,
                0f, 0f, 0.82f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "portra", "Portra", 0xFFE8A87C,
            floatArrayOf(
                1.08f, 0.04f, 0.02f, 0f, 8f,
                0.01f, 1.03f, 0.01f, 0f, 6f,
                0f, 0.02f, 0.94f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "matte", "Matte", 0xFF9EA7B8,
            floatArrayOf(
                0.92f, 0.03f, 0.02f, 0f, 22f,
                0.02f, 0.91f, 0.03f, 0f, 20f,
                0.02f, 0.03f, 0.88f, 0f, 24f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "noir", "Noir", 0xFFE2E8F0,
            floatArrayOf(
                0.38f, 0.72f, 0.14f, 0f, -26f,
                0.38f, 0.72f, 0.14f, 0f, -26f,
                0.38f, 0.72f, 0.14f, 0f, -26f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "teal_orange", "Teal & Gold", 0xFF38D9A9,
            floatArrayOf(
                1.22f, 0.04f, -0.08f, 0f, 4f,
                -0.02f, 1.04f, 0.08f, 0f, 0f,
                -0.12f, 0.14f, 1.12f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "velvia", "Velvia", 0xFFFF6B6B,
            composeMatrix(saturation = 1.52f, contrast = 1.18f, brightness = -4f)
        ),
        FilterPreset(
            "arctic", "Arctic", 0xFF38BDF8,
            floatArrayOf(
                0.88f, 0f, 0.05f, 0f, 2f,
                0f, 1.02f, 0.06f, 0f, 6f,
                0.04f, 0.08f, 1.22f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "sunset", "Sunset", 0xFFF97316,
            floatArrayOf(
                1.26f, 0.08f, 0f, 0f, 12f,
                0.02f, 0.96f, 0.02f, 0f, 2f,
                0f, 0.04f, 0.88f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "sepia", "Archival", 0xFFC89F68,
            floatArrayOf(
                0.42f, 0.76f, 0.19f, 0f, 8f,
                0.35f, 0.68f, 0.16f, 0f, 4f,
                0.27f, 0.52f, 0.13f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "cyberpunk", "Cyber", 0xFFFF4FD8,
            floatArrayOf(
                1.24f, 0f, 0.16f, 0f, 4f,
                0f, 0.88f, 0.14f, 0f, -6f,
                0.18f, 0.08f, 1.28f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "mono_silver", "Silver B&W", 0xFFB4BAC9,
            floatArrayOf(
                0.30f, 0.59f, 0.11f, 0f, 6f,
                0.30f, 0.59f, 0.11f, 0f, 6f,
                0.30f, 0.59f, 0.11f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "pastel", "Pastel", 0xFFC4B5FD,
            floatArrayOf(
                0.96f, 0.06f, 0.06f, 0f, 22f,
                0.05f, 0.95f, 0.06f, 0f, 18f,
                0.06f, 0.05f, 0.98f, 0f, 24f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        FilterPreset(
            "dramatic", "Dramatic", 0xFFEF4444,
            composeMatrix(saturation = 0.72f, contrast = 1.32f, brightness = -12f)
        ),
        FilterPreset(
            "fade90s", "90s Film", 0xFFA3E635,
            floatArrayOf(
                0.96f, 0.04f, 0f, 0f, 14f,
                0f, 1.04f, 0.02f, 0f, 16f,
                0.04f, 0.02f, 0.86f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )

    fun presetById(id: String): FilterPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()

    fun buildCombinedMatrixArray(editState: EditState): FloatArray {
        val result = ColorMatrix()

        // 1. Filter Preset interpolated by intensity
        val preset = presetById(editState.filterId)
        if (preset.id != "original" && editState.filterIntensity > 0.001f) {
            val blended = lerpMatrix(identityArray, preset.matrix, editState.filterIntensity.coerceIn(0f, 1f))
            result.postConcat(ColorMatrix(blended))
        }

        // 2. Manual Adjustments
        applyAdjustments(result, editState.adjustments)

        // 3. Optional Duotone Tint
        val duoColor = editState.effects.duotoneColor
        val duoIntensity = editState.effects.duotoneIntensity.coerceIn(0f, 0.65f)
        if (duoColor != null && duoIntensity > 0.001f) {
            val r = Color.red(duoColor) / 255f
            val g = Color.green(duoColor) / 255f
            val b = Color.blue(duoColor) / 255f
            val duoMatrix = floatArrayOf(
                0.33f * r * 1.6f, 0.59f * r * 1.6f, 0.11f * r * 1.6f, 0f, r * 35f,
                0.33f * g * 1.6f, 0.59f * g * 1.6f, 0.11f * g * 1.6f, 0f, g * 35f,
                0.33f * b * 1.6f, 0.59f * b * 1.6f, 0.11f * b * 1.6f, 0f, b * 35f,
                0f, 0f, 0f, 1f, 0f
            )
            val blendedDuo = lerpMatrix(identityArray, duoMatrix, duoIntensity)
            result.postConcat(ColorMatrix(blendedDuo))
        }

        return result.array.copyOf()
    }

    fun buildAndroidColorMatrix(editState: EditState): ColorMatrix =
        ColorMatrix(buildCombinedMatrixArray(editState))

    fun buildComposeColorMatrix(editState: EditState): androidx.compose.ui.graphics.ColorMatrix =
        androidx.compose.ui.graphics.ColorMatrix(buildCombinedMatrixArray(editState))

    fun buildPresetPreviewColorMatrix(preset: FilterPreset): androidx.compose.ui.graphics.ColorMatrix =
        androidx.compose.ui.graphics.ColorMatrix(preset.matrix.copyOf())

    private fun applyAdjustments(target: ColorMatrix, adj: ColorAdjustments) {
        if (adj.isDefault) return

        // Exposure (multiplicative gain)
        if (adj.exposure != 0f) {
            val gain = 2f.pow(adj.exposure / 100f)
            target.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        gain, 0f, 0f, 0f, 0f,
                        0f, gain, 0f, 0f, 0f,
                        0f, 0f, gain, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Brightness (additive lift)
        if (adj.brightness != 0f) {
            val delta = adj.brightness * 1.15f
            target.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, delta,
                        0f, 1f, 0f, 0f, delta,
                        0f, 0f, 1f, 0f, delta,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Contrast (scale around 128 midpoint)
        if (adj.contrast != 0f) {
            val scale = if (adj.contrast >= 0f) {
                1f + (adj.contrast / 100f) * 0.9f
            } else {
                1f + (adj.contrast / 100f) * 0.65f
            }
            val translate = (-0.5f * scale + 0.5f) * 255f
            target.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, translate,
                        0f, scale, 0f, 0f, translate,
                        0f, 0f, scale, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Saturation + Vibrance
        val combinedSat = (1f + adj.saturation / 100f + (adj.vibrance / 100f) * 0.55f).coerceIn(0f, 2.5f)
        if (adj.saturation != 0f || adj.vibrance != 0f) {
            val satMatrix = ColorMatrix().apply { setSaturation(combinedSat) }
            target.postConcat(satMatrix)
        }

        // Warmth (temperature) & Tint
        if (adj.warmth != 0f || adj.tint != 0f) {
            val w = adj.warmth / 100f
            val t = adj.tint / 100f
            val rScale = (1f + w * 0.22f + t * 0.08f).coerceIn(0.6f, 1.5f)
            val gScale = (1f + w * 0.03f - t * 0.18f).coerceIn(0.6f, 1.5f)
            val bScale = (1f - w * 0.24f + t * 0.08f).coerceIn(0.6f, 1.5f)
            target.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        rScale, 0f, 0f, 0f, w * 10f,
                        0f, gScale, 0f, 0f, -t * 8f,
                        0f, 0f, bScale, 0f, -w * 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Hue Rotation
        if (adj.hue != 0f) {
            target.postConcat(ColorMatrix(hueRotationMatrix(adj.hue)))
        }

        // Fade (lifted blacks)
        if (adj.fade > 0f) {
            val f = (adj.fade / 100f).coerceIn(0f, 1f)
            val scale = 1f - f * 0.28f
            val lift = f * 52f
            target.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, lift,
                        0f, scale, 0f, 0f, lift,
                        0f, 0f, scale, 0f, lift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    private fun composeMatrix(saturation: Float, contrast: Float, brightness: Float): FloatArray {
        val m = ColorMatrix()
        m.setSaturation(saturation)
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        m.postConcat(
            ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        return m.array.copyOf()
    }

    private fun lerpMatrix(a: FloatArray, b: FloatArray, t: Float): FloatArray {
        val out = FloatArray(20)
        for (i in 0 until 20) {
            out[i] = a[i] + (b[i] - a[i]) * t
        }
        return out
    }

    private fun hueRotationMatrix(degrees: Float): FloatArray {
        val rad = Math.toRadians(degrees.toDouble())
        val cosVal = cos(rad).toFloat()
        val sinVal = sin(rad).toFloat()
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f
        return floatArrayOf(
            lumR + cosVal * (1 - lumR) + sinVal * (-lumR),
            lumG + cosVal * (-lumG) + sinVal * (-lumG),
            lumB + cosVal * (-lumB) + sinVal * (1 - lumB),
            0f, 0f,
            lumR + cosVal * (-lumR) + sinVal * 0.143f,
            lumG + cosVal * (1 - lumG) + sinVal * 0.140f,
            lumB + cosVal * (-lumB) + sinVal * (-0.283f),
            0f, 0f,
            lumR + cosVal * (-lumR) + sinVal * (-(1 - lumR)),
            lumG + cosVal * (-lumG) + sinVal * lumG,
            lumB + cosVal * (1 - lumB) + sinVal * lumB,
            0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }
}
