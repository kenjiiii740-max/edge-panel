package com.riin.edge

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import kotlin.concurrent.thread

val handleColors = listOf(0xFFF5F5F7, 0xFF5AC8FA, 0xFF30D158, 0xFFFF9F0A)

data class Style(
    val left: Boolean = false, val y: Float = 0f, val width: Float = 5f, val height: Float = 80f,
    val alpha: Float = 0.8f, val color: Int = 0, val vibrate: Boolean = true, val locked: Boolean = false
)

fun Context.loadStyle() = Style(
    prefs.getBoolean("left", false), prefs.getFloat("y", 0f),
    prefs.getFloat("width", 5f), prefs.getFloat("height", 80f),
    prefs.getFloat("alpha", 0.8f), prefs.getInt("color", 0),
    prefs.getBoolean("vibrate", true), prefs.getBoolean("locked", false)
)

fun Context.saveStyle(s: Style) = prefs.edit()
    .putBoolean("left", s.left).putFloat("y", s.y)
    .putFloat("width", s.width).putFloat("height", s.height)
    .putFloat("alpha", s.alpha).putInt("color", s.color)
    .putBoolean("vibrate", s.vibrate).putBoolean("locked", s.locked)
    .apply()

private var torchOn = false

fun Context.toggleTorch() {
    val cameras = getSystemService(CameraManager::class.java)
    runCatching {
        val id = cameras.cameraIdList.first {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        cameras.setTorchMode(id, !torchOn)
        torchOn = !torchOn
    }
}

fun Context.volume(direction: Int) = getSystemService(AudioManager::class.java)
    .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)

private fun Context.toast(message: String) = Handler(Looper.getMainLooper()).post {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun Context.brightness(step: Int) {
    val now = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    val next = (now + step).coerceIn(10, 255)
    thread {
        val done = shizukuGranted() &&
            shell("settings", "put", "system", "screen_brightness_mode", "0") &&
            shell("settings", "put", "system", "screen_brightness", "$next")
        if (!done) toast("Kecerahan butuh Shizuku")
    }
}

fun Context.screenshot() {
    thread {
        // Tunggu panel tertutup supaya tidak ikut terpotret
        Thread.sleep(500)
        val path = "/sdcard/Pictures/Screenshots/edge_${System.currentTimeMillis()}.png"
        val done = shizukuGranted() && shell("mkdir", "-p", "/sdcard/Pictures/Screenshots") &&
            shell("screencap", "-p", path)
        toast(if (done) "Screenshot tersimpan" else "Screenshot butuh Shizuku")
    }
}
