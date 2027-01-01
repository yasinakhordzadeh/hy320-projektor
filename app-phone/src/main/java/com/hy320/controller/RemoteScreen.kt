package com.hy320.controller

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

@Composable
fun RemoteScreen(
    onSendKey: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onMouseMove: (Float, Float) -> Unit,
    onMouseClick: () -> Unit,
    onMouseScroll: (Float) -> Unit,
    onPlayVideoUrl: (String) -> Unit
) {
    var textInput by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Direct Video URL -> VLC on Projector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = videoUrl,
                onValueChange = { videoUrl = it },
                label = { Text("پخش مستقیم لینک ویدیو (VLC)") },
                placeholder = { Text("https://.../video.mp4", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (videoUrl.isNotBlank()) {
                        onPlayVideoUrl(videoUrl.trim())
                    }
                }
            ) {
                Text("پخش")
            }
        }

        // Fast text input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text("تایپ سریع روی پروژکتور") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (textInput.isNotEmpty()) {
                        onSendText(textInput)
                        textInput = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال")
            }
        }

        // Fast Touchpad + Scroll bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFF0D1117), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF30363D), RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onMouseClick() },
                            onDoubleTap = { onMouseClick() }
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val speed = hypot(dragAmount.x, dragAmount.y)
                            val accel = if (speed > 18f) 4.4f else 2.8f
                            onMouseMove(dragAmount.x * accel, dragAmount.y * accel)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "تاچ‌پد سریع ماوس\n(بکشید برای حرکت • ضربه برای کلیک)",
                    color = Color(0xFF6B7280),
                    fontSize = 12.sp
                )
            }

            // Dedicated Scroll / Tab column
            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FilledTonalButton(
                    onClick = { onMouseScroll(260f) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) { Text("اسکرول ▲", fontSize = 11.sp) }

                FilledTonalButton(
                    onClick = { onSendKey(KeyEvent.KEYCODE_TAB) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) { Text("Tab ⇥", fontSize = 11.sp) }

                FilledTonalButton(
                    onClick = { onMouseScroll(-260f) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) { Text("اسکرول ▼", fontSize = 11.sp) }
            }
        }

        // D-Pad
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(onClick = { onSendKey(KeyEvent.KEYCODE_DPAD_UP) }) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "بالا")
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(onClick = { onSendKey(KeyEvent.KEYCODE_DPAD_LEFT) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "چپ")
                }
                Button(onClick = { onSendKey(KeyEvent.KEYCODE_DPAD_CENTER) }) {
                    Text("OK")
                }
                FilledTonalButton(onClick = { onSendKey(KeyEvent.KEYCODE_DPAD_RIGHT) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "راست")
                }
            }
            FilledTonalButton(onClick = { onSendKey(KeyEvent.KEYCODE_DPAD_DOWN) }) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "پایین")
            }
        }

        // Navigation & Menu Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { onSendKey(KeyEvent.KEYCODE_BACK) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
            }
            IconButton(onClick = { onSendKey(KeyEvent.KEYCODE_HOME) }) {
                Icon(Icons.Default.Home, contentDescription = "خانه")
            }
            TextButton(onClick = { onSendKey(KeyEvent.KEYCODE_MENU) }) {
                Text("منو", fontSize = 12.sp)
            }
            TextButton(onClick = { onSendKey(KeyEvent.KEYCODE_APP_SWITCH) }) {
                Text("برنامه‌ها", fontSize = 12.sp)
            }
        }

        // Volume Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { onSendKey(KeyEvent.KEYCODE_VOLUME_DOWN) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "کم کردن صدا")
            }
            IconButton(onClick = { onSendKey(KeyEvent.KEYCODE_VOLUME_UP) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "زیاد کردن صدا")
            }
            IconButton(onClick = { onSendKey(KeyEvent.KEYCODE_VOLUME_MUTE) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "بی‌صدا")
            }
        }
    }
}
