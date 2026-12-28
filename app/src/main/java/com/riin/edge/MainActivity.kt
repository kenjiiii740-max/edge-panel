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
        var style by remember { mutableStateOf(loadStyle()) }
        fun commit() {
            saveStyle(style)
            if (active) startForegroundService(Intent(this@MainActivity, EdgeService::class.java))
        }
        fun reorder(list: List<String>) {
            chosen = list
            prefs.edit().putString("order", list.joinToString("\n")).apply()
        }
        val apps by produceState(emptyList<AppEntry>()) {
            value = withContext(Dispatchers.IO) { loadApps() }
        }
        // Status izin bisa berubah dari luar aplikasi, jadi dicek berkala
        LaunchedEffect(Unit) {
            var seen = style.y
            while (true) {
                // Posisi bisa berubah karena pegangan digeser
                val stored = loadStyle().y
                if (stored != seen) style = style.copy(y = stored)
                seen = stored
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
                        prefs.edit().putBoolean("enabled", it).apply()
                    })
                }
            }
            item { AssistSettings() }
            item { Text("Pegangan", color = Color(0xFF8E8E93)) }
            item {
                Toggle("Di sisi kiri", style.left) { style = style.copy(left = it); commit() }
                Toggle("Getaran", style.vibrate) { style = style.copy(vibrate = it); commit() }
                Toggle("Kunci posisi", style.locked) { style = style.copy(locked = it); commit() }
                Range("Posisi", style.y, -300f..300f, ::commit) { style = style.copy(y = it) }
                Range("Ketebalan", style.width, 3f..20f, ::commit) { style = style.copy(width = it) }
                Range("Panjang", style.height, 40f..160f, ::commit) { style = style.copy(height = it) }
                Range("Kejelasan", style.alpha, 0.1f..1f, ::commit) { style = style.copy(alpha = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    handleColors.forEachIndexed { index, value ->
                        RadioButton(
                            selected = style.color == index,
                            onClick = { style = style.copy(color = index); commit() },
                            colors = RadioButtonDefaults.colors(Color(value), Color(value))
                        )
                    }
                }
            }
            item { Text("Aplikasi di panel", color = Color(0xFF8E8E93)) }
            val byId = apps.associateBy { it.id }
            val sorted = chosen.mapNotNull(byId::get) + apps.filter { it.id !in chosen }
            items(sorted, key = { it.id }) { app ->
                val index = chosen.indexOf(app.id)
                fun swap(other: Int) = reorder(
                    chosen.toMutableList().also { java.util.Collections.swap(it, index, other) }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(app.icon, null, Modifier.size(40.dp))
                    Text(app.label, Modifier.weight(1f).padding(horizontal = 12.dp), color = Color(0xFFF5F5F7))
                    if (index >= 0) {
                        TextButton(enabled = index > 0, onClick = { swap(index - 1) }) { Text("↑") }
                        TextButton(enabled = index < chosen.lastIndex, onClick = { swap(index + 1) }) { Text("↓") }
                    }
                    Checkbox(checked = index >= 0, onCheckedChange = { on ->
                        reorder(if (on) chosen + app.id else chosen - app.id)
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

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color(0xFFF5F5F7))
        Switch(checked = value, onCheckedChange = onChange)
    }

@Composable
private fun Range(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    done: () -> Unit, onChange: (Float) -> Unit
) {
    Text(label, color = Color(0xFFF5F5F7))
    Slider(value = value, onValueChange = onChange, valueRange = range, onValueChangeFinished = done)
}
