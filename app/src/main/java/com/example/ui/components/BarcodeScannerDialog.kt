package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.localization.LocalAppStrings
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@androidx.camera.core.ExperimentalGetImage
@Composable
fun BarcodeScannerDialog(
    onDismiss: () -> Unit,
    onBarcodeDetected: (String) -> Unit,
    continuousMode: Boolean = false,
    paused: Boolean = false
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val currentPaused by androidx.compose.runtime.rememberUpdatedState(paused)
    val currentContinuous by androidx.compose.runtime.rememberUpdatedState(continuousMode)
    val currentOnBarcodeDetected by androidx.compose.runtime.rememberUpdatedState(onBarcodeDetected)
    val currentOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)

    val lastScannedRef = remember { java.util.concurrent.atomic.AtomicReference("") }
    val lastScanTimeRef = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val dismissedOnce = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    var torchEnabled by remember { mutableStateOf(false) }
    var zoomedIn by remember { mutableStateOf(false) }
    var manualBarcode by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastScanned by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }
    var scanFlashActive by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }

    val toneGenerator = remember {
        try {
            android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 100)
        } catch (_: Exception) {
            null
        }
    }

    fun triggerScanFeedback() {
        try {
            toneGenerator?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 130)
        } catch (_: Exception) {
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(android.os.VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    android.os.VibrationEffect.createOneShot(90L, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    v?.vibrate(android.os.VibrationEffect.createOneShot(90L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(90L)
                }
            }
        } catch (_: Exception) {
        }
        scanFlashActive = true
    }

    LaunchedEffect(scanFlashActive) {
        if (scanFlashActive) {
            kotlinx.coroutines.delay(550L)
            scanFlashActive = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        try {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(zoomedIn, boundCamera) {
        try {
            boundCamera?.cameraControl?.setZoomRatio(if (zoomedIn) 2.0f else 1.0f)
        } catch (_: Exception) {
        }
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_CODABAR,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            try { scanner.close() } catch (_: Exception) {}
            try { toneGenerator?.release() } catch (_: Exception) {}
            analyzerExecutor.shutdown()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.scanBarcode, style = MaterialTheme.typography.titleLarge)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasCameraPermission) {
                            androidx.compose.material3.TextButton(
                                onClick = { zoomedIn = !zoomedIn }
                            ) {
                                Text(if (zoomedIn) "2×" else "1×")
                            }
                            IconButton(onClick = { torchEnabled = !torchEnabled }) {
                                Icon(
                                    if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = "Flash"
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("scanner_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.close)
                        }
                    }
                }

                // Camera viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission && cameraError == null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val mainExecutor = ContextCompat.getMainExecutor(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val analysis = ImageAnalysis.Builder()
                                            .setTargetResolution(Size(1280, 720))
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                        analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                            val mediaImage = imageProxy.image
                                            if (mediaImage != null && !currentPaused) {
                                                val inputImage = InputImage.fromMediaImage(
                                                    mediaImage,
                                                    imageProxy.imageInfo.rotationDegrees
                                                )
                                                scanner.process(inputImage)
                                                    .addOnSuccessListener(mainExecutor) { barcodes ->
                                                        val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
                                                        if (value != null && !currentPaused) {
                                                            val now = System.currentTimeMillis()
                                                            val prev = lastScannedRef.get()
                                                            val prevTime = lastScanTimeRef.get()
                                                            if (value != prev || now - prevTime > 1800L) {
                                                                lastScannedRef.set(value)
                                                                lastScanTimeRef.set(now)
                                                                lastScanned = value
                                                                lastScanTime = now
                                                                triggerScanFeedback()
                                                                currentOnBarcodeDetected(value)
                                                                if (!currentContinuous && dismissedOnce.compareAndSet(false, true)) {
                                                                    currentOnDismiss()
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .addOnCompleteListener {
                                                        imageProxy.close()
                                                    }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                        cameraProvider.unbindAll()
                                        boundCamera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    } catch (e: Exception) {
                                        cameraError = e.localizedMessage ?: "Camera unavailable"
                                    }
                                }, mainExecutor)
                                previewView
                            }
                        )

                        // Reticle overlay (flashes bright green on successful scan!)
                        val accent = if (scanFlashActive) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        ) {
                            drawRect(color = Color.Black.copy(alpha = if (scanFlashActive) 0.30f else 0.45f))
                            val boxW = size.width * 0.78f
                            val boxH = (size.height * 0.34f).coerceAtLeast(150f)
                            val left = (size.width - boxW) / 2f
                            val top = (size.height - boxH) / 2f
                            drawRoundRect(
                                color = Color.Transparent,
                                topLeft = Offset(left, top),
                                size = ComposeSize(boxW, boxH),
                                cornerRadius = CornerRadius(18f, 18f),
                                blendMode = BlendMode.Clear
                            )
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(left, top),
                                size = ComposeSize(boxW, boxH),
                                cornerRadius = CornerRadius(18f, 18f),
                                style = Stroke(width = if (scanFlashActive) 8f else 4f)
                            )
                            val rect = Rect(left, top, left + boxW, top + boxH)
                            drawLine(
                                color = accent,
                                start = Offset(rect.left + 16f, rect.center.y),
                                end = Offset(rect.right - 16f, rect.center.y),
                                strokeWidth = if (scanFlashActive) 5f else 3f
                            )
                        }

                        if (scanFlashActive && lastScanned.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(16.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF16A34A)
                            ) {
                                Text(
                                    text = "✓ Scanned: $lastScanned",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        } else if (lastScanned.isNotBlank() && continuousMode) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = "Last: $lastScanned",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = cameraError ?: "Camera permission is required for live barcode scanning.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(12.dp))
                            if (!hasCameraPermission) {
                                Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                                    Text("Allow Camera")
                                }
                            }
                        }
                    }
                }

                // Manual barcode entry fallback (EAN-13 / EAN-8 / UPC / Code 128)
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${strings.manualBarcodeEntry} (EAN-13, EAN-8, UPC, Code 128)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = manualBarcode,
                            onValueChange = { manualBarcode = it },
                            singleLine = true,
                            placeholder = { Text("4792024001012") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                val code = manualBarcode.trim()
                                if (code.isNotEmpty()) {
                                    triggerScanFeedback()
                                    onBarcodeDetected(code)
                                    manualBarcode = ""
                                    if (!continuousMode) onDismiss()
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_barcode_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val code = manualBarcode.trim()
                                if (code.isNotEmpty()) {
                                    triggerScanFeedback()
                                    onBarcodeDetected(code)
                                    manualBarcode = ""
                                    if (!continuousMode) onDismiss()
                                }
                            },
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("manual_barcode_submit")
                        ) {
                            Text(strings.add)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.close)
                    }
                }
            }
        }
    }
}
