package com.hy320.controller

import android.content.Context
import com.hy320.shared.KeystoneState
import org.json.JSONArray
import org.json.JSONObject

data class KeystoneProfile(
    val name: String,
    val state: KeystoneState
)

class ProfileStorage(context: Context) {
    private val prefs = context.getSharedPreferences("hy320_profiles", Context.MODE_PRIVATE)

    fun loadAll(): List<KeystoneProfile> {
        val raw = prefs.getString("profiles", null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<KeystoneProfile>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "")
            val stateObj = obj.optJSONObject("state") ?: continue
            if (name.isNotBlank()) {
                list.add(KeystoneProfile(name, KeystoneState.fromJson(stateObj)))
            }
        }
        return list
    }

    fun save(profile: KeystoneProfile): List<KeystoneProfile> {
        val current = loadAll().filterNot { it.name == profile.name }.toMutableList()
        current.add(0, profile)
        persist(current)
        return current
    }

    fun delete(name: String): List<KeystoneProfile> {
        val updated = loadAll().filterNot { it.name == name }
        persist(updated)
        return updated
    }

    fun saveLastIp(ip: String) {
        prefs.edit().putString("last_ip", ip).apply()
    }

    fun getLastIp(): String = prefs.getString("last_ip", "") ?: ""

    private fun persist(list: List<KeystoneProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("name", p.name)
                put("state", p.state.toJson())
            })
        }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }
}
