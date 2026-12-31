package app.talkdak.dialer.core

enum class RegistrationState { IDLE, REGISTERING, ONLINE, FAILED }
enum class AudioRouteKind { EARPIECE, SPEAKER, WIRED, BLUETOOTH, OTHER }
enum class CallPhase { NONE, INCOMING, DIALING, RINGING, CONNECTED, HELD, ENDED, FAILED }

data class AudioRoute(
    val id: String, val displayName: String,
    val kind: AudioRouteKind, val isCurrent: Boolean,
)

/** One SIP account the user added. Password lives only in memory here;
 *  at rest it is Keystore-encrypted (account/AccountStore.kt). */
data class SipAccountConfig(
    val id: String,
    val providerId: String,
    val providerName: String,
    val username: String,
    val password: String,
    val domain: String,
    val server: String,
    val port: Int?,
    val transport: String, // udp | tcp | tls
    /** User-entered balance/recharge page. Link-out only, never custody. */
    val rechargeUrl: String? = null,
) {
    /** Account identity shown everywhere (teardown requirement). */
    val identityLabel: String get() = "$providerName · $username"
    val isCleartext: Boolean get() = transport.lowercase() == "udp"
}

data class ConnectResult(
    val accountId: String,
    val state: RegistrationState,
    val plainMessage: String,
)

data class CallUiState(
    val phase: CallPhase = CallPhase.NONE,
    val remoteNumber: String = "",
    val accountId: String? = null,
    val accountLabel: String = "",
    val incoming: Boolean = false,
    val muted: Boolean = false,
    val held: Boolean = false,
    /** null = not yet known; never claim encryption before the SDK says so. */
    val encrypted: Boolean? = null,
    val plainMessage: String = "",
    val startedAtMs: Long = 0L,
    val durationSec: Int = 0,
    val quality: CallQualityStats = CallQualityStats(),
    val recording: Boolean = false,
) {
    val isActive: Boolean get() = phase != CallPhase.NONE &&
        phase != CallPhase.ENDED && phase != CallPhase.FAILED
}

interface SipEngineListener {
    fun onRegistration(result: ConnectResult)
    fun onCallState(state: CallUiState)
    /** Voicemail MWI from provider NOTIFY; count 0 = none. Default no-op. */
    fun onVoicemail(accountId: String, newMessages: Int) {}
}

/** The only surface UI talks to. Linphone specifics stay behind this. */
interface SipEngine {
    fun setListener(listener: SipEngineListener?)
    /** Extra listeners (Application ring guard) beside the UI listener:
     *  incoming must ring even when no activity/composition exists. */
    fun addListener(listener: SipEngineListener)
    fun removeListener(listener: SipEngineListener)
    /** Network appeared/vanished/changed: re-register honestly instead
     *  of sitting on a dead registration until the next app open. */
    fun onNetworkChanged(reachable: Boolean)
    fun start()
    fun stop()
    /** Register one account. ONLINE only from the SDK callback, never faked. */
    fun connectAccount(config: SipAccountConfig)
    fun disconnectAccount(accountId: String)
    fun call(accountId: String, number: String): Boolean
    fun answer(): Boolean
    fun decline()
    fun hangUp()
    fun setMuted(muted: Boolean)
    fun setHeld(held: Boolean): Boolean
    fun sendDtmf(digit: Char)
    /** Blind transfer current call to a number (SIP REFER). */
    fun transfer(number: String): Boolean
    /** Merge all current calls into a local conference. */
    fun conferenceAll(): Boolean
    /** Off = second incoming gets busy instead of waiting. */
    fun setCallWaiting(enabled: Boolean)
    /** Consent-first recording: caller (UI) has shown legal notice and
     *  confirmed both sides agreed. Local file only. False if not connected. */
    fun startRecording(): Boolean
    fun stopRecording()
    /** Apply quality mode for current network (next calls + live caps). */
    fun setQualityMode(mode: QualityMode, net: NetworkKind)
    /** Earpiece/speaker/wired/each Bluetooth headset BY NAME (P0). */
    fun audioRoutes(): List<AudioRoute>
    fun setAudioRoute(routeId: String): Boolean
}
