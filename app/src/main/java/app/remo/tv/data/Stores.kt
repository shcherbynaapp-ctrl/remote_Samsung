package app.remo.tv.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/** Saved TVs, including pairing tokens and keys, so pairing happens once per TV. */
class DeviceStore(context: Context) {
    private val prefs = context.getSharedPreferences("devices", Context.MODE_PRIVATE)
    private val _devices = MutableStateFlow(load())
    val devices: StateFlow<List<TvDevice>> = _devices.asStateFlow()

    fun get(id: String?): TvDevice? = id?.let { i -> _devices.value.firstOrNull { it.id == i } }

    fun upsert(device: TvDevice) {
        _devices.update { list -> (list.filterNot { it.id == device.id } + device).sortedByDescending { it.lastUsed } }
        save()
    }

    fun remove(id: String) {
        _devices.update { list -> list.filterNot { it.id == id } }
        save()
    }

    private fun load(): List<TvDevice> = runCatching {
        val arr = JSONArray(prefs.getString("list", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TvDevice(
                id = o.getString("id"),
                name = o.getString("name"),
                model = o.optString("model"),
                year = if (o.has("year")) o.getInt("year") else null,
                ip = o.getString("ip"),
                mac = o.optStringOrNull("mac"),
                protocol = Protocol.valueOf(o.getString("protocol")),
                token = o.optStringOrNull("token"),
                sessionId = o.optStringOrNull("sessionId"),
                sessionKey = o.optStringOrNull("sessionKey"),
                lastUsed = o.optLong("lastUsed"),
            )
        }.sortedByDescending { it.lastUsed }
    }.getOrDefault(emptyList())

    private fun save() {
        val arr = JSONArray()
        _devices.value.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id); put("name", d.name); put("model", d.model)
                d.year?.let { put("year", it) }
                put("ip", d.ip); d.mac?.let { put("mac", it) }
                put("protocol", d.protocol.name)
                d.token?.let { put("token", it) }
                d.sessionId?.let { put("sessionId", it) }
                d.sessionKey?.let { put("sessionKey", it) }
                put("lastUsed", d.lastUsed)
            })
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) getString(key).ifBlank { null } else null

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val value: Settings get() = _settings.value

    fun update(block: (Settings) -> Settings) {
        _settings.update(block)
        save(_settings.value)
    }

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            onboardingDone = prefs.getBoolean("onboardingDone", d.onboardingDone),
            language = prefs.getString("language", null),
            theme = enumOr(prefs.getString("theme_v2", null), d.theme),
            bigButtons = prefs.getBoolean("bigButtons", d.bigButtons),
            leftHanded = prefs.getBoolean("leftHanded", d.leftHanded),
            haptics = enumOr(prefs.getString("haptics", null), d.haptics),
            clickSound = prefs.getBoolean("clickSound", d.clickSound),
            volumeKeys = prefs.getBoolean("volumeKeys", d.volumeKeys),
            keepAwake = prefs.getBoolean("keepAwake", d.keepAwake),
            notificationRemote = prefs.getBoolean("notificationRemote", d.notificationRemote),
            wakeOnLan = prefs.getBoolean("wakeOnLan", d.wakeOnLan),
            irCodeSet = enumOr(prefs.getString("irCodeSet", null), d.irCodeSet),
            lastDeviceId = prefs.getString("lastDeviceId", null),
            pinnedApps = prefs.getStringSet("pinnedApps", emptySet())?.toSet() ?: emptySet(),
            cursorSpeed = prefs.getFloat("cursorSpeed", d.cursorSpeed),
            tipsEnabled = prefs.getBoolean("tipsEnabled", d.tipsEnabled),
            dismissedTips = prefs.getStringSet("dismissedTips", emptySet())?.toSet() ?: emptySet(),
            recentTexts = runCatching {
                val a = JSONArray(prefs.getString("recentTexts", "[]"))
                (0 until a.length()).map { a.getString(it) }
            }.getOrDefault(emptyList()),
        )
    }

    private fun save(s: Settings) {
        prefs.edit()
            .putBoolean("onboardingDone", s.onboardingDone)
            .putString("language", s.language)
            .putString("theme_v2", s.theme.name)
            .putBoolean("bigButtons", s.bigButtons)
            .putBoolean("leftHanded", s.leftHanded)
            .putString("haptics", s.haptics.name)
            .putBoolean("clickSound", s.clickSound)
            .putBoolean("volumeKeys", s.volumeKeys)
            .putBoolean("keepAwake", s.keepAwake)
            .putBoolean("notificationRemote", s.notificationRemote)
            .putBoolean("wakeOnLan", s.wakeOnLan)
            .putString("irCodeSet", s.irCodeSet.name)
            .putString("lastDeviceId", s.lastDeviceId)
            .putStringSet("pinnedApps", s.pinnedApps)
            .putString("recentTexts", JSONArray(s.recentTexts).toString())
            .putFloat("cursorSpeed", s.cursorSpeed)
            .putBoolean("tipsEnabled", s.tipsEnabled)
            .putStringSet("dismissedTips", s.dismissedTips)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
}
