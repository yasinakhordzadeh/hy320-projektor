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

/**
 * Bridges commands from the phone to HY320's firmware/settings.
 * Attempts direct SystemProperties / Settings writes if permitted,
 * opens native projection settings on 1-tap, and probes firmware keys.
 */
object KeystoneBridge {

    private val candidatePackages = listOf(
        "com.softwinner.keystone",
        "com.allwinner.keystone",
        "com.softwinner.projection",
        "com.htc.projection",
        "com.magcubic.keystone",
        "com.android.tv.settings",
        "com.softwinner.tweak"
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
        // Fallback to Android Display Settings
        return runCatching {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Tries known Allwinner H713 / Android projector keystone properties.
     * On unrooted stock firmware without ADB/system signature, setprop will be denied,
     * which is reported back so the phone app can switch to ADB-over-WiFi or Guided mode.
     */
    @SuppressLint("PrivateApi")
    fun tryApplyDirectKeystone(state: KeystoneState): Pair<Boolean, String> {
        val props = mapOf(
            "persist.sys.keystone.tl.x" to state.tlX.toString(),
            "persist.sys.keystone.tl.y" to state.tlY.toString(),
            "persist.sys.keystone.tr.x" to state.trX.toString(),
            "persist.sys.keystone.tr.y" to state.trY.toString(),
            "persist.sys.keystone.bl.x" to state.blX.toString(),
            "persist.sys.keystone.bl.y" to state.blY.toString(),
            "persist.sys.keystone.br.x" to state.brX.toString(),
            "persist.sys.keystone.br.y" to state.brY.toString(),
            "persist.sys.display.zoom" to state.zoom.toString()
        )
        return try {
            val spClass = Class.forName("android.os.SystemProperties")
            val setMethod = spClass.getMethod("set", String::class.java, String::class.java)
            props.forEach { (k, v) -> setMethod.invoke(null, k, v) }
            true to "Direct system properties updated"
        } catch (t: Throwable) {
            false to "Direct write requires ADB/System permission (${t.cause?.message ?: t.message})"
        }
    }

    fun probeSystem(context: Context): String {
        val result = JSONObject()

        // 1. Probe relevant getprop entries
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

        // 2. Probe relevant installed packages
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

        return result.toString()
    }
}
