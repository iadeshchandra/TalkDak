package app.talkdak.dialer.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.linphone.core.Account
import org.linphone.core.AccountListenerStub
import org.linphone.core.AudioDevice
import org.linphone.core.Call
import org.linphone.core.CallStats
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Factory
import org.linphone.core.MediaEncryption
import org.linphone.core.Reason
import org.linphone.core.RegistrationState as SdkRegistrationState
import org.linphone.core.TransportType

/**
 * Linphone wrapper (SDK 5.5.46). API shapes verified against official
 * Linphone tutorials/docs 2026-12-24: CoreListenerStub
 * onAccountRegistrationStateChanged / onCallStateChanged /
 * onCallEncryptionChanged, AccountListenerStub onRegistrationStateChanged,
 * Call accept/decline/pause/resume/terminate/sendDtmf/microphoneMuted,
 * CallParams.mediaEncryption + account, Core.inviteAddressWithParams,
 * extendedAudioDevices, call.outputAudioDevice/inputAudioDevice.
 *
 * TODO(device-proof): registration, incoming ring screen-off, mid-call
 * Bluetooth switch by name, SRTP negotiation, all need owner's phone.
 * ONLINE is reported ONLY from the SDK Ok callback, never assumed.
 */
class LinphoneSipEngine(private val context: Context) : SipEngine {
    private var core: Core? = null
    private var listener: SipEngineListener? = null
    private val extraListeners = mutableSetOf<SipEngineListener>()
    private var lastRefreshMs = 0L
    private var refreshAttempt = 0
    private val main = Handler(Looper.getMainLooper())

    private val configs = linkedMapOf<String, SipAccountConfig>()
    private val accounts = linkedMapOf<String, Account>()
    private var currentCallState = CallUiState()
    private var userPickedRoute = false
    private var callWaiting = true
    private var qualityMode = QualityMode.AUTO
    private var networkKind = NetworkKind.UNKNOWN

    override fun setListener(listener: SipEngineListener?) { this.listener = listener }
    override fun addListener(listener: SipEngineListener) { extraListeners += listener }
    override fun removeListener(listener: SipEngineListener) { extraListeners -= listener }
    private fun allListeners(): List<SipEngineListener> =
        listOfNotNull(listener) + extraListeners

    private val coreListener = object : CoreListenerStub() {
        override fun onAccountRegistrationStateChanged(
            core: Core, account: Account, state: SdkRegistrationState?, message: String,
        ) {
            val id = accounts.entries.firstOrNull { it.value == account }?.key ?: return
            emitRegistration(id, state, message)
        }

        override fun onCallStateChanged(
            core: Core, call: Call, state: Call.State?, message: String,
        ) {
            handleCallState(call, state, message)
        }

        override fun onCallStatsUpdated(core: Core, call: Call, callStats: CallStats) {
            val loss = maxOf(
                runCatching { callStats.localLossRate }.getOrDefault(-1f),
                runCatching { callStats.receiverLossRate }.getOrDefault(-1f))
            val jitter = maxOf(
                runCatching { callStats.jitterBufferSizeMs }.getOrDefault(-1f),
                runCatching { callStats.receiverInterarrivalJitter }.getOrDefault(-1f))
            val codec = runCatching {
                call.currentParams?.usedAudioPayloadType?.mimeType ?: ""
            }.getOrDefault("")
            currentCallState = currentCallState.copy(quality = CallQualityStats(
                rating = Quality.rate(loss, jitter),
                lossPercent = loss, jitterMs = jitter, codec = codec))
            emitCall()
        }

        override fun onCallEncryptionChanged(
            core: Core, call: Call, mediaEncryptionEnabled: Boolean,
            authenticationToken: String?,
        ) {
            currentCallState = currentCallState.copy(encrypted = mediaEncryptionEnabled)
            emitCall()
        }
    }

    override fun start() {
        if (core != null) return
        val factory = Factory.instance()
        factory.setDebugMode(false, "TalkDak")
        core = factory.createCore(null, null, context.applicationContext).also {
            it.addListener(coreListener)
            applyQuality(it)
            it.start()
        }
    }

