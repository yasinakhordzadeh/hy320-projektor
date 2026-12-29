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
                    "باز کردن مستقیم تنظیمات پروژکتور",
                    color = Color(0xFF00E5FF),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "تمام بخش‌های استاندارد اندروید روی پروژکتور با یک لمس باز می‌شوند:",
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp
                )

                ShortcutRow("تنظیمات نمایشگر", "display", "تنظیمات صدا", "audio", onOpenSettingsPage)
                ShortcutRow("وای‌فای (Wi-Fi)", "wifi", "بلوتوث (Bluetooth)", "bluetooth", onOpenSettingsPage)
                ShortcutRow("مدیریت برنامه‌ها", "apps", "دسترسی‌ها (Accessibility)", "accessibility", onOpenSettingsPage)
                ShortcutRow("تاریخ و ساعت", "date", "کل تنظیمات اندروید", "all", onOpenSettingsPage)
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
