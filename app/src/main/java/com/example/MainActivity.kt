package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.BitmapRenderer
import com.example.model.PhotoSource
import com.example.ui.collage.CollageScreen
import com.example.ui.editor.EditorScreen
import com.example.ui.home.HomeScreen
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.LuminaStudioTheme
import com.example.ui.theme.StudioSurfaceElevated
import com.example.viewmodel.AppScreen
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            LuminaStudioTheme {
                LuminaStudioApp()
            }
        }
    }
}

@Composable
private fun LuminaStudioApp(
    viewModel: StudioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Zero-permission Android Photo Picker for main editor
    val mainPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.openPhotoInEditor(PhotoSource.GalleryUri(uri, "Gallery Photo"))
        }
    }

    // Zero-permission Android Photo Picker for collage slot replacement
    val collageSlotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = uiState.pendingCollageSlotIndex
        if (uri != null && slot != null) {
            viewModel.setCollageSlotPhoto(slot, PhotoSource.GalleryUri(uri, "Gallery Photo"))
        } else {
            viewModel.setPendingCollageSlot(null)
        }
    }

    // Full-res Camera Capture via FileProvider
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            viewModel.openPhotoInEditor(PhotoSource.GalleryUri(capturedUri, "Camera Capture"))
        }
        pendingCameraUri = null
    }

    val launchCamera: () -> Unit = {
        val uri = BitmapRenderer.createCameraCaptureUri(context)
        pendingCameraUri = uri
        cameraCaptureLauncher.launch(uri)
    }

    // Runtime CAMERA permission launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        }
    }

    val requestCameraShot: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Handle one-shot Snackbar messages
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    // Handle one-shot Share Intent
    LaunchedEffect(uiState.shareUriEvent) {
        val (uri, mimeType) = uiState.shareUriEvent ?: return@LaunchedEffect
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Photo"))
        viewModel.consumeShareEvent()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = uiState.screen,
            label = "studio_screen_transition"
        ) { screen ->
            when (screen) {
                AppScreen.Home -> HomeScreen(
                    recentCreations = uiState.recentCreations,
                    onImportPhotoClick = {
                        mainPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTakePhotoClick = requestCameraShot,
                    onOpenCollageClick = viewModel::openCollageStudio,
                    onSelectSample = { sample -> viewModel.openPhotoInEditor(sample) },
                    onOpenRecent = { recent ->
                        viewModel.openPhotoInEditor(PhotoSource.LocalFile(recent.filePath, recent.title))
                    },
                    onShareRecent = viewModel::shareRecentCreation,
                    onDeleteRecent = viewModel::deleteRecentCreation
                )

                AppScreen.Editor -> EditorScreen(
                    uiState = uiState,
                    viewModel = viewModel
                )

                AppScreen.Collage -> CollageScreen(
                    collageState = uiState.collageState,
                    isExporting = uiState.isExporting,
                    onBack = viewModel::navigateHome,
                    onSelectLayout = viewModel::setCollageLayout,
                    onUpdateStyle = viewModel::updateCollageStyle,
                    onPickGalleryForSlot = { slotIndex ->
                        viewModel.setPendingCollageSlot(slotIndex)
                        collageSlotPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSetSlotPhoto = viewModel::setCollageSlotPhoto,
                    onSaveCollage = viewModel::saveCollageToGallery,
                    onOpenInEditor = viewModel::openCollageInEditor
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = StudioSurfaceElevated,
                contentColor = Color.White,
                actionColor = AmberPrimary
            )
        }
    }
}
