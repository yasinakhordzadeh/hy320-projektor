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
    onSaveProfile: (String) -> Unit,
    onApplyProfile: (KeystoneProfile) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var fineMode by remember { mutableStateOf(true) }
    var lockZoom by remember { mutableStateOf(true) }
    var stepSize by remember { mutableIntStateOf(2) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Grid toggle + Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                onClick = { onStateChange(KeystoneState(), activeCorner) },
                modifier = Modifier.weight(0.75f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ریست کامل")
            }
        }

        if (gridVisible) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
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

        // Live visual preview of the 4 corners (tap or drag directly)
        KeystonePreviewCanvas(
            state = state,
            activeCorner = activeCorner,
            onUpdate = onStateChange
        )

        // 4 Big Corner Selector Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Corner.entries.forEach { corner ->
                val selected = corner == activeCorner
                FilterChip(
                    selected = selected,
                    onClick = { onStateChange(state, corner) },
                    label = {
                        Text(
                            text = cornerShortLabel(corner),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Precision Trackpad + Nudge Buttons for the Active Corner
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
                        text = "پد کنترل ${cornerTitle(activeCorner)} (${cornerCoordsText(state, activeCorner)})",
                        color = Color(0xFFFFB300),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("دقیق", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = fineMode,
                            onCheckedChange = { fineMode = it }
                        )
                    }
                }

                // Trackpad area: drag anywhere to move ONLY the selected corner smoothly
                val currentState by rememberUpdatedState(state)
                val currentCorner by rememberUpdatedState(activeCorner)
                val currentFine by rememberUpdatedState(fineMode)
                var accX by remember { mutableFloatStateOf(0f) }
                var accY by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Color(0xFF0A0E14), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF30363D), RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    accX = 0f
                                    accY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val sensitivity = if (currentFine) 0.25f else 0.7f
                                    accX += dragAmount.x * sensitivity
                                    accY += dragAmount.y * sensitivity
                                    val dx = accX.toInt()
                                    val dy = accY.toInt()
                                    if (dx != 0 || dy != 0) {
                                        accX -= dx
                                        accY -= dy
                                        onStateChange(
                                            nudgeScreenDirection(currentState, currentCorner, dx, dy),
                                            currentCorner
                                        )
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "اینجا انگشت را بکشید تا ${cornerShortLabel(activeCorner)} جابجا شود",
                        color = Color(0xFF6B7280),
                        fontSize = 12.sp
                    )
                }

                // Step selector (1px / 5px / 15px) + D-pad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1, 5, 15).forEach { s ->
                            FilterChip(
                                selected = stepSize == s,
                                onClick = { stepSize = s },
                                label = { Text("${s}px", fontSize = 11.sp) }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onStateChange(nudgeScreenDirection(state, activeCorner, -stepSize, 0), activeCorner) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "چپ")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { onStateChange(nudgeScreenDirection(state, activeCorner, 0, -stepSize), activeCorner) }) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "بالا")
                            }
                            IconButton(onClick = { onStateChange(nudgeScreenDirection(state, activeCorner, 0, stepSize), activeCorner) }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "پایین")
                            }
                        }
                        IconButton(onClick = { onStateChange(nudgeScreenDirection(state, activeCorner, stepSize, 0), activeCorner) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "راست")
                        }
                    }
                }
            }
        }

        // Auto-Align Edge Helpers
        Text("هم‌ترازی سریع لبه‌ها:", color = Color(0xFF9CA3AF), fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val avg = (state.tlY + state.trY) / 2
                    onStateChange(state.copy(tlY = avg, trY = avg), activeCorner)
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("تراز بالا", fontSize = 11.sp) }

            OutlinedButton(
                onClick = {
                    val avg = (state.blY + state.brY) / 2
                    onStateChange(state.copy(blY = avg, brY = avg), activeCorner)
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("تراز پایین", fontSize = 11.sp) }

            OutlinedButton(
                onClick = {
                    val avg = (state.tlX + state.blX) / 2
                    onStateChange(state.copy(tlX = avg, blX = avg), activeCorner)
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("تراز چپ", fontSize = 11.sp) }

            OutlinedButton(
                onClick = {
                    val avg = (state.trX + state.brX) / 2
                    onStateChange(state.copy(trX = avg, brX = avg), activeCorner)
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("تراز راست", fontSize = 11.sp) }
        }

        // 2D Touch Tilt Pad (Vertical + Horizontal Keystone WITHOUT resetting 4-corner margins!)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "پد لمسی تصحیح زاویه (عمودی و افقی)",
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    TextButton(
                        onClick = { onStateChange(state.copy(tiltH = 0, tiltV = 0), activeCorner) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("صفر کردن زاویه", fontSize = 11.sp)
                    }
                }

                val tiltState by rememberUpdatedState(state)
                val tiltActive by rememberUpdatedState(activeCorner)
                var tiltAccX by remember { mutableFloatStateOf(0f) }
                var tiltAccY by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .background(Color(0xFF0A0E14), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF30363D), RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    tiltAccX = 0f
                                    tiltAccY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    tiltAccX += dragAmount.x * 0.45f
                                    tiltAccY += dragAmount.y * 0.45f
                                    val dx = tiltAccX.toInt()
                                    val dy = tiltAccY.toInt()
                                    if (dx != 0 || dy != 0) {
                                        tiltAccX -= dx
                                        tiltAccY -= dy
                                        onStateChange(
                                            tiltState.copy(
                                                tiltH = (tiltState.tiltH + dx).coerceIn(-200, 200),
                                                tiltV = (tiltState.tiltV + dy).coerceIn(-200, 200)
                                            ),
                                            tiltActive
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawLine(Color(0x33FFFFFF), Offset(0f, cy), Offset(size.width, cy), 2f)
                        drawLine(Color(0x33FFFFFF), Offset(cx, 0f), Offset(cx, size.height), 2f)

                        val dotX = cx + (tiltState.tiltH / 200f) * (cx - 18f)
                        val dotY = cy + (tiltState.tiltV / 200f) * (cy - 18f)
                        drawCircle(Color(0x3300E5FF), radius = 22f, center = Offset(dotX, dotY))
                        drawCircle(Color(0xFF00E5FF), radius = 10f, center = Offset(dotX, dotY))
                    }
                    Text(
                        text = "افقی: ${state.tiltH}  •  عمودی: ${state.tiltV}  (بکشید؛ حاشیه‌ها حفظ می‌شوند)",
                        color = Color(0xFF9CA3AF),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                    )
                }
            }
        }

        // Zoom H & V Sliders
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("زوم تصویر (${state.zoomH}% × ${state.zoomV}%)", color = Color.White, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("قفل افقی/عمودی", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = lockZoom, onCheckedChange = { lockZoom = it })
                    }
                }
                Slider(
                    value = state.zoomH.toFloat(),
                    onValueChange = { v ->
                        val z = v.roundToInt().coerceIn(50, 100)
                        onStateChange(
                            if (lockZoom) state.copy(zoom = z, zoomH = z, zoomV = z)
                            else state.copy(zoom = z, zoomH = z),
                            activeCorner
                        )
                    },
                    valueRange = 50f..100f
                )
                if (!lockZoom) {
                    Text("زوم عمودی: ${state.zoomV}%", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                    Slider(
                        value = state.zoomV.toFloat(),
                        onValueChange = { v ->
                            val z = v.roundToInt().coerceIn(50, 100)
                            onStateChange(state.copy(zoomV = z), activeCorner)
                        },
                        valueRange = 50f..100f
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
private fun KeystonePreviewCanvas(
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
                            val maxInsetPx = 300f
                            val scaleX = ((w - pad * 2) * 0.35f) / maxInsetPx
                            val scaleY = ((h - pad * 2) * 0.35f) / maxInsetPx
                            val pos = change.position

                            val updated = when (draggingCorner) {
                                Corner.TOP_LEFT -> currentState.copy(
                                    tlX = ((pos.x - pad) / scaleX).roundToInt().coerceIn(0, 300),
                                    tlY = ((pos.y - pad) / scaleY).roundToInt().coerceIn(0, 300)
                                )
                                Corner.TOP_RIGHT -> currentState.copy(
                                    trX = (((w - pad) - pos.x) / scaleX).roundToInt().coerceIn(0, 300),
                                    trY = ((pos.y - pad) / scaleY).roundToInt().coerceIn(0, 300)
                                )
                                Corner.BOTTOM_LEFT -> currentState.copy(
                                    blX = ((pos.x - pad) / scaleX).roundToInt().coerceIn(0, 300),
                                    blY = (((h - pad) - pos.y) / scaleY).roundToInt().coerceIn(0, 300)
                                )
                                Corner.BOTTOM_RIGHT -> currentState.copy(
                                    brX = (((w - pad) - pos.x) / scaleX).roundToInt().coerceIn(0, 300),
                                    brY = (((h - pad) - pos.y) / scaleY).roundToInt().coerceIn(0, 300)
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

            drawLine(Color(0x4400E5FF), tl, br, strokeWidth = 1.5f)
            drawLine(Color(0x4400E5FF), tr, bl, strokeWidth = 1.5f)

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
    val maxInsetPx = 300f
    val scaleX = ((w - pad * 2) * 0.35f) / maxInsetPx
    val scaleY = ((h - pad * 2) * 0.35f) / maxInsetPx
    return listOf(
        Corner.TOP_LEFT to Offset(pad + state.effectiveTlX() * scaleX, pad + state.effectiveTlY() * scaleY),
        Corner.TOP_RIGHT to Offset((w - pad) - state.effectiveTrX() * scaleX, pad + state.effectiveTrY() * scaleY),
        Corner.BOTTOM_LEFT to Offset(pad + state.effectiveBlX() * scaleX, (h - pad) - state.effectiveBlY() * scaleY),
        Corner.BOTTOM_RIGHT to Offset((w - pad) - state.effectiveBrX() * scaleX, (h - pad) - state.effectiveBrY() * scaleY)
    )
}

/**
 * Moves the selected corner in natural screen directions (dx>0 moves right, dy>0 moves down),
 * automatically converting to inward-inset values (0..300) for each corner.
 */
private fun nudgeScreenDirection(state: KeystoneState, corner: Corner, dx: Int, dy: Int): KeystoneState {
    return when (corner) {
        Corner.TOP_LEFT -> state.copy(
            tlX = (state.tlX + dx).coerceIn(0, 300),
            tlY = (state.tlY + dy).coerceIn(0, 300)
        )
        Corner.TOP_RIGHT -> state.copy(
            trX = (state.trX - dx).coerceIn(0, 300),
            trY = (state.trY + dy).coerceIn(0, 300)
        )
        Corner.BOTTOM_LEFT -> state.copy(
            blX = (state.blX + dx).coerceIn(0, 300),
            blY = (state.blY - dy).coerceIn(0, 300)
        )
        Corner.BOTTOM_RIGHT -> state.copy(
            brX = (state.brX - dx).coerceIn(0, 300),
            brY = (state.brY - dy).coerceIn(0, 300)
        )
    }
}

private fun cornerShortLabel(corner: Corner): String = when (corner) {
    Corner.TOP_LEFT -> "TL بالا-چپ"
    Corner.TOP_RIGHT -> "TR بالا-راست"
    Corner.BOTTOM_LEFT -> "BL پایین-چپ"
    Corner.BOTTOM_RIGHT -> "BR پایین-راست"
}

private fun cornerTitle(corner: Corner): String = when (corner) {
    Corner.TOP_LEFT -> "بالا-چپ"
    Corner.TOP_RIGHT -> "بالا-راست"
    Corner.BOTTOM_LEFT -> "پایین-چپ"
    Corner.BOTTOM_RIGHT -> "پایین-راست"
}

private fun cornerCoordsText(state: KeystoneState, corner: Corner): String = when (corner) {
    Corner.TOP_LEFT -> "X:${state.tlX} Y:${state.tlY}"
    Corner.TOP_RIGHT -> "X:${state.trX} Y:${state.trY}"
    Corner.BOTTOM_LEFT -> "X:${state.blX} Y:${state.blY}"
    Corner.BOTTOM_RIGHT -> "X:${state.brX} Y:${state.brY}"
}
