package app.talkdak.dialer

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import app.talkdak.dialer.account.AccountStore
import app.talkdak.dialer.account.CallLogEntry
import app.talkdak.dialer.account.CallLogStore
import app.talkdak.dialer.core.CallPhase
import app.talkdak.dialer.core.CallUiState
import app.talkdak.dialer.core.ConnectResult
import app.talkdak.dialer.core.LinphoneSipEngine
import app.talkdak.dialer.core.NetworkKind
import app.talkdak.dialer.core.NetworkQuality
import app.talkdak.dialer.core.Parity
import app.talkdak.dialer.core.SipEngineListener
import app.talkdak.dialer.settings.SettingsStore

/** The engine lives here, not in MainActivity: destroying/swiping the
 *  activity must never kill registration, or screen-off incoming calls
 *  silently stop ringing (the audit's #1 reliability hole). */
class TalkDakApplication : Application() {
    lateinit var engine: LinphoneSipEngine
        private set

    private val main = Handler(Looper.getMainLooper())
    private var previousCall = CallUiState()
    private var lastLoggedKey = ""

    override fun onCreate() {
        super.onCreate()
        instance = this
        engine = LinphoneSipEngine(this)
        engine.start()
        val settings = SettingsStore(this)
        engine.setCallWaiting(settings.callWaiting)
        engine.setQualityMode(settings.qualityMode, NetworkQuality.detect(this))
        engine.addListener(ringGuard(settings))
        val accounts = AccountStore(this).loadAccounts()
        accounts.forEach { engine.connectAccount(it) }
        if (accounts.isNotEmpty()) {
            SipForegroundService.start(
                this, accounts.joinToString(" · ") { it.identityLabel })
        }
        registerNetworkCallback()
        engine.onNetworkChanged(NetworkQuality.detect(this) != NetworkKind.OFFLINE)
    }

    /** Permanent listener: DND/block, full-screen ring, call log.
     *  Runs with no UI alive; the UI listener only mirrors state. */
    private fun ringGuard(settings: SettingsStore) = object : SipEngineListener {
        override fun onRegistration(result: ConnectResult) = Unit

        override fun onCallState(state: CallUiState) {
            if (state.phase == CallPhase.INCOMING &&
                Parity.shouldSilence(state.remoteNumber, settings.dnd,
                    settings.blockedNumbers())) {
                engine.decline()
                CallLogStore(this@TalkDakApplication).add(CallLogEntry(
                    atMs = System.currentTimeMillis(),
                    remoteNumber = state.remoteNumber,
                    accountLabel = state.accountLabel, incoming = true,
                    status = "blocked", durationSec = 0))
                IncomingCallNotifier.cancel(this@TalkDakApplication)
                // Already logged as blocked: clear so the following
                // ENDED does not log a second "missed" row.
                previousCall = CallUiState()
                return
            }
            if (state.phase == CallPhase.INCOMING) {
                IncomingCallNotifier.show(this@TalkDakApplication,
                    state.remoteNumber, state.accountLabel, settings.ringtoneUri)
            } else {
                IncomingCallNotifier.cancel(this@TalkDakApplication)
            }
            if ((state.phase == CallPhase.ENDED || state.phase == CallPhase.FAILED) &&
                previousCall.isActive) {
                val key = "${state.startedAtMs}-${state.remoteNumber}"
                if (key != lastLoggedKey) {
                    lastLoggedKey = key
                    val status = when {
                        state.phase == CallPhase.FAILED -> "failed"
                        state.incoming && previousCall.phase == CallPhase.INCOMING ->
                            "missed"
                        state.incoming -> "answered"
                        else -> "outgoing"
                    }
                    CallLogStore(this@TalkDakApplication).add(CallLogEntry(
                        atMs = if (state.startedAtMs > 0) state.startedAtMs
                            else System.currentTimeMillis(),
                        remoteNumber = state.remoteNumber,
                        accountLabel = state.accountLabel,
                        incoming = state.incoming,
                        status = status,
                        durationSec = state.durationSec))
                }
            }
            previousCall = state
        }
    }

    /** Wi-Fi/mobile handover kills the old registration route; tell the
     *  core immediately (debounced in the engine) instead of waiting
     *  for the provider expiry or the next app open. */
    private fun registerNetworkCallback() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object :
                ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    // Small delay: let the new route settle first.
                    main.removeCallbacksAndMessages(TOKEN)
                    main.postAtTime({
                        engine.onNetworkChanged(true)
                    }, TOKEN, android.os.SystemClock.uptimeMillis() + 1_200L)
                }
                override fun onLost(network: Network) {
                    if (cm.activeNetwork == null) engine.onNetworkChanged(false)
                }
            })
        }
    }

    companion object {
        private val TOKEN = Any()
        lateinit var instance: TalkDakApplication
            private set
    }
}

/** After reboot the phone must re-register by itself, or incoming
 *  stays dead until the user happens to open TalkDak. Starting the
 *  process runs Application.onCreate (engine + accounts + FGS). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val accounts = AccountStore(context).loadAccounts()
        if (accounts.isEmpty()) return
        SipForegroundService.start(
            context, accounts.joinToString(" · ") { it.identityLabel })
    }
}

/** Answer/Decline straight from the incoming notification. */
class IncomingActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val engine = TalkDakApplication.instance.engine
        when (intent?.action) {
            ACTION_ANSWER -> {
                engine.answer()
                context.startActivity(
                    Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
            ACTION_DECLINE -> engine.decline()
        }
        IncomingCallNotifier.cancel(context)
    }

    companion object {
        const val ACTION_ANSWER = "app.talkdak.dialer.ANSWER"
        const val ACTION_DECLINE = "app.talkdak.dialer.DECLINE"
    }
}