    override fun setQualityMode(mode: QualityMode, net: NetworkKind) {
        qualityMode = mode; networkKind = net
        core?.let { applyQuality(it) }
    }

    /** Slow-network quality: adaptive rate (advanced), Opus FEC+DTX+cap,
     *  adaptive jitter buffer, EC/NS on, AGC on (SDK marks experimental),
     *  flexible FEC on. G.729 enabled only if SDK actually ships codec
     *  Maven AAR lists payload but may lack codec; enable is harmless and
     *  negotiation falls back. Provider support decides final codec. */
    private fun applyQuality(c: Core) {
        val profile = Quality.profile(qualityMode, networkKind)
        runCatching {
            c.setAdaptiveRateControlEnabled(true)
            c.setAdaptiveRateAlgorithm("advanced")
            c.setAudioAdaptiveJittcompEnabled(true)
            c.setAudioJittcomp(profile.jitterMs)
            c.setEchoCancellationEnabled(true)
            c.setNoiseSuppressionEnabled(true)
            c.setAgcEnabled(true)
            c.setFecEnabled(true)
            c.setUploadBandwidth(profile.bandwidthCapKbps)
            c.setDownloadBandwidth(profile.bandwidthCapKbps)
            val types = c.audioPayloadTypes.toList()
            types.forEach { pt ->
                when (pt.mimeType.lowercase()) {
                    "opus" -> {
                        pt.enable(true)
                        pt.setNormalBitrate(profile.opusCapKbps)
                        val fmtp = Quality.opusFmtp(profile.opusCapKbps)
                        pt.setRecvFmtp(fmtp); pt.setSendFmtp(fmtp)
                    }
                    "g722", "g729", "pcmu", "pcma", "telephone-event" ->
                        pt.enable(true)
                }
            }
            val sorted = types.sortedBy { pt ->
                val idx = profile.codecOrder.indexOf(pt.mimeType.lowercase())
                if (idx < 0) profile.codecOrder.size else idx
            }
            c.audioPayloadTypes = sorted.toTypedArray()
        }
    }

    override fun stop() {
        core?.removeListener(coreListener)
        core?.stop(); core = null
        accounts.clear()
    }

    override fun connectAccount(config: SipAccountConfig) {
        if (core == null) start()
        val c = core ?: return
        configs[config.id] = config
        // Replace any previous registration for this account id.
        accounts.remove(config.id)?.let { c.removeAccount(it) }
        emit(ConnectResult(config.id, RegistrationState.REGISTERING,
            PlainMessages.registering(config.providerName)))

        val factory = Factory.instance()
        val authInfo = factory.createAuthInfo(
            config.username, config.password, null, null, null, config.domain,
        )
        c.addAuthInfo(authInfo)
        val params = c.createAccountParams()
        params.identityAddress =
            factory.createAddress("sip:${config.username}@${config.domain}")
        val server = "sip:${config.server}" + (config.port?.let { ":$it" } ?: "")
        params.serverAddress = factory.createAddress(server)
        params.transport = when (config.transport.lowercase()) {
            "tls" -> TransportType.Tls
            "tcp" -> TransportType.Tcp
            else -> TransportType.Udp // UI shows amber warning before this path
        }
        params.isRegisterEnabled = true
        runCatching { params.expires = 900 }
        val account = c.createAccount(params)
        // AccountListener wiring (per-account callback) in addition to core.
        account.addListener(object : AccountListenerStub() {
            override fun onRegistrationStateChanged(
                account: Account, state: SdkRegistrationState?, message: String,
            ) {
                emitRegistration(config.id, state, message)
            }

            override fun onMessageWaitingIndicationChanged(
                account: Account,
                mwi: org.linphone.core.MessageWaitingIndication,
            ) {
                val count = runCatching { mwi.nbNew }.getOrDefault(0)
                main.post { allListeners().forEach { it.onVoicemail(config.id, count) } }
            }
        })
        c.addAccount(account)
        if (c.defaultAccount == null) c.defaultAccount = account
        accounts[config.id] = account
        // State stays REGISTERING until SDK says Ok/Failed. Never fake ONLINE.
    }

