package app.talkdak.dialer.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import app.talkdak.dialer.core.Provisioning
import app.talkdak.dialer.core.ProvisioningParser
import app.talkdak.dialer.settings.L
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** QR provisioning scan: CameraX preview + ZXing core decode (no ML Kit,
 *  F-Droid-clean, floor-proof). Camera permission asked only here, in
 *  context. Only talkdak://add codes are accepted, and codes never carry
 *  a password (ProvisioningParser ignores any password parameter). */
@Composable
fun QrScanScreen(lang: String, onBack: () -> Unit, onScanned: (Provisioning) -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok; denied = !ok
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("← " + L.t(lang, "পেছনে", "Back")) }
            Text(L.t(lang, "QR স্ক্যান করুন", "Scan setup QR"),
                fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink50)
        }
        Text(L.t(lang,
            "প্রোভাইডারের সেটআপ QR-এর দিকে ক্যামেরা ধরুন। কোডে পাসওয়ার্ড থাকে না।",
            "Point the camera at your provider setup QR. Codes never carry your password."),
            color = Ink400)
        Spacer(Modifier.height(14.dp))
        when {
            granted -> QrCameraView(
                onCode = { raw ->
                    val prov = ProvisioningParser.parse(raw)
                    if (prov != null) onScanned(prov)
                    else notice = L.t(lang,
                        "এটি TalkDak সেটআপ QR নয়, আবার চেষ্টা করুন।",
                        "That is not a TalkDak setup QR, try again.")
                })
            denied -> Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) {
                Text(L.t(lang,
                    "ক্যামেরার অনুমতি ছাড়া স্ক্যান হবে না। কোড বসিয়েও সেটআপ করা যায়।",
                    "Scanning needs camera permission. You can also paste the code instead."),
                    color = Amber400, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.height(52.dp)) {
                    Text(L.t(lang, "ক্যামেরার অনুমতি দিন", "Allow camera"))
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(L.t(lang, "কোড বসান", "Paste code instead"))
                }
            }
            else -> Text(L.t(lang, "ক্যামেরা চালু হচ্ছে…", "Starting camera…"), color = Ink400)
        }
        if (notice.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(notice, color = Amber400)
        }
    }
}

@Composable
private fun QrCameraView(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    val done = remember { AtomicBoolean(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }
    AndroidView(
        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                runCatching {
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    val reader = MultiFormatReader().apply {
                        setHints(mapOf(
                            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                            DecodeHintType.TRY_HARDER to true,
                        ))
                    }
                    analysis.setAnalyzer(executor) { proxy ->
                        try {
                            if (!done.get()) decodeQr(proxy, reader)?.let { raw ->
                                if (ProvisioningParser.parse(raw) != null) {
                                    if (done.compareAndSet(false, true)) {
                                        ContextCompat.getMainExecutor(ctx)
                                            .execute { onCode(raw) }
                                    }
                                } else {
                                    ContextCompat.getMainExecutor(ctx)
                                        .execute { onCode(raw) }
                                }
                            }
                        } finally { proxy.close() }
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

/** Decode from the Y (luma) plane, honouring row stride. */
private fun decodeQr(proxy: ImageProxy, reader: MultiFormatReader): String? {
    val plane = proxy.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val width = proxy.width; val height = proxy.height
    val rowStride = plane.rowStride
    val data = ByteArray(width * height)
    if (rowStride == width) {
        buffer.get(data, 0, minOf(data.size, buffer.remaining()))
    } else {
        val row = ByteArray(rowStride)
        for (y in 0 until height) {
            if (buffer.remaining() < rowStride) break
            buffer.get(row, 0, rowStride)
            System.arraycopy(row, 0, data, y * width, width)
        }
    }
    val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
    return runCatching {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
    }.getOrNull().also { reader.reset() }
}
