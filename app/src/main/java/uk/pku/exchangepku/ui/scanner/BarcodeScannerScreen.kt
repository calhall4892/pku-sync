package uk.pku.exchangepku.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import uk.pku.exchangepku.domain.NutritionLabelOcrParser
import uk.pku.exchangepku.domain.OcrTextLine
import uk.pku.exchangepku.domain.ParsedNutritionLabel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class ScannerMode(val label: String) {
    BARCODE("Barcode"),
    OCR_LABEL("Nutrition Label OCR")
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerScreen(
    initialMode: ScannerMode = ScannerMode.BARCODE,
    isLookingUpBarcode: Boolean,
    statusMessage: String?,
    pendingUnfoundBarcode: String?,
    onBarcodeDetected: (String) -> Unit,
    onOcrLabelParsed: (ParsedNutritionLabel, String?) -> Unit,
    onManualEntryForBarcode: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var torchEnabled by remember { mutableStateOf(false) }
    var manualBarcodeText by remember { mutableStateOf("") }
    var ocrStatusNote by remember { mutableStateOf<String?>(null) }

    val ocrCaptureRequested = remember { AtomicBoolean(false) }
    val barcodeLock = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(isLookingUpBarcode) {
        if (!isLookingUpBarcode) {
            barcodeLock.set(false)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasCameraPermission) {
                CameraPreviewWithMlKit(
                    mode = mode,
                    torchEnabled = torchEnabled,
                    barcodeLock = barcodeLock,
                    ocrCaptureRequested = ocrCaptureRequested,
                    onBarcodeFound = { code ->
                        onBarcodeDetected(code)
                    },
                    onOcrCompleted = { parsed ->
                        if (parsed.hasAnyNutrient || parsed.containsAspartame || parsed.containsGelatine) {
                            ocrStatusNote = null
                            onOcrLabelParsed(parsed, pendingUnfoundBarcode)
                        } else {
                            ocrStatusNote = "Couldn't read numbers clearly — hold steady over the Per 100g column and try again."
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Camera Permission Needed",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Allow camera access to scan UK food barcodes and read nutrition labels, or enter a barcode manually below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant Camera Access")
                    }
                }
            }

            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = Color.White)
                }

                SingleChoiceSegmentedButtonRow {
                    ScannerMode.entries.forEachIndexed { idx, m ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, ScannerMode.entries.size),
                            selected = mode == m,
                            onClick = {
                                mode = m
                                ocrStatusNote = null
                            }
                        ) {
                            Text(m.label)
                        }
                    }
                }

                IconButton(onClick = { torchEnabled = !torchEnabled }) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Toggle torch",
                        tint = Color.White
                    )
                }
            }

            // Viewfinder Reticle
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.82f)
                        .height(if (mode == ScannerMode.BARCODE) 170.dp else 280.dp)
                        .border(
                            width = 2.dp,
                            color = Color(0xFF6EE7B7),
                            shape = RoundedCornerShape(16.dp)
                        )
                )
            }

            // Bottom Control Deck
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isLookingUpBarcode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Looking up barcode in offline DB & Open Food Facts UK...")
                        }
                    }

                    statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    ocrStatusNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (mode == ScannerMode.OCR_LABEL) {
                        Text(
                            text = "Tap the preview to focus on small print, frame the Per 100g table inside the green box, then tap Capture.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    ocrStatusNote = "Reading nutrition label..."
                                    ocrCaptureRequested.set(true)
                                },
                                modifier = Modifier.weight(1f),
                                enabled = hasCameraPermission
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Capture Label")
                            }
                            TextButton(onClick = { onManualEntryForBarcode(pendingUnfoundBarcode) }) {
                                Text("Enter Manually")
                            }
                        }
                    } else {
                        Text(
                            text = "Point at any UK EAN-13 / UPC barcode, or type digits below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualBarcodeText,
                                onValueChange = { manualBarcodeText = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("Type barcode (e.g. 5000328...)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (manualBarcodeText.length >= 6) {
                                        onBarcodeDetected(manualBarcodeText)
                                    }
                                },
                                enabled = manualBarcodeText.length >= 6 && !isLookingUpBarcode
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lookup")
                            }
                        }
                        if (pendingUnfoundBarcode != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { mode = ScannerMode.OCR_LABEL },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Scan Nutrition Label (OCR)")
                                }
                                TextButton(onClick = { onManualEntryForBarcode(pendingUnfoundBarcode) }) {
                                    Text("Manual Entry")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewWithMlKit(
    mode: ScannerMode,
    torchEnabled: Boolean,
    barcodeLock: AtomicBoolean,
    ocrCaptureRequested: AtomicBoolean,
    onBarcodeFound: (String) -> Unit,
    onOcrCompleted: (ParsedNutritionLabel) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val opts = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E
            )
            .build()
        BarcodeScanning.getClient(opts)
    }
    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val currentModeRef = remember { mutableStateOf(mode) }
    currentModeRef.value = mode

    LaunchedEffect(torchEnabled, boundCamera) {
        boundCamera?.cameraControl?.enableTorch(torchEnabled)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { barcodeScanner.close() }
            runCatching { textRecognizer.close() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            previewView.setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                    val action = FocusMeteringAction.Builder(point).build()
                    boundCamera?.cameraControl?.startFocusAndMetering(action)
                    view.performClick()
                }
                true
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(analysisExecutor) { imageProxy: ImageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

                    when (currentModeRef.value) {
                        ScannerMode.BARCODE -> {
                            if (barcodeLock.get()) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            barcodeScanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val code = barcodes.firstOrNull()?.rawValue?.trim()
                                    if (!code.isNullOrEmpty() && barcodeLock.compareAndSet(false, true)) {
                                        onBarcodeFound(code)
                                    }
                                }
                                .addOnCompleteListener { imageProxy.close() }
                        }

                        ScannerMode.OCR_LABEL -> {
                            if (!ocrCaptureRequested.compareAndSet(true, false)) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            textRecognizer.process(inputImage)
                                .addOnSuccessListener { visionText ->
                                    val ocrLines = visionText.textBlocks.flatMap { block ->
                                        block.lines.mapNotNull { line ->
                                            val box = line.boundingBox ?: return@mapNotNull null
                                            OcrTextLine(
                                                text = line.text,
                                                left = box.left.toFloat(),
                                                top = box.top.toFloat(),
                                                bottom = box.bottom.toFloat()
                                            )
                                        }
                                    }
                                    val parsed = NutritionLabelOcrParser.parseFromLines(
                                        lines = ocrLines,
                                        fallbackRawText = visionText.text
                                    )
                                    onOcrCompleted(parsed)
                                }
                                .addOnFailureListener {
                                    onOcrCompleted(ParsedNutritionLabel())
                                }
                                .addOnCompleteListener { imageProxy.close() }
                        }
                    }
                }

                runCatching {
                    cameraProvider.unbindAll()
                    boundCamera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
