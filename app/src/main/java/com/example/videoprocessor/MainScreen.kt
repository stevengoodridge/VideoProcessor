package com.example.videoprocessor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

private data class ProcessingParams(
    val mode: ProcessingMode = ProcessingMode.CONTRAST_BRIGHTNESS,
    val alpha: Float = 1.0f,
    val beta: Float = 0.0f
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // --- Camera permission ---
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // --- Processing state (UI thread) ---
    var processingMode by remember { mutableStateOf(ProcessingMode.CONTRAST_BRIGHTNESS) }
    var alphaText by remember { mutableStateOf("1.0") }
    var betaText by remember { mutableStateOf("0.0") }

    // Thread-safe snapshot read by the analyzer on its background thread
    val paramsRef = remember { AtomicReference(ProcessingParams()) }
    LaunchedEffect(processingMode, alphaText, betaText) {
        paramsRef.set(
            ProcessingParams(
                mode  = processingMode,
                alpha = alphaText.toFloatOrNull() ?: 1.0f,
                beta  = betaText.toFloatOrNull()  ?: 0.0f
            )
        )
    }

    // --- Current processed frame for display ---
    var currentFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // --- CameraX setup ---
    if (hasCameraPermission) {
        val executor = remember { Executors.newSingleThreadExecutor() }

        DisposableEffect(Unit) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                    // Read rotation before closing; convert to Bitmap while open.
                    val rotationDegrees = imageProxy.imageInfo.rotationDegrees
                    var bitmap = imageProxy.toBitmap()
                    imageProxy.close()

                    // Rotate to display orientation when needed.
                    if (rotationDegrees != 0) {
                        val matrix = android.graphics.Matrix()
                        matrix.postRotate(rotationDegrees.toFloat())
                        bitmap = android.graphics.Bitmap.createBitmap(
                            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                        )
                    }

                    val p = paramsRef.get()
                    val processed = FrameProcessor.process(bitmap, p.mode, p.alpha, p.beta)
                    val imageBitmap = processed.asImageBitmap()
                    mainHandler.post { currentFrame = imageBitmap }
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Log.e("VideoProcessor", "Camera binding failed", e)
                }
            }, ContextCompat.getMainExecutor(context))

            onDispose {
                executor.shutdown()
            }
        }
    }

    // --- UI ---
    Column(modifier = Modifier.fillMaxSize()) {

        // Controls bar
        Surface(shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Processing mode dropdown
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    modifier = Modifier.width(200.dp)
                ) {
                    OutlinedTextField(
                        value = processingMode.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Processing") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        ProcessingMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                onClick = {
                                    processingMode = mode
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                // Multiply (contrast)
                OutlinedTextField(
                    value = alphaText,
                    onValueChange = { alphaText = it },
                    label = { Text("Multiply") },
                    modifier = Modifier.width(110.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                // Add (brightness)
                OutlinedTextField(
                    value = betaText,
                    onValueChange = { betaText = it },
                    label = { Text("Add") },
                    modifier = Modifier.width(110.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        }

        // Video display
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val frame = currentFrame
            if (frame != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawImage(
                        image = frame,
                        dstSize = IntSize(size.width.toInt(), size.height.toInt())
                    )
                }
            }
            if (!hasCameraPermission) {
                Text("Camera permission is required", color = Color.White)
            }
        }
    }
}
