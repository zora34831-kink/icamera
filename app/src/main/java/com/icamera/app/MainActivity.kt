package com.icamera.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val MANIFEST_URL =
    "https://raw.githubusercontent.com/zora34831-kink/icamera/main/version.json"

private data class UpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val changelog: List<String>,
    val apkUrl: String,
    val apkSize: String,
    val forceUpdate: Boolean
)

private suspend fun fetchUpdate(currentCode: Long): UpdateInfo? =
    withContext(Dispatchers.IO) {
        val connection = (URL(MANIFEST_URL).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Cache-Control", "no-cache")

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                error("Server mengembalikan kode ${connection.responseCode}")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val name = json.getString("versionName")
            val code = json.getLong("versionCode")
            val apk = json.getString("apkUrl")

            require(name.isNotBlank()) { "Nama versi kosong" }
            require(code > 0) { "Kode versi tidak valid" }
            require(apk.startsWith("https://")) { "Tautan APK harus HTTPS" }

            val notesJson = json.optJSONArray("changelog")
            val notes = buildList {
                if (notesJson != null) {
                    for (i in 0 until notesJson.length()) add(notesJson.getString(i))
                }
            }

            if (code <= currentCode) return@withContext null

            UpdateInfo(
                versionName = name,
                versionCode = code,
                changelog = notes,
                apkUrl = apk,
                apkSize = json.optString("apkSize", "Tidak diketahui"),
                forceUpdate = json.optBoolean("forceUpdate", false)
            )
        } finally {
            connection.disconnect()
        }
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val installedCode = if (android.os.Build.VERSION.SDK_INT >= 28) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        val installedName = packageInfo.versionName ?: "1.0.0"

        setContent {
            UpdatePage(
                installedName = installedName,
                installedCode = installedCode,
                onDownload = { url ->
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        }
    }
}

@Composable
private fun UpdatePage(
    installedName: String,
    installedCode: Long,
    onDownload: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val background = Color(0xFF08090B)
    val panel = Color(0xFF191B1F)
    val secondary = Color(0xFF9B9DA3)

    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                "Tentang ICAMERA",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Dikembangkan oleh Zora Dev",
                color = secondary,
                fontSize = 14.sp
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = panel),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Versi terpasang", color = secondary, fontSize = 13.sp)
                    Text(installedName, color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.Bold)
                    Text("Kode versi: $installedCode", color = secondary, fontSize = 12.sp)
                    HorizontalDivider(color = Color.DarkGray)
                    Text("ICAMERA", color = Color.White, fontWeight = FontWeight.Medium)
                    Text("Abadikan setiap momen.", color = secondary, fontSize = 13.sp)
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        checking = true
                        checked = false
                        update = null
                        error = null
                        try {
                            update = fetchUpdate(installedCode)
                            checked = update == null
                        } catch (e: Exception) {
                            error = e.message ?: "Tidak dapat memeriksa pembaruan."
                        } finally {
                            checking = false
                        }
                    }
                },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black
                    )
                } else {
                    Text("Periksa Pembaruan", fontWeight = FontWeight.SemiBold)
                }
            }

            if (checked) {
                StatusCard(panel, "ICAMERA sudah menggunakan versi terbaru.", secondary)
            }

            update?.let { info ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pembaruan tersedia", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("Versi ${info.versionName}", color = Color.White, fontSize = 27.sp)
                        Text("Ukuran: ${info.apkSize}", color = secondary, fontSize = 13.sp)
                        HorizontalDivider(color = Color.DarkGray)
                        Text("Catatan pembaruan", color = Color.White, fontWeight = FontWeight.Medium)
                        if (info.changelog.isEmpty()) {
                            Text("Tidak ada catatan pembaruan.", color = secondary, fontSize = 13.sp)
                        } else {
                            info.changelog.forEach {
                                Text("• $it", color = secondary, fontSize = 14.sp)
                            }
                        }
                        if (info.forceUpdate) {
                            Text("Pembaruan ini diwajibkan oleh pengembang.", color = Color(0xFFFFC36B), fontSize = 13.sp)
                        }
                        Button(
                            onClick = { onDownload(info.apkUrl) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Unduh APK")
                        }
                    }
                }
            }

            error?.let {
                Text("Gagal memeriksa: $it", color = Color(0xFFFF8585), fontSize = 13.sp)
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "ICAMERA © 2026 · ZORA DEV",
                color = secondary,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun StatusCard(panel: Color, message: String, secondary: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = panel),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Pemeriksaan selesai", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(message, color = secondary, fontSize = 13.sp)
        }
    }
}
