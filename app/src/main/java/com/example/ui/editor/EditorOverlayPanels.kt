package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BrushStyle
import com.example.model.EditState
import com.example.model.FrameStyle
import com.example.model.OverlayFont
import com.example.model.StickerItem
import com.example.model.StudioCatalog
import com.example.model.TextOverlay
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.viewmodel.BrushToolConfig
import kotlin.math.roundToInt

@Composable
fun DrawPanel(
    brushConfig: BrushToolConfig,
    strokeCount: Int,
    onUpdateBrush: ((BrushToolConfig) -> BrushToolConfig) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        StudioPrecisionSlider(
            label = "Brush Size",
            value = brushConfig.widthNormalized * 1000f,
            valueRange = 4f..52f,
            valueText = "${(brushConfig.widthNormalized * 1000f).roundToInt()}px",
            onValueChange = { v -> onUpdateBrush { it.copy(widthNormalized = v / 1000f) } }
        )

        Spacer(modifier = Modifier.height(4.dp))

        ColorSwatchRow(
            colors = StudioCatalog.colorSwatches,
            selectedColor = brushConfig.colorArgb,
            onSelect = { c -> c?.let { color -> onUpdateBrush { it.copy(colorArgb = color) } } }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrushStyle.entries.forEach { style ->
                val selected = brushConfig.style == style
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) AmberPrimary else StudioSurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                    modifier = Modifier.clickable { onUpdateBrush { it.copy(style = style) } }
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .clickable(enabled = strokeCount > 0, onClick = onUndoStroke)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = "Undo brush stroke",
                    tint = if (strokeCount > 0) MaterialTheme.colorScheme.onSurface else StudioBorder,
                    modifier = Modifier.padding(8.dp).size(18.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .clickable(enabled = strokeCount > 0, onClick = onClearStrokes)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = "Clear all drawings",
                    tint = if (strokeCount > 0) StudioCoral else StudioBorder,
                    modifier = Modifier.padding(8.dp).size(18.dp)
                )
            }
        }
    }
}

