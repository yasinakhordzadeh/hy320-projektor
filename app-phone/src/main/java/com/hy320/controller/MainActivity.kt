package com.hy320.controller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hy320.shared.AppUpdater
import com.hy320.shared.Corner
import com.hy320.shared.GridStyle
import com.hy320.shared.KeystoneState
import com.hy320.shared.RemoteCommand
import com.hy320.shared.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF00E5FF),
                    secondary = Color(0xFF00FF88),
                    background = Color(0xFF0D1117),
                    surface = Color(0xFF161B22)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ControllerApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControllerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { ProjectorClient() }
    val storage = remember { ProfileStorage(context) }

    var ipInput by remember { mutableStateOf(storage.getLastIp()) }
    var connected by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("آماده اتصال به پروژکتور") }
    var discovering by remember { mutableStateOf(false) }
    var discoveredList by remember { mutableStateOf<List<DiscoveredProjector>>(emptyList()) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var keystoneState by remember { mutableStateOf(KeystoneState()) }
    var activeCorner by remember { mutableStateOf(Corner.TOP_LEFT) }
    var gridVisible by remember { mutableStateOf(false) }
    var gridStyle by remember { mutableStateOf(GridStyle.STANDARD_16_9) }
    var profiles by remember { mutableStateOf(storage.loadAll()) }

    var probePayload by remember { mutableStateOf<String?>(null) }
    var lastSendTime by remember { mutableLongStateOf(0L) }

    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }
    var updateProgress by remember { mutableIntStateOf(-1) }
    var availableDownloadUrl by remember { mutableStateOf<String?>(null) }
    var availableTag by remember { mutableStateOf("") }

    fun checkPhoneUpdate() {
        showUpdateDialog = true
        updateStatusText = "در حال بررسی نسخه جدید از گیت‌هاب..."
        updateProgress = -1
        availableDownloadUrl = null
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                AppUpdater.checkForUpdate(context, "app-phone.apk")
            }
            when (res) {
                is UpdateCheckResult.UpToDate -> {
                    updateStatusText = "برنامه به‌روز است (نسخه ${res.currentVersion}) ✅"
                }
                is UpdateCheckResult.Error -> {
                    updateStatusText = res.message
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    availableTag = res.release.tagName
                    availableDownloadUrl = res.release.downloadUrl
                    updateStatusText = "نسخه جدید ${res.release.tagName} آماده دانلود است!\n${res.release.notes}"
                }
            }
        }
    }

    fun connectTo(ip: String) {
        if (ip.isBlank()) return
        scope.launch {
            statusMessage = "در حال اتصال به $ip..."
            val res = runCatching { client.connect(ip) }.getOrNull()
            if (res != null && res.ok) {
                connected = true
                ipInput = ip
                storage.saveLastIp(ip)
                statusMessage = "متصل به ${res.deviceModel} ($ip)"
                // Sync current keystone values from projector firmware
                val ksRes = client.send(RemoteCommand.ReadKeystone)
                if (ksRes != null && ksRes.ok && ksRes.payload.isNotBlank()) {
                    runCatching {
                        keystoneState = KeystoneState.fromJson(JSONObject(ksRes.payload))
                    }
                }
            } else {
                connected = false
                statusMessage = "اتصال ناموفق به $ip (مطمئن شوید اپ روی پروژکتور باز است)"
            }
        }
    }

    fun sendCommand(cmd: RemoteCommand, updateStatus: Boolean = false) {
        scope.launch {
            val res = client.send(cmd)
            if (res == null) {
                connected = false
                statusMessage = "ارتباط قطع شد"
            } else if (updateStatus && res.message.isNotBlank()) {
                statusMessage = res.message
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("کنترلر HY320", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(
                                text = statusMessage,
                                fontSize = 11.sp,
                                color = if (connected) Color(0xFF00E676) else Color(0xFF9CA3AF)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { checkPhoneUpdate() }) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = "آپدیت نرم‌افزار")
                        }
                        IconButton(
                            enabled = connected,
                            onClick = {
                                scope.launch {
                                    val res = client.send(RemoteCommand.ProbeSystem)
                                    probePayload = res?.payload?.ifBlank { res.message }
                                        ?: "پاسخی دریافت نشد"
                                }
                            }
                        ) {
                            Icon(Icons.Default.Info, contentDescription = "تشخیص فریمور")
                        }
                    }
                )

                // Connection bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = { ipInput = it },
                        placeholder = { Text("IP پروژکتور (مثلاً 192.168.1.50)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { connectTo(ipInput) }) {
                        Text(if (connected) "اتصال مجدد" else "اتصال")
                    }
                    IconButton(
                        enabled = !discovering,
                        onClick = {
                            scope.launch {
                                discovering = true
                                statusMessage = "در حال جستجوی HY320 در شبکه..."
                                val found = client.discoverProjectors()
                                discoveredList = found
                                discovering = false
                                if (found.size == 1) {
                                    connectTo(found.first().ip)
                                } else if (found.isEmpty()) {
                                    statusMessage = "پروژکتوری پیدا نشد؛ IP را دستی وارد کنید."
                                } else {
                                    statusMessage = "${found.size} پروژکتور پیدا شد"
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "جستجوی خودکار")
                    }
                }

                if (discoveredList.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        discoveredList.forEach { dev ->
                            AssistChip(
                                onClick = { connectTo(dev.ip) },
                                label = { Text("${dev.model} (${dev.ip})") }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.AspectRatio, contentDescription = null) },
                    label = { Text("تنظیم صفحه") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("تنظیمات پروژکتور") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Gamepad, contentDescription = null) },
                    label = { Text("ریموت و ماوس") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> KeystoneScreen(
                    state = keystoneState,
                    activeCorner = activeCorner,
                    gridVisible = gridVisible,
                    gridStyle = gridStyle,
                    profiles = profiles,
                    onStateChange = { newState, corner ->
                        keystoneState = newState
                        activeCorner = corner
                        val now = System.currentTimeMillis()
                        if (connected && now - lastSendTime >= 45L) {
                            lastSendTime = now
                            sendCommand(RemoteCommand.ApplyKeystone(newState), updateStatus = true)
                            if (gridVisible) {
                                sendCommand(RemoteCommand.SetGrid(true, gridStyle, corner, newState))
                            }
                        }
                    },
                    onToggleGrid = { show ->
                        gridVisible = show
                        if (connected) {
                            sendCommand(
                                RemoteCommand.SetGrid(show, gridStyle, activeCorner, keystoneState),
                                updateStatus = true
                            )
                        }
                    },
                    onGridStyleChange = { style ->
                        gridStyle = style
                        if (connected && gridVisible) {
                            sendCommand(RemoteCommand.SetGrid(true, style, activeCorner, keystoneState))
                        }
                    },
                    onSaveProfile = { name ->
                        profiles = storage.save(KeystoneProfile(name, keystoneState))
                    },
                    onApplyProfile = { profile ->
                        keystoneState = profile.state
                        if (connected) {
                            sendCommand(RemoteCommand.ApplyKeystone(profile.state), updateStatus = true)
                            if (gridVisible) {
                                sendCommand(RemoteCommand.SetGrid(true, gridStyle, activeCorner, profile.state))
                            }
                        }
                    },
                    onDeleteProfile = { name ->
                        profiles = storage.delete(name)
                    }
                )

                1 -> ProjectorSettingsScreen(
                    onFlipChange = { h, v ->
                        if (connected) sendCommand(RemoteCommand.SetKeystoneFlip(h, v), updateStatus = true)
                    },
                    onRotateChange = { mode ->
                        if (connected) sendCommand(RemoteCommand.SetKeystoneRotate(mode), updateStatus = true)
                    },
                    onKeystoneEnableChange = { enabled ->
                        if (connected) sendCommand(RemoteCommand.SetKeystoneEnable(enabled), updateStatus = true)
                    },
                    onPictureEnhanceChange = { item, value ->
                        val now = System.currentTimeMillis()
                        if (connected && now - lastSendTime >= 45L) {
                            lastSendTime = now
                            sendCommand(RemoteCommand.SetPictureEnhance(item, value))
                        }
                    },
                    onOpenSettingsPage = { page ->
                        if (connected) sendCommand(RemoteCommand.OpenSettingsPage(page), updateStatus = true)
                    }
                )

                2 -> RemoteScreen(
                    onSendKey = { code -> if (connected) sendCommand(RemoteCommand.SendKey(code)) },
                    onSendText = { txt -> if (connected) sendCommand(RemoteCommand.SendText(txt)) },
                    onMouseMove = { dx, dy -> if (connected) sendCommand(RemoteCommand.MouseMove(dx, dy)) },
                    onMouseClick = { if (connected) sendCommand(RemoteCommand.MouseClick) }
                )
            }
        }
    }

    probePayload?.let { info ->
        AlertDialog(
            onDismissRequest = { probePayload = null },
            title = { Text("اطلاعات فریمور HY320") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(info, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { probePayload = null }) {
                    Text("بستن")
                }
            }
        )
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { if (updateProgress < 0) showUpdateDialog = false },
            title = { Text("آپدیت نرم‌افزار (نسخه ${AppUpdater.getCurrentVersionName(context)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(updateStatusText, fontSize = 13.sp)
                    if (updateProgress in 0..100) {
                        LinearProgressIndicator(
                            progress = { updateProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("$updateProgress%", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                val url = availableDownloadUrl
                if (url != null && updateProgress < 0) {
                    Button(
                        onClick = {
                            updateProgress = 0
                            updateStatusText = "در حال دانلود نسخه $availableTag..."
                            scope.launch {
                                val dl = withContext(Dispatchers.IO) {
                                    AppUpdater.downloadAndInstall(context, url, "app-phone.apk") { pct ->
                                        updateProgress = pct
                                    }
                                }
                                updateProgress = -1
                                if (dl.isSuccess) {
                                    showUpdateDialog = false
                                } else {
                                    updateStatusText = dl.exceptionOrNull()?.message ?: "خطا در دانلود"
                                }
                            }
                        }
                    ) {
                        Text("دانلود و نصب")
                    }
                } else {
                    TextButton(
                        enabled = updateProgress < 0,
                        onClick = { showUpdateDialog = false }
                    ) {
                        Text("بستن")
                    }
                }
            }
        )
    }
}