    override fun onNetworkChanged(reachable: Boolean) {
        val c = core ?: return
        // Linphone docs: setNetworkReachable(true) triggers registration
        // for all accounts and disables its own auto-detection, so the
        // Application network callback must report every change.
        runCatching { c.setNetworkReachable(reachable) }
        if (!reachable) return
        val now = System.currentTimeMillis()
        if (!RingReliability.shouldRefresh(lastRefreshMs, now)) return
        lastRefreshMs = now
        networkKind = NetworkQuality.detect(context)
        applyQuality(c)
        runCatching { c.refreshRegisters() }
        // Accounts that never came up (or died with the old network)
        // get one clean reconnect; ONLINE still only from SDK Ok.
        val stale = configs.values.filter { cfg ->
            accounts[cfg.id] == null }
        stale.forEach { connectAccount(it) }
    }

    override fun disconnectAccount(accountId: String) {
        configs.remove(accountId)
        val c = core ?: return
        accounts.remove(accountId)?.let { c.removeAccount(it) }
        emit(ConnectResult(accountId, RegistrationState.IDLE,
            "Disconnected. / সংযোগ বিচ্ছিন্ন।"))
    }

    private fun emitRegistration(id: String, state: SdkRegistrationState?, message: String) {
        val provider = configs[id]?.providerName ?: "SIP"
        val result = when (state) {
            SdkRegistrationState.Ok -> ConnectResult(
                id, RegistrationState.ONLINE, PlainMessages.registrationOnline(provider))
            SdkRegistrationState.Progress, SdkRegistrationState.Refreshing -> ConnectResult(
                id, RegistrationState.REGISTERING, PlainMessages.registering(provider))
            SdkRegistrationState.Failed -> ConnectResult(
                id, RegistrationState.FAILED, PlainMessages.registrationFailed(message))
            SdkRegistrationState.Cleared, SdkRegistrationState.None, null -> ConnectResult(
                id, RegistrationState.IDLE, "Not connected. / সংযোগ নেই।")
        }
        emit(result)
    }

    override fun call(accountId: String, number: String): Boolean {
        if (core == null) start()
        val c = core ?: return false
        val config = configs[accountId] ?: return false
        val account = accounts[accountId] ?: return false
        c.defaultAccount = account
        networkKind = NetworkQuality.detect(context); applyQuality(c)
        userPickedRoute = false
        val address = Factory.instance()
            .createAddress("sip:$number@${config.domain}") ?: return false
        // SDK 5.5: createCallParams returns CallParams?, null means no call.
        val params = c.createCallParams(null) ?: return false
        params.account = account
        // TLS accounts: SRTP mandatory. UDP provider: media stays cleartext
        // and the UI says so in amber, honest, never silent.
        params.mediaEncryption =
            if (config.transport.lowercase() == "tls") MediaEncryption.SRTP
            else MediaEncryption.None
        // Record file must be set before params are assigned (Linphone API);
        // recording itself starts ONLY on explicit consent via startRecording().
        runCatching { params.setRecordFile(recordPath(number)) }
        val call = c.inviteAddressWithParams(address, params) ?: return false
        currentCallState = CallUiState(
            phase = CallPhase.DIALING, remoteNumber = number,
            accountId = accountId, accountLabel = config.identityLabel,
            incoming = false, startedAtMs = System.currentTimeMillis(),
            plainMessage = "Calling… / কল হচ্ছে…",
        )
        emitCall()
        return call.state != Call.State.Error
    }

    override fun answer(): Boolean {
        val c = core ?: return false
        val call = c.currentCall ?: return false
        val config = currentCallState.accountId?.let { configs[it] }
        val params = c.createCallParams(call) ?: return false
        params.mediaEncryption =
            if (config?.transport?.lowercase() == "tls") MediaEncryption.SRTP
            else MediaEncryption.None
        runCatching { params.setRecordFile(
            recordPath(currentCallState.remoteNumber)) }
        return call.acceptWithParams(params) == 0
    }

    override fun decline() {
        core?.currentCall?.decline(Reason.Declined)
    }

