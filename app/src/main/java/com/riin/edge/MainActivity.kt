package com.riin.edge

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(darkColorScheme(primary = Color(0xFFF5F5F7))) { Screen() } }
    }

    @Composable
    private fun Screen() {
        var overlay by remember { mutableStateOf(false) }
        var shizuku by remember { mutableStateOf("") }
        var active by remember { mutableStateOf(EdgeService.running) }
        var chosen by remember { mutableStateOf(favorites) }
        val apps by produceState(emptyList<AppEntry>()) {
            value = withContext(Dispatchers.IO) { loadApps() }
        }
        // Status izin bisa berubah dari luar aplikasi, jadi dicek berkala
        LaunchedEffect(Unit) {
            while (true) {
                overlay = Settings.canDrawOverlays(this@MainActivity)
                shizuku = when {
                    !shizukuRunning() -> "Belum berjalan"
                    !shizukuGranted() -> "Belum diizinkan"
                    else -> "Siap"
                }
                delay(1000)
            }
        }

        LazyColumn(
            Modifier.fillMaxSize().background(Color(0xFF101010)).safeDrawingPadding(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Setting("Tampil di atas aplikasi lain", if (overlay) "Diizinkan" else "Belum diizinkan") {
                    TextButton(onClick = {
                        startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                        )
                    }) { Text("Atur") }
                }
            }
            item {
                Setting("Shizuku", shizuku) {
                    TextButton(
                        enabled = shizuku == "Belum diizinkan",
                        onClick = { Shizuku.requestPermission(1) }
                    ) { Text("Izinkan") }
                }
            }
            item {
                Setting("Mode jendela", "Cukup sekali, lalu restart HP") {
                    TextButton(enabled = shizuku == "Siap", onClick = ::enableFreeform) { Text("Aktifkan") }
                }
            }
            item {
                Setting("Panel tepi", if (active) "Aktif" else "Mati") {
                    Switch(checked = active, enabled = overlay, onCheckedChange = {
                        val service = Intent(this@MainActivity, EdgeService::class.java)
                        if (it) startForegroundService(service) else stopService(service)
                        active = it
                    })
                }
            }
            item { Text("Aplikasi di panel", color = Color(0xFF8E8E93)) }
            items(apps, key = { it.id }) { app ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(app.icon, null, Modifier.size(40.dp))
                    Text(app.label, Modifier.weight(1f).padding(horizontal = 12.dp), color = Color(0xFFF5F5F7))
                    Checkbox(checked = app.id in chosen, onCheckedChange = { on ->
                        chosen = if (on) chosen + app.id else chosen - app.id
                        prefs.edit().putStringSet("apps", chosen).apply()
                    })
                }
            }
        }
    }

    private fun enableFreeform() {
        thread {
            val done = listOf("enable_freeform_support", "force_resizable_activities")
                .map { shell("settings", "put", "global", it, "1") }
                .all { it }
            runOnUiThread {
                val message = if (done) "Berhasil, restart HP" else "Gagal, cek Shizuku"
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
private fun Setting(title: String, status: String, action: @Composable () -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = Color(0xFF181818),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF5F5F7))
            Text(status, color = Color(0xFF8E8E93), fontSize = 12.sp)
        }
        action()
    }
}
