package com.riin.edge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

class EdgeService : LifecycleService(), SavedStateRegistryOwner {
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = savedState.savedStateRegistry
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private var view: ComposeView? = null
    private var open by mutableStateOf(false)
    private var style by mutableStateOf(Style())

    override fun onCreate() {
        savedState.performRestore(null)
        super.onCreate()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        goForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        style = loadStyle()
        view?.let { windows.updateViewLayout(it, params()) } ?: attach()
        running = true
        return START_STICKY
    }

    private fun attach() {
        view = ComposeView(this).also {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
            it.setContent { EdgeContent(open, style, ::show, ::move) }
            // Tanpa exclusion, gesture "kembali" Android merebut geseran di tepi layar
            it.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (Build.VERSION.SDK_INT >= 29) {
                    v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
                }
            }
            windows.addView(it, params())
        }
    }

    private fun show(value: Boolean) {
        open = value
        view?.let { windows.updateViewLayout(it, params()) }
    }

    private fun move(deltaDp: Float) {
        style = style.copy(y = (style.y + deltaDp).coerceIn(-300f, 300f))
        saveStyle(style)
        view?.let { windows.updateViewLayout(it, params()) }
    }

    private fun params(): LayoutParams {
        val size = if (open) LayoutParams.MATCH_PARENT else LayoutParams.WRAP_CONTENT
        return LayoutParams(
            size, size, LayoutParams.TYPE_APPLICATION_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (style.left) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
            if (!open) y = (style.y * resources.displayMetrics.density).toInt()
        }
    }

    private fun goForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("edge", "Edge Panel", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = Notification.Builder(this, "edge")
            .setSmallIcon(android.R.drawable.ic_menu_sort_by_size)
            .setContentTitle("Edge Panel aktif")
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onDestroy() {
        view?.let { windows.removeViewImmediate(it) }
        view = null
        running = false
        super.onDestroy()
    }

    companion object {
        var running = false
            private set
    }
}
