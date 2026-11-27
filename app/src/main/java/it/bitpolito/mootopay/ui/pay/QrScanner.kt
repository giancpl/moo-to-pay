package it.bitpolito.mootopay.ui.pay

import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Decode a new QR value once while it remains in view, keeping frame analysis off the main thread. */
@OptIn(ExperimentalGetImage::class)
@Composable
fun QrScanner(
    onQr: (String) -> Unit,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnQr = rememberUpdatedState(onQr)
    val isPaused = rememberUpdatedState(paused)
    val viewfinder = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, viewfinder) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
        val preview = Preview.Builder().build().apply {
            setSurfaceProvider(viewfinder.surfaceProvider)
        }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        val active = AtomicBoolean(true)
        var cameraProvider: ProcessCameraProvider? = null
        var lastValue: String? = null

        analysis.setAnalyzer(analysisExecutor) { frame ->
            val image = frame.image
            if (!active.get() || isPaused.value || image == null) {
                if (isPaused.value) lastValue = null
                frame.close()
                return@setAnalyzer
            }
            try {
                scanner.process(InputImage.fromMediaImage(image, frame.imageInfo.rotationDegrees))
                    .addOnSuccessListener(analysisExecutor) { barcodes ->
                        if (active.get() && !isPaused.value) {
                            val value = barcodes.firstNotNullOfOrNull { it.rawValue }
                            val changed = value != lastValue
                            lastValue = value
                            if (value != null && changed) {
                                mainExecutor.execute {
                                    if (active.get() && !isPaused.value) currentOnQr.value(value)
                                }
                            }
                        }
                    }
                    .addOnCompleteListener(analysisExecutor) { frame.close() }
            } catch (_: Exception) {
                frame.close()
            }
        }

        future.addListener({
            if (active.get()) {
                runCatching {
                    val provider = future.get()
                    provider.unbind(preview, analysis)
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    cameraProvider = provider
                }
            }
        }, mainExecutor)

        onDispose {
            active.set(false)
            analysis.clearAnalyzer()
            cameraProvider?.unbind(preview, analysis)
            analysisExecutor.execute {
                runCatching { scanner.close() }
            }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(factory = { viewfinder }, modifier = modifier)
}
