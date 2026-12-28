package app.talkdak.dialer.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

/** Full InCallService so TalkDak can hold ROLE_DIALER (Android requires
 *  ACTION_DIAL + InCallService UI for targetSdk >= 33). Telecom binds this
 *  only when user chose TalkDak as default phone app. Emergency calls are
 *  always handled by the preloaded dialer per platform law — we never
 *  intercept, delay, or reroute them. No ringtone metadata: system rings. */
class TalkDakInCallService : InCallService() {

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_DISCONNECTED) {
                SimCallStore.publish()
                SimCallStore.clear(call)
            } else SimCallStore.publish()
        }
        override fun onDetailsChanged(call: Call, details: Call.Details) = SimCallStore.publish()
        override fun onCallDestroyed(call: Call) = SimCallStore.clear(call)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        SimCallStore.service = this
        // Prefer ringing/active call if a second arrives (call waiting):
        // keep existing active, surface new ringing via publish of new.
        val existing = SimCallStore.call
        if (existing == null || existing.state == Call.STATE_DISCONNECTED ||
            call.state == Call.STATE_RINGING) {
            existing?.unregisterCallback(callback)
            SimCallStore.call = call
            call.registerCallback(callback)
        }
        SimCallStore.publish()
        startActivity(Intent(this, SimCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        })
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        runCatching { call.unregisterCallback(callback) }
        SimCallStore.clear(call)
        // Fall back to any remaining call (e.g. held call after waiting ends).
        calls.firstOrNull { it !== call && it.state != Call.STATE_DISCONNECTED }?.let {
            SimCallStore.call = it
            runCatching { it.registerCallback(callback) }
            SimCallStore.publish()
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        SimCallStore.publish()
    }

    override fun onDestroy() {
        if (SimCallStore.service === this) SimCallStore.service = null
        super.onDestroy()
    }
}
