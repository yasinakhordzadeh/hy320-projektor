package com.hy320.agent

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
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

    private lateinit var ipText: TextView
    private lateinit var badgeOverlay: TextView
    private lateinit var badgeAcc: TextView
    private lateinit var badgeBattery: TextView
    private lateinit var overlayBtn: Button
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
            setPadding(40, 24, 40, 24)
        }

        // Header Card
        val headerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardDrawable()
            setPadding(28, 20, 28, 20)
            layoutParams = LinearLayout.LayoutParams(820, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 16
            }
        }

        val title = TextView(this).apply {
            text = "HY320 Projector Agent"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
        }

        ipText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 12)
        }

        val badgesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        badgeOverlay = createBadge()
        badgeAcc = createBadge()
        badgeBattery = createBadge()
        badgesRow.addView(badgeOverlay)
        badgesRow.addView(badgeAcc)
        badgesRow.addView(badgeBattery)

        headerCard.addView(title)
        headerCard.addView(ipText)
        headerCard.addView(badgesRow)

        // Primary Row: Update + Test Grid
        val primaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(820, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 12
            }
        }

        updateBtn = createButton("آپدیت نرم‌افزار (${AppUpdater.getCurrentVersionName(this)})", isPrimary = true) {
            checkAndInstallUpdate()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
        }

        val testGridBtn = createButton("نمایش / مخفی گرید تراز") {
            val intent = Intent(this, ProjectorAgentService::class.java).apply {
                action = ProjectorAgentService.ACTION_TOGGLE_LOCAL_GRID
            }
            startService(intent)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
        }

        primaryRow.addView(updateBtn)
        primaryRow.addView(testGridBtn)

        // Setup Section Label
        val setupLabel = TextView(this).apply {
            text = "تنظیمات اولیه و سیستمی"
            textSize = 13f
            setTextColor(Color.parseColor("#9CA3AF"))
            setPadding(0, 6, 0, 8)
        }

        // Setup Grid Row 1: Overlay + Accessibility
        val setupRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(820, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            }
        }

        overlayBtn = createButton("۱. مجوز نمایش روی صفحه") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
        }

        val accBtn = createButton("۲. سرویس کنترل (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
        }

        setupRow1.addView(overlayBtn)
        setupRow1.addView(accBtn)

        // Setup Grid Row 2: Battery + Hidden Android Settings
        val setupRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(820, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val batteryBtn = createButton("۳. فعال ماندن در پس‌زمینه") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                    )
                }.onFailure {
                    runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 8
            }
        }

        val devSettingsBtn = createButton("تنظیمات مخفی اندروید") {
            val openedDev = runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                true
            }.getOrDefault(false)
            if (!openedDev) {
                runCatching { startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
                    .onFailure { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) } }
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 8
            }
        }

        setupRow2.addView(batteryBtn)
        setupRow2.addView(devSettingsBtn)

        root.addView(headerCard)
        root.addView(primaryRow)
        root.addView(setupLabel)
        root.addView(setupRow1)
        root.addView(setupRow2)
        scroll.addView(root)
        setContentView(scroll)

        updateBtn.requestFocus()
        startAgentService()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        bgExecutor.shutdownNow()
        super.onDestroy()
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
        val batteryOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        } else true
        val phone = ProjectorAgentService.lastConnectedPhone ?: "در انتظار اتصال"

        ipText.text = "IP: $ip   •   $phone"
        updateBadge(badgeOverlay, "Overlay", overlayOk)
        updateBadge(badgeAcc, "کنترل", accOk)
        updateBadge(badgeBattery, "پس‌زمینه", batteryOk)

        overlayBtn.alpha = if (overlayOk) 0.55f else 1f
    }

    private fun checkAndInstallUpdate() {
        updateBtn.isEnabled = false
        updateBtn.text = "در حال بررسی..."
        bgExecutor.execute {
            when (val res = AppUpdater.checkForUpdate(this, "app-projector.apk")) {
                is UpdateCheckResult.UpToDate -> runOnUiThread {
                    updateBtn.isEnabled = true
                    updateBtn.text = "به‌روز است (${res.currentVersion}) ✅"
                }
                is UpdateCheckResult.Error -> runOnUiThread {
                    updateBtn.isEnabled = true
                    updateBtn.text = res.message
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    runOnUiThread { updateBtn.text = "دانلود ${res.release.tagName}..." }
                    val dl = AppUpdater.downloadAndInstall(
                        this,
                        res.release.downloadUrl,
                        "app-projector.apk"
                    ) { pct ->
                        runOnUiThread { updateBtn.text = "دانلود ${res.release.tagName} ($pct%)" }
                    }
                    runOnUiThread {
                        updateBtn.isEnabled = true
                        updateBtn.text = if (dl.isSuccess) {
                            "نصبگر باز شد"
                        } else {
                            dl.exceptionOrNull()?.message ?: "خطا در دانلود"
                        }
                    }
                }
            }
        }
    }

    private fun createBadge(): TextView {
        return TextView(this).apply {
            textSize = 12f
            setPadding(16, 6, 16, 6)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(6, 0, 6, 0)
            }
        }
    }

    private fun updateBadge(view: TextView, label: String, ok: Boolean) {
        view.text = "$label ${if (ok) "✅" else "❌"}"
        view.setTextColor(if (ok) Color.parseColor("#00E676") else Color.parseColor("#F87171"))
        view.background = GradientDrawable().apply {
            cornerRadius = 20f
            setColor(if (ok) Color.parseColor("#112A24") else Color.parseColor("#2A1519"))
            setStroke(2, if (ok) Color.parseColor("#00E676") else Color.parseColor("#EF4444"))
        }
    }

    private fun cardDrawable(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = 22f
        setColor(Color.parseColor("#161B22"))
        setStroke(2, Color.parseColor("#30363D"))
    }

    private fun buttonSelector(isPrimary: Boolean): StateListDrawable {
        val focused = GradientDrawable().apply {
            cornerRadius = 18f
            setColor(Color.parseColor("#13334C"))
            setStroke(5, Color.parseColor("#00E5FF"))
        }
        val normal = GradientDrawable().apply {
            cornerRadius = 18f
            setColor(if (isPrimary) Color.parseColor("#0F293A") else Color.parseColor("#1F2937"))
            setStroke(2, if (isPrimary) Color.parseColor("#0284C7") else Color.parseColor("#374151"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(android.R.attr.state_selected), focused)
            addState(intArrayOf(), normal)
        }
    }

    private fun createButton(label: String, isPrimary: Boolean = false, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = buttonSelector(isPrimary)
            isFocusable = true
            isFocusableInTouchMode = false
            setPadding(18, 16, 18, 16)
            setOnClickListener { onClick() }
        }
    }
}
