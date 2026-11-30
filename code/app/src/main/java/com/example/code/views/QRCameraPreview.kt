package com.example.code.views

import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

//See [18] in nat_citation.md
/**
 * Displays a live camera preview and continuously analyzes camera frames
 * to detect QR codes using CameraX and Google's ML Kit Barcode Scanning API.
 *
 * The camera is bound to the current lifecycle owner and uses the device's
 * default back camera. When a QR code is detected, its raw string value is
 * passed to the [onCode] callback.
 *
 * Camera resources, including the barcode scanner and analysis executor,
 * are released when this composable leaves the composition.
 *
 * @param modifier Modifier used to customize the appearance and layout
 * of the camera preview.
 * @param onCode Callback invoked on the main thread when a QR code containing
 * a readable raw value is detected. The decoded QR code value is passed
 * as a [String].
 */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
@OptIn(ExperimentalGetImage::class)
@Composable
fun QRCameraPreview(
    modifier: Modifier = Modifier,
    onCode: (String) -> Unit
) {
    // Get the current Android context and lifecycle owner.
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Executor used to run callbacks on the main thread.
    val mainExecutor = ContextCompat.getMainExecutor(context)

    // Keeps the callback up to date without recreating the camera analyzer.
    val latestOnCode by rememberUpdatedState(onCode)

    // Create a dedicated background thread for processing camera frames.
    val analysisExecutor = remember {
        Executors.newSingleThreadExecutor()
    }

    // Configure ML Kit to detect QR codes only.
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }

    // Stores the camera provider so it can be accessed during cleanup.
    val cameraProviderHolder = remember {
        arrayOfNulls<ProcessCameraProvider>(1)
    }

    // Release camera and scanning resources when this composable is removed.
    DisposableEffect(Unit) {
        onDispose {
            cameraProviderHolder[0]?.unbindAll()
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    // Embed the traditional Android camera preview inside the Compose UI.
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)

            // Obtain the CameraX provider responsible for managing camera use cases.
            val providerFuture = ProcessCameraProvider.getInstance(ctx)

            providerFuture.addListener({
                val provider = providerFuture.get()
                cameraProviderHolder[0] = provider

                // Create the camera preview and connect it to the PreviewView.
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                // Configure image analysis to process only the latest available frame.
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                // Analyze each camera frame on the background executor.
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image

                    // Skip the frame if the underlying camera image is unavailable.
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }

                    // Convert the camera frame into an ML Kit-compatible image,
                    // accounting for the camera's current rotation.
                    val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

                    // Process the image to detect QR codes.
                    scanner.process(input)
                        .addOnSuccessListener { codes ->

                            // Retrieve the first detected QR code with a readable value.
                            val raw = codes.firstNotNullOfOrNull {
                                it.rawValue
                            }

                            // Invoke the callback on the main thread if a QR code was found.
                            if (raw != null) {
                                mainExecutor.execute {
                                    latestOnCode(raw)
                                }
                            }
                        }
                        .addOnCompleteListener {
                            // Release the camera frame after ML Kit finishes processing it.
                            imageProxy.close()
                        }
                }
                // Connect the preview and image analysis use cases to the camera lifecycle.
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (e: Exception) {
                    // Camera binding failed. No additional handling is performed here.
                }
            }, mainExecutor)
            previewView
        }
    )
}