@Composable
fun TextPanel(
    editState: EditState,
    selectedTextId: String?,
    onAddText: (String) -> Unit,
    onSelectText: (String?) -> Unit,
    onUpdateSelectedText: (Boolean, (TextOverlay) -> TextOverlay) -> Unit,
    onDeleteSelectedText: () -> Unit,
    onDragEnd: () -> Unit
) {
    var showTextDialog by remember { mutableStateOf(false) }
    var editingExisting by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }

    val selectedOverlay = editState.textOverlays.firstOrNull { it.id == selectedTextId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        if (selectedOverlay != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberPrimary,
                    modifier = Modifier
                        .testTag("add_text_button")
                        .clickable {
                            editingExisting = false
                            draftText = ""
                            showTextDialog = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add text",
                            tint = Color(0xFF1A1102),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1A1102)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.clickable {
                        editingExisting = true
                        draftText = selectedOverlay.text
                        showTextDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit text content",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Toggle pill background
                val hasBg = selectedOverlay.backgroundColorArgb != null
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasBg) AmberPrimary.copy(alpha = 0.2f) else StudioSurfaceElevated,
                    border = BorderStroke(1.dp, if (hasBg) AmberPrimary else StudioBorder),
                    modifier = Modifier.clickable {
                        onUpdateSelectedText(true) {
                            it.copy(backgroundColorArgb = if (it.backgroundColorArgb == null) 0xCC0D0E12.toInt() else null)
                        }
                    }
                ) {
                    Text(
                        text = if (hasBg) "Pill: On" else "Pill: Off",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasBg) AmberLight else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.clickable(onClick = onDeleteSelectedText)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete text layer",
                        tint = StudioCoral,
                        modifier = Modifier.padding(7.dp).size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Font Size & Rotation compact row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StudioPrecisionSlider(
                        label = "Size",
                        value = selectedOverlay.fontScale * 100f,
                        valueRange = 45f..240f,
                        valueText = "${(selectedOverlay.fontScale * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateSelectedText(false) { it.copy(fontScale = v / 100f) } },
                        onValueChangeFinished = onDragEnd
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    StudioPrecisionSlider(
                        label = "Angle",
                        value = selectedOverlay.rotationDegrees,
                        valueRange = -180f..180f,
                        valueText = "${selectedOverlay.rotationDegrees.roundToInt()}°",
                        onValueChange = { v -> onUpdateSelectedText(false) { it.copy(rotationDegrees = v) } },
                        onValueChangeFinished = onDragEnd
                    )
                }
            }

            // Font family selector
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(OverlayFont.entries) { font ->
                    val active = selectedOverlay.font == font
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) AmberPrimary else StudioSurfaceElevated,
                        border = BorderStroke(1.dp, if (active) AmberPrimary else StudioBorder),
                        modifier = Modifier.clickable {
                            onUpdateSelectedText(true) { it.copy(font = font) }
                        }
                    ) {
                        Text(
                            text = font.label,
                            fontFamily = font.fontFamily,
                            fontSize = 13.sp,
                            color = if (active) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ColorSwatchRow(
                colors = StudioCatalog.colorSwatches,
                selectedColor = selectedOverlay.textColorArgb,
                onSelect = { c ->
                    c?.let { color -> onUpdateSelectedText(true) { it.copy(textColorArgb = color) } }
                }
            )
        } else {
            // No text selected yet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editState.textOverlays.isEmpty()) "Typography Overlays" else "${editState.textOverlays.size} text layer(s) on canvas",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (editState.textOverlays.isEmpty()) "Add custom headlines, captions or quotes" else "Tap any text on the photo to style or drag",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = {
                        editingExisting = false
                        draftText = ""
                        showTextDialog = true
                    },
                    modifier = Modifier.testTag("add_text_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = Color(0xFF1A1102)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Text")
                }
            }

            if (editState.textOverlays.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(editState.textOverlays, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StudioSurfaceElevated,
                            border = BorderStroke(1.dp, StudioBorder),
                            modifier = Modifier.clickable { onSelectText(item.id) }
                        ) {
                            Text(
                                text = item.text.take(18),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = StudioSurface,
            title = {
                Text(
                    text = if (editingExisting) "Edit Text" else "Add Typography",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Write a caption or title...") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_overlay_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberPrimary,
                        unfocusedBorderColor = StudioBorder,
                        cursorColor = AmberPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draftText.isNotBlank()) {
                            if (editingExisting) {
                                onUpdateSelectedText(true) { it.copy(text = draftText.trim()) }
                            } else {
                                onAddText(draftText.trim())
                            }
                        }
                        showTextDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = Color(0xFF1A1102)
                    )
                ) {
                    Text(if (editingExisting) "Update" else "Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
fun StickersPanel(
    editState: EditState,
    selectedStickerId: String?,
    onAddSticker: (StickerItem) -> Unit,
    onUpdateSelectedSticker: (Boolean, (com.example.model.StickerOverlay) -> com.example.model.StickerOverlay) -> Unit,
    onDeleteSelectedSticker: () -> Unit,
    onDragEnd: () -> Unit
) {
    val selected = editState.stickerOverlays.firstOrNull { it.id == selectedStickerId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        if (selected != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StudioPrecisionSlider(
                        label = "Scale",
                        value = selected.scale * 100f,
                        valueRange = 45f..260f,
                        valueText = "${(selected.scale * 100f).roundToInt()}%",
                        onValueChange = { v -> onUpdateSelectedSticker(false) { it.copy(scale = v / 100f) } },
                        onValueChangeFinished = onDragEnd
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    StudioPrecisionSlider(
                        label = "Rotate",
                        value = selected.rotationDegrees,
                        valueRange = -180f..180f,
                        valueText = "${selected.rotationDegrees.roundToInt()}°",
                        onValueChange = { v -> onUpdateSelectedSticker(false) { it.copy(rotationDegrees = v) } },
                        onValueChangeFinished = onDragEnd
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clickable(onClick = onDeleteSelectedSticker)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete sticker",
                        tint = StudioCoral,
                        modifier = Modifier.padding(8.dp).size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(StudioCatalog.stickers, key = { it.label }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier
                        .size(56.dp)
                        .clickable { onAddSticker(item) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = item.symbol, fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun FramePanel(
    editState: EditState,
    onSelectStyle: (FrameStyle) -> Unit,
    onThicknessChange: (Float) -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onSelectColor: (Int) -> Unit,
    onDragEnd: () -> Unit
) {
    val frame = editState.frame

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        if (frame.style != FrameStyle.NONE) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    StudioPrecisionSlider(
                        label = "Border",
                        value = frame.thickness * 100f,
                        valueRange = 1.5f..14f,
                        valueText = "${(frame.thickness * 100f).roundToInt()}",
                        onValueChange = { onThicknessChange(it / 100f) },
                        onValueChangeFinished = onDragEnd
                    )
                }
                if (frame.style != FrameStyle.CINEMA) {
                    Box(modifier = Modifier.weight(1f)) {
                        StudioPrecisionSlider(
                            label = "Corners",
                            value = frame.cornerRadius * 100f,
                            valueRange = 0f..14f,
                            valueText = "${(frame.cornerRadius * 100f).roundToInt()}",
                            onValueChange = { onCornerRadiusChange(it / 100f) },
                            onValueChangeFinished = onDragEnd
                        )
                    }
                }
            }

            if (frame.style != FrameStyle.CINEMA) {
                ColorSwatchRow(
                    colors = StudioCatalog.frameColors,
                    selectedColor = frame.colorArgb,
                    onSelect = { c -> c?.let(onSelectColor) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FrameStyle.entries) { style ->
                val selected = frame.style == style
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AmberPrimary else StudioSurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                    modifier = Modifier.clickable { onSelectStyle(style) }
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}
