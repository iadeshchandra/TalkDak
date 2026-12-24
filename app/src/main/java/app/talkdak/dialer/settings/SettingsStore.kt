package app.talkdak.dialer.settings

import android.content.Context
import app.talkdak.dialer.core.CallRoute
import app.talkdak.dialer.core.RouteMemory
import org.json.JSONObject

/** Language (bn default, Bangla-first), elder mode, per-contact routes. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("talkdak_settings", Context.MODE_PRIVATE)

    var language: String
        get() = prefs.getString("language", "bn") ?: "bn"
        set(v) { prefs.edit().putString("language", v).apply() }

    var lightTheme: Boolean
        get() = prefs.getBoolean("light_theme", false)
        set(v) { prefs.edit().putBoolean("light_theme", v).apply() }

    var welcomed: Boolean
        get() = prefs.getBoolean("welcomed", false)
        set(v) { prefs.edit().putBoolean("welcomed", v).apply() }

    var elderMode: Boolean
        get() = prefs.getBoolean("elder_mode", false)
        set(v) { prefs.edit().putBoolean("elder_mode", v).apply() }

    fun routeMemory(): Map<String, String> {
        val raw = prefs.getString("route_memory", "") ?: ""
        if (raw.isBlank()) return emptyMap()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        return obj.keys().asSequence().associateWith { obj.optString(it) }
    }

    fun rememberRoute(number: String, route: CallRoute) {
        val updated = RouteMemory.remember(routeMemory(), number, route)
        prefs.edit().putString("route_memory", JSONObject(updated).toString()).apply()
    }

    fun restoreRoutes(map: Map<String, String>) {
        prefs.edit().putString("route_memory", JSONObject(map).toString()).apply()
    }
}

/** Bilingual strings without resource-locale fights: bn default, en toggle.
 *  Existing screens carry BN+EN together; nav/settings use the toggle. */
object L {
    fun t(lang: String, bn: String, en: String): String = if (lang == "en") en else bn
}
