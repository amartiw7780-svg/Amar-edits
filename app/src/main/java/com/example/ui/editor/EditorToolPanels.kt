package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ColorMatrixEngine
import com.example.engine.FilterPreset
import com.example.model.AdjustParam
import com.example.model.CropAspectRatio
import com.example.model.EditState
import com.example.model.LightLeakType
import com.example.model.StudioCatalog
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FiltersPanel(
    previewBitmap: Bitmap?,
    editState: EditState,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val thumbBitmap = remember(previewBitmap) {
        previewBitmap?.let { src ->
            val target = 150
            val scale = target.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)
            val w = (src.width * scale).roundToInt().coerceAtLeast(1)
            val h = (src.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, w, h, true).asImageBitmap()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        if (editState.filterId != "original") {
            StudioPrecisionSlider(
                label = "Intensity",
                value = editState.filterIntensity * 100f,
                valueRange = 0f..100f,
                valueText = "${(editState.filterIntensity * 100f).roundToInt()}%",
                onValueChange = { onIntensityChange(it / 100f) },
                onValueChangeFinished = onDragEnd
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ColorMatrixEngine.presets, key = { it.id }) { preset ->
                FilterThumbItem(
                    preset = preset,
                    thumbBitmap = thumbBitmap,
                    selected = editState.filterId == preset.id,
                    onClick = { onSelectFilter(preset.id) }
                )
            }
        }
    }
}

