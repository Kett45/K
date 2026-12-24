package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Rational
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.localization.LocalAppStrings
import com.example.ui.theme.LocalAdatyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Instant 1:1 square quick-capture camera powered by CameraX:
 * - Zoom locked strictly at 1.0x (no pinch-to-zoom)
 * - CAPTURE_MODE_MINIMIZE_LATENCY for fast shutter response
 * - Guaranteed EXIF-rotated 1:1 square crop JPEG
 * - Fast inline preview with Retake / Save (✓) before committing to day_photos
 */
@Composable
fun QuickCameraDialog(
    createOutputFile: () -> File,
    onPhotoSaved: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var hasBackCamera by remember { mutableStateOf(true) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var switchRotationTarget by remember { mutableFloatStateOf(0f) }
    val switchIconRotation by animateFloatAsState(
        targetValue = switchRotationTarget,
        animationSpec = tween(260),
        label = "camera_switch_rotation"
    )
    var isCapturing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var savedAndClosing by remember { mutableStateOf(false) }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(flashMode) {
        imageCapture.flashMode = flashMode
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProvider?.unbindAll() }
            if (!savedAndClosing) {
                runCatching { capturedFile?.delete() }
            }
            previewBitmap?.recycle()
        }
    }

    LaunchedEffect(hasCameraPermission, capturedFile, lensFacing) {
        if (!hasCameraPermission || capturedFile != null) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                cameraProvider = provider
                val backAvailable = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                }.getOrDefault(false)
                val frontAvailable = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                }.getOrDefault(false)
                hasBackCamera = backAvailable
                hasFrontCamera = frontAvailable

                val effectiveFacing = when {
                    lensFacing == CameraSelector.LENS_FACING_FRONT && !frontAvailable && backAvailable ->
                        CameraSelector.LENS_FACING_BACK
                    lensFacing == CameraSelector.LENS_FACING_BACK && !backAvailable && frontAvailable ->
                        CameraSelector.LENS_FACING_FRONT
                    else -> lensFacing
                }
                if (effectiveFacing != lensFacing) {
                    lensFacing = effectiveFacing
                }
                if (effectiveFacing == CameraSelector.LENS_FACING_FRONT && flashMode != ImageCapture.FLASH_MODE_OFF) {
                    flashMode = ImageCapture.FLASH_MODE_OFF
                    imageCapture.flashMode = ImageCapture.FLASH_MODE_OFF
                }

                val selector = CameraSelector.Builder()
                    .requireLensFacing(effectiveFacing)
                    .build()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
                val viewPort = ViewPort.Builder(Rational(1, 1), rotation)
                    .setScaleType(ViewPort.FILL_CENTER)
                    .build()
                val useCaseGroup = UseCaseGroup.Builder()
                    .addUseCase(preview)
                    .addUseCase(imageCapture)
                    .setViewPort(viewPort)
                    .build()
                provider.unbindAll()
                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    useCaseGroup
                )
                // Enforce 1.0x fixed zoom (no zoom allowed)
                runCatching { camera.cameraControl.setZoomRatio(1.0f) }
            }.onFailure {
                errorMessage = strings.quickCameraCaptureError
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun discardPreviewAndResume() {
        runCatching { capturedFile?.delete() }
        capturedFile = null
        previewBitmap?.recycle()
        previewBitmap = null
        errorMessage = null
    }

    fun triggerFastCapture() {
        if (isCapturing || !hasCameraPermission) return
        isCapturing = true
        errorMessage = null
        val capturedFromFront = (lensFacing == CameraSelector.LENS_FACING_FRONT)
        imageCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
        val outFile = createOutputFile()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    coroutineScope.launch {
                        val squareBitmap = withContext(Dispatchers.IO) {
                            cropFileToSquareJpeg(outFile, isFrontCamera = capturedFromFront)
                        }
                        isCapturing = false
                        if (squareBitmap != null) {
                            runCatching { cameraProvider?.unbindAll() }
                            previewBitmap?.recycle()
                            previewBitmap = squareBitmap
                            capturedFile = outFile
                        } else {
                            runCatching { outFile.delete() }
                            errorMessage = strings.quickCameraCaptureError
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    runCatching { outFile.delete() }
                    errorMessage = strings.quickCameraCaptureError
                }
            }
        )
    }

    Dialog(
        onDismissRequest = {
            if (!isCapturing) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
                .testTag("quick_camera_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("quick_camera_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.close)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.quickCameraTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "1:1  •  1.0x",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }

                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Exact 1:1 Square Viewfinder or Captured Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF12161E))
                        .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = previewBitmap
                    when {
                        !hasCameraPermission -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = strings.quickCameraTitle,
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = strings.quickCameraPermissionNeeded,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                if (permissionRequestedOnce) {
                                    Button(
                                        onClick = {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(strings.grantButton)
                                    }
                                }
                            }
                        }
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = strings.quickCameraTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("quick_camera_preview_image")
                            )
                        }
                        else -> {
                            AndroidView(
                                factory = { previewView },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isCapturing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Bottom Controls: Shutter vs Retake / Save Preview Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    } else if (capturedFile == null && hasCameraPermission) {
                        Text(
                            text = strings.quickCameraHint,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }

                    val readyFile = capturedFile
                    if (readyFile != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { discardPreviewAndResume() },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("quick_camera_retake_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = strings.quickCameraRetake,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.quickCameraRetake,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = {
                                    savedAndClosing = true
                                    onPhotoSaved(readyFile)
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = adatyColors.emeraldAccent,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("quick_camera_save_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = strings.quickCameraSave,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.quickCameraSave,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left slot: Flash toggle (automatically hidden on front camera)
                            Box(
                                modifier = Modifier.size(56.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hasCameraPermission && lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    FilledIconButton(
                                        onClick = {
                                            flashMode = when (flashMode) {
                                                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                                else -> ImageCapture.FLASH_MODE_OFF
                                            }
                                        },
                                        enabled = !isCapturing,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = Color.White.copy(alpha = 0.16f),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("quick_camera_flash_btn")
                                    ) {
                                        Icon(
                                            imageVector = when (flashMode) {
                                                ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn
                                                ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto
                                                else -> Icons.Filled.FlashOff
                                            },
                                            contentDescription = strings.quickCameraTitle
                                        )
                                    }
                                }
                            }

                            // Center slot: Fast 1:1 Shutter button
                            Surface(
                                onClick = { triggerFastCapture() },
                                enabled = hasCameraPermission && !isCapturing,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = if (hasCameraPermission) 1f else 0.35f),
                                modifier = Modifier
                                    .size(76.dp)
                                    .border(4.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    .padding(6.dp)
                                    .testTag("quick_camera_shutter_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(if (isCapturing) Color.Gray else Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = strings.quickCameraTitle,
                                        tint = Color.Black,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            // Right slot: Front / Back camera switch (only when both lenses exist)
                            Box(
                                modifier = Modifier.size(56.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hasCameraPermission && hasFrontCamera && hasBackCamera) {
                                    FilledIconButton(
                                        onClick = {
                                            switchRotationTarget += 180f
                                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                                flashMode = ImageCapture.FLASH_MODE_OFF
                                                CameraSelector.LENS_FACING_FRONT
                                            } else {
                                                CameraSelector.LENS_FACING_BACK
                                            }
                                        },
                                        enabled = !isCapturing,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = Color.White.copy(alpha = 0.16f),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("quick_camera_switch_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Cameraswitch,
                                            contentDescription = strings.quickCameraSwitchLens,
                                            modifier = Modifier.rotate(switchIconRotation)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure EXIF + front-camera orientation transform resolver.
 * Applies clockwise [rotationDegrees] first, then optional display-space horizontal flip.
 * Front-camera shots are mirrored horizontally once to match the natural live preview,
 * avoiding double-flipping if EXIF already carries a horizontal mirror flag.
 */
object CameraOrientationPolicy {
    data class TransformSpec(
        val rotationDegrees: Float,
        val flipHorizontalAfterRotate: Boolean
    )

    fun resolveTransform(exifOrientation: Int, isFrontCamera: Boolean): TransformSpec {
        val (rotation, exifMirrored) = when (exifOrientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0f to true
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f to false
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180f to true
            ExifInterface.ORIENTATION_TRANSPOSE -> 90f to true
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f to false
            ExifInterface.ORIENTATION_TRANSVERSE -> 270f to true
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f to false
            else -> 0f to false
        }
        return TransformSpec(
            rotationDegrees = rotation,
            flipHorizontalAfterRotate = exifMirrored || isFrontCamera
        )
    }
}

/**
 * Decodes captured JPEG, honors all 8 EXIF orientations, mirrors front-camera captures
 * once to match the live preview, center-crops cleanly to an exact 1:1 square,
 * and saves an upright ORIENTATION_NORMAL JPEG back to [file].
 */
private fun cropFileToSquareJpeg(file: File, isFrontCamera: Boolean): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 2048) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val transform = CameraOrientationPolicy.resolveTransform(orientation, isFrontCamera)
        val oriented = if (transform.rotationDegrees != 0f || transform.flipHorizontalAfterRotate) {
            val matrix = Matrix().apply {
                if (transform.rotationDegrees != 0f) {
                    postRotate(transform.rotationDegrees)
                }
                if (transform.flipHorizontalAfterRotate) {
                    postScale(-1f, 1f)
                }
            }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        val side = min(oriented.width, oriented.height)
        val offsetX = (oriented.width - side) / 2
        val offsetY = (oriented.height - side) / 2
        val square = if (oriented.width != oriented.height) {
            Bitmap.createBitmap(oriented, offsetX, offsetY, side, side)
                .also { if (it !== oriented) oriented.recycle() }
        } else {
            oriented
        }

        FileOutputStream(file).use { out ->
            square.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        square
    }.getOrNull()
}
