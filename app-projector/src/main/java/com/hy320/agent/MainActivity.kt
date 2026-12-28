package com.hy320.agent

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.hy320.shared.AppUpdater
import com.hy320.shared.UpdateCheckResult
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var overlayBtn: Button
    private lateinit var accBtn: Button
    private lateinit var updateBtn: Button
    private val bgExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0D1117"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0D1117"))
            setPadding(36, 24, 36, 24)
        }

        val title = TextView(this).apply {
            text = "HY320 Projector Agent"
            textSize = 22f
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 14)
        }

        overlayBtn = createButton("۱. فعال‌سازی مجوز نمایش روی صفحه (Overlay)") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        accBtn = createButton("۲. فعال‌سازی سرویس کنترل (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        val testGridBtn = createButton("تست نمایش / مخفی‌سازی گرید تراز") {
            val intent = Intent(this, ProjectorAgentService::class.java).apply {
                action = ProjectorAgentService.ACTION_TOGGLE_LOCAL_GRID
            }
            startService(intent)
        }

        val devSettingsBtn = createButton("باز کردن تنظیمات مخفی اندروید (About / Developer)") {
            val openedDev = runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                true
            }.getOrDefault(false)
            if (!openedDev) {
                runCatching { startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
                    .onFailure {
                        runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }
            }
        }

        val batteryBtn = createButton("۳. جلوگیری از بسته شدن اپ در پس‌زمینه (Battery)") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }.onFailure {
                    runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            }
        }

        updateBtn = createButton("آپدیت نرم‌افزار (نسخه ${AppUpdater.getCurrentVersionName(this)})") {
            checkAndInstallUpdate()
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(updateBtn)
        root.addView(overlayBtn)
        root.addView(accBtn)
        root.addView(batteryBtn)
        root.addView(testGridBtn)
        root.addView(devSettingsBtn)
        scroll.addView(root)
        setContentView(scroll)

        startAgentService()
    }

    override fun onDestroy() {
        bgExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun checkAndInstallUpdate() {
        updateBtn.isEnabled = false
        updateBtn.text = "در حال بررسی نسخه جدید..."
        bgExecutor.execute {
            when (val res = AppUpdater.checkForUpdate(this, "app-projector.apk")) {
                is UpdateCheckResult.UpToDate -> runOnUiThread {
                    updateBtn.isEnabled = true
                    updateBtn.text = "آپدیت نرم‌افزار (به‌روز است: ${res.currentVersion} ✅)"
                }
                is UpdateCheckResult.Error -> runOnUiThread {
                    updateBtn.isEnabled = true
                    updateBtn.text = res.message
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    runOnUiThread {
                        updateBtn.text = "در حال دانلود ${res.release.tagName}..."
                    }
                    val dl = AppUpdater.downloadAndInstall(
                        this,
                        res.release.downloadUrl,
                        "app-projector.apk"
                    ) { pct ->
                        runOnUiThread {
                            updateBtn.text = "در حال دانلود ${res.release.tagName}... ($pct%)"
                        }
                    }
                    runOnUiThread {
                        updateBtn.isEnabled = true
                        updateBtn.text = if (dl.isSuccess) {
                            "نصبگر باز شد؛ دکمه Install را بزنید"
                        } else {
                            dl.exceptionOrNull()?.message ?: "خطا در دانلود"
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun startAgentService() {
        val intent = Intent(this, ProjectorAgentService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun refreshStatus() {
        val ip = ProjectorAgentService.getLocalIpAddress()
        val overlayOk = Settings.canDrawOverlays(this)
        val accOk = ProjectorAccessibilityService.instance != null
        val phone = ProjectorAgentService.lastConnectedPhone ?: "در انتظار اتصال گوشی..."

        statusText.text = buildString {
            appendLine("مدل: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("آی‌پی پروژکتور: $ip")
            appendLine("مجوز Overlay: ${if (overlayOk) "فعال ✅" else "غیرفعال ❌"}")
            appendLine("سرویس کنترل: ${if (accOk) "فعال ✅" else "غیرفعال ❌"}")
            append("آخرین اتصال: $phone")
        }

        overlayBtn.isEnabled = !overlayOk
        overlayBtn.alpha = if (overlayOk) 0.5f else 1f
    }

    private fun createButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1F2937"))
            isFocusable = true
            isFocusableInTouchMode = false
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 6, 0, 6)
                width = 720
            }
            layoutParams = lp
            setPadding(20, 12, 20, 12)
            setOnClickListener { onClick() }
        }
    }
}
