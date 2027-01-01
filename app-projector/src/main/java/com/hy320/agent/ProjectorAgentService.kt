package com.hy320.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import com.hy320.shared.AgentResponse
import com.hy320.shared.NetworkConfig
import com.hy320.shared.RemoteCommand
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

class ProjectorAgentService : Service() {

    companion object {
        private const val CHANNEL_ID = "hy320_agent_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_TOGGLE_LOCAL_GRID = "com.hy320.agent.TOGGLE_LOCAL_GRID"

        @Volatile
        var isRunning = false
            private set

        @Volatile
        var lastConnectedPhone: String? = null
            private set

        fun getLocalIpAddress(): String {
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val intf = interfaces.nextElement()
                    val addrs = intf.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            return addr.hostAddress ?: continue
                        }
                    }
                }
            }
            return "0.0.0.0"
        }
    }

    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var udpSocket: DatagramSocket? = null
    private var tcpServer: ServerSocket? = null
    private var windowManager: WindowManager? = null

    private var gridOverlay: CalibrationOverlayView? = null
    private var cursorView: CursorView? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private var cursorX = 400f
    private var cursorY = 300f
    private val hideCursorRunnable = Runnable { removeCursor() }
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        acquireWifiLock()
        startForegroundWithNotification()
        startUdpDiscoveryServer()
        startTcpControlServer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TOGGLE_LOCAL_GRID) {
            mainHandler.post {
                if (gridOverlay == null) {
                    showOrUpdateGrid(RemoteCommand.SetGrid(visible = true))
                } else {
                    hideGrid()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.post {
            hideGrid()
            removeCursor()
        }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        runCatching { udpSocket?.close() }
        runCatching { tcpServer?.close() }
        executor.shutdownNow()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "HY320Agent:WifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HY320 Projector Agent",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("HY320 Agent آماده اتصال")
            .setContentText("IP: ${getLocalIpAddress()}")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun startUdpDiscoveryServer() {
        executor.execute {
            runCatching {
                val socket = DatagramSocket(NetworkConfig.DISCOVERY_UDP_PORT)
                socket.broadcast = true
                udpSocket = socket
                val buffer = ByteArray(1024)
                while (!socket.isClosed) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val msg = String(packet.data, 0, packet.length).trim()
                    if (msg == NetworkConfig.DISCOVERY_MAGIC) {
                        val ip = getLocalIpAddress()
                        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                        val reply = "${NetworkConfig.DISCOVERY_REPLY_PREFIX}$model|$ip"
                        val replyBytes = reply.toByteArray()
                        val replyPacket = DatagramPacket(
                            replyBytes,
                            replyBytes.size,
                            packet.address,
                            packet.port
                        )
                        socket.send(replyPacket)
                    }
                }
            }
        }
    }

    private fun startTcpControlServer() {
        executor.execute {
            runCatching {
                val server = ServerSocket(NetworkConfig.CONTROL_TCP_PORT)
                tcpServer = server
                while (!server.isClosed) {
                    val client = server.accept()
                    lastConnectedPhone = client.inetAddress.hostAddress
                    executor.execute { handleClient(client) }
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val writer = PrintWriter(s.getOutputStream(), true)
            while (true) {
                val line = reader.readLine() ?: break
                val cmd = RemoteCommand.parse(line) ?: continue
                val response = processCommand(cmd)
                writer.println(response.toJsonString())
            }
        }
    }

    private fun processCommand(cmd: RemoteCommand): AgentResponse {
        val accEnabled = ProjectorAccessibilityService.instance != null
        val overlayEnabled = Settings.canDrawOverlays(this)
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

        return when (cmd) {
            is RemoteCommand.Ping -> AgentResponse(
                ok = true,
                type = "pong",
                message = "Connected",
                accessibilityEnabled = accEnabled,
                overlayEnabled = overlayEnabled,
                deviceModel = model
            )

            is RemoteCommand.SetGrid -> {
                if (!overlayEnabled) {
                    AgentResponse(
                        ok = false,
                        type = "set_grid",
                        message = "لطفاً مجوز نمایش روی صفحه (Overlay) را روی پروژکتور فعال کنید.",
                        accessibilityEnabled = accEnabled,
                        overlayEnabled = false,
                        deviceModel = model
                    )
                } else {
                    mainHandler.post {
                        if (cmd.visible) showOrUpdateGrid(cmd) else hideGrid()
                    }
                    AgentResponse(
                        ok = true,
                        type = "set_grid",
                        message = if (cmd.visible) "Grid shown" else "Grid hidden",
                        accessibilityEnabled = accEnabled,
                        overlayEnabled = true,
                        deviceModel = model
                    )
                }
            }

            is RemoteCommand.ApplyKeystone -> {
                val (ok, msg) = KeystoneBridge.tryApplyDirectKeystone(cmd.keystone)
                mainHandler.post {
                    gridOverlay?.let {
                        it.keystoneState = cmd.keystone
                    }
                }
                AgentResponse(
                    ok = ok,
                    type = "apply_keystone",
                    message = msg,
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.OpenKeystoneSettings -> {
                val opened = KeystoneBridge.openNativeKeystoneSettings(this)
                AgentResponse(
                    ok = opened,
                    type = "open_keystone_settings",
                    message = if (opened) "Opened display/keystone settings" else "Could not open settings",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.ProbeSystem -> {
                val payload = KeystoneBridge.probeSystem(this)
                AgentResponse(
                    ok = true,
                    type = "probe_system",
                    message = "System probed",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model,
                    payload = payload
                )
            }

            is RemoteCommand.ReadKeystone -> {
                val current = KeystoneBridge.readCurrentKeystone()
                AgentResponse(
                    ok = true,
                    type = "read_keystone",
                    message = "Keystone read",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model,
                    payload = current.toJson().toString()
                )
            }

            is RemoteCommand.SetKeystoneFlip -> {
                val (ok, msg) = KeystoneBridge.setKeystoneFlip(cmd.hFlip, cmd.vFlip)
                AgentResponse(ok = ok, type = "set_keystone_flip", message = msg,
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.SetKeystoneRotate -> {
                val (ok, msg) = KeystoneBridge.setKeystoneRotate(cmd.mode)
                AgentResponse(ok = ok, type = "set_keystone_rotate", message = msg,
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.SetKeystoneEnable -> {
                val (ok, msg) = KeystoneBridge.setKeystoneEnable(cmd.enabled)
                AgentResponse(ok = ok, type = "set_keystone_enable", message = msg,
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.SetPictureEnhance -> {
                val (ok, msg) = KeystoneBridge.setPictureEnhance(cmd.item, cmd.value)
                AgentResponse(ok = ok, type = "set_picture_enhance", message = msg,
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.OpenSettingsPage -> {
                val opened = KeystoneBridge.openSettingsPage(this, cmd.page)
                AgentResponse(ok = opened, type = "open_settings_page",
                    message = if (opened) "تنظیمات باز شد" else "صفحه پیدا نشد",
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.PlayVideoUrl -> {
                val ok = KeystoneBridge.playVideoUrl(this, cmd.url)
                AgentResponse(ok = ok, type = "play_video_url",
                    message = if (ok) "در حال پخش در پلیر پروژکتور ✅" else "خطا در باز کردن لینک",
                    accessibilityEnabled = accEnabled, overlayEnabled = overlayEnabled, deviceModel = model)
            }

            is RemoteCommand.SendKey -> {
                val ok = handleKey(cmd.keyCode)
                AgentResponse(
                    ok = ok,
                    type = "send_key",
                    message = if (ok) "Key sent" else "Accessibility service not enabled",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.SendText -> {
                val ok = ProjectorAccessibilityService.instance?.inputText(cmd.text) == true
                AgentResponse(
                    ok = ok,
                    type = "send_text",
                    message = if (ok) "Text sent" else "Focus an input field or enable Accessibility",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.MouseMove -> {
                mainHandler.post { moveCursor(cmd.dx, cmd.dy) }
                AgentResponse(
                    ok = true,
                    type = "mouse_move",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.MouseClick -> {
                val ok = ProjectorAccessibilityService.instance?.tapAt(cursorX, cursorY) == true
                AgentResponse(
                    ok = ok,
                    type = "mouse_click",
                    message = if (ok) "Clicked" else "سرویس Accessibility روی پروژکتور فعال نیست",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }

            is RemoteCommand.MouseScroll -> {
                val ok = ProjectorAccessibilityService.instance?.scrollAt(cursorX, cursorY, cmd.dy) == true
                AgentResponse(
                    ok = ok,
                    type = "mouse_scroll",
                    message = if (ok) "Scrolled" else "سرویس Accessibility روی پروژکتور فعال نیست",
                    accessibilityEnabled = accEnabled,
                    overlayEnabled = overlayEnabled,
                    deviceModel = model
                )
            }
        }
    }

    private fun handleKey(keyCode: Int): Boolean {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                true
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                true
            }
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                true
            }
            else -> ProjectorAccessibilityService.instance?.performKey(keyCode) == true
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun showOrUpdateGrid(cmd: RemoteCommand.SetGrid) {
        if (!Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return
        val existing = gridOverlay
        if (existing == null) {
            val view = CalibrationOverlayView(this).apply {
                gridStyle = cmd.style
                activeCorner = cmd.activeCorner
                keystoneState = cmd.keystone
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            runCatching {
                wm.addView(view, params)
                gridOverlay = view
            }
        } else {
            existing.gridStyle = cmd.style
            existing.activeCorner = cmd.activeCorner
            existing.keystoneState = cmd.keystone
        }
    }

    private fun hideGrid() {
        val view = gridOverlay ?: return
        gridOverlay = null
        runCatching { windowManager?.removeView(view) }
    }

    private fun moveCursor(dx: Float, dy: Float) {
        if (!Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        cursorX = (cursorX + dx).coerceIn(0f, dm.widthPixels.toFloat())
        cursorY = (cursorY + dy).coerceIn(0f, dm.heightPixels.toFloat())

        if (cursorView == null) {
            val view = CursorView(this)
            val params = WindowManager.LayoutParams(
                44,
                44,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = cursorX.toInt()
                y = cursorY.toInt()
            }
            runCatching {
                wm.addView(view, params)
                cursorView = view
                cursorParams = params
            }
        } else {
            cursorParams?.let { params ->
                params.x = cursorX.toInt()
                params.y = cursorY.toInt()
                runCatching { wm.updateViewLayout(cursorView, params) }
            }
        }

        mainHandler.removeCallbacks(hideCursorRunnable)
        mainHandler.postDelayed(hideCursorRunnable, 5000L)
    }

    private fun removeCursor() {
        val view = cursorView ?: return
        cursorView = null
        cursorParams = null
        runCatching { windowManager?.removeView(view) }
    }

    private class CursorView(context: Context) : View(context) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.FILL
        }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawCircle(cx, cy, 14f, fill)
            canvas.drawCircle(cx, cy, 14f, stroke)
        }
    }
}
