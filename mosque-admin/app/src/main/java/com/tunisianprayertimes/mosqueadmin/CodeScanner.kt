package com.tunisianprayertimes.mosqueadmin

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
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
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

@Composable
internal fun CodeScanner(modifier: Modifier, onRead: (String) -> Unit, onFailure: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val read = rememberUpdatedState(onRead)
    val failure = rememberUpdatedState(onFailure)
    val viewer = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    AndroidView(factory = { viewer }, modifier = modifier)
    DisposableEffect(viewer, lifecycle) {
        val executor = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider(viewer.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
                ResolutionStrategy(Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
            ).build()).build()
        var bound: ProcessCameraProvider? = null
        var active = true
        future.addListener({
            if (active) {
                runCatching {
                    val provider = future.get()
                    val camera = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA
                        else CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.bindToLifecycle(lifecycle, camera, preview, analysis)
                    bound = provider
                }.onFailure { failure.value() }
            }
        }, main)
        val decoder = QRCodeReader()
        var lastText = ""
        var lastAt = 0L
        analysis.setAnalyzer(executor) { image ->
            try {
                val code = decode(image, decoder)
                val now = android.os.SystemClock.elapsedRealtime()
                if (code != null && (lastText != code || now - lastAt > 2_000)) {
                    lastAt = now
                    lastText = code
                    main.execute { if (active) read.value(code) }
                }
            } finally {
                image.close()
            }
        }
        onDispose {
            active = false
            analysis.clearAnalyzer()
            bound?.unbind(preview, analysis)
            executor.shutdown()
        }
    }
}

private fun decode(image: ImageProxy, decoder: QRCodeReader): String? {
    val y = image.planes.firstOrNull() ?: return null
    if (y.pixelStride != 1) return null
    val width = image.width
    val height = image.height
    val gray = ByteArray(width * height)
    val plane = y.buffer.duplicate()
    if (plane.remaining() < (height - 1) * y.rowStride + width) return null
    val start = plane.position()
    repeat(height) { row ->
        plane.position(start + row * y.rowStride)
        plane.get(gray, row * width, width)
    }
    val source = PlanarYUVLuminanceSource(gray, width, height, 0, 0, width, height, false)
    return runCatching { decoder.decode(BinaryBitmap(HybridBinarizer(source))).text }.getOrNull()
}
