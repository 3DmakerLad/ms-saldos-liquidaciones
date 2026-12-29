package com.mssaldos.liquidaciones.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.mssaldos.liquidaciones.ui.theme.MsError

/**
 * Panel de escaneo con la cámara trasera.
 *
 * - Pide el permiso de cámara si hace falta (solo la primera vez).
 * - Usa CameraX + ML Kit Barcode Scanning (modelo incluido en el APK: funciona sin internet).
 * - Lee Code128, Code39, Code93, Codabar, EAN-13/8, UPC-A/E, ITF, QR, DataMatrix, PDF417 y Aztec.
 * - Ignora lecturas repetidas del mismo código durante ~2 segundos para no duplicar acciones.
 * - Libera la cámara y el escáner al salir de la pantalla.
 */
@Composable
fun ScannerPanel(
    onBarcode: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    helperText: String = "Apunta la cámara al código de barras"
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
    ) {
        if (hasPermission) {
            BarcodeCamera(
                onBarcode = onBarcode,
                enabled = enabled,
                modifier = Modifier.fillMaxSize()
            )
            ScannerOverlay(
                helperText = if (enabled) helperText else "Procesando…",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NoPhotography,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Se necesita permiso de cámara para escanear códigos. También puedes escribir el código o usar un lector Bluetooth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                MsSecondaryButton(
                    text = "Permitir cámara",
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                )
            }
        }
    }
}

@Composable
private fun ScannerOverlay(helperText: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.72f)
                .height(92.dp)
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
        )
        Text(
            text = helperText,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFF5EFE0),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun BarcodeCamera(
    onBarcode: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val enabledState = rememberUpdatedState(enabled)
    val onBarcodeState = rememberUpdatedState(onBarcode)
    val debouncer = remember { ScanDebouncer() }
    val resources = remember { CameraResources() }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { resources.release() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                if (resources.disposed) return@addListener
                try {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    val scanner = BarcodeScanning.getClient(
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(
                                Barcode.FORMAT_CODE_128,
                                Barcode.FORMAT_CODE_39,
                                Barcode.FORMAT_CODE_93,
                                Barcode.FORMAT_CODABAR,
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8,
                                Barcode.FORMAT_ITF,
                                Barcode.FORMAT_UPC_A,
                                Barcode.FORMAT_UPC_E,
                                Barcode.FORMAT_QR_CODE,
                                Barcode.FORMAT_DATA_MATRIX,
                                Barcode.FORMAT_PDF417,
                                Barcode.FORMAT_AZTEC
                            )
                            .build()
                    )
                    if (resources.disposed) {
                        scanner.close()
                        return@addListener
                    }
                    analysis.setAnalyzer(
                        ContextCompat.getMainExecutor(ctx),
                        BarcodeAnalyzer(scanner) { raw ->
                            if (enabledState.value) {
                                val code = debouncer.accept(raw)
                                if (code != null) onBarcodeState.value(code)
                            }
                        }
                    )
                    resources.provider?.let { previous ->
                        if (previous !== provider) resources.release()
                    }
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                    resources.provider = provider
                    resources.useCases = listOf(preview, analysis)
                    resources.scanner = scanner
                    errorMessage = null
                } catch (e: Exception) {
                    errorMessage = "No se pudo iniciar la cámara. Usa el campo de código o un lector Bluetooth."
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )

    val currentError = errorMessage
    if (currentError != null) {
        Box(
            modifier = modifier.background(Color.Black.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = currentError,
                style = MaterialTheme.typography.bodyMedium,
                color = MsError,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/** Recursos de cámara que se liberan al salir de la pantalla (evita que la cámara quede encendida). */
private class CameraResources {
    var disposed: Boolean = false
    var provider: ProcessCameraProvider? = null
    var useCases: List<UseCase> = emptyList()
    var scanner: BarcodeScanner? = null

    fun release() {
        disposed = true
        val currentProvider = provider
        val currentUseCases = useCases
        if (currentProvider != null && currentUseCases.isNotEmpty()) {
            runCatching { currentProvider.unbind(*currentUseCases.toTypedArray()) }
        }
        runCatching { scanner?.close() }
        provider = null
        useCases = emptyList()
        scanner = null
    }
}

/** Ignora el mismo código si llega otra vez dentro de la ventana de 2.2 segundos. */
private class ScanDebouncer {
    private var lastCode: String? = null
    private var lastAt: Long = 0L

    fun accept(code: String): String? {
        val now = SystemClock.elapsedRealtime()
        if (code == lastCode && now - lastAt < REPEAT_WINDOW_MS) return null
        lastCode = code
        lastAt = now
        return code
    }

    companion object {
        private const val REPEAT_WINDOW_MS = 2200L
    }
}

@ExperimentalGetImage
private class BarcodeAnalyzer(
    private val scanner: BarcodeScanner,
    private val onCode: (String) -> Unit
) : ImageAnalysis.Analyzer {

    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
                if (!raw.isNullOrBlank()) onCode(raw)
            }
            .addOnCompleteListener { imageProxy.close() }
    }
}
