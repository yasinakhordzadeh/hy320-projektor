package com.hy320.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hy320.shared.Corner
import com.hy320.shared.GridStyle
import com.hy320.shared.KeystoneState
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun KeystoneScreen(
    state: KeystoneState,
    activeCorner: Corner,
    gridVisible: Boolean,
    gridStyle: GridStyle,
    profiles: List<KeystoneProfile>,
    onStateChange: (KeystoneState, Corner) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onGridStyleChange: (GridStyle) -> Unit,
    onOpenNativeSettings: () -> Unit,
    onSaveProfile: (String) -> Unit,
    onApplyProfile: (KeystoneProfile) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick action row: Grid toggle + Native settings shortcut
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onToggleGrid(!gridVisible) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (gridVisible) Color(0xFF00C853) else Color(0xFF1F2937)
                )
            ) {
                Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (gridVisible) "گرید تراز: روشن" else "نمایش گرید تراز")
            }

            OutlinedButton(
                onClick = onOpenNativeSettings,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تنظیمات پروژکتور")
            }
        }

        if (gridVisible) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridStyleChip("۱۶:۹ استاندارد", gridStyle == GridStyle.STANDARD_16_9) {
                    onGridStyleChange(GridStyle.STANDARD_16_9)
                }
                GridStyleChip("مرکز و تراز", gridStyle == GridStyle.CROSSHAIR_LEVEL) {
                    onGridStyleChange(GridStyle.CROSSHAIR_LEVEL)
                }
                GridStyleChip("شبکه متراکم", gridStyle == GridStyle.DENSE_GRID) {
                    onGridStyleChange(GridStyle.DENSE_GRID)
                }
            }
        }

        // Interactive 4-Corner Drag Canvas
        Text(
            text = "۴ گوشه تصویر را لمس کنید و بکشید:",
            color = Color(0xFF9CA3AF),
            fontSize = 13.sp
        )

        KeystoneTouchCanvas(
            state = state,
            activeCorner = activeCorner,
            onUpdate = onStateChange
        )

        // Fine-tune controls + Corner selector
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تنظیم دقیق (${cornerTitle(activeCorner)})",
                        color = Color(0xFFFFB300),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    TextButton(
                        onClick = { onStateChange(KeystoneState(), activeCorner) }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ریست کامل")
                    }
                }

                // Fine-tune Nudge D-Pad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onStateChange(nudgeCorner(state, activeCorner, -1, 0), activeCorner) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "چپ")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { onStateChange(nudgeCorner(state, activeCorner, 0, -1), activeCorner) }) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "بالا")
                        }
                        Text(
                            text = cornerCoordsText(state, activeCorner),
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        IconButton(onClick = { onStateChange(nudgeCorner(state, activeCorner, 0, 1), activeCorner) }) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "پایین")
                        }
                    }
                    IconButton(onClick = { onStateChange(nudgeCorner(state, activeCorner, 1, 0), activeCorner) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "راست")
                    }
                }

                // Zoom Slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("زوم: ${state.zoom}%", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(74.dp))
                    Slider(
                        value = state.zoom.toFloat(),
                        onValueChange = { newZoom ->
                            onStateChange(state.copy(zoom = newZoom.roundToInt().coerceIn(50, 100)), activeCorner)
                        },
                        valueRange = 50f..100f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Saved Profiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("پروفایل‌های ذخیره شده", color = Color.White, fontWeight = FontWeight.SemiBold)
            FilledTonalButton(onClick = { showSaveDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("ذخیره تنظیم فعلی")
            }
        }

        if (profiles.isEmpty()) {
            Text(
                text = "هنوز پروفایلی ذخیره نشده (مثلاً دیوار اتاق، سقف یا پرده).",
                color = Color(0xFF6B7280),
                fontSize = 12.sp
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles, key = { it.name }) { profile ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2937)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { onApplyProfile(profile) }) {
                                Text(profile.name, color = Color(0xFF00E5FF))
                            }
                            IconButton(
                                onClick = { onDeleteProfile(profile.name) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("ذخیره پروفایل") },
            text = {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("نام پروفایل (مثلاً دیوار اتاق)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (profileName.isNotBlank()) {
                            onSaveProfile(profileName.trim())
                            profileName = ""
                            showSaveDialog = false
                        }
                    }
                ) {
                    Text("ذخیره")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("لغو")
                }
            }
        )
    }
}

@Composable
private fun RowScope.GridStyleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        modifier = Modifier.weight(1f)
    )
}

