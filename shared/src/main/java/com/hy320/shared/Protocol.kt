package com.hy320.shared

import org.json.JSONObject

object NetworkConfig {
    const val DISCOVERY_UDP_PORT = 45677
    const val CONTROL_TCP_PORT = 45678
    const val DISCOVERY_MAGIC = "HY320_DISCOVER_V1"
    const val DISCOVERY_REPLY_PREFIX = "HY320_AGENT_V1|"
}

enum class Corner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

enum class GridStyle {
    STANDARD_16_9,
    CROSSHAIR_LEVEL,
    DENSE_GRID
}

data class KeystoneState(
    val tlX: Int = 0,
    val tlY: Int = 0,
    val trX: Int = 0,
    val trY: Int = 0,
    val blX: Int = 0,
    val blY: Int = 0,
    val brX: Int = 0,
    val brY: Int = 0,
    val zoom: Int = 100,
    val zoomH: Int = zoom,
    val zoomV: Int = zoom,
    val tiltH: Int = 0,
    val tiltV: Int = 0
) {
    fun effectiveTlX(): Int = (tlX + if (tiltV < 0) -tiltV else 0).coerceIn(0, 350)
    fun effectiveTlY(): Int = (tlY + if (tiltH < 0) -tiltH else 0).coerceIn(0, 260)
    fun effectiveTrX(): Int = (trX + if (tiltV < 0) -tiltV else 0).coerceIn(0, 350)
    fun effectiveTrY(): Int = (trY + if (tiltH > 0) tiltH else 0).coerceIn(0, 260)
    fun effectiveBlX(): Int = (blX + if (tiltV > 0) tiltV else 0).coerceIn(0, 350)
    fun effectiveBlY(): Int = (blY + if (tiltH < 0) -tiltH else 0).coerceIn(0, 260)
    fun effectiveBrX(): Int = (brX + if (tiltV > 0) tiltV else 0).coerceIn(0, 350)
    fun effectiveBrY(): Int = (brY + if (tiltH > 0) tiltH else 0).coerceIn(0, 260)

    fun toJson(): JSONObject = JSONObject().apply {
        put("tlX", tlX)
        put("tlY", tlY)
        put("trX", trX)
        put("trY", trY)
        put("blX", blX)
        put("blY", blY)
        put("brX", brX)
        put("brY", brY)
        put("zoom", zoom)
        put("zoomH", zoomH)
        put("zoomV", zoomV)
        put("tiltH", tiltH)
        put("tiltV", tiltV)
    }

    companion object {
        fun fromJson(json: JSONObject): KeystoneState {
            val z = json.optInt("zoom", 100)
            return KeystoneState(
                tlX = json.optInt("tlX", 0),
                tlY = json.optInt("tlY", 0),
                trX = json.optInt("trX", 0),
                trY = json.optInt("trY", 0),
                blX = json.optInt("blX", 0),
                blY = json.optInt("blY", 0),
                brX = json.optInt("brX", 0),
                brY = json.optInt("brY", 0),
                zoom = z,
                zoomH = json.optInt("zoomH", z),
                zoomV = json.optInt("zoomV", z),
                tiltH = json.optInt("tiltH", 0),
                tiltV = json.optInt("tiltV", 0)
            )
        }
    }
}

sealed class RemoteCommand {
    abstract fun toJsonString(): String

