package app.talkdak.dialer.core

/** Outgoing route chosen beside the SIMs. SIP carries the account id so
 *  identity is never ambiguous (teardown: CallerX account confusion). */
sealed class CallRoute {
    data object Sim1 : CallRoute()
    data object Sim2 : CallRoute()
    data class Sip(val accountId: String) : CallRoute()

    fun encode(): String = when (this) {
        Sim1 -> "sim1"; Sim2 -> "sim2"; is Sip -> "sip:$accountId"
    }
    companion object {
        fun decode(raw: String?): CallRoute? = when {
            raw == "sim1" -> Sim1
            raw == "sim2" -> Sim2
            raw != null && raw.startsWith("sip:") && raw.length > 4 -> Sip(raw.drop(4))
            else -> null
        }
    }
}

/** Emergency numbers ALWAYS go to SIM/system dialer, never SIP.
 *  999 = BD national emergency, 112 = GSM, 911/110/100/101/102 common. */
object EmergencyNumbers {
    private val set = setOf("999", "112", "911", "110", "100", "101", "102", "108", "109")
    fun isEmergency(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        val trimmed = digits.removePrefix("880").removePrefix("0")
        return digits in set || trimmed in set
    }
}

/** Per-contact route memory: normalised number -> encoded route.
 *  Pure map logic, unit-tested; persistence in SettingsStore. */
object RouteMemory {
    fun key(number: String): String {
        var d = number.filter { it.isDigit() }
        if (d.startsWith("880") && d.length > 10) d = "0" + d.drop(3)
        return d
    }
    fun remember(map: Map<String, String>, number: String, route: CallRoute): Map<String, String> =
        map + (key(number) to route.encode())
    fun recall(map: Map<String, String>, number: String): CallRoute? =
        CallRoute.decode(map[key(number)])
    /** Emergency overrides any remembered SIP route. */
    fun effective(map: Map<String, String>, number: String, fallback: CallRoute): CallRoute =
        if (EmergencyNumbers.isEmergency(number)) CallRoute.Sim1
        else recall(map, number) ?: fallback
}

/** Provisioning code: talkdak://add?provider=bd/bangla-call&server=..&domain=..
 *  &port=5060&transport=udp&username=..&name=..&recharge=https://..
 *  Password is NEVER carried in a code/link (custody + leak law); the user
 *  types it on the login screen. Same parser for deep link + paste code. */
data class Provisioning(
    val providerRef: String? = null,
    val providerName: String? = null,
    val username: String? = null,
    val server: String? = null,
    val domain: String? = null,
    val port: Int? = null,
    val transport: String? = null,
    val rechargeUrl: String? = null,
)

object ProvisioningParser {
    fun parse(raw: String): Provisioning? {
        val text = raw.trim()
        if (!text.startsWith("talkdak://add")) return null
        val query = text.substringAfter('?', "")
        if (query.isEmpty()) return Provisioning()
        val params = query.split('&').mapNotNull { pair ->
            val i = pair.indexOf('=')
            if (i <= 0) null else pair.substring(0, i) to urlDecode(pair.substring(i + 1))
        }.toMap()
        return Provisioning(
            providerRef = params["provider"]?.takeIf { it.isNotBlank() },
            providerName = params["name"]?.takeIf { it.isNotBlank() },
            username = params["username"]?.takeIf { it.isNotBlank() },
            server = params["server"]?.takeIf { it.isNotBlank() },
            domain = params["domain"]?.takeIf { it.isNotBlank() },
            port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 },
            transport = params["transport"]?.lowercase()
                ?.takeIf { it in setOf("udp", "tcp", "tls") },
            rechargeUrl = params["recharge"]?.takeIf {
                it.startsWith("https://") || it.startsWith("http://")
            },
        )
    }
    private fun urlDecode(s: String): String =
        runCatching { java.net.URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
}
