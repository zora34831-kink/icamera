package com.icamera.app

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.video.AudioConfig
import androidx.camera.view.PreviewView
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.backdrop.shadow.InnerShadow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val MANIFEST_URL = "https://raw.githubusercontent.com/zora34831-kink/icamera/main/version.json"
private val black = Color(0xFF050505)
private val glass = Color(0xB8202020)

private data class UpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val changelog: List<String>,
    val apkUrl: String,
    val apkSize: String,
    val forceUpdate: Boolean
)

private suspend fun getUpdate(installedCode: Long): UpdateInfo? = withContext(Dispatchers.IO) {
    val connection = URL(MANIFEST_URL).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Cache-Control", "no-cache")
        if (connection.responseCode != 200) error("Server tidak dapat dihubungi (" + connection.responseCode + ")")
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val code = json.getLong("versionCode")
        val apk = json.getString("apkUrl")
        require(apk.startsWith("https://")) { "Tautan unduhan tidak aman" }
        if (code <= installedCode) return@withContext null
        val array = json.optJSONArray("changelog")
        val notes = buildList {
            if (array != null) for (i in 0 until array.length()) add(array.getString(i))
        }
        UpdateInfo(
            json.getString("versionName"), code, notes, apk,
            json.optString("apkSize", "Tidak diketahui"),
            json.optBoolean("forceUpdate", false)
        )
    } finally {
        connection.disconnect()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = packageManager.getPackageInfo(packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else {
            @Suppress("DEPRECATION") p.versionCode.toLong()
        }
        setContent { ICameraApp(code, p.versionName ?: "1.0.0") }
    }
}

