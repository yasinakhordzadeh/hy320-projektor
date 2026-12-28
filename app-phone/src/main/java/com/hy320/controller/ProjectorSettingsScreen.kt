package com.hy320.controller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ProjectorSettingsScreen(
    onFlipChange: (Boolean, Boolean) -> Unit,
    onRotateChange: (Int) -> Unit,
    onKeystoneEnableChange: (Boolean) -> Unit,
    onPictureEnhanceChange: (Int, Int) -> Unit,
    onOpenSettingsPage: (String) -> Unit
) {
    var hFlip by remember { mutableStateOf(false) }
    var vFlip by remember { mutableStateOf(false) }
    var rotateMode by remember { mutableIntStateOf(0) }
    var keystoneEnabled by remember { mutableStateOf(true) }

    var brightness by remember { mutableIntStateOf(50) }
    var contrast by remember { mutableIntStateOf(50) }
    var saturation by remember { mutableIntStateOf(50) }
    var sharpness by remember { mutableIntStateOf(50) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Projection Orientation & Keystone Toggle
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("حالت نصب و جهت تصویر", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)

                SettingSwitchRow("کیستون فعال (Keystone)", keystoneEnabled) {
                    keystoneEnabled = it
                    onKeystoneEnableChange(it)
                }

                SettingSwitchRow("آینه افقی (پشت‌پرده / Mirror)", hFlip) {
                    hFlip = it
                    onFlipChange(hFlip, vFlip)
                }

                SettingSwitchRow("وارونه عمودی (نصب سقفی / Ceiling)", vFlip) {
                    vFlip = it
                    onFlipChange(hFlip, vFlip)
                }

                Text("چرخش تصویر:", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "0°", 1 to "90°", 2 to "180°", 3 to "270°").forEach { (mode, label) ->
                        FilterChip(
                            selected = rotateMode == mode,
                            onClick = {
                                rotateMode = mode
                                onRotateChange(mode)
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Picture Enhance Sliders
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("تنظیمات رنگ و نور تصویر", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                EnhanceSlider("روشنایی (Brightness)", brightness) {
                    brightness = it
                    onPictureEnhanceChange(0, it)
                }
                EnhanceSlider("کنتراست (Contrast)", contrast) {
                    contrast = it
                    onPictureEnhanceChange(1, it)
                }
                EnhanceSlider("غلظت رنگ (Saturation)", saturation) {
                    saturation = it
                    onPictureEnhanceChange(2, it)
                }
                EnhanceSlider("وضوح (Sharpness)", sharpness) {
                    sharpness = it
                    onPictureEnhanceChange(3, it)
                }
            }
        }

        // Direct Shortcuts to Projector's Built-in Settings Pages
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("باز کردن مستقیم منوهای پروژکتور", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)

                ShortcutRow("تنظیمات تصویر (Picture)", "picture", "تنظیمات فوکوس", "focus", onOpenSettingsPage)
                ShortcutRow("نمایشگر و صدا", "display", "درصد زوم صفحه", "percent", onOpenSettingsPage)
                ShortcutRow("تنظیمات صدا (Audio)", "audio", "وای‌فای (Wi-Fi)", "wifi", onOpenSettingsPage)
                ShortcutRow("بلوتوث (Bluetooth)", "bluetooth", "مدیریت برنامه‌ها", "apps", onOpenSettingsPage)

                OutlinedButton(
                    onClick = { onOpenSettingsPage("all") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("باز کردن کل تنظیمات اندروید پروژکتور")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EnhanceSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text("$value%", color = Color(0xFF00E5FF), fontSize = 12.sp)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f
        )
    }
}

@Composable
private fun ShortcutRow(
    leftLabel: String,
    leftPage: String,
    rightLabel: String,
    rightPage: String,
    onOpen: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = { onOpen(leftPage) },
            modifier = Modifier.weight(1f)
        ) { Text(leftLabel, fontSize = 12.sp) }

        FilledTonalButton(
            onClick = { onOpen(rightPage) },
            modifier = Modifier.weight(1f)
        ) { Text(rightLabel, fontSize = 12.sp) }
    }
}
