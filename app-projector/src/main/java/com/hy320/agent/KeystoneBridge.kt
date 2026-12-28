package com.hy320.agent

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import com.hy320.shared.KeystoneState
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.roundToInt

/**
 * Bridges commands from the phone to HY320 (Allwinner H723 Android 14) firmware.
 * Uses the exact persist.display.keystone_* properties discovered on the device.
 */
object KeystoneBridge {

    private val candidatePackages = listOf(
        "com.softwinner.settingsassist",
        "com.softwinner.settingssetup",
        "com.softwinner.keystone",
        "com.allwinner.keystone",
        "com.android.tv.settings"
    )

    fun openNativeKeystoneSettings(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in candidatePackages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching {
                    context.startActivity(launchIntent)
                    return true
                }
            }
        }
        return runCatching {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    @SuppressLint("PrivateApi")
    private fun getProp(key: String, default: String = "0"): String {
        return runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, default) as? String)?.ifBlank { default } ?: default
        }.getOrDefault(default)
    }

    fun readCurrentKeystone(): KeystoneState {
        val zoomFloat = getProp("persist.display.keystone_zoom_h", "100.0").toFloatOrNull() ?: 100f
        return KeystoneState(
            tlX = getProp("persist.display.keystone_ltx", "0").toIntOrNull() ?: 0,
            tlY = getProp("persist.display.keystone_lty", "0").toIntOrNull() ?: 0,
            trX = getProp("persist.display.keystone_rtx", "0").toIntOrNull() ?: 0,
            trY = getProp("persist.display.keystone_rty", "0").toIntOrNull() ?: 0,
            blX = getProp("persist.display.keystone_lbx", "0").toIntOrNull() ?: 0,
            blY = getProp("persist.display.keystone_lby", "0").toIntOrNull() ?: 0,
            brX = getProp("persist.display.keystone_rbx", "0").toIntOrNull() ?: 0,
            brY = getProp("persist.display.keystone_rby", "0").toIntOrNull() ?: 0,
            zoom = zoomFloat.roundToInt().coerceIn(50, 100)
        )
    }

    /**
     * Writes Allwinner H723 persist.display.keystone_* properties.
     * Tries SystemProperties.set first, then su -c setprop if available on userdebug.
     */
    @SuppressLint("PrivateApi")
    fun tryApplyDirectKeystone(state: KeystoneState): Pair<Boolean, String> {
        val zoomStr = String.format(java.util.Locale.US, "%.1f", state.zoom.toFloat())
        val props = mapOf(
            "persist.display.keystone_ltx" to state.tlX.toString(),
            "persist.display.keystone_lty" to state.tlY.toString(),
            "persist.display.keystone_rtx" to state.trX.toString(),
            "persist.display.keystone_rty" to state.trY.toString(),
            "persist.display.keystone_lbx" to state.blX.toString(),
            "persist.display.keystone_lby" to state.blY.toString(),
            "persist.display.keystone_rbx" to state.brX.toString(),
            "persist.display.keystone_rby" to state.brY.toString(),
            "persist.display.keystone_zoom_h" to zoomStr,
            "persist.display.keystone_zoom_v" to zoomStr
        )

        // 1. Try direct SystemProperties.set
        val directOk = runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val setMethod = spClass.getMethod("set", String::class.java, String::class.java)
            props.forEach { (k, v) -> setMethod.invoke(null, k, v) }
            true
        }.getOrDefault(false)

        if (directOk && getProp("persist.display.keystone_ltx") == state.tlX.toString()) {
            // Trigger SurfaceFlinger / hwcomposer refresh if possible
            runCatching { Runtime.getRuntime().exec(arrayOf("sh", "-c", "service call SurfaceFlinger 1006")) }
            return true to "کیستون مستقیم اعمال شد ✅"
        }

        // 2. Try su -c setprop (available on many userdebug H723 builds)
        val cmd = props.entries.joinToString("; ") { (k, v) -> "setprop $k $v" } +
            "; service call SurfaceFlinger 1006"
        val suOk = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            p.waitFor() == 0
        }.getOrDefault(false)

        if (suOk && getProp("persist.display.keystone_ltx") == state.tlX.toString()) {
            return true to "کیستون با دسترسی سیستمی اعمال شد ✅"
        }

        return false to "فریمور اندروید ۱۴ اجازه تغییر مستقیم persist.display.keystone_* را بدون ADB/Root نداد."
    }

    fun probeSystem(context: Context): String {
        val result = JSONObject()

        val propsObj = JSONObject()
        runCatching {
            val process = Runtime.getRuntime().exec("getprop")
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.lineSequence().forEach { line ->
                    val lower = line.lowercase()
                    if (lower.contains("keystone") ||
                        lower.contains("project") ||
                        lower.contains("hwc") ||
                        lower.contains("disp") ||
                        lower.contains("zoom") ||
                        lower.contains("allwinner") ||
                        lower.contains("softwinner")
                    ) {
                        val parts = line.split("]: [")
                        if (parts.size == 2) {
                            val k = parts[0].removePrefix("[")
                            val v = parts[1].removeSuffix("]")
                            propsObj.put(k, v)
                        }
                    }
                }
            }
        }
        result.put("properties", propsObj)

        val pkgsArr = JSONArray()
        runCatching {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            apps.map { it.packageName }
                .filter { pkg ->
                    val l = pkg.lowercase()
                    l.contains("keystone") ||
                        l.contains("project") ||
                        l.contains("softwinner") ||
                        l.contains("allwinner") ||
                        l.contains("display") ||
                        l.contains("setting")
                }
                .sorted()
                .forEach { pkgsArr.put(it) }
        }
        result.put("packages", pkgsArr)

        // Probe projection/keystone activities in system settings packages
        val actsArr = JSONArray()
        val inspectPkgs = listOf(
            "com.softwinner.settingsassist",
            "com.softwinner.settingssetup",
            "com.android.tv.settings"
        )
        runCatching {
            val pm = context.packageManager
            for (pkg in inspectPkgs) {
                @Suppress("DEPRECATION")
                val info = runCatching { pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES) }.getOrNull()
                info?.activities?.forEach { act ->
                    val name = act.name
                    val l = name.lowercase()
                    if (l.contains("keystone") || l.contains("project") || l.contains("zoom") || l.contains("display") || l.contains("dev")) {
                        actsArr.put("$pkg/$name (exported=${act.exported})")
                    }
                }
            }
        }
        result.put("activities", actsArr)

        return result.toString()
    }
}
