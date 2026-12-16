package com.example.coincoinlecture.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun IsbnScannerScreen(
    onIsbnDetected: (String) -> Unit,
    onClose: () -> Unit
) {
    var status by remember {
        mutableStateOf("Initialisation du scanner...")
    }
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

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

    BackHandler {
        onClose()
    }

    var showManualEntry by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Scanner un livre",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            TextButton(
                onClick = { showManualEntry = !showManualEntry },
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    if (showManualEntry) "Masquer la saisie manuelle"
                    else "Saisir l'ISBN manuellement"
                )
            }

            if (showManualEntry) {
                ManualIsbnEntry(
                    onIsbnDetected = onIsbnDetected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(1f)
                )
            }

            if (hasCameraPermission) {
                CameraPreview(
                    onIsbnDetected = onIsbnDetected,
                    onStatusChanged = { status = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                )

                if (!showManualEntry) {
                    Text(
                        text = "Place le code-barres au centre de la caméra.",
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(12.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "L'accès à la caméra est nécessaire pour scanner un livre.",
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    ) {
                        Text("Autoriser la caméra")
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    onIsbnDetected: (String) -> Unit,
    onStatusChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnStatusChanged by rememberUpdatedState(onStatusChanged)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnIsbnDetected by rememberUpdatedState(onIsbnDetected)

    val scannerOptions = remember {
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13)
            .build()
    }

    val scanner = remember {
        BarcodeScanning.getClient(scannerOptions)
    }

    val analysisExecutor = remember {
        Executors.newSingleThreadExecutor()
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var cameraError by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null
        val disposed = AtomicBoolean(false)

        cameraProviderFuture.addListener({
            if (!disposed.get()) {
                try {
                    cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder()
                        .build()
                        .also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(
                            ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                        )
                        .build()

                    imageAnalysis.setAnalyzer(
                        analysisExecutor,
                        IsbnAnalyzer(
                            scanner,
                            onIsbnDetected = { isbn ->
                                currentOnIsbnDetected(isbn)
                            },
                            onStatusChanged = { status ->
                                currentOnStatusChanged(status)
                            }
                        )
                    )

                    cameraProvider?.unbindAll()

                    cameraProvider?.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Log.e("IsbnScanner", "Erreur caméra", e)
                    cameraError = e.localizedMessage
                        ?: "Impossible de démarrer la caméra."
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed.set(true)
            cameraProvider?.unbindAll()
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        cameraError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            )
        }
    }
}

private class IsbnAnalyzer(
    private val scanner: BarcodeScanner,
    private val onIsbnDetected: (String) -> Unit,
    private val onStatusChanged: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val alreadyDetected = AtomicBoolean(false)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (alreadyDetected.get()) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.getImage()
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        try {
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    if (barcodes.isEmpty()) {
                        onStatusChanged("Aucun code-barres détecté")
                    }

                    for (barcode in barcodes) {
                        val value = barcode.rawValue ?: continue
                        Log.d("IsbnScanner", "Code détecté : $value")
                        onStatusChanged("Code détecté : $value")

                        val isIsbn =
                            barcode.format == Barcode.FORMAT_EAN_13 &&
                                    value.length == 13 &&
                                    (value.startsWith("978") || value.startsWith("979"))

                        if (isIsbn && alreadyDetected.compareAndSet(false, true)) {
                            onStatusChanged("ISBN trouvé : $value")
                            onIsbnDetected(value)
                            break
                        }
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("IsbnScanner", "Erreur ML Kit", e)
                    onStatusChanged("Erreur ML Kit : ${e.message}")
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } catch (e: Exception) {
            Log.e("IsbnScanner", "Erreur pendant l'analyse", e)
            imageProxy.close()
        }
    }
}

@Composable
private fun ManualIsbnEntry(
    onIsbnDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isbn by rememberSaveable { mutableStateOf("") }

    val cleanIsbn = isbn
        .filter { it.isDigit() || it == 'X' || it == 'x' }
        .uppercase()

    val validIsbn = cleanIsbn.length == 10 || cleanIsbn.length == 13

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Ou saisir un ISBN manuellement",
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = isbn,
            onValueChange = { isbn = it },
            label = { Text("ISBN") },
            placeholder = { Text("Ex : 9782841727919") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii
            )
        )

        Button(
            onClick = {
                onIsbnDetected(cleanIsbn)
            },
            enabled = validIsbn,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Rechercher ce livre")
        }
    }
}