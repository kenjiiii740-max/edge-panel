package com.riin.edge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

data class AppEntry(val label: String, val component: ComponentName, val icon: ImageBitmap) {
    val id: String get() = component.flattenToString()
}

val Context.prefs get() = getSharedPreferences("edge", Context.MODE_PRIVATE)
// Urutan disimpan sebagai baris teks, data lama berupa set tetap terbaca
val Context.favorites: List<String>
    get() = prefs.getString("order", null)?.lines()?.filter { it.isNotBlank() }
        ?: prefs.getStringSet("apps", null).orEmpty().toList()

fun Context.loadApps(only: Set<String>? = null): List<AppEntry> {
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(query, 0).mapNotNull {
        val component = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
        if (only != null && component.flattenToString() !in only) return@mapNotNull null
        AppEntry(
            it.loadLabel(packageManager).toString(),
            component,
            it.loadIcon(packageManager).toBitmap(96, 96).asImageBitmap()
        )
    }.sortedBy { it.label.lowercase() }
}

fun shizukuRunning() = Shizuku.pingBinder()

fun shizukuGranted() =
    shizukuRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

fun shell(vararg command: String): Boolean = runCatching {
    // newProcess bersifat private di Shizuku API 13, sehingga dipanggil lewat reflection
    val method = Shizuku::class.java.getDeclaredMethod(
        "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
    ).apply { isAccessible = true }
    (method.invoke(null, arrayOf(*command), null, null) as Process).waitFor() == 0
}.getOrDefault(false)

fun Context.openFloating(component: ComponentName) {
    thread {
        // Windowing mode 5 = freeform (tampilan pop-up)
        val opened = shizukuGranted() &&
            shell("am", "start", "--windowingMode", "5", "-n", component.flattenToString())
        if (!opened) Handler(Looper.getMainLooper()).post {
            Toast.makeText(this, "Shizuku belum siap, dibuka layar penuh", Toast.LENGTH_SHORT).show()
            startActivity(Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