    override fun hangUp() { core?.currentCall?.terminate() }

    override fun setMuted(muted: Boolean) {
        core?.currentCall?.microphoneMuted = muted
        currentCallState = currentCallState.copy(muted = muted)
        emitCall()
    }

    override fun setHeld(held: Boolean): Boolean {
        val call = core?.currentCall ?: return false
        val ok = if (held) call.pause() == 0 else call.resume() == 0
        if (ok) {
            currentCallState = currentCallState.copy(
                held = held,
                phase = if (held) CallPhase.HELD else CallPhase.CONNECTED,
            )
            emitCall()
        }
        return ok
    }

    override fun sendDtmf(digit: Char) {
        core?.currentCall?.sendDtmf(digit)
    }

    override fun transfer(number: String): Boolean {
        val c = core ?: return false
        val call = c.currentCall ?: return false
        val domain = currentCallState.accountId?.let { configs[it]?.domain } ?: return false
        val address = Factory.instance()
            .createAddress("sip:$number@$domain") ?: return false
        return runCatching { call.transferTo(address) == 0 }.getOrDefault(false)
    }

    override fun conferenceAll(): Boolean {
        val c = core ?: return false
        if (c.callsNb < 2) return false
        return runCatching { c.addAllToConference() == 0 }.getOrDefault(false)
    }

    override fun setCallWaiting(enabled: Boolean) { callWaiting = enabled }

    private fun recordPath(number: String): String {
        val dir = java.io.File(context.filesDir, "recordings").apply { mkdirs() }
        return java.io.File(dir,
            RecordingPolicy.fileName(System.currentTimeMillis(), number)).absolutePath
    }

    override fun startRecording(): Boolean {
        val call = core?.currentCall ?: return false
        if (currentCallState.phase != CallPhase.CONNECTED) return false
        return runCatching {
            call.startRecording()
            val on = runCatching { call.currentParams?.isRecording }.getOrNull() ?: true
            currentCallState = currentCallState.copy(recording = on)
            emitCall(); on
        }.getOrDefault(false)
    }

    override fun stopRecording() {
        runCatching { core?.currentCall?.stopRecording() }
        currentCallState = currentCallState.copy(recording = false)
        emitCall()
    }

    override fun audioRoutes(): List<AudioRoute> {
        // Listing routes also auto-routes a headset that connected
        // mid-call (P0), unless the user already picked a route.
        autoRouteBluetooth()
        return listRoutes()
    }

    private fun listRoutes(): List<AudioRoute> {
        val c = core ?: return emptyList()
        val current = c.currentCall?.outputAudioDevice
        return c.extendedAudioDevices
            .filter { it.hasCapability(AudioDevice.Capabilities.CapabilityPlay) }
            .map { d ->
                AudioRoute(
                    id = d.id,
                    displayName = d.deviceName ?: d.type.name,
                    kind = when (d.type) {
                        AudioDevice.Type.Bluetooth -> AudioRouteKind.BLUETOOTH
                        AudioDevice.Type.Speaker -> AudioRouteKind.SPEAKER
                        AudioDevice.Type.Earpiece -> AudioRouteKind.EARPIECE
                        AudioDevice.Type.Headphones, AudioDevice.Type.Headset ->
                            AudioRouteKind.WIRED
                        else -> AudioRouteKind.OTHER
                    },
                    isCurrent = d.id == current?.id,
                )
            }
            .sortedBy { routeOrder(it.kind) }
    }

    override fun setAudioRoute(routeId: String): Boolean {
        userPickedRoute = true
        return applyRoute(routeId)
    }

    private fun applyRoute(routeId: String): Boolean {
        val c = core ?: return false
        val device = c.extendedAudioDevices.firstOrNull { it.id == routeId } ?: return false
        val call = c.currentCall ?: run {
            c.defaultOutputAudioDevice = device; return true
        }
        call.outputAudioDevice = device
        if (device.hasCapability(AudioDevice.Capabilities.CapabilityRecord)) {
            call.inputAudioDevice = device
        }
        emitCall() // refresh route list in UI
        return true
    }

