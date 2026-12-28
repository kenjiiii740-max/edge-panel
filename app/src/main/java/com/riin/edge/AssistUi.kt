package com.riin.edge

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AssistMenu(done: (Action) -> Unit) {
    var picked by remember { mutableStateOf<Action?>(null) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(picked) {
        val action = picked
        if (action == null) {
            progress.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 400f))
        } else {
            progress.animateTo(0f, tween(160))
            done(action)
        }
    }
    Box(
        Modifier.fillMaxSize().clickable(null, null) { picked = Action.NONE },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(280.dp)
                .graphicsLayer {
                    alpha = progress.value.coerceIn(0f, 1f)
                    scaleX = 0.8f + 0.2f * progress.value
                    scaleY = scaleX
                }
                .clip(RoundedCornerShape(36.dp))
                .background(Color(0xF0000000))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Action.entries.filter { it != Action.NONE && it != Action.MENU }.chunked(3).forEach { row ->
                Row {
                    row.forEach { action ->
                        Column(
                            Modifier.weight(1f).clickable { picked = action },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(action.icon, null, Modifier.size(30.dp), tint = Color(0xFFF5F5F7))
                            Text(action.label, color = Color(0xFF8E8E93), fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun AssistSettings() {
    val context = LocalContext.current
    val prefs = context.prefs
    var on by remember { mutableStateOf(prefs.getBoolean("at_on", true)) }
    var size by remember { mutableFloatStateOf(prefs.getFloat("at_size", 52f)) }
    var alpha by remember { mutableFloatStateOf(prefs.getFloat("at_alpha", 0.45f)) }
    val text = Color(0xFFF5F5F7)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Assistive Touch", color = Color(0xFF8E8E93))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tombol mengambang", Modifier.weight(1f), color = text)
            Switch(checked = on, onCheckedChange = {
                on = it
                prefs.edit().putBoolean("at_on", it).apply()
            })
        }
        TextButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }) { Text("Buka izin Aksesibilitas") }

        listOf("at_tap" to "Ketuk", "at_double" to "Ketuk dua kali", "at_long" to "Tahan").forEach { (key, label) ->
            var choice by remember { mutableStateOf(context.actionFor(key)) }
            var open by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), color = text)
                Box {
                    TextButton(onClick = { open = true }) { Text(choice.label) }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        Action.entries.forEach {
                            DropdownMenuItem(text = { Text(it.label) }, onClick = {
                                choice = it
                                open = false
                                prefs.edit().putString(key, it.name).apply()
                            })
                        }
                    }
                }
            }
        }
        Text("Ukuran tombol", color = text)
        Slider(size, { size = it }, valueRange = 36f..72f, onValueChangeFinished = {
            prefs.edit().putFloat("at_size", size).apply()
        })
        Text("Kejelasan saat diam", color = text)
        Slider(alpha, { alpha = it }, valueRange = 0.15f..1f, onValueChangeFinished = {
            prefs.edit().putFloat("at_alpha", alpha).apply()
        })
    }
}