@Composable
private fun ICameraApp(installedCode: Long, installedName: String) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraController = remember { LifecycleCameraController(context) }
    val cameraBackdrop = rememberLayerBackdrop()
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var audioPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var videoMode by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var frontCamera by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var lastMedia by remember { mutableStateOf<Uri?>(null) }
    var showUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        audioPermission = result[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(hasPermission, frontCamera) {
        if (hasPermission) {
            cameraController.cameraSelector = if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            cameraController.imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            cameraController.enableTorch(flashOn && !frontCamera)
            cameraController.bindToLifecycle(lifecycleOwner)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        if (showUpdate) {
            UpdatePage(
                installedCode, installedName, updateInfo, updateMessage, checking,
                onBack = { showUpdate = false },
                onCheck = {
                    scope.launch {
                        checking = true
                        updateMessage = null
                        updateInfo = null
                        try {
                            updateInfo = getUpdate(installedCode)
                            if (updateInfo == null) updateMessage = "ICAMERA sudah menggunakan versi terbaru."
                        } catch (e: Exception) {
                            updateMessage = e.message ?: "Pemeriksaan gagal."
                        } finally { checking = false }
                    }
                },
                onDownload = { url ->
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        } else if (!hasPermission) {
            Column(
                Modifier.fillMaxSize().background(black).padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ICAMERA", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text("Izinkan akses kamera untuk mulai mengambil foto dan video.", color = Color.LightGray)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }) {
                    Text("Izinkan kamera")
                }
            }
        } else {
            Box(Modifier.fillMaxSize().background(black)) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also {
                            it.scaleType = PreviewView.ScaleType.FILL_CENTER
                            it.controller = cameraController
                        }
                    },
                    modifier = Modifier.fillMaxSize().layerBackdrop(cameraBackdrop)
                )

                Column(
                    Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassButton("TENTANG", cameraBackdrop) { showUpdate = true }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ICAMERA", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("ABADIKAN MOMEN", color = Color.White.copy(alpha = 0.68f), fontSize = 8.sp, letterSpacing = 2.sp)
                        }
                        GlassButton(if (flashOn) "⚡ NYALA" else "⚡", cameraBackdrop) {
                            flashOn = !flashOn
                            cameraController.enableTorch(flashOn && !frontCamera)
                        }
                    }

                    Column(
                        Modifier.fillMaxWidth()
                            .drawBackdrop(
                                backdrop = cameraBackdrop,
                                shape = { RoundedCornerShape(32.dp) },
                                effects = { blur(24.dp.toPx()); lens(10.dp.toPx(), 20.dp.toPx()) },
                                highlight = { Highlight.Default },
                                shadow = { Shadow.Default },
                                innerShadow = { InnerShadow.Default },
                                onDrawSurface = { drawRect(Color.Black.copy(alpha = 0.34f)) }
                            )
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1f, 2f, 3f).forEach { factor ->
                                val selected = zoom == factor
                                Text(
                                    if (factor == 1f) "1×" else "${factor.toInt()}×",
                                    color = if (selected) Color(0xFF111111) else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier
                                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.10f), CircleShape)
                                        .clickable {
                                            zoom = factor
                                            cameraController.cameraControl?.setZoomRatio(factor)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                                if (factor != 3f) Spacer(Modifier.width(10.dp))
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier.width(64.dp).clickable {
                                    val uri = lastMedia
                                    val intent = if (uri != null) {
                                        android.content.Intent(android.content.Intent.ACTION_VIEW)
                                            .setDataAndType(uri, if (videoMode) "video/*" else "image/*")
                                            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    } else {
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                                    }
                                    context.startActivity(intent)
                                },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(48.dp).background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("▧", color = Color.White, fontSize = 25.sp)
                                }
                                Spacer(Modifier.height(5.dp))
                                Text("GALERI", color = Color.White.copy(alpha = 0.82f), fontSize = 9.sp, letterSpacing = 1.sp)
                            }

                            Box(
                                Modifier.size(82.dp)
                                    .background(Color.White.copy(alpha = 0.28f), CircleShape)
                                    .padding(5.dp)
                                    .background(if (isRecording) Color(0xFFFF453A) else Color.White, CircleShape)
                                    .clickable {
                                        if (videoMode) {
                                            if (isRecording) {
                                                recording?.stop()
                                                recording = null
                                                isRecording = false
                                            } else {
                                                val values = ContentValues().apply {
                                                    put(MediaStore.Video.Media.DISPLAY_NAME, "ICAMERA_" + System.currentTimeMillis() + ".mp4")
                                                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                                                }
                                                val output = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                                                    .setContentValues(values).build()
                                                try {
                                                    recording = cameraController.startRecording(
                                                        output,
                                                        if (audioPermission) AudioConfig.create(true) else AudioConfig.AUDIO_DISABLED,
                                                        ContextCompat.getMainExecutor(context),
                                                        Consumer<VideoRecordEvent> { event ->
                                                            if (event is VideoRecordEvent.Finalize) {
                                                                if (!event.hasError()) lastMedia = event.outputResults.outputUri
                                                                isRecording = false
                                                                recording = null
                                                            }
                                                        }
                                                    )
                                                    isRecording = true
                                                } catch (_: Exception) { isRecording = false }
                                            }
                                        } else {
                                            val values = ContentValues().apply {
                                                put(MediaStore.Images.Media.DISPLAY_NAME, "ICAMERA_" + System.currentTimeMillis() + ".jpg")
                                                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                            }
                                            val output = ImageCapture.OutputFileOptions.Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
                                            cameraController.takePicture(output, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(result: ImageCapture.OutputFileResults) { lastMedia = result.savedUri }
                                                override fun onError(exception: ImageCaptureException) { }
                                            })
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isRecording) Box(Modifier.size(27.dp).background(Color.White, RoundedCornerShape(7.dp)))
                                else Box(Modifier.size(64.dp).background(Color.White, CircleShape))
                            }

                            Column(
                                Modifier.width(64.dp).clickable {
                                    frontCamera = !frontCamera
                                    flashOn = false
                                    zoom = 1f
                                },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(48.dp).background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("↻", color = Color.White, fontSize = 27.sp)
                                }
                                Spacer(Modifier.height(5.dp))
                                Text("BALIK", color = Color.White.copy(alpha = 0.82f), fontSize = 9.sp, letterSpacing = 1.sp)
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(22.dp)).padding(4.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            listOf(false, true).forEach { video ->
                                val selected = videoMode == video
                                Box(
                                    Modifier.weight(1f)
                                        .background(if (selected) Color.White else Color.Transparent, RoundedCornerShape(18.dp))
                                        .clickable { if (!isRecording) videoMode = video }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (video) "VIDEO" else "FOTO",
                                        color = if (selected) Color.Black else Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassButton(label: String, backdrop: com.kyant.backdrop.Backdrop, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedCornerShape(24.dp) },
                effects = {
                    blur(18.dp.toPx())
                    lens(14.dp.toPx(), 24.dp.toPx())
                },
                highlight = { Highlight.Default },
                shadow = { Shadow.Default },
                innerShadow = { InnerShadow.Default },
                onDrawSurface = {
                    drawRect(Color.White.copy(alpha = 0.12f))
                    drawRect(Color.Black.copy(alpha = 0.06f))
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 11.dp)
    )
}

@Composable
private fun UpdatePage(
    installedCode: Long,
    installedName: String,
    info: UpdateInfo?,
    message: String?,
    checking: Boolean,
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onDownload: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().background(black).verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("‹  Tentang ICAMERA", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onBack))
        Text("Dikembangkan oleh Zora Dev", color = Color.LightGray)
        Card(colors = CardDefaults.cardColors(containerColor = glass)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Versi terpasang", color = Color.LightGray)
                Text(installedName, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("Kode versi: " + installedCode, color = Color.LightGray, fontSize = 12.sp)
                Text("ICAMERA · Abadikan setiap momen.", color = Color.White)
            }
        }
        Button(onClick = onCheck, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
            if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Periksa Pembaruan")
        }
        message?.let { Text(it, color = Color.White) }
        info?.let { data ->
            Card(colors = CardDefaults.cardColors(containerColor = glass)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pembaruan tersedia", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Versi " + data.versionName, color = Color.White, fontSize = 25.sp)
                    Text("Ukuran: " + data.apkSize, color = Color.LightGray)
                    Text("Catatan pembaruan", color = Color.White, fontWeight = FontWeight.SemiBold)
                    data.changelog.forEach { Text("• " + it, color = Color.LightGray) }
                    if (data.forceUpdate) Text("Pembaruan ini diwajibkan.", color = Color(0xFFFFC36B))
                    Button(onClick = { onDownload(data.apkUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Unduh APK") }
                }
            }
        }
        Text("ICAMERA © 2026 · ZORA DEV", color = Color.Gray, fontSize = 11.sp)
    }
}
