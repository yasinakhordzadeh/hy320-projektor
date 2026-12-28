package com.hy320.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun SpiritLevelScreen() {
    val reading by rememberSpiritLevel()
    var zeroPitch by remember { mutableFloatStateOf(0f) }
    var zeroRoll by remember { mutableFloatStateOf(0f) }

    val pitch = reading.pitchDeg - zeroPitch
    val roll = reading.rollDeg - zeroRoll
    val isLevel = abs(pitch) <= 0.6f && abs(roll) <= 0.6f
    val accentColor = if (isLevel) Color(0xFF00E676) else Color(0xFF00E5FF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "تراز سنج دیجیتال (گوشی را روی بدنه پروژکتور یا دیوار بگذارید)",
            color = Color(0xFF9CA3AF),
            fontSize = 13.sp
        )

        if (!reading.available) {
            Text(
                text = "سنسور شتاب‌سنج در این دستگاه در دسترس نیست.",
                color = Color(0xFFEF4444)
            )
            return
        }

        // Status badge
        Box(
            modifier = Modifier
                .background(
                    color = if (isLevel) Color(0x2200E676) else Color(0xFF161B22),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (isLevel) "کاملاً تراز و موازی ✅" else "در حال تنظیم زاویه...",
                color = accentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        // 2D Bubble + Horizon Gauge
        Box(
            modifier = Modifier
                .size(260.dp)
                .background(Color(0xFF0D1117), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = size.minDimension / 2f - 10f

                // Outer rings
                drawCircle(color = Color(0xFF30363D), radius = radius, style = Stroke(4f))
                drawCircle(color = Color(0x44FFFFFF), radius = radius * 0.5f, style = Stroke(2f))
                drawCircle(color = accentColor, radius = 26f, style = Stroke(3f))

                // Crosshair
                drawLine(Color(0x33FFFFFF), Offset(cx - radius, cy), Offset(cx + radius, cy), 2f)
                drawLine(Color(0x33FFFFFF), Offset(cx, cy - radius), Offset(cx, cy + radius), 2f)

                // Rotating horizon line based on roll
                rotate(degrees = -roll, pivot = Offset(cx, cy)) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.7f),
                        start = Offset(cx - radius * 0.8f, cy),
                        end = Offset(cx + radius * 0.8f, cy),
                        strokeWidth = 4f
                    )
                }

                // Bubble position clamped inside circle
                val maxShift = radius - 26f
                val bx = (cx + (roll / 30f).coerceIn(-1f, 1f) * maxShift)
                val by = (cy + (pitch / 30f).coerceIn(-1f, 1f) * maxShift)

                drawCircle(
                    color = accentColor,
                    radius = 22f,
                    center = Offset(bx, by)
                )
            }
        }

        // Numeric readouts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AngleCard("شیب چپ / راست (Roll)", roll, isLevel, Modifier.weight(1f))
            AngleCard("شیب جلو / عقب (Pitch)", pitch, isLevel, Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    zeroPitch = reading.pitchDeg
                    zeroRoll = reading.rollDeg
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("صفر کردن نسبی (کالیبره)")
            }
            OutlinedButton(
                onClick = {
                    zeroPitch = 0f
                    zeroRoll = 0f
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("ریست به افق واقعی")
            }
        }
    }
}

@Composable
private fun AngleCard(label: String, angle: Float, isLevel: Boolean, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = Color(0xFF9CA3AF), fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = String.format("%.1f°", angle),
                color = if (isLevel) Color(0xFF00E676) else Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
