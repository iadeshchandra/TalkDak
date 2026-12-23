package app.talkdak.dialer.core

import app.talkdak.dialer.preset.ProviderPreset

enum class RegistrationState { IDLE, REGISTERING, ONLINE, FAILED }
enum class AudioRouteKind { EARPIECE, SPEAKER, WIRED, BLUETOOTH, OTHER }

data class AudioRoute(
    val id: String, val displayName: String,
    val kind: AudioRouteKind, val isCurrent: Boolean,
)

data class ConnectResult(val state: RegistrationState, val plainMessage: String)

/** The only surface UI talks to. Linphone specifics stay behind this. */
interface SipEngine {
    fun start()
    fun stop()
    /** Register with a verified preset. Must never fake ONLINE. */
    fun connect(preset: ProviderPreset, username: String, password: String,
                onState: (ConnectResult) -> Unit)
    fun call(number: String): Boolean
    fun hangUp()
    /** Earpiece/speaker/wired/each Bluetooth headset BY NAME (P0). */
    fun audioRoutes(): List<AudioRoute>
    fun setAudioRoute(routeId: String): Boolean
}
