package app.talkdak.dialer.telecom

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

/** Pure mapping of Telecom call states — unit-tested without Android. */
object SimCallLogic {
    enum class Phase { CONNECTING, DIALING, RINGING, ACTIVE, HOLDING, DISCONNECTED, OTHER }
    fun phase(state: Int): Phase = when (state) {
        Call.STATE_CONNECTING, Call.STATE_NEW -> Phase.CONNECTING
        Call.STATE_DIALING -> Phase.DIALING
        Call.STATE_RINGING -> Phase.RINGING
        Call.STATE_ACTIVE -> Phase.ACTIVE
        Call.STATE_HOLDING -> Phase.HOLDING
        Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> Phase.DISCONNECTED
        else -> Phase.OTHER
    }
    fun isIncoming(state: Int, direction: Int): Boolean =
        state == Call.STATE_RINGING || direction == Call.Details.DIRECTION_INCOMING
    fun canAnswer(state: Int) = state == Call.STATE_RINGING
    fun canHold(capabilities: Int) = capabilities and Call.Details.CAPABILITY_HOLD != 0
    fun routeLabel(route: Int): String = when (route) {
        CallAudioState.ROUTE_BLUETOOTH -> "Bluetooth"
        CallAudioState.ROUTE_SPEAKER -> "Speaker / স্পিকার"
        CallAudioState.ROUTE_WIRED_HEADSET -> "Wired headset / তারের হেডসেট"
        CallAudioState.ROUTE_EARPIECE -> "Earpiece / কান"
        else -> "Audio / অডিও"
    }
}

data class SimCallSnapshot(
    val number: String = "",
    val state: Int = Call.STATE_NEW,
    val direction: Int = Call.Details.DIRECTION_UNKNOWN,
    val capabilities: Int = 0,
    val muted: Boolean = false,
    val audioRoute: Int = CallAudioState.ROUTE_EARPIECE,
    val supportedRoutes: Int = 0,
    val connectTimeMs: Long = 0L,
) {
    val phase get() = SimCallLogic.phase(state)
    val incoming get() = SimCallLogic.isIncoming(state, direction)
}

/** Single source of truth between InCallService and its UI activity.
 *  Holds live Telecom objects; never persisted, never leaves device. */
object SimCallStore {
    @Volatile var service: InCallService? = null
    @Volatile var call: Call? = null
    @Volatile var snapshot: SimCallSnapshot? = null
        private set
    private val listeners = mutableSetOf<(SimCallSnapshot?) -> Unit>()

    fun addListener(l: (SimCallSnapshot?) -> Unit) { synchronized(listeners) { listeners += l }; l(snapshot) }
    fun removeListener(l: (SimCallSnapshot?) -> Unit) { synchronized(listeners) { listeners -= l } }

    fun publish() {
        val c = call
        snapshot = if (c == null) null else runCatching {
            val audio = service?.callAudioState
            SimCallSnapshot(
                number = c.details?.handle?.schemeSpecificPart ?: "",
                state = c.state,
                direction = c.details?.callDirection ?: Call.Details.DIRECTION_UNKNOWN,
                capabilities = c.details?.callCapabilities ?: 0,
                muted = audio?.isMuted ?: false,
                audioRoute = audio?.route ?: CallAudioState.ROUTE_EARPIECE,
                supportedRoutes = audio?.supportedRouteMask ?: 0,
                connectTimeMs = c.details?.connectTimeMillis ?: 0L,
            )
        }.getOrNull()
        val snap = snapshot
        synchronized(listeners) { listeners.toList() }.forEach { runCatching { it(snap) } }
    }

    fun clear(c: Call) {
        if (call === c) { call = null; publish() }
    }
}
