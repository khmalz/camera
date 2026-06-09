package com.example.camera.ui

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Rational
import android.view.ViewGroup
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CameraScreen(onNavigateToGallery: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.roundToPx() }

    // Camera Configuration States
    var flashState by remember { mutableIntStateOf(0) } // 0 = Off, 1 = On, 2 = Torch
    var currentMode by remember { mutableStateOf("Foto") }
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Use Cases
    val imageCapture = remember { ImageCapture.Builder().build() }
    val videoCapture = remember {
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
            .build()
        VideoCapture.withOutput(recorder)
    }

    // UI States
    var isMenuExpanded by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableStateOf("3:4") }
    var timerMode by remember { mutableStateOf("0S") }
    var countdown by remember { mutableIntStateOf(0) }
    var showCaptureFlash by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    
    // Action States
    var recording by remember { mutableStateOf<Recording?>(null) }
    var recordingDuration by remember { mutableLongStateOf(0L) }
    var latestUri by remember { mutableStateOf<Uri?>(null) }

    // Check front camera availability
    LaunchedEffect(cameraProviderFuture) {
        val provider = cameraProviderFuture.get()
        hasFrontCamera = try {
            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        } catch (e: Exception) {
            false
        }
    }

    LaunchedEffect(flashState, cameraControl) {
        cameraControl?.enableTorch(flashState == 2)
    }

    // Video Duration Timer
    LaunchedEffect(recording) {
        if (recording != null) {
            val start = System.currentTimeMillis()
            while (true) {
                delay(1000)
                recordingDuration = (System.currentTimeMillis() - start) / 1000
            }
        } else {
            recordingDuration = 0L
        }
    }

    // Fetch latest photo for thumbnail on start
    LaunchedEffect(Unit) {
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE)
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?"
        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val typeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val id = cursor.getLong(idColumn)
                val type = cursor.getInt(typeColumn)
                val baseUri = if (type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                latestUri = Uri.withAppendedPath(baseUri, id.toString())
            }
        }
    }

    // Cleanup recording on dispose
    DisposableEffect(Unit) {
        onDispose {
            recording?.stop()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        
        // Dynamic Aspect Ratio modifier
        val previewModifier = when (aspectRatio) {
            "1:1" -> Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds()
            "3:4" -> Modifier.fillMaxWidth().aspectRatio(3f / 4f).clipToBounds()
            "9:16" -> Modifier.fillMaxWidth().aspectRatio(9f / 16f).clipToBounds()
            else -> Modifier.fillMaxSize().clipToBounds() // "Full"
        }

        // Camera Preview Wrapper
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = previewModifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val offset = down.position
                        focusPoint = offset
                        previewViewRef?.let { pv ->
                            val factory = SurfaceOrientedMeteringPointFactory(pv.width.toFloat(), pv.height.toFloat())
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(point).build()
                            cameraControl?.startFocusAndMetering(action)
                        }
                        coroutineScope.launch {
                            delay(2000)
                            focusPoint = null
                        }
                    }
                }
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        previewViewRef = previewView

                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                            // Apply flash mode
                            imageCapture.flashMode = when (flashState) {
                                1 -> ImageCapture.FLASH_MODE_ON
                                else -> ImageCapture.FLASH_MODE_OFF
                            }

                            try {
                                val ratioRational = when (aspectRatio) {
                                    "1:1" -> Rational(1, 1)
                                    "3:4" -> Rational(3, 4)
                                    "9:16" -> Rational(9, 16)
                                    else -> Rational(screenWidthPx, screenHeightPx)
                                }
                                val viewPort = ViewPort.Builder(ratioRational, previewView.display?.rotation ?: android.view.Surface.ROTATION_0)
                                    .setScaleType(ViewPort.FILL_CENTER)
                                    .build()
                                val useCaseGroup = UseCaseGroup.Builder()
                                    .addUseCase(preview)
                                    .addUseCase(if (currentMode == "Foto") imageCapture else videoCapture)
                                    .setViewPort(viewPort)
                                    .build()

                                cameraProvider.unbindAll()
                                val camera = cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, useCaseGroup)
                                cameraControl = camera.cameraControl
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = {
                        // Rebind when mode or selector changes
                        val cameraProvider = cameraProviderFuture.get()
                        try {
                            val preview = Preview.Builder().build().also { p ->
                                p.setSurfaceProvider(it.surfaceProvider)
                            }
                            imageCapture.flashMode = when (flashState) {
                                1 -> ImageCapture.FLASH_MODE_ON
                                else -> ImageCapture.FLASH_MODE_OFF
                            }
                            val ratioRational = when (aspectRatio) {
                                "1:1" -> Rational(1, 1)
                                "3:4" -> Rational(3, 4)
                                "9:16" -> Rational(9, 16)
                                else -> Rational(screenWidthPx, screenHeightPx)
                            }
                            val viewPort = ViewPort.Builder(ratioRational, previewViewRef?.display?.rotation ?: android.view.Surface.ROTATION_0)
                                .setScaleType(ViewPort.FILL_CENTER)
                                .build()
                            val useCaseGroup = UseCaseGroup.Builder()
                                .addUseCase(preview)
                                .addUseCase(if (currentMode == "Foto") imageCapture else videoCapture)
                                .setViewPort(viewPort)
                                .build()

                            cameraProvider.unbindAll()
                            val camera = cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, useCaseGroup)
                            cameraControl = camera.cameraControl
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                )

                // Focus Icon Overlay
                focusPoint?.let { point ->
                    val iconRadiusPx = with(density) { 24.dp.toPx() }
                    Icon(
                        imageVector = Icons.Default.FilterCenterFocus,
                        contentDescription = "Focus",
                        tint = Color.Yellow,
                        modifier = Modifier
                            .offset { IntOffset((point.x - iconRadiusPx).toInt(), (point.y - iconRadiusPx).toInt()) }
                            .size(48.dp)
                    )
                }
            }
        }

        // White Flash Overlay
        AnimatedVisibility(
            visible = showCaptureFlash,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.8f)))
        }

        // Timer Countdown Overlay
        if (countdown > 0) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = countdown.toString(),
                    color = Color.White,
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val overlayColor = if (aspectRatio == "Full") Color.Transparent else Color.Black.copy(alpha = 0.6f)

        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(overlayColor)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                flashState = (flashState + 1) % 3
            }) {
                val icon = when (flashState) {
                    0 -> Icons.Default.FlashOff
                    1 -> Icons.Default.FlashOn
                    else -> Icons.Default.FlashAuto // FlashAuto visual to represent Torch
                }
                Icon(
                    imageVector = icon,
                    contentDescription = "Flash Toggle",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            IconButton(onClick = { isMenuExpanded = !isMenuExpanded }) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(overlayColor)
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mode Selector
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Video",
                    color = if (currentMode == "Video") Color.Yellow else Color.White,
                    fontWeight = if (currentMode == "Video") FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .clickable(enabled = recording == null) { currentMode = "Video" }
                        .padding(8.dp)
                )
                Text(
                    text = "Foto",
                    color = if (currentMode == "Foto") Color.Yellow else Color.White,
                    fontWeight = if (currentMode == "Foto") FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .clickable(enabled = recording == null) { currentMode = "Foto" }
                        .padding(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Video Duration Text
            if (recording != null) {
                val mins = recordingDuration / 60
                val secs = recordingDuration % 60
                Text(
                    text = String.format(Locale.US, "%02d:%02d", mins, secs),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(30.dp)) // Placeholder to avoid jumping UI
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: History/Gallery Button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.DarkGray)
                        .clickable { onNavigateToGallery() },
                    contentAlignment = Alignment.Center
                ) {
                    if (latestUri != null) {
                        AsyncImage(
                            model = latestUri,
                            contentDescription = "Gallery",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Gallery",
                            tint = Color.White
                        )
                    }
                }

                // Middle: Capture/Record Button
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (currentMode == "Foto") {
                                coroutineScope.launch {
                                    val delaySeconds = timerMode.dropLast(1).toIntOrNull() ?: 0
                                    if (delaySeconds > 0) {
                                        for (i in delaySeconds downTo 1) {
                                            countdown = i
                                            delay(1000)
                                        }
                                        countdown = 0
                                    }

                                    // Visual Flash
                                    showCaptureFlash = true
                                    coroutineScope.launch { delay(100); showCaptureFlash = false }

                                    val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
                                    val contentValues = ContentValues().apply {
                                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                                        if(Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                                            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraApp")
                                        }
                                    }
                                    val outputOptions = ImageCapture.OutputFileOptions
                                        .Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                                        .build()

                                    imageCapture.takePicture(
                                        outputOptions, 
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onError(exc: ImageCaptureException) {}
                                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                                latestUri = output.savedUri
                                            }
                                        }
                                    )
                                }
                            } else {
                                if (recording != null) {
                                    recording?.stop()
                                    recording = null
                                } else {
                                    val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
                                    val contentValues = ContentValues().apply {
                                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                                        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                                        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                                            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraApp")
                                        }
                                    }

                                    val mediaStoreOutputOptions = MediaStoreOutputOptions
                                        .Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                                        .setContentValues(contentValues)
                                        .build()

                                    recording = videoCapture.output
                                        .prepareRecording(context, mediaStoreOutputOptions)
                                        .withAudioEnabled()
                                        .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                                            if (recordEvent is VideoRecordEvent.Finalize) {
                                                latestUri = recordEvent.outputResults.outputUri
                                                recording = null
                                            }
                                        }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(if (recording != null) Color.Red else Color.Transparent)
                    ) {
                         if (currentMode == "Video" && recording == null) {
                             Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.Red).align(Alignment.Center))
                         }
                         if (recording != null) {
                             Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).background(Color.White).align(Alignment.Center))
                         }
                    }
                }

                // Right: Reverse Camera Button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (hasFrontCamera) Color.DarkGray else Color.DarkGray.copy(alpha = 0.5f))
                        .clickable(enabled = hasFrontCamera) {
                            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Reverse Camera",
                        tint = if (hasFrontCamera) Color.White else Color.Gray
                    )
                }
            }
        }

        // Settings Menu Overlay
        if (isMenuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { isMenuExpanded = false }
            )
        }

        val menuBgColor = if (aspectRatio == "Full") Color.Black.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.8f)

        AnimatedVisibility(
            visible = isMenuExpanded,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 80.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(menuBgColor)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Aspect Ratio Row
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.DarkGray.copy(alpha = 0.5f)).padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ratios = listOf("1:1", "3:4", "9:16", "Full")
                    ratios.forEach { ratio ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (aspectRatio == ratio) Color.Yellow else Color.Transparent)
                                .clickable { aspectRatio = ratio }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ratio,
                                color = if (aspectRatio == ratio) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Timer Row
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.DarkGray.copy(alpha = 0.5f)).padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val timers = listOf("0S", "3S", "5S", "10S")
                    timers.forEach { timer ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (timerMode == timer) Color.Yellow else Color.Transparent)
                                .clickable { timerMode = timer }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (timer == "0S") {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Timer Off",
                                    tint = if (timerMode == timer) Color.Black else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = timer,
                                    color = if (timerMode == timer) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