@Composable
private fun KeystoneTouchCanvas(
    state: KeystoneState,
    activeCorner: Corner,
    onUpdate: (KeystoneState, Corner) -> Unit
) {
    val currentState by rememberUpdatedState(state)
    val currentActive by rememberUpdatedState(activeCorner)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color(0xFF0A0E14), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF30363D), RoundedCornerShape(14.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val corners = cornerOffsets(currentState, size.width.toFloat(), size.height.toFloat())
                        val nearest = corners.minByOrNull { hypot(it.second.x - offset.x, it.second.y - offset.y) }?.first
                        if (nearest != null) {
                            onUpdate(currentState, nearest)
                        }
                    }
                }
                .pointerInput(Unit) {
                    var draggingCorner = currentActive
                    detectDragGestures(
                        onDragStart = { offset ->
                            val corners = cornerOffsets(currentState, size.width.toFloat(), size.height.toFloat())
                            draggingCorner = corners.minByOrNull {
                                hypot(it.second.x - offset.x, it.second.y - offset.y)
                            }?.first ?: currentActive
                            onUpdate(currentState, draggingCorner)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val pad = 28f
                            val maxInsetX = (w - pad * 2) * 0.45f
                            val maxInsetY = (h - pad * 2) * 0.45f
                            val pos = change.position

                            val updated = when (draggingCorner) {
                                Corner.TOP_LEFT -> currentState.copy(
                                    tlX = (((pos.x - pad) / maxInsetX) * 100f).roundToInt().coerceIn(0, 100),
                                    tlY = (((pos.y - pad) / maxInsetY) * 100f).roundToInt().coerceIn(0, 100)
                                )
                                Corner.TOP_RIGHT -> currentState.copy(
                                    trX = ((((w - pad) - pos.x) / maxInsetX) * 100f).roundToInt().coerceIn(0, 100),
                                    trY = (((pos.y - pad) / maxInsetY) * 100f).roundToInt().coerceIn(0, 100)
                                )
                                Corner.BOTTOM_LEFT -> currentState.copy(
                                    blX = (((pos.x - pad) / maxInsetX) * 100f).roundToInt().coerceIn(0, 100),
                                    blY = ((((h - pad) - pos.y) / maxInsetY) * 100f).roundToInt().coerceIn(0, 100)
                                )
                                Corner.BOTTOM_RIGHT -> currentState.copy(
                                    brX = ((((w - pad) - pos.x) / maxInsetX) * 100f).roundToInt().coerceIn(0, 100),
                                    brY = ((((h - pad) - pos.y) / maxInsetY) * 100f).roundToInt().coerceIn(0, 100)
                                )
                            }
                            onUpdate(updated, draggingCorner)
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val pad = 28f

            // Reference ideal 16:9 frame
            drawRect(
                color = Color(0x33FFFFFF),
                topLeft = Offset(pad, pad),
                size = androidx.compose.ui.geometry.Size(w - pad * 2, h - pad * 2),
                style = Stroke(width = 2f)
            )

            val corners = cornerOffsets(currentState, w, h).toMap()
            val tl = corners.getValue(Corner.TOP_LEFT)
            val tr = corners.getValue(Corner.TOP_RIGHT)
            val br = corners.getValue(Corner.BOTTOM_RIGHT)
            val bl = corners.getValue(Corner.BOTTOM_LEFT)

            val quad = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(quad, color = Color(0x2200E5FF))
            drawPath(quad, color = Color(0xFF00E5FF), style = Stroke(width = 4f))

            // Internal cross-lines
            drawLine(Color(0x4400E5FF), tl, br, strokeWidth = 1.5f)
            drawLine(Color(0x4400E5FF), tr, bl, strokeWidth = 1.5f)

            // Draw corner handles
            corners.forEach { (corner, pt) ->
                val isSelected = corner == currentActive
                drawCircle(
                    color = if (isSelected) Color(0xFFFFB300) else Color(0xFF00FF88),
                    radius = if (isSelected) 18f else 13f,
                    center = pt
                )
                drawCircle(
                    color = Color(0xFF0A0E14),
                    radius = if (isSelected) 7f else 5f,
                    center = pt
                )
            }
        }
    }
}

private fun cornerOffsets(state: KeystoneState, w: Float, h: Float): List<Pair<Corner, Offset>> {
    val pad = 28f
    val maxInsetX = (w - pad * 2) * 0.45f
    val maxInsetY = (h - pad * 2) * 0.45f
    return listOf(
        Corner.TOP_LEFT to Offset(pad + maxInsetX * (state.tlX / 100f), pad + maxInsetY * (state.tlY / 100f)),
        Corner.TOP_RIGHT to Offset((w - pad) - maxInsetX * (state.trX / 100f), pad + maxInsetY * (state.trY / 100f)),
        Corner.BOTTOM_LEFT to Offset(pad + maxInsetX * (state.blX / 100f), (h - pad) - maxInsetY * (state.blY / 100f)),
        Corner.BOTTOM_RIGHT to Offset((w - pad) - maxInsetX * (state.brX / 100f), (h - pad) - maxInsetY * (state.brY / 100f))
    )
}

private fun nudgeCorner(state: KeystoneState, corner: Corner, dx: Int, dy: Int): KeystoneState {
    return when (corner) {
        Corner.TOP_LEFT -> state.copy(tlX = (state.tlX + dx).coerceIn(0, 100), tlY = (state.tlY + dy).coerceIn(0, 100))
        Corner.TOP_RIGHT -> state.copy(trX = (state.trX - dx).coerceIn(0, 100), trY = (state.trY + dy).coerceIn(0, 100))
        Corner.BOTTOM_LEFT -> state.copy(blX = (state.blX + dx).coerceIn(0, 100), blY = (state.blY - dy).coerceIn(0, 100))
        Corner.BOTTOM_RIGHT -> state.copy(brX = (state.brX - dx).coerceIn(0, 100), brY = (state.brY - dy).coerceIn(0, 100))
    }
}

private fun cornerTitle(corner: Corner): String = when (corner) {
    Corner.TOP_LEFT -> "بالا-چپ TL"
    Corner.TOP_RIGHT -> "بالا-راست TR"
    Corner.BOTTOM_LEFT -> "پایین-چپ BL"
    Corner.BOTTOM_RIGHT -> "پایین-راست BR"
}

private fun cornerCoordsText(state: KeystoneState, corner: Corner): String = when (corner) {
    Corner.TOP_LEFT -> "X:${state.tlX}  Y:${state.tlY}"
    Corner.TOP_RIGHT -> "X:${state.trX}  Y:${state.trY}"
    Corner.BOTTOM_LEFT -> "X:${state.blX}  Y:${state.blY}"
    Corner.BOTTOM_RIGHT -> "X:${state.brX}  Y:${state.brY}"
}