    /** P0: auto-route to a connected Bluetooth headset unless user picked. */
    private fun autoRouteBluetooth() {
        if (userPickedRoute) return
        if (core?.currentCall == null) return
        val bt = listRoutes().firstOrNull { it.kind == AudioRouteKind.BLUETOOTH }
        if (bt != null && !bt.isCurrent) applyRoute(bt.id)
    }

    private fun handleCallState(call: Call, state: Call.State?, message: String) {
        // Call waiting off: a second incoming while busy gets Busy, honestly.
        if (!callWaiting &&
            (state == Call.State.IncomingReceived || state == Call.State.PushIncomingReceived) &&
            currentCallState.isActive && currentCallState.phase != CallPhase.INCOMING
        ) {
            runCatching { call.decline(Reason.Busy) }
            return
        }
        val remote = call.remoteAddress?.username
            ?: call.remoteAddress?.asStringUriOnly() ?: currentCallState.remoteNumber
        val accountConfig = matchAccount(call) ?: currentCallState.accountId?.let { configs[it] }
        val base = currentCallState.copy(
            remoteNumber = remote,
            accountId = accountConfig?.id ?: currentCallState.accountId,
            accountLabel = accountConfig?.identityLabel ?: currentCallState.accountLabel,
            durationSec = runCatching { call.duration }.getOrDefault(0),
        )
        currentCallState = when (state) {
            Call.State.IncomingReceived, Call.State.PushIncomingReceived -> base.copy(
                phase = CallPhase.INCOMING, incoming = true,
                startedAtMs = System.currentTimeMillis(),
                plainMessage = "Incoming call / ইনকামিং কল",
            )
            Call.State.OutgoingInit, Call.State.OutgoingProgress -> base.copy(
                phase = CallPhase.DIALING, plainMessage = "Calling… / কল হচ্ছে…")
            Call.State.OutgoingRinging, Call.State.OutgoingEarlyMedia -> base.copy(
                phase = CallPhase.RINGING, plainMessage = "Ringing… / রিং হচ্ছে…")
            Call.State.Connected, Call.State.StreamsRunning -> base.copy(
                phase = CallPhase.CONNECTED, held = false,
                plainMessage = "Connected / সংযুক্ত",
                encrypted = base.encrypted ?: runCatching {
                    call.currentParams?.mediaEncryption != MediaEncryption.None
                }.getOrNull(),
            )
            Call.State.Pausing, Call.State.Paused -> base.copy(
                phase = CallPhase.HELD, held = true,
                plainMessage = "On hold / হোল্ডে আছে")
            Call.State.Resuming -> base.copy(plainMessage = "Resuming… / আবার শুরু হচ্ছে…")
            Call.State.End, Call.State.Released -> base.copy(
                phase = CallPhase.ENDED, recording = false,
                plainMessage = "Call ended / কল শেষ")
            Call.State.Error -> base.copy(
                phase = CallPhase.FAILED,
                plainMessage = PlainMessages.callFailed(message))
            else -> base
        }
        if (state == Call.State.Connected || state == Call.State.StreamsRunning) {
            autoRouteBluetooth()
        }
        emitCall()
    }

    private fun matchAccount(call: Call): SipAccountConfig? {
        val acc = runCatching { call.params?.account }.getOrNull() ?: return null
        val id = accounts.entries.firstOrNull { it.value == acc }?.key ?: return null
        return configs[id]
    }

    private fun routeOrder(kind: AudioRouteKind): Int = when (kind) {
        AudioRouteKind.BLUETOOTH -> 0
        AudioRouteKind.WIRED -> 1
        AudioRouteKind.EARPIECE -> 2
        AudioRouteKind.SPEAKER -> 3
        AudioRouteKind.OTHER -> 4
    }

    private fun emit(result: ConnectResult) {
        if (result.state == RegistrationState.ONLINE) refreshAttempt = 0
        main.post { allListeners().forEach { it.onRegistration(result) } }
    }

    private fun emitCall() {
        val snapshot = currentCallState
        main.post { allListeners().forEach { it.onCallState(snapshot) } }
    }
}
