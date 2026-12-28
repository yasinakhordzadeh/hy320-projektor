package com.hy320.controller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProjectorSettingsScreen(
    onOpenSettingsPage: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "باز کردن مستقیم منوهای پروژکتور",
                    color = Color(0xFF00E5FF),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "با یک لمس مستقیم وارد منوی اصلی همان تنظیمات روی پروژکتور شوید:",
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp
                )

                ShortcutRow("تنظیمات تصویر (Picture)", "picture", "نمایشگر و صدا", "display", onOpenSettingsPage)
                ShortcutRow("درصد زوم صفحه", "percent", "تنظیمات صدا (Audio)", "audio", onOpenSettingsPage)
                ShortcutRow("وای‌فای (Wi-Fi)", "wifi", "بلوتوث (Bluetooth)", "bluetooth", onOpenSettingsPage)
                ShortcutRow("مدیریت برنامه‌ها", "apps", "تست فوکوس", "focus", onOpenSettingsPage)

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
