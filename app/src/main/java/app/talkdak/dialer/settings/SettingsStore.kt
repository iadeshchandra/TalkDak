package app.talkdak.dialer.settings

import android.content.Context
import app.talkdak.dialer.core.CallRoute
import app.talkdak.dialer.core.RouteMemory
import app.talkdak.dialer.core.Favourite
import app.talkdak.dialer.core.CallTheme
import app.talkdak.dialer.core.QualityMode
import app.talkdak.dialer.core.AccentTheme
import app.talkdak.dialer.core.AvatarStyle
import app.talkdak.dialer.core.DialpadStyle
import app.talkdak.dialer.core.HomeTabOrder
import app.talkdak.dialer.core.MotionMode
import org.json.JSONArray
import org.json.JSONObject

/** Language (en default, English first, Bangla second; owner 2026-12-24),
 *  elder mode, default route, per-contact routes. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("talkdak_settings", Context.MODE_PRIVATE)

    var language: String
        get() = prefs.getString("language", "en") ?: "en"
        set(v) { prefs.edit().putString("language", v).apply() }

    /** Default calling route: "ask" | "sim1" | "sim2" | "sip" (NoxSIP lesson). */
    var defaultRoute: String
        get() = prefs.getString("default_route", "ask") ?: "ask"
        set(v) { prefs.edit().putString("default_route", v).apply() }

    var lightTheme: Boolean
        get() = prefs.getBoolean("light_theme", false)
        set(v) { prefs.edit().putBoolean("light_theme", v).apply() }

    var welcomed: Boolean
        get() = prefs.getBoolean("welcomed", false)
        set(v) { prefs.edit().putBoolean("welcomed", v).apply() }

    var elderMode: Boolean
        get() = prefs.getBoolean("elder_mode", false)
        set(v) { prefs.edit().putBoolean("elder_mode", v).apply() }

    var dnd: Boolean
        get() = prefs.getBoolean("dnd", false)
        set(v) { prefs.edit().putBoolean("dnd", v).apply() }

    var callWaiting: Boolean
        get() = prefs.getBoolean("call_waiting", true)
        set(v) { prefs.edit().putBoolean("call_waiting", v).apply() }

    var qualityMode: QualityMode
        get() = QualityMode.fromStorage(prefs.getString("quality_mode", "AUTO"))
        set(v) { prefs.edit().putString("quality_mode", v.name).apply() }

    /** Call recording master switch, OFF by default, consent per call. */
    /** Call screen theme, user selectable, Emerald Pulse default. */
    var callTheme: CallTheme
        get() = CallTheme.fromStorage(prefs.getString("call_theme", null))
        set(v) { prefs.edit().putString("call_theme", v.name).apply() }

    var accentTheme: AccentTheme
        get() = AccentTheme.fromStorage(prefs.getString("accent_theme", null))
        set(v) { prefs.edit().putString("accent_theme", v.name).apply() }

    var dialpadStyle: DialpadStyle
        get() = DialpadStyle.fromStorage(prefs.getString("dialpad_style", null))
        set(v) { prefs.edit().putString("dialpad_style", v.name).apply() }

    var avatarStyle: AvatarStyle
        get() = AvatarStyle.fromStorage(prefs.getString("avatar_style", null))
        set(v) { prefs.edit().putString("avatar_style", v.name).apply() }

    var homeTabOrder: HomeTabOrder
        get() = HomeTabOrder.fromStorage(prefs.getString("home_tab_order", null))
        set(v) { prefs.edit().putString("home_tab_order", v.name).apply() }

    /** Call background photo: content URI only, image stays on this phone,
     *  never uploaded (there is no server). Empty = theme backdrop. */
    /** Micro-transitions: Auto (phone decides) / Full / Reduced / Off.
     *  Elder + system reduced-motion + 2GB floor still cap it. */
    var motionMode: MotionMode
        get() = MotionMode.fromStorage(prefs.getString("motion_mode", null))
        set(v) { prefs.edit().putString("motion_mode", v.name).apply() }

    var callPhotoUri: String
        get() = prefs.getString("call_photo_uri", "") ?: ""
        set(v) { prefs.edit().putString("call_photo_uri", v).apply() }

    var recordingEnabled: Boolean
        get() = prefs.getBoolean("recording_enabled", false)
        set(v) { prefs.edit().putBoolean("recording_enabled", v).apply() }

    var voicemailNumber: String
        get() = prefs.getString("voicemail_number", "") ?: ""
        set(v) { prefs.edit().putString("voicemail_number", v).apply() }

    var ringtoneUri: String
        get() = prefs.getString("ringtone_uri", "") ?: ""
        set(v) { prefs.edit().putString("ringtone_uri", v).apply() }

    var ringtoneLabel: String
        get() = prefs.getString("ringtone_label", "") ?: ""
        set(v) { prefs.edit().putString("ringtone_label", v).apply() }

    fun favourites(): List<Favourite> {
        val raw = prefs.getString("favourites", "") ?: ""
        if (raw.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Favourite(o.optString("name"), o.optString("number"))
        }.filter { it.number.isNotBlank() }
    }

    fun saveFavourites(list: List<Favourite>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("number", it.number)) }
        prefs.edit().putString("favourites", arr.toString()).apply()
    }

    fun blockedNumbers(): List<String> =
        (prefs.getString("blocked", "") ?: "").split("\n").map { it.trim() }
            .filter { it.isNotBlank() }

    fun saveBlocked(list: List<String>) {
        prefs.edit().putString("blocked", list.joinToString("\n")).apply()
    }

    fun speedDial(): Map<String, String> {
        val raw = prefs.getString("speed_dial", "") ?: ""
        if (raw.isBlank()) return emptyMap()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        return obj.keys().asSequence().associateWith { obj.optString(it) }
    }

    fun saveSpeedDial(map: Map<String, String>) {
        prefs.edit().putString("speed_dial", JSONObject(map).toString()).apply()
    }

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

/** Bilingual strings: English first by default, Bangla one tap away.
 *  Bilingual labels always read EN primary, BN secondary. */
object L {
    fun t(lang: String, bn: String, en: String): String = if (lang == "en") en else bn
}
