package com.example.ui.collage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.BitmapRenderer
import com.example.model.CollageLayout
import com.example.model.CollageState
import com.example.model.CropAspectRatio
import com.example.model.PhotoSource
import com.example.model.StudioCatalog
import com.example.ui.editor.ColorSwatchRow
import com.example.ui.editor.StudioPrecisionSlider
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollageScreen(
    collageState: CollageState,
    isExporting: Boolean,
    onBack: () -> Unit,
    onSelectLayout: (CollageLayout) -> Unit,
    onUpdateStyle: ((CollageState) -> CollageState) -> Unit,
    onPickGalleryForSlot: (Int) -> Unit,
    onSetSlotPhoto: (Int, PhotoSource) -> Unit,
    onSaveCollage: () -> Unit,
    onOpenInEditor: () -> Unit
) {
    BackHandler(onBack = onBack)

    var activeSlotDialog by remember { mutableStateOf<Int?>(null) }
    var activeControlTab by remember { mutableIntStateOf(0) } // 0=Layouts, 1=Spacing/Corners, 2=Background/Ratio

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        // Top Bar
        Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("collage_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.editor_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.collage_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Tap any tile to swap photo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isExporting) {
                    CircularProgressIndicator(
                        color = AmberPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(22.dp)
                    )
                } else {
                    OutlinedButton(
                        onClick = onOpenInEditor,
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("collage_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = onSaveCollage,
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = Color(0xFF1A1102)
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .padding(end = 6.dp)
                            .testTag("collage_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Live Interactive Collage Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val availW = with(density) { maxWidth.toPx().coerceAtLeast(120f) }
            val availH = with(density) { maxHeight.toPx().coerceAtLeast(120f) }
            val ratio = collageState.aspectRatio.ratio ?: 1f
            val boxRatio = availW / availH
            val (canvasW, canvasH) = if (ratio > boxRatio) {
                availW to (availW / ratio)
            } else {
                (availH * ratio) to availH
            }
            val scale = min(canvasW, canvasH) / 360f
            val gapPx = collageState.spacingDp * scale
            val radiusDp = with(density) { (collageState.cornerRadiusDp * scale).toDp() }
            val rects = remember(collageState.layout, canvasW, canvasH, gapPx) {
                BitmapRenderer.computeCollageRects(collageState.layout, canvasW, canvasH, gapPx)
            }

            Box(
                modifier = Modifier
                    .size(
                        width = with(density) { canvasW.toDp() },
                        height = with(density) { canvasH.toDp() }
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(collageState.backgroundColorArgb))
                    .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
            ) {
                rects.forEachIndexed { idx, rect ->
                    val source = collageState.slots.getOrNull(idx)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                            .size(
                                width = with(density) { rect.width().toDp() },
                                height = with(density) { rect.height().toDp() }
                            )
                            .clip(RoundedCornerShape(radiusDp))
                            .background(StudioSurfaceElevated)
                            .clickable { activeSlotDialog = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        when (source) {
                            is PhotoSource.Sample -> Image(
                                painter = painterResource(source.resId),
                                contentDescription = source.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            is PhotoSource.GalleryUri -> AsyncImage(
                                model = source.uri,
                                contentDescription = "Collage tile ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            is PhotoSource.LocalFile -> AsyncImage(
                                model = File(source.path),
                                contentDescription = "Collage tile ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.collage_add_photo),
                                    tint = AmberPrimary
                                )
                                Text(
                                    text = "Add",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Subtle tile badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Collage Controls Dock
        Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = StudioBorder.copy(alpha = 0.65f))

                when (activeControlTab) {
                    0 -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(CollageLayout.entries) { layout ->
                                val selected = collageState.layout == layout
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) AmberPrimary else StudioSurfaceElevated,
                                    border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                                    modifier = Modifier.clickable { onSelectLayout(layout) }
                                ) {
                                    Text(
                                        text = layout.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color(0xFF1A1102) else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            StudioPrecisionSlider(
                                label = "Gap Spacing",
                                value = collageState.spacingDp,
                                valueRange = 0f..24f,
                                valueText = "${collageState.spacingDp.roundToInt()}dp",
                                onValueChange = { v -> onUpdateStyle { it.copy(spacingDp = v) } }
                            )
                            StudioPrecisionSlider(
                                label = "Corner Radius",
                                value = collageState.cornerRadiusDp,
                                valueRange = 0f..28f,
                                valueText = "${collageState.cornerRadiusDp.roundToInt()}dp",
                                onValueChange = { v -> onUpdateStyle { it.copy(cornerRadiusDp = v) } }
                            )
                        }
                    }
                    2 -> {
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            val ratios = listOf(
                                CropAspectRatio.SQUARE,
                                CropAspectRatio.PORTRAIT_4_5,
                                CropAspectRatio.PORTRAIT_3_4,
                                CropAspectRatio.LANDSCAPE_4_3,
                                CropAspectRatio.WIDE_16_9
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ratios) { ratio ->
                                    val selected = collageState.aspectRatio == ratio
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) AmberPrimary else StudioSurfaceElevated,
                                        border = BorderStroke(1.dp, if (selected) AmberPrimary else StudioBorder),
                                        modifier = Modifier.clickable { onUpdateStyle { it.copy(aspectRatio = ratio) } }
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
                            Spacer(modifier = Modifier.height(10.dp))
                            ColorSwatchRow(
                                colors = StudioCatalog.frameColors,
                                selectedColor = collageState.backgroundColorArgb,
                                onSelect = { c -> c?.let { col -> onUpdateStyle { it.copy(backgroundColorArgb = col) } } }
                            )
                        }
                    }
                }

                HorizontalDivider(color = StudioBorder.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("Layout", "Border", "Ratio & Color").forEachIndexed { idx, label ->
                        val active = activeControlTab == idx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) AmberPrimary.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (active) BorderStroke(1.dp, AmberPrimary) else null,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { activeControlTab = idx }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) AmberLight else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Slot Photo Chooser Sheet
    activeSlotDialog?.let { slotIndex ->
        ModalBottomSheet(
            onDismissRequest = { activeSlotDialog = null },
            containerColor = StudioSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Choose Photo for Tile ${slotIndex + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        activeSlotDialog = null
                        onPickGalleryForSlot(slotIndex)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = Color(0xFF1A1102)
                    )
                ) {
                    Icon(imageVector = Icons.Outlined.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick from Device Gallery")
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "OR USE STUDIO SAMPLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberLight
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioCatalog.samplePhotos.forEach { sample ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    onSetSlotPhoto(slotIndex, sample)
                                    activeSlotDialog = null
                                }
                        ) {
                            Image(
                                painter = painterResource(sample.resId),
                                contentDescription = sample.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }
}
