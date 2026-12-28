package com.riin.edge

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

enum class Action(val label: String, val icon: ImageVector) {
    NONE("Tidak ada", Icons.Rounded.Block), MENU("Menu", Icons.Rounded.Apps),
    BACK("Kembali", Icons.Rounded.ArrowBack), HOME("Home", Icons.Rounded.Home),
    RECENTS("Terbaru", Icons.Rounded.CropSquare), NOTIFICATIONS("Notifikasi", Icons.Rounded.Notifications),
    QUICK("Setelan", Icons.Rounded.Tune), LOCK("Kunci", Icons.Rounded.Lock),
    SCREENSHOT("Screenshot", Icons.Rounded.Screenshot), VOL_UP("Volume +", Icons.Rounded.VolumeUp),
    VOL_DOWN("Volume -", Icons.Rounded.VolumeDown), TORCH("Senter", Icons.Rounded.FlashlightOn),
    PANEL("Panel", Icons.Rounded.ViewSidebar)
}

fun Context.actionFor(key: String): Action =
    prefs.getString(key, null)?.let { name -> Action.entries.find { it.name == name } }
        ?: when (key) {
            "at_tap" -> Action.MENU
            "at_double" -> Action.HOME
            else -> Action.LOCK
        }

class AssistService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = savedState.savedStateRegistry

    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())
    private var button: View? = null
    private var menu: View? = null

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in setOf("at_on", "at_size", "at_alpha", "at_double")) refresh()
    }

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onServiceConnected() {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refresh()
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        handler.removeCallbacksAndMessages(null)
        closeMenu()
        button?.let { windows.removeViewImmediate(it) }
        button = null
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun params(size: Int) = LayoutParams(
        size, size, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )

    private fun refresh() {
        button?.let { windows.removeViewImmediate(it) }
        button = null
        if (!prefs.getBoolean("at_on", true)) return

        val density = resources.displayMetrics.density
        val screen = resources.displayMetrics
        val size = (prefs.getFloat("at_size", 52f) * density).toInt()
        val idle = prefs.getFloat("at_alpha", 0.45f)
        val spot = params(size).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            x = if (prefs.getBoolean("at_right", true)) screen.widthPixels - size else 0
            y = (prefs.getFloat("at_y", 0.4f) * screen.heightPixels).toInt()
        }
        val view = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFF5F5F7.toInt())
                setStroke(size / 5, 0xF0000000.toInt())
            }
            contentDescription = "Tombol bantu"
        }

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            // Tanpa aksi ketuk ganda, ketukan tunggal tidak perlu menunggu
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (actionFor("at_double") == Action.NONE) perform(actionFor("at_tap"))
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (actionFor("at_double") != Action.NONE) perform(actionFor("at_tap"))
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                perform(actionFor("at_double"))
                return true
            }

            override fun onLongPress(e: MotionEvent) = perform(actionFor("at_long"))
        })

        fun fade() {
            view.animate().alpha(idle).setStartDelay(2500).setDuration(400).start()
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var originX = 0
        var originY = 0
        var dragging = false
        view.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            val dx = event.rawX - startX
            val dy = event.rawY - startY
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().cancel()
                    view.alpha = 1f
                    startX = event.rawX
                    startY = event.rawY
                    originX = spot.x
                    originY = spot.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> if (dragging || dx * dx + dy * dy > slop * slop) {
                    dragging = true
                    spot.x = originX + dx.toInt()
                    spot.y = (originY + dy.toInt()).coerceIn(0, screen.heightPixels - size)
                    windows.updateViewLayout(view, spot)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) snap(view, spot, size)
                    fade()
                }
            }
            true
        }
        windows.addView(view, spot)
        button = view
        fade()
    }

    private fun snap(view: View, spot: LayoutParams, size: Int) {
        val width = resources.displayMetrics.widthPixels
        val right = spot.x + size / 2 > width / 2
        prefs.edit().putBoolean("at_right", right)
            .putFloat("at_y", spot.y.toFloat() / resources.displayMetrics.heightPixels).apply()
        ValueAnimator.ofInt(spot.x, if (right) width - size else 0).apply {
            duration = 250
            addUpdateListener {
                if (view.isAttachedToWindow) {
                    spot.x = it.animatedValue as Int
                    windows.updateViewLayout(view, spot)
                }
            }
            start()
        }
    }

    private fun openMenu() {
        if (menu != null) return
        menu = ComposeView(this).also {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
            it.setContent {
                AssistMenu { action ->
                    closeMenu()
                    // Jeda supaya aksi mengenai aplikasi di bawah, bukan menu
                    handler.postDelayed({ perform(action) }, 150)
                }
            }
            windows.addView(it, params(LayoutParams.MATCH_PARENT))
        }
    }

    private fun closeMenu() {
        menu?.let { windows.removeView(it) }
        menu = null
    }

    private fun perform(action: Action) {
        when (action) {
            Action.NONE -> Unit
            Action.MENU -> openMenu()
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            Action.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            Action.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            Action.QUICK -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            Action.LOCK -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            Action.SCREENSHOT -> if (Build.VERSION.SDK_INT >= 28) {
                button?.visibility = View.INVISIBLE
                handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }, 250)
                handler.postDelayed({ button?.visibility = View.VISIBLE }, 1200)
            }
            Action.VOL_UP -> volume(AudioManager.ADJUST_RAISE)
            Action.VOL_DOWN -> volume(AudioManager.ADJUST_LOWER)
            Action.TORCH -> toggleTorch()
            Action.PANEL -> startForegroundService(
                Intent(this, EdgeService::class.java).putExtra("open", true)
            )
        }
    }
}
