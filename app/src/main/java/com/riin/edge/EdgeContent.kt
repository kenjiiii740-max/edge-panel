package com.riin.edge

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.media.AudioManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Ikon disimpan agar pembukaan berikutnya langsung beranimasi
private var cache: List<AppEntry>? = null

private fun Modifier.entrance(index: Int, progress: () -> Float) = graphicsLayer {
    val t = (progress() * 1.6f - index.coerceAtMost(7) * 0.08f).coerceIn(0f, 1f)
    alpha = t
    scaleX = 0.7f + 0.3f * t
    scaleY = scaleX
}

@Composable
fun HandleContent(style: Style, open: () -> Unit, move: (Float) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(style)
    val reveal = {
        if (current.vibrate) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        open()
    }
    val edge = if (style.left) Alignment.CenterStart else Alignment.CenterEnd
    Box(
            Modifier.size(maxOf(20f, style.width).dp, (style.height + 30).dp)
                .pointerInput(Unit) {
                    var x = 0f
                    var y = 0f
                    detectDragGestures(
                        onDragStart = { x = 0f; y = 0f },
                        onDragEnd = {
                            val inward = if (current.left) x else -x
                            if (inward > 20f && inward > kotlin.math.abs(y)) reveal()
                            else if (!current.locked) move(y / density)
                        }
                    ) { _, delta ->
                        x += delta.x
                        y += delta.y
                    }
                }
                .clickable { reveal() },
            contentAlignment = edge
        ) {
            Box(
                Modifier.size(style.width.dp, style.height.dp).clip(CircleShape)
                    .background(Color(handleColors[style.color]).copy(alpha = style.alpha))
            )
        }
}

@Composable
fun PanelContent(style: Style, closed: () -> Unit) {
    val edge = if (style.left) Alignment.CenterStart else Alignment.CenterEnd
    val context = LocalContext.current
    val apps by produceState(cache) {
        value = withContext(Dispatchers.IO) {
            val order = context.favorites
            val byId = context.loadApps(order.toSet()).associateBy { it.id }
            order.mapNotNull(byId::get)
        }
        cache = value
    }
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Panel baru masuk setelah ikon siap supaya lebarnya tidak berubah di tengah animasi
    LaunchedEffect(apps != null, closing) {
        val action = closing
        if (action != null) {
            progress.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            action()
            closed()
        } else if (apps != null) {
            progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f))
        }
    }
    val close: (() -> Unit) -> Unit = { action -> if (closing == null) closing = action }
    val tools = listOf<Pair<ImageVector, () -> Unit>>(
        Icons.Rounded.FlashlightOn to { context.toggleTorch() },
        Icons.Rounded.VolumeUp to { context.volume(AudioManager.ADJUST_RAISE) },
        Icons.Rounded.VolumeDown to { context.volume(AudioManager.ADJUST_LOWER) },
        Icons.Rounded.BrightnessHigh to { context.brightness(40) },
        Icons.Rounded.BrightnessLow to { context.brightness(-40) },
        Icons.Rounded.Screenshot to { close { context.screenshot() } },
        Icons.Rounded.Add to {
            close {
                context.startActivity(
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    )
    val capsule = Modifier.heightIn(max = 480.dp).clip(RoundedCornerShape(36.dp))
        .background(Color(0xFF000000)).padding(12.dp)

    Box(Modifier.fillMaxSize()
        .drawBehind { drawRect(Color.Black, alpha = (progress.value * 0.35f).coerceIn(0f, 1f)) }
        .clickable(null, null) { close {} }) {
        // Arah LTR/RTL dibalik agar kolom aplikasi selalu menempel di sisi pegangan
        val order = if (style.left) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides order) {
            Row(
                Modifier.align(edge)
                    .graphicsLayer {
                        translationX = (1f - progress.value) * (size.width + 16.dp.toPx()) *
                            if (style.left) -1 else 1
                    }
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyColumn(
                    capsule.width(64.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(tools) { index, (icon, action) ->
                        Icon(
                            icon, null,
                            Modifier.size(28.dp).entrance(index) { progress.value }.clickable { action() },
                            tint = Color(0xFFF5F5F7)
                        )
                    }
                }
                LazyColumn(
                    capsule.width(76.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(apps.orEmpty(), key = { _, app -> app.id }) { index, app ->
                        Image(
                            app.icon, app.label,
                            Modifier.size(52.dp).entrance(index) { progress.value }.clickable { close { context.openFloating(app.component) } }
                        )
                    }
                }
            }
        }
    }
}
