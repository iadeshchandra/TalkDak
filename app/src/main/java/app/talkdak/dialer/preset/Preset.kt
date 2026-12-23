package app.talkdak.dialer.preset

import org.json.JSONObject

enum class Verification { VERIFIED, CANDIDATE, LISTED }

data class ProviderPreset(
    val id: String, val country: String,
    val nameEn: String, val nameLocal: String,
    val prefixes: List<String>,
    val sipDomain: String?, val sipServer: String?,
    val port: Int?, val transport: String?,
    val codecs: List<String>?, val usernameFormat: String?,
    val helpUrl: String?, val rechargeUrl: String?,
    val verification: Verification, val evidence: String?,
    /** Candidate settings from public evidence; never treated as verified. */
    val candidateServer: String? = null,
    val candidatePort: Int? = null,
    val candidateTransport: String? = null,
) {
    /** One-tap login only when settings are verified. Honesty law. */
    val canOneTapLogin: Boolean get() =
        verification == Verification.VERIFIED && sipDomain != null && sipServer != null
    val isCleartext: Boolean get() =
        (transport ?: candidateTransport)?.lowercase() == "udp"
}

data class CountryPack(
    val code: String, val nameEn: String, val nameLocal: String,
    val providers: List<ProviderPreset>,
)

object PresetParser {
    fun parseCountryPack(json: String): CountryPack {
        val root = JSONObject(json)
        val arr = root.optJSONArray("providers")
        val providers = mutableListOf<ProviderPreset>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val cand = o.optJSONObject("candidate")
            providers += ProviderPreset(
                id = o.getString("id"),
                country = o.optString("country", root.optString("country")),
                nameEn = o.optString("name_en", o.getString("id")),
                nameLocal = o.optString("name_local", o.optString("name_en")),
                prefixes = o.optJSONArray("prefixes").toStringList(),
                sipDomain = o.optStringOrNull("sip_domain"),
                sipServer = o.optStringOrNull("sip_server"),
                port = if (o.isNull("port")) null else o.optInt("port").takeIf { it > 0 },
                transport = o.optStringOrNull("transport"),
                codecs = o.optJSONArray("codecs")?.toStringList(),
                usernameFormat = o.optStringOrNull("username_format"),
                helpUrl = o.optStringOrNull("help_url"),
                rechargeUrl = o.optStringOrNull("recharge_url"),
                verification = when (o.optString("verification", "listed").lowercase()) {
                    "verified" -> Verification.VERIFIED
                    "candidate" -> Verification.CANDIDATE
                    else -> Verification.LISTED
                },
                evidence = o.optStringOrNull("evidence"),
                candidateServer = cand?.optStringOrNull("sip_server"),
                candidatePort = cand?.let { if (it.isNull("port")) null else it.optInt("port").takeIf { p -> p > 0 } },
                candidateTransport = cand?.optStringOrNull("transport"),
            )
        }
        return CountryPack(
            code = root.optString("country"),
            nameEn = root.optString("country_name_en"),
            nameLocal = root.optString("country_name_local"),
            providers = providers,
        )
    }

    /** Prefix auto-detect: 09649… -> Bangla Call. Longest prefix wins. */
    fun detectByNumber(number: String, packs: List<CountryPack>): ProviderPreset? {
        val digits = number.filter { it.isDigit() }
        return packs.flatMap { it.providers }
            .flatMap { p -> p.prefixes.map { it to p } }
            .filter { (prefix, _) -> digits.startsWith(prefix) }
            .maxByOrNull { it.first.length }?.second
    }

    private fun org.json.JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else List(length()) { optString(it) }.filter { it.isNotEmpty() }
    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}

/** Dial rules: normalise what the user typed into what the provider expects. */
object DialRules {
    fun normalise(raw: String, defaultCountryCode: String = "880"): String {
        var n = raw.trim().replace(" ", "").replace("-", "")
        if (n.startsWith("+")) n = n.drop(1)
        // BD local mobile 01XXXXXXXXX -> 8801XXXXXXXXX; 096 IP numbers stay as-is.
        if (defaultCountryCode == "880" && n.startsWith("01") && n.length == 11) {
            n = "880" + n.drop(1)
        }
        return n
    }
    fun isCallable(raw: String): Boolean {
        val n = normalise(raw)
        return n.length in 5..15 && n.all { it.isDigit() }
    }
}
