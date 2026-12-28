package com.riin.edge

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EdgeContent(open: Boolean, show: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val reveal = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        show(true)
    }
    if (!open) {
        Box(
            Modifier.size(20.dp, 110.dp)
                .pointerInput(Unit) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = { if (drag < -20f) reveal() }
                    ) { _, delta -> drag += delta }
                }
                .clickable { reveal() },
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(Modifier.size(5.dp, 80.dp).clip(CircleShape).background(Color(0xCCF5F5F7)))
        }
        return
    }

    val context = LocalContext.current
    val apps by produceState(emptyList<AppEntry>()) {
        value = withContext(Dispatchers.IO) { context.loadApps(context.favorites) }
    }
    val slide = remember { Animatable(1f) }
    LaunchedEffect(Unit) { slide.animateTo(0f, spring(dampingRatio = 0.8f)) }

    Box(Modifier.fillMaxSize().clickable(null, null) { show(false) }) {
        LazyColumn(
            Modifier.align(Alignment.CenterEnd)
                .graphicsLayer { translationX = slide.value * size.width }
                .padding(end = 8.dp)
                .width(84.dp)
                .heightIn(max = 480.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(Color(0xFF000000))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(apps, key = { it.id }) { app ->
                Image(
                    app.icon, app.label,
                    Modifier.size(52.dp).clickable {
                        show(false)
                        context.openFloating(app.component)
                    }
                )
            }
            item {
                Text(
                    "+",
                    Modifier.clickable {
                        show(false)
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.padding(12.dp),
                    color = Color(0xFF8E8E93), fontSize = 28.sp
                )
            }
        }
    }
}
