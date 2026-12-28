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

    fun openSettingsPage(context: Context, page: String): Boolean {
        val tvSettings = "com.android.tv.settings"
        val componentTarget = when (page) {
            "picture" -> "$tvSettings/.device.displaysound.aw_displaysound.PictureSettingsActivity"
            "focus" -> "$tvSettings/.device.displaysound.aw_displaysound.FocusSettingsActivity"
            "audio" -> "$tvSettings/.device.displaysound.aw_displaysound.audio.AudioSettingsActivity"
            "display" -> "$tvSettings/.device.displaysound.DisplaySoundActivity"
            "percent" -> "$tvSettings/.device.display.DisplayPercentageActivity"
            else -> null
        }

        if (componentTarget != null) {
            val parts = componentTarget.split("/")
            val comp = android.content.ComponentName(parts[0], parts[0] + parts[1])
            val ok = runCatching {
                val intent = Intent().apply {
                    component = comp
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }

        val action = when (page) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "display", "picture", "focus" -> Settings.ACTION_DISPLAY_SETTINGS
            "audio" -> Settings.ACTION_SOUND_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun readCurrentKeystone(): KeystoneState {
        val zh = (getProp("persist.display.keystone_zoom_h", "100.0").toFloatOrNull() ?: 100f)
            .roundToInt().coerceIn(50, 100)
        val zv = (getProp("persist.display.keystone_zoom_v", "100.0").toFloatOrNull() ?: 100f)
            .roundToInt().coerceIn(50, 100)
        return KeystoneState(
            tlX = kotlin.math.abs(getProp("persist.display.keystone_ltx", "0").toIntOrNull() ?: 0),
            tlY = kotlin.math.abs(getProp("persist.display.keystone_lty", "0").toIntOrNull() ?: 0),
            trX = kotlin.math.abs(getProp("persist.display.keystone_rtx", "0").toIntOrNull() ?: 0),
            trY = kotlin.math.abs(getProp("persist.display.keystone_rty", "0").toIntOrNull() ?: 0),
            blX = kotlin.math.abs(getProp("persist.display.keystone_lbx", "0").toIntOrNull() ?: 0),
            blY = kotlin.math.abs(getProp("persist.display.keystone_lby", "0").toIntOrNull() ?: 0),
            brX = kotlin.math.abs(getProp("persist.display.keystone_rbx", "0").toIntOrNull() ?: 0),
            brY = kotlin.math.abs(getProp("persist.display.keystone_rby", "0").toIntOrNull() ?: 0),
            zoom = zh,
            zoomH = zh,
            zoomV = zv
        )
    }

    /**
     * Calls vendor.display.config@1.0::IDisplayConfig.keystoneSetCoordinates (transact code 36)
     * directly via HwBinder reflection, with SystemProperties/su fallbacks.
     */
    @SuppressLint("PrivateApi")
    fun tryApplyDirectKeystone(state: KeystoneState): Pair<Boolean, String> {
        val hidlResult = tryCallIDisplayConfig(state)
        if (hidlResult.first) {
            return hidlResult
        }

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

        // Fallback: su 0 setprop
        val cmd = props.entries.joinToString("; ") { (k, v) -> "setprop $k $v" } +
            "; service call SurfaceFlinger 1006"
        val suOk = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("/system/xbin/su", "0", "sh", "-c", cmd))
            p.waitFor() == 0
        }.getOrDefault(false)

        if (suOk && getProp("persist.display.keystone_ltx") == state.tlX.toString()) {
            return true to "کیستون با دسترسی سیستمی اعمال شد ✅"
        }

        return false to "خطای HIDL: ${hidlResult.second}"
    }

    @SuppressLint("PrivateApi")
    private fun getScreenSize(): Pair<Int, Int> {
        val raw = getProp("persist.vendor.disp.screensize", "1280x720")
        val parts = raw.split("x")
        val w = parts.getOrNull(0)?.toIntOrNull() ?: 1280
        val h = parts.getOrNull(1)?.toIntOrNull() ?: 720
        return w.coerceAtLeast(640) to h.coerceAtLeast(360)
    }

    @SuppressLint("PrivateApi")
    private fun tryCallIDisplayConfig(state: KeystoneState): Pair<Boolean, String> {
        return try {
            val hwBinderClass = Class.forName("android.os.HwBinder")
            val getService = hwBinderClass.getMethod("getService", String::class.java, String::class.java)
            val remote = getService.invoke(null, "vendor.display.config@1.0::IDisplayConfig", "default")
                ?: return false to "IDisplayConfig service is null"

            val hwParcelClass = Class.forName("android.os.HwParcel")
            val hwBlobClass = Class.forName("android.os.HwBlob")
            val req = hwParcelClass.getConstructor().newInstance()
            val reply = hwParcelClass.getConstructor().newInstance()

            try {
                hwParcelClass.getMethod("writeInterfaceToken", String::class.java)
                    .invoke(req, "vendor.display.config@1.0::IDisplayConfig")
                val writeFloat = hwParcelClass.getMethod("writeFloat", Float::class.javaPrimitiveType)
                val zh = state.zoomH.coerceIn(50, 100).toFloat()
                val zv = state.zoomV.coerceIn(50, 100).toFloat()
                writeFloat.invoke(req, zh)
                writeFloat.invoke(req, zv)

                val (w, h) = getScreenSize()
                val maxInsetX = (w * 0.35f).toInt()
                val maxInsetY = (h * 0.35f).toInt()

                val tlX = kotlin.math.abs(state.tlX).coerceIn(0, maxInsetX)
                val tlY = kotlin.math.abs(state.tlY).coerceIn(0, maxInsetY)
                val trX = w - kotlin.math.abs(state.trX).coerceIn(0, maxInsetX)
                val trY = kotlin.math.abs(state.trY).coerceIn(0, maxInsetY)
                val blX = kotlin.math.abs(state.blX).coerceIn(0, maxInsetX)
                val blY = h - kotlin.math.abs(state.blY).coerceIn(0, maxInsetY)
                val brX = w - kotlin.math.abs(state.brX).coerceIn(0, maxInsetX)
                val brY = h - kotlin.math.abs(state.brY).coerceIn(0, maxInsetY)

                val blobCtor = hwBlobClass.getConstructor(Int::class.javaPrimitiveType)
                val putInt32 = hwBlobClass.getMethod(
                    "putInt32",
                    Long::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                )
                val writeBuffer = hwParcelClass.getMethod("writeBuffer", hwBlobClass)

                fun writePoint(x: Int, y: Int) {
                    val blob = blobCtor.newInstance(8)
                    putInt32.invoke(blob, 0L, x)
                    putInt32.invoke(blob, 4L, y)
                    writeBuffer.invoke(req, blob)
                }

                writePoint(tlX, tlY)
                writePoint(trX, trY)
                writePoint(blX, blY)
                writePoint(brX, brY)

                val iHwBinderClass = Class.forName("android.os.IHwBinder")
                val transact = iHwBinderClass.getMethod(
                    "transact",
                    Int::class.javaPrimitiveType,
                    hwParcelClass,
                    hwParcelClass,
                    Int::class.javaPrimitiveType
                )
                transact.invoke(remote, 36, req, reply, 0)
                hwParcelClass.getMethod("verifySuccess").invoke(reply)
                val ret = hwParcelClass.getMethod("readInt32").invoke(reply) as Int
                if (ret == 0) {
                    true to "کیستون مستقیم اعمال شد ✅"
                } else {
                    false to "IDisplayConfig returned $ret"
                }
            } finally {
                runCatching { hwParcelClass.getMethod("releaseTemporaryStorage").invoke(req) }
                runCatching { hwParcelClass.getMethod("release").invoke(reply) }
            }
        } catch (t: Throwable) {
            false to (t.cause?.message ?: t.message ?: "HwBinder error")
        }
    }

    fun setKeystoneEnable(enabled: Boolean): Pair<Boolean, String> =
        transactSimple(35, "KeystoneEnable") { req, hwParcelClass ->
            hwParcelClass.getMethod("writeBool", Boolean::class.javaPrimitiveType).invoke(req, enabled)
        }

    fun setKeystoneRotate(mode: Int): Pair<Boolean, String> =
        transactSimple(37, "KeystoneRotate") { req, hwParcelClass ->
            val writeInt = hwParcelClass.getMethod("writeInt32", Int::class.javaPrimitiveType)
            writeInt.invoke(req, 0) // display 0
            writeInt.invoke(req, mode.coerceIn(0, 3))
        }

    fun setKeystoneFlip(hFlip: Boolean, vFlip: Boolean): Pair<Boolean, String> =
        transactSimple(38, "KeystoneFlip") { req, hwParcelClass ->
            val writeBool = hwParcelClass.getMethod("writeBool", Boolean::class.javaPrimitiveType)
            writeBool.invoke(req, hFlip)
            writeBool.invoke(req, vFlip)
        }

    fun setPictureEnhance(item: Int, value: Int): Pair<Boolean, String> =
        transactSimple(23, "PictureEnhance") { req, hwParcelClass ->
            val writeInt = hwParcelClass.getMethod("writeInt32", Int::class.javaPrimitiveType)
            writeInt.invoke(req, 0) // display 0
            writeInt.invoke(req, item)
            writeInt.invoke(req, value.coerceIn(0, 100))
        }

    @SuppressLint("PrivateApi")
    private fun transactSimple(
        txCode: Int,
        label: String,
        writeArgs: (Any, Class<*>) -> Unit
    ): Pair<Boolean, String> {
        return try {
            val hwBinderClass = Class.forName("android.os.HwBinder")
            val getService = hwBinderClass.getMethod("getService", String::class.java, String::class.java)
            val remote = getService.invoke(null, "vendor.display.config@1.0::IDisplayConfig", "default")
                ?: return false to "$label: service is null"

            val hwParcelClass = Class.forName("android.os.HwParcel")
            val req = hwParcelClass.getConstructor().newInstance()
            val reply = hwParcelClass.getConstructor().newInstance()
            try {
                hwParcelClass.getMethod("writeInterfaceToken", String::class.java)
                    .invoke(req, "vendor.display.config@1.0::IDisplayConfig")
                writeArgs(req, hwParcelClass)

                val iHwBinderClass = Class.forName("android.os.IHwBinder")
                iHwBinderClass.getMethod(
                    "transact",
                    Int::class.javaPrimitiveType,
                    hwParcelClass,
                    hwParcelClass,
                    Int::class.javaPrimitiveType
                ).invoke(remote, txCode, req, reply, 0)

                hwParcelClass.getMethod("verifySuccess").invoke(reply)
                val ret = hwParcelClass.getMethod("readInt32").invoke(reply) as Int
                if (ret == 0) true to "$label اعمال شد ✅" else false to "$label returned $ret"
            } finally {
                runCatching { hwParcelClass.getMethod("releaseTemporaryStorage").invoke(req) }
                runCatching { hwParcelClass.getMethod("release").invoke(reply) }
            }
        } catch (t: Throwable) {
            false to (t.cause?.message ?: t.message ?: "$label error")
        }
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
