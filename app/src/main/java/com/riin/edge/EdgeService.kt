package com.riin.edge

import android.animation.ValueAnimator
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
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.Composable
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
    private var handle: ComposeView? = null
    private var panel: ComposeView? = null
    private var slider: ValueAnimator? = null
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
        handle?.let { windows.updateViewLayout(it, handleParams()) } ?: run {
            handle = compose { HandleContent(style, ::openPanel, ::move) }.also {
                // Tanpa exclusion, gesture "kembali" Android merebut geseran di tepi layar
                it.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                    if (Build.VERSION.SDK_INT >= 29) {
                        v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
                    }
                }
                windows.addView(it, handleParams())
            }
        }
        if (intent?.getBooleanExtra("open", false) == true) openPanel()
        running = true
        return START_STICKY
    }

    private fun compose(content: @Composable () -> Unit) = ComposeView(this).also {
        it.setViewTreeLifecycleOwner(this)
        it.setViewTreeSavedStateRegistryOwner(this)
        it.setContent(content)
    }

    // Panel memakai window sendiri, karena mengubah ukuran window pegangan membuat tampilan melompat
    private fun openPanel() {
        if (panel != null) return
        panel = compose { PanelContent(style, ::closePanel) }.also {
            windows.addView(it, params(LayoutParams.MATCH_PARENT))
        }
        handle?.visibility = View.INVISIBLE
    }

    private fun closePanel() {
        panel?.let { windows.removeView(it) }
        panel = null
        handle?.visibility = View.VISIBLE
    }

    private fun move(deltaDp: Float) {
        val from = handleParams().y
        style = style.copy(y = (style.y + deltaDp).coerceIn(-300f, 300f))
        saveStyle(style)
        val params = handleParams()
        slider?.cancel()
        slider = ValueAnimator.ofInt(from, params.y).apply {
            duration = 280
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                params.y = animator.animatedValue as Int
                handle?.let { windows.updateViewLayout(it, params) }
            }
            start()
        }
    }

    private fun params(size: Int) = LayoutParams(
        size, size, LayoutParams.TYPE_APPLICATION_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
    )

    private fun handleParams() = params(LayoutParams.WRAP_CONTENT).apply {
        gravity = (if (style.left) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        y = (style.y * resources.displayMetrics.density).toInt()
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
        slider?.cancel()
        closePanel()
        handle?.let { windows.removeViewImmediate(it) }
        handle = null
        running = false
        super.onDestroy()
    }

    companion object {
        var running = false
            private set
    }
}