    data object Ping : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "ping")
        }.toString()
    }

    data class SetGrid(
        val visible: Boolean,
        val style: GridStyle = GridStyle.STANDARD_16_9,
        val activeCorner: Corner? = null,
        val keystone: KeystoneState = KeystoneState()
    ) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "set_grid")
            put("visible", visible)
            put("style", style.name)
            put("activeCorner", activeCorner?.name ?: "")
            put("keystone", keystone.toJson())
        }.toString()
    }

    data class ApplyKeystone(
        val keystone: KeystoneState
    ) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "apply_keystone")
            put("keystone", keystone.toJson())
        }.toString()
    }

    data object OpenKeystoneSettings : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "open_keystone_settings")
        }.toString()
    }

    data object ProbeSystem : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "probe_system")
        }.toString()
    }

    data object ReadKeystone : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "read_keystone")
        }.toString()
    }

    data class SetKeystoneFlip(val hFlip: Boolean, val vFlip: Boolean) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "set_keystone_flip")
            put("hFlip", hFlip)
            put("vFlip", vFlip)
        }.toString()
    }

    data class SetKeystoneRotate(val mode: Int) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "set_keystone_rotate")
            put("mode", mode)
        }.toString()
    }

    data class SetKeystoneEnable(val enabled: Boolean) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "set_keystone_enable")
            put("enabled", enabled)
        }.toString()
    }

    data class SetPictureEnhance(val item: Int, val value: Int) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "set_picture_enhance")
            put("item", item)
            put("value", value)
        }.toString()
    }

    data class OpenSettingsPage(val page: String) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "open_settings_page")
            put("page", page)
        }.toString()
    }

    data class PlayVideoUrl(val url: String) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "play_video_url")
            put("url", url)
        }.toString()
    }

    data class SendKey(val keyCode: Int) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "send_key")
            put("keyCode", keyCode)
        }.toString()
    }

    data class SendText(val text: String) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "send_text")
            put("text", text)
        }.toString()
    }

    data class MouseMove(val dx: Float, val dy: Float) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "mouse_move")
            put("dx", dx.toDouble())
            put("dy", dy.toDouble())
        }.toString()
    }

    data object MouseClick : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "mouse_click")
        }.toString()
    }

    data class MouseScroll(val dy: Float) : RemoteCommand() {
        override fun toJsonString(): String = JSONObject().apply {
            put("type", "mouse_scroll")
            put("dy", dy.toDouble())
        }.toString()
    }

    companion object {
        fun parse(line: String): RemoteCommand? {
            val json = runCatching { JSONObject(line) }.getOrNull() ?: return null
            return when (json.optString("type")) {
                "ping" -> Ping
                "set_grid" -> SetGrid(
                    visible = json.optBoolean("visible", false),
                    style = runCatching {
                        GridStyle.valueOf(json.optString("style", GridStyle.STANDARD_16_9.name))
                    }.getOrDefault(GridStyle.STANDARD_16_9),
                    activeCorner = json.optString("activeCorner", "").takeIf { it.isNotEmpty() }?.let {
                        runCatching { Corner.valueOf(it) }.getOrNull()
                    },
                    keystone = json.optJSONObject("keystone")?.let { KeystoneState.fromJson(it) }
                        ?: KeystoneState()
                )
                "apply_keystone" -> ApplyKeystone(
                    keystone = json.optJSONObject("keystone")?.let { KeystoneState.fromJson(it) }
                        ?: KeystoneState()
                )
                "open_keystone_settings" -> OpenKeystoneSettings
                "probe_system" -> ProbeSystem
                "read_keystone" -> ReadKeystone
                "set_keystone_flip" -> SetKeystoneFlip(
                    hFlip = json.optBoolean("hFlip", false),
                    vFlip = json.optBoolean("vFlip", false)
                )
                "set_keystone_rotate" -> SetKeystoneRotate(json.optInt("mode", 0))
                "set_keystone_enable" -> SetKeystoneEnable(json.optBoolean("enabled", true))
                "set_picture_enhance" -> SetPictureEnhance(
                    item = json.optInt("item", 0),
                    value = json.optInt("value", 50)
                )
                "open_settings_page" -> OpenSettingsPage(json.optString("page", "display"))
                "play_video_url" -> PlayVideoUrl(json.optString("url", ""))
                "send_key" -> SendKey(json.optInt("keyCode", 0))
                "send_text" -> SendText(json.optString("text", ""))
                "mouse_move" -> MouseMove(
                    dx = json.optDouble("dx", 0.0).toFloat(),
                    dy = json.optDouble("dy", 0.0).toFloat()
                )
                "mouse_click" -> MouseClick
                "mouse_scroll" -> MouseScroll(json.optDouble("dy", 0.0).toFloat())
                else -> null
            }
        }
    }
}

data class AgentResponse(
    val ok: Boolean,
    val type: String,
    val message: String = "",
    val accessibilityEnabled: Boolean = false,
    val overlayEnabled: Boolean = false,
    val deviceModel: String = "",
    val payload: String = ""
) {
    fun toJsonString(): String = JSONObject().apply {
        put("ok", ok)
        put("type", type)
        put("message", message)
        put("accessibilityEnabled", accessibilityEnabled)
        put("overlayEnabled", overlayEnabled)
        put("deviceModel", deviceModel)
        put("payload", payload)
    }.toString()

    companion object {
        fun parse(line: String): AgentResponse? {
            val json = runCatching { JSONObject(line) }.getOrNull() ?: return null
            return AgentResponse(
                ok = json.optBoolean("ok", false),
                type = json.optString("type", ""),
                message = json.optString("message", ""),
                accessibilityEnabled = json.optBoolean("accessibilityEnabled", false),
                overlayEnabled = json.optBoolean("overlayEnabled", false),
                deviceModel = json.optString("deviceModel", ""),
                payload = json.optString("payload", "")
            )
        }
    }
}
