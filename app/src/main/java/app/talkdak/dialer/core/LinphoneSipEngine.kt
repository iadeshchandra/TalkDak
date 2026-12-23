package app.talkdak.dialer.core

import android.content.Context
import app.talkdak.dialer.preset.ProviderPreset
import org.linphone.core.Account
import org.linphone.core.AudioDevice
import org.linphone.core.Core
import org.linphone.core.Factory
import org.linphone.core.TransportType

/**
 * Linphone wrapper. API shapes follow official docs/tutorials
 * (Factory.createCore(null,null,context), core.start(), AuthInfo +
 * AccountParams, core.extendedAudioDevices, call.outputAudioDevice).
 * TODO(device-proof): verify every call against SDK 5.5.46 on a real
 * phone before claiming registration/call/Bluetooth works.
 */
class LinphoneSipEngine(private val context: Context) : SipEngine {
    private var core: Core? = null
    private var account: Account? = null

    override fun start() {
        if (core != null) return
        val factory = Factory.instance()
        factory.setDebugMode(false, "TalkDak")
        core = factory.createCore(null, null, context.applicationContext).also { it.start() }
    }

    override fun stop() { core?.stop(); core = null; account = null }

    override fun connect(preset: ProviderPreset, username: String, password: String,
                         onState: (ConnectResult) -> Unit) {
        val c = core ?: run { start(); core!! }
        if (!preset.canOneTapLogin) {
            onState(ConnectResult(RegistrationState.FAILED,
                "Settings being confirmed for ${preset.nameEn}. / ${preset.nameLocal} সেটিংস যাচাই চলছে।"))
            return
        }
        onState(ConnectResult(RegistrationState.REGISTERING, "Registering… / রেজিস্টার হচ্ছে…"))
        val domain = preset.sipDomain!!
        val factory = Factory.instance()
        val authInfo = factory.createAuthInfo(username, password, null, null, null, domain)
        c.addAuthInfo(authInfo)
        val params = c.createAccountParams()
        params.identityAddress = factory.createAddress("sip:$username@$domain")
        val server = "sip:${preset.sipServer}" + (preset.port?.let { ":$it" } ?: "")
        params.serverAddress = factory.createAddress(server)
        params.transport = when (preset.transport?.lowercase()) {
            "tls" -> TransportType.Tls
            "tcp" -> TransportType.Tcp
            else -> TransportType.Udp // only reachable for verified UDP presets; UI warns first
        }
        params.isRegisterEnabled = true
        val acc = c.createAccount(params)
        c.addAccount(acc)
        c.defaultAccount = acc
        account = acc
        // TODO(device-proof): AccountListener onRegistrationStateChanged ->
        // ONLINE only on RegistrationState.Ok; map errors to plain Bangla.
        // Until wired+proven, state stays REGISTERING — never fake success.
    }

    override fun call(number: String): Boolean {
        val c = core ?: return false
        val domain = account?.params?.domain ?: return false
        return c.invite("sip:$number@$domain") != null
    }

    override fun hangUp() { core?.currentCall?.terminate() }

    override fun audioRoutes(): List<AudioRoute> {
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
    }

    override fun setAudioRoute(routeId: String): Boolean {
        val c = core ?: return false
        val device = c.extendedAudioDevices.firstOrNull { it.id == routeId } ?: return false
        val call = c.currentCall ?: run {
            c.defaultOutputAudioDevice = device; return true
        }
        call.outputAudioDevice = device
        if (device.hasCapability(AudioDevice.Capabilities.CapabilityRecord)) {
            call.inputAudioDevice = device
        }
        return true
    }
}