@Composable
private fun FilterThumbItem(
    preset: FilterPreset,
    thumbBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorFilter = remember(preset.id) {
        ColorFilter.colorMatrix(ColorMatrixEngine.buildPresetPreviewColorMatrix(preset))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) AmberPrimary else StudioBorder,
                    shape = RoundedCornerShape(12.dp)
                )
                .background(StudioSurfaceElevated)
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap,
                    contentDescription = preset.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(preset.badgeColor))
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AdjustPanel(
    editState: EditState,
    activeParam: AdjustParam,
    onSelectParam: (AdjustParam) -> Unit,
    onValueChange: (AdjustParam, Float) -> Unit,
    onResetParam: (AdjustParam) -> Unit,
    onDragEnd: () -> Unit
) {
    val currentValue = editState.adjustments.valueOf(activeParam)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        StudioPrecisionSlider(
            label = activeParam.label,
            value = currentValue,
            valueRange = activeParam.min..activeParam.max,
            valueText = formatSignedValue(currentValue),
            showReset = abs(currentValue - activeParam.default) > 0.5f,
            onReset = { onResetParam(activeParam) },
            onValueChange = { onValueChange(activeParam, it) },
            onValueChangeFinished = onDragEnd
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdjustParam.entries, key = { it.name }) { param ->
                val isSelected = param == activeParam
                val isModified = abs(editState.adjustments.valueOf(param) - param.default) > 0.5f
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) AmberPrimary.copy(alpha = 0.16f) else StudioSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AmberPrimary else StudioBorder
                    ),
                    modifier = Modifier.clickable { onSelectParam(param) }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = adjustIcon(param),
                                contentDescription = param.label,
                                tint = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            if (isModified) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AmberPrimary)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = param.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) AmberLight else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CropTransformPanel(
    editState: EditState,
    onRotate90: (Boolean) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraighten: (Float) -> Unit,
    onSelectAspect: (CropAspectRatio) -> Unit,
    onResetCrop: () -> Unit,
    onDragEnd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        StudioPrecisionSlider(
            label = "Straighten",
            value = editState.transform.straightenDegrees,
            valueRange = -45f..45f,
            valueText = "${editState.transform.straightenDegrees.roundToInt()}°",
            showReset = !editState.transform.isDefault,
            resetLabel = "Reset Crop",
            onReset = onResetCrop,
            onValueChange = onStraighten,
            onValueChangeFinished = onDragEnd
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Quick geometry buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransformActionChip(
                icon = Icons.Outlined.Rotate90DegreesCcw,
                label = "-90°",
                modifier = Modifier.weight(1f),
                onClick = { onRotate90(false) }
            )
            TransformActionChip(
                icon = Icons.Outlined.Rotate90DegreesCw,
                label = "+90°",
                modifier = Modifier.weight(1f),
                onClick = { onRotate90(true) }
            )
            TransformActionChip(
                icon = Icons.Outlined.Flip,
                label = "Flip H",
                active = editState.transform.flipHorizontal,
                modifier = Modifier.weight(1f),
                onClick = onFlipH
            )
            TransformActionChip(
                icon = Icons.Outlined.Flip,
                label = "Flip V",
                active = editState.transform.flipVertical,
                rotateIcon90 = true,
                modifier = Modifier.weight(1f),
                onClick = onFlipV
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Aspect Ratio Presets
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CropAspectRatio.entries, key = { it.name }) { ratio ->
                val selected = editState.transform.aspectRatio == ratio
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) AmberPrimary else StudioSurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                    modifier = Modifier.clickable { onSelectAspect(ratio) }
                ) {
                    Text(
                        text = ratio.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    rotateIcon90: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (active) AmberPrimary.copy(alpha = 0.18f) else StudioSurfaceElevated,
        border = BorderStroke(1.dp, if (active) AmberPrimary else StudioBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) AmberPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { if (rotateIcon90) rotationZ = 90f }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) AmberLight else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EffectsPanel(
    editState: EditState,
    onVignetteChange: (Float) -> Unit,
    onBlurChange: (Float) -> Unit,
    onGrainChange: (Float) -> Unit,
    onLightLeakSelect: (LightLeakType) -> Unit,
    onLightLeakIntensity: (Float) -> Unit,
    onDuotoneSelect: (Int?) -> Unit,
    onDuotoneIntensity: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf(
        Triple("Vignette", Icons.Rounded.Vignette, editState.effects.vignette > 0.01f),
        Triple("Blur", Icons.Rounded.BlurOn, editState.effects.blurRadius > 0.5f),
        Triple("Grain", Icons.Rounded.Grain, editState.effects.grain > 0.01f),
        Triple("Light Leak", Icons.Rounded.Flare, editState.effects.lightLeak != LightLeakType.NONE),
        Triple("Duotone", Icons.Rounded.Gradient, editState.effects.duotoneColor != null)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        when (selectedSubTab) {
            0 -> StudioPrecisionSlider(
                label = "Vignette",
                value = editState.effects.vignette * 100f,
                valueRange = 0f..100f,
                valueText = "${(editState.effects.vignette * 100f).roundToInt()}%",
                onValueChange = { onVignetteChange(it / 100f) },
                onValueChangeFinished = onDragEnd
            )
            1 -> StudioPrecisionSlider(
                label = "Soft Blur",
                value = editState.effects.blurRadius,
                valueRange = 0f..25f,
                valueText = "${editState.effects.blurRadius.roundToInt()}",
                onValueChange = onBlurChange,
                onValueChangeFinished = onDragEnd
            )
            2 -> StudioPrecisionSlider(
                label = "Film Grain",
                value = editState.effects.grain * 100f,
                valueRange = 0f..100f,
                valueText = "${(editState.effects.grain * 100f).roundToInt()}%",
                onValueChange = { onGrainChange(it / 100f) },
                onValueChangeFinished = onDragEnd
            )
            3 -> {
                if (editState.effects.lightLeak != LightLeakType.NONE) {
                    StudioPrecisionSlider(
                        label = editState.effects.lightLeak.label,
                        value = editState.effects.lightLeakIntensity * 100f,
                        valueRange = 0f..100f,
                        valueText = "${(editState.effects.lightLeakIntensity * 100f).roundToInt()}%",
                        onValueChange = { onLightLeakIntensity(it / 100f) },
                        onValueChangeFinished = onDragEnd
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LightLeakType.entries) { leak ->
                        val active = editState.effects.lightLeak == leak
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) AmberPrimary else StudioSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) AmberPrimary else StudioBorder),
                            modifier = Modifier.clickable { onLightLeakSelect(leak) }
                        ) {
                            Text(
                                text = leak.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
            4 -> {
                if (editState.effects.duotoneColor != null) {
                    StudioPrecisionSlider(
                        label = "Tint Strength",
                        value = (editState.effects.duotoneIntensity / 0.65f) * 100f,
                        valueRange = 0f..100f,
                        valueText = "${((editState.effects.duotoneIntensity / 0.65f) * 100f).roundToInt()}%",
                        onValueChange = { onDuotoneIntensity((it / 100f) * 0.65f) },
                        onValueChangeFinished = onDragEnd
                    )
                }
                ColorSwatchRow(
                    colors = StudioCatalog.colorSwatches,
                    selectedColor = editState.effects.duotoneColor,
                    includeNoneOption = true,
                    onSelect = onDuotoneSelect
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(subTabs.indices.toList()) { idx ->
                val (label, icon, isActive) = subTabs[idx]
                val selected = selectedSubTab == idx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AmberPrimary.copy(alpha = 0.16f) else StudioSurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                    modifier = Modifier.clickable { selectedSubTab = idx }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AmberLight else MaterialTheme.colorScheme.onSurface
                        )
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AmberPrimary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudioPrecisionSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    showReset: Boolean = false,
    resetLabel: String = "Reset",
    onReset: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberLight
                )
            }
            if (showReset && onReset != null) {
                TextButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = resetLabel,
                        tint = AmberPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = resetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberPrimary
                    )
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier.height(34.dp),
            colors = SliderDefaults.colors(
                thumbColor = AmberPrimary,
                activeTrackColor = AmberPrimary,
                inactiveTrackColor = StudioBorder
            )
        )
    }
}

@Composable
fun ColorSwatchRow(
    colors: List<Int>,
    selectedColor: Int?,
    includeNoneOption: Boolean = false,
    onSelect: (Int?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (includeNoneOption) {
            item {
                val isNone = selectedColor == null
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(StudioSurfaceElevated)
                        .border(
                            width = if (isNone) 2.dp else 1.dp,
                            color = if (isNone) AmberPrimary else StudioBorder,
                            shape = CircleShape
                        )
                        .clickable { onSelect(null) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(colors) { argb ->
            val selected = selectedColor == argb
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) AmberPrimary else Color.White.copy(alpha = 0.28f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

private fun adjustIcon(param: AdjustParam): ImageVector = when (param) {
    AdjustParam.BRIGHTNESS -> Icons.Rounded.WbSunny
    AdjustParam.CONTRAST -> Icons.Rounded.Contrast
    AdjustParam.SATURATION -> Icons.Rounded.Palette
    AdjustParam.EXPOSURE -> Icons.Rounded.Exposure
    AdjustParam.WARMTH -> Icons.Rounded.Thermostat
    AdjustParam.TINT -> Icons.Rounded.InvertColors
    AdjustParam.VIBRANCE -> Icons.Rounded.Tonality
    AdjustParam.FADE -> Icons.Rounded.Gradient
    AdjustParam.HUE -> Icons.Rounded.Flare
}

private fun formatSignedValue(v: Float): String {
    val i = v.roundToInt()
    return if (i > 0) "+$i" else "$i"
}